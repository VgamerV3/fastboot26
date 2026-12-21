package io.github.vgamerv3.fastboot26;

import io.github.vgamerv3.fastboot26.client.reload.Stage1PipelineFilter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Stage1PipelineFilterTest {
	@Test
	void keepsCoreTitleAndUiPipelines() {
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_textured"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_text"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_text_grayscale"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/mojang_logo"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/panorama"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/blit_depth"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/animate_sprite_blit"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/vignette"));
	}

	@Test
	void defersWorldRenderingPipelines() {
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/solid_terrain"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/entity_cutout"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/clouds"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/weather"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/end_portal"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/opaque_particle"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path(""));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path(null));
	}
}
