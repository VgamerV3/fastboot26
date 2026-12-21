package io.github.vgamerv3.fastboot26.client.mixin.audio;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.audio.Library;
import com.mojang.blaze3d.audio.Listener;
import io.github.vgamerv3.fastboot26.prelaunch.FastBootEarlyConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Options;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Keeps the live OpenAL device and context open across resource pack reloads when
 * the audio device and directional audio setting have not changed, and optionally
 * runs initial {@link Library#init} asynchronously behind a readiness guard.
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineFastReloadMixin {
	@Shadow private boolean loaded;
	@Shadow @Final private Options options;
	@Shadow @Final private Library library;
	@Shadow @Final private Listener listener;
	@Shadow @Final private SoundBufferLibrary soundBuffers;
	@Shadow @Final private List<Sound> preloadQueue;

	@Shadow public abstract void stopAll();
	@Shadow private boolean shouldChangeDevice() {
		throw new AssertionError();
	}

	@Unique private volatile boolean fastboot26$hasInitializedOnce;
	@Unique private volatile boolean fastboot26$deviceChangePending;
	@Unique private volatile CompletableFuture<Void> fastboot26$asyncInitFuture;
	@Unique private String fastboot26$lastSoundDevice;
	@Unique private Boolean fastboot26$lastDirectionalAudio;
	@Unique private boolean fastboot26$keptContextThisReload;

	@Inject(method = "shouldChangeDevice", at = @At("RETURN"))
	private void fastboot26$recordDeviceChange(CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()) {
			this.fastboot26$deviceChangePending = true;
		}
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void fastboot26$skipTickWhileAsyncInitRuns(boolean isGamePaused, CallbackInfo ci) {
		if (this.fastboot26$isAsyncInitRunning()) {
			ci.cancel();
		}
	}

	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void fastboot26$skipPlayWhileAsyncInitRuns(
		SoundInstance sound,
		CallbackInfoReturnable<SoundEngine.PlayResult> cir
	) {
		if (this.fastboot26$isAsyncInitRunning()) {
			cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		}
	}

	@Inject(method = "playDelayed", at = @At("HEAD"), cancellable = true)
	private void fastboot26$skipPlayDelayedWhileAsyncInitRuns(
		SoundInstance sound,
		int delay,
		CallbackInfo ci
	) {
		if (this.fastboot26$isAsyncInitRunning()) {
			ci.cancel();
		}
	}

	@Inject(method = "refreshCategoryVolume", at = @At("HEAD"), cancellable = true)
	private void fastboot26$skipRefreshVolumeWhileAsyncInitRuns(SoundSource source, CallbackInfo ci) {
		if (this.fastboot26$isAsyncInitRunning()) {
			ci.cancel();
		}
	}

	@Inject(method = "updateSource", at = @At("HEAD"), cancellable = true)
	private void fastboot26$skipUpdateSourceWhileAsyncInitRuns(Camera camera, CallbackInfo ci) {
		if (this.fastboot26$isAsyncInitRunning()) {
			ci.cancel();
		}
	}

	@Inject(method = "stopAll", at = @At("HEAD"), cancellable = true)
	private void fastboot26$skipStopAllWhileAsyncInitRuns(CallbackInfo ci) {
		if (this.fastboot26$isAsyncInitRunning()) {
			ci.cancel();
		}
	}

	@Inject(method = "requestPreload", at = @At("HEAD"), cancellable = true)
	private void fastboot26$skipPreloadQueueRaceWhileAsyncInitRuns(Sound sound, CallbackInfo ci) {
		if (this.fastboot26$isAsyncInitRunning()) {
			ci.cancel();
		}
	}

	@Inject(method = "destroy", at = @At("HEAD"))
	private void fastboot26$awaitAsyncInitBeforeDestroy(CallbackInfo ci) {
		this.fastboot26$awaitAsyncInit();
	}

	@Inject(method = "emergencyShutdown", at = @At("HEAD"))
	private void fastboot26$awaitAsyncInitBeforeEmergencyShutdown(CallbackInfo ci) {
		this.fastboot26$awaitAsyncInit();
	}

	@Unique
	private boolean fastboot26$isAsyncInitRunning() {
		CompletableFuture<Void> initFuture = this.fastboot26$asyncInitFuture;
		return initFuture != null && !initFuture.isDone();
	}

	@WrapMethod(method = "loadLibrary")
	private void fastboot26$wrapLoadLibrary(Operation<Void> original) {
		FastBootEarlyConfig cfg = FastBootEarlyConfig.get();
		if (cfg.asyncInitialSoundInit() && !this.loaded && !this.fastboot26$hasInitializedOnce) {
			this.fastboot26$hasInitializedOnce = true;
			this.fastboot26$asyncInitFuture = CompletableFuture.runAsync(() -> {
				original.call();
				this.fastboot26$captureAudioConfig();
			}, Util.ioPool());
			return;
		}
		this.fastboot26$hasInitializedOnce = true;
		original.call();
		this.fastboot26$captureAudioConfig();
	}

	@WrapOperation(
		method = "reload",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/sounds/SoundEngine;destroy()V"
		)
	)
	private void fastboot26$keepContextInsteadOfDestroy(SoundEngine instance, Operation<Void> original) {
		this.fastboot26$awaitAsyncInit();
		this.fastboot26$keptContextThisReload = false;
		if (FastBootEarlyConfig.get().keepOpenAlContextOnReload()
			&& this.loaded
			&& !this.fastboot26$needsDeviceReopen()) {
			this.stopAll();
			this.soundBuffers.clear();
			this.listener.reset();
			this.fastboot26$keptContextThisReload = true;
			return;
		}
		original.call(instance);
	}

	@WrapOperation(
		method = "reload",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/sounds/SoundEngine;loadLibrary()V"
		)
	)
	private void fastboot26$skipReinitWhenContextKept(SoundEngine instance, Operation<Void> original) {
		if (this.fastboot26$keptContextThisReload) {
			this.fastboot26$keptContextThisReload = false;
			this.soundBuffers.preload(this.preloadQueue).thenRun(this.preloadQueue::clear);
			return;
		}
		original.call(instance);
	}

	@Unique
	private boolean fastboot26$needsDeviceReopen() {
		if (this.fastboot26$deviceChangePending) {
			return true;
		}
		String currentDevice = this.options.soundDevice().get();
		boolean currentDirectional = this.options.directionalAudio().get();
		if (!Objects.equals(currentDevice, this.fastboot26$lastSoundDevice)
			|| !Objects.equals(currentDirectional, this.fastboot26$lastDirectionalAudio)) {
			return true;
		}
		if (this.library.isCurrentDeviceDisconnected()) {
			return true;
		}
		return this.shouldChangeDevice();
	}

	@Unique
	private void fastboot26$captureAudioConfig() {
		if (this.loaded) {
			this.fastboot26$lastSoundDevice = this.options.soundDevice().get();
			this.fastboot26$lastDirectionalAudio = this.options.directionalAudio().get();
			this.fastboot26$deviceChangePending = false;
		}
	}

	@Unique
	private void fastboot26$awaitAsyncInit() {
		CompletableFuture<Void> initFuture = this.fastboot26$asyncInitFuture;
		if (initFuture != null && !initFuture.isDone()) {
			try {
				initFuture.get(5L, TimeUnit.SECONDS);
			} catch (Throwable ignored) {
				// Best-effort wait before teardown or reload.
			}
		}
	}
}
