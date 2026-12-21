package io.github.vgamerv3.fastboot26.client.mixin.font;

import com.mojang.blaze3d.font.GlyphProvider;
import io.github.vgamerv3.fastboot26.client.font.LazyUnihexGlyphProvider;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Ensures any {@link LazyUnihexGlyphProvider} matching the active {@link FontOption}
 * filter stays present in {@code activeProviders} in its original priority order
 * even though it reports an empty initial supported-glyph set to stay lazy.
 */
@Mixin(value = FontSet.class, priority = 1100)
public abstract class FontSetLazyUnihexMixin {
	@Shadow private List<GlyphProvider.Conditional> allProviders;
	@Shadow private List<GlyphProvider> activeProviders;

	@Inject(method = "reload(Ljava/util/List;Ljava/util/Set;)V", at = @At("TAIL"))
	private void fastboot26$retainLazyUnihexAfterFullReload(
		List<GlyphProvider.Conditional> providers,
		Set<FontOption> options,
		CallbackInfo ci
	) {
		this.fastboot26$ensureLazyUnihexActive(options);
	}

	@Inject(method = "reload(Ljava/util/Set;)V", at = @At("TAIL"))
	private void fastboot26$retainLazyUnihexAfterOptionReload(
		Set<FontOption> options,
		CallbackInfo ci
	) {
		this.fastboot26$ensureLazyUnihexActive(options);
	}

	@Unique
	private void fastboot26$ensureLazyUnihexActive(Set<FontOption> options) {
		if (this.allProviders == null || this.allProviders.isEmpty()) {
			return;
		}
		boolean hasLazy = false;
		for (GlyphProvider.Conditional conditional : this.allProviders) {
			if (conditional.provider() instanceof LazyUnihexGlyphProvider && conditional.filter().apply(options)) {
				hasLazy = true;
				break;
			}
		}
		if (!hasLazy) {
			return;
		}

		IdentityHashMap<GlyphProvider, Boolean> present = new IdentityHashMap<>(
			this.activeProviders != null ? this.activeProviders.size() + 2 : 4
		);
		if (this.activeProviders != null) {
			for (GlyphProvider provider : this.activeProviders) {
				present.put(provider, Boolean.TRUE);
			}
		}

		List<GlyphProvider> merged = new ArrayList<>(this.allProviders.size());
		boolean changed = false;
		for (GlyphProvider.Conditional conditional : this.allProviders) {
			if (!conditional.filter().apply(options)) {
				continue;
			}
			GlyphProvider provider = conditional.provider();
			if (present.containsKey(provider)) {
				merged.add(provider);
			} else if (provider instanceof LazyUnihexGlyphProvider) {
				merged.add(provider);
				changed = true;
			}
		}
		if (changed) {
			this.activeProviders = List.copyOf(merged);
		}
	}
}
