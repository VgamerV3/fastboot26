package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.client.resources.model.ClientItemInfoLoader;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Skips parsing block, item, and blockstate model JSONs during Stage-1 boot and
 * returns valid empty maps so {@link ModelManager} finishes cleanly with only
 * {@code MissingModels} baked. Priority 1500 keeps Stage-1 short-circuits outer
 * to default-priority (1000) model loading wrappers.
 */
@Mixin(value = ModelManager.class, priority = 1500)
public abstract class ModelManagerStageMixin {
	@WrapOperation(
		method = "reload",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/resources/model/ModelManager;loadBlockModels(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private CompletableFuture<Map<Identifier, UnbakedModel>> fastboot26$skipBlockModelsInStage1(
		ResourceManager manager,
		Executor executor,
		Operation<CompletableFuture<Map<Identifier, UnbakedModel>>> original
	) {
		if (FastBootReloadStage.isStage1Reloading()) {
			return CompletableFuture.completedFuture(new HashMap<>());
		}
		return original.call(manager, executor);
	}

	@WrapOperation(
		method = "reload",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/resources/model/BlockStateModelLoader;loadBlockStates(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private CompletableFuture<BlockStateModelLoader.LoadedModels> fastboot26$skipBlockStatesInStage1(
		ResourceManager manager,
		Executor executor,
		Operation<CompletableFuture<BlockStateModelLoader.LoadedModels>> original
	) {
		if (FastBootReloadStage.isStage1Reloading()) {
			return CompletableFuture.completedFuture(new BlockStateModelLoader.LoadedModels(new HashMap<>()));
		}
		return original.call(manager, executor);
	}

	@WrapOperation(
		method = "reload",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/resources/model/ClientItemInfoLoader;scheduleLoad(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private CompletableFuture<ClientItemInfoLoader.LoadedClientInfos> fastboot26$skipClientItemsInStage1(
		ResourceManager manager,
		Executor executor,
		Operation<CompletableFuture<ClientItemInfoLoader.LoadedClientInfos>> original
	) {
		if (FastBootReloadStage.isStage1Reloading()) {
			return CompletableFuture.completedFuture(new ClientItemInfoLoader.LoadedClientInfos(new HashMap<>()));
		}
		return original.call(manager, executor);
	}

	@WrapOperation(
		method = "*",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/BuiltInBlockModels;createBlockModels(Lnet/minecraft/client/color/block/BlockColors;)Ljava/util/Map;"
		)
	)
	private Map<BlockState, BlockModel.Unbaked> fastboot26$skipBuiltInBlockModelsInStage1(
		BlockColors blockColors,
		Operation<Map<BlockState, BlockModel.Unbaked>> original
	) {
		if (FastBootReloadStage.isStage1Reloading()) {
			return new HashMap<>();
		}
		return original.call(blockColors);
	}

	@WrapOperation(
		method = "*",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/FluidStateModelSet;bake(Lnet/minecraft/client/resources/model/sprite/MaterialBaker;)Ljava/util/Map;"
		)
	)
	private static Map<Fluid, FluidModel> fastboot26$skipFluidModelsInStage1(
		MaterialBaker materialBaker,
		Operation<Map<Fluid, FluidModel>> original
	) {
		if (FastBootReloadStage.isStage1Reloading()) {
			return new HashMap<>();
		}
		return original.call(materialBaker);
	}

	@Inject(method = "createBlockStateToModelDispatch", at = @At("HEAD"), cancellable = true)
	private static void fastboot26$safeStage1Dispatch(
		Map<BlockState, BlockStateModel> models,
		BlockStateModel missingModel,
		CallbackInfoReturnable<Map<BlockState, BlockStateModel>> cir
	) {
		if (!FastBootReloadStage.isStage1Reloading()) {
			return;
		}
		Map<BlockState, BlockStateModel> result = new IdentityHashMap<>(models);
		for (Block block : BuiltInRegistries.BLOCK) {
			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				result.putIfAbsent(state, missingModel);
			}
		}
		cir.setReturnValue(result);
	}
}
