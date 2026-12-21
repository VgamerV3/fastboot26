package io.github.vgamerv3.fastboot26.client.mixin.reload;

import io.github.vgamerv3.fastboot26.client.reload.Stage2PromotionController;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Function;

/**
 * Ensures full Stage-2 world assets are ready before opening or creating a
 * singleplayer world (including quick-play singleplayer launches).
 */
@Mixin(WorldOpenFlows.class)
public abstract class WorldOpenFlowsBarrierMixin {
	@Shadow @Final private Minecraft minecraft;

	@Inject(method = "openWorld", at = @At("HEAD"), cancellable = true)
	private void fastboot26$waitStage2BeforeOpenWorld(
		String levelId,
		Runnable onCancel,
		CallbackInfo ci
	) {
		if (FastBootReloadStage.isStage2Ready()) {
			return;
		}
		ci.cancel();
		Stage2PromotionController.ensureStage2(this.minecraft, "WorldOpenFlows.openWorld")
			.thenRunAsync(
				() -> ((WorldOpenFlows) (Object) this).openWorld(levelId, onCancel),
				this.minecraft
			);
	}

	@Inject(method = "createFreshLevel", at = @At("HEAD"), cancellable = true)
	private void fastboot26$waitStage2BeforeCreateFreshLevel(
		String levelId,
		LevelSettings levelSettings,
		WorldOptions worldOptions,
		Function<HolderLookup.Provider, WorldDimensions> dimensionsProvider,
		Screen lastScreen,
		CallbackInfo ci
	) {
		if (FastBootReloadStage.isStage2Ready()) {
			return;
		}
		ci.cancel();
		Stage2PromotionController.ensureStage2(this.minecraft, "WorldOpenFlows.createFreshLevel")
			.thenRunAsync(
				() -> ((WorldOpenFlows) (Object) this).createFreshLevel(
					levelId, levelSettings, worldOptions, dimensionsProvider, lastScreen
				),
				this.minecraft
			);
	}
}
