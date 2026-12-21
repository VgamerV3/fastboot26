package io.github.vgamerv3.fastboot26.client.mixin.reload;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.vgamerv3.fastboot26.prelaunch.FastBootEarlyConfig;
import io.github.vgamerv3.fastboot26.state.FastBootReloadStage;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.util.Unit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Arms Stage-1 FastTitle for the initial boot resource reload, advances the stage
 * on reload completion, promotes manual reloads to full Stage-2, and guards
 * {@code selfTest()} while lightweight Stage-1 models are active.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftStageLifecycleMixin {
	@WrapOperation(
		method = "<init>",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/server/packs/resources/ReloadableResourceManager;createReload(Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;Ljava/util/concurrent/CompletableFuture;Ljava/util/List;)Lnet/minecraft/server/packs/resources/ReloadInstance;"
		)
	)
	private ReloadInstance fastboot26$armStage1BeforeInitialReload(
		ReloadableResourceManager resourceManager,
		Executor backgroundExecutor,
		Executor gameExecutor,
		CompletableFuture<Unit> initialTask,
		List<PackResources> packs,
		Operation<ReloadInstance> original
	) {
		FastBootReloadStage.armInitialBoot(FastBootEarlyConfig.get().stage1FastTitle());
		return original.call(resourceManager, backgroundExecutor, gameExecutor, initialTask, packs);
	}

	@Inject(method = "onResourceLoadFinished", at = @At("HEAD"))
	private void fastboot26$advanceReloadStage(@Coerce Object gameLoadCookie, CallbackInfo ci) {
		FastBootReloadStage.onResourceReloadFinished();
	}

	@Inject(method = "selfTest", at = @At("HEAD"), cancellable = true)
	private void fastboot26$skipSelfTestInStage1(CallbackInfo ci) {
		if (!FastBootReloadStage.isStage2Ready()) {
			ci.cancel();
		}
	}

	@Inject(
		method = "reloadResourcePacks(ZLnet/minecraft/client/GameLoadCookie;)Ljava/util/concurrent/CompletableFuture;",
		at = @At("HEAD")
	)
	private void fastboot26$promoteManualReloadToStage2(
		boolean isErrorRecovery,
		@Coerce Object cookie,
		CallbackInfoReturnable<CompletableFuture<Void>> cir
	) {
		if (isErrorRecovery) {
			FastBootReloadStage.beginErrorRecoveryReload();
			return;
		}
		if (!FastBootReloadStage.isStage2Ready()) {
			FastBootReloadStage.beginStage2Reload();
		}
	}

	@Inject(
		method = "reloadResourcePacks(ZLnet/minecraft/client/GameLoadCookie;)Ljava/util/concurrent/CompletableFuture;",
		at = @At("RETURN")
	)
	private void fastboot26$attachStage2ReloadCompletion(
		boolean isErrorRecovery,
		@Coerce Object cookie,
		CallbackInfoReturnable<CompletableFuture<Void>> cir
	) {
		if (!FastBootReloadStage.isStage2Ready() && FastBootReloadStage.isPromotionPending()) {
			FastBootReloadStage.attachReloadCompletion(cir.getReturnValue());
		}
	}

	@Inject(method = "abortResourcePackRecovery", at = @At("HEAD"))
	private void fastboot26$unblockPromotionOnRecoveryAbort(CallbackInfo ci) {
		if (!FastBootReloadStage.isStage2Ready()) {
			FastBootReloadStage.completeStage2Exceptionally(null);
		}
	}
}
