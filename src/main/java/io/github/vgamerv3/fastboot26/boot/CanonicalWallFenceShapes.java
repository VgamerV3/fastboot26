package io.github.vgamerv3.fastboot26.boot;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * Memoizes canonical {@link VoxelShape} lookup tables for {@link WallBlock}
 * (162 shape states) and {@link CrossCollisionBlock} (16 shape states) keyed by
 * their geometric dimensions. Sharing identical tables eliminates repeated
 * {@code Shapes.or} work across ~40 walls and ~33 fences/panes and preserves
 * identical {@link VoxelShape} object references for downstream cache dedup.
 */
public final class CanonicalWallFenceShapes {
	public static final int WALL_TABLE_SIZE = 162;
	public static final int CROSS_TABLE_SIZE = 16;

	private static final WallSide[] WALL_SIDES = WallSide.values();
	private static final ConcurrentHashMap<WallKey, VoxelShape[]> WALL_TABLES = new ConcurrentHashMap<>(4);
	private static final ConcurrentHashMap<CrossKey, VoxelShape[]> CROSS_TABLES = new ConcurrentHashMap<>(8);

	private static final AtomicInteger WALL_TABLE_BUILDS = new AtomicInteger();
	private static final AtomicInteger CROSS_TABLE_BUILDS = new AtomicInteger();

	private CanonicalWallFenceShapes() {
	}

	public static int wallIndex(boolean up, int northOrd, int eastOrd, int southOrd, int westOrd) {
		return (up ? 81 : 0)
			+ northOrd * 27
			+ eastOrd * 9
			+ southOrd * 3
			+ westOrd;
	}

	public static int wallIndex(BlockState state) {
		return wallIndex(
			state.getValue(WallBlock.UP),
			state.getValue(WallBlock.NORTH).ordinal(),
			state.getValue(WallBlock.EAST).ordinal(),
			state.getValue(WallBlock.SOUTH).ordinal(),
			state.getValue(WallBlock.WEST).ordinal()
		);
	}

	public static int crossIndex(boolean north, boolean east, boolean south, boolean west) {
		return (north ? 1 : 0)
			| (east ? 2 : 0)
			| (south ? 4 : 0)
			| (west ? 8 : 0);
	}

	public static int crossIndex(BlockState state) {
		return crossIndex(
			state.getValue(CrossCollisionBlock.NORTH),
			state.getValue(CrossCollisionBlock.EAST),
			state.getValue(CrossCollisionBlock.SOUTH),
			state.getValue(CrossCollisionBlock.WEST)
		);
	}

	public static Function<BlockState, VoxelShape> wallShapeFunction(float tallHeight, float lowHeight) {
		WallKey key = new WallKey(Float.floatToIntBits(tallHeight), Float.floatToIntBits(lowHeight));
		VoxelShape[] table = WALL_TABLES.computeIfAbsent(key, ignored -> buildWallTable(tallHeight, lowHeight));
		return state -> table[wallIndex(state)];
	}

	public static Function<BlockState, VoxelShape> crossCollisionShapeFunction(
		float postWidth,
		float postHeight,
		float sideWidth,
		float sideMinY,
		float sideMaxY
	) {
		CrossKey key = new CrossKey(
			Float.floatToIntBits(postWidth),
			Float.floatToIntBits(postHeight),
			Float.floatToIntBits(sideWidth),
			Float.floatToIntBits(sideMinY),
			Float.floatToIntBits(sideMaxY)
		);
		VoxelShape[] table = CROSS_TABLES.computeIfAbsent(
			key,
			ignored -> buildCrossTable(postWidth, postHeight, sideWidth, sideMinY, sideMaxY)
		);
		return state -> table[crossIndex(state)];
	}

	private static VoxelShape[] buildWallTable(float tallHeight, float lowHeight) {
		WALL_TABLE_BUILDS.incrementAndGet();
		VoxelShape post = Block.column(8.0, 0.0, tallHeight);
		Map<Direction, VoxelShape> lowArms = Shapes.rotateHorizontal(Block.boxZ(6.0, 0.0, lowHeight, 0.0, 11.0));
		Map<Direction, VoxelShape> tallArms = Shapes.rotateHorizontal(Block.boxZ(6.0, 0.0, tallHeight, 0.0, 11.0));

		VoxelShape[] table = new VoxelShape[WALL_TABLE_SIZE];
		for (int upIdx = 0; upIdx <= 1; upIdx++) {
			boolean up = upIdx == 1;
			VoxelShape base = up ? post : Shapes.empty();
			for (WallSide north : WALL_SIDES) {
				VoxelShape withNorth = combineWallArm(base, Direction.NORTH, north, lowArms, tallArms);
				for (WallSide east : WALL_SIDES) {
					VoxelShape withEast = combineWallArm(withNorth, Direction.EAST, east, lowArms, tallArms);
					for (WallSide south : WALL_SIDES) {
						VoxelShape withSouth = combineWallArm(withEast, Direction.SOUTH, south, lowArms, tallArms);
						for (WallSide west : WALL_SIDES) {
							VoxelShape full = combineWallArm(withSouth, Direction.WEST, west, lowArms, tallArms);
							int idx = wallIndex(up, north.ordinal(), east.ordinal(), south.ordinal(), west.ordinal());
							table[idx] = full;
						}
					}
				}
			}
		}
		return table;
	}

	private static VoxelShape combineWallArm(
		VoxelShape acc,
		Direction dir,
		WallSide side,
		Map<Direction, VoxelShape> lowArms,
		Map<Direction, VoxelShape> tallArms
	) {
		return switch (side) {
			case NONE -> acc;
			case LOW -> Shapes.or(acc, lowArms.get(dir));
			case TALL -> Shapes.or(acc, tallArms.get(dir));
		};
	}

	private static VoxelShape[] buildCrossTable(
		float postWidth,
		float postHeight,
		float sideWidth,
		float sideMinY,
		float sideMaxY
	) {
		CROSS_TABLE_BUILDS.incrementAndGet();
		VoxelShape post = Block.column(postWidth, 0.0, postHeight);
		Map<Direction, VoxelShape> arms = Shapes.rotateHorizontal(Block.boxZ(sideWidth, sideMinY, sideMaxY, 0.0, 8.0));

		VoxelShape[] table = new VoxelShape[CROSS_TABLE_SIZE];
		for (int mask = 0; mask < CROSS_TABLE_SIZE; mask++) {
			VoxelShape shape = post;
			if ((mask & 1) != 0) {
				shape = Shapes.or(shape, arms.get(Direction.NORTH));
			}
			if ((mask & 2) != 0) {
				shape = Shapes.or(shape, arms.get(Direction.EAST));
			}
			if ((mask & 4) != 0) {
				shape = Shapes.or(shape, arms.get(Direction.SOUTH));
			}
			if ((mask & 8) != 0) {
				shape = Shapes.or(shape, arms.get(Direction.WEST));
			}
			table[mask] = shape;
		}
		return table;
	}

	public static int wallTableBuilds() {
		return WALL_TABLE_BUILDS.get();
	}

	public static int crossTableBuilds() {
		return CROSS_TABLE_BUILDS.get();
	}

	public static void clearForTests() {
		WALL_TABLES.clear();
		CROSS_TABLES.clear();
		WALL_TABLE_BUILDS.set(0);
		CROSS_TABLE_BUILDS.set(0);
	}

	public record WallKey(int tallBits, int lowBits) {
	}

	public record CrossKey(int postWidthBits, int postHeightBits, int sideWidthBits, int sideMinYBits, int sideMaxYBits) {
	}
}
