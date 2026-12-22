package com.makentmgreatagain.recipes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.hbm.blocks.BlockEnums.EnumStoneType;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Combustible;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.HBMCompat;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModFluids;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * 地下开采钻（Underground Extraction Drill）多岩层原位注液开采配方表。
 *
 * <p>每条路线均对应唯一一种左侧注入工作流体，便于钻机自动感应或通过流体识别器精确锁定目标岩层：</p>
 * <ul>
 *   <li><b>可燃冰矿层 / Eeloo可燃冰矿层</b>：500 mB 蒸汽 → 350 mB 水 + 500~700 mB 可燃冰混合物（2.5% 采空 → 枯竭可燃冰矿层）</li>
 *   <li><b>铝土矿</b>：500 mB 碱液 → 500 mB 水 + 2000 mB 铝土矿溶液（10% 采空 → 多孔石）</li>
 *   <li><b>孔雀石</b>：1000 mB 硫酸 → 500 mB 水 + 500 mB 富铜萃液（10% 采空 → 多孔石）</li>
 *   <li><b>赤铁矿</b>：1000 mB 硝酸 → 500 mB 水 + 500 mB 富铁萃液（10% 采空 → 多孔石）</li>
 *   <li><b>卤硝岩</b>：1000 mB 盐酸 → 1000 mB 盐水 + 2000 mB 氯化钾溶液（10% 采空 → 多孔石）</li>
 *   <li><b>石墨页岩</b>：200 mB 热蒸汽 → 500 mB 水 + 1000 mB 合成气（10% 采空 → 多孔石）</li>
 * </ul>
 */
public final class UndergroundDrillRecipes {

	public static final class DrillRecipe {
		public final String id;
		public final Block[] activeBlocks;
		/** {@code -1} 表示任意 metadata；非负值表示精确匹配（如 {@code stone_resource} 各子岩层）。 */
		public final int activeMeta;
		public final Block[] drainedBlocks;
		/** 在欧罗巴维度下采空时优先转化的多孔/枯竭方块（为 null 时按 {@link #drainedBlocks} 默认规则）。 */
		public final Block europaDrainedBlock;
		public final ItemStack[] displayTargets;
		public final ItemStack displayDrained;

		public final FluidType inputFluid;
		public final int inputAmount;

		/** 右侧储罐 0（水 / 盐水等副液） */
		public final FluidType outputFluid0;
		public final int output0Min;
		public final int output0Max;

		/** 右侧储罐 1（核心目标流体） */
		public final FluidType outputFluid1;
		public final int output1Min;
		public final int output1Max;

		public final double drainChance;
		/** 是否允许加力燃烧升级燃烧右侧储罐 1 流体供能（仅可燃/燃料流体为 true）。 */
		public final boolean afterburnFuel;

		public DrillRecipe(String id, Block[] activeBlocks, int activeMeta, Block[] drainedBlocks,
				Block europaDrainedBlock, ItemStack[] displayTargets, ItemStack displayDrained,
				FluidType inputFluid, int inputAmount,
				FluidType outputFluid0, int output0Min, int output0Max,
				FluidType outputFluid1, int output1Min, int output1Max,
				double drainChance, boolean afterburnFuel) {
			this.id = id;
			this.activeBlocks = activeBlocks;
			this.activeMeta = activeMeta;
			this.drainedBlocks = drainedBlocks;
			this.europaDrainedBlock = europaDrainedBlock;
			this.displayTargets = displayTargets;
			this.displayDrained = displayDrained;
			this.inputFluid = inputFluid;
			this.inputAmount = inputAmount;
			this.outputFluid0 = outputFluid0;
			this.output0Min = output0Min;
			this.output0Max = output0Max;
			this.outputFluid1 = outputFluid1;
			this.output1Min = output1Min;
			this.output1Max = output1Max;
			this.drainChance = drainChance;
			this.afterburnFuel = afterburnFuel;
		}

