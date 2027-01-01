package org.texboobcat.tessellate.compat.create;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Label;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.texboobcat.tessellate.compat.patch.ClassPatch;
import org.texboobcat.tessellate.compat.patch.PatchOp;
import org.texboobcat.tessellate.compat.patch.PatchRecord;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.texboobcat.tessellate.compat.patch.PatchTestKit.calls;

class CreateKineticNetworkTest {
    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String LOOKUP = "(Lnet/minecraft/core/BlockPos;)"
        + "Lnet/minecraft/world/level/block/entity/BlockEntity;";
    private static final String REDIRECT = "(L" + LEVEL + ";" + LOOKUP.substring(1);
    private static final ClassPatch PATCH = ClassPatch.builder("create.test-lookup")
        .mod("create", CreatePatches.VERSIONS).target(CreatePatches.KINETIC_NETWORK)
        .describe("Test member lookups").op(PatchOp.custom("check members",
            CreatePatches::trustRemovedMembers)).build();

    @Test
    void directAndSimulatedLookupsUseTheMember() {
        for (boolean redirected : List.of(false, true)) {
            ClassNode node = network(redirected);
            PatchRecord result = PATCH.apply(node);
            assertEquals(PatchRecord.Status.APPLIED, result.status(), result.detail());
            for (MethodNode method : node.methods) {
                List<String> names = calls(method).stream().map(call -> call.name).toList();
                if (method.name.startsWith("calculate")) {
                    assertEquals("present", names.getLast());

                    assertEquals(redirected ? "tessellate$redirect$noBlockEntity" : "noBlockEntity",
                        names.getFirst());
                    if (redirected) {
                        MethodNode bridge = node.methods.stream().filter(m -> m.name.equals(names.getFirst())
                            && m.desc.equals(REDIRECT)).findFirst().orElseThrow();
                        assertEquals("noBlockEntity", calls(bridge).getFirst().name);
                    }
                }
            }
        }
    }

    @Test
    void foreignStressRedirectLeavesCapacityUntouched() {
        ClassNode node = network(true);
        calls(node.methods.get(2)).getFirst().owner = "other/Network";
        assertEquals(PatchRecord.Status.FAILED, PATCH.apply(node).status());
        assertEquals("redirect$abc000$simulated$extraKineticsCapacity", calls(node.methods.getFirst()).getFirst().name);
    }

    private static ClassNode network(boolean redirected) {
        ClassNode node = new ClassNode();
        node.version = Opcodes.V21;
        node.name = CreatePatches.KINETIC_NETWORK.replace('.', '/');
        node.superName = "java/lang/Object";
        for (String kind : List.of("Capacity", "Stress")) {
            MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "calculate" + kind, "()F", null, null);
            node.methods.add(method);
            String name = "redirect$abc000$simulated$extraKinetics" + kind;
            if (redirected) {
                MethodNode handler = new MethodNode(Opcodes.ACC_PUBLIC, name, REDIRECT, null, null);
                node.methods.add(handler);
                handler.visitVarInsn(Opcodes.ALOAD, 1);
                handler.visitVarInsn(Opcodes.ALOAD, 2);
                handler.visitMethodInsn(Opcodes.INVOKEVIRTUAL, LEVEL, "getBlockEntity", LOOKUP, false);
                handler.visitInsn(Opcodes.ARETURN);
                handler.visitMaxs(2, 3);
                method.visitVarInsn(Opcodes.ALOAD, 0);
            }
            method.visitInsn(Opcodes.ACONST_NULL);
            method.visitInsn(Opcodes.ACONST_NULL);
            if (redirected) {
                method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, node.name, name, REDIRECT, false);
            } else {
                method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, LEVEL, "getBlockEntity", LOOKUP, false);
            }
            method.visitVarInsn(Opcodes.ALOAD, 0);
            Label present = new Label();
            method.visitJumpInsn(Opcodes.IF_ACMPEQ, present);
            method.visitInsn(Opcodes.FCONST_1);
            method.visitInsn(Opcodes.FRETURN);
            method.visitLabel(present);
            method.visitInsn(Opcodes.FCONST_0);
            method.visitInsn(Opcodes.FRETURN);
            method.visitMaxs(3, 1);
        }
        return node;
    }
}
