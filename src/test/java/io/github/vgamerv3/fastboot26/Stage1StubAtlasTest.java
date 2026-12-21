package io.github.vgamerv3.fastboot26;

import io.github.vgamerv3.fastboot26.client.reload.Stage1StubAtlas;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Stage1StubAtlasTest {
	@Test
	void createsValidMutable16x16StubAtlasPreparations() {
		SpriteLoader.Preparations prep = Stage1StubAtlas.create(AtlasIds.BLOCKS);

		assertNotNull(prep);
		assertEquals(16, prep.width());
		assertEquals(16, prep.height());
		assertEquals(0, prep.mipLevel());
		assertNotNull(prep.missing());
		assertTrue(prep.readyForUpload().isDone());
		assertTrue(prep.regions().containsKey(MissingTextureAtlasSprite.getLocation()));

		// Downstream mods (for example Fabric API or atlas enhancers) may mutate regions().
		Identifier synthetic = Identifier.fromNamespaceAndPath("fastboot26", "test_sprite");
		assertDoesNotThrow(() -> prep.regions().put(synthetic, prep.missing()));
		assertTrue(prep.regions().containsKey(synthetic));
		assertDoesNotThrow(() -> prep.regions().remove(synthetic));
	}
}
