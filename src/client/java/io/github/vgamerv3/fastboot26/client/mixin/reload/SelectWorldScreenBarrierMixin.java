package io.github.vgamerv3.fastboot26.client.mixin.reload;

import io.github.vgamerv3.fastboot26.client.reload.Stage2PromotionController;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Starts full Stage-2 promotion as soon as the player opens the Singleplayer
 * world selection screen.
 */
@Mixin(SelectWorldScreen.class)
public abstract class SelectWorldScreenBarrierMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void fastboot26$promoteOnSelectWorldScreen(Screen lastScreen, CallbackInfo ci) {
		if (!FastBootReloadStage.isStage2Ready()) {
			Stage2PromotionController.ensureStage2(Minecraft.getInstance(), "SelectWorldScreen");
		}
	}
}