		public boolean matchesActiveBlock(Block b) {
			if(b == null) return false;
			for(int i = 0; i < activeBlocks.length; i++) {
				if(activeBlocks[i] == b) return true;
			}
			return false;
		}

		public boolean matchesActive(World world, int x, int y, int z) {
			Block b = world.getBlock(x, y, z);
			if(!matchesActiveBlock(b)) return false;
			return activeMeta < 0 || world.getBlockMetadata(x, y, z) == activeMeta;
		}

		public boolean matchesActive(Block b, Chunk chunk, int lx, int y, int lz) {
			if(!matchesActiveBlock(b)) return false;
			return activeMeta < 0 || chunk.getBlockMetadata(lx, y, lz) == activeMeta;
		}

		public boolean matchesDrainedBlock(Block b) {
			if(b == null) return false;
			for(int i = 0; i < drainedBlocks.length; i++) {
				if(drainedBlocks[i] == b) return true;
			}
			return false;
		}

		public Block getDrainedBlockFor(World world, Block activeBlock) {
			if(europaDrainedBlock != null && world != null && EuropaLostMode.isEuropaWorld(world)) {
				return europaDrainedBlock;
			}
			if(drainedBlocks.length == 0) return null;
			for(int i = 0; i < activeBlocks.length && i < drainedBlocks.length; i++) {
				if(activeBlocks[i] == activeBlock && drainedBlocks[i] != null) {
					return drainedBlocks[i];
				}
			}
			return drainedBlocks[0];
		}

		public int rollOutput0(Random rand) {
			if(output0Max <= output0Min) return output0Min;
			return output0Min + rand.nextInt(output0Max - output0Min + 1);
		}

		public int rollOutput1(Random rand) {
			if(output1Max <= output1Min) return output1Min;
			return output1Min + rand.nextInt(output1Max - output1Min + 1);
		}

		public boolean canAfterburnOutput1() {
			if(!afterburnFuel || outputFluid1 == null) return false;
			return outputFluid1.hasTrait(FT_Flammable.class) || outputFluid1.hasTrait(FT_Combustible.class);
		}
	}

	private static final Object REBUILD_LOCK = new Object();
	private static volatile List<DrillRecipe> recipesSnapshot = Collections.emptyList();
	private static volatile FluidType lastHydrateType = null;

	private UndergroundDrillRecipes() { }

	/** 懒加载并自动感知 /ntmreload 流体对象重建（返回不可变快照，单人/局域网双线程并发读取安全）。 */
	private static List<DrillRecipe> ensureBuilt() {
		FluidType curHydrate = resolveFluid(ModFluids.METHANE_HYDRATE_MIX);
		List<DrillRecipe> snap = recipesSnapshot;
		if(!snap.isEmpty() && curHydrate == lastHydrateType) return snap;
		return rebuildInternal();
	}

	public static void rebuild() {
		rebuildInternal();
	}

