package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.model.geom.EntityModelSet;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Defers building the full vanilla entity layer definition table during Stage-1 boot.
 */
@Mixin(value = EntityModelSet.class, priority = 900)
public abstract class EntityModelSetStageMixin {
	@WrapMethod(method = "vanilla")
	private static EntityModelSet fastboot26$deferEntityModelsInStage1(
		Operation<EntityModelSet> original
	) {
		if (FastBootReloadStage.isStage1Reloading()) {
			return EntityModelSet.EMPTY;
		}
		return original.call();
	}
}
