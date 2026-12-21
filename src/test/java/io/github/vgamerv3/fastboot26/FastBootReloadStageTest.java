package io.github.vgamerv3.fastboot26;

import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FastBootReloadStageTest {
	@AfterEach
	void reset() {
		FastBootReloadStage.resetForTests(true);
	}

	@Test
	void disabledStage1JumpsDirectlyToStage2Ready() {
		FastBootReloadStage.resetForTests(true);
		FastBootReloadStage.armInitialBoot(false);

		assertEquals(FastBootReloadStage.Stage.STAGE2_READY, FastBootReloadStage.current());
		assertFalse(FastBootReloadStage.isStage1Reloading());
		assertFalse(FastBootReloadStage.isStage1Active());
		assertTrue(FastBootReloadStage.isStage2Ready());
		assertFalse(FastBootReloadStage.beginStage2Reload());
	}

	@Test
	void fullStage1ToStage2LifecycleCoalescesFutures() {
		FastBootReloadStage.resetForTests(true);
		FastBootReloadStage.armInitialBoot(true);

		assertTrue(FastBootReloadStage.isStage1Reloading());
		assertFalse(FastBootReloadStage.isStage2Ready());

		FastBootReloadStage.onResourceReloadFinished();
		assertTrue(FastBootReloadStage.isStage1Active());
		assertFalse(FastBootReloadStage.isStage1Reloading());

		CompletableFuture<Void> barrier1 = FastBootReloadStage.getOrCreatePromotionFuture();
		CompletableFuture<Void> barrier2 = FastBootReloadStage.getOrCreatePromotionFuture();
		assertSame(barrier1, barrier2);
		assertFalse(barrier1.isDone());

		assertTrue(FastBootReloadStage.beginStage2Reload());
		assertFalse(FastBootReloadStage.beginStage2Reload());
		assertTrue(FastBootReloadStage.isPromotingToStage2());

		CompletableFuture<Void> reloadFuture = new CompletableFuture<>();
		FastBootReloadStage.attachReloadCompletion(reloadFuture);
		assertFalse(barrier1.isDone());

		reloadFuture.complete(null);
		assertTrue(barrier1.isDone());
		assertTrue(FastBootReloadStage.isStage2Ready());
		assertTrue(FastBootReloadStage.getOrCreatePromotionFuture().isDone());
	}

	@Test
	void promotionRequestedDuringBootPreservesStage1UntilBootFinishes() {
		FastBootReloadStage.resetForTests(true);
		FastBootReloadStage.armInitialBoot(true);

		CompletableFuture<Void> barrier = FastBootReloadStage.getOrCreatePromotionFuture();
		assertTrue(FastBootReloadStage.beginStage2Reload());
		assertFalse(FastBootReloadStage.beginStage2Reload());

		// Stage-1 must stay active until the in-flight boot reload completes so listeners
		// never see a split-brain reload.
		assertTrue(FastBootReloadStage.isStage1Reloading());
		assertTrue(FastBootReloadStage.isPromotionPending());
		assertFalse(FastBootReloadStage.isStage2Ready());
		assertFalse(barrier.isDone());

		// First finish corresponds to the initial Stage-1 boot reload completing.
		FastBootReloadStage.onResourceReloadFinished();
		assertFalse(FastBootReloadStage.isStage1Reloading());
		assertTrue(FastBootReloadStage.isPromotingToStage2());
		assertFalse(FastBootReloadStage.isStage2Ready());
		assertFalse(barrier.isDone());

		// Second finish corresponds to the promoted Stage-2 reload completing.
		FastBootReloadStage.onResourceReloadFinished();
		assertTrue(FastBootReloadStage.isStage2Ready());
		assertTrue(barrier.isDone());
	}

	@Test
	void errorRecoveryDuringBootExitsStage1WithoutPrematureStage2Ready() {
		FastBootReloadStage.resetForTests(true);
		FastBootReloadStage.armInitialBoot(true);
		CompletableFuture<Void> barrier = FastBootReloadStage.getOrCreatePromotionFuture();

		FastBootReloadStage.beginErrorRecoveryReload();

		// Recovery reload must run as full Stage-2 (not Stage-1), and must NOT mark
		// STAGE2_READY or unblock waiters until the recovery reload actually finishes.
		assertFalse(FastBootReloadStage.isStage1Reloading());
		assertTrue(FastBootReloadStage.isPromotingToStage2());
		assertFalse(FastBootReloadStage.isStage2Ready());
		assertFalse(barrier.isDone());

		CompletableFuture<Void> recoveryFuture = new CompletableFuture<>();
		FastBootReloadStage.attachReloadCompletion(recoveryFuture);
		assertFalse(barrier.isDone());

		recoveryFuture.complete(null);
		assertTrue(FastBootReloadStage.isStage2Ready());
		assertTrue(barrier.isDone());
	}

	@Test
	void errorRecoveryDuringPromotionKeepsWaitersBlockedUntilRecoveryCompletes() {
		FastBootReloadStage.resetForTests(true);
		FastBootReloadStage.armInitialBoot(true);
		FastBootReloadStage.onResourceReloadFinished();

		CompletableFuture<Void> barrier = FastBootReloadStage.getOrCreatePromotionFuture();
		assertTrue(FastBootReloadStage.beginStage2Reload());

		// Suppose the Stage-2 reload fails and vanilla starts error recovery reload.
		FastBootReloadStage.beginErrorRecoveryReload();
		assertTrue(FastBootReloadStage.isPromotingToStage2());
		assertFalse(FastBootReloadStage.isStage2Ready());
		assertFalse(barrier.isDone());

		// Finishing the recovery reload completes Stage-2 and unblocks waiters.
		FastBootReloadStage.onResourceReloadFinished();
		assertTrue(FastBootReloadStage.isStage2Ready());
		assertTrue(barrier.isDone());
	}

	@Test
	void concurrentPromotionCallsCoalesceToSingleWinner() throws Exception {
		FastBootReloadStage.resetForTests(true);
		FastBootReloadStage.armInitialBoot(true);
		FastBootReloadStage.onResourceReloadFinished();

		int threads = 8;
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		try {
			CountDownLatch ready = new CountDownLatch(threads);
			CountDownLatch start = new CountDownLatch(1);
			AtomicInteger winners = new AtomicInteger();
			List<Future<CompletableFuture<Void>>> futures = new ArrayList<>();

			for (int i = 0; i < threads; i++) {
				futures.add(pool.submit(() -> {
					ready.countDown();
					assertTrue(start.await(5, TimeUnit.SECONDS));
					CompletableFuture<Void> barrier = FastBootReloadStage.getOrCreatePromotionFuture();
					if (FastBootReloadStage.beginStage2Reload()) {
						winners.incrementAndGet();
					}
					return barrier;
				}));
			}

			assertTrue(ready.await(5, TimeUnit.SECONDS));
			start.countDown();

			CompletableFuture<Void> first = null;
			for (Future<CompletableFuture<Void>> f : futures) {
				CompletableFuture<Void> b = f.get(5, TimeUnit.SECONDS);
				if (first == null) {
					first = b;
				} else {
					assertSame(first, b);
				}
			}
			assertEquals(1, winners.get());
			assertFalse(first.isDone());

			FastBootReloadStage.completeStage2();
			assertTrue(first.isDone());
			assertTrue(FastBootReloadStage.isStage2Ready());
		} finally {
			pool.shutdownNow();
		}
	}

	@Test
	void failedStage2ReloadStillUnblocksWaitersAndExitsStage1() {
		FastBootReloadStage.resetForTests(true);
		FastBootReloadStage.armInitialBoot(true);
		FastBootReloadStage.onResourceReloadFinished();

		CompletableFuture<Void> barrier = FastBootReloadStage.getOrCreatePromotionFuture();
		FastBootReloadStage.beginStage2Reload();
		CompletableFuture<Void> failedReload = CompletableFuture.failedFuture(new RuntimeException("boom"));
		FastBootReloadStage.attachReloadCompletion(failedReload);

		assertTrue(barrier.isDone());
		assertFalse(barrier.isCompletedExceptionally());
		assertTrue(FastBootReloadStage.isStage2Ready());
	}
}
