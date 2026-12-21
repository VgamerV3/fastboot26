package io.github.vgamerv3.fastboot26.prelaunch;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * O(1) package-to-ZipFile index built with {@link ZipFile} directly, avoiding
 * {@code JarFile} signature-verification overhead on large unsigned or client jars
 * during resource and class-presence probes.
 */
public final class FastZipPackageIndex implements AutoCloseable {
	private static volatile FastZipPackageIndex sharedIndex;

	private final List<ZipFile> openZips;
	private final Map<String, ZipFile[]> packageIndex;
	private final AtomicBoolean closed = new AtomicBoolean(false);

	private FastZipPackageIndex(List<ZipFile> openZips, Map<String, ZipFile[]> packageIndex) {
		this.openZips = openZips;
		this.packageIndex = packageIndex;
	}

	public static FastZipPackageIndex getShared() {
		return sharedIndex;
	}

	/**
	 * Safely builds a shared package index for the active class loader.
	 * Any failure (for example on non-standard class loaders or locked files)
	 * falls back cleanly without throwing.
	 */
	public static FastZipPackageIndex tryInitializeForClassLoader(ClassLoader classLoader) {
		FastZipPackageIndex existing = sharedIndex;
		if (existing != null) {
			return existing;
		}
		synchronized (FastZipPackageIndex.class) {
			if (sharedIndex != null) {
				return sharedIndex;
			}
			try {
				List<Path> jarPaths = discoverJarPaths(classLoader);
				if (jarPaths.isEmpty()) {
					return null;
				}
				FastZipPackageIndex built = build(jarPaths);
				sharedIndex = built;
				return built;
			} catch (Throwable ignored) {
				return null;
			}
		}
	}

	public static FastZipPackageIndex build(Collection<Path> jarPaths) {
		List<ZipFile> zips = new ArrayList<>();
		Map<String, List<ZipFile>> tempPackages = new HashMap<>(1024);

		for (Path path : jarPaths) {
			if (path == null || !Files.isRegularFile(path)) {
				continue;
			}
			String name = path.getFileName() != null ? path.getFileName().toString().toLowerCase() : "";
			if (!name.endsWith(".jar") && !name.endsWith(".zip")) {
				continue;
			}
			ZipFile zip;
			try {
				zip = new ZipFile(path.toFile());
			} catch (IOException ignored) {
				continue;
			}
			zips.add(zip);
			Set<String> seenPackages = new LinkedHashSet<>();
			Enumeration<? extends ZipEntry> entries = zip.entries();
			while (entries.hasMoreElements()) {
				ZipEntry entry = entries.nextElement();
				if (entry.isDirectory()) {
					continue;
				}
				String entryName = entry.getName();
				String pkg = packageOf(entryName);
				if (seenPackages.add(pkg)) {
					tempPackages.computeIfAbsent(pkg, ignored -> new ArrayList<>(2)).add(zip);
				}
			}
		}

		Map<String, ZipFile[]> finalIndex = new HashMap<>(tempPackages.size() * 2);
		for (Map.Entry<String, List<ZipFile>> entry : tempPackages.entrySet()) {
			finalIndex.put(entry.getKey(), entry.getValue().toArray(ZipFile[]::new));
		}
		return new FastZipPackageIndex(List.copyOf(zips), Map.copyOf(finalIndex));
	}

	public static String packageOf(String resourcePath) {
		if (resourcePath == null || resourcePath.isEmpty()) {
			return "";
		}
		int lastSlash = resourcePath.lastIndexOf('/');
		return lastSlash < 0 ? "" : resourcePath.substring(0, lastSlash);
	}

	public ZipFile[] candidatesForPackage(String packageDir) {
		ZipFile[] candidates = this.packageIndex.get(packageDir == null ? "" : packageDir);
		return candidates != null ? candidates.clone() : new ZipFile[0];
	}

	public boolean containsEntry(String resourcePath) {
		if (resourcePath == null || resourcePath.isEmpty()) {
			return false;
		}
		ZipFile[] candidates = this.packageIndex.get(packageOf(resourcePath));
		if (candidates == null) {
			return false;
		}
		for (ZipFile zip : candidates) {
			if (zip.getEntry(resourcePath) != null) {
				return true;
			}
		}
		return false;
	}

	public byte[] readEntryBytes(String resourcePath) throws IOException {
		if (resourcePath == null || resourcePath.isEmpty()) {
			return null;
		}
		ZipFile[] candidates = this.packageIndex.get(packageOf(resourcePath));
		if (candidates == null) {
			return null;
		}
		for (ZipFile zip : candidates) {
			ZipEntry entry = zip.getEntry(resourcePath);
			if (entry != null) {
				try (InputStream in = zip.getInputStream(entry)) {
					return in.readAllBytes();
				}
			}
		}
		return null;
	}

	public int indexedJarCount() {
		return this.openZips.size();
	}

	public int indexedPackageCount() {
		return this.packageIndex.size();
	}

	@Override
	public void close() {
		if (!this.closed.compareAndSet(false, true)) {
			return;
		}
		for (ZipFile zip : this.openZips) {
			try {
				zip.close();
			} catch (IOException ignored) {
				// Best-effort close.
			}
		}
	}

	private static List<Path> discoverJarPaths(ClassLoader classLoader) {
		Set<Path> paths = new LinkedHashSet<>();
		ClassLoader cursor = classLoader;
		while (cursor != null) {
			collectFromUrlLoader(cursor, paths);
			collectFromKnotUrlLoader(cursor, paths);
			cursor = cursor.getParent();
		}
		return new ArrayList<>(paths);
	}

	private static void collectFromUrlLoader(ClassLoader loader, Set<Path> out) {
		if (loader instanceof URLClassLoader urlClassLoader) {
			for (URL url : urlClassLoader.getURLs()) {
				addUrlIfFile(url, out);
			}
		}
	}

	private static void collectFromKnotUrlLoader(ClassLoader loader, Set<Path> out) {
		String className = loader.getClass().getName();
		if (!className.startsWith("net.fabricmc.loader.")) {
			return;
		}
		try {
			Field urlLoaderField = loader.getClass().getDeclaredField("urlLoader");
			urlLoaderField.setAccessible(true);
			Object inner = urlLoaderField.get(loader);
			if (inner instanceof URLClassLoader innerUrlLoader) {
				for (URL url : innerUrlLoader.getURLs()) {
					addUrlIfFile(url, out);
				}
			}
		} catch (Throwable ignored) {
			// Guarded fallback if Fabric Loader internals change.
		}
	}

	private static void addUrlIfFile(URL url, Set<Path> out) {
		if (url == null || !"file".equalsIgnoreCase(url.getProtocol())) {
			return;
		}
		try {
			URI uri = url.toURI();
			Path path = Path.of(uri);
			if (Files.isRegularFile(path)) {
				out.add(path.toAbsolutePath().normalize());
			}
		} catch (Throwable ignored) {
			// Ignore malformed or non-file URLs.
		}
	}
}
