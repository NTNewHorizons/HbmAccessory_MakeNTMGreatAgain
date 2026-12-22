package com.makentmgreatagain.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/**
 * 欧罗巴维度综合环境限制、排液管杂气拦截与污染隔离 ASM 转换器（零修改 {@code com.hbm.*}，严格由 {@code EuropaLostMode.isEuropaWorld} 门控）：
 * <ol>
 *   <li><b>冷却塔全局禁用</b>：{@code TileEntityCondenser.extraCondition} + {@code MachineTowerSmall/Large.printHook}；</li>
 *   <li><b>精密/化工机器洁净室准入</b>：{@code ModuleMachineBase.canProcess} + 离心机/气体离心机/混料机/结晶器/焊接台/电弧焊机/电解槽；</li>
 *   <li><b>燃烧类设备（对齐 HBM Space 与原版 HBM）</b>：航天版 {@code TileEntityMachineBase.breatheAir} + 原版 HBM 对应燃烧机组与原版熔炉；</li>
 *   <li><b>排液管/储罐气体排放拦截</b>：{@code FluidTrait.onRelease}；</li>
 *   <li><b>污染系统隔离与防渲染冲突</b>：{@code PollutionHandler.incrementPollution} / {@code handleWorldDestruction}、{@code EntityEffectHandler.handlePollution}、{@code ModEventHandlerRenderer.thickenFog/tintFog}。</li>
 * </ol>
 */
public class EuropaEnvironmentTransformer implements IClassTransformer {

	private static final String MACHINE_HOOK = "com/makentmgreatagain/hook/EuropaMachineEnvHook";
	private static final String FLUID_HOOK = "com/makentmgreatagain/hook/EuropaFluidReleaseHook";
	private static final String POLLUTION_HOOK = "com/makentmgreatagain/hook/EuropaPollutionHook";

