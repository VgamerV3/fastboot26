package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.server.DownloadedPackSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.CompletableFuture;

/**
 * Promotes to full Stage-2 reload when a server pushes a resource pack and attaches
 * the reload future so world entry barriers wait for the server pack reload to finish.
 */
@Mixin(value = DownloadedPackSource.class, priority = 1500)
public abstract class DownloadedPackSourceBarrierMixin {
	@WrapOperation(
		method = "startReload",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/Minecraft;reloadResourcePacks()Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private CompletableFuture<Void> fastboot26$promoteOnServerPackReload(
		Minecraft minecraft,
		Operation<CompletableFuture<Void>> original
	) {
		if (!FastBootReloadStage.isStage2Ready()) {
			FastBootReloadStage.beginStage2Reload();
		}
		CompletableFuture<Void> future = original.call(minecraft);
		if (!FastBootReloadStage.isStage2Ready()) {
			FastBootReloadStage.attachReloadCompletion(future);
		}
		return future;
	}
}
