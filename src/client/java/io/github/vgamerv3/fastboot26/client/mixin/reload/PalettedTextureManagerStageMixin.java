package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.util.Unit;
import org.spongepowered.asm.mixin.Mixin;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Defers paletted armor-trim and entity texture preparation during Stage-1 boot.
 */
@Mixin(value = PalettedTextureManager.class, priority = 900)
public abstract class PalettedTextureManagerStageMixin {
	@WrapMethod(method = "reload")
	private CompletableFuture<Void> fastboot26$skipPalettedTexturesInStage1(
		PreparableReloadListener.SharedState sharedState,
		Executor backgroundExecutor,
		PreparableReloadListener.PreparationBarrier barrier,
		Executor gameExecutor,
		Operation<CompletableFuture<Void>> original
	) {
		if (FastBootReloadStage.isStage1Reloading()) {
			return barrier.wait(Unit.INSTANCE).thenRun(() -> {
			});
		}
		return original.call(sharedState, backgroundExecutor, barrier, gameExecutor);
	}
}
