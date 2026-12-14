package com.makentmgreatagain.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/**
 * 复用 HBM 原版/航天版「空气进气机」({@code TileEntityMachineIntake} 与 {@code MachineIntake}) 的 ASM 补丁：
 * <ol>
 *   <li>{@code TileEntityMachineIntake.updateEntity / func_145845_h} 入口注入 {@code EuropaIntakeHook.preUpdate(this)}；</li>
 *   <li>若存在航天版 {@code canCompress()Z} 则在其入口注入 {@code EuropaIntakeHook.canCompressCustom(this)}；
 *       否则（原版 HBM）在 {@code updateEntity} 内拦截 {@code compair.setFill(maxFill)}，改由 {@code EuropaIntakeHook.tryExtractAndFill} 条件充气；</li>
 *   <li>{@code TileEntityMachineIntake.canConnect(FluidType, ForgeDirection)} 入口按可切换环境限制水平连接流体；</li>
 *   <li>{@code MachineIntake.printHook} 调用 {@code ILookOverlay.printGeneric} 前注入准星 HUD 停抽/禁抽红色提示。</li>
 * </ol>
 */
public class EuropaIntakeTransformer implements IClassTransformer {

	private static final String TARGET_TE = "com.hbm.tileentity.machine.TileEntityMachineIntake";
	private static final String TARGET_BLOCK = "com.hbm.blocks.machine.MachineIntake";
	private static final String HOOK = "com/makentmgreatagain/hook/EuropaIntakeHook";
	private static final String CAN_CONNECT_DESC = "(Lcom/hbm/inventory/fluid/FluidType;Lnet/minecraftforge/common/util/ForgeDirection;)Z";
	private static final String ACTIVATE_DESC = "(Lnet/minecraft/world/World;IIILnet/minecraft/entity/player/EntityPlayer;IFFF)Z";

	@Override
	public byte[] transform(String name, String transformedName, byte[] basicClass) {
		if(basicClass == null) return null;
		if(!TARGET_TE.equals(transformedName) && !TARGET_BLOCK.equals(transformedName)) return basicClass;

		try {
			if(TARGET_TE.equals(transformedName)) {
				return patchTileEntity(basicClass);
			}
			return patchBlock(basicClass);
		} catch(Throwable t) {
			System.out.println("[MakeNTMGreatAgain] 空气进气机补丁跳过: " + transformedName);
			t.printStackTrace();
			return basicClass;
		}
	}

	private byte[] patchTileEntity(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);

		boolean hasCanCompress = false;
		for(MethodNode m : node.methods) {
			if("canCompress".equals(m.name) && "()Z".equals(m.desc)) {
				hasCanCompress = true;
				break;
			}
		}

		boolean patchedUpdate = false;
		boolean patchedFill = false;
		boolean patchedCanCompress = false;
		boolean patchedConnect = false;

		for(MethodNode m : node.methods) {
			if("()V".equals(m.desc) && ("updateEntity".equals(m.name) || "func_145845_h".equals(m.name))) {
				insertPreUpdate(m);
				patchedUpdate = true;
				if(!hasCanCompress) {
					patchedFill = interceptCompairSetFill(m);
				}
			} else if("canCompress".equals(m.name) && "()Z".equals(m.desc)) {
				insertCanCompressOverride(node, m);
				patchedCanCompress = true;
			} else if("canConnect".equals(m.name) && CAN_CONNECT_DESC.equals(m.desc)) {
				insertCanConnectOverride(node, m);
				patchedConnect = true;
			}
		}

