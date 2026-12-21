package io.github.vgamerv3.fastboot26.state;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe reload lifecycle tracker for Stage-1 FastTitle boot and
 * on-demand promotion to a full Stage-2 world-asset reload.
 */
public final class FastBootReloadStage {
	public enum Stage {
		UNINITIALIZED,
		BOOT_STAGE1,
		STAGE1_ACTIVE,
		PROMOTING_TO_STAGE2,
		STAGE2_READY
	}

	private static final AtomicReference<Stage> STAGE = new AtomicReference<>(Stage.UNINITIALIZED);
	private static final AtomicBoolean PROMOTION_QUEUED_DURING_BOOT = new AtomicBoolean(false);
	private static final AtomicReference<CompletableFuture<Void>> IN_FLIGHT_PROMOTION = new AtomicReference<>();

	private FastBootReloadStage() {
	}

	public static Stage current() {
		return STAGE.get();
	}

	/**
	 * Arms the initial boot reload before {@code ReloadableResourceManager.createReload}.
	 */
	public static void armInitialBoot(boolean stage1Enabled) {
		if (!stage1Enabled) {
			STAGE.set(Stage.STAGE2_READY);
			return;
		}
		STAGE.compareAndSet(Stage.UNINITIALIZED, Stage.BOOT_STAGE1);
	}

	/**
	 * True only while the lightweight Stage-1 initial reload is running.
	 */
	public static boolean isStage1Reloading() {
		return STAGE.get() == Stage.BOOT_STAGE1;
	}

	/**
	 * True once Stage-1 finished and the client is sitting on the fast title screen
	 * awaiting Stage-2 promotion.
	 */
	public static boolean isStage1Active() {
		return STAGE.get() == Stage.STAGE1_ACTIVE;
	}

	/**
	 * True once full world assets have been loaded (or Stage-1 is disabled).
	 */
	public static boolean isStage2Ready() {
		return STAGE.get() == Stage.STAGE2_READY;
	}

	public static boolean isPromotingToStage2() {
		return STAGE.get() == Stage.PROMOTING_TO_STAGE2;
	}

	/**
	 * True once a Stage-2 promotion has been requested (either queued while Stage-1
	 * boot is finishing or actively running as a Stage-2 reload).
	 */
	public static boolean isPromotionPending() {
		Stage cur = STAGE.get();
		return cur == Stage.PROMOTING_TO_STAGE2
			|| (cur == Stage.BOOT_STAGE1 && PROMOTION_QUEUED_DURING_BOOT.get());
	}

	/**
	 * Marks that an upcoming reload (for example a server resource pack push or manual
	 * reload) must run as a full Stage-2 reload rather than Stage-1.
	 *
	 * <p>If Stage-1 boot is still executing, keeps {@link Stage#BOOT_STAGE1} intact until
	 * the in-flight Stage-1 reload finishes so listeners never observe a split-brain reload,
	 * and queues promotion so {@link #onResourceReloadFinished()} transitions directly into
	 * {@link Stage#PROMOTING_TO_STAGE2}.
	 */
	public static boolean beginStage2Reload() {
		while (true) {
			Stage cur = STAGE.get();
			if (cur == Stage.STAGE2_READY || cur == Stage.PROMOTING_TO_STAGE2) {
				return false;
			}
			if (cur == Stage.BOOT_STAGE1) {
				if (PROMOTION_QUEUED_DURING_BOOT.compareAndSet(false, true)) {
					if (STAGE.get() == Stage.BOOT_STAGE1) {
						return true;
					}
					// Stage advanced concurrently; clear flag and re-evaluate.
					PROMOTION_QUEUED_DURING_BOOT.set(false);
					continue;
				}
				return false;
			}
			if (STAGE.compareAndSet(cur, Stage.PROMOTING_TO_STAGE2)) {
				return true;
			}
		}
	}

	/**
	 * Marks that vanilla error recovery is immediately starting a replacement reload.
	 * Exits {@link Stage#BOOT_STAGE1} so the recovery reload runs with full Stage-2 assets
	 * without prematurely marking {@link Stage#STAGE2_READY} before recovery completes.
	 */
	public static void beginErrorRecoveryReload() {
		while (true) {
			Stage cur = STAGE.get();
			if (cur == Stage.STAGE2_READY) {
				PROMOTION_QUEUED_DURING_BOOT.set(false);
				return;
			}
			PROMOTION_QUEUED_DURING_BOOT.set(false);
			if (cur == Stage.PROMOTING_TO_STAGE2) {
				return;
			}
			if (STAGE.compareAndSet(cur, Stage.PROMOTING_TO_STAGE2)) {
				return;
			}
		}
	}

