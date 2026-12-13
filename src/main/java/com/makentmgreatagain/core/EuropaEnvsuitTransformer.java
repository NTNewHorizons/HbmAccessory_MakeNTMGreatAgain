package com.makentmgreatagain.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * 拦截 HBM {@code ArmorEnvsuit.onArmorTick} 内的 {@code player.isInWater()} 调用，
 * 经由 {@link com.makentmgreatagain.hook.EuropaEnvsuitHook#filterWaterBonus} 过滤欧罗巴维度与「酸腐核海水」，
 * 防止穿戴环境套装在欧罗巴（含航天版 Eeloo）或酸腐核海水中触发夜视效果与免费无限氧气。
 *
 * <p>跨混淆设计：不硬编码 MC 类名，按方法名/槽位形态匹配（同时兼容 MCP / SRG / Notch），
 * Hook 传参统一为 {@code (ZLjava/lang/Object;)Z}。</p>
 */
public final class EuropaEnvsuitTransformer implements IClassTransformer {

	private static final String TARGET = "com.hbm.items.armor.ArmorEnvsuit";
	private static final String HOOK = "com/makentmgreatagain/hook/EuropaEnvsuitHook";

	@Override
	public byte[] transform(String name, String transformedName, byte[] basicClass) {
		if(basicClass == null) return null;
		if(!TARGET.equals(transformedName)) return basicClass;

		try {
			ClassReader reader = new ClassReader(basicClass);
			ClassNode node = new ClassNode();
			reader.accept(node, 0);

			int patched = 0;
			for(MethodNode m : node.methods) {
				if(!isOnArmorTick(m)) continue;
				for(AbstractInsnNode insn : m.instructions.toArray()) {
					if(!(insn instanceof MethodInsnNode) || insn.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
					MethodInsnNode call = (MethodInsnNode) insn;
					if("()Z".equals(call.desc) && ("isInWater".equals(call.name) || "func_70090_H".equals(call.name) || "M".equals(call.name))) {
						InsnList inject = new InsnList();
						inject.add(new VarInsnNode(Opcodes.ALOAD, 2));
						inject.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
								"filterWaterBonus", "(ZLjava/lang/Object;)Z", false));
						m.instructions.insert(call, inject);
						patched++;
					}
				}
			}

			if(patched == 0) {
				System.out.println("[MakeNTMGreatAgain] 警告: ArmorEnvsuit.onArmorTick 未匹配到 isInWater()，跳过补丁");
				return basicClass;
			}
			System.out.println("[MakeNTMGreatAgain] ArmorEnvsuit 已注入欧罗巴酸海夜视/回氧拦截补丁 (sites=" + patched + ")");
			ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
			node.accept(writer);
			return writer.toByteArray();
		} catch(Throwable t) {
			System.out.println("[MakeNTMGreatAgain] ArmorEnvsuit 欧罗巴补丁跳过: " + transformedName);
			t.printStackTrace();
			return basicClass;
		}
	}

	private static boolean isOnArmorTick(MethodNode m) {
		if(!"onArmorTick".equals(m.name)) return false;
		if(Type.getReturnType(m.desc).getSort() != Type.VOID) return false;
		Type[] args = Type.getArgumentTypes(m.desc);
		return args.length == 3
				&& args[0].getSort() == Type.OBJECT
				&& args[1].getSort() == Type.OBJECT
				&& args[2].getSort() == Type.OBJECT;
	}
}
