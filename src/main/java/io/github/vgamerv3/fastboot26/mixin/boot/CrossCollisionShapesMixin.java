package io.github.vgamerv3.fastboot26.mixin.boot;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.vgamerv3.fastboot26.boot.CanonicalWallFenceShapes;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Function;

@Mixin(CrossCollisionBlock.class)
public abstract class CrossCollisionShapesMixin {
	@WrapMethod(method = "makeShapes(FFFFF)Ljava/util/function/Function;")
	private Function<BlockState, VoxelShape> fastboot26$reuseCanonicalCrossShapes(
		float postWidth,
		float postHeight,
		float sideWidth,
		float sideMinY,
		float sideMaxY,
		Operation<Function<BlockState, VoxelShape>> original
	) {
		return CanonicalWallFenceShapes.crossCollisionShapeFunction(
			postWidth,
			postHeight,
			sideWidth,
			sideMinY,
			sideMaxY
		);
	}
}
