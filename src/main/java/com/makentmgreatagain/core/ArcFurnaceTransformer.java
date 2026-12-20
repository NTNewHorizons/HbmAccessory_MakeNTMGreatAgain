package com.makentmgreatagain.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.util.ListIterator;

/**
 * 不 import 任何 net.minecraft / com.hbm 类，只用字符串。
 * coremod 由系统类加载器加载，import MC 类会导致重复加载与 ClassCastException。
 */
public class ArcFurnaceTransformer implements IClassTransformer {

	private static final String HOOK = "com/makentmgreatagain/hook/ElectrodeHook";

	/** 判定逻辑所在类。以后支持航天版，往这个数组加类名即可。 */
	private static final String[] CHECK_CLASSES = {
		"com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge",
		"com.hbm.inventory.container.ContainerMachineArcFurnaceLarge"
	};

	private static final String DAMAGE_CLASS = "com.hbm.items.machine.ItemArcElectrode";
	private static final String SLOT_CLASS = "com.hbm.inventory.container.ContainerMachineArcFurnaceLarge$SlotArcFurnace";

	@Override
	public byte[] transform(String name, String transformedName, byte[] basicClass) {
		if (basicClass == null) return null;

		try {
			for (String target : CHECK_CLASSES) {
				if (transformedName.equals(target)) {
					byte[] patched = patchChecks(basicClass, transformedName);
					if (transformedName.equals("com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge")) {
						patched = patchLargeArcFurnaceMethods(patched);
					}
					return patched;
				}
			}
			if (transformedName.equals(DAMAGE_CLASS)) return patchDamage(basicClass);
			if (transformedName.equals(SLOT_CLASS)) return patchSlotValid(basicClass);
		} catch (Throwable t) {
			// 兜底：换了 HBM 版本、字节码模式对不上时，放弃补丁返回原字节码，
			// 而不是让异常冒到 LaunchWrapper 导致游戏启动直接崩溃
			System.out.println("[MakeNTMGreatAgain] 电弧炉补丁跳过（与本版本字节码不匹配）: " + transformedName);
			t.printStackTrace();
		}
		return basicClass;
	}

