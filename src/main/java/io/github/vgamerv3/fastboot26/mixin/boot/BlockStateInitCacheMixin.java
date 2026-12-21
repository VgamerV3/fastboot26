package io.github.vgamerv3.fastboot26.mixin.boot;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.vgamerv3.fastboot26.boot.BlockStateCacheDeduplicator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateInitCacheMixin {
	@Unique
	private static final Direction[] FASTBOOT26$DIRECTIONS = Direction.values();

	@WrapOperation(
		method = "initCache",
		at = @At(
			value = "NEW",
			target = "(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockBehaviour$BlockStateBase$Cache;"
		)
	)
	private BlockBehaviour.BlockStateBase.Cache fastboot26$deduplicateStateCache(
		BlockState state,
		Operation<BlockBehaviour.BlockStateBase.Cache> original
	) {
		if (!BlockStateCacheDeduplicator.isActive() || state.hasOffsetFunction()) {
			return original.call(state);
		}
		VoxelShape collisionShape = state.getCollisionShape(
			EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty()
		);
		VoxelShape supportShape = state.getBlockSupportShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		return BlockStateCacheDeduplicator.getOrComputeCache(
			collisionShape,
			supportShape,
			() -> original.call(state)
		);
	}

	@WrapOperation(
		method = "initCache",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/Block;isShapeFullBlock(Lnet/minecraft/world/phys/shapes/VoxelShape;)Z"
		)
	)
	private boolean fastboot26$deduplicateOcclusionFullCheck(
		VoxelShape occlusionShape,
		Operation<Boolean> original
	) {
		if (occlusionShape == Shapes.empty()) {
			return false;
		}
		if (occlusionShape == Shapes.block()) {
			return true;
		}
		if (!BlockStateCacheDeduplicator.isActive()) {
			return original.call(occlusionShape);
		}
		BlockStateCacheDeduplicator.OcclusionData<VoxelShape> data =
			BlockStateCacheDeduplicator.getOrComputeOcclusion(
				occlusionShape,
				() -> fastboot26$computeOcclusionData(occlusionShape, original)
			);
		return data.solidRender();
	}

	@WrapOperation(
		method = "initCache",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/phys/shapes/VoxelShape;getFaceShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;"
		)
	)
	private VoxelShape fastboot26$reuseOcclusionFaceShape(
		VoxelShape occlusionShape,
		Direction direction,
		Operation<VoxelShape> original
	) {
		if (!BlockStateCacheDeduplicator.isActive()) {
			return original.call(occlusionShape, direction);
		}
		BlockStateCacheDeduplicator.OcclusionData<VoxelShape> data =
			BlockStateCacheDeduplicator.getOrComputeOcclusion(
				occlusionShape,
				() -> {
					boolean full = Block.isShapeFullBlock(occlusionShape);
					VoxelShape[] faces = null;
					if (!full && !occlusionShape.isEmpty()) {
						faces = new VoxelShape[FASTBOOT26$DIRECTIONS.length];
						for (Direction dir : FASTBOOT26$DIRECTIONS) {
							faces[dir.ordinal()] = original.call(occlusionShape, dir);
						}
					}
					return new BlockStateCacheDeduplicator.OcclusionData<>(full, faces);
				}
			);
		VoxelShape[] faces = data.faceShapes();
		if (faces != null) {
			return faces[direction.ordinal()];
		}
		return original.call(occlusionShape, direction);
	}

	@Unique
	private static BlockStateCacheDeduplicator.OcclusionData<VoxelShape> fastboot26$computeOcclusionData(
		VoxelShape occlusionShape,
		Operation<Boolean> isFullOp
	) {
		boolean full = isFullOp.call(occlusionShape);
		VoxelShape[] faces = null;
		if (!full && !occlusionShape.isEmpty()) {
			faces = new VoxelShape[FASTBOOT26$DIRECTIONS.length];
			for (Direction dir : FASTBOOT26$DIRECTIONS) {
				faces[dir.ordinal()] = occlusionShape.getFaceShape(dir);
			}
		}
		return new BlockStateCacheDeduplicator.OcclusionData<>(full, faces);
	}
}
