package io.github.vgamerv3.fastboot26.client.reload;

import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Constructs a valid 16x16 {@link SpriteLoader.Preparations} backed by
 * {@link MissingTextureAtlasSprite} for non-GUI atlases during Stage-1 boot.
 */
public final class Stage1StubAtlas {
	private Stage1StubAtlas() {
	}

	public static SpriteLoader.Preparations create(Identifier atlasLocation) {
		SpriteContents contents = MissingTextureAtlasSprite.create();
		int width = contents.width();
		int height = contents.height();
		TextureAtlasSprite missing = new StubSprite(atlasLocation, contents, width, height);
		Map<Identifier, TextureAtlasSprite> regions = new HashMap<>();
		regions.put(MissingTextureAtlasSprite.getLocation(), missing);
		return new SpriteLoader.Preparations(
			width,
			height,
			0,
			missing,
			regions,
			CompletableFuture.completedFuture(null)
		);
	}

	private static final class StubSprite extends TextureAtlasSprite {
		StubSprite(Identifier atlasLocation, SpriteContents contents, int width, int height) {
			super(atlasLocation, contents, width, height, 0, 0, 0);
		}
	}
}
