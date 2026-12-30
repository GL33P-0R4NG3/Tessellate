package org.texboobcat.tessellate.compat.create;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import org.texboobcat.tessellate.compat.patch.ClassPatch;
import org.texboobcat.tessellate.compat.patch.PatchRecord;

import java.util.jar.JarFile;
import static org.junit.jupiter.api.Assertions.*;

class RailwayMapsTest {
    private static ClassPatch patch() {
        return CreatePatches.all().stream().filter(p -> p.target().equals(CreatePatches.RAILWAY_DATA))
            .findFirst().orElseThrow();
    }

    private static ClassNode fixture(boolean missing) {
        ClassNode node = new ClassNode();
        node.name = CreatePatches.RAILWAY_DATA.replace('.', '/');
        for (String name : new String[]{"<init>", "load"}) {
            MethodNode method = new MethodNode(0, name, "()V", null, null);
            node.methods.add(method);
            for (String field : new String[]{"trackNetworks", "extraA", "trains", "extraB", "signalEdgeGroups"}) {
                if (missing && name.equals("load") && field.equals("trains")) continue;
                method.visitVarInsn(Opcodes.ALOAD, 0);
                method.visitTypeInsn(Opcodes.NEW, "java/util/HashMap");
                method.visitInsn(Opcodes.DUP);
                method.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/util/HashMap", "<init>", "()V", false);
                method.visitFieldInsn(Opcodes.PUTFIELD, node.name, field, "Ljava/util/Map;");
            }
            method.visitInsn(Opcodes.RETURN);
        }
        return node;
    }

    private static void verify(ClassNode node, int untouched) {
        var result = patch().apply(node);
        assertEquals(PatchRecord.Status.APPLIED, result.status(), result.toString());
        int hooks = 0, extras = 0;
        for (MethodNode m : node.methods) for (AbstractInsnNode i : m.instructions) {
            if (i instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESTATIC
                && call.desc.equals("()Ljava/util/Map;") && i.getNext() instanceof FieldInsnNode f) {
                assertFalse(f.name.startsWith("extra"));
                hooks++;
            }
            if (i instanceof TypeInsnNode t && t.getOpcode() == Opcodes.NEW
                && t.desc.equals("java/util/HashMap")) extras++;
        }
        assertEquals(6, hooks);
        assertEquals(untouched, extras);
    }

    @Test void tenMapsIncludingFourFromAddons() { verify(fixture(false), 4); }

    @Test void incompleteMatchMakesNoChanges() {
        ClassNode node = fixture(true);
        assertEquals(PatchRecord.Status.FAILED, patch().apply(node).status());
        for (MethodNode m : node.methods) for (AbstractInsnNode i : m.instructions)
            assertNotEquals(Opcodes.INVOKESTATIC, i.getOpcode());
    }

    @Test void installedCreateWhenProvided() throws Exception {
        String path = System.getenv("ARCADIA_CREATE_JAR");
        org.junit.jupiter.api.Assumptions.assumeTrue(path != null);
        try (JarFile jar = new JarFile(path)) {
            ClassNode node = new ClassNode();
            String file = CreatePatches.RAILWAY_DATA.replace('.', '/') + ".class";
            new ClassReader(jar.getInputStream(jar.getJarEntry(file))).accept(node, 0);
            verify(node, 0);
        }
    }
}