	/**
	 * Registers or returns the active Stage-2 promotion future so concurrent barriers
	 * coalesce onto a single full reload.
	 */
	public static CompletableFuture<Void> getOrCreatePromotionFuture() {
		CompletableFuture<Void> existing = IN_FLIGHT_PROMOTION.get();
		if (existing != null) {
			return existing;
		}
		if (STAGE.get() == Stage.STAGE2_READY) {
			return CompletableFuture.completedFuture(null);
		}
		CompletableFuture<Void> created = new CompletableFuture<>();
		if (IN_FLIGHT_PROMOTION.compareAndSet(null, created)) {
			if (STAGE.get() == Stage.STAGE2_READY) {
				created.complete(null);
				IN_FLIGHT_PROMOTION.compareAndSet(created, null);
			}
			return created;
		}
		CompletableFuture<Void> winner = IN_FLIGHT_PROMOTION.get();
		return winner != null ? winner : CompletableFuture.completedFuture(null);
	}

	public static void attachReloadCompletion(CompletableFuture<Void> reloadFuture) {
		if (STAGE.get() == Stage.STAGE2_READY) {
			return;
		}
		getOrCreatePromotionFuture();
		if (reloadFuture == null) {
			completeStage2();
			return;
		}
		reloadFuture.whenComplete((ignored, error) -> {
			if (error != null) {
				completeStage2Exceptionally(error);
			} else {
				completeStage2();
			}
		});
	}

	/**
	 * Called when a resource reload finishes in {@code Minecraft.onResourceLoadFinished}.
	 */
	public static void onResourceReloadFinished() {
		while (true) {
			Stage cur = STAGE.get();
			if (cur == Stage.BOOT_STAGE1) {
				if (PROMOTION_QUEUED_DURING_BOOT.compareAndSet(true, false)) {
					// Initial Stage-1 boot reload finished while a Stage-2 promotion was
					// already queued; advance to PROMOTING_TO_STAGE2 so the pending reload
					// runs as a full Stage-2 reload and keep promotion waiters blocked.
					if (STAGE.compareAndSet(Stage.BOOT_STAGE1, Stage.PROMOTING_TO_STAGE2)) {
						return;
					}
					continue;
				}
				if (STAGE.compareAndSet(Stage.BOOT_STAGE1, Stage.STAGE1_ACTIVE)) {
					// Re-check in case beginStage2Reload() raced with our CAS.
					if (PROMOTION_QUEUED_DURING_BOOT.compareAndSet(true, false)) {
						STAGE.compareAndSet(Stage.STAGE1_ACTIVE, Stage.PROMOTING_TO_STAGE2);
					}
					return;
				}
			} else if (cur == Stage.PROMOTING_TO_STAGE2) {
				completeStage2();
				return;
			} else {
				return;
			}
		}
	}

	public static void completeStage2() {
		STAGE.set(Stage.STAGE2_READY);
		PROMOTION_QUEUED_DURING_BOOT.set(false);
		CompletableFuture<Void> future = IN_FLIGHT_PROMOTION.getAndSet(null);
		if (future != null) {
			future.complete(null);
		}
	}

	public static void completeStage2Exceptionally(Throwable error) {
		// Still mark STAGE2_READY so the client falls back to normal vanilla reload behavior
		// instead of getting stuck in Stage-1 forever.
		STAGE.set(Stage.STAGE2_READY);
		PROMOTION_QUEUED_DURING_BOOT.set(false);
		CompletableFuture<Void> future = IN_FLIGHT_PROMOTION.getAndSet(null);
		if (future != null) {
			future.complete(null);
		}
	}

	public static void resetForTests(boolean stage1Enabled) {
		PROMOTION_QUEUED_DURING_BOOT.set(false);
		CompletableFuture<Void> prev = IN_FLIGHT_PROMOTION.getAndSet(null);
		if (prev != null && !prev.isDone()) {
			prev.cancel(false);
		}
		STAGE.set(stage1Enabled ? Stage.UNINITIALIZED : Stage.STAGE2_READY);
	}
}
