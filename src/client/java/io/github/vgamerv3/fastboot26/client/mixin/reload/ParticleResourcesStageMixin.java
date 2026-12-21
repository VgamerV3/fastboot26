package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.util.Unit;
import org.spongepowered.asm.mixin.Mixin;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Defers particle description loading during Stage-1 boot until Stage-2 promotion.
 */
@Mixin(value = ParticleResources.class, priority = 900)
public abstract class ParticleResourcesStageMixin {
	@WrapMethod(method = "reload")
	private CompletableFuture<Void> fastboot26$skipParticleReloadInStage1(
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