	/** 规则一：GETSTATIC arc_electrode + IF_ACMPxx → INVOKESTATIC hook + IFNExx */
	private byte[] patchChecks(byte[] bytes, String cls) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);

		int count = 0;
		for (MethodNode m : node.methods) {
			ListIterator<AbstractInsnNode> it = m.instructions.iterator();
			while (it.hasNext()) {
				AbstractInsnNode insn = it.next();
				if (insn.getOpcode() != Opcodes.GETSTATIC) continue;

				FieldInsnNode f = (FieldInsnNode) insn;
				// 只匹配 owner + 字段名，不匹配描述符：这样混淆前后都能命中
				if (!f.owner.equals("com/hbm/items/ModItems")) continue;
				String hookMethod;
				if (f.name.equals("arc_electrode")) {
					hookMethod = "isArcElectrode";
				} else if (f.name.equals("arc_electrode_burnt")) {
					hookMethod = "isBurntArcElectrode";
				} else {
					continue;
				}

				AbstractInsnNode next = f.getNext();
				if (next == null) continue;
				int op = next.getOpcode();
				if (op != Opcodes.IF_ACMPEQ && op != Opcodes.IF_ACMPNE) continue;

				JumpInsnNode jump = (JumpInsnNode) next;

				m.instructions.set(f, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
					hookMethod, "(Ljava/lang/Object;)Z", false));
				m.instructions.set(jump, new JumpInsnNode(
					op == Opcodes.IF_ACMPEQ ? Opcodes.IFNE : Opcodes.IFEQ, jump.label));
				count++;
			}
		}

		if (count == 0) {
			System.out.println("[MakeNTMGreatAgain] 警告: " + cls + " 未找到电极判定，补丁可能失效");
			return bytes;
		}
		System.out.println("[MakeNTMGreatAgain] " + cls + " 已替换 " + count + " 处电极判定");

		ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
		node.accept(writer);
		return writer.toByteArray();
	}

	/** 规则二：damage() 开头插入 int r = hook.damageCustomElectrode(stack); if (r >= 0) return r != 0; */
	private byte[] patchDamage(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, ClassReader.EXPAND_FRAMES);

		boolean done = false;
		for (MethodNode m : node.methods) {
			if (!m.name.equals("damage")) continue;
			if (!m.desc.endsWith(")Z")) continue;
			// 不匹配完整 desc，因为 ItemStack 的混淆名在开发/生产环境不同
			if (org.objectweb.asm.Type.getArgumentTypes(m.desc).length != 1) continue;

			AbstractInsnNode first = m.instructions.getFirst();
			while (first != null && (first instanceof LabelNode || first instanceof LineNumberNode)) {
				first = first.getNext();
			}
			if (first == null) continue;

			LabelNode cont = new LabelNode();
			InsnList ins = new InsnList();
			ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
			ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"damageCustomElectrode", "(Ljava/lang/Object;)I", false));
			ins.add(new InsnNode(Opcodes.DUP));
			ins.add(new JumpInsnNode(Opcodes.IFLT, cont));
			ins.add(new InsnNode(Opcodes.IRETURN));
			ins.add(cont);
			ins.add(new InsnNode(Opcodes.POP));

			m.instructions.insertBefore(first, ins);
			done = true;
			break;
		}

		if (!done) {
			System.out.println("[MakeNTMGreatAgain] 警告: 未找到 ItemArcElectrode.damage，自定义电极耐久补丁未生效");
			return bytes;
		}
		System.out.println("[MakeNTMGreatAgain] ItemArcElectrode.damage 已挂载自定义电极耐久分发（CMB 无损 / 锆钛 1000 耐久）");

		ClassWriter writer = newSafeFrameWriter(reader);
		node.accept(writer);
		return writer.toByteArray();
	}

	private static ClassWriter newSafeFrameWriter(ClassReader reader) {
		return new ClassWriter(reader, ClassWriter.COMPUTE_FRAMES) {
			@Override
			protected String getCommonSuperClass(String type1, String type2) {
				try {
					return super.getCommonSuperClass(type1, type2);
				} catch (Throwable t) {
					return "java/lang/Object";
				}
			}
		};
	}

	/** 规则三：SlotArcFurnace.isItemValid(ItemStack) 开头放行可加热的定制锻刀剑胚 */
	private byte[] patchSlotValid(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, ClassReader.EXPAND_FRAMES);

		boolean done = false;
		for (MethodNode m : node.methods) {
			if (!m.desc.endsWith(")Z")) continue;
			if (org.objectweb.asm.Type.getArgumentTypes(m.desc).length != 1) continue;
			if (!m.name.equals("isItemValid") && !m.name.equals("func_75214_a") && !m.name.equals("a")) continue;

			AbstractInsnNode first = m.instructions.getFirst();
			while (first != null && (first instanceof LabelNode || first instanceof LineNumberNode)) {
				first = first.getNext();
			}
			if (first == null) continue;

			LabelNode cont = new LabelNode();
			InsnList ins = new InsnList();
			ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
			ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"isHeatableForgeSword", "(Ljava/lang/Object;)Z", false));
			ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
			ins.add(new InsnNode(Opcodes.ICONST_1));
			ins.add(new InsnNode(Opcodes.IRETURN));
			ins.add(cont);

			m.instructions.insertBefore(first, ins);
			done = true;
			break;
		}

		if (!done) {
			System.out.println("[MakeNTMGreatAgain] 警告: 未找到 SlotArcFurnace.isItemValid，定制剑胚将仅能从队列送入");
			return bytes;
		}
		System.out.println("[MakeNTMGreatAgain] SlotArcFurnace.isItemValid 已放行定制锻刀剑胚");

		ClassWriter writer = newSafeFrameWriter(reader);
		node.accept(writer);
		return writer.toByteArray();
	}

	/**
	 * 规则四：TileEntityMachineArcFurnaceLarge 放行定制剑胚的原料判定与入槽判定，同时阻止物流系统/漏斗/AE2 抽走剑胚：
	 * - hasIngredients()Z
	 * - isItemValidForSlot(int, ItemStack)Z / func_94041_b / b
	 * - canInsertItem(int, ItemStack, int)Z / func_102007_a / a
	 * - canExtractItem(int, ItemStack, int)Z / func_102008_b / b
	 * - collectRequested(ItemStack, boolean)ItemStack
	 * - getAvailableItemFromSlot(int)ItemStack
	 */
	private byte[] patchLargeArcFurnaceMethods(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, ClassReader.EXPAND_FRAMES);

		boolean patchedHasIng = false;
		boolean patchedValid = false;
		boolean patchedInsert = false;
		boolean patchedExtract = false;
		boolean patchedCollect = false;
		boolean patchedAvailable = false;
		boolean patchedProcess = false;

		for (MethodNode m : node.methods) {
			org.objectweb.asm.Type[] args = org.objectweb.asm.Type.getArgumentTypes(m.desc);
			boolean returnsBool = m.desc.endsWith(")Z");
			boolean returnsObj = org.objectweb.asm.Type.getReturnType(m.desc).getSort() == org.objectweb.asm.Type.OBJECT;

			if (!patchedProcess && m.name.equals("process") && m.desc.equals("()V")) {
				ListIterator<AbstractInsnNode> pit = m.instructions.iterator();
				while (pit.hasNext()) {
					AbstractInsnNode pi = pit.next();
					if (pi.getOpcode() == Opcodes.RETURN) {
						InsnList pins = new InsnList();
						pins.add(new VarInsnNode(Opcodes.ALOAD, 0));
						pins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
							"convertBurntElectrodes", "(Ljava/lang/Object;)V", false));
						m.instructions.insertBefore(pi, pins);
						patchedProcess = true;
					}
				}
			}

			AbstractInsnNode first = m.instructions.getFirst();
			while (first != null && (first instanceof LabelNode || first instanceof LineNumberNode)) {
				first = first.getNext();
			}
			if (first == null) continue;

			if (!patchedHasIng && returnsBool && args.length == 0 && m.name.equals("hasIngredients")) {
				LabelNode cont = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
					"hasHeatableForgeSword", "(Ljava/lang/Object;)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
				ins.add(new InsnNode(Opcodes.ICONST_1));
				ins.add(new InsnNode(Opcodes.IRETURN));
				ins.add(cont);
				m.instructions.insertBefore(first, ins);
				patchedHasIng = true;
			} else if (!patchedValid && returnsBool && args.length == 2
					&& args[0].getSort() == org.objectweb.asm.Type.INT
					&& (m.name.equals("isItemValidForSlot") || m.name.equals("func_94041_b") || m.name.equals("b"))) {
				LabelNode cont = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ILOAD, 1));
				ins.add(new InsnNode(Opcodes.ICONST_4));
				ins.add(new JumpInsnNode(Opcodes.IF_ICMPLE, cont));
				ins.add(new VarInsnNode(Opcodes.ALOAD, 2));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
					"isHeatableForgeSword", "(Ljava/lang/Object;)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
				ins.add(new InsnNode(Opcodes.ICONST_1));
				ins.add(new InsnNode(Opcodes.IRETURN));
				ins.add(cont);
				m.instructions.insertBefore(first, ins);
				patchedValid = true;
			} else if (!patchedInsert && returnsBool && args.length == 3
					&& args[0].getSort() == org.objectweb.asm.Type.INT
					&& args[2].getSort() == org.objectweb.asm.Type.INT
					&& (m.name.equals("canInsertItem") || m.name.equals("func_102007_a") || m.name.equals("a"))) {
				LabelNode cont = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ILOAD, 1));
				ins.add(new IntInsnNode(Opcodes.BIPUSH, 25));
				ins.add(new JumpInsnNode(Opcodes.IF_ICMPLT, cont));
				ins.add(new VarInsnNode(Opcodes.ALOAD, 2));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
					"isHeatableForgeSword", "(Ljava/lang/Object;)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
				ins.add(new InsnNode(Opcodes.ICONST_1));
				ins.add(new InsnNode(Opcodes.IRETURN));
				ins.add(cont);
				m.instructions.insertBefore(first, ins);
				patchedInsert = true;
			} else if (!patchedExtract && returnsBool && args.length == 3
					&& args[0].getSort() == org.objectweb.asm.Type.INT
					&& args[2].getSort() == org.objectweb.asm.Type.INT
					&& (m.name.equals("canExtractItem") || m.name.equals("func_102008_b") || m.name.equals("b"))) {
				LabelNode cont = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ALOAD, 2));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
					"isHeatableForgeSword", "(Ljava/lang/Object;)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
				ins.add(new InsnNode(Opcodes.ICONST_0));
				ins.add(new InsnNode(Opcodes.IRETURN));
				ins.add(cont);
				m.instructions.insertBefore(first, ins);
				patchedExtract = true;
			} else if (!patchedCollect && returnsObj && args.length == 2
					&& args[1].getSort() == org.objectweb.asm.Type.BOOLEAN
					&& m.name.equals("collectRequested")) {
				LabelNode cont = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
					"isHeatableForgeSword", "(Ljava/lang/Object;)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
				ins.add(new InsnNode(Opcodes.ACONST_NULL));
				ins.add(new InsnNode(Opcodes.ARETURN));
				ins.add(cont);
				m.instructions.insertBefore(first, ins);
				patchedCollect = true;
			} else if (!patchedAvailable && returnsObj && args.length == 1
					&& args[0].getSort() == org.objectweb.asm.Type.INT
					&& m.name.equals("getAvailableItemFromSlot")) {
				LabelNode cont = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
				ins.add(new VarInsnNode(Opcodes.ILOAD, 1));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
					"isSlotHeatableForgeSword", "(Ljava/lang/Object;I)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
				ins.add(new InsnNode(Opcodes.ACONST_NULL));
				ins.add(new InsnNode(Opcodes.ARETURN));
				ins.add(cont);
				m.instructions.insertBefore(first, ins);
				patchedAvailable = true;
			}
		}

		if (!patchedHasIng && !patchedValid && !patchedInsert && !patchedExtract && !patchedCollect && !patchedAvailable && !patchedProcess) {
			System.out.println("[MakeNTMGreatAgain] 警告: TileEntityMachineArcFurnaceLarge 未命中任何剑胚/电极补丁");
			return bytes;
		}
		System.out.println("[MakeNTMGreatAgain] TileEntityMachineArcFurnaceLarge 补丁: hasIngredients="
				+ patchedHasIng + ", isItemValidForSlot=" + patchedValid + ", canInsertItem=" + patchedInsert
				+ ", canExtractItem=" + patchedExtract + ", collectRequested=" + patchedCollect
				+ ", getAvailableItemFromSlot=" + patchedAvailable + ", process=" + patchedProcess);

		ClassWriter writer = newSafeFrameWriter(reader);
		node.accept(writer);
		return writer.toByteArray();
	}
}
