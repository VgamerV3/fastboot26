package io.github.vgamerv3.fastboot26;

import io.github.vgamerv3.fastboot26.boot.CanonicalWallFenceShapes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.BitSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanonicalWallFenceShapesTest {
	@BeforeEach
	void setUp() {
		CanonicalWallFenceShapes.clearForTests();
	}

	@AfterEach
	void tearDown() {
		CanonicalWallFenceShapes.clearForTests();
	}

	@Test
	void wallIndexMapsAll162CombinationsBijectively() {
		BitSet seen = new BitSet(CanonicalWallFenceShapes.WALL_TABLE_SIZE);
		for (int up = 0; up <= 1; up++) {
			for (int n = 0; n < 3; n++) {
				for (int e = 0; e < 3; e++) {
					for (int s = 0; s < 3; s++) {
						for (int w = 0; w < 3; w++) {
							int idx = CanonicalWallFenceShapes.wallIndex(up == 1, n, e, s, w);
							assertTrue(idx >= 0 && idx < CanonicalWallFenceShapes.WALL_TABLE_SIZE);
							assertFalse(seen.get(idx), "Duplicate wall index " + idx);
							seen.set(idx);
						}
					}
				}
			}
		}
		assertEquals(CanonicalWallFenceShapes.WALL_TABLE_SIZE, seen.cardinality());
	}

	@Test
	void crossIndexMapsAll16CombinationsBijectively() {
		BitSet seen = new BitSet(CanonicalWallFenceShapes.CROSS_TABLE_SIZE);
		for (int n = 0; n <= 1; n++) {
			for (int e = 0; e <= 1; e++) {
				for (int s = 0; s <= 1; s++) {
					for (int w = 0; w <= 1; w++) {
						int idx = CanonicalWallFenceShapes.crossIndex(n == 1, e == 1, s == 1, w == 1);
						assertTrue(idx >= 0 && idx < CanonicalWallFenceShapes.CROSS_TABLE_SIZE);
						assertFalse(seen.get(idx), "Duplicate cross index " + idx);
						seen.set(idx);
					}
				}
			}
		}
		assertEquals(CanonicalWallFenceShapes.CROSS_TABLE_SIZE, seen.cardinality());
	}

	@Test
	void memoizesWallAndCrossTablesByDimensionTuple() {
		for (int i = 0; i < 40; i++) {
			assertNotNull(CanonicalWallFenceShapes.wallShapeFunction(16.0F, 14.0F));
			assertNotNull(CanonicalWallFenceShapes.wallShapeFunction(24.0F, 24.0F));
		}
		assertEquals(2, CanonicalWallFenceShapes.wallTableBuilds());

		for (int i = 0; i < 33; i++) {
			assertNotNull(CanonicalWallFenceShapes.crossCollisionShapeFunction(4.0F, 16.0F, 2.0F, 0.0F, 16.0F));
			assertNotNull(CanonicalWallFenceShapes.crossCollisionShapeFunction(4.0F, 24.0F, 2.0F, 0.0F, 24.0F));
		}
		assertEquals(2, CanonicalWallFenceShapes.crossTableBuilds());
	}
}
