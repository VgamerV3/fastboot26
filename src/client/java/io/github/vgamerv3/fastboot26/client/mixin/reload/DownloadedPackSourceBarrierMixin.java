package io.github.vgamerv3.fastboot26.client.mixin.reload;

import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackReloadConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Promotes to full Stage-2 reload when a server pushes a resource pack, so world
 * assets load exactly once with the server resource pack already mounted.
 */
@Mixin(value = DownloadedPackSource.class, priority = 900)
public abstract class DownloadedPackSourceBarrierMixin {
	@Inject(method = "startReload", at = @At("HEAD"))
	private void fastboot26$promoteOnServerPackReload(PackReloadConfig.Callbacks callbacks, CallbackInfo ci) {
		if (!FastBootReloadStage.isStage2Ready()) {
			FastBootReloadStage.beginStage2Reload();
		}
	}
}
