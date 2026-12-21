package io.github.vgamerv3.fastboot26;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies every mixin class, target class, shadowed field, injected method,
 * and {@code @At(INVOKE|NEW)} instruction against the Minecraft 26.3 bytecode.
 */
class MixinTargetsVerificationTest {
	@Test
	void verifiesCommonAndClientMixinTargetsAgainstMc263Bytecode() throws IOException {
		int checkedMixins = 0;
		checkedMixins += verifyMixinConfig("fastboot26.mixins.json", "mixins");
		checkedMixins += verifyMixinConfig("fastboot26.client.mixins.json", "client");
		assertEqualsAtLeast(20, checkedMixins);
	}

	@Test
	void verifiesOuterWrapperMixinsUsePriorityAboveDefault1000() throws IOException {
		ClassLoader cl = MixinTargetsVerificationTest.class.getClassLoader();
		for (String outerMixin : List.of(
			"io.github.vgamerv3.fastboot26.client.mixin.reload.AtlasManagerStageMixin",
			"io.github.vgamerv3.fastboot26.client.mixin.reload.ModelManagerStageMixin",
			"io.github.vgamerv3.fastboot26.client.mixin.reload.DownloadedPackSourceBarrierMixin",
			"io.github.vgamerv3.fastboot26.client.mixin.font.UnihexLazyDefinitionMixin",
			"io.github.vgamerv3.fastboot26.client.mixin.font.FontSetLazyUnihexMixin"
		)) {
			ClassNode mixinNode = readClass(cl, outerMixin.replace('.', '/'));
			assertNotNull(mixinNode, "Missing mixin class: " + outerMixin);
			AnnotationNode mixinAnn = findAnnotation(mixinNode.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
			assertNotNull(mixinAnn, "Missing @Mixin on " + outerMixin);
			int priority = getIntValue(mixinAnn, "priority", 1000);
			assertTrue(
				priority > 1000,
				outerMixin + " must have priority > 1000 so @WrapMethod/@WrapOperation stays outer to default-priority caches (got " + priority + ")"
			);
		}
	}

	private static int getIntValue(AnnotationNode ann, String key, int fallback) {
		if (ann.values == null) {
			return fallback;
		}
		for (int i = 0; i < ann.values.size(); i += 2) {
			if (key.equals(ann.values.get(i)) && ann.values.get(i + 1) instanceof Integer value) {
				return value;
			}
		}
		return fallback;
	}

	private static void assertEqualsAtLeast(int expectedMin, int actual) {
		assertTrue(actual >= expectedMin, "Expected at least " + expectedMin + " mixins verified, got " + actual);
	}

	private static int verifyMixinConfig(String resourceName, String arrayKey) throws IOException {
		ClassLoader cl = MixinTargetsVerificationTest.class.getClassLoader();
		try (InputStream in = cl.getResourceAsStream(resourceName)) {
			assertNotNull(in, "Missing mixin config: " + resourceName);
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			String pkg = root.get("package").getAsString();
			JsonArray list = root.getAsJsonArray(arrayKey);
			assertNotNull(list, "Missing array " + arrayKey + " in " + resourceName);

			int count = 0;
			for (JsonElement elem : list) {
				String mixinClassName = pkg + "." + elem.getAsString();
				verifySingleMixin(cl, mixinClassName);
				count++;
			}
			return count;
		}
	}

	private static void verifySingleMixin(ClassLoader cl, String mixinClassName) throws IOException {
		ClassNode mixinNode = readClass(cl, mixinClassName.replace('.', '/'));
		assertNotNull(mixinNode, "Mixin class not compiled: " + mixinClassName);

		AnnotationNode mixinAnn = findAnnotation(mixinNode.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
		assertNotNull(mixinAnn, "Missing @Mixin annotation on " + mixinClassName);

		List<String> targetInternalNames = extractTargetInternalNames(mixinAnn);
		assertFalse(targetInternalNames.isEmpty(), "No @Mixin target on " + mixinClassName);

		for (String targetInternal : targetInternalNames) {
			ClassNode targetNode = readClass(cl, targetInternal);
			assertNotNull(targetNode, "Target class missing from MC 26.3 classpath: " + targetInternal + " (from " + mixinClassName + ")");

			// Verify every @Shadow field exists on target class.
			for (FieldNode field : mixinNode.fields) {
				if (findAnnotation(field.visibleAnnotations, "Lorg/spongepowered/asm/mixin/Shadow;") != null
					|| findAnnotation(field.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Shadow;") != null) {
					boolean found = targetNode.fields.stream().anyMatch(f -> f.name.equals(field.name));
					assertTrue(found, "Shadow field " + field.name + " not found on " + targetInternal + " (from " + mixinClassName + ")");
				}
			}

			// Verify every @Inject, @WrapMethod, and @WrapOperation target method and @At call site.
			for (MethodNode method : mixinNode.methods) {
				verifyHandlerAnnotation(cl, mixinClassName, targetNode, method, "Lorg/spongepowered/asm/mixin/injection/Inject;");
				verifyHandlerAnnotation(cl, mixinClassName, targetNode, method, "Lcom/llamalad7/mixinextras/injector/wrapmethod/WrapMethod;");
				verifyHandlerAnnotation(cl, mixinClassName, targetNode, method, "Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;");
			}
		}
	}

	private static void verifyHandlerAnnotation(
		ClassLoader cl,
		String mixinClassName,
		ClassNode targetNode,
		MethodNode mixinMethod,
		String annotationDesc
	) {
		AnnotationNode ann = findAnnotation(mixinMethod.visibleAnnotations, annotationDesc);
		if (ann == null) {
			ann = findAnnotation(mixinMethod.invisibleAnnotations, annotationDesc);
		}
		if (ann == null) {
			return;
		}
		List<String> methodSpecs = getStringListValue(ann, "method");
		assertFalse(methodSpecs.isEmpty(), "No method= on " + mixinClassName + "." + mixinMethod.name);

		List<MethodNode> matchedTargets = new ArrayList<>();
		for (String spec : methodSpecs) {
			if ("*".equals(spec)) {
				matchedTargets.addAll(targetNode.methods);
				continue;
			}
			int paren = spec.indexOf('(');
			String name = paren >= 0 ? spec.substring(0, paren) : spec;
			String desc = paren >= 0 ? spec.substring(paren) : null;
			for (MethodNode candidate : targetNode.methods) {
				if (candidate.name.equals(name) && (desc == null || candidate.desc.equals(desc))) {
					matchedTargets.add(candidate);
				}
			}
		}
		assertFalse(
			matchedTargets.isEmpty(),
			"Target method " + methodSpecs + " not found on " + targetNode.name + " (from " + mixinClassName + "." + mixinMethod.name + ")"
		);

		List<AnnotationNode> atNodes = getAnnotationListValue(ann, "at");
		for (AnnotationNode at : atNodes) {
			String value = getStringValue(at, "value");
			String target = getStringValue(at, "target");
			if ("INVOKE".equals(value) && target != null) {
				assertTrue(
					containsInvokeTarget(matchedTargets, target),
					"@At(INVOKE) target " + target + " not found in " + targetNode.name + methodSpecs
						+ " (from " + mixinClassName + "." + mixinMethod.name + ")"
				);
			} else if ("NEW".equals(value) && target != null) {
				assertTrue(
					containsNewTarget(matchedTargets, target),
					"@At(NEW) target " + target + " not found in " + targetNode.name + methodSpecs
						+ " (from " + mixinClassName + "." + mixinMethod.name + ")"
				);
			}
		}
	}

	private static boolean containsInvokeTarget(List<MethodNode> methods, String target) {
		int semi = target.indexOf(';');
		int paren = target.indexOf('(');
		if (semi < 0 || paren < 0) {
			return false;
		}
		String owner = target.substring(1, semi);
		String name = target.substring(semi + 1, paren);
		String desc = target.substring(paren);
		for (MethodNode m : methods) {
			for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
				if (insn instanceof MethodInsnNode call
					&& call.owner.equals(owner)
					&& call.name.equals(name)
					&& call.desc.equals(desc)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean containsNewTarget(List<MethodNode> methods, String target) {
		int closeParen = target.indexOf(')');
		if (closeParen < 0) {
			return false;
		}
		String argsDesc = target.substring(0, closeParen + 1) + "V";
		String returnType = target.substring(closeParen + 1);
		String owner = returnType.startsWith("L") && returnType.endsWith(";")
			? returnType.substring(1, returnType.length() - 1)
			: returnType;
		for (MethodNode m : methods) {
			boolean sawNew = false;
			for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
				if (insn instanceof TypeInsnNode typeInsn && typeInsn.desc.equals(owner)) {
					sawNew = true;
				}
				if (sawNew && insn instanceof MethodInsnNode call
					&& call.owner.equals(owner)
					&& "<init>".equals(call.name)
					&& call.desc.equals(argsDesc)) {
					return true;
				}
			}
		}
		return false;
	}

	private static ClassNode readClass(ClassLoader cl, String internalName) throws IOException {
		try (InputStream in = cl.getResourceAsStream(internalName + ".class")) {
			if (in == null) {
				return null;
			}
			ClassNode node = new ClassNode();
			new ClassReader(in).accept(node, 0);
			return node;
		}
	}

	private static AnnotationNode findAnnotation(List<AnnotationNode> list, String desc) {
		if (list == null) {
			return null;
		}
		for (AnnotationNode ann : list) {
			if (desc.equals(ann.desc)) {
				return ann;
			}
		}
		return null;
	}

	private static List<String> extractTargetInternalNames(AnnotationNode mixinAnn) {
		List<String> result = new ArrayList<>();
		if (mixinAnn.values == null) {
			return result;
		}
		for (int i = 0; i < mixinAnn.values.size(); i += 2) {
			String key = (String) mixinAnn.values.get(i);
			Object val = mixinAnn.values.get(i + 1);
			if ("value".equals(key) && val instanceof List<?> types) {
				for (Object item : types) {
					if (item instanceof Type type) {
						result.add(type.getInternalName());
					}
				}
			} else if ("targets".equals(key) && val instanceof List<?> names) {
				for (Object item : names) {
					if (item instanceof String s) {
						result.add(s.replace('.', '/'));
					}
				}
			}
		}
		return result;
	}

	private static List<String> getStringListValue(AnnotationNode ann, String key) {
		List<String> result = new ArrayList<>();
		if (ann.values == null) {
			return result;
		}
		for (int i = 0; i < ann.values.size(); i += 2) {
			if (key.equals(ann.values.get(i))) {
				Object val = ann.values.get(i + 1);
				if (val instanceof String s) {
					result.add(s);
				} else if (val instanceof List<?> items) {
					for (Object item : items) {
						if (item instanceof String s) {
							result.add(s);
						}
					}
				}
			}
		}
		return result;
	}

	private static String getStringValue(AnnotationNode ann, String key) {
		if (ann.values == null) {
			return null;
		}
		for (int i = 0; i < ann.values.size(); i += 2) {
			if (key.equals(ann.values.get(i)) && ann.values.get(i + 1) instanceof String s) {
				return s;
			}
		}
		return null;
	}

	private static List<AnnotationNode> getAnnotationListValue(AnnotationNode ann, String key) {
		List<AnnotationNode> result = new ArrayList<>();
		if (ann.values == null) {
			return result;
		}
		for (int i = 0; i < ann.values.size(); i += 2) {
			if (key.equals(ann.values.get(i))) {
				Object val = ann.values.get(i + 1);
				if (val instanceof AnnotationNode single) {
					result.add(single);
				} else if (val instanceof List<?> items) {
					for (Object item : items) {
						if (item instanceof AnnotationNode nested) {
							result.add(nested);
						}
					}
				}
			}
		}
		return result;
	}
}
