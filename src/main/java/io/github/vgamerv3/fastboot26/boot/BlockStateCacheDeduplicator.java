package io.github.vgamerv3.fastboot26.boot;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Deduplicates {@code BlockStateBase.Cache} instances by {@code (collisionShape, supportShape)}
 * identity and occlusion face arrays by {@code occlusionShape} identity during bootstrap.
 * Cleared cleanly once {@code Bootstrap.bootStrap()} completes so no temporary maps remain
 * pinned in memory during gameplay.
 */
public final class BlockStateCacheDeduplicator {
	private static final ConcurrentHashMap<ShapePairKey, Object> CACHE_MAP = new ConcurrentHashMap<>(1024);
	private static final ConcurrentHashMap<IdentityShapeKey, OcclusionData<?>> OCCLUSION_MAP = new ConcurrentHashMap<>(1024);

	private static final AtomicInteger CACHE_HITS = new AtomicInteger();
	private static final AtomicInteger CACHE_MISSES = new AtomicInteger();
	private static final AtomicInteger OCCLUSION_HITS = new AtomicInteger();
	private static final AtomicInteger OCCLUSION_MISSES = new AtomicInteger();

	private static volatile boolean active = true;

	private BlockStateCacheDeduplicator() {
	}

	public record OcclusionData<S>(boolean solidRender, S[] faceShapes) {
	}

	@SuppressWarnings("unchecked")
	public static <T> T getOrComputeCache(Object collisionShape, Object supportShape, Supplier<T> factory) {
		if (!active || collisionShape == null || supportShape == null) {
			return factory.get();
		}
		ShapePairKey key = new ShapePairKey(collisionShape, supportShape);
		Object existing = CACHE_MAP.get(key);
		if (existing != null) {
			CACHE_HITS.incrementAndGet();
			return (T) existing;
		}
		CACHE_MISSES.incrementAndGet();
		T created = factory.get();
		if (created != null && active) {
			Object raced = CACHE_MAP.putIfAbsent(key, created);
			if (raced != null) {
				return (T) raced;
			}
		}
		return created;
	}

	@SuppressWarnings("unchecked")
	public static <S> OcclusionData<S> getOrComputeOcclusion(Object occlusionShape, Supplier<OcclusionData<S>> factory) {
		if (!active || occlusionShape == null) {
			return factory.get();
		}
		IdentityShapeKey key = new IdentityShapeKey(occlusionShape);
		OcclusionData<?> existing = OCCLUSION_MAP.get(key);
		if (existing != null) {
			OCCLUSION_HITS.incrementAndGet();
			return (OcclusionData<S>) existing;
		}
		OCCLUSION_MISSES.incrementAndGet();
		OcclusionData<S> created = factory.get();
		if (created != null && active) {
			OcclusionData<?> raced = OCCLUSION_MAP.putIfAbsent(key, created);
			if (raced != null) {
				return (OcclusionData<S>) raced;
			}
		}
		return created;
	}

	/**
	 * Releases temporary bootstrap deduplication maps at the end of {@code Bootstrap.bootStrap()}.
	 */
	public static void clearAfterBootstrap() {
		active = false;
		CACHE_MAP.clear();
		OCCLUSION_MAP.clear();
	}

	public static void resetForTests() {
		active = true;
		CACHE_MAP.clear();
		OCCLUSION_MAP.clear();
		CACHE_HITS.set(0);
		CACHE_MISSES.set(0);
		OCCLUSION_HITS.set(0);
		OCCLUSION_MISSES.set(0);
	}

	public static boolean isActive() {
		return active;
	}

	public static int cacheSize() {
		return CACHE_MAP.size();
	}

	public static int occlusionSize() {
		return OCCLUSION_MAP.size();
	}

	public static int cacheHits() {
		return CACHE_HITS.get();
	}

	public static int cacheMisses() {
		return CACHE_MISSES.get();
	}

	public static int occlusionHits() {
		return OCCLUSION_HITS.get();
	}

	public static int occlusionMisses() {
		return OCCLUSION_MISSES.get();
	}

	private static final class ShapePairKey {
		private final Object collision;
		private final Object support;
		private final int hash;

		ShapePairKey(Object collision, Object support) {
			this.collision = collision;
			this.support = support;
			this.hash = 31 * System.identityHashCode(collision) + System.identityHashCode(support);
		}

		@Override
		public int hashCode() {
			return this.hash;
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj) {
				return true;
			}
			if (!(obj instanceof ShapePairKey other)) {
				return false;
			}
			return this.collision == other.collision && this.support == other.support;
		}
	}

	private static final class IdentityShapeKey {
		private final Object shape;
		private final int hash;

		IdentityShapeKey(Object shape) {
			this.shape = shape;
			this.hash = System.identityHashCode(shape);
		}

		@Override
		public int hashCode() {
			return this.hash;
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj) {
				return true;
			}
			return obj instanceof IdentityShapeKey other && this.shape == other.shape;
		}
	}
}
