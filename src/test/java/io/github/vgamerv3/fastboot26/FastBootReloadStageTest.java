package io.github.vgamerv3.fastboot26;

import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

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
	void promotionRequestedDuringBootWaitsForSecondReloadFinish() {
		FastBootReloadStage.resetForTests(true);
		FastBootReloadStage.armInitialBoot(true);

		assertTrue(FastBootReloadStage.beginStage2Reload());
		assertTrue(FastBootReloadStage.isPromotingToStage2());

		// First finish corresponds to the initial boot reload completing.
		FastBootReloadStage.onResourceReloadFinished();
		assertTrue(FastBootReloadStage.isPromotingToStage2());
		assertFalse(FastBootReloadStage.isStage2Ready());

		// Second finish corresponds to the promoted Stage-2 reload completing.
		FastBootReloadStage.onResourceReloadFinished();
		assertTrue(FastBootReloadStage.isStage2Ready());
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