	private static List<DrillRecipe> rebuildInternal() {
		synchronized(REBUILD_LOCK) {
			List<DrillRecipe> built = new ArrayList<DrillRecipe>();

		FluidType hydrateMix = resolveFluid(ModFluids.METHANE_HYDRATE_MIX);
		FluidType copperLiquor = resolveFluid(ModFluids.COPPER_EXTRACT_LIQUOR);
		FluidType ironLiquor = resolveFluid(ModFluids.IRON_EXTRACT_LIQUOR);
		FluidType saltWater = resolveFluid(ModFluids.SALT_WATER);
		FluidType hcl = HBMCompat.hcl();
		lastHydrateType = hydrateMix;

		Block porous = com.hbm.blocks.ModBlocks.stone_porous;
		Block eelooPorous = ModBlocks.eeloo_porous_rock != null ? ModBlocks.eeloo_porous_rock : porous;
		ItemStack porousStack = porous != null ? new ItemStack(porous, 1, 0) : null;
		ItemStack eelooPorousStack = eelooPorous != null ? new ItemStack(eelooPorous, 1, 0) : porousStack;
		Block[] dualPorous = (eelooPorous != null && eelooPorous != porous)
				? new Block[] { porous, eelooPorous }
				: new Block[] { porous };
		Block[] europaFirstPorous = (eelooPorous != null && eelooPorous != porous)
				? new Block[] { eelooPorous, porous }
				: new Block[] { porous };

		// 1. 可燃冰矿层 / Eeloo可燃冰矿层：500 mB 蒸汽 → 350 mB 水 + 500~700 mB 可燃冰混合物（2.5% 采空）
		if(ModBlocks.ore_gas_hydrate != null && hydrateMix != Fluids.NONE
				&& Fluids.STEAM != null && Fluids.WATER != null) {
			Block[] actives = ModBlocks.ore_gas_hydrate_eeloo != null
					? new Block[] { ModBlocks.ore_gas_hydrate, ModBlocks.ore_gas_hydrate_eeloo }
					: new Block[] { ModBlocks.ore_gas_hydrate };
			Block[] drained = ModBlocks.ore_gas_hydrate_eeloo_empty != null
					? new Block[] { ModBlocks.ore_gas_hydrate_empty, ModBlocks.ore_gas_hydrate_eeloo_empty }
					: new Block[] { ModBlocks.ore_gas_hydrate_empty };
			ItemStack[] displays = ModBlocks.ore_gas_hydrate_eeloo != null
					? new ItemStack[] { new ItemStack(ModBlocks.ore_gas_hydrate), new ItemStack(ModBlocks.ore_gas_hydrate_eeloo) }
					: new ItemStack[] { new ItemStack(ModBlocks.ore_gas_hydrate) };
			ItemStack drainedDisp = ModBlocks.ore_gas_hydrate_empty != null
					? new ItemStack(ModBlocks.ore_gas_hydrate_empty) : porousStack;
			built.add(new DrillRecipe(
					"gas_hydrate", actives, -1, drained, null, displays, drainedDisp,
					Fluids.STEAM, 500,
					Fluids.WATER, 350, 350,
					hydrateMix, 500, 700,
					0.025D, true));
		}

		// 2. 铝土矿：500 mB 碱液 → 500 mB 水 + 2000 mB 铝土矿溶液（10% 采空 → 多孔石 / 欧罗巴为 Eeloo多孔岩）
		if(com.hbm.blocks.ModBlocks.stone_resource != null
				&& Fluids.LYE != null && Fluids.BAUXITE_SOLUTION != null && Fluids.WATER != null) {
			int meta = EnumStoneType.BAUXITE.ordinal();
			built.add(new DrillRecipe(
					"bauxite",
					new Block[] { com.hbm.blocks.ModBlocks.stone_resource }, meta,
					dualPorous, eelooPorous,
					new ItemStack[] { new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 1, meta) },
					porousStack,
					Fluids.LYE, 500,
					Fluids.WATER, 500, 500,
					Fluids.BAUXITE_SOLUTION, 2000, 2000,
					0.10D, false));
		}

		// 3. 孔雀石：1000 mB 硫酸 → 500 mB 水 + 500 mB 富铜萃液（10% 采空 → 多孔石 / 欧罗巴为 Eeloo多孔岩）
		if(com.hbm.blocks.ModBlocks.stone_resource != null
				&& Fluids.SULFURIC_ACID != null && copperLiquor != Fluids.NONE && Fluids.WATER != null) {
			int meta = EnumStoneType.MALACHITE.ordinal();
			built.add(new DrillRecipe(
					"malachite",
					new Block[] { com.hbm.blocks.ModBlocks.stone_resource }, meta,
					dualPorous, eelooPorous,
					new ItemStack[] { new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 1, meta) },
					porousStack,
					Fluids.SULFURIC_ACID, 1000,
					Fluids.WATER, 500, 500,
					copperLiquor, 500, 500,
					0.10D, false));
		}