		if(!patchedUpdate && !patchedConnect && !patchedCanCompress) {
			System.out.println("[MakeNTMGreatAgain] 警告: TileEntityMachineIntake 未匹配到目标方法，跳过补丁");
			return bytes;
		}
		System.out.println("[MakeNTMGreatAgain] TileEntityMachineIntake 已注入进气机补丁 (update="
				+ patchedUpdate + ", setFillGate=" + patchedFill
				+ ", canCompress=" + patchedCanCompress + ", canConnect=" + patchedConnect + ")");

		ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
		node.accept(writer);
		return writer.toByteArray();
	}

	private byte[] patchBlock(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);

		boolean patchedHud = false;
		boolean isSrg = false;
		for(MethodNode m : node.methods) {
			if("func_149915_a".equals(m.name)) {
				isSrg = true;
			}
			if(!"printHook".equals(m.name)) continue;
			for(AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
				if(insn.getOpcode() != Opcodes.INVOKESTATIC || !(insn instanceof MethodInsnNode)) continue;
				MethodInsnNode mi = (MethodInsnNode) insn;
				if("com/hbm/blocks/ILookOverlay".equals(mi.owner) && "printGeneric".equals(mi.name)) {
					InsnList ins = new InsnList();
					ins.add(new InsnNode(Opcodes.DUP));
					ins.add(new VarInsnNode(Opcodes.ALOAD, 2));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 3));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 4));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 5));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
							"appendIntakeHudStatus", "(Ljava/util/List;Ljava/lang/Object;III)V", false));
					m.instructions.insertBefore(mi, ins);
					patchedHud = true;
					break;
				}
			}
		}

		boolean patchedActivate = patchOnBlockActivated(node, isSrg);

		if(!patchedHud && !patchedActivate) {
			System.out.println("[MakeNTMGreatAgain] 警告: MachineIntake 未匹配到目标方法，跳过方块补丁");
			return bytes;
		}
		System.out.println("[MakeNTMGreatAgain] MachineIntake 已注入方块补丁 (hud=" + patchedHud + ", activate=" + patchedActivate + ")");

		ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
		node.accept(writer);
		return writer.toByteArray();
	}

	private static boolean patchOnBlockActivated(ClassNode node, boolean isSrg) {
		String activateName = isSrg ? "func_149727_a" : "onBlockActivated";
		MethodNode existing = null;
		for(MethodNode m : node.methods) {
			if(ACTIVATE_DESC.equals(m.desc)
					&& ("onBlockActivated".equals(m.name) || "func_149727_a".equals(m.name))) {
				existing = m;
				break;
			}
		}

		if(existing != null) {
			AbstractInsnNode first = firstRealInsn(existing);
			if(first == null) return false;
			LabelNode cont = new LabelNode();
			InsnList ins = new InsnList();
			ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
			ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
			ins.add(new VarInsnNode(Opcodes.ILOAD, 2));
			ins.add(new VarInsnNode(Opcodes.ILOAD, 3));
			ins.add(new VarInsnNode(Opcodes.ILOAD, 4));
			ins.add(new VarInsnNode(Opcodes.ALOAD, 5));
			ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
					"onBlockActivated", "(Ljava/lang/Object;Ljava/lang/Object;IIILjava/lang/Object;)Z", false));
			ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
			ins.add(new InsnNode(Opcodes.ICONST_1));
			ins.add(new InsnNode(Opcodes.IRETURN));
			ins.add(cont);
			addSameFrameIfNeeded(ins, node);
			existing.instructions.insertBefore(first, ins);
			return true;
		}

		MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, activateName, ACTIVATE_DESC, null, null);
		m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
		m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
		m.instructions.add(new VarInsnNode(Opcodes.ILOAD, 2));
		m.instructions.add(new VarInsnNode(Opcodes.ILOAD, 3));
		m.instructions.add(new VarInsnNode(Opcodes.ILOAD, 4));
		m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 5));
		m.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"onBlockActivated", "(Ljava/lang/Object;Ljava/lang/Object;IIILjava/lang/Object;)Z", false));
		m.instructions.add(new InsnNode(Opcodes.IRETURN));
		node.methods.add(m);
		return true;
	}

	private static AbstractInsnNode firstRealInsn(MethodNode m) {
		AbstractInsnNode insn = m.instructions.getFirst();
		while(insn != null && (insn instanceof LabelNode || insn instanceof LineNumberNode)) {
			insn = insn.getNext();
		}
		return insn;
	}

	private static void addSameFrameIfNeeded(InsnList ins, ClassNode node) {
		if((node.version & 0xFFFF) >= Opcodes.V1_6) {
			ins.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
		}
	}

	private static void insertPreUpdate(MethodNode m) {
		AbstractInsnNode first = firstRealInsn(m);
		if(first == null) return;
		InsnList ins = new InsnList();
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"preUpdate", "(Ljava/lang/Object;)V", false));
		m.instructions.insertBefore(first, ins);
	}

	private static boolean interceptCompairSetFill(MethodNode m) {
		boolean patched = false;
		for(AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
			if(insn.getOpcode() != Opcodes.INVOKEVIRTUAL || !(insn instanceof MethodInsnNode)) continue;
			MethodInsnNode mi = (MethodInsnNode) insn;
			if("com/hbm/inventory/fluid/tank/FluidTank".equals(mi.owner)
					&& "setFill".equals(mi.name)
					&& "(I)V".equals(mi.desc)) {
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
						"tryExtractAndFill", "(Ljava/lang/Object;ILjava/lang/Object;)V", false));
				AbstractInsnNode lastInserted = ins.getLast();
				m.instructions.insertBefore(mi, ins);
				m.instructions.remove(mi);
				insn = lastInserted;
				patched = true;
			}
		}
		return patched;
	}

	private static void insertCanCompressOverride(ClassNode node, MethodNode m) {
		AbstractInsnNode first = firstRealInsn(m);
		if(first == null) return;

		LabelNode cont = new LabelNode();
		InsnList ins = new InsnList();
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"isSwitchableIntake", "(Ljava/lang/Object;)Z", false));
		ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"canCompressCustom", "(Ljava/lang/Object;)Z", false));
		ins.add(new InsnNode(Opcodes.IRETURN));
		ins.add(cont);
		addSameFrameIfNeeded(ins, node);
		m.instructions.insertBefore(first, ins);
	}

	private static void insertCanConnectOverride(ClassNode node, MethodNode m) {
		AbstractInsnNode first = firstRealInsn(m);
		if(first == null) return;

		LabelNode cont = new LabelNode();
		InsnList ins = new InsnList();
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"isSwitchableIntake", "(Ljava/lang/Object;)Z", false));
		ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
		ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
		ins.add(new VarInsnNode(Opcodes.ALOAD, 1));
		ins.add(new VarInsnNode(Opcodes.ALOAD, 2));
		ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
				"canConnectEuropa", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Z", false));
		ins.add(new InsnNode(Opcodes.IRETURN));
		ins.add(cont);
		addSameFrameIfNeeded(ins, node);
		m.instructions.insertBefore(first, ins);
	}
}
