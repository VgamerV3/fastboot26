package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.vgamerv3.fastboot26.client.reload.Stage2PromotionController;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.entity.BlockEntity;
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
 * Defers constructing block-entity renderers during Stage-1 boot and lazily
 * initializes them on first {@code getRenderer()} access if needed before
 * Stage-2 finishes.
 */
@Mixin(value = BlockEntityRenderDispatcher.class, priority = 900)
public abstract class BlockEntityRenderDispatcherStageMixin {
	@Shadow @Final @Mutable private Supplier<EntityModelSet> entityModelSet;

	@Unique private boolean fastboot26$deferredInit;
	@Unique private boolean fastboot26$initializing;
	@Unique private ResourceManager fastboot26$lastResourceManager;

	@WrapMethod(method = "onResourceManagerReload")
	private void fastboot26$deferBlockEntityRenderersInStage1(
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
		method = "getRenderer(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;",
		at = @At("HEAD")
	)
	private <E extends BlockEntity, S extends BlockEntityRenderState> void fastboot26$ensureInitForBlockEntity(
		E blockEntity,
		CallbackInfoReturnable<BlockEntityRenderer<E, S>> cir
	) {
		this.fastboot26$ensureInitialized();
	}

	@Inject(
		method = "getRenderer(Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;)Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;",
		at = @At("HEAD")
	)
	private <E extends BlockEntity, S extends BlockEntityRenderState> void fastboot26$ensureInitForRenderState(
		S state,
		CallbackInfoReturnable<BlockEntityRenderer<E, S>> cir
	) {
		this.fastboot26$ensureInitialized();
	}

	@Unique
	private void fastboot26$ensureInitialized() {
		if (!this.fastboot26$deferredInit || this.fastboot26$initializing) {
			return;
		}
		this.fastboot26$initializing = true;
		Supplier<EntityModelSet> originalSupplier = this.entityModelSet;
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
				this.entityModelSet = () -> fallbackModels;
			}
			((BlockEntityRenderDispatcher) (Object) this).onResourceManagerReload(rm);
			if (FastBootReloadStage.isStage1Active() && mc != null) {
				Stage2PromotionController.ensureStage2(mc, "BlockEntityRenderDispatcher.getRenderer");
			}
		} finally {
			this.entityModelSet = originalSupplier;
			this.fastboot26$initializing = false;
		}
	}
}
