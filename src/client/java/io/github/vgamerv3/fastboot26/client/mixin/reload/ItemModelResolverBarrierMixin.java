package io.github.vgamerv3.fastboot26.client.mixin.reload;

import io.github.vgamerv3.fastboot26.client.reload.Stage2PromotionController;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fallback Stage-2 promotion barrier if a custom menu or mod resolves item
 * stack models while the client is still in Stage-1.
 */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverBarrierMixin {
	@Inject(method = "appendItemLayers", at = @At("HEAD"))
	private void fastboot26$triggerStage2OnItemModelResolve(
		ItemStackRenderState output,
		ItemStack stack,
		ItemDisplayContext displayContext,
		Level level,
		ItemOwner owner,
		int seed,
		CallbackInfo ci
	) {
		if (FastBootReloadStage.isStage1Active()) {
			Stage2PromotionController.ensureStage2(Minecraft.getInstance(), "ItemModelResolver");
		}
	}
}
