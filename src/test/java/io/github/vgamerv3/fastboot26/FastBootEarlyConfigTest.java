package io.github.vgamerv3.fastboot26;

import io.github.vgamerv3.fastboot26.prelaunch.FastBootEarlyConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FastBootEarlyConfigTest {
	@Test
	void createsDefaultConfigWithAllSafeTogglesEnabled(@TempDir Path tempDir) {
		Path cfgPath = tempDir.resolve(FastBootEarlyConfig.FILE_NAME);
		FastBootEarlyConfig cfg = FastBootEarlyConfig.load(cfgPath);

		assertTrue(Files.isRegularFile(cfgPath));
		assertTrue(cfg.enabled());
		assertTrue(cfg.fastZipIndex());
		assertTrue(cfg.fastNativeDirCheck());
		assertTrue(cfg.asyncCrashReportPreload());
		assertTrue(cfg.canonicalWallFenceShapes());
		assertTrue(cfg.deduplicateBlockStateCache());
		assertTrue(cfg.skipDefaultVulkanProbe());
		assertTrue(cfg.skipGlDummyTestWindow());
		assertTrue(cfg.keepOpenAlContextOnReload());
		assertTrue(cfg.asyncInitialSoundInit());
		assertTrue(cfg.lazyUnihexFont());
		assertTrue(cfg.skipFontWarmup());
		assertTrue(cfg.stage1FastTitle());
	}

	@Test
	void masterSwitchDisablesAllOptimizations(@TempDir Path tempDir) throws IOException {
		Path cfgPath = tempDir.resolve(FastBootEarlyConfig.FILE_NAME);
		Files.writeString(cfgPath, "enabled=false\nstage1FastTitle=true\n", StandardCharsets.UTF_8);

		FastBootEarlyConfig cfg = FastBootEarlyConfig.load(cfgPath);
		assertFalse(cfg.enabled());
		assertFalse(cfg.fastZipIndex());
		assertFalse(cfg.fastNativeDirCheck());
		assertFalse(cfg.asyncCrashReportPreload());
		assertFalse(cfg.canonicalWallFenceShapes());
		assertFalse(cfg.deduplicateBlockStateCache());
		assertFalse(cfg.skipDefaultVulkanProbe());
		assertFalse(cfg.skipGlDummyTestWindow());
		assertFalse(cfg.keepOpenAlContextOnReload());
		assertFalse(cfg.asyncInitialSoundInit());
		assertFalse(cfg.lazyUnihexFont());
		assertFalse(cfg.skipFontWarmup());
		assertFalse(cfg.stage1FastTitle());
	}

	@Test
	void preservesUserOverridesAndBackfillsMissingKeys(@TempDir Path tempDir) throws IOException {
		Path cfgPath = tempDir.resolve(FastBootEarlyConfig.FILE_NAME);
		Files.writeString(
			cfgPath,
			"stage1FastTitle=false\nlazyUnihexFont=no\nskipFontWarmup=notabool\n",
			StandardCharsets.UTF_8
		);

		FastBootEarlyConfig cfg = FastBootEarlyConfig.load(cfgPath);
		assertTrue(cfg.enabled());
		assertFalse(cfg.stage1FastTitle());
		assertFalse(cfg.lazyUnihexFont());
		assertTrue(cfg.skipFontWarmup());
		assertTrue(cfg.canonicalWallFenceShapes());

		String rewritten = Files.readString(cfgPath, StandardCharsets.UTF_8);
		assertTrue(rewritten.contains("stage1FastTitle=false"));
		assertTrue(rewritten.contains("lazyUnihexFont=false"));
		assertTrue(rewritten.contains("canonicalWallFenceShapes=true"));
	}
}
