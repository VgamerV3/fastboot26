package io.github.vgamerv3.fastboot26.client.mixin.boot;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.logging.LogUtils;
import net.minecraft.CrashReport;
import net.minecraft.ReportType;
import net.minecraft.client.main.Main;
import net.minecraft.util.MemoryReserve;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps {@link MemoryReserve#allocate()} synchronous during startup while moving
 * the expensive {@link CrashReport} system-report warmup onto the background pool.
 */
@Mixin(Main.class)
public abstract class MainCrashPreloadMixin {
	@Unique
	private static final Logger FASTBOOT26$LOGGER = LogUtils.getLogger();

	@WrapOperation(
		method = "main",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/CrashReport;preload()V"
		)
	)
	private static void fastboot26$preloadCrashReportAsync(Operation<Void> original) {
		MemoryReserve.allocate();
		Util.backgroundExecutor().execute(() -> {
			try {
				new CrashReport("Don't panic!", new Throwable()).getFriendlyReport(ReportType.CRASH);
			} catch (Throwable error) {
				FASTBOOT26$LOGGER.debug("FastBoot26: background CrashReport warmup failed", error);
			}
		});
	}
}
