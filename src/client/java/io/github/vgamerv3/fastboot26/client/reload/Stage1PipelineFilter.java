package io.github.vgamerv3.fastboot26.client.reload;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import java.util.ArrayList;
import java.util.List;

/**
 * Filters precompiled render pipelines during Stage-1 boot down to the core UI,
 * Mojang logo, panorama, and blit pipelines. Any other pipeline requested later
 * compiles lazily on first use through {@code PipelineCache.get()}.
 */
public final class Stage1PipelineFilter {
	private Stage1PipelineFilter() {
	}

	public static boolean isCoreStage1Path(String locationPath) {
		if (locationPath == null || locationPath.isEmpty()) {
			return false;
		}
		String path = locationPath.startsWith("pipeline/")
			? locationPath.substring("pipeline/".length())
			: locationPath;
		return path.startsWith("gui")
			|| path.equals("mojang_logo")
			|| path.equals("panorama")
			|| path.equals("blit_depth")
			|| path.endsWith("_blit")
			|| path.equals("animate_sprite_interpolate")
			|| path.equals("integrate_depth")
			|| path.equals("vignette")
			|| path.equals("text")
			|| path.equals("text_grayscale");
	}

	public static List<RenderPipeline> filter(List<RenderPipeline> pipelines) {
		if (pipelines == null || pipelines.isEmpty()) {
			return pipelines;
		}
		List<RenderPipeline> kept = new ArrayList<>(16);
		for (RenderPipeline pipeline : pipelines) {
			if (pipeline != null && pipeline.getLocation() != null
				&& isCoreStage1Path(pipeline.getLocation().getPath())) {
				kept.add(pipeline);
			}
		}
		return kept;
	}
}
