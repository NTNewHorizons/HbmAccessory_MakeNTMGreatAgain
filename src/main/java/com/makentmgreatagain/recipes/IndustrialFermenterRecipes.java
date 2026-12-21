package com.makentmgreatagain.recipes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.OreDictManager;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.ItemEnums;
import com.hbm.items.ModItems;
import com.makentmgreatagain.blocks.BlockGiantHbmFlora;
import com.makentmgreatagain.init.ModFluids;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 工业发酵器（Industrial Fermenter）配方注册表。
 *
 * <p>支持三类输入形态，按优先级自动匹配（避免通用配方遮挡复合配方）：</p>
 * <ol>
 *   <li><b>固体 + 流体</b>（最优先）</li>
 *   <li><b>纯固体</b>（{@code fluidInput == null}）</li>
 *   <li><b>纯流体</b>（{@code solidInput == null}）</li>
 * </ol>
 * <p>固体输入既可以是固定物品，也可以是矿辞（{@code treeLeaves} 等），矿辞配方会自动兼容其他模组的同矿辞物品。</p>
 * <p>每条配方最多可同时产出 <b>2 种固体 + 2 种流体</b>（其中 {@code fluidOut1} 写入主输出罐并驱动 3D 正面视窗液色与液位）。</p>
 */
public final class IndustrialFermenterRecipes {

	public static final class FermenterRecipe {
		public final ItemStack solidInput;   // 可为 null（纯流体配方，或改用矿辞输入）
		public final String solidOre;        // 矿辞名，可为 null（普通物品配方）
		public final int solidOreCount;      // 矿辞配方的需求数量
		public final FluidStack fluidInput;  // 可为 null（纯固体配方）
		public final ItemStack solidOut1;    // 可为 null
		public final ItemStack solidOut2;    // 可为 null
		public final FluidStack fluidOut1;   // 可为 null（主输出流体，联动 3D 视窗）
		public final FluidStack fluidOut2;   // 可为 null（副输出流体）
		public final int duration;           // 基础耗时（ticks）
		public final long powerPerTick;      // 基础耗电（HE/t）

		public FermenterRecipe(ItemStack solidInput, FluidStack fluidInput,
				ItemStack solidOut1, ItemStack solidOut2,
				FluidStack fluidOut1, FluidStack fluidOut2,
				int duration, long powerPerTick) {
			this(solidInput, null, 0, fluidInput, solidOut1, solidOut2, fluidOut1, fluidOut2, duration, powerPerTick);
		}

		/** 矿辞输入配方：任意属于 {@code solidOre} 的物品都能进料（例如各模组的树叶）。 */
		public FermenterRecipe(String solidOre, int solidOreCount, FluidStack fluidInput,
				ItemStack solidOut1, ItemStack solidOut2,
				FluidStack fluidOut1, FluidStack fluidOut2,
				int duration, long powerPerTick) {
			this(null, solidOre, solidOreCount, fluidInput, solidOut1, solidOut2, fluidOut1, fluidOut2, duration, powerPerTick);
		}

		private FermenterRecipe(ItemStack solidInput, String solidOre, int solidOreCount, FluidStack fluidInput,
				ItemStack solidOut1, ItemStack solidOut2,
				FluidStack fluidOut1, FluidStack fluidOut2,
				int duration, long powerPerTick) {
			this.solidInput = solidInput;
			this.solidOre = solidOre;
			this.solidOreCount = Math.max(1, solidOreCount);
			this.fluidInput = fluidInput;
			this.solidOut1 = solidOut1;
			this.solidOut2 = solidOut2;
			this.fluidOut1 = fluidOut1;
			this.fluidOut2 = fluidOut2;
			this.duration = Math.max(1, duration);
			this.powerPerTick = Math.max(0L, powerPerTick);
		}

		/** 是否需要固体输入（固定物品或矿辞）。 */
		public boolean hasSolid()        { return solidInput != null || solidOre != null; }
		/** 每次加工消耗的固体数量；无固体输入时为 0。 */
		public int getSolidCount()       { return solidOre != null ? solidOreCount : (solidInput != null ? solidInput.stackSize : 0); }
		public boolean isSolidAndFluid() { return hasSolid() && fluidInput != null; }
		public boolean isSolidOnly()     { return hasSolid() && fluidInput == null; }
		public boolean isFluidOnly()     { return !hasSolid() && fluidInput != null; }

		/** 输入槽里的物品是否满足本配方的固体需求（矿辞配方走矿辞匹配）。 */
		public boolean matchesSolid(ItemStack have) {
			if(solidOre != null) return matchesOre(solidOre, solidOreCount, have);
			return matchesItem(solidInput, have);
		}

