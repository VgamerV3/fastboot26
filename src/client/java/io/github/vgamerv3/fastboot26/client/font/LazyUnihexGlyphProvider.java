package io.github.vgamerv3.fastboot26.client.font;

import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.UnbakedGlyph;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import java.io.IOException;

/**
 * Defers reading and parsing {@code unifont.zip} until a codepoint lookup actually
 * misses earlier bitmap font providers.
 */
public final class LazyUnihexGlyphProvider implements GlyphProvider {
	@FunctionalInterface
	public interface Loader {
		GlyphProvider load(ResourceManager manager) throws IOException;
	}

	private static final Logger LOGGER = LogUtils.getLogger();

	private final Identifier hexFile;
	private final ResourceManager initialResourceManager;
	private final Loader loader;

	private volatile GlyphProvider delegate;
	private volatile boolean failed;
	private volatile boolean closed;

	public LazyUnihexGlyphProvider(
		Identifier hexFile,
		ResourceManager initialResourceManager,
		Loader loader
	) {
		this.hexFile = hexFile;
		this.initialResourceManager = initialResourceManager;
		this.loader = loader;
	}

	@Override
	public UnbakedGlyph getGlyph(int codePoint) {
		GlyphProvider loaded = this.ensureLoaded();
		return loaded != null ? loaded.getGlyph(codePoint) : null;
	}

	@Override
	public IntSet getSupportedGlyphs() {
		GlyphProvider loaded = this.delegate;
		return loaded != null ? loaded.getSupportedGlyphs() : IntSets.EMPTY_SET;
	}

	public boolean isLoaded() {
		return this.delegate != null;
	}

	private GlyphProvider ensureLoaded() {
		GlyphProvider current = this.delegate;
		if (current != null || this.failed || this.closed) {
			return current;
		}
		synchronized (this) {
			current = this.delegate;
			if (current != null || this.failed || this.closed) {
				return current;
			}
			try {
				current = this.loadWithFallback();
				this.delegate = current;
				return current;
			} catch (Throwable error) {
				this.failed = true;
				LOGGER.warn("FastBoot26: failed to lazily load Unihex font {}", this.hexFile, error);
				return null;
			}
		}
	}

	private GlyphProvider loadWithFallback() throws IOException {
		IOException firstFailure = null;
		if (this.initialResourceManager != null) {
			try {
				return this.loader.load(this.initialResourceManager);
			} catch (IOException ex) {
				firstFailure = ex;
			}
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.getResourceManager() != null && mc.getResourceManager() != this.initialResourceManager) {
			return this.loader.load(mc.getResourceManager());
		}
		if (firstFailure != null) {
			throw firstFailure;
		}
		throw new IOException("No ResourceManager available for lazy Unihex load: " + this.hexFile);
	}

	@Override
	public void close() {
		this.closed = true;
		synchronized (this) {
			GlyphProvider loaded = this.delegate;
			this.delegate = null;
			if (loaded != null) {
				loaded.close();
			}
		}
	}
}
