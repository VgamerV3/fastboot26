package io.github.vgamerv3.fastboot26.client.reload;

import com.mojang.logging.LogUtils;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

import java.util.concurrent.CompletableFuture;

/**
 * Coordinates on-demand promotion from lightweight Stage-1 assets to a full
 * Stage-2 reload, coalescing concurrent triggers onto a single reload future.
 */
public final class Stage2PromotionController {
	private static final Logger LOGGER = LogUtils.getLogger();

	private Stage2PromotionController() {
	}

	/**
	 * Ensures Stage-2 full world assets are loaded or currently loading.
	 * Safe to call from any thread; dispatches {@code Minecraft.reloadResourcePacks()}
	 * onto the client render thread when needed.
	 */
	public static CompletableFuture<Void> ensureStage2(Minecraft minecraft, String reason) {
		if (FastBootReloadStage.isStage2Ready() || minecraft == null) {
			return CompletableFuture.completedFuture(null);
		}
		CompletableFuture<Void> barrier = FastBootReloadStage.getOrCreatePromotionFuture();
		if (FastBootReloadStage.beginStage2Reload()) {
			LOGGER.info("FastBoot26: promoting to full Stage-2 asset reload ({})", reason);
			Runnable trigger = () -> {
				if (FastBootReloadStage.isStage2Ready()) {
					barrier.complete(null);
					return;
				}
				try {
					CompletableFuture<Void> reloadFuture = minecraft.reloadResourcePacks();
					FastBootReloadStage.attachReloadCompletion(reloadFuture);
				} catch (Throwable error) {
					LOGGER.error("FastBoot26: Stage-2 reload trigger failed", error);
					FastBootReloadStage.completeStage2Exceptionally(error);
				}
			};
			if (minecraft.isSameThread()) {
				trigger.run();
			} else {
				minecraft.execute(trigger);
			}
		}
		return barrier;
	}
}