		/** NEI 显示用的固体输入：矿辞配方展开成所有注册物品，并带上需求量；空数组表示没有固体输入。 */
		public ItemStack[] getDisplaySolidInputs() {
			if(solidOre == null) {
				return solidInput == null ? new ItemStack[0] : new ItemStack[] { solidInput.copy() };
			}
			List<ItemStack> ores = OreDictionary.getOres(solidOre);
			List<ItemStack> out = new ArrayList<ItemStack>(ores.size());
			for(ItemStack ore : ores) {
				if(ore == null || ore.getItem() == null) continue;
				int meta = ore.getItemDamage() == OreDictionary.WILDCARD_VALUE ? 0 : ore.getItemDamage();
				out.add(new ItemStack(ore.getItem(), solidOreCount, meta));
			}
			return out.toArray(new ItemStack[out.size()]);
		}
	}

	private static final List<FermenterRecipe> RECIPES = new ArrayList<FermenterRecipe>();
	private static boolean initialized = false;

	private IndustrialFermenterRecipes() {}

	public static void init() {
		if(initialized) return;
		initialized = true;
		RECIPES.clear();

		// ==================== 1. 植物油 & 鱼油线 ====================
		// 向日葵 + 水 → 葵花油 + 沼气 + 生物质
		add(new ItemStack(Blocks.double_plant, 8, 0), new FluidStack(Fluids.WATER, 500),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SUNFLOWEROIL, 900), new FluidStack(Fluids.BIOGAS, 300),
				200, 120L);
		// 向日葵（纯固体）→ 葵花油 + 生物质
		add(new ItemStack(Blocks.double_plant, 8, 0), null,
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SUNFLOWEROIL, 500), null,
				240, 100L);

		// 小麦种子 + 水 → 葵花油 + 二氧化碳 + 生物质
		add(new ItemStack(Items.wheat_seeds, 16), new FluidStack(Fluids.WATER, 500),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SUNFLOWEROIL, 600), new FluidStack(Fluids.CARBONDIOXIDE, 300),
				200, 120L);
		// 小麦种子（纯固体）→ 种子浆 + 生物质
		add(new ItemStack(Items.wheat_seeds, 16), null,
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SEEDSLURRY, 600), null,
				200, 100L);

		// 南瓜种子 + 水 → 葵花油 + 二氧化碳 + 生物质
		add(new ItemStack(Items.pumpkin_seeds, 16), new FluidStack(Fluids.WATER, 500),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SUNFLOWEROIL, 600), new FluidStack(Fluids.CARBONDIOXIDE, 300),
				200, 120L);
		// 南瓜种子（纯固体）→ 种子浆 + 生物质
		add(new ItemStack(Items.pumpkin_seeds, 16), null,
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SEEDSLURRY, 600), null,
				200, 100L);

		// 西瓜种子 + 水 → 葵花油 + 二氧化碳 + 生物质
		add(new ItemStack(Items.melon_seeds, 16), new FluidStack(Fluids.WATER, 500),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SUNFLOWEROIL, 600), new FluidStack(Fluids.CARBONDIOXIDE, 300),
				200, 120L);
		// 西瓜种子（纯固体）→ 种子浆 + 生物质
		add(new ItemStack(Items.melon_seeds, 16), null,
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SEEDSLURRY, 600), null,
				200, 100L);

		// 鱼 + 水 → 鱼油 + 沼气 + 骨粉（每 2 条鱼 300 mB 鱼油）
		add(new ItemStack(Items.fish, 2, OreDictionary.WILDCARD_VALUE), new FluidStack(Fluids.WATER, 200),
				new ItemStack(Items.dye, 2, 15), null,
				new FluidStack(Fluids.FISHOIL, 300), new FluidStack(Fluids.BIOGAS, 100),
				120, 120L);
		// 鱼（纯固体）→ 鱼油（每 2 条鱼 300 mB 鱼油）
		add(new ItemStack(Items.fish, 2, OreDictionary.WILDCARD_VALUE), null,
				null, null,
				new FluidStack(Fluids.FISHOIL, 300), null,
				120, 100L);

		// ==================== 2. 糖醇、乙酸 & 生物柴油线 ====================
		// 糖 + 水 → 乙醇 + 二氧化碳
		add(new ItemStack(Items.sugar, 8), new FluidStack(Fluids.WATER, 1000),
				null, null,
				new FluidStack(Fluids.ETHANOL, 1200), new FluidStack(Fluids.CARBONDIOXIDE, 600),
				200, 120L);
		// 甘蔗 + 水 → 乙醇 + 二氧化碳 + 生物质
		add(new ItemStack(Items.reeds, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.ETHANOL, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 500),
				240, 140L);
		// 小麦 + 水 → 乙醇 + 二氧化碳 + 生物质
		add(new ItemStack(Items.wheat, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.ETHANOL, 900), new FluidStack(Fluids.CARBONDIOXIDE, 500),
				240, 140L);
		// 苹果 + 水 → 乙醇 + 二氧化碳 + 生物质
		add(new ItemStack(Items.apple, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.ETHANOL, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 400),
				240, 140L);
		// 马铃薯 + 水 → 乙醇 + 二氧化碳 + 生物质
		add(new ItemStack(Items.potato, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.ETHANOL, 900), new FluidStack(Fluids.CARBONDIOXIDE, 400),
				240, 140L);
		// 西瓜片 + 水 → 乙醇 + 二氧化碳 + 生物质
		add(new ItemStack(Items.melon, 16), new FluidStack(Fluids.WATER, 500),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.ETHANOL, 800), new FluidStack(Fluids.CARBONDIOXIDE, 400),
				200, 120L);

		// 乙醇（纯流体）→ 乙酸 + 二氧化碳
		if(ModFluids.ACETIC_ACID.type != null) {
			add(null, new FluidStack(Fluids.ETHANOL, 2000),
					null, null,
					new FluidStack(ModFluids.ACETIC_ACID.type, 1600), new FluidStack(Fluids.CARBONDIOXIDE, 400),
					280, 180L);
		}
		// 葵花油（纯流体）→ 生物燃料 + 甘油
		if(ModFluids.GLYCEROL.type != null) {
			add(null, new FluidStack(Fluids.SUNFLOWEROIL, 2000),
					null, null,
					new FluidStack(Fluids.BIOFUEL, 1500), new FluidStack(ModFluids.GLYCEROL.type, 500),
					320, 200L);
			// 鱼油（纯流体）→ 生物燃料 + 甘油
			add(null, new FluidStack(Fluids.FISHOIL, 2000),
					null, null,
					new FluidStack(Fluids.BIOFUEL, 1400), new FluidStack(ModFluids.GLYCEROL.type, 500),
					320, 200L);
		}

		// ==================== 3. 厌氧沼气、生物原油 & 木浆线 ====================
		// 生物质（纯固体）→ 沼气 + 乙醇 + 灰烬
		add(new ItemStack(ModItems.biomass, 8), null,
				new ItemStack(ModItems.powder_ash, 2), null,
				new FluidStack(Fluids.BIOGAS, 900), new FluidStack(Fluids.ETHANOL, 400),
				240, 120L);
		// 压缩生物质 + 水 → 生物原油 + 二氧化碳 + 肥料（不产沼气，防止与凝固机 250 mB 沼气 → 4× 压缩生物质形成无限闭环）
		if(ModFluids.BIO_CRUDE.type != null) {
			add(new ItemStack(ModItems.biomass_compressed, 4), new FluidStack(Fluids.WATER, 1000),
					new ItemStack(ModItems.powder_fertilizer, 2), null,
					new FluidStack(ModFluids.BIO_CRUDE.type, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 500),
					320, 200L);
		}
		// 锯末 + 硫酸 → 木浆 + 甲醇
		if(ModFluids.WOOD_MASH.type != null && ModFluids.METHANOL.type != null) {
			add(new ItemStack(ModItems.powder_sawdust, 8), new FluidStack(Fluids.SULFURIC_ACID, 500),
					null, null,
					new FluidStack(ModFluids.WOOD_MASH.type, 1000), new FluidStack(ModFluids.METHANOL.type, 500),
					280, 180L);
		}

		// ==================== 4. 动物 / 虫族非植物有机发酵线 ====================
		// 腐肉 + 水 → 氨 + 沼气 + 骨粉
		if(ModFluids.AMMONIA.type != null) {
			add(new ItemStack(Items.rotten_flesh, 8), new FluidStack(Fluids.WATER, 1000),
					new ItemStack(Items.dye, 2, 15), null,
					new FluidStack(ModFluids.AMMONIA.type, 800), new FluidStack(Fluids.BIOGAS, 800),
					240, 150L);
		}
		// 雕虫肉 + 水 → 血液 + 沼气 + 骨粉
		add(new ItemStack(ModItems.glyphid_meat, 4), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(Items.dye, 2, 15), null,
				new FluidStack(Fluids.BLOOD, 1000), new FluidStack(Fluids.BIOGAS, 600),
				280, 180L);

		// ==================== 5. 菌类 & 特殊发酵线 ====================
		// 红蘑菇 + 水 → 乙醇 + 经验液 + 生物质
		add(new ItemStack(Blocks.red_mushroom, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.ETHANOL, 800), new FluidStack(Fluids.XPJUICE, 300),
				280, 160L);
		// 棕蘑菇 + 水 → 乙醇 + 经验液 + 生物质
		add(new ItemStack(Blocks.brown_mushroom, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.ETHANOL, 800), new FluidStack(Fluids.XPJUICE, 300),
				280, 160L);
		// 地狱疣 + 水 → 乙醇 + 经验液
		add(new ItemStack(Items.nether_wart, 8), new FluidStack(Fluids.WATER, 1000),
				null, null,
				new FluidStack(Fluids.ETHANOL, 1000), new FluidStack(Fluids.XPJUICE, 600),
				280, 180L);
		// 8×原木 + 1000 mB 水 → 12×锯末 + 2500 mB 木油
		add(new ItemStack(Blocks.log, 8, OreDictionary.WILDCARD_VALUE), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.powder_sawdust, 12), null,
				new FluidStack(Fluids.WOODOIL, 2500), null,
				320, 160L);
		// 毒马铃薯 + 水 → 胶体 + 沼气 + 肥料
		add(new ItemStack(Items.poisonous_potato, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.powder_fertilizer, 4), null,
				new FluidStack(Fluids.COLLOID, 800), new FluidStack(Fluids.BIOGAS, 600),
				240, 150L);
		// 5×芥子柳叶 + 250 mB 高性能溶剂 → 1×镉粉（生物浸出提镉）
		add(new ItemStack(ModItems.plant_item, 5, ItemEnums.EnumPlantType.MUSTARDWILLOW.ordinal()),
				new FluidStack(Fluids.RADIOSOLVENT, 250),
				new ItemStack(ModItems.powder_cadmium, 1), null,
				null, null,
				240, 160L);

		// ==================== 5B. 大麻（工业汉麻）& 烟草 / 烟叶发酵线 ====================
		// 8×大麻 + 1000 mB 水 → 4×绳子 + 4×生物质 + 800 mB 沼气 + 400 mB 胶体（水沤脱胶制纤）
		add(new ItemStack(ModBlocks.plant_flower, 8, EnumFlowerType.WEED.ordinal()),
				new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.plant_item, 4, ItemEnums.EnumPlantType.ROPE.ordinal()),
				new ItemStack(ModItems.biomass, 4),
				new FluidStack(Fluids.BIOGAS, 800),
				new FluidStack(Fluids.COLLOID, 400),
				240, 140L);
		// 8×大麻 + 500 mB 硫酸 → 4×纸 + 1200 mB 木浆 + 600 mB 甲醇（无木酸解制浆）
		if(ModFluids.WOOD_MASH.type != null && ModFluids.METHANOL.type != null) {
			add(new ItemStack(ModBlocks.plant_flower, 8, EnumFlowerType.WEED.ordinal()),
					new FluidStack(Fluids.SULFURIC_ACID, 500),
					new ItemStack(Items.paper, 4), null,
					new FluidStack(ModFluids.WOOD_MASH.type, 1200),
					new FluidStack(ModFluids.METHANOL.type, 600),
					280, 180L);
		}
		// 12×大麻（纯固体）→ 4×生物质 + 1000 mB 生物原油 + 500 mB 乙醇（汉麻籽油/生物原油压榨发酵）
		if(ModFluids.BIO_CRUDE.type != null) {
			add(new ItemStack(ModBlocks.plant_flower, 12, EnumFlowerType.WEED.ordinal()), null,
					new ItemStack(ModItems.biomass, 4), null,
					new FluidStack(ModFluids.BIO_CRUDE.type, 1000),
					new FluidStack(Fluids.ETHANOL, 500),
					260, 150L);
		}
		// 8×烟草 + 500 mB 水 → 12×烟叶 + 600 mB 乙醇 + 300 mB 二氧化碳（湿法醇化增产）
		add(new ItemStack(ModBlocks.plant_flower, 8, EnumFlowerType.TOBACCO.ordinal()),
				new FluidStack(Fluids.WATER, 500),
				new ItemStack(ModItems.plant_item, 12, ItemEnums.EnumPlantType.TOBACCO.ordinal()), null,
				new FluidStack(Fluids.ETHANOL, 600),
				new FluidStack(Fluids.CARBONDIOXIDE, 300),
				220, 120L);
		// 8×烟叶 + 1000 mB 水 → 4×工业肥料 + 600 mB 氨 + 500 mB 沼气（生物碱含氮分解）
		if(ModFluids.AMMONIA.type != null) {
			add(new ItemStack(ModItems.plant_item, 8, ItemEnums.EnumPlantType.TOBACCO.ordinal()),
					new FluidStack(Fluids.WATER, 1000),
					new ItemStack(ModItems.powder_fertilizer, 4), null,
					new FluidStack(ModFluids.AMMONIA.type, 600),
					new FluidStack(Fluids.BIOGAS, 500),
					240, 150L);
		}
		// 8×烟叶 + 500 mB 乙醇 → 2×生物质 + 400 mB 木油 + 400 mB 乙酸（溶剂浸提）
		if(ModFluids.ACETIC_ACID.type != null) {
			add(new ItemStack(ModItems.plant_item, 8, ItemEnums.EnumPlantType.TOBACCO.ordinal()),
					new FluidStack(Fluids.ETHANOL, 500),
					new ItemStack(ModItems.biomass, 2), null,
					new FluidStack(Fluids.WOODOIL, 400),
					new FluidStack(ModFluids.ACETIC_ACID.type, 400),
					260, 160L);
		}

		// ==================== 6. 纯流体二次精炼发酵线 ====================
		// 种子浆（纯流体）→ 葵花油 + 沼气 + 生物质
		add(null, new FluidStack(Fluids.SEEDSLURRY, 2000),
				new ItemStack(ModItems.biomass, 2), null,
				new FluidStack(Fluids.SUNFLOWEROIL, 1300), new FluidStack(Fluids.BIOGAS, 700),
				280, 160L);
		// 血液（纯流体）→ 胶体 + 氨
		if(ModFluids.AMMONIA.type != null) {
			add(null, new FluidStack(Fluids.BLOOD, 2000),
					null, null,
					new FluidStack(Fluids.COLLOID, 1200), new FluidStack(ModFluids.AMMONIA.type, 800),
					280, 180L);
		}

		// ==================== 7. 废料厌氧消化线 ====================
		// 树叶（矿辞，兼容其他模组）+ 水 → 生物质 + 沼气 + 二氧化碳
		add(OreDictManager.KEY_LEAVES, 32, new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.biomass, 6), null,
				new FluidStack(Fluids.BIOGAS, 500), new FluidStack(Fluids.CARBONDIOXIDE, 300),
				320, 160L);
		// 灰烬 + 水 → 肥料 + 沼气
		add(new ItemStack(ModItems.powder_ash, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.powder_fertilizer, 6), null,
				new FluidStack(Fluids.BIOGAS, 300), null,
				200, 100L);
		// 骨头 + 水 → 肥料 + 沼气
		add(new ItemStack(Items.bone, 8), new FluidStack(Fluids.WATER, 1000),
				new ItemStack(ModItems.powder_fertilizer, 4), null,
				new FluidStack(Fluids.BIOGAS, 500), null,
				240, 120L);
		// 鸡蛋 + 水 → 蛋液 + 沼气
		add(new ItemStack(Items.egg, 8), new FluidStack(Fluids.WATER, 500),
				null, null,
				new FluidStack(Fluids.EGG, 1000), new FluidStack(Fluids.BIOGAS, 200),
				240, 120L);
		// 羽毛 + 水 → 氨 + 沼气
		if(ModFluids.AMMONIA.type != null) {
			add(new ItemStack(Items.feather, 16), new FluidStack(Fluids.WATER, 500),
					null, null,
					new FluidStack(ModFluids.AMMONIA.type, 500), new FluidStack(Fluids.BIOGAS, 300),
					240, 140L);
		}
		// 沼气（纯流体）→ 甲醇 + 二氧化碳
		if(ModFluids.METHANOL.type != null) {
			add(null, new FluidStack(Fluids.BIOGAS, 2000),
					null, null,
					new FluidStack(ModFluids.METHANOL.type, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 600),
					320, 200L);
		}

		// ==================== 8. 工业酿造机专属前置醪液产线 ====================
		if(ModFluids.MALT_WORT.type != null) {
			// 小麦 + 种子浆 → 麦芽汁 + 二氧化碳 + 生物质
			add(new ItemStack(Items.wheat, 8), new FluidStack(Fluids.SEEDSLURRY, 500),
					new ItemStack(ModItems.biomass, 1), null,
					new FluidStack(ModFluids.MALT_WORT.type, 1200), new FluidStack(Fluids.CARBONDIOXIDE, 300),
					200, 130L);
			// 面包 + 水 → 麦芽汁 + 二氧化碳（糖化直通线，不与 小麦+水→乙醇 冲突）
			add(new ItemStack(Items.bread, 4), new FluidStack(Fluids.WATER, 1000),
					null, null,
					new FluidStack(ModFluids.MALT_WORT.type, 1200), new FluidStack(Fluids.CARBONDIOXIDE, 400),
					180, 120L);
		}
		if(ModFluids.FRUIT_MUST.type != null) {
			// 苹果 + 乙醇 → 果酒原醪 + 二氧化碳 + 生物质
			add(new ItemStack(Items.apple, 8), new FluidStack(Fluids.ETHANOL, 500),
					new ItemStack(ModItems.biomass, 1), null,
					new FluidStack(ModFluids.FRUIT_MUST.type, 1200), new FluidStack(Fluids.CARBONDIOXIDE, 200),
					200, 130L);
			// 西瓜 + 乙醇 → 果酒原醪 + 二氧化碳 + 生物质
			add(new ItemStack(Items.melon, 12), new FluidStack(Fluids.ETHANOL, 500),
					new ItemStack(ModItems.biomass, 1), null,
					new FluidStack(ModFluids.FRUIT_MUST.type, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 200),
					180, 120L);
		}
		if(ModFluids.NUKA_SYRUP.type != null) {
			// 可可豆 + 水 → 核子糖浆 + 二氧化碳
			add(new ItemStack(Items.dye, 8, 3), new FluidStack(Fluids.WATER, 1000),
					null, null,
					new FluidStack(ModFluids.NUKA_SYRUP.type, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 300),
					200, 130L);
			// 核子可乐 + 乙醇 → 核子糖浆 + 经验液
			add(new ItemStack(ModItems.bottle_nuka, 2), new FluidStack(Fluids.ETHANOL, 500),
					null, null,
					new FluidStack(ModFluids.NUKA_SYRUP.type, 1200), new FluidStack(Fluids.XPJUICE, 200),
					220, 150L);
		}
		if(ModFluids.XEN_NECTAR.type != null) {
			// 地狱疣 + 经验液 → 异星发酵液 + 二氧化碳
			add(new ItemStack(Items.nether_wart, 4), new FluidStack(Fluids.XPJUICE, 500),
					null, null,
					new FluidStack(ModFluids.XEN_NECTAR.type, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 200),
					240, 160L);
			// X晶体 + 经验液 → 异星发酵液（高产奇观线）
			if(com.makentmgreatagain.init.ModItems.crystal_xen != null) {
				add(new ItemStack(com.makentmgreatagain.init.ModItems.crystal_xen, 1), new FluidStack(Fluids.XPJUICE, 500),
						null, null,
						new FluidStack(ModFluids.XEN_NECTAR.type, 2000), null,
						260, 200L);
			}
			// 发光真菌 + 经验液 → 异星发酵液 + 二氧化碳
			if(ModBlocks.mush != null) {
				add(new ItemStack(ModBlocks.mush, 4), new FluidStack(Fluids.XPJUICE, 500),
						null, null,
						new FluidStack(ModFluids.XEN_NECTAR.type, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 200),
						220, 150L);
			}
		}
		if(ModFluids.FRUIT_MUST.type != null && ModItems.lemon != null) {
			// 柠檬 + 水 → 果酒原醪 + 二氧化碳
			add(new ItemStack(ModItems.lemon, 4), new FluidStack(Fluids.WATER, 1000),
					null, null,
					new FluidStack(ModFluids.FRUIT_MUST.type, 1000), new FluidStack(Fluids.CARBONDIOXIDE, 200),
					180, 120L);
		}

		// ==================== 欧罗巴四鱼氢氟酸萃取经验汁（仅航天版或欧罗巴失联存档显示） ====================
		if(com.makentmgreatagain.europa.EuropaSaveRecipeController.isContentActive()
				&& ModFluids.HYDROFLUORIC_ACID.type != null && Fluids.XPJUICE != null) {
			net.minecraft.item.Item[] europaFish = new net.minecraft.item.Item[] {
					com.makentmgreatagain.init.ModItems.europa_whole_fluorofin,
					com.makentmgreatagain.init.ModItems.europa_whole_sulfur_ray,
					com.makentmgreatagain.init.ModItems.europa_whole_nitrosyl_eel,
					com.makentmgreatagain.init.ModItems.europa_whole_vent_chimera
			};
			for(net.minecraft.item.Item fish : europaFish) {
				if(fish == null) continue;
				add(new ItemStack(fish, 1), new FluidStack(ModFluids.HYDROFLUORIC_ACID.type, 500),
						null, null,
						new FluidStack(Fluids.XPJUICE, 200), null,
						200, 150L);
			}
		}

		// ==================== 9. 金坷垃巨型 HBM 植物高浓缩发酵线 ====================
		net.minecraft.block.Block gStem = com.makentmgreatagain.init.ModBlocks.giant_plant_stem;
		net.minecraft.block.Block gCanopy = com.makentmgreatagain.init.ModBlocks.giant_plant_canopy;
		if(gStem != null && gCanopy != null) {
			// 巨型大麻纤维茎 + 硫酸 → 纸 + 麻绳 + 高倍木浆 + 甲醇（超强无木制浆线）
			if(ModFluids.WOOD_MASH.type != null && ModFluids.METHANOL.type != null) {
				add(new ItemStack(gStem, 4, BlockGiantHbmFlora.STEM_HEMP),
						new FluidStack(Fluids.SULFURIC_ACID, 1000),
						new ItemStack(Items.paper, 8),
						new ItemStack(ModItems.plant_item, 4, ItemEnums.EnumPlantType.ROPE.ordinal()),
						new FluidStack(ModFluids.WOOD_MASH.type, 3200),
						new FluidStack(ModFluids.METHANOL.type, 1200),
						260, 180L);
			}
			// 巨型大麻叶簇（纯固体）→ 生物质 + 高产生物原油 + 乙醇
			if(ModFluids.BIO_CRUDE.type != null) {
				add(new ItemStack(gCanopy, 6, BlockGiantHbmFlora.CANOPY_HEMP), null,
						new ItemStack(ModItems.biomass, 6), null,
						new FluidStack(ModFluids.BIO_CRUDE.type, 2400),
						new FluidStack(Fluids.ETHANOL, 1200),
						240, 150L);
			}

			// 巨型芥子柳垂叶 + 高性能溶剂 → 3×镉粉 + 生物质 + 沼气（生物浸出提镉）
			if(ModItems.powder_cadmium != null) {
				add(new ItemStack(gCanopy, 4, BlockGiantHbmFlora.CANOPY_WILLOW),
						new FluidStack(Fluids.RADIOSOLVENT, 500),
						new ItemStack(ModItems.powder_cadmium, 3),
						new ItemStack(ModItems.biomass, 1),
						new FluidStack(Fluids.BIOGAS, 600), null,
						220, 170L);

				// 巨型芥子柳赤干 + 水 → 锯末 + 镉粉 + 木油 + 沼气
				add(new ItemStack(gStem, 4, BlockGiantHbmFlora.STEM_WILLOW),
						new FluidStack(Fluids.WATER, 1000),
						new ItemStack(ModItems.powder_sawdust, 6),
						new ItemStack(ModItems.powder_cadmium, 2),
						new FluidStack(Fluids.WOODOIL, 2400),
						new FluidStack(Fluids.BIOGAS, 800),
						260, 170L);
			}

			// 巨型烟草阔叶 + 水 → 工业肥料 + 烟叶 + 高产氨 + 沼气（高效氨氮回收闭环）
			if(ModFluids.AMMONIA.type != null) {
				add(new ItemStack(gCanopy, 4, BlockGiantHbmFlora.CANOPY_TOBACCO),
						new FluidStack(Fluids.WATER, 1000),
						new ItemStack(ModItems.powder_fertilizer, 8),
						new ItemStack(ModItems.plant_item, 8, ItemEnums.EnumPlantType.TOBACCO.ordinal()),
						new FluidStack(ModFluids.AMMONIA.type, 1600),
						new FluidStack(Fluids.BIOGAS, 1000),
						220, 150L);
			}
			// 巨型烟草主茎 + 乙醇 → 生物质 + 木油 + 乙酸
			if(ModFluids.ACETIC_ACID.type != null) {
				add(new ItemStack(gStem, 4, BlockGiantHbmFlora.STEM_TOBACCO),
						new FluidStack(Fluids.ETHANOL, 500),
						new ItemStack(ModItems.biomass, 4), null,
						new FluidStack(Fluids.WOODOIL, 1600),
						new FluidStack(ModFluids.ACETIC_ACID.type, 1400),
						240, 160L);
			}

			// 巨型毛地黄紫铃瓣 + 水 → 草药丸 + 生命营养液 + 乙醇
			if(ModItems.pill_herbal != null) {
				add(new ItemStack(gCanopy, 4, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL),
						new FluidStack(Fluids.WATER, 500),
						new ItemStack(ModItems.pill_herbal, 4), null,
						new FluidStack(Fluids.SALIENT, 1200),
						new FluidStack(Fluids.ETHANOL, 600),
						220, 150L);
			}
			// 巨型毛地黄花茎 + 经验液 → 生物质 + 异星发酵液 + 生命营养液
			if(ModFluids.XEN_NECTAR.type != null) {
				add(new ItemStack(gStem, 4, BlockGiantHbmFlora.STEM_FOXGLOVE),
						new FluidStack(Fluids.XPJUICE, 500),
						new ItemStack(ModItems.biomass, 2), null,
						new FluidStack(ModFluids.XEN_NECTAR.type, 1600),
						new FluidStack(Fluids.SALIENT, 600),
						220, 160L);
			}

			// 巨型颠茄毒花簇 + 水 → 毒粉 + 胶体 + 沼气
			if(ModItems.powder_poison != null) {
				add(new ItemStack(gCanopy, 4, BlockGiantHbmFlora.CANOPY_NIGHTSHADE),
						new FluidStack(Fluids.WATER, 500),
						new ItemStack(ModItems.powder_poison, 6), null,
						new FluidStack(Fluids.COLLOID, 1200),
						new FluidStack(Fluids.BIOGAS, 800),
						220, 150L);

				// 巨型颠茄毒茎 + 乙醇 → 毒粉 + 有机溶剂 + 沼气
				add(new ItemStack(gStem, 4, BlockGiantHbmFlora.STEM_NIGHTSHADE),
						new FluidStack(Fluids.ETHANOL, 500),
						new ItemStack(ModItems.powder_poison, 4), null,
						new FluidStack(Fluids.SOLVENT, 1200),
						new FluidStack(Fluids.BIOGAS, 600),
						240, 160L);
			}
		}
	}

	public static void add(ItemStack solidIn, FluidStack fluidIn,
			ItemStack solidOut1, ItemStack solidOut2,
			FluidStack fluidOut1, FluidStack fluidOut2,
			int duration, long powerPerTick) {
		RECIPES.add(new FermenterRecipe(solidIn, fluidIn, solidOut1, solidOut2, fluidOut1, fluidOut2, duration, powerPerTick));
	}

	/** 矿辞输入版本：{@code solidOre} 里任意物品都能作为固体输入。 */
	public static void add(String solidOre, int solidOreCount, FluidStack fluidIn,
			ItemStack solidOut1, ItemStack solidOut2,
			FluidStack fluidOut1, FluidStack fluidOut2,
			int duration, long powerPerTick) {
		RECIPES.add(new FermenterRecipe(solidOre, solidOreCount, fluidIn, solidOut1, solidOut2, fluidOut1, fluidOut2, duration, powerPerTick));
	}

	public static void reload() {
		initialized = false;
		init();
	}

	public static List<FermenterRecipe> getAll() {
		if(!initialized) init();
		return Collections.unmodifiableList(RECIPES);
	}

	/** 按 固体+流体 → 纯固体 → 纯流体 优先级自动匹配当前配方 */
	public static FermenterRecipe match(ItemStack solidIn, FluidTank fluidInTank) {
		if(!initialized) init();

		// 1. 优先匹配「固体 + 流体」
		for(FermenterRecipe r : RECIPES) {
			if(r.isSolidAndFluid() && r.matchesSolid(solidIn) && matchesFluid(r.fluidInput, fluidInTank)) {
				return r;
			}
		}
		// 2. 其次匹配「纯固体」
		for(FermenterRecipe r : RECIPES) {
			if(r.isSolidOnly() && r.matchesSolid(solidIn)) {
				return r;
			}
		}
		// 3. 最后匹配「纯流体」
		for(FermenterRecipe r : RECIPES) {
			if(r.isFluidOnly() && matchesFluid(r.fluidInput, fluidInTank)) {
				return r;
			}
		}
		return null;
	}

	private static boolean matchesItem(ItemStack req, ItemStack have) {
		if(req == null) return true;
		if(have == null || have.stackSize < req.stackSize) return false;
		if(have.getItem() != req.getItem()) return false;
		int reqMeta = req.getItemDamage();
		return reqMeta == OreDictionary.WILDCARD_VALUE || have.getItemDamage() == reqMeta;
	}

	/** 矿辞匹配：用 oreID 比较，避免 getOres 每次复制列表。 */
	private static boolean matchesOre(String oreName, int count, ItemStack have) {
		if(have == null || have.stackSize < count) return false;
		int target = OreDictionary.getOreID(oreName);
		if(target < 0) return false;
		for(int id : OreDictionary.getOreIDs(have)) {
			if(id == target) return true;
		}
		return false;
	}

	private static boolean matchesFluid(FluidStack req, FluidTank tank) {
		if(req == null) return true;
		if(tank == null) return false;
		FluidType type = tank.getTankType();
		return type != null && type == req.type && tank.getFill() >= req.fill;
	}
}
