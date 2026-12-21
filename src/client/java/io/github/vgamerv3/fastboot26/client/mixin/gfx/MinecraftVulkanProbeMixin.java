package io.github.vgamerv3.fastboot26.client.mixin.gfx;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.device.BackendCreationException;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Skips the telemetry-only {@code VulkanBackend.checkBackendAvailable()} DLL probe
 * during startup when the user is on {@code PreferredGraphicsApi.DEFAULT}.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftVulkanProbeMixin {
	@WrapOperation(
		method = "<init>",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanBackend;checkBackendAvailable()Lcom/mojang/renderpearl/api/device/BackendCreationException;"
		)
	)
	private BackendCreationException fastboot26$skipDefaultVulkanProbe(
		Operation<BackendCreationException> original
	) {
		return null;
	}
}