		// 4. 赤铁矿：1000 mB 硝酸 → 500 mB 水 + 500 mB 富铁萃液（10% 采空 → 多孔石 / 欧罗巴为 Eeloo多孔岩）
		if(com.hbm.blocks.ModBlocks.stone_resource != null
				&& Fluids.NITRIC_ACID != null && ironLiquor != Fluids.NONE && Fluids.WATER != null) {
			int meta = EnumStoneType.HEMATITE.ordinal();
			built.add(new DrillRecipe(
					"hematite",
					new Block[] { com.hbm.blocks.ModBlocks.stone_resource }, meta,
					dualPorous, eelooPorous,
					new ItemStack[] { new ItemStack(com.hbm.blocks.ModBlocks.stone_resource, 1, meta) },
					porousStack,
					Fluids.NITRIC_ACID, 1000,
					Fluids.WATER, 500, 500,
					ironLiquor, 500, 500,
					0.10D, false));
		}

		// 5. 卤硝岩：1000 mB 盐酸 → 1000 mB 盐水 + 2000 mB 氯化钾溶液（10% 采空 → Eeloo多孔岩）
		if(ModBlocks.haloniter_rock != null
				&& hcl != Fluids.NONE && Fluids.POTASSIUM_CHLORIDE != null && saltWater != Fluids.NONE) {
			built.add(new DrillRecipe(
					"haloniter",
					new Block[] { ModBlocks.haloniter_rock }, -1,
					europaFirstPorous, eelooPorous,
					new ItemStack[] { new ItemStack(ModBlocks.haloniter_rock, 1, 0) },
					eelooPorousStack,
					hcl, 1000,
					saltWater, 1000, 1000,
					Fluids.POTASSIUM_CHLORIDE, 2000, 2000,
					0.10D, false));
		}

		// 6. 石墨页岩：200 mB 热蒸汽 → 500 mB 水 + 1000 mB 合成气（10% 采空 → 主世界多孔石 / 欧罗巴 Eeloo多孔岩）
		if(com.hbm.blocks.ModBlocks.stone_gneiss != null
				&& Fluids.HOTSTEAM != null && Fluids.SYNGAS != null && Fluids.WATER != null) {
			built.add(new DrillRecipe(
					"schist",
					new Block[] { com.hbm.blocks.ModBlocks.stone_gneiss }, -1,
					dualPorous, eelooPorous,
					new ItemStack[] { new ItemStack(com.hbm.blocks.ModBlocks.stone_gneiss, 1, 0) },
					porousStack,
					Fluids.HOTSTEAM, 200,
					Fluids.WATER, 500, 500,
					Fluids.SYNGAS, 1000, 1000,
					0.10D, true));
		}

		List<DrillRecipe> immutable = Collections.unmodifiableList(built);
		recipesSnapshot = immutable;
		return immutable;
		}
	}

	private static FluidType resolveFluid(ModFluids.FluidDef def) {
		return (def != null && def.type != null) ? def.type : Fluids.NONE;
	}

	public static List<DrillRecipe> getAll() {
		return ensureBuilt();
	}

	public static DrillRecipe getDefaultRecipe() {
		List<DrillRecipe> list = ensureBuilt();
		return list.isEmpty() ? null : list.get(0);
	}

	public static DrillRecipe matchByInputFluid(FluidType fluid) {
		if(fluid == null || fluid == Fluids.NONE) return null;
		List<DrillRecipe> list = ensureBuilt();
		for(int i = 0; i < list.size(); i++) {
			if(list.get(i).inputFluid == fluid) return list.get(i);
		}
		return null;
	}

	public static DrillRecipe matchByActiveBlock(World world, int x, int y, int z) {
		List<DrillRecipe> list = ensureBuilt();
		for(int i = 0; i < list.size(); i++) {
			if(list.get(i).matchesActive(world, x, y, z)) return list.get(i);
		}
		return null;
	}
}
