package io.github.vgamerv3.fastboot26.prelaunch;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Early Mixin config plugin that loads {@link FastBootEarlyConfig}, optionally
 * initializes {@link FastZipPackageIndex}, and gates each optimization mixin by
 * its corresponding configuration toggle.
 */
public final class FastBootMixinPlugin implements IMixinConfigPlugin {
	private FastBootEarlyConfig config;

	@Override
	public void onLoad(String mixinPackage) {
		this.config = FastBootEarlyConfig.get();
		if (this.config.fastZipIndex()) {
			FastZipPackageIndex.tryInitializeForClassLoader(FastBootMixinPlugin.class.getClassLoader());
		}
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		FastBootEarlyConfig cfg = this.config != null ? this.config : FastBootEarlyConfig.get();
		if (!cfg.enabled()) {
			return false;
		}

		String simpleName = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
		return switch (simpleName) {
			case "NativeLibrariesBootstrapMixin" -> cfg.fastNativeDirCheck();
			case "MainCrashPreloadMixin" -> cfg.asyncCrashReportPreload();
			case "WallBlockShapesMixin", "CrossCollisionShapesMixin" -> cfg.canonicalWallFenceShapes();
			case "BlockStateInitCacheMixin", "BootstrapCleanupMixin" -> cfg.deduplicateBlockStateCache();
			case "MinecraftVulkanProbeMixin" -> cfg.skipDefaultVulkanProbe();
			case "GlDeviceDummyWindowMixin" -> cfg.skipGlDummyTestWindow();
			case "SoundEngineFastReloadMixin" ->
				cfg.keepOpenAlContextOnReload() || cfg.asyncInitialSoundInit();
			case "UnihexLazyDefinitionMixin", "FontSetLazyUnihexMixin" -> cfg.lazyUnihexFont();
			case "FontManagerWarmupMixin" -> cfg.skipFontWarmup();
			case "AtlasManagerStageMixin",
				"ModelManagerStageMixin",
				"EntityModelSetStageMixin",
				"ShaderManagerStageMixin",
				"ParticleResourcesStageMixin",
				"EquipmentAssetManagerStageMixin",
				"PalettedTextureManagerStageMixin",
				"EntityRenderDispatcherStageMixin",
				"BlockEntityRenderDispatcherStageMixin",
				"MinecraftStageLifecycleMixin",
				"DownloadedPackSourceBarrierMixin",
				"ClientConfigurationBarrierMixin",
				"SelectWorldScreenBarrierMixin",
				"WorldOpenFlowsBarrierMixin",
				"ItemModelResolverBarrierMixin" -> cfg.stage1FastTitle();
			default -> true;
		};
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
