package com.makentmgreatagain.core;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * 化学喷射器（{@code EntityChemical} 与 {@code RenderChemical}）特色流体效果 ASM 转换器。
 *
 * <p>零修改 {@code com.hbm.*}，确保开发测试环境与独立打包的 {@code HBM-MNGAx*.jar} 在原版 HBM 与航天版上均可生效。
 * 类内严禁 import 任何 {@code net.minecraft.*} / {@code com.hbm.*} 类型。</p>
 */
public final class ChemthrowerFluidTransformer implements IClassTransformer {

	private static final String TARGET_CHEM = "com.hbm.entity.projectile.EntityChemical";
	private static final String TARGET_RENDER = "com.hbm.render.entity.projectile.RenderChemical";

	private static final String HOOK = "com/makentmgreatagain/hook/ChemthrowerFluidHook";
	private static final String RENDER_HOOK = "com/makentmgreatagain/client/ChemRenderHook";

	private static final String DESC_STYLE = "Lcom/hbm/entity/projectile/EntityChemical$ChemicalStyle;";
	private static final String DESC_EXTINGUISH = "Lcom/hbm/tileentity/IRepairable$EnumExtinguishType;";

	@Override
	public byte[] transform(String name, String transformedName, byte[] basicClass) {
		if(basicClass == null || transformedName == null) return basicClass;

		try {
			if(TARGET_CHEM.equals(transformedName)) {
				return patchEntityChemical(basicClass);
			}
			if(TARGET_RENDER.equals(transformedName)) {
				return patchRenderChemical(basicClass);
			}
		} catch(Throwable t) {
			System.err.println("[MakeNTMGreatAgain] 化学喷射器补丁跳过异常类: " + transformedName);
			t.printStackTrace();
		}
		return basicClass;
	}

	private byte[] patchEntityChemical(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);

		int patched = 0;
		for(MethodNode m : node.methods) {
			if((m.access & Opcodes.ACC_ABSTRACT) != 0) continue;
			boolean isStatic = (m.access & Opcodes.ACC_STATIC) != 0;

			if(!isStatic && "setFluid".equals(m.name)
					&& "(Lcom/hbm/inventory/fluid/FluidType;)Lcom/hbm/entity/projectile/EntityChemical;".equals(m.desc)) {
				if(patchSetFluid(m)) patched++;
				continue;
			}

			if(!isStatic && ("onUpdate".equals(m.name) || "func_70071_h_".equals(m.name)) && "()V".equals(m.desc)) {
				if(patchOnUpdate(node, m)) patched++;
				continue;
			}

			if(!isStatic && "affect".equals(m.name)) {
				Type[] args = Type.getArgumentTypes(m.desc);
				if(args.length == 2 && args[0].getSort() == Type.OBJECT && args[1].getSort() == Type.DOUBLE
						&& Type.getReturnType(m.desc).getSort() == Type.VOID) {
					if(patchAffect(node, m)) patched++;
					continue;
				}
			}

			if(!isStatic && "onImpact".equals(m.name)) {
				Type[] args = Type.getArgumentTypes(m.desc);
				if(args.length == 1 && args[0].getSort() == Type.OBJECT
						&& Type.getReturnType(m.desc).getSort() == Type.VOID) {
					if(patchOnImpact(node, m)) patched++;
					continue;
				}
			}

			if(!isStatic && "getAirDrag".equals(m.name) && "()F".equals(m.desc)) {
				if(wrapCat1ReturnThis(m, Opcodes.FRETURN, "overrideAirDrag", "(Ljava/lang/Object;F)F")) patched++;
				continue;
			}

			if(!isStatic && "getWaterDrag".equals(m.name) && "()F".equals(m.desc)) {
				if(wrapCat1ReturnThis(m, Opcodes.FRETURN, "overrideWaterDrag", "(Ljava/lang/Object;F)F")) patched++;
				continue;
			}

			if(!isStatic && "getMaxAge".equals(m.name) && "()I".equals(m.desc)) {
				if(wrapCat1ReturnThis(m, Opcodes.IRETURN, "overrideMaxAge", "(Ljava/lang/Object;I)I")) patched++;
				continue;
			}

			if(!isStatic && "getGravityVelocity".equals(m.name) && "()D".equals(m.desc)) {
				if(wrapDoubleReturnThis(m, "overrideGravity", "(Ljava/lang/Object;D)D")) patched++;
				continue;
			}

			if(!isStatic && "isExtinguishing".equals(m.name) && "()Z".equals(m.desc)) {
				if(wrapCat1ReturnThis(m, Opcodes.IRETURN, "overrideExtinguishing", "(Ljava/lang/Object;Z)Z")) patched++;
				continue;
			}

			if(!isStatic && "getExtinguishingType".equals(m.name)
					&& ("(Lcom/hbm/inventory/fluid/FluidType;)" + DESC_EXTINGUISH).equals(m.desc)) {
				if(wrapObjReturnArg(m, 1, "overrideExtinguishingType", "(Ljava/lang/Object;Ljava/lang/Object;)" + DESC_EXTINGUISH)) {
					patched++;
				}
				continue;
			}

			if(isStatic && "getStyleFromType".equals(m.name)
					&& ("(Lcom/hbm/inventory/fluid/FluidType;)" + DESC_STYLE).equals(m.desc)) {
				if(wrapObjReturnArg(m, 0, "overrideStyle", "(Ljava/lang/Object;Ljava/lang/Object;)" + DESC_STYLE)) {
					patched++;
				}
			}
		}