	@Override
	public byte[] transform(String name, String transformedName, byte[] basicClass) {
		if(basicClass == null || transformedName == null) return basicClass;

		try {
			// 1. 冷却塔全局禁用与 HUD 说明
			if("com.hbm.tileentity.machine.TileEntityCondenser".equals(transformedName)) {
				return patchCondenserExtraCondition(basicClass);
			}
			if("com.hbm.blocks.machine.MachineTowerSmall".equals(transformedName)
					|| "com.hbm.blocks.machine.MachineTowerLarge".equals(transformedName)) {
				return patchCoolingTowerPrintHook(basicClass, transformedName);
			}

			// 2. 精密与化工类机器（仅限达标正压洁净室）
			if("com.hbm.module.machine.ModuleMachineBase".equals(transformedName)) {
				return patchModuleMachineBase(basicClass);
			}
			if("com.hbm.tileentity.machine.TileEntityMachineCentrifuge".equals(transformedName)
					|| "com.hbm.tileentity.machine.TileEntityMachineMixer".equals(transformedName)
					|| "com.hbm.tileentity.machine.TileEntityMachineCrystallizer".equals(transformedName)
					|| "com.hbm.tileentity.machine.TileEntityMachineSolderingStation".equals(transformedName)
					|| "com.hbm.tileentity.machine.TileEntityMachineArcWelder".equals(transformedName)) {
				return patchPrecisionGate(basicClass, transformedName, "canProcess");
			}
			if("com.hbm.tileentity.machine.TileEntityMachineGasCent".equals(transformedName)) {
				return patchPrecisionGate(basicClass, transformedName, "canEnrich");
			}
			if("com.hbm.tileentity.machine.TileEntityElectrolyser".equals(transformedName)) {
				return patchPrecisionGates(basicClass, transformedName, new String[] { "canProcessFluid", "canProcessMetal" });
			}

			// 3. 燃烧类设备（航天版统一 breatheAir + 原版 HBM 对应燃烧机器 + 原版熔炉）
			if("com.hbm.tileentity.TileEntityMachineBase".equals(transformedName)) {
				return patchSpaceBreatheAir(basicClass);
			}
			if("com.hbm.tileentity.machine.TileEntityDiFurnace".equals(transformedName)) {
				return patchBaseCombustionBooleanGate(basicClass, transformedName, "canProcess");
			}
			if("com.hbm.tileentity.machine.TileEntityFurnaceBrick".equals(transformedName)
					|| "com.hbm.tileentity.machine.TileEntityFurnaceIron".equals(transformedName)) {
				return patchBaseCombustionBooleanGate(basicClass, transformedName, "canSmelt");
			}
			if("com.hbm.tileentity.machine.TileEntityMachineBlastFurnace".equals(transformedName)) {
				return patchBaseCombustionBooleanGate(basicClass, transformedName, "canOutput");
			}
			if("com.hbm.tileentity.machine.TileEntityMachineRotaryFurnace".equals(transformedName)) {
				return patchBaseCombustionBooleanGate(basicClass, transformedName, "canProcess");
			}
			if("com.hbm.tileentity.machine.TileEntityMachineTurbineGas".equals(transformedName)) {
				return patchBaseCombustionBooleanGate(basicClass, transformedName, "hasAcceptableFuel");
			}
			if("com.hbm.tileentity.machine.TileEntityMachineDiesel".equals(transformedName)) {
				return patchBaseCombustionVoidGate(basicClass, transformedName, "generate");
			}
			if("com.hbm.tileentity.machine.TileEntityHeaterOilburner".equals(transformedName)
					|| "com.hbm.tileentity.machine.TileEntityMachineCombustionEngine".equals(transformedName)) {
				return patchBaseCombustionFieldFilter(basicClass, transformedName, "isOn", false);
			}
			if("com.hbm.tileentity.machine.TileEntityMachineWoodBurner".equals(transformedName)) {
				return patchBaseCombustionFieldFilter(basicClass, transformedName, "isOn", true);
			}
			if("com.hbm.tileentity.machine.oil.TileEntityMachineGasFlare".equals(transformedName)) {
				return patchBaseCombustionFieldFilter(basicClass, transformedName, "doesBurn", false);
			}
			if("com.hbm.tileentity.machine.TileEntityMachineTurbofan".equals(transformedName)) {
				return patchBaseTurbofan(basicClass);
			}
			if("com.hbm.tileentity.machine.TileEntityFireboxBase".equals(transformedName)) {
				return patchBaseFirebox(basicClass);
			}
			if("net.minecraft.tileentity.TileEntityFurnace".equals(transformedName) || "apg".equals(name)) {
				return patchVanillaFurnace(basicClass);
			}

			// 4. 排液管/储罐气体排放统一入口
			if("com.hbm.inventory.fluid.trait.FluidTrait".equals(transformedName)) {
				return patchFluidTraitOnRelease(basicClass);
			}

			// 5. 污染系统隔离与渲染防冲突
			if("com.hbm.handler.pollution.PollutionHandler".equals(transformedName)) {
				return patchPollutionHandler(basicClass);
			}
			if("com.hbm.handler.EntityEffectHandler".equals(transformedName)) {
				return patchEntityEffectHandler(basicClass);
			}
			if("com.hbm.main.ModEventHandlerRenderer".equals(transformedName)) {
				return patchModEventHandlerRenderer(basicClass);
			}
		} catch(Throwable t) {
			System.out.println("[MakeNTMGreatAgain] EuropaEnvironmentTransformer 跳过异常类: " + transformedName);
			t.printStackTrace();
		}
		return basicClass;
	}

	// ---- 1. 冷却塔 ----

