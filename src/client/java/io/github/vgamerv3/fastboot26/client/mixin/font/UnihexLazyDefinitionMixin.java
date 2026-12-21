package io.github.vgamerv3.fastboot26.client.mixin.font;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphProvider;
import io.github.vgamerv3.fastboot26.client.font.LazyUnihexGlyphProvider;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * Defers reading and parsing Unihex zip archives until a codepoint lookup actually
 * misses earlier bitmap font providers. Runs at priority 900 so downstream Unihex
 * caches remain compatible when the provider is eventually realized.
 */
@Mixin(value = UnihexProvider.Definition.class, priority = 900)
public abstract class UnihexLazyDefinitionMixin {
	@Shadow @Final private Identifier hexFile;

	@WrapMethod(method = "load")
	private GlyphProvider fastboot26$createLazyUnihexProvider(
		ResourceManager resourceManager,
		Operation<GlyphProvider> original
	) throws IOException {
		if (resourceManager == null) {
			return original.call((Object) null);
		}
		if (resourceManager.getResource(this.hexFile).isEmpty()) {
			throw new FileNotFoundException("Unihex font file not found: " + this.hexFile);
		}
		return new LazyUnihexGlyphProvider(
			this.hexFile,
			resourceManager,
			rm -> original.call(rm)
		);
	}
}
