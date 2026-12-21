package io.github.vgamerv3.fastboot26.client.mixin.font;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphProvider;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

/**
 * Skips the 65,536-iteration {@code Lists.reverse(providers)} and discarded
 * {@code getGlyph()} warmup loop in {@code FontManager.finalizeProviderLoading}
 * while preserving insertion of the fallback provider at index 0.
 */
@Mixin(value = FontManager.class, priority = 900)
public abstract class FontManagerWarmupMixin {
	@WrapMethod(method = "finalizeProviderLoading")
	private void fastboot26$skipDiscardedGlyphWarmup(
		List<GlyphProvider.Conditional> providers,
		GlyphProvider.Conditional fallback,
		Operation<Void> original
	) {
		providers.add(0, fallback);
	}
}
