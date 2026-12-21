package io.github.vgamerv3.fastboot26;

import io.github.vgamerv3.fastboot26.boot.BlockStateCacheDeduplicator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockStateCacheDeduplicatorTest {
	@BeforeEach
	void setUp() {
		BlockStateCacheDeduplicator.resetForTests();
	}

	@AfterEach
	void tearDown() {
		BlockStateCacheDeduplicator.resetForTests();
	}

	@Test
	void deduplicatesStateCachesByShapeIdentity() {
		Object shapeA = new Object();
		Object shapeB = new Object();
		AtomicInteger builds = new AtomicInteger();

		Object first = BlockStateCacheDeduplicator.getOrComputeCache(shapeA, shapeA, () -> "cache-" + builds.incrementAndGet());
		Object second = BlockStateCacheDeduplicator.getOrComputeCache(shapeA, shapeA, () -> "cache-" + builds.incrementAndGet());
		Object third = BlockStateCacheDeduplicator.getOrComputeCache(shapeA, shapeB, () -> "cache-" + builds.incrementAndGet());

		assertSame(first, second);
		assertNotSame(first, third);
		assertEquals(2, builds.get());
		assertEquals(1, BlockStateCacheDeduplicator.cacheHits());
		assertEquals(2, BlockStateCacheDeduplicator.cacheMisses());
		assertEquals(2, BlockStateCacheDeduplicator.cacheSize());
	}

	@Test
	void deduplicatesOcclusionDataByShapeIdentity() {
		Object occShape = new Object();
		AtomicInteger builds = new AtomicInteger();

		var first = BlockStateCacheDeduplicator.getOrComputeOcclusion(
			occShape,
			() -> new BlockStateCacheDeduplicator.OcclusionData<>(false, new String[]{"face-" + builds.incrementAndGet()})
		);
		var second = BlockStateCacheDeduplicator.getOrComputeOcclusion(
			occShape,
			() -> new BlockStateCacheDeduplicator.OcclusionData<>(false, new String[]{"face-" + builds.incrementAndGet()})
		);

		assertSame(first, second);
		assertEquals(1, builds.get());
		assertEquals(1, BlockStateCacheDeduplicator.occlusionHits());
		assertEquals(1, BlockStateCacheDeduplicator.occlusionMisses());
	}

	@Test
	void clearAfterBootstrapReleasesMapsAndPassesThrough() {
		Object shape = new Object();
		BlockStateCacheDeduplicator.getOrComputeCache(shape, shape, Object::new);
		BlockStateCacheDeduplicator.getOrComputeOcclusion(
			shape,
			() -> new BlockStateCacheDeduplicator.OcclusionData<>(true, null)
		);
		assertEquals(1, BlockStateCacheDeduplicator.cacheSize());
		assertEquals(1, BlockStateCacheDeduplicator.occlusionSize());

		BlockStateCacheDeduplicator.clearAfterBootstrap();
		assertFalse(BlockStateCacheDeduplicator.isActive());
		assertEquals(0, BlockStateCacheDeduplicator.cacheSize());
		assertEquals(0, BlockStateCacheDeduplicator.occlusionSize());

		Object a = BlockStateCacheDeduplicator.getOrComputeCache(shape, shape, Object::new);
		Object b = BlockStateCacheDeduplicator.getOrComputeCache(shape, shape, Object::new);
		assertNotSame(a, b);
		assertEquals(0, BlockStateCacheDeduplicator.cacheSize());
	}
}
