package io.github.vgamerv3.fastboot26;

import io.github.vgamerv3.fastboot26.prelaunch.FastZipPackageIndex;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FastZipPackageIndexTest {
	@Test
	void indexesPackagesInClasspathOrderAndReadsEntries(@TempDir Path tempDir) throws IOException {
		Path jarA = tempDir.resolve("first.jar");
		Path jarB = tempDir.resolve("second.jar");

		writeZip(jarA, "com/example/Foo.class", "from-first");
		writeZip(jarB, "com/example/Foo.class", "from-second", "net/other/Bar.class", "bar-bytes");

		try (FastZipPackageIndex index = FastZipPackageIndex.build(List.of(jarA, jarB))) {
			assertEquals(2, index.indexedJarCount());
			assertEquals(2, index.indexedPackageCount());
			assertEquals(2, index.candidatesForPackage("com/example").length);
			assertEquals(1, index.candidatesForPackage("net/other").length);
			assertEquals(0, index.candidatesForPackage("missing/pkg").length);

			assertTrue(index.containsEntry("com/example/Foo.class"));
			assertTrue(index.containsEntry("net/other/Bar.class"));
			assertFalse(index.containsEntry("com/example/Missing.class"));

			assertEquals("from-first", new String(index.readEntryBytes("com/example/Foo.class"), StandardCharsets.UTF_8));
			assertEquals("bar-bytes", new String(index.readEntryBytes("net/other/Bar.class"), StandardCharsets.UTF_8));
			assertNull(index.readEntryBytes("com/example/Missing.class"));
		}
	}

	@Test
	void computesPackageDirectoryCleanly() {
		assertEquals("net/minecraft/client/gui", FastZipPackageIndex.packageOf("net/minecraft/client/gui/Font.class"));
		assertEquals("", FastZipPackageIndex.packageOf("pack.mcmeta"));
		assertEquals("", FastZipPackageIndex.packageOf(""));
		assertEquals("", FastZipPackageIndex.packageOf(null));
	}

	private static void writeZip(Path path, String... nameAndContentPairs) throws IOException {
		try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(path))) {
			for (int i = 0; i < nameAndContentPairs.length; i += 2) {
				zos.putNextEntry(new ZipEntry(nameAndContentPairs[i]));
				zos.write(nameAndContentPairs[i + 1].getBytes(StandardCharsets.UTF_8));
				zos.closeEntry();
			}
		}
	}
}
