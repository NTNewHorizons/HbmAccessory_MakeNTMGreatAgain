package com.makentmgreatagain.core;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * 在 HBM 的 {@code SerializableRecipe.initialize()} 返回前插入兜底重注钩子。
 *
 * <p>当服务端启用了自定义 {@code config/hbmRecipes/*.json} 时，客户端联机收到的
 * {@code SerializableRecipePacket} 会触发 {@code SerializableRecipe.initialize()} 并清空/重读 JSON
 * （跳过 {@code additionalListeners}），导致仅靠 {@code postInit} 兜底注入的附属配方在客户端 NEI 中消失；
 * 同理 {@code /ntmreload} 也会冲掉这些配方。此处统一在 {@code initialize()} 结束后幂等补回。</p>
 */
public final class SerializableRecipeTransformer implements IClassTransformer {

	private static final String TARGET = "com.hbm.inventory.recipes.loader.SerializableRecipe";
	private static final String HOOK = "com/makentmgreatagain/hook/RecipeSyncFallbackHook";

	@Override
	public byte[] transform(String name, String transformedName, byte[] basicClass) {
		if(basicClass == null) return basicClass;
		if(!TARGET.equals(name) && !TARGET.equals(transformedName)) return basicClass;

		try {
			ClassNode node = new ClassNode();
			new ClassReader(basicClass).accept(node, 0);
			int patchedMethods = 0;

			for(MethodNode method : node.methods) {
				if(!"initialize".equals(method.name)) continue;
				if(!"()V".equals(method.desc)) continue;
				if((method.access & Opcodes.ACC_STATIC) == 0) continue;
				if((method.access & Opcodes.ACC_ABSTRACT) != 0) continue;

				int returnSites = 0;
				int isFileSites = 0;
				for(AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
					if(insn.getOpcode() == Opcodes.INVOKEVIRTUAL && insn instanceof MethodInsnNode) {
						MethodInsnNode call = (MethodInsnNode) insn;
						if("java/io/File".equals(call.owner) && "isFile".equals(call.name) && "()Z".equals(call.desc)) {
							AbstractInsnNode replacement = new MethodInsnNode(
									Opcodes.INVOKESTATIC, HOOK, "allowLocalRecipeFile", "(Ljava/io/File;)Z", false);
							method.instructions.set(insn, replacement);
							insn = replacement;
							isFileSites++;
						}
					} else if(insn.getOpcode() == Opcodes.RETURN) {
						method.instructions.insertBefore(insn,
								new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "afterInitialize", "()V", false));
						returnSites++;
					}
				}
				if(isFileSites != 1) {
					System.err.println("[MakeNTMGreatAgain] 配方同步本地文件屏蔽钩子数量异常: " + isFileSites);
				}
				if(returnSites > 0) {
					patchedMethods++;
				}
			}

			if(patchedMethods != 1) {
				System.err.println("[MakeNTMGreatAgain] 配方同步兜底补丁跳过（未找到 initialize()V）: " + transformedName);
				return basicClass;
			}

			ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
			node.accept(writer);
			return writer.toByteArray();
		} catch(Throwable t) {
			System.err.println("[MakeNTMGreatAgain] 配方同步兜底补丁失败: " + transformedName);
			t.printStackTrace();
			return basicClass;
		}
	}
}
