package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.vgamerv3.fastboot26.client.reload.Stage1StubAtlas;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.data.AtlasIds;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * During Stage-1 boot, stitches {@link AtlasIds#GUI} normally and returns a valid
 * 16x16 {@code MissingTextureAtlasSprite} stub for the remaining 11 world atlases.
 * Priority 1500 makes this {@code @WrapMethod} outer to default-priority (1000)
 * atlas reuse caches so Stage-1 stub atlases are never cached across reloads.
 */
@Mixin(value = AtlasManager.AtlasEntry.class, priority = 1500)
public abstract class AtlasManagerStageMixin {
	@Shadow @Final private TextureAtlas atlas;
	@Shadow @Final private AtlasManager.AtlasConfig config;

	@WrapMethod(method = "scheduleLoad")
	private CompletableFuture<SpriteLoader.Preparations> fastboot26$stubNonGuiAtlasesInStage1(
		ResourceManager resourceManager,
		Executor executor,
		int mipLevel,
		Operation<CompletableFuture<SpriteLoader.Preparations>> original
	) {
		if (FastBootReloadStage.isStage1Reloading()
			&& this.config != null
			&& !AtlasIds.GUI.equals(this.config.definitionLocation())) {
			return CompletableFuture.completedFuture(Stage1StubAtlas.create(this.atlas.location()));
		}
		return original.call(resourceManager, executor, mipLevel);
	}
}
