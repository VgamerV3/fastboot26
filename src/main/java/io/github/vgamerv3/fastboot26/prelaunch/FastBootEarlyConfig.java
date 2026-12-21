package io.github.vgamerv3.fastboot26.prelaunch;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Zero-dependency properties configuration loaded before Mixin application.
 */
public final class FastBootEarlyConfig {
	public static final String FILE_NAME = "fastboot26.properties";

	public static final String KEY_ENABLED = "enabled";
	public static final String KEY_FAST_ZIP_INDEX = "fastZipIndex";
	public static final String KEY_FAST_NATIVE_DIR_CHECK = "fastNativeDirCheck";
	public static final String KEY_ASYNC_CRASH_REPORT_PRELOAD = "asyncCrashReportPreload";
	public static final String KEY_CANONICAL_WALL_FENCE_SHAPES = "canonicalWallFenceShapes";
	public static final String KEY_DEDUPLICATE_BLOCK_STATE_CACHE = "deduplicateBlockStateCache";
	public static final String KEY_SKIP_DEFAULT_VULKAN_PROBE = "skipDefaultVulkanProbe";
	public static final String KEY_SKIP_GL_DUMMY_TEST_WINDOW = "skipGlDummyTestWindow";
	public static final String KEY_KEEP_OPENAL_CONTEXT_ON_RELOAD = "keepOpenAlContextOnReload";
	public static final String KEY_ASYNC_INITIAL_SOUND_INIT = "asyncInitialSoundInit";
	public static final String KEY_LAZY_UNIHEX_FONT = "lazyUnihexFont";
	public static final String KEY_SKIP_FONT_WARMUP = "skipFontWarmup";
	public static final String KEY_STAGE1_FAST_TITLE = "stage1FastTitle";

	private static volatile FastBootEarlyConfig instance;

	private final boolean enabled;
	private final boolean fastZipIndex;
	private final boolean fastNativeDirCheck;
	private final boolean asyncCrashReportPreload;
	private final boolean canonicalWallFenceShapes;
	private final boolean deduplicateBlockStateCache;
	private final boolean skipDefaultVulkanProbe;
	private final boolean skipGlDummyTestWindow;
	private final boolean keepOpenAlContextOnReload;
	private final boolean asyncInitialSoundInit;
	private final boolean lazyUnihexFont;
	private final boolean skipFontWarmup;
	private final boolean stage1FastTitle;

	private FastBootEarlyConfig(Map<String, Boolean> values) {
		this.enabled = values.getOrDefault(KEY_ENABLED, true);
		this.fastZipIndex = values.getOrDefault(KEY_FAST_ZIP_INDEX, true);
		this.fastNativeDirCheck = values.getOrDefault(KEY_FAST_NATIVE_DIR_CHECK, true);
		this.asyncCrashReportPreload = values.getOrDefault(KEY_ASYNC_CRASH_REPORT_PRELOAD, true);
		this.canonicalWallFenceShapes = values.getOrDefault(KEY_CANONICAL_WALL_FENCE_SHAPES, true);
		this.deduplicateBlockStateCache = values.getOrDefault(KEY_DEDUPLICATE_BLOCK_STATE_CACHE, true);
		this.skipDefaultVulkanProbe = values.getOrDefault(KEY_SKIP_DEFAULT_VULKAN_PROBE, true);
		this.skipGlDummyTestWindow = values.getOrDefault(KEY_SKIP_GL_DUMMY_TEST_WINDOW, true);
		this.keepOpenAlContextOnReload = values.getOrDefault(KEY_KEEP_OPENAL_CONTEXT_ON_RELOAD, true);
		this.asyncInitialSoundInit = values.getOrDefault(KEY_ASYNC_INITIAL_SOUND_INIT, true);
		this.lazyUnihexFont = values.getOrDefault(KEY_LAZY_UNIHEX_FONT, true);
		this.skipFontWarmup = values.getOrDefault(KEY_SKIP_FONT_WARMUP, true);
		this.stage1FastTitle = values.getOrDefault(KEY_STAGE1_FAST_TITLE, true);
	}

	public static FastBootEarlyConfig get() {
		FastBootEarlyConfig current = instance;
		if (current != null) {
			return current;
		}
		synchronized (FastBootEarlyConfig.class) {
			if (instance == null) {
				instance = load(defaultConfigPath());
			}
			return instance;
		}
	}

	public static Path defaultConfigPath() {
		try {
			return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
		} catch (Throwable ignored) {
			return Path.of("config", FILE_NAME);
		}
	}

