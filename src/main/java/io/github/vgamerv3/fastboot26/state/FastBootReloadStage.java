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
	 * Marks that an upcoming reload (for example a server resource pack push or manual
	 * reload) must run as a full Stage-2 reload rather than Stage-1.
	 */
	public static boolean beginStage2Reload() {
		while (true) {
			Stage cur = STAGE.get();
			if (cur == Stage.STAGE2_READY) {
				return false;
			}
			if (cur == Stage.PROMOTING_TO_STAGE2) {
				return false;
			}
			if (cur == Stage.BOOT_STAGE1) {
				PROMOTION_QUEUED_DURING_BOOT.set(true);
				if (STAGE.compareAndSet(cur, Stage.PROMOTING_TO_STAGE2)) {
					return true;
				}
				continue;
			}
			if (STAGE.compareAndSet(cur, Stage.PROMOTING_TO_STAGE2)) {
				return true;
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
		CompletableFuture<Void> barrier = getOrCreatePromotionFuture();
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
				if (STAGE.compareAndSet(Stage.BOOT_STAGE1, Stage.STAGE1_ACTIVE)) {
					return;
				}
			} else if (cur == Stage.PROMOTING_TO_STAGE2) {
				if (PROMOTION_QUEUED_DURING_BOOT.compareAndSet(true, false)) {
					// Initial boot reload finished while a promotion was already queued;
					// keep PROMOTING_TO_STAGE2 until the full Stage-2 reload finishes.
					return;
				}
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