	private byte[] patchCondenserExtraCondition(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if("extraCondition".equals(m.name) && "(I)Z".equals(m.desc)) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
							"isBlockedCoolingTower", "(Lnet/minecraft/tileentity/TileEntity;)Z", false));
					ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
					ins.add(new InsnNode(Opcodes.ICONST_0));
					ins.add(new InsnNode(Opcodes.IRETURN));
					ins.add(cont);
					addSameFrameIfNeeded(ins, node);
					m.instructions.insertBefore(first, ins);
					patched = true;
				}
			}
		}
		return finish(reader, node, bytes, patched, "TileEntityCondenser.extraCondition");
	}

	private byte[] patchCoolingTowerPrintHook(byte[] bytes, String clsName) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if("printHook".equals(m.name)) {
				for(AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
					if(insn.getOpcode() == Opcodes.INVOKESTATIC && insn instanceof MethodInsnNode) {
						MethodInsnNode mi = (MethodInsnNode) insn;
						if("com/hbm/blocks/ILookOverlay".equals(mi.owner) && "printGeneric".equals(mi.name)
								&& mi.desc.endsWith("Ljava/util/List;)V")) {
							// 栈顶为 List text，局部变量 2 为 World world
							InsnList ins = new InsnList();
							ins.add(new InsnNode(Opcodes.DUP));
							ins.add(new VarInsnNode(Opcodes.ALOAD, 2));
							ins.add(new InsnNode(Opcodes.SWAP));
							ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
									"appendCoolingTowerOverlay", "(Lnet/minecraft/world/World;Ljava/util/List;)V", false));
							m.instructions.insertBefore(insn, ins);
							patched = true;
							break;
						}
					}
				}
			}
		}
		return finish(reader, node, bytes, patched, clsName + ".printHook");
	}

	// ---- 2. 精密与化工机器 ----

	private byte[] patchModuleMachineBase(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if("canProcess".equals(m.name) && m.desc.endsWith(")Z")) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
							"canModuleMachineProcess", "(Lcom/hbm/module/machine/ModuleMachineBase;)Z", false));
					ins.add(new JumpInsnNode(Opcodes.IFNE, cont));
					ins.add(new InsnNode(Opcodes.ICONST_0));
					ins.add(new InsnNode(Opcodes.IRETURN));
					ins.add(cont);
					addSameFrameIfNeeded(ins, node);
					m.instructions.insertBefore(first, ins);
					patched = true;
				}
			}
		}
		return finish(reader, node, bytes, patched, "ModuleMachineBase.canProcess");
	}

	private byte[] patchPrecisionGate(byte[] bytes, String clsName, String methodName) {
		return patchPrecisionGates(bytes, clsName, new String[] { methodName });
	}

	private byte[] patchPrecisionGates(byte[] bytes, String clsName, String[] methodNames) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if(!m.desc.endsWith(")Z")) continue;
			boolean match = false;
			for(String target : methodNames) {
				if(target.equals(m.name)) {
					match = true;
					break;
				}
			}
			if(!match) continue;
			AbstractInsnNode first = firstRealInsn(m);
			if(first != null) {
				LabelNode cont = new LabelNode();
				InsnList ins = new InsnList();
				ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
				ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
						"canOperatePrecisionOrChem", "(Lnet/minecraft/tileentity/TileEntity;)Z", false));
				ins.add(new JumpInsnNode(Opcodes.IFNE, cont));
				ins.add(new InsnNode(Opcodes.ICONST_0));
				ins.add(new InsnNode(Opcodes.IRETURN));
				ins.add(cont);
				addSameFrameIfNeeded(ins, node);
				m.instructions.insertBefore(first, ins);
				patched = true;
			}
		}
		return finish(reader, node, bytes, patched, clsName);
	}

	// ---- 3. 燃烧类设备（航天版 + 原版 HBM + 原版熔炉） ----

	private byte[] patchSpaceBreatheAir(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if("breatheAir".equals(m.name) && "(Lnet/minecraft/world/World;IIII)Z".equals(m.desc)
					&& (m.access & Opcodes.ACC_STATIC) != 0) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 1));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 2));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 3));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 4));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
							"interceptSpaceBreatheAir", "(Lnet/minecraft/world/World;IIII)I", false));
					ins.add(new InsnNode(Opcodes.DUP));
					ins.add(new JumpInsnNode(Opcodes.IFLT, cont));
					ins.add(new InsnNode(Opcodes.IRETURN));
					ins.add(cont);
					// 此时栈顶仍为负整数（-1），用 POP 清除以回到原始空栈
					if((node.version & 0xFFFF) >= Opcodes.V1_6) {
						ins.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] { Opcodes.INTEGER }));
					}
					ins.add(new InsnNode(Opcodes.POP));
					m.instructions.insertBefore(first, ins);
					patched = true;
				}
			}
		}
		return finish(reader, node, bytes, patched, "TileEntityMachineBase.breatheAir");
	}

	private byte[] patchBaseCombustionBooleanGate(byte[] bytes, String clsName, String methodName) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if(methodName.equals(m.name) && m.desc.endsWith(")Z")) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new InsnNode(Opcodes.ICONST_1));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
							"checkBaseHbmCombustion", "(Lnet/minecraft/tileentity/TileEntity;Z)Z", false));
					ins.add(new JumpInsnNode(Opcodes.IFNE, cont));
					ins.add(new InsnNode(Opcodes.ICONST_0));
					ins.add(new InsnNode(Opcodes.IRETURN));
					ins.add(cont);
					addSameFrameIfNeeded(ins, node);
					m.instructions.insertBefore(first, ins);
					patched = true;
				}
			}
		}
		return finish(reader, node, bytes, patched, clsName + "." + methodName);
	}

	private byte[] patchBaseCombustionVoidGate(byte[] bytes, String clsName, String methodName) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if(methodName.equals(m.name) && "()V".equals(m.desc)) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new InsnNode(Opcodes.ICONST_1));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
							"checkBaseHbmCombustion", "(Lnet/minecraft/tileentity/TileEntity;Z)Z", false));
					ins.add(new JumpInsnNode(Opcodes.IFNE, cont));
					ins.add(new InsnNode(Opcodes.RETURN));
					ins.add(cont);
					addSameFrameIfNeeded(ins, node);
					m.instructions.insertBefore(first, ins);
					patched = true;
				}
			}
		}
		return finish(reader, node, bytes, patched, clsName + "." + methodName);
	}

	private byte[] patchBaseCombustionFieldFilter(byte[] bytes, String clsName, String fieldName, boolean alsoFilterBurnTime) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if(!isUpdateEntity(m)) continue;
			for(AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
				if(insn.getOpcode() == Opcodes.GETFIELD && insn instanceof FieldInsnNode) {
					FieldInsnNode fi = (FieldInsnNode) insn;
					if(fieldName.equals(fi.name) && "Z".equals(fi.desc)) {
						InsnList ins = new InsnList();
						ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
						ins.add(new InsnNode(Opcodes.SWAP));
						ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
								"filterBaseCombustionFlag", "(Lnet/minecraft/tileentity/TileEntity;Z)Z", false));
						m.instructions.insert(insn, ins);
						insn = ins.getLast();
						patched = true;
					}
				} else if(alsoFilterBurnTime && insn.getOpcode() == Opcodes.INVOKEVIRTUAL && insn instanceof MethodInsnNode) {
					MethodInsnNode mi = (MethodInsnNode) insn;
					if("com/hbm/module/ModuleBurnTime".equals(mi.owner) && "getBurnTime".equals(mi.name)
							&& mi.desc.endsWith(")I")) {
						InsnList ins = new InsnList();
						ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
						ins.add(new InsnNode(Opcodes.SWAP));
						ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
								"filterBaseFuelIgniteTime", "(Lnet/minecraft/tileentity/TileEntity;I)I", false));
						m.instructions.insert(insn, ins);
						insn = ins.getLast();
						patched = true;
					}
				}
			}
		}
		return finish(reader, node, bytes, patched, clsName + "." + fieldName);
	}

	private byte[] patchBaseTurbofan(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if(!isUpdateEntity(m)) continue;
			for(AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
				if(insn.getOpcode() == Opcodes.INVOKESTATIC && insn instanceof MethodInsnNode) {
					MethodInsnNode mi = (MethodInsnNode) insn;
					if("java/lang/Math".equals(mi.owner) && "min".equals(mi.name) && "(II)I".equals(mi.desc)) {
						InsnList ins = new InsnList();
						ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
						ins.add(new InsnNode(Opcodes.SWAP));
						ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
								"filterBaseTurbofanBurn", "(Lnet/minecraft/tileentity/TileEntity;I)I", false));
						m.instructions.insert(insn, ins);
						patched = true;
						break;
					}
				}
			}
		}
		return finish(reader, node, bytes, patched, "TileEntityMachineTurbofan");
	}

	private byte[] patchBaseFirebox(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if(!isUpdateEntity(m)) continue;
			for(AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
				if(insn.getOpcode() == Opcodes.INVOKEVIRTUAL && insn instanceof MethodInsnNode) {
					MethodInsnNode mi = (MethodInsnNode) insn;
					if("com/hbm/module/ModuleBurnTime".equals(mi.owner) && "getBurnTime".equals(mi.name)
							&& mi.desc.endsWith(")I")) {
						InsnList ins = new InsnList();
						ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
						ins.add(new InsnNode(Opcodes.SWAP));
						ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
								"filterBaseFuelIgniteTime", "(Lnet/minecraft/tileentity/TileEntity;I)I", false));
						m.instructions.insert(insn, ins);
						insn = ins.getLast();
						patched = true;
					}
				} else if(insn.getOpcode() == Opcodes.GETFIELD && insn instanceof FieldInsnNode) {
					FieldInsnNode fi = (FieldInsnNode) insn;
					if("wasOn".equals(fi.name) && "Z".equals(fi.desc)) {
						InsnList ins = new InsnList();
						ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
						ins.add(new InsnNode(Opcodes.SWAP));
						ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
								"filterBaseFireboxWasOn", "(Lcom/hbm/tileentity/machine/TileEntityFireboxBase;Z)Z", false));
						m.instructions.insert(insn, ins);
						insn = ins.getLast();
						patched = true;
					}
				}
			}
		}
		return finish(reader, node, bytes, patched, "TileEntityFireboxBase");
	}

	private byte[] patchVanillaFurnace(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		// 默认 coremod 顺序早于 FMLDeobfTweaker，生产环境下原版 TileEntityFurnace 以 Notch 名 apg 进入
		boolean notch = "apg".equals(node.name);
		String furnaceDesc = notch ? "Lapg;" : "Lnet/minecraft/tileentity/TileEntityFurnace;";
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if("()Z".equals(m.desc)
					&& (notch ? "k".equals(m.name) : ("canSmelt".equals(m.name) || "func_145948_k".equals(m.name)))) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new InsnNode(Opcodes.ICONST_1));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MACHINE_HOOK,
							"checkVanillaFurnaceCombustion", "(" + furnaceDesc + "Z)Z", false));
					ins.add(new JumpInsnNode(Opcodes.IFNE, cont));
					ins.add(new InsnNode(Opcodes.ICONST_0));
					ins.add(new InsnNode(Opcodes.IRETURN));
					ins.add(cont);
					addSameFrameIfNeeded(ins, node);
					m.instructions.insertBefore(first, ins);
					patched = true;
				}
			}
		}
		return finish(reader, node, bytes, patched, "TileEntityFurnace.canSmelt");
	}

	// ---- 4. 排液管/储罐气体排放拦截 ----

	private byte[] patchFluidTraitOnRelease(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		String desc = "(Lnet/minecraft/world/World;IIILcom/hbm/inventory/fluid/FluidType;Lcom/hbm/inventory/fluid/tank/FluidTank;Lcom/hbm/inventory/fluid/trait/FluidTrait$FluidReleaseType;I)V";
		for(MethodNode m : node.methods) {
			if("onRelease".equals(m.name) && desc.equals(m.desc) && (m.access & Opcodes.ACC_STATIC) != 0) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 1));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 2));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 3));
					ins.add(new VarInsnNode(Opcodes.ALOAD, 4));
					ins.add(new VarInsnNode(Opcodes.ALOAD, 5));
					ins.add(new VarInsnNode(Opcodes.ALOAD, 6));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 7));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, FLUID_HOOK,
							"interceptFluidRelease",
							"(Lnet/minecraft/world/World;IIILcom/hbm/inventory/fluid/FluidType;Lcom/hbm/inventory/fluid/tank/FluidTank;Lcom/hbm/inventory/fluid/trait/FluidTrait$FluidReleaseType;I)Z",
							false));
					ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
					ins.add(new InsnNode(Opcodes.RETURN));
					ins.add(cont);
					addSameFrameIfNeeded(ins, node);
					m.instructions.insertBefore(first, ins);
					patched = true;
				}
			}
		}
		return finish(reader, node, bytes, patched, "FluidTrait.onRelease");
	}

	// ---- 5. 污染系统隔离与渲染防冲突 ----

	private byte[] patchPollutionHandler(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patchedInc = false;
		boolean patchedDest = false;
		String incDesc = "(Lnet/minecraft/world/World;IIILcom/hbm/handler/pollution/PollutionHandler$PollutionType;F)V";
		for(MethodNode m : node.methods) {
			if("incrementPollution".equals(m.name) && incDesc.equals(m.desc) && (m.access & Opcodes.ACC_STATIC) != 0) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 1));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 2));
					ins.add(new VarInsnNode(Opcodes.ILOAD, 3));
					ins.add(new VarInsnNode(Opcodes.ALOAD, 4));
					ins.add(new VarInsnNode(Opcodes.FLOAD, 5));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, POLLUTION_HOOK,
							"shouldDivertPollution",
							"(Lnet/minecraft/world/World;IIILcom/hbm/handler/pollution/PollutionHandler$PollutionType;F)Z",
							false));
					ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
					ins.add(new InsnNode(Opcodes.RETURN));
					ins.add(cont);
					addSameFrameIfNeeded(ins, node);
					m.instructions.insertBefore(first, ins);
					patchedInc = true;
				}
			} else if("handleWorldDestruction".equals(m.name) && "()V".equals(m.desc)) {
				for(AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
					if((insn.getOpcode() == Opcodes.INVOKEVIRTUAL || insn.getOpcode() == Opcodes.INVOKEINTERFACE)
							&& insn instanceof MethodInsnNode) {
						MethodInsnNode mi = (MethodInsnNode) insn;
						if("entrySet".equals(mi.name) && "()Ljava/util/Set;".equals(mi.desc)) {
							InsnList ins = new InsnList();
							ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, POLLUTION_HOOK,
									"filterDestructionWorlds", "(Ljava/util/Set;)Ljava/util/Set;", false));
							m.instructions.insert(insn, ins);
							patchedDest = true;
							break;
						}
					}
				}
			}
		}
		return finish(reader, node, bytes, patchedInc || patchedDest,
				"PollutionHandler (inc=" + patchedInc + ", dest=" + patchedDest + ")");
	}

	private byte[] patchEntityEffectHandler(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if("handlePollution".equals(m.name) && "(Lnet/minecraft/entity/EntityLivingBase;)V".equals(m.desc)
					&& (m.access & Opcodes.ACC_STATIC) != 0) {
				AbstractInsnNode first = firstRealInsn(m);
				if(first != null) {
					LabelNode cont = new LabelNode();
					InsnList ins = new InsnList();
					ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
					ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, POLLUTION_HOOK,
							"shouldSkipEntityPollution", "(Lnet/minecraft/entity/EntityLivingBase;)Z", false));
					ins.add(new JumpInsnNode(Opcodes.IFEQ, cont));
					ins.add(new InsnNode(Opcodes.RETURN));
					ins.add(cont);
					addSameFrameIfNeeded(ins, node);
					m.instructions.insertBefore(first, ins);
					patched = true;
				}
			}
		}
		return finish(reader, node, bytes, patched, "EntityEffectHandler.handlePollution");
	}

	private byte[] patchModEventHandlerRenderer(byte[] bytes) {
		ClassReader reader = new ClassReader(bytes);
		ClassNode node = new ClassNode();
		reader.accept(node, 0);
		boolean patched = false;
		for(MethodNode m : node.methods) {
			if("thickenFog".equals(m.name) || "tintFog".equals(m.name)) {
				for(AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
					if(insn.getOpcode() == Opcodes.GETSTATIC && insn instanceof FieldInsnNode) {
						FieldInsnNode fi = (FieldInsnNode) insn;
						if("renderSoot".equals(fi.name) && "F".equals(fi.desc)) {
							InsnList ins = new InsnList();
							ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC, POLLUTION_HOOK,
									"filterRenderSoot", "(F)F", false));
							m.instructions.insert(insn, ins);
							insn = ins.getLast();
							patched = true;
						}
					}
				}
			}
		}
		return finish(reader, node, bytes, patched, "ModEventHandlerRenderer.sootFog");
	}

	// ---- 工具方法 ----

	private static boolean isUpdateEntity(MethodNode m) {
		return "()V".equals(m.desc) && ("updateEntity".equals(m.name) || "func_145845_h".equals(m.name));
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

	private static byte[] finish(ClassReader reader, ClassNode node, byte[] original, boolean patched, String tag) {
		if(!patched) return original;
		System.out.println("[MakeNTMGreatAgain] 欧罗巴环境补丁已注入: " + tag);
		ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
		node.accept(writer);
		return writer.toByteArray();
	}
}
