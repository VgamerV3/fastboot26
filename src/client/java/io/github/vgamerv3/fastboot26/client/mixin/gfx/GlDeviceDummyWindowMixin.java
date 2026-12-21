package io.github.vgamerv3.fastboot26.client.mixin.gfx;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.opengl.GlBackend;
import com.mojang.renderpearl.backend.opengl.GlDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Skips the redundant second hidden SDL test window creation and destruction inside
 * {@link GlDevice}'s constructor after OpenGL context version validation succeeds.
 */
@Mixin(GlDevice.class)
public abstract class GlDeviceDummyWindowMixin {
	@Unique
	private static final String FASTBOOT26$HIDDEN_TEST_TITLE = "Minecraft - RenderPearl OpenGL Hidden Test Window";

	@Unique
	private static final long FASTBOOT26$DUMMY_WINDOW_SENTINEL = -1L;

	@WrapOperation(
		method = "<init>",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/renderpearl/backend/opengl/GlBackend;createWindow(Ljava/lang/String;IIJ)J"
		)
	)
	private long fastboot26$skipHiddenTestWindowCreate(
		GlBackend backend,
		String title,
		int width,
		int height,
		long flags,
		Operation<Long> original
	) {
		if (FASTBOOT26$HIDDEN_TEST_TITLE.equals(title)) {
			return FASTBOOT26$DUMMY_WINDOW_SENTINEL;
		}
		return original.call(backend, title, width, height, flags);
	}

	@WrapOperation(
		method = "<init>",
		at = @At(
			value = "INVOKE",
			target = "Lorg/lwjgl/sdl/SDLVideo;SDL_DestroyWindow(J)V"
		)
	)
	private void fastboot26$skipHiddenTestWindowDestroy(
		long windowHandle,
		Operation<Void> original
	) {
		if (windowHandle == FASTBOOT26$DUMMY_WINDOW_SENTINEL) {
			return;
		}
		original.call(windowHandle);
	}
}
