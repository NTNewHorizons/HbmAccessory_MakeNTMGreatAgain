package com.makentmgreatagain.core;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * 在 HBM 的 {@code EntityEffectHandler.canVomit(Entity)} 入口插入钩子。
 * 标记为 {@link com.makentmgreatagain.europa.entity.IVomitResistant} 的实体
 * 不会触发像玩家一样的辐射呕吐，但仍正常承受辐射伤害。
 */
public final class RadiationVomitTransformer implements IClassTransformer {

	private static final String TARGET = "com.hbm.handler.EntityEffectHandler";
	private static final String HOOK = "com/makentmgreatagain/hook/RadiationVomitHook";

	@Override
	public byte[] transform(String name, String transformedName, byte[] basicClass) {
		if(basicClass == null) return basicClass;
		if(!TARGET.equals(name) && !TARGET.equals(transformedName)) return basicClass;

		try {
			ClassNode node = new ClassNode();
			new ClassReader(basicClass).accept(node, 0);
			int patched = 0;
			for(MethodNode method : node.methods) {
				if(patched > 0) break;
				if(!"canVomit".equals(method.name)) continue;
				if((method.access & Opcodes.ACC_STATIC) == 0) continue;
				if((method.access & Opcodes.ACC_ABSTRACT) != 0) continue;
				Type[] args = Type.getArgumentTypes(method.desc);
				if(args.length != 1 || args[0].getSort() != Type.OBJECT) continue;
				if(Type.getReturnType(method.desc).getSort() != Type.BOOLEAN) continue;

				LabelNode continueLabel = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "suppressVomit", "(Ljava/lang/Object;)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFEQ, continueLabel));
				ins.add(new InsnNode(Opcodes.ICONST_0));
				ins.add(new InsnNode(Opcodes.IRETURN));
				ins.add(continueLabel);
				ins.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
				method.instructions.insert(ins);
				patched++;
			}

			if(patched != 1) {
				System.err.println("[MakeNTMGreatAgain] 辐射呕吐补丁跳过（未找到符合形态的 canVomit）: " + transformedName);
				return basicClass;
			}

			ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
			node.accept(writer);
			return writer.toByteArray();
		} catch(Throwable t) {
			System.err.println("[MakeNTMGreatAgain] 辐射呕吐补丁失败: " + transformedName);
			t.printStackTrace();
			return basicClass;
		}
	}
}
