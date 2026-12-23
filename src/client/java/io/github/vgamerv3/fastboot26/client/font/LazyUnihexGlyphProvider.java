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
import java.util.function.Supplier;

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
	private final Supplier<ResourceManager> activeManagerSupplier;

	private volatile GlyphProvider delegate;
	private volatile ResourceManager lastFailedManager;
	private volatile boolean closed;

	public LazyUnihexGlyphProvider(
		Identifier hexFile,
		ResourceManager initialResourceManager,
		Loader loader
	) {
		this(hexFile, initialResourceManager, loader, LazyUnihexGlyphProvider::activeMinecraftResourceManager);
	}

	LazyUnihexGlyphProvider(
		Identifier hexFile,
		ResourceManager initialResourceManager,
		Loader loader,
		Supplier<ResourceManager> activeManagerSupplier
	) {
		this.hexFile = hexFile;
		this.initialResourceManager = initialResourceManager;
		this.loader = loader;
		this.activeManagerSupplier = activeManagerSupplier != null ? activeManagerSupplier : () -> null;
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
		if (current != null || this.closed) {
			return current;
		}
		ResourceManager activeManager = this.safeActiveResourceManager();
		if (this.lastFailedManager != null && (activeManager == null || activeManager == this.lastFailedManager)) {
			return null;
		}
		synchronized (this) {
			current = this.delegate;
			if (current != null || this.closed) {
				return current;
			}
			activeManager = this.safeActiveResourceManager();
			if (this.lastFailedManager != null && (activeManager == null || activeManager == this.lastFailedManager)) {
				return null;
			}
			try {
				current = this.loadWithFallback(activeManager);
				this.delegate = current;
				this.lastFailedManager = null;
				return current;
			} catch (Throwable error) {
				// Record the failing ResourceManager so we do not spam retries on the same broken manager,
				// while still recovering cleanly if Minecraft installs a fresh ResourceManager after reload.
				this.lastFailedManager = activeManager != null ? activeManager : this.initialResourceManager;
				LOGGER.warn("FastBoot26: failed to lazily load Unihex font {}", this.hexFile, error);
				return null;
			}
		}
	}

	private GlyphProvider loadWithFallback(ResourceManager activeManager) throws IOException {
		Throwable firstFailure = null;
		if (this.lastFailedManager == null && this.initialResourceManager != null) {
			try {
				return this.loader.load(this.initialResourceManager);
			} catch (Exception ex) {
				// Catch RuntimeException as well (e.g. UncheckedIOException / closed zip filesystem mid-reload).
				firstFailure = ex;
			}
		}
		if (activeManager != null && activeManager != this.initialResourceManager) {
			return this.loader.load(activeManager);
		}
		if (firstFailure instanceof IOException io) {
			throw io;
		}
		if (firstFailure != null) {
			throw new IOException("Initial lazy Unihex load failed: " + this.hexFile, firstFailure);
		}
		throw new IOException("No ResourceManager available for lazy Unihex load: " + this.hexFile);
	}

	private ResourceManager safeActiveResourceManager() {
		try {
			return this.activeManagerSupplier.get();
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static ResourceManager activeMinecraftResourceManager() {
		Minecraft mc = Minecraft.getInstance();
		return mc != null ? mc.getResourceManager() : null;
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
