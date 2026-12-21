package io.github.vgamerv3.fastboot26.client.mixin.font;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphProvider;
import io.github.vgamerv3.fastboot26.client.font.LazyUnihexGlyphProvider;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Ensures any {@link LazyUnihexGlyphProvider} matching the active {@link FontOption}
 * filter stays present in {@code activeProviders} in its original priority order
 * even though it reports an empty initial supported-glyph set to stay lazy.
 * Priority 1500 {@code @WrapMethod} runs outer to default-priority (1000) preselected
 * font reload wrappers so lazy Unihex providers are retained even when vanilla
 * {@code FontSet.reload} is bypassed.
 */
@Mixin(value = FontSet.class, priority = 1500)
public abstract class FontSetLazyUnihexMixin {
	@Shadow private List<GlyphProvider.Conditional> allProviders;
	@Shadow private List<GlyphProvider> activeProviders;

	@WrapMethod(method = "reload(Ljava/util/List;Ljava/util/Set;)V")
	private void fastboot26$retainLazyUnihexAfterFullReload(
		List<GlyphProvider.Conditional> providers,
		Set<FontOption> options,
		Operation<Void> original
	) {
		original.call(providers, options);
		this.fastboot26$ensureLazyUnihexActive(options);
	}

	@WrapMethod(method = "reload(Ljava/util/Set;)V")
	private void fastboot26$retainLazyUnihexAfterOptionReload(
		Set<FontOption> options,
		Operation<Void> original
	) {
		original.call(options);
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
