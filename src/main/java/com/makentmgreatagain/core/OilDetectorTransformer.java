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
 * 在 HBM 原版石油探测仪 {@code ItemOilDetector.onItemRightClick} 入口插入钩子，
 * 使其在原有探测油田能力的基础上，同时支持探测地下「可燃冰矿层」与「Eeloo可燃冰矿层」。
 *
 * <p>零修改 {@code com.hbm.*}；类内严禁 import 任何 {@code net.minecraft.*} / {@code com.hbm.*} 类型。</p>
 */
public final class OilDetectorTransformer implements IClassTransformer {

	private static final String TARGET = "com.hbm.items.tool.ItemOilDetector";
	private static final String HOOK = "com/makentmgreatagain/hook/OilDetectorHook";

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
				if((method.access & Opcodes.ACC_STATIC) != 0) continue;
				if((method.access & Opcodes.ACC_ABSTRACT) != 0) continue;
				if(!"onItemRightClick".equals(method.name) && !"func_77659_a".equals(method.name)) continue;

				Type[] args = Type.getArgumentTypes(method.desc);
				if(args.length != 3) continue;
				if(args[0].getSort() != Type.OBJECT || args[1].getSort() != Type.OBJECT || args[2].getSort() != Type.OBJECT) continue;
				if(Type.getReturnType(method.desc).getSort() != Type.OBJECT) continue;

				LabelNode continueLabel = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
				ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
				ins.add(new VarInsnNode(Opcodes.ALOAD, 2));
				ins.add(new VarInsnNode(Opcodes.ALOAD, 3));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "handleRightClick",
						"(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFEQ, continueLabel));
				ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
				ins.add(new InsnNode(Opcodes.ARETURN));
				ins.add(continueLabel);
				ins.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
				method.instructions.insert(ins);
				patched++;
			}

			if(patched != 1) {
				System.err.println("[MakeNTMGreatAgain] 石油探测仪补丁跳过（未找到 onItemRightClick）: " + transformedName);
				return basicClass;
			}

			ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
			node.accept(writer);
			return writer.toByteArray();
		} catch(Throwable t) {
			System.err.println("[MakeNTMGreatAgain] 石油探测仪补丁失败: " + transformedName);
			t.printStackTrace();
			return basicClass;
		}
	}
}
