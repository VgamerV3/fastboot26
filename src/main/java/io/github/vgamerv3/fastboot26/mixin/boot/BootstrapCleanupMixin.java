package io.github.vgamerv3.fastboot26.mixin.boot;

import io.github.vgamerv3.fastboot26.boot.BlockStateCacheDeduplicator;
import net.minecraft.server.Bootstrap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Bootstrap.class)
public abstract class BootstrapCleanupMixin {
	@Inject(method = "bootStrap", at = @At("TAIL"))
	private static void fastboot26$releaseBootstrapDedupMaps(CallbackInfo ci) {
		BlockStateCacheDeduplicator.clearAfterBootstrap();
	}
}
