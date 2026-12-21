package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.vgamerv3.fastboot26.client.reload.Stage2PromotionController;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Supplier;

/**
 * Defers constructing all entity renderers during Stage-1 boot and lazily
 * initializes them on first {@code getRenderer()} access if needed before
 * Stage-2 finishes.
 */
@Mixin(value = EntityRenderDispatcher.class, priority = 900)
public abstract class EntityRenderDispatcherStageMixin {
	@Shadow @Final @Mutable private Supplier<EntityModelSet> entityModels;

	@Unique private boolean fastboot26$deferredInit;
	@Unique private boolean fastboot26$initializing;
	@Unique private ResourceManager fastboot26$lastResourceManager;

	@WrapMethod(method = "onResourceManagerReload")
	private void fastboot26$deferEntityRenderersInStage1(
		ResourceManager resourceManager,
		Operation<Void> original
	) {
		this.fastboot26$lastResourceManager = resourceManager;
		if (FastBootReloadStage.isStage1Reloading()) {
			this.fastboot26$deferredInit = true;
			return;
		}
		this.fastboot26$deferredInit = false;
		original.call(resourceManager);
	}

	@Inject(
		method = "getRenderer(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/client/renderer/entity/EntityRenderer;",
		at = @At("HEAD")
	)
	private <T extends Entity> void fastboot26$ensureInitForEntity(
		T entity,
		CallbackInfoReturnable<EntityRenderer<? super T, ?>> cir
	) {
		this.fastboot26$ensureInitialized();
	}

	@Inject(
		method = "getRenderer(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;",
		at = @At("HEAD")
	)
	private void fastboot26$ensureInitForAvatarState(
		AvatarRenderState state,
		CallbackInfoReturnable<AvatarRenderer<?>> cir
	) {
		this.fastboot26$ensureInitialized();
	}

	@Inject(
		method = "getRenderer(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)Lnet/minecraft/client/renderer/entity/EntityRenderer;",
		at = @At("HEAD")
	)
	private <S extends EntityRenderState> void fastboot26$ensureInitForRenderState(
		S state,
		CallbackInfoReturnable<EntityRenderer<?, ? super S>> cir
	) {
		this.fastboot26$ensureInitialized();
	}

	@Unique
	private void fastboot26$ensureInitialized() {
		if (!this.fastboot26$deferredInit || this.fastboot26$initializing) {
			return;
		}
		this.fastboot26$initializing = true;
		Supplier<EntityModelSet> originalSupplier = this.entityModels;
		try {
			this.fastboot26$deferredInit = false;
			Minecraft mc = Minecraft.getInstance();
			ResourceManager rm = (mc != null && mc.getResourceManager() != null)
				? mc.getResourceManager()
				: this.fastboot26$lastResourceManager;
			if (rm == null) {
				return;
			}
			if (originalSupplier != null && originalSupplier.get() == EntityModelSet.EMPTY) {
				EntityModelSet fallbackModels = EntityModelSet.vanilla();
				this.entityModels = () -> fallbackModels;
			}
			((EntityRenderDispatcher) (Object) this).onResourceManagerReload(rm);
			if (FastBootReloadStage.isStage1Active() && mc != null) {
				Stage2PromotionController.ensureStage2(mc, "EntityRenderDispatcher.getRenderer");
			}
		} finally {
			this.entityModels = originalSupplier;
			this.fastboot26$initializing = false;
		}
	}
}