		if(patched == 0) {
			System.err.println("[MakeNTMGreatAgain] 警告: EntityChemical 未命中任何补丁点，化学喷射器特色效果不生效");
			return bytes;
		}
		System.out.println("[MakeNTMGreatAgain] EntityChemical 化学喷射器补丁完成（" + patched + " 处）");
		ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
		node.accept(writer);
		return writer.toByteArray();
	}

	private byte[] patchRenderChemical(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);

		int patched = 0;
		for(MethodNode m : node.methods) {
			if((m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) != 0) continue;
			if(!"renderGasCloud".equals(m.name)) continue;
			Type[] args = Type.getArgumentTypes(m.desc);
			if(args.length != 2 || args[0].getSort() != Type.OBJECT || args[1].getSort() != Type.FLOAT) continue;
			if(Type.getReturnType(m.desc).getSort() != Type.VOID) continue;

			AbstractInsnNode first = firstRealInsn(m);
			if(first == null) continue;

			LabelNode cont = new LabelNode();
			InsnList ins = new InsnList();
			ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
			ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
			ins.add(new VarInsnNode(Opcodes.FLOAD, 2));
			ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, RENDER_HOOK,
					"renderCustomGasCloud", "(Ljava/lang/Object;Ljava/lang/Object;F)Z", false));
			ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
			ins.add(new InsnNode(Opcodes.RETURN));
			ins.add(cont);
			addSameFrameIfNeeded(ins, node);
			m.instructions.insertBefore(first, ins);
			patched++;
		}

		if(patched == 0) {
			System.err.println("[MakeNTMGreatAgain] 警告: RenderChemical 未命中 renderGasCloud");
			return bytes;
		}
		System.out.println("[MakeNTMGreatAgain] RenderChemical 气雾染色补丁完成（" + patched + " 处）");
		ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
		node.accept(writer);
		return writer.toByteArray();
	}

	private boolean patchSetFluid(MethodNode m) {
		List<AbstractInsnNode> rets = findOpcodes(m, Opcodes.ARETURN);
		if(rets.isEmpty()) return false;
		for(AbstractInsnNode ret : rets) {
			InsnList ins = new InsnList();
			ins.add(new InsnNode(Opcodes.DUP));
			ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "onChemicalFluidSet", "(Ljava/lang/Object;)V", false));
			m.instructions.insertBefore(ret, ins);
		}
		return true;
	}

	private boolean patchOnUpdate(ClassNode node, MethodNode m) {
		AbstractInsnNode first = firstRealInsn(m);
		if(first == null) return false;

		// 复用方法体内原本调用的 super.onUpdate()（自动兼容 MCP/SRG 方法名与父类名）
		String superOwner = node.superName != null ? node.superName : "com/hbm/entity/projectile/EntityThrowableNT";
		String superName = m.name;
		for(AbstractInsnNode n = m.instructions.getFirst(); n != null; n = n.getNext()) {
			if(n.getOpcode() == Opcodes.INVOKESPECIAL && n instanceof MethodInsnNode) {
				MethodInsnNode mi = (MethodInsnNode) n;
				if("()V".equals(mi.desc) && ("onUpdate".equals(mi.name) || "func_70071_h_".equals(mi.name))) {
					superOwner = mi.owner;
					superName = mi.name;
					break;
				}
			}
		}

		LabelNode cont = new LabelNode();
		InsnList ins = new InsnList();
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "onChemicalTickPre", "(Ljava/lang/Object;)Z", false));
		ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, superOwner, superName, "()V", false));
		ins.add(new InsnNode(Opcodes.RETURN));
		ins.add(cont);
		addSameFrameIfNeeded(ins, node);
		m.instructions.insertBefore(first, ins);
		return true;
	}

	private boolean patchAffect(ClassNode node, MethodNode m) {
		AbstractInsnNode first = firstRealInsn(m);
		if(first == null) return false;

		LabelNode cont = new LabelNode();
		InsnList ins = new InsnList();
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
		ins.add(new VarInsnNode(Opcodes.DLOAD, 2));
		ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"onChemicalAffect", "(Ljava/lang/Object;Ljava/lang/Object;D)Z", false));
		ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
		ins.add(new InsnNode(Opcodes.RETURN));
		ins.add(cont);
		addSameFrameIfNeeded(ins, node);
		m.instructions.insertBefore(first, ins);
		return true;
	}

	private boolean patchOnImpact(ClassNode node, MethodNode m) {
		AbstractInsnNode first = firstRealInsn(m);
		if(first == null) return false;

		LabelNode cont = new LabelNode();
		InsnList ins = new InsnList();
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
		ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"onChemicalImpact", "(Ljava/lang/Object;Ljava/lang/Object;)Z", false));
		ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
		ins.add(new InsnNode(Opcodes.RETURN));
		ins.add(cont);
		addSameFrameIfNeeded(ins, node);
		m.instructions.insertBefore(first, ins);
		return true;
	}

	private boolean wrapCat1ReturnThis(MethodNode m, int returnOpcode, String hookMethod, String hookDesc) {
		List<AbstractInsnNode> rets = findOpcodes(m, returnOpcode);
		if(rets.isEmpty()) return false;
		for(AbstractInsnNode ret : rets) {
			InsnList ins = new InsnList();
			ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
			ins.add(new InsnNode(Opcodes.SWAP));
			ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, hookMethod, hookDesc, false));
			m.instructions.insertBefore(ret, ins);
		}
		return true;
	}

	private boolean wrapDoubleReturnThis(MethodNode m, String hookMethod, String hookDesc) {
		List<AbstractInsnNode> rets = findOpcodes(m, Opcodes.DRETURN);
		if(rets.isEmpty()) return false;
		for(AbstractInsnNode ret : rets) {
			InsnList ins = new InsnList();
			// [D] -> ALOAD 0 -> [D, this] -> DUP_X2 (form 2) -> [this, D, this] -> POP -> [this, D]
			ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
			ins.add(new InsnNode(Opcodes.DUP_X2));
			ins.add(new InsnNode(Opcodes.POP));
			ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, hookMethod, hookDesc, false));
			m.instructions.insertBefore(ret, ins);
		}
		return true;
	}

	private boolean wrapObjReturnArg(MethodNode m, int argLocalIndex, String hookMethod, String hookDesc) {
		List<AbstractInsnNode> rets = findOpcodes(m, Opcodes.ARETURN);
		if(rets.isEmpty()) return false;
		for(AbstractInsnNode ret : rets) {
			InsnList ins = new InsnList();
			ins.add(new VarInsnNode(Opcodes.ALOAD, argLocalIndex));
			ins.add(new InsnNode(Opcodes.SWAP));
			ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, hookMethod, hookDesc, false));
			m.instructions.insertBefore(ret, ins);
		}
		return true;
	}

	private static List<AbstractInsnNode> findOpcodes(MethodNode m, int opcode) {
		List<AbstractInsnNode> list = new ArrayList<AbstractInsnNode>();
		for(AbstractInsnNode n = m.instructions.getFirst(); n != null; n = n.getNext()) {
			if(n.getOpcode() == opcode) list.add(n);
		}
		return list;
	}

	private static AbstractInsnNode firstRealInsn(MethodNode m) {
		AbstractInsnNode n = m.instructions.getFirst();
		while(n != null && (n instanceof LabelNode || n instanceof LineNumberNode || n instanceof FrameNode)) {
			n = n.getNext();
		}
		return n;
	}

	private static void addSameFrameIfNeeded(InsnList ins, ClassNode node) {
		if((node.version & 0xFFFF) >= Opcodes.V1_6) {
			ins.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
		}
	}
}
