package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.vgamerv3.fastboot26.client.reload.Stage1PipelineFilter;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * During Stage-1 boot, precompiles only core UI, Mojang logo, panorama, and blit
 * pipelines. All other pipelines compile lazily on first use via {@code PipelineCache.get()}
 * or during Stage-2 promotion.
 */
@Mixin(value = ShaderManager.class, priority = 900)
public abstract class ShaderManagerStageMixin {
	@WrapOperation(
		method = "*",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/RenderPipelines;requiredPipelines()Ljava/util/List;"
		)
	)
	private static List<RenderPipeline> fastboot26$filterRequiredPipelinesInStage1(
		Operation<List<RenderPipeline>> original
	) {
		List<RenderPipeline> all = original.call();
		if (FastBootReloadStage.isStage1Reloading()) {
			return Stage1PipelineFilter.filter(all);
		}
		return all;
	}

	@WrapOperation(
		method = "*",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/RenderPipelines;optionalPipelines()Ljava/util/List;"
		)
	)
	private static List<RenderPipeline> fastboot26$filterOptionalPipelinesInStage1(
		Operation<List<RenderPipeline>> original
	) {
		List<RenderPipeline> all = original.call();
		if (FastBootReloadStage.isStage1Reloading()) {
			return Stage1PipelineFilter.filter(all);
		}
		return all;
	}
}
