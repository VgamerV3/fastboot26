package io.github.vgamerv3.fastboot26;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.vgamerv3.fastboot26.client.reload.Stage1PipelineFilter;
import net.minecraft.client.renderer.RenderPipelines;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Stage1PipelineFilterTest {
	@Test
	void keepsCoreTitleAndUiPipelines() {
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_invert"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_text_highlight"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_textured"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_textured_premultiplied_alpha"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_opaque_textured_background"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_nausea_overlay"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_text"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/gui_text_grayscale"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/mojang_logo"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/panorama"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/blit_depth"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/entity_outline_blit"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/tracy_blit"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/animate_sprite_blit"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/animate_sprite_interpolate"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/integrate_depth"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/vignette"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/text"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/text_grayscale"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/text_see_through"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/text_polygon_offset"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/text_grayscale_see_through"));
		assertTrue(Stage1PipelineFilter.isCoreStage1Path("pipeline/text_grayscale_polygon_offset"));
	}

	@Test
	void defersWorldAndOitRenderingPipelines() {
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/solid_terrain"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/entity_cutout"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/clouds"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/weather"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/end_portal"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/opaque_particle"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/blit_depth_bounds"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/blit_depth_during_depth_bounds"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path("pipeline/oit_composite"));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path(""));
		assertFalse(Stage1PipelineFilter.isCoreStage1Path(null));
	}

	@Test
	void filtersRealMc263RequiredPipelinesKeepingAllUiAndTitlePipelines() {
		List<RenderPipeline> allRequired = RenderPipelines.requiredPipelines();
		List<RenderPipeline> kept = Stage1PipelineFilter.filter(allRequired);
		Set<String> keptPaths = kept.stream()
			.map(p -> p.getLocation().getPath())
			.collect(Collectors.toSet());

		assertTrue(kept.size() < allRequired.size(), "Stage-1 should filter out world pipelines");
		for (String requiredUiPath : List.of(
			"pipeline/gui",
			"pipeline/gui_invert",
			"pipeline/gui_text_highlight",
			"pipeline/gui_textured",
			"pipeline/gui_textured_premultiplied_alpha",
			"pipeline/gui_opaque_textured_background",
			"pipeline/gui_text",
			"pipeline/gui_text_grayscale",
			"pipeline/mojang_logo",
			"pipeline/panorama",
			"pipeline/blit_depth",
			"pipeline/entity_outline_blit",
			"pipeline/tracy_blit",
			"pipeline/animate_sprite_blit",
			"pipeline/animate_sprite_interpolate",
			"pipeline/integrate_depth",
			"pipeline/vignette",
			"pipeline/text",
			"pipeline/text_grayscale",
			"pipeline/text_see_through",
			"pipeline/text_polygon_offset"
		)) {
			assertTrue(keptPaths.contains(requiredUiPath), "Missing core Stage-1 pipeline: " + requiredUiPath);
		}
		assertFalse(keptPaths.contains("pipeline/solid_terrain"));
		assertFalse(keptPaths.contains("pipeline/blit_depth_bounds"));
	}
}