	public static FastBootEarlyConfig load(Path path) {
		Map<String, Boolean> defaults = defaultValues();
		Properties props = new Properties();
		boolean fileExists = Files.isRegularFile(path);
		if (fileExists) {
			try (InputStream in = Files.newInputStream(path)) {
				props.load(in);
			} catch (IOException ignored) {
				// Fall back cleanly to defaults if the file cannot be read.
			}
		}

		boolean needsWrite = !fileExists;
		Map<String, Boolean> resolved = new LinkedHashMap<>(defaults.size());
		for (Map.Entry<String, Boolean> entry : defaults.entrySet()) {
			String key = entry.getKey();
			String raw = props.getProperty(key);
			if (raw == null) {
				resolved.put(key, entry.getValue());
				needsWrite = true;
			} else {
				resolved.put(key, parseBoolean(raw, entry.getValue()));
			}
		}

		if (needsWrite) {
			writeConfig(path, resolved);
		}
		return new FastBootEarlyConfig(resolved);
	}

	private static Map<String, Boolean> defaultValues() {
		Map<String, Boolean> map = new LinkedHashMap<>();
		map.put(KEY_ENABLED, true);
		map.put(KEY_FAST_ZIP_INDEX, true);
		map.put(KEY_FAST_NATIVE_DIR_CHECK, true);
		map.put(KEY_ASYNC_CRASH_REPORT_PRELOAD, true);
		map.put(KEY_CANONICAL_WALL_FENCE_SHAPES, true);
		map.put(KEY_DEDUPLICATE_BLOCK_STATE_CACHE, true);
		map.put(KEY_SKIP_DEFAULT_VULKAN_PROBE, true);
		map.put(KEY_SKIP_GL_DUMMY_TEST_WINDOW, true);
		map.put(KEY_KEEP_OPENAL_CONTEXT_ON_RELOAD, true);
		map.put(KEY_ASYNC_INITIAL_SOUND_INIT, true);
		map.put(KEY_LAZY_UNIHEX_FONT, true);
		map.put(KEY_SKIP_FONT_WARMUP, true);
		map.put(KEY_STAGE1_FAST_TITLE, true);
		return map;
	}

	private static boolean parseBoolean(String raw, boolean fallback) {
		String trimmed = raw.trim();
		if ("true".equalsIgnoreCase(trimmed) || "1".equals(trimmed) || "yes".equalsIgnoreCase(trimmed)) {
			return true;
		}
		if ("false".equalsIgnoreCase(trimmed) || "0".equals(trimmed) || "no".equalsIgnoreCase(trimmed)) {
			return false;
		}
		return fallback;
	}

	private static void writeConfig(Path path, Map<String, Boolean> values) {
		try {
			Path parent = path.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			StringBuilder sb = new StringBuilder(1024);
			sb.append("# FastBoot26 configuration (Fabric 26.3)\n");
			sb.append("# Changes apply on next launch. Delete this file to reset defaults.\n\n");
			for (Map.Entry<String, Boolean> entry : values.entrySet()) {
				sb.append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
			}
			try (OutputStream out = Files.newOutputStream(path)) {
				out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
			}
		} catch (IOException ignored) {
			// Read-only game directory: keep running with in-memory defaults.
		}
	}

	public boolean enabled() {
		return this.enabled;
	}

	public boolean fastZipIndex() {
		return this.enabled && this.fastZipIndex;
	}

	public boolean fastNativeDirCheck() {
		return this.enabled && this.fastNativeDirCheck;
	}

	public boolean asyncCrashReportPreload() {
		return this.enabled && this.asyncCrashReportPreload;
	}

	public boolean canonicalWallFenceShapes() {
		return this.enabled && this.canonicalWallFenceShapes;
	}

	public boolean deduplicateBlockStateCache() {
		return this.enabled && this.deduplicateBlockStateCache;
	}

	public boolean skipDefaultVulkanProbe() {
		return this.enabled && this.skipDefaultVulkanProbe;
	}

	public boolean skipGlDummyTestWindow() {
		return this.enabled && this.skipGlDummyTestWindow;
	}

	public boolean keepOpenAlContextOnReload() {
		return this.enabled && this.keepOpenAlContextOnReload;
	}

	public boolean asyncInitialSoundInit() {
		return this.enabled && this.asyncInitialSoundInit;
	}

	public boolean lazyUnihexFont() {
		return this.enabled && this.lazyUnihexFont;
	}

	public boolean skipFontWarmup() {
		return this.enabled && this.skipFontWarmup;
	}

	public boolean stage1FastTitle() {
		return this.enabled && this.stage1FastTitle;
	}
}
