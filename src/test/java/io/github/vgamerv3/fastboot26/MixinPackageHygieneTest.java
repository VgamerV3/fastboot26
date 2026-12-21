package io.github.vgamerv3.fastboot26;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ensures every top-level class inside any {@code mixin} subpackage of
 * {@code io.github.vgamerv3.fastboot26} is either declared in a mixin config
 * or implements {@code IMixinConfigPlugin}.
 */
class MixinPackageHygieneTest {
	private static final String BASE_PACKAGE_PATH = "io/github/vgamerv3/fastboot26";
	private static final String I_MIXIN_CONFIG_PLUGIN_INTERNAL =
		"org/spongepowered/asm/mixin/extensibility/IMixinConfigPlugin";
	private static final List<String> MIXIN_CONFIGS = List.of(
		"fastboot26.mixins.json",
		"fastboot26.client.mixins.json"
	);
	private static final List<String> MIXIN_ARRAY_KEYS = List.of("mixins", "client", "server");

	@Test
	void everyNonInnerClassInMixinPackageIsDeclaredOrConfigPlugin() throws Exception {
		ClassLoader cl = MixinPackageHygieneTest.class.getClassLoader();
		Set<String> declaredMixins = loadDeclaredMixins(cl);
		assertFalse(declaredMixins.isEmpty(), "Expected declared mixins in mixin config files");

		Set<String> mixinPackageClasses = findClassesInMixinPackages(cl);
		assertFalse(mixinPackageClasses.isEmpty(), "Expected to find compiled classes under " + BASE_PACKAGE_PATH + "/**/mixin/**");

		List<String> violations = new ArrayList<>();
		for (String internalName : mixinPackageClasses) {
			if (declaredMixins.contains(internalName)) {
				continue;
			}
			if (implementsConfigPlugin(cl, internalName)) {
				continue;
			}
			violations.add(internalName.replace('/', '.'));
		}

		assertTrue(
			violations.isEmpty(),
			"Found undeclared non-mixin classes inside mixin packages (move them out of mixin packages): " + violations
		);
	}

	private static Set<String> loadDeclaredMixins(ClassLoader cl) throws IOException {
		Set<String> declared = new HashSet<>();
		for (String config : MIXIN_CONFIGS) {
			try (InputStream in = cl.getResourceAsStream(config)) {
				assertNotNull(in, "Missing mixin config: " + config);
				JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				String pkg = root.get("package").getAsString().replace('.', '/');
				for (String key : MIXIN_ARRAY_KEYS) {
					if (!root.has(key) || !root.get(key).isJsonArray()) {
						continue;
					}
					JsonArray entries = root.getAsJsonArray(key);
					for (JsonElement elem : entries) {
						declared.add(pkg + "/" + elem.getAsString().replace('.', '/'));
					}
				}
			}
		}
		return declared;
	}

	private static Set<String> findClassesInMixinPackages(ClassLoader cl) throws Exception {
		Set<String> classes = new TreeSet<>();
		Enumeration<URL> resources = cl.getResources(BASE_PACKAGE_PATH);
		while (resources.hasMoreElements()) {
			URL url = resources.nextElement();
			String protocol = url.getProtocol();
			if ("file".equals(protocol)) {
				Path root = Path.of(url.toURI());
				try (Stream<Path> walk = Files.walk(root)) {
					walk.filter(Files::isRegularFile)
						.filter(p -> p.getFileName().toString().endsWith(".class"))
						.forEach(p -> {
							String rel = root.relativize(p).toString().replace('\\', '/');
							String full = BASE_PACKAGE_PATH + "/" + rel;
							addIfEligibleMixinPackageClass(classes, full);
						});
				}
			} else if ("jar".equals(protocol)) {
				JarURLConnection conn = (JarURLConnection) url.openConnection();
				try (JarFile jar = conn.getJarFile()) {
					Enumeration<JarEntry> entries = jar.entries();
					while (entries.hasMoreElements()) {
						String name = entries.nextElement().getName();
						if (name.startsWith(BASE_PACKAGE_PATH + "/") && name.endsWith(".class")) {
							addIfEligibleMixinPackageClass(classes, name);
						}
					}
				}
			}
		}
		return classes;
	}

	private static void addIfEligibleMixinPackageClass(Set<String> out, String classResourcePath) {
		if (!classResourcePath.contains("/mixin/")) {
			return;
		}
		String fileName = classResourcePath.substring(classResourcePath.lastIndexOf('/') + 1);
		if (fileName.contains("$")) {
			return;
		}
		out.add(classResourcePath.substring(0, classResourcePath.length() - ".class".length()));
	}

	private static boolean implementsConfigPlugin(ClassLoader cl, String internalName) throws IOException {
		String current = internalName;
		Set<String> visited = new HashSet<>();
		while (current != null && !"java/lang/Object".equals(current) && visited.add(current)) {
			try (InputStream in = cl.getResourceAsStream(current + ".class")) {
				if (in == null) {
					return false;
				}
				ClassNode node = new ClassNode();
				new ClassReader(in).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
				if (node.interfaces != null && node.interfaces.contains(I_MIXIN_CONFIG_PLUGIN_INTERNAL)) {
					return true;
				}
				current = node.superName;
			}
		}
		return false;
	}
}
