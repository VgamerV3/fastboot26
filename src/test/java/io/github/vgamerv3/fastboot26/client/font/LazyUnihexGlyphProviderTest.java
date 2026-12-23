package io.github.vgamerv3.fastboot26.client.font;

import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.UnbakedGlyph;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class LazyUnihexGlyphProviderTest {
	private static final Identifier HEX_ID = Identifier.fromNamespaceAndPath("minecraft", "font/unifont.zip");

	@Test
	void defersLoadingUntilFirstGlyphLookupAndDelegatesSupportedGlyphsAfterLoad() {
		AtomicInteger loads = new AtomicInteger();
		AtomicInteger closes = new AtomicInteger();
		UnbakedGlyph glyphA = mockGlyph();
		GlyphProvider real = new GlyphProvider() {
			@Override public UnbakedGlyph getGlyph(int codePoint) { return codePoint == 'A' ? glyphA : null; }
			@Override public IntSet getSupportedGlyphs() { return IntSet.of('A'); }
			@Override public void close() { closes.incrementAndGet(); }
		};
		ResourceManager rm = mockResourceManager();
		LazyUnihexGlyphProvider lazy = new LazyUnihexGlyphProvider(HEX_ID, rm, m -> {
			loads.incrementAndGet();
			return real;
		}, () -> rm);

		assertFalse(lazy.isLoaded());
		assertEquals(IntSets.EMPTY_SET, lazy.getSupportedGlyphs());
		assertEquals(0, loads.get());

		assertSame(glyphA, lazy.getGlyph('A'));
		assertTrue(lazy.isLoaded());
		assertEquals(1, loads.get());
		assertEquals(IntSet.of('A'), lazy.getSupportedGlyphs());

		lazy.close();
		assertEquals(1, closes.get());
		assertNull(lazy.getGlyph('A'));
		assertEquals(1, loads.get());
	}

	@Test
	void fallsBackToActiveResourceManagerWhenInitialManagerThrowsRuntimeException() {
		ResourceManager stale = mockResourceManager();
		ResourceManager active = mockResourceManager();
		UnbakedGlyph glyph = mockGlyph();
		GlyphProvider real = new GlyphProvider() {
			@Override public UnbakedGlyph getGlyph(int codePoint) { return glyph; }
			@Override public IntSet getSupportedGlyphs() { return IntSet.of(0x0103); }
		};

		LazyUnihexGlyphProvider lazy = new LazyUnihexGlyphProvider(HEX_ID, stale, rm -> {
			if (rm == stale) {
				throw new IllegalStateException("closed zip filesystem");
			}
			return real;
		}, () -> active);

		assertSame(glyph, lazy.getGlyph(0x0103));
		assertTrue(lazy.isLoaded());
	}

	@Test
	void retriesWhenActiveResourceManagerChangesAfterTransientFailure() {
		ResourceManager broken = mockResourceManager();
		ResourceManager recovered = mockResourceManager();
		AtomicReference<ResourceManager> current = new AtomicReference<>(broken);
		AtomicInteger attempts = new AtomicInteger();
		UnbakedGlyph glyph = mockGlyph();
		GlyphProvider real = new GlyphProvider() {
			@Override public UnbakedGlyph getGlyph(int codePoint) { return glyph; }
			@Override public IntSet getSupportedGlyphs() { return IntSet.of('Z'); }
		};

		LazyUnihexGlyphProvider lazy = new LazyUnihexGlyphProvider(HEX_ID, broken, rm -> {
			attempts.incrementAndGet();
			if (rm == broken) {
				throw new IOException("transient reload error");
			}
			return real;
		}, current::get);

		assertNull(lazy.getGlyph('Z'));
		assertEquals(1, attempts.get());

		// Same failing manager does not spam retries.
		assertNull(lazy.getGlyph('Z'));
		assertEquals(1, attempts.get());

		// Fresh ResourceManager recovers automatically instead of staying permanently tofu.
		current.set(recovered);
		assertSame(glyph, lazy.getGlyph('Z'));
		assertEquals(2, attempts.get());
		assertTrue(lazy.isLoaded());
	}

	private static ResourceManager mockResourceManager() {
		return (ResourceManager) Proxy.newProxyInstance(
			ResourceManager.class.getClassLoader(),
			new Class<?>[]{ResourceManager.class},
			(proxy, method, args) -> null
		);
	}

	private static UnbakedGlyph mockGlyph() {
		return (UnbakedGlyph) Proxy.newProxyInstance(
			UnbakedGlyph.class.getClassLoader(),
			new Class<?>[]{UnbakedGlyph.class},
			(proxy, method, args) -> null
		);
	}
}
