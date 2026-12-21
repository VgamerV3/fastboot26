package io.github.vgamerv3.fastboot26.client.mixin.boot;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.NativeLibrariesBootstrap;
import org.spongepowered.asm.mixin.Mixin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Replaces the probe-file creation and locking in {@code createAndCheckDirectory}
 * with a lightweight directory creation and writability check, avoiding synchronous
 * antivirus scans on newly created temporary {@code .dll} files.
 */
@Mixin(NativeLibrariesBootstrap.class)
public abstract class NativeLibrariesBootstrapMixin {
	@WrapMethod(method = "createAndCheckDirectory")
	private static void fastboot26$checkDirectoryWithoutDllProbe(
		String directoryPath,
		Operation<Void> original
	) throws IOException {
		if (directoryPath == null || directoryPath.isEmpty()) {
			return;
		}
		Path path = Path.of(directoryPath);
		Files.createDirectories(path);
		if (!Files.isWritable(path)) {
			throw new IOException("Native library directory is not writable: " + path);
		}
	}
}
