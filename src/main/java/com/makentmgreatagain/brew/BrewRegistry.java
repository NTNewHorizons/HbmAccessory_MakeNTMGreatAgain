package com.makentmgreatagain.brew;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType;
import com.hbm.blocks.generic.BlockTallPlant.EnumTallFlower;
import com.hbm.hazard.HazardRegistry;
import com.hbm.hazard.HazardSystem;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Combustible;
import com.hbm.inventory.fluid.trait.FT_Corrosive;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.hbm.inventory.fluid.trait.FT_PWRModerator;
import com.hbm.inventory.fluid.trait.FT_Pheromone;
import com.hbm.inventory.fluid.trait.FT_Poison;
import com.hbm.inventory.fluid.trait.FT_Polluting;
import com.hbm.inventory.fluid.trait.FT_Toxin;
import com.hbm.inventory.fluid.trait.FT_Toxin.ToxinDirectDamage;
import com.hbm.inventory.fluid.trait.FT_Toxin.ToxinEffects;
import com.hbm.inventory.fluid.trait.FT_Toxin.ToxinEntry;
import com.hbm.inventory.fluid.trait.FT_VentRadiation;
import com.hbm.inventory.fluid.trait.FluidTrait;
import com.hbm.render.util.EnumSymbol;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.items.ItemEnums.EnumPlantType;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemBreedingRod;
import com.hbm.items.machine.ItemFluidTank;
import com.hbm.items.machine.ItemFuelRod;
import com.hbm.items.machine.ItemPWRFuel;
import com.hbm.items.machine.ItemPileRod;
import com.hbm.items.machine.ItemPileRodMK2;
import com.hbm.items.machine.ItemRBMKPellet;
import com.hbm.items.machine.ItemRBMKRod;
import com.hbm.items.machine.ItemRTGPellet;
import com.hbm.items.machine.ItemWatzPellet;
import com.hbm.items.machine.ItemZirnoxRod;
import com.hbm.potion.HbmPotion;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.registry.GameRegistry;
import com.makentmgreatagain.brew.BrewData.BrewEffect;
import com.makentmgreatagain.blocks.BlockGiantHbmFlora;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.items.ItemIndustrialBottle;

import api.hbm.energymk2.IBatteryItem;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 工业酿造机原料属性注册表（数据驱动 + 通用兜底）。
 *
 * <p>后续扩展新配料或新基底流体，只需在 {@link #init()} 追加一行注册即可；
 * 任何未显式注册的流体或物品也会通过 HBM 流体特性、食物属性与辐射危害自动推导出合理数值，保证极高自由度。</p>
 */
public final class BrewRegistry {

	public static final int CAT_NEUTRAL = 0;
	public static final int CAT_GRAIN = 1;    // 谷物/糖/发酵原料
	public static final int CAT_FRUIT = 2;    // 果蔬/风味
	public static final int CAT_HERB = 3;     // 药材/萃取料
	public static final int CAT_WOOD = 4;     // 橡木/木炭/增香过滤
	public static final int CAT_NUCLEAR = 5;    // 核科技/奇葩特调料
	public static final int CAT_TOXIC = 6;      // 工业毒物/黑暗料理
	public static final int CAT_INDUSTRIAL = 7; // 非食用工业零件/工具/奇葩杂料

	/** 陈酿/酿造器皿分类（放入 SLOT_CATALYST 槽位触发不同独特酿造法） */
	public static final int VESSEL_NONE = 0;
	public static final int VESSEL_WOOD = 1;     // 木桶/木炭陈酿（每瓶耗 1）
	public static final int VESSEL_STONE = 2;    // 石桶/陶瓮地窖陈酿（每瓶耗 1）
	public static final int VESSEL_OBSIDIAN = 3; // 玄武黑曜石地窖瓮（不消耗，高阶石桶）
	public static final int VESSEL_COPPER = 4;   // 铜釜脱硫精陈（铜块不消耗，铜锭耗 1）
	public static final int VESSEL_LEAD = 5;     // 铅盾/钢桶屏蔽净酿（金属桶/块不消耗，锭耗 1）
	public static final int VESSEL_CRYO = 6;     // 冰窖/液氧桶冷萃（液氧桶不消耗，冰雪耗 1）
	public static final int VESSEL_GAMMA = 7;    // 伽马放射源催陈（不消耗）

	public static final class FluidProfile {
		public final String namePrefix;
		public final int color;
		public final float baseAbv;
		public final float harmonyBase;
		public final int sweet, sour, bitter, spicy;
		public final float radAdd;
		public final float cleanseRad;
		public final int xpBonus;
		public final boolean cherenkov;
		public final boolean toxic;
		public final boolean fermentedSource; // 来自工业发酵罐等发酵线：获得工艺协同加分
		public final int potionId;
		public final int potionDur;
		public final int potionAmp;
		public final String tag;

		public FluidProfile(String namePrefix, int color, float baseAbv, float harmonyBase,
				int sweet, int sour, int bitter, int spicy,
				float radAdd, float cleanseRad, int xpBonus,
				boolean cherenkov, boolean toxic, boolean fermentedSource,
				int potionId, int potionDur, int potionAmp, String tag) {
			this.namePrefix = namePrefix;
			this.color = color;
			this.baseAbv = baseAbv;
			this.harmonyBase = harmonyBase;
			this.sweet = sweet;
			this.sour = sour;
			this.bitter = bitter;
			this.spicy = spicy;
			this.radAdd = radAdd;
			this.cleanseRad = cleanseRad;
			this.xpBonus = xpBonus;
			this.cherenkov = cherenkov;
			this.toxic = toxic;
			this.fermentedSource = fermentedSource;
			this.potionId = potionId;
			this.potionDur = potionDur;
			this.potionAmp = potionAmp;
			this.tag = tag;
		}
	}

	public static final class IngredientProfile {
		public final String namePart;
		public final int category;
		public final int color;
		public final float abvDelta;
		public final float harmonyDelta;
		public final int sweet, sour, bitter, spicy;
		public final float radAdd;
		public final float cleanseRad;
		public final int xpBonus;
		public final boolean cherenkov;
		public final boolean igniteBurp;
		public final int potionId;
		public final int potionDur;
		public final int potionAmp;
		public final String tag;

		public IngredientProfile(String namePart, int category, int color, float abvDelta, float harmonyDelta,
				int sweet, int sour, int bitter, int spicy,
				float radAdd, float cleanseRad, int xpBonus,
				boolean cherenkov, boolean igniteBurp,
				int potionId, int potionDur, int potionAmp, String tag) {
			this.namePart = namePart;
			this.category = category;
			this.color = color;
			this.abvDelta = abvDelta;
			this.harmonyDelta = harmonyDelta;
			this.sweet = sweet;
			this.sour = sour;
			this.bitter = bitter;
			this.spicy = spicy;
			this.radAdd = radAdd;
			this.cleanseRad = cleanseRad;
			this.xpBonus = xpBonus;
			this.cherenkov = cherenkov;
			this.igniteBurp = igniteBurp;
			this.potionId = potionId;
			this.potionDur = potionDur;
			this.potionAmp = potionAmp;
			this.tag = tag;
		}
	}

	private static final class ItemKey {
		final Item item;
		final int meta;

		ItemKey(Item item, int meta) {
			this.item = item;
			this.meta = meta;
		}

		@Override
		public boolean equals(Object o) {
			if(this == o) return true;
			if(!(o instanceof ItemKey)) return false;
			ItemKey k = (ItemKey) o;
			return item == k.item && meta == k.meta;
		}

		@Override
		public int hashCode() {
			return System.identityHashCode(item) * 31 + meta;
		}
	}

	private static final Map<String, FluidProfile> FLUIDS = new HashMap<String, FluidProfile>();
	private static final Map<ItemKey, IngredientProfile> ITEMS = new HashMap<ItemKey, IngredientProfile>();
	private static final Map<String, IngredientProfile> ORES = new HashMap<String, IngredientProfile>();
	private static boolean initialized = false;

	private BrewRegistry() {}

	public static void init() {
		if(initialized) return;
		initialized = true;
		FLUIDS.clear();
		ITEMS.clear();
		ORES.clear();

		// ==================== 1. 基底流体档案 ====================
		regFluid(Fluids.WATER, new FluidProfile("清泉", 0x9AD8F5, 2.0F, 14.0F,
				5, 5, 2, 0, 0F, 0F, 0, false, false, false, -1, 0, 0, "清冽顺口"));
		regFluid(Fluids.ETHANOL, new FluidProfile("精馏", 0xF2E8C9, 32.0F, 18.0F,
				8, 4, 12, 24, 0F, 0F, 0, false, false, true, Potion.damageBoost.id, 1200, 0, "发酵原浆"));
		regFluid(Fluids.HEAVYWATER, new FluidProfile("重水", 0x39B8FF, 16.0F, 15.0F,
				4, 8, 10, 14, 1.2F, 12.0F, 0, true, false, false, Potion.nightVision.id, 2400, 0, "切伦科夫微光"));
		regFluid(Fluids.HEAVYWATER_HOT, new FluidProfile("沸重水", 0x29A3FF, 20.0F, 14.0F,
				2, 6, 12, 22, 1.8F, 15.0F, 0, true, false, false, Potion.nightVision.id, 2800, 0, "重水电离"));
		regFluid(Fluids.XPJUICE, new FluidProfile("灵韵", 0x62F55B, 10.0F, 17.0F,
				18, 12, 5, 5, 0F, 0F, 35, false, false, true, Potion.digSpeed.id, 2400, 0, "翡翠回甘"));
		regFluid(Fluids.MUG, new FluidProfile("炭焙", 0x4A2E1B, 6.0F, 16.0F,
				8, 6, 36, 8, 0F, 0F, 0, false, false, false, Potion.moveSpeed.id, 2400, 1, "焦香提神"));
		regFluid(Fluids.MUG_HOT, new FluidProfile("热焙", 0x5C3720, 8.0F, 16.0F,
				10, 5, 34, 12, 0F, 0F, 0, false, false, false, Potion.moveSpeed.id, 3000, 1, "浓焙醇苦"));
		regFluid(Fluids.SEEDSLURRY, new FluidProfile("谷醪", 0xC9A65B, 14.0F, 18.0F,
				24, 10, 10, 4, 0F, 0F, 0, false, false, true, Potion.regeneration.id, 600, 0, "浓郁麦醪"));
		regFluid(Fluids.SUNFLOWEROIL, new FluidProfile("脂香", 0xE8C846, 5.0F, 10.0F,
				12, 4, 12, 6, 0F, 0F, 0, false, false, true, Potion.resistance.id, 1200, 0, "绵滑厚重"));
		regFluid(Fluids.BLOOD, new FluidProfile("猩红", 0x8F1119, 12.0F, 9.0F,
				6, 14, 22, 18, 0F, 0F, 0, false, false, true, Potion.damageBoost.id, 1800, 1, "铁锈腥烈"));
		regFluid(Fluids.COLLOID, new FluidProfile("胶质", 0x8A7A68, 8.0F, 8.0F,
				8, 12, 18, 10, 0F, 0F, 0, false, false, true, -1, 0, 0, "黏稠挂杯"));
		regFluid(Fluids.SCHRABIDIC, new FluidProfile("铯蓝奇点", 0x4DF5FF, 45.0F, -10.0F,
				4, 65, 25, 40, 12.0F, 0F, 20, true, true, false, Potion.harm.id, 20, 2, "强酸蚀骨"));
		regFluid(Fluids.BALEFIRE, new FluidProfile("野火", 0x7CFF3B, 55.0F, -6.0F,
				0, 42, 28, 72, 18.0F, 0F, 0, true, true, false, Potion.harm.id, 20, 1, "绿焰灼喉"));
		regFluid(Fluids.OIL, new FluidProfile("石油", 0x1A1A1A, 4.0F, -18.0F,
				0, 5, 55, 30, 0F, 0F, 0, false, true, false, Potion.poison.id, 400, 0, "工业废液"));
		regFluid(Fluids.SULFURIC_ACID, new FluidProfile("酸蚀", 0xC8D926, 2.0F, -22.0F,
				0, 75, 25, 40, 0F, 0F, 0, false, true, false, Potion.harm.id, 20, 1, "蚀喉强酸"));

		if(ModFluids.METHANOL != null && ModFluids.METHANOL.type != null) {
			regFluid(ModFluids.METHANOL.type, new FluidProfile("工业假酒", 0xDCEAF0, 48.0F, -12.0F,
					4, 6, 24, 42, 0F, 0F, 0, false, true, true, Potion.blindness.id, 600, 0, "刺鼻假酒"));
		}
		if(ModFluids.ACETIC_ACID != null && ModFluids.ACETIC_ACID.type != null) {
			regFluid(ModFluids.ACETIC_ACID.type, new FluidProfile("陈醋", 0xD9B566, 3.0F, 8.0F,
					4, 58, 8, 6, 0F, 0F, 0, false, false, true, Potion.digSpeed.id, 1200, 0, "酸爽醒神"));
		}
		if(ModFluids.GLYCEROL != null && ModFluids.GLYCEROL.type != null) {
			regFluid(ModFluids.GLYCEROL.type, new FluidProfile("甘润", 0xE6F2E1, 4.0F, 14.0F,
					46, 4, 2, 2, 0F, 0F, 0, false, false, true, Potion.regeneration.id, 900, 0, "丝滑甘润"));
		}
		// 酿造产线专属前置与副产流体（来自工业发酵器 / 精馏塔）
		if(ModFluids.MALT_WORT != null && ModFluids.MALT_WORT.type != null) {
			regFluid(ModFluids.MALT_WORT.type, new FluidProfile("单麦", 0xD99636, 16.0F, 24.0F,
					26, 8, 16, 6, 0F, 0F, 0, false, false, true, Potion.resistance.id, 1800, 0, "醇厚麦汁"));
		}
		if(ModFluids.FRUIT_MUST != null && ModFluids.FRUIT_MUST.type != null) {
			regFluid(ModFluids.FRUIT_MUST.type, new FluidProfile("果酿", 0xB83252, 15.0F, 24.0F,
					32, 22, 6, 4, 0F, 0F, 0, false, false, true, Potion.regeneration.id, 1200, 0, "宝石果醪"));
		}
		if(ModFluids.NUKA_SYRUP != null && ModFluids.NUKA_SYRUP.type != null) {
			regFluid(ModFluids.NUKA_SYRUP.type, new FluidProfile("核子", 0x9C2F1C, 18.0F, 22.0F,
					38, 12, 12, 14, 0.4F, 0F, 5, false, false, true, Potion.moveSpeed.id, 2400, 0, "焦糖核子香"));
		}
		if(ModFluids.XEN_NECTAR != null && ModFluids.XEN_NECTAR.type != null) {
			regFluid(ModFluids.XEN_NECTAR.type, new FluidProfile("异星", 0x664CE8, 22.0F, 25.0F,
					24, 14, 12, 18, 1.0F, 0F, 45, true, false, true, Potion.nightVision.id, 3600, 0, "暮光灵韵"));
		}
		if(ModFluids.FUSEL_OIL != null && ModFluids.FUSEL_OIL.type != null) {
			regFluid(ModFluids.FUSEL_OIL.type, new FluidProfile("杂醇", 0xC4A44E, 44.0F, 4.0F,
					6, 8, 26, 40, 0F, 0F, 0, false, false, true, Potion.damageBoost.id, 1800, 1, "重馏油香"));
		}
		// 精馏塔 (WD 模式) 4 种高纯精馏基液（阶梯 3：恢复满血属性并对口配方额外加成）
		if(ModFluids.GRAIN_SPIRIT != null && ModFluids.GRAIN_SPIRIT.type != null) {
			regFluid(ModFluids.GRAIN_SPIRIT.type, new FluidProfile("酒心", 0xF5E7B8, 46.0F, 28.0F,
					18, 4, 8, 18, 0F, 0F, 5, false, false, true, Potion.damageBoost.id, 2200, 0, "精馏酒心"));
		}
		if(ModFluids.FRUIT_BRANDY != null && ModFluids.FRUIT_BRANDY.type != null) {
			regFluid(ModFluids.FRUIT_BRANDY.type, new FluidProfile("果香", 0xD4525E, 38.0F, 28.0F,
					30, 16, 6, 10, 0F, 0F, 5, false, false, true, Potion.regeneration.id, 1600, 0, "果香酒心"));
		}
		if(ModFluids.NUKA_DISTILLATE != null && ModFluids.NUKA_DISTILLATE.type != null) {
			regFluid(ModFluids.NUKA_DISTILLATE.type, new FluidProfile("核心", 0xD9652B, 42.0F, 27.0F,
					34, 10, 8, 16, 0F, 0F, 12, false, false, true, Potion.moveSpeed.id, 2600, 0, "焦糖酒心"));
		}
		if(ModFluids.XEN_ESSENCE != null && ModFluids.XEN_ESSENCE.type != null) {
			regFluid(ModFluids.XEN_ESSENCE.type, new FluidProfile("异精", 0x8C6CFF, 40.0F, 29.0F,
					22, 10, 8, 14, 0.2F, 0F, 65, true, false, true, Potion.nightVision.id, 4200, 0, "异星精粹"));
		}

		// 更多 HBM 特色基底流体专属档案（其余所有流体由下方全特性引擎自动推导独特属性）
		regFluid(Fluids.ENDERJUICE, new FluidProfile("末影", 0x1E8F7A, 20.0F, 18.0F,
				18, 12, 14, 16, 0F, 0F, 25, true, false, false, Potion.nightVision.id, 3600, 0, "虚空幽韵"));
		regFluid(Fluids.LAVA, new FluidProfile("熔岩", 0xFF5A14, 38.0F, -4.0F,
				2, 6, 22, 78, 0F, 0F, 10, false, true, false, Potion.harm.id, 20, 0, "熔岩灼喉"));
		regFluid(Fluids.COOLANT, new FluidProfile("冷媒", 0x72C8FF, 6.0F, 12.0F,
				10, 14, 8, -12, 0F, 0F, 0, false, false, false, Potion.fireResistance.id, 2400, 0, "工业冰爽"));
		regFluid(Fluids.COOLANT_HOT, new FluidProfile("热冷媒", 0xFF9E5C, 10.0F, 9.0F,
				8, 12, 14, 18, 0F, 0F, 0, false, false, false, Potion.moveSpeed.id, 2000, 0, "温热循环"));
		regFluid(Fluids.PERFLUOROMETHYL, new FluidProfile("氟冷", 0x62E0D4, 10.0F, 14.0F,
				12, 10, 8, -14, 0F, 12.0F, 0, false, false, false, Potion.digSpeed.id, 2800, 0, "极寒氟韵"));
		regFluid(Fluids.PERFLUOROMETHYL_COLD, new FluidProfile("超冷氟", 0x4CF5FF, 12.0F, 16.0F,
				14, 10, 6, -18, 0F, 18.0F, 5, true, false, false, Potion.fireResistance.id, 3600, 0, "超低温冷萃"));
		regFluid(Fluids.IONGEL, new FluidProfile("离子胶", 0x3CE6FF, 24.0F, 15.0F,
				16, 14, 10, 22, 1.5F, 0F, 20, true, false, false, Potion.digSpeed.id, 3200, 1, "电离凝胶"));
		regFluid(Fluids.SALIENT, new FluidProfile("生理盐", 0xD4F0F7, 2.0F, 15.0F,
				8, 12, 4, 0, 0F, 25.0F, 0, false, false, false, Potion.regeneration.id, 1800, 0, "清盐回春"));
		regFluid(Fluids.FISHOIL, new FluidProfile("深海鱼油", 0xC9B458, 6.0F, 11.0F,
				10, 12, 14, 6, 0F, 0F, 0, false, false, true, Potion.waterBreathing.id, 3600, 0, "深海咸香"));
		regFluid(Fluids.PHEROMONE, new FluidProfile("费洛蒙", 0x6BFF4D, 18.0F, 13.0F,
				18, 16, 16, 26, 0F, 0F, 12, false, false, false, Potion.damageBoost.id, 2800, 1, "虫群狂躁"));
		regFluid(Fluids.PHEROMONE_M, new FluidProfile("异化费洛蒙", 0x9F4DFF, 26.0F, 14.0F,
				16, 18, 18, 34, 0F, 0F, 20, true, false, false, Potion.damageBoost.id, 3200, 2, "异化狂潮"));
		regFluid(Fluids.DEATH, new FluidProfile("死神王水", 0x4D2C7A, 58.0F, -22.0F,
				0, 82, 34, 58, 8.0F, 0F, 45, true, true, false, Potion.harm.id, 20, 2, "锇铱王水"));
		regFluid(Fluids.RADIOSOLVENT, new FluidProfile("辐照溶剂", 0x42FFA8, 34.0F, 11.0F,
				6, 18, 22, 32, 3.0F, 0F, 15, true, false, false, Potion.digSpeed.id, 3000, 1, "荧光溶剂"));
		regFluid(Fluids.NITAN, new FluidProfile("百倍辛烷", 0xB82CFF, 58.0F, 12.0F,
				10, 12, 18, 55, 0F, 0F, 15, true, false, false, Potion.moveSpeed.id, 3600, 2, "极速爆燃"));
		regFluid(Fluids.BIOFUEL, new FluidProfile("生物烈油", 0x8BC93B, 34.0F, 9.0F,
				10, 8, 18, 32, 0F, 0F, 0, false, false, true, Potion.moveSpeed.id, 2200, 1, "植物燃香"));
		regFluid(Fluids.WOODOIL, new FluidProfile("木馏油", 0x8F5A2B, 22.0F, 12.0F,
				8, 6, 28, 22, 0F, 0F, 0, false, false, true, Potion.resistance.id, 2200, 0, "焦木烟油"));
		regFluid(Fluids.DEUTERIUM, new FluidProfile("重氢", 0x52B8FF, 16.0F, 15.0F,
				10, 12, 6, 12, 0F, 0F, 12, true, false, false, Potion.jump.id, 2800, 1, "氘气泡"));
		regFluid(Fluids.TRITIUM, new FluidProfile("超重氢", 0xFF66B2, 22.0F, 14.0F,
				10, 12, 8, 18, 2.5F, 0F, 18, true, false, false, Potion.moveSpeed.id, 3000, 1, "氚光微泡"));
		regFluid(Fluids.HELIUM3, new FluidProfile("氦三", 0xFFE680, 18.0F, 17.0F,
				18, 10, 4, 8, 0F, 0F, 22, true, false, false, Potion.jump.id, 3200, 2, "轻盈气韵"));
		regFluid(Fluids.CARBONDIOXIDE, new FluidProfile("碳酸", 0xD9F2FA, 4.0F, 14.0F,
				12, 26, 4, 6, 0F, 0F, 0, false, false, false, Potion.moveSpeed.id, 1800, 0, "劲爽气泡"));
		regFluid(Fluids.OXYHYDROGEN, new FluidProfile("氢氧", 0x8CF5FF, 44.0F, 11.0F,
				6, 12, 10, 46, 0F, 0F, 10, true, false, false, Potion.damageBoost.id, 2400, 1, "爆燃气泡"));
		regFluid(Fluids.STEAM, new FluidProfile("蒸汽", 0xE6EEF2, 6.0F, 12.0F,
				6, 10, 4, 10, 0F, 0F, 0, false, false, false, Potion.moveSpeed.id, 1800, 0, "清蒸轻雾"));
		regFluid(Fluids.SUPERHOTSTEAM, new FluidProfile("过热汽", 0xFFF2D6, 16.0F, 13.0F,
				6, 10, 8, 24, 0F, 0F, 8, false, false, false, Potion.digSpeed.id, 2400, 1, "高压炙雾"));
		regFluid(Fluids.ULTRAHOTSTEAM, new FluidProfile("超临汽", 0xFFE0A3, 24.0F, 14.0F,
				4, 12, 10, 34, 0F, 0F, 15, true, false, false, Potion.digSpeed.id, 3000, 1, "超临界沸腾"));
		if(Fluids.ESTRADIOL != null) {
			regFluid(Fluids.ESTRADIOL, new FluidProfile("雌韵", 0xD8A8F0, 6.0F, 18.0F,
					26, 8, 4, 2, 0F, 0F, 0, false, false, false, Potion.moveSpeed.id, 2400, 0, "柔润微甜"));
		}

		// ==================== 2. 谷物、果蔬、增香原料 ====================
		regItem(Items.wheat, -1, new IngredientProfile("麦芽", CAT_GRAIN, 0xDFB44E, 10.0F, 10.0F,
				18, 6, 12, 4, 0F, 0F, 0, false, false, Potion.field_76443_y.id, 40, 0, "麦芽芬芳"));
		regItem(Items.sugar, -1, new IngredientProfile("蜜糖", CAT_GRAIN, 0xFFF7E6, 12.0F, 9.0F,
				36, 2, 0, 2, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 1200, 0, "甘甜易饮"));
		regItem(Items.reeds, -1, new IngredientProfile("朗姆", CAT_GRAIN, 0xB89348, 14.0F, 9.0F,
				28, 4, 6, 8, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 1600, 0, "蔗糖醇香"));
		regItem(Items.potato, -1, new IngredientProfile("伏特加", CAT_GRAIN, 0xEAE6DA, 16.0F, 9.0F,
				10, 4, 8, 16, 0F, 0F, 0, false, false, Potion.damageBoost.id, 1400, 0, "凛冽净爽"));
		regItem(Items.baked_potato, -1, new IngredientProfile("焦薯", CAT_GRAIN, 0xC99044, 15.0F, 10.0F,
				16, 4, 10, 12, 0F, 0F, 0, false, false, Potion.resistance.id, 1200, 0, "烘烤谷香"));
		regItem(Items.apple, -1, new IngredientProfile("苹果", CAT_FRUIT, 0xD94E41, 8.0F, 11.0F,
				24, 18, 4, 2, 0F, 0F, 0, false, false, Potion.regeneration.id, 400, 0, "清甜果酸"));
		regItem(Items.golden_apple, 0, new IngredientProfile("金苹", CAT_FRUIT, 0xFFD93B, 10.0F, 16.0F,
				28, 12, 4, 4, 0F, 10.0F, 10, false, false, Potion.regeneration.id, 1200, 1, "鎏金琼浆"));
		regItem(Items.golden_apple, 1, new IngredientProfile("圣辉", CAT_FRUIT, 0xFF9DF0, 12.0F, 22.0F,
				30, 10, 6, 6, 0F, 40.0F, 40, true, false, Potion.resistance.id, 3600, 1, "神圣传世"));
		regItem(Items.melon, -1, new IngredientProfile("翠瓜", CAT_FRUIT, 0xEB5E66, 6.0F, 9.0F,
				26, 12, 2, 2, 0F, 0F, 0, false, false, Potion.jump.id, 1600, 0, "清爽多汁"));
		regItem(Items.carrot, -1, new IngredientProfile("胡萝", CAT_FRUIT, 0xED8232, 6.0F, 7.0F,
				18, 6, 6, 4, 0F, 0F, 0, false, false, Potion.nightVision.id, 1200, 0, "清润草本"));
		regItem(Items.golden_carrot, -1, new IngredientProfile("明眸", CAT_HERB, 0xF5C842, 7.0F, 13.0F,
				20, 6, 8, 4, 0F, 0F, 0, false, false, Potion.nightVision.id, 3600, 0, "明目回甘"));
		regItem(Items.dye, 3, new IngredientProfile("可可", CAT_FRUIT, 0x5E3822, 5.0F, 11.0F,
				18, 4, 26, 6, 0F, 0F, 0, false, false, Potion.digSpeed.id, 1800, 0, "丝绒可可"));
		regItem(Items.dye, 5, new IngredientProfile("紫韵", CAT_HERB, 0x9B4DFF, 4.0F, 12.0F,
				16, 10, 6, 4, 0F, 0F, 0, false, false, Potion.jump.id, 1800, 0, "紫罗兰香"));
		regItem(Item.getItemFromBlock(Blocks.red_mushroom), -1, new IngredientProfile("红菇", CAT_HERB, 0xC93838, 7.0F, 6.0F,
				6, 10, 18, 10, 0F, 0F, 6, false, false, Potion.jump.id, 1800, 1, "林间菌韵"));
		regItem(Item.getItemFromBlock(Blocks.brown_mushroom), -1, new IngredientProfile("棕菇", CAT_HERB, 0x8F6B4B, 7.0F, 8.0F,
				8, 8, 16, 6, 0F, 0F, 6, false, false, Potion.resistance.id, 1400, 0, "醇厚菌香"));
		regItem(Items.pumpkin_pie, -1, new IngredientProfile("南瓜", CAT_FRUIT, 0xD9822B, 7.0F, 10.0F,
				28, 6, 6, 12, 0F, 0F, 0, false, false, Potion.field_76443_y.id, 60, 0, "肉桂秋韵"));
		regItem(Item.getItemFromBlock(Blocks.log), -1, new IngredientProfile("橡木", CAT_WOOD, 0x9C6B3B, 2.0F, 13.0F,
				8, 4, 18, 8, 0F, 0F, 0, false, false, -1, 0, 0, "橡木桶香"));
		regItem(Item.getItemFromBlock(Blocks.planks), -1, new IngredientProfile("木桶", CAT_WOOD, 0xB5844E, 1.0F, 10.0F,
				6, 4, 14, 6, 0F, 0F, 0, false, false, -1, 0, 0, "木质温润"));
		regItem(Items.coal, 1, new IngredientProfile("炭滤", CAT_WOOD, 0x3D3D3D, 3.0F, 12.0F,
				4, -6, 8, -4, 0F, 5.0F, 0, false, false, -1, 0, 0, "木炭柔滤"));

		// ==================== 3. 药理萃取原料 ====================
		regItem(Items.nether_wart, -1, new IngredientProfile("秘酿", CAT_HERB, 0x9C1C32, 9.0F, 11.0F,
				8, 12, 20, 16, 0F, 0F, 8, false, false, Potion.regeneration.id, 900, 0, "草药秘辛"));
		regItem(Items.glowstone_dust, -1, new IngredientProfile("辉光", CAT_HERB, 0xFFE666, 4.0F, 9.0F,
				12, 8, 10, 18, 0F, 0F, 0, true, false, Potion.digSpeed.id, 2400, 1, "荧光微麻"));
		regItem(Items.redstone, -1, new IngredientProfile("红石", CAT_HERB, 0xE62E2E, 4.0F, 8.0F,
				6, 8, 12, 20, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 3000, 1, "电脉冲感"));
		regItem(Items.blaze_powder, -1, new IngredientProfile("烈焰", CAT_NUCLEAR, 0xFF7B1C, 18.0F, 8.0F,
				4, 4, 14, 44, 0F, 0F, 0, false, true, Potion.fireResistance.id, 3600, 0, "炽火灼喉"));
		regItem(Items.magma_cream, -1, new IngredientProfile("熔岩", CAT_HERB, 0xFF9933, 8.0F, 9.0F,
				12, 4, 10, 32, 0F, 0F, 0, false, true, Potion.fireResistance.id, 4200, 0, "温热流心"));
		regItem(Items.gunpowder, -1, new IngredientProfile("火药", CAT_NUCLEAR, 0x595959, 14.0F, -2.0F,
				0, 6, 26, 48, 0F, 0F, 0, false, true, Potion.damageBoost.id, 2000, 1, "硝烟爆裂"));
		regItem(Items.ghast_tear, -1, new IngredientProfile("幽泪", CAT_HERB, 0xD4F5FF, 5.0F, 14.0F,
				10, 14, 10, 4, 0F, 15.0F, 10, false, false, Potion.regeneration.id, 1800, 1, "清冽甘露"));
		regItem(Items.speckled_melon, -1, new IngredientProfile("星瓜", CAT_HERB, 0xFF7A85, 6.0F, 13.0F,
				26, 10, 6, 4, 0F, 0F, 0, false, false, Potion.heal.id, 20, 1, "蜜露沁心"));
		regItem(Items.fish, 3, new IngredientProfile("河豚", CAT_HERB, 0xD9C266, 5.0F, 4.0F,
				4, 14, 22, 14, 0F, 0F, 0, false, false, Potion.waterBreathing.id, 3600, 0, "海鲜微麻"));

		// ==================== 4. 黑暗料理 / 毒物 ====================
		regItem(Items.rotten_flesh, -1, new IngredientProfile("腐朽", CAT_TOXIC, 0x6B5833, 4.0F, -26.0F,
				0, 32, 42, 16, 0F, 0F, 0, false, false, Potion.hunger.id, 600, 1, "腐败怪味"));
		regItem(Items.poisonous_potato, -1, new IngredientProfile("毒薯", CAT_TOXIC, 0x7A8C3B, 8.0F, -20.0F,
				4, 24, 38, 18, 0F, 0F, 0, false, false, Potion.poison.id, 400, 0, "麻痹苦涩"));
		regItem(Items.spider_eye, -1, new IngredientProfile("蛛毒", CAT_TOXIC, 0x702642, 6.0F, -14.0F,
				2, 22, 34, 24, 0F, 0F, 0, false, false, Potion.poison.id, 300, 0, "辛毒刺喉"));

		// ==================== 5. HBM 核科技特色原料 ====================
		regItem(ModItems.bottle_nuka, -1, new IngredientProfile("核子", CAT_NUCLEAR, 0xA83E24, 6.0F, 14.0F,
				32, 14, 12, 10, 0.5F, 0F, 0, false, false, Potion.moveSpeed.id, 2000, 0, "经典核子味"));
		regItem(ModItems.bottle_quantum, -1, new IngredientProfile("量子", CAT_NUCLEAR, 0x2BE3FF, 12.0F, 18.0F,
				30, 14, 10, 16, 2.5F, 0F, 15, true, false, Potion.moveSpeed.id, 3600, 1, "量子气泡"));
		regItem(ModItems.bottle_sparkle, -1, new IngredientProfile("星耀", CAT_NUCLEAR, 0x8CF2FF, 14.0F, 20.0F,
				28, 12, 8, 18, 4.0F, 0F, 25, true, false, Potion.digSpeed.id, 3600, 1, "星辰电离"));
		regItem(ModItems.radaway, -1, new IngredientProfile("净辐", CAT_HERB, 0xFF9F45, 2.0F, 10.0F,
				6, 16, 28, 6, 0F, 80.0F, 0, false, false, HbmPotion.radaway != null ? HbmPotion.radaway.id : Potion.regeneration.id, 1200, 0, "战地药香"));
		regItem(ModItems.radaway_strong, -1, new IngredientProfile("强净辐", CAT_HERB, 0xFF7B24, 3.0F, 13.0F,
				6, 18, 30, 8, 0F, 180.0F, 5, false, false, HbmPotion.radaway != null ? HbmPotion.radaway.id : Potion.regeneration.id, 2000, 1, "强效清辐"));
		regItem(ModItems.radaway_flush, -1, new IngredientProfile("超净辐", CAT_HERB, 0x38F2C8, 4.0F, 16.0F,
				8, 16, 24, 10, 0F, 350.0F, 15, true, false, HbmPotion.radaway != null ? HbmPotion.radaway.id : Potion.regeneration.id, 2800, 2, "超级净辐"));
		regItem(ModItems.radx, -1, new IngredientProfile("抗辐", CAT_HERB, 0xE67E22, 2.0F, 10.0F,
				4, 10, 30, 8, 0F, 25.0F, 0, false, false, HbmPotion.radx != null ? HbmPotion.radx.id : Potion.resistance.id, 3600, 0, "防辐微苦"));
		regItem(ModItems.pill_iodine, -1, new IngredientProfile("碘护", CAT_HERB, 0xB89CE6, 1.0F, 11.0F,
				4, 14, 24, 4, 0F, 45.0F, 0, false, false, HbmPotion.radx != null ? HbmPotion.radx.id : Potion.resistance.id, 3000, 0, "碘片护盾"));
		if(ModItems.pill_red != null) {
			regItem(ModItems.pill_red, -1, new IngredientProfile("雌韵", CAT_HERB, 0xE84C88, 5.0F, 14.0F,
					20, 8, 6, 2, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 2400, 0, "丝柔甜韵"));
		}
		regItem(ModItems.siox, -1, new IngredientProfile("硅氧净", CAT_HERB, 0xD4F5FA, 1.0F, 12.0F,
				6, 10, 20, 2, 0F, 30.0F, 0, false, false, Potion.regeneration.id, 1800, 0, "解毒澄清"));
		regItem(ModItems.xanax, -1, new IngredientProfile("镇静", CAT_HERB, 0xE8EEF2, 0.0F, 11.0F,
				8, 6, 18, -10, 0F, 0F, 0, false, false, Potion.resistance.id, 2400, 0, "醒酒护肝"));
		regItem(ModItems.fmn, -1, new IngredientProfile("安神", CAT_HERB, 0xD9D4F0, 1.0F, 11.0F,
				8, 8, 16, -6, 0F, 0F, 0, false, false, Potion.regeneration.id, 2000, 0, "安神顺喉"));
		regItem(ModItems.five_htp, -1, new IngredientProfile("血清素", CAT_HERB, 0xF5D9E6, 2.0F, 13.0F,
				14, 8, 12, -4, 0F, 0F, 6, false, false, Potion.digSpeed.id, 2600, 1, "愉悦提神"));
		regItem(ModItems.syringe_antidote, -1, new IngredientProfile("解毒针", CAT_HERB, 0x62E69E, 2.0F, 12.0F,
				6, 14, 22, 4, 0F, 20.0F, 0, false, false, Potion.regeneration.id, 2000, 0, "战地解毒"));
		regItem(ModItems.syringe_metal_stimpak, -1, new IngredientProfile("治疗针", CAT_HERB, 0xFF5252, 3.0F, 13.0F,
				8, 12, 18, 8, 0F, 0F, 0, false, false, Potion.regeneration.id, 1800, 1, "战地回血"));
		regItem(ModItems.syringe_metal_super, -1, new IngredientProfile("超治疗针", CAT_HERB, 0xFF387A, 4.0F, 16.0F,
				10, 12, 16, 10, 0F, 15.0F, 8, false, false, Potion.regeneration.id, 2400, 2, "强效疗伤"));
		regItem(ModItems.syringe_metal_medx, -1, new IngredientProfile("止痛针", CAT_HERB, 0x66B2FF, 3.0F, 13.0F,
				4, 10, 22, 6, 0F, 0F, 0, false, false, Potion.resistance.id, 3000, 1, "麻痹减伤"));
		regItem(ModItems.syringe_metal_psycho, -1, new IngredientProfile("赛柯", CAT_NUCLEAR, 0xFF4524, 14.0F, 11.0F,
				2, 14, 24, 42, 0F, 0F, 0, false, true, Potion.damageBoost.id, 3000, 2, "狂暴肾上腺"));
		regItem(ModItems.syringe_awesome, -1, new IngredientProfile("全能针", CAT_NUCLEAR, 0xFFD94D, 10.0F, 18.0F,
				20, 12, 10, 16, 0F, 50.0F, 25, true, false, Potion.damageBoost.id, 3600, 2, "全能激发"));
		regItem(ModItems.syringe_mkunicorn, -1, new IngredientProfile("虹光针", CAT_NUCLEAR, 0xFF8CFF, 12.0F, 18.0F,
				28, 12, 6, 12, 0F, 60.0F, 30, true, false, Potion.moveSpeed.id, 3600, 2, "虹光涌动"));
		regItem(ModItems.med_bag, -1, new IngredientProfile("医疗包", CAT_HERB, 0xF2F7FA, 1.0F, 14.0F,
				10, 10, 18, 2, 0F, 40.0F, 5, false, false, Potion.regeneration.id, 2400, 1, "战地急救"));
		regItem(ModItems.bottle_cherry, -1, new IngredientProfile("樱桃核子", CAT_FRUIT, 0xD92B48, 7.0F, 15.0F,
				36, 16, 8, 8, 0.4F, 0F, 0, false, false, Potion.moveSpeed.id, 2400, 0, "樱桃核子香"));
		regItem(ModItems.bottle_rad, -1, new IngredientProfile("辐射可乐", CAT_NUCLEAR, 0x52FF6B, 14.0F, 16.0F,
				26, 14, 12, 20, 4.5F, 0F, 30, true, false, Potion.digSpeed.id, 3600, 1, "绿光气泡"));
		regItem(ModItems.chocolate_milk, -1, new IngredientProfile("可可奶", CAT_FRUIT, 0x7A4B2E, -2.0F, 15.0F,
				38, 4, 14, -8, 0F, 18.0F, 0, false, false, Potion.regeneration.id, 1400, 0, "丝滑可可奶"));
		regItem(ModItems.chocolate, -1, new IngredientProfile("黑巧", CAT_FRUIT, 0x54301C, 4.0F, 14.0F,
				32, 4, 22, 2, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 1800, 0, "醇苦巧克力"));
		regItem(ModItems.apple_euphemium, -1, new IngredientProfile("粉红圣果", CAT_NUCLEAR, 0xFF8CE8, 16.0F, 22.0F,
				38, 12, 4, 10, 0F, 120.0F, 80, true, false, Potion.resistance.id, 4800, 2, "粉红奇点"));
		regItem(ModItems.balefire_scrambled, -1, new IngredientProfile("野火煎蛋", CAT_NUCLEAR, 0x8CFF45, 16.0F, 11.0F,
				12, 10, 16, 40, 4.0F, 0F, 10, true, true, Potion.fireResistance.id, 3600, 0, "绿焰焦蛋"));
		regItem(ModItems.balefire_and_ham, -1, new IngredientProfile("野火火腿", CAT_NUCLEAR, 0x78E642, 18.0F, 13.0F,
				14, 10, 16, 42, 5.0F, 0F, 15, true, true, Potion.damageBoost.id, 3600, 1, "绿焰炙肉"));
		regItem(ModItems.bottle_mercury, -1, new IngredientProfile("水银", CAT_TOXIC, 0xC8D2DC, 12.0F, -10.0F,
				0, 14, 34, 24, 0F, 0F, 0, false, false, Potion.resistance.id, 2400, 1, "液态重金属"));
		regItem(ModItems.med_ipecac, -1, new IngredientProfile("吐根剂", CAT_TOXIC, 0x8AA64E, 2.0F, -12.0F,
				0, 34, 44, 12, 0F, 35.0F, 0, false, false, Potion.confusion.id, 400, 0, "强力催吐"));
		regItem(ModItems.biomass, -1, new IngredientProfile("生质", CAT_GRAIN, 0x5B8C3B, 11.0F, 5.0F,
				12, 12, 20, 6, 0F, 0F, 0, false, false, -1, 0, 0, "粗犷草青"));
		regItem(ModItems.sulfur, -1, new IngredientProfile("硫火", CAT_NUCLEAR, 0xE6E045, 8.0F, -4.0F,
				0, 14, 24, 38, 0F, 0F, 0, false, true, Potion.fireResistance.id, 1800, 0, "硫磺焦辛"));
		regItem(ModItems.niter, -1, new IngredientProfile("硝霜", CAT_NUCLEAR, 0xE0E5EC, 6.0F, 2.0F,
				4, 12, 16, 26, 0F, 0F, 0, false, false, Potion.digSpeed.id, 1800, 0, "冰凉硝感"));
		regItem(ModItems.powder_cobalt, -1, new IngredientProfile("钴蓝", CAT_NUCLEAR, 0x3D6BFF, 10.0F, 8.0F,
				4, 10, 18, 22, 1.5F, 0F, 0, true, false, Potion.resistance.id, 2400, 1, "钴蓝电离"));
		regItem(ModItems.powder_uranium, -1, new IngredientProfile("铀光", CAT_NUCLEAR, 0x52FF4D, 16.0F, 6.0F,
				4, 12, 20, 28, 6.0F, 0F, 0, true, false, Potion.damageBoost.id, 2400, 1, "荧光铀韵"));
		regItem(ModItems.powder_plutonium, -1, new IngredientProfile("钚焰", CAT_NUCLEAR, 0x45D9A8, 20.0F, 8.0F,
				2, 14, 24, 36, 12.0F, 0F, 0, true, true, Potion.damageBoost.id, 3000, 1, "裂变烈息"));
		regItem(ModItems.powder_schrabidium, -1, new IngredientProfile("Sa蓝", CAT_NUCLEAR, 0x42F5FF, 22.0F, 16.0F,
				12, 10, 14, 28, 5.0F, 0F, 25, true, false, Potion.resistance.id, 3600, 1, "超重核辉光"));
		regItem(ModItems.egg_balefire_shard, -1, new IngredientProfile("野火", CAT_NUCLEAR, 0x7CFF3B, 28.0F, 12.0F,
				0, 8, 20, 56, 14.0F, 0F, 0, true, true, Potion.fireResistance.id, 4800, 0, "翠焰灼心"));
		regItem(ModItems.ingot_euphemium, -1, new IngredientProfile("粉红奇点", CAT_NUCLEAR, 0xFF8CE8, 18.0F, 24.0F,
				36, 12, 6, 12, 0F, 50.0F, 50, true, false, Potion.resistance.id, 4800, 2, "不可名状甘美"));
		regItem(ModItems.coffee, -1, new IngredientProfile("浓缩咖啡", CAT_HERB, 0x4D2F1D, 4.0F, 12.0F,
				8, 6, 32, 8, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 2400, 1, "浓焙提神"));
		regItem(ModItems.coffee_radium, -1, new IngredientProfile("镭光咖啡", CAT_NUCLEAR, 0x62FF8E, 8.0F, 14.0F,
				10, 8, 28, 14, 1.5F, 0F, 0, true, false, Potion.digSpeed.id, 3600, 1, "夜光咖啡因"));
		regItem(ModItems.canteen_vodka, -1, new IngredientProfile("军壶伏特加", CAT_GRAIN, 0xDCE6EC, 24.0F, 11.0F,
				6, 4, 10, 28, 0F, 0F, 0, false, false, Potion.damageBoost.id, 1800, 1, "战壕烈酒"));
		regItem(ModItems.glyphid_meat, -1, new IngredientProfile("虫肉", CAT_TOXIC, 0x7D4234, 6.0F, -14.0F,
				2, 20, 32, 26, 0F, 0F, 0, false, false, Potion.damageBoost.id, 1800, 1, "野性腥膻"));

		// ==================== 5B. HBM 废土植物、烟草、芥子柳与特色消耗品 ====================
		Item flowerItem = ModBlocks.plant_flower != null ? Item.getItemFromBlock(ModBlocks.plant_flower) : null;
		Item tallItem = ModBlocks.plant_tall != null ? Item.getItemFromBlock(ModBlocks.plant_tall) : null;
		Item mushItem = ModBlocks.mush != null ? Item.getItemFromBlock(ModBlocks.mush) : null;

		// 大麻（草本飞叶：松弛抗性、低辣微苦清香）
		IngredientProfile weedProfile = new IngredientProfile("飞叶", CAT_HERB, 0x45A849, 6.0F, 13.0F,
				12, 8, 22, 4, 0F, 0F, 5, false, false, Potion.resistance.id, 2400, 0, "飞叶松弛");
		regItem(flowerItem, EnumFlowerType.WEED.ordinal(), weedProfile);
		regItem(tallItem, EnumTallFlower.WEED.ordinal(), weedProfile);

		// 烟草 & 烟叶 & 香烟（重泥煤烟熏烈酒 / 废土老兵风味）
		regItem(flowerItem, EnumFlowerType.TOBACCO.ordinal(), new IngredientProfile("烟草", CAT_HERB, 0x7D5A36, 7.0F, 9.0F,
				6, 6, 30, 18, 0F, 0F, 0, false, false, Potion.resistance.id, 1800, 0, "草本烟熏"));
		regItem(ModItems.plant_item, EnumPlantType.TOBACCO.ordinal(), new IngredientProfile("烟叶", CAT_HERB, 0x8F6232, 9.0F, 13.0F,
				10, 4, 28, 20, 0F, 0F, 0, false, false, Potion.damageBoost.id, 2000, 0, "焦烤烟叶"));
		regItem(ModItems.cigarette, -1, new IngredientProfile("老烟枪", CAT_HERB, 0xA88563, 10.0F, 6.0F,
				2, 8, 36, 28, 0F, 0F, 0, false, true, Potion.damageBoost.id, 2400, 1, "焦油烟韵"));

		// 富集镉的芥子柳 & 芥子柳叶 & 镉粉（重金属清冷草本 + 强力抑辐协同）
		int radxId = HbmPotion.radx != null ? HbmPotion.radx.id : Potion.resistance.id;
		IngredientProfile cdPlantProfile = new IngredientProfile("镉柳", CAT_NUCLEAR, 0x4A9E7E, 8.0F, 12.0F,
				6, 16, 24, 14, 0F, 28.0F, 0, false, false, radxId, 2800, 0, "镉韵清冷");
		regItem(flowerItem, EnumFlowerType.CD0.ordinal(), cdPlantProfile);
		regItem(flowerItem, EnumFlowerType.CD1.ordinal(), cdPlantProfile);
		regItem(tallItem, EnumTallFlower.CD2.ordinal(), cdPlantProfile);
		regItem(tallItem, EnumTallFlower.CD3.ordinal(), cdPlantProfile);
		regItem(tallItem, EnumTallFlower.CD4.ordinal(), cdPlantProfile);
		regItem(ModItems.plant_item, EnumPlantType.MUSTARDWILLOW.ordinal(), new IngredientProfile("富镉柳叶", CAT_NUCLEAR, 0x3CB892, 10.0F, 15.0F,
				8, 18, 22, 16, 0F, 45.0F, 5, false, false, radxId, 3600, 0, "富镉抑辐"));
		regItem(ModItems.powder_cadmium, -1, new IngredientProfile("镉霜", CAT_NUCLEAR, 0x7099A8, 8.0F, 8.0F,
				0, 14, 26, 20, 0F, 35.0F, 0, false, false, radxId, 3000, 0, "重金属冷冽"));

		// 毛地黄（强心花草，药理萃取极品） & 颠茄（暗影迷幻草，隐身+夜视）
		regItem(flowerItem, EnumFlowerType.FOXGLOVE.ordinal(), new IngredientProfile("毛地黄", CAT_HERB, 0xB84FA8, 6.0F, 14.0F,
				14, 12, 24, 6, 0F, 10.0F, 0, false, false, Potion.regeneration.id, 1800, 1, "强心花露"));
		regItem(flowerItem, EnumFlowerType.NIGHTSHADE.ordinal(), new IngredientProfile("颠茄", CAT_HERB, 0x5B2E8A, 9.0F, 11.0F,
				8, 16, 30, 12, 0F, 0F, 8, false, false, Potion.invisibility.id, 2400, 0, "暗影迷幻"));

		// 5C. 金坷垃巨型 HBM 植物高阶风味料（11 种巨型茎干 / 叶簇 / 发光花蕊）
		Item gStemItem = com.makentmgreatagain.init.ModBlocks.giant_plant_stem != null
				? Item.getItemFromBlock(com.makentmgreatagain.init.ModBlocks.giant_plant_stem) : null;
		Item gCanopyItem = com.makentmgreatagain.init.ModBlocks.giant_plant_canopy != null
				? Item.getItemFromBlock(com.makentmgreatagain.init.ModBlocks.giant_plant_canopy) : null;
		if(gStemItem != null && gCanopyItem != null) {
			// 巨型大麻茎/叶：浓缩飞叶抗性松弛
			regItem(gStemItem, BlockGiantHbmFlora.STEM_HEMP, new IngredientProfile("巨型飞叶干", CAT_HERB, 0x3F8A2E, 10.0F, 18.0F,
					14, 10, 26, 6, 0F, 0F, 8, false, false, Potion.resistance.id, 3600, 1, "浓韵飞叶"));
			regItem(gCanopyItem, BlockGiantHbmFlora.CANOPY_HEMP, new IngredientProfile("巨型飞叶", CAT_HERB, 0x5FB542, 9.0F, 17.0F,
					16, 8, 22, 4, 0F, 0F, 8, false, false, Potion.resistance.id, 3200, 1, "飞叶菁华"));

			// 巨型芥子柳赤干/垂叶：超富集镉清冷抑辐
			regItem(gStemItem, BlockGiantHbmFlora.STEM_WILLOW, new IngredientProfile("赤镉柳干", CAT_NUCLEAR, 0x8F3630, 12.0F, 19.0F,
					6, 18, 28, 18, 0F, 80.0F, 8, false, false, radxId, 4800, 1, "赤镉深韵"));
			regItem(gCanopyItem, BlockGiantHbmFlora.CANOPY_WILLOW, new IngredientProfile("烈焰垂柳", CAT_NUCLEAR, 0xE66435, 11.0F, 18.0F,
					10, 20, 24, 20, 0F, 65.0F, 8, false, false, radxId, 4200, 1, "镉焰清冷"));

			// 巨型毛地黄花茎/紫铃瓣/发光花蕊（顶级强心圣露！）
			regItem(gStemItem, BlockGiantHbmFlora.STEM_FOXGLOVE, new IngredientProfile("巨铃花茎", CAT_HERB, 0x4E783B, 8.0F, 17.0F,
					14, 12, 26, 6, 0F, 18.0F, 4, false, false, Potion.regeneration.id, 2800, 1, "浓萃花露"));
			regItem(gCanopyItem, BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL, new IngredientProfile("紫铃巨瓣", CAT_HERB, 0xD65EC6, 9.0F, 19.0F,
					20, 14, 22, 6, 0F, 22.0F, 6, false, false, Potion.regeneration.id, 3200, 1, "紫铃凝露"));
			regItem(gCanopyItem, BlockGiantHbmFlora.CANOPY_FOXGLOVE_STAMEN, new IngredientProfile("金蕊圣露", CAT_HERB, 0xF5D76E, 12.0F, 26.0F,
					28, 14, 14, 4, 0F, 40.0F, 24, true, false, Potion.regeneration.id, 4200, 2, "金蕊圣药"));

			// 巨型烟草主茎/阔叶：重泥煤烈烟陈香
			regItem(gStemItem, BlockGiantHbmFlora.STEM_TOBACCO, new IngredientProfile("陈酿烟梗", CAT_HERB, 0x5D7B2E, 12.0F, 16.0F,
					8, 6, 34, 24, 0F, 0F, 0, false, true, Potion.damageBoost.id, 3200, 1, "重熏烟梗"));
			regItem(gCanopyItem, BlockGiantHbmFlora.CANOPY_TOBACCO, new IngredientProfile("巨幅烟叶", CAT_HERB, 0x7BA13E, 13.0F, 18.0F,
					12, 6, 30, 22, 0F, 0F, 0, false, true, Potion.damageBoost.id, 3600, 1, "醇厚焦烟"));

			// 巨型颠茄毒茎/毒花簇：幽暗迷幻隐身
			regItem(gStemItem, BlockGiantHbmFlora.STEM_NIGHTSHADE, new IngredientProfile("紫脉毒茎", CAT_HERB, 0x54386E, 11.0F, 16.0F,
					6, 18, 34, 16, 0F, 0F, 10, false, false, Potion.invisibility.id, 3600, 0, "深渊毒韵"));
			regItem(gCanopyItem, BlockGiantHbmFlora.CANOPY_NIGHTSHADE, new IngredientProfile("暗影毒花", CAT_HERB, 0x8A5EB0, 12.0F, 19.0F,
					10, 18, 30, 14, 0F, 0F, 14, false, false, Potion.invisibility.id, 4200, 0, "暗影黑果"));
		}

		// 发光真菌（核爆菌菇：切伦科夫幽光 + 夜视） & 草药膏
		regItem(mushItem, -1, new IngredientProfile("核菌", CAT_NUCLEAR, 0x5CFF7A, 9.0F, 13.0F,
				10, 10, 18, 12, 0.8F, 0F, 12, true, false, Potion.nightVision.id, 3000, 0, "荧光菌香"));
		regItem(ModItems.pill_herbal, -1, new IngredientProfile("百草膏", CAT_HERB, 0x4BB85C, 3.0F, 16.0F,
				12, 10, 22, 4, 0F, 35.0F, 0, false, false, Potion.regeneration.id, 1600, 1, "百草凝露"));

		// HBM 特色果蔬甜点：柠檬 / 棉花糖 / 铅苹果 / Sa苹果
		regItem(ModItems.lemon, -1, new IngredientProfile("鲜柠", CAT_FRUIT, 0xF5E342, 7.0F, 14.0F,
				16, 36, 4, 4, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 1800, 0, "鲜柠柑香"));
		regItem(ModItems.cotton_candy, -1, new IngredientProfile("云糖", CAT_FRUIT, 0xFF99CC, 8.0F, 12.0F,
				46, 4, 0, -4, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 2000, 0, "绵甜云雾"));
		regItem(ModItems.apple_lead, -1, new IngredientProfile("铅苹", CAT_NUCLEAR, 0x697080, 10.0F, 11.0F,
				14, 14, 18, 10, 0F, 45.0F, 0, false, false, Potion.resistance.id, 3000, 1, "铅盾果香"));
		regItem(ModItems.apple_schrabidium, -1, new IngredientProfile("Sa圣果", CAT_NUCLEAR, 0x3DF2FF, 20.0F, 24.0F,
				32, 12, 8, 18, 3.0F, 0F, 60, true, false, Potion.resistance.id, 4800, 2, "超重圣果"));
		regItem(ModItems.meltdown_tool, -1, new IngredientProfile("达洛夫", CAT_NUCLEAR, 0xFF5522, 14.0F, -4.0F,
				0, 12, 26, 36, 3.6F, 0F, 12, true, true, Potion.fireResistance.id, 3000, 0, "3.6伦琴"));

		// ==================== 6. 原版冰/奶/甜点/宝石扩展 ====================
		regItem(Items.milk_bucket, -1, new IngredientProfile("奶昔", CAT_FRUIT, 0xF7F5EE, -4.0F, 12.0F,
				30, 2, 4, -8, 0F, 12.0F, 0, false, false, Potion.regeneration.id, 600, 0, "丝滑奶香"));
		regItem(Items.bread, -1, new IngredientProfile("黑麦", CAT_GRAIN, 0xC48F47, 11.0F, 11.0F,
				18, 6, 12, 6, 0F, 0F, 0, false, false, Potion.field_76443_y.id, 40, 0, "烘焙麦香"));
		regItem(Items.cookie, -1, new IngredientProfile("曲奇", CAT_FRUIT, 0xB87E40, 7.0F, 10.0F,
				28, 4, 12, 4, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 1200, 0, "甜脆饼香"));
		regItem(Items.snowball, -1, new IngredientProfile("冰镇", CAT_FRUIT, 0xD9F4FF, -2.0F, 9.0F,
				6, 8, 2, -10, 0F, 0F, 0, false, false, Potion.fireResistance.id, 1200, 0, "冰爽沁喉"));
		regItem(Item.getItemFromBlock(Blocks.ice), -1, new IngredientProfile("冰魄", CAT_FRUIT, 0x9CE0FF, -2.0F, 11.0F,
				6, 10, 2, -12, 0F, 0F, 0, false, false, Potion.fireResistance.id, 2000, 0, "极寒清冽"));
		regItem(Item.getItemFromBlock(Blocks.packed_ice), -1, new IngredientProfile("永冻", CAT_FRUIT, 0x7DC8FF, 0.0F, 13.0F,
				6, 10, 4, -14, 0F, 0F, 0, false, false, Potion.fireResistance.id, 3000, 0, "万年冰封"));
		regItem(Items.ender_pearl, -1, new IngredientProfile("末影", CAT_NUCLEAR, 0x228C7A, 12.0F, 12.0F,
				8, 12, 16, 20, 0F, 0F, 15, true, false, Potion.nightVision.id, 3000, 0, "虚空幽香"));
		regItem(Items.emerald, -1, new IngredientProfile("翡翠", CAT_HERB, 0x3CE074, 4.0F, 13.0F,
				12, 12, 10, 6, 0F, 0F, 20, false, false, Potion.digSpeed.id, 2400, 1, "宝石清韵"));
		regItem(Items.clay_ball, -1, new IngredientProfile("窖泥", CAT_HERB, 0xA89E94, 2.0F, 11.0F,
				6, 6, 10, 4, 0F, 0F, 0, false, false, -1, 0, 0, "泥窖曲香"));
		regItem(Items.brick, -1, new IngredientProfile("陶曲", CAT_HERB, 0xB5644C, 2.0F, 11.0F,
				8, 4, 10, 6, 0F, 0F, 0, false, false, -1, 0, 0, "红砖曲香"));
		regItem(Item.getItemFromBlock(Blocks.cactus), -1, new IngredientProfile("龙舌兰", CAT_FRUIT, 0x4C9E42, 12.0F, 11.0F,
				16, 12, 14, 18, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 1800, 0, "荒漠清辛"));
		regItem(Item.getItemFromBlock(Blocks.yellow_flower), -1, new IngredientProfile("花露", CAT_HERB, 0xF2D43B, 5.0F, 12.0F,
				22, 10, 8, 4, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 1600, 0, "清雅花香"));
		regItem(Item.getItemFromBlock(Blocks.red_flower), -1, new IngredientProfile("赤花", CAT_HERB, 0xD94545, 6.0F, 11.0F,
				14, 10, 18, 10, 0F, 0F, 0, false, false, Potion.damageBoost.id, 1400, 0, "草本辛芳"));
		regItem(Item.getItemFromBlock(Blocks.double_plant), 0, new IngredientProfile("桂金", CAT_HERB, 0xF5C838, 6.0F, 13.0F,
				28, 8, 6, 4, 0F, 0F, 0, false, false, Potion.regeneration.id, 1000, 0, "金蕊甜香"));
		regItem(Item.getItemFromBlock(Blocks.sapling), 1, new IngredientProfile("杜松", CAT_HERB, 0x3E7D54, 7.0F, 12.0F,
				6, 10, 20, 14, 0F, 0F, 0, false, false, Potion.nightVision.id, 2400, 0, "松柏清辛"));
		regItem(Item.getItemFromBlock(Blocks.tallgrass), 2, new IngredientProfile("蕨草", CAT_HERB, 0x3B8A4E, 6.0F, 11.0F,
				8, 8, 24, 12, 0F, 0F, 0, false, false, Potion.resistance.id, 1800, 0, "林野百草"));

		// ==================== 7. MNGA 附属 & 塔科夫食物联动 ====================
		regItem(com.makentmgreatagain.init.ModItems.crystal_xen, -1, new IngredientProfile("稳态X", CAT_NUCLEAR, 0x6B52FF, 16.0F, 18.0F,
				18, 12, 10, 18, 1.0F, 0F, 40, true, false, Potion.digSpeed.id, 3600, 1, "异星晶韵"));
		regItem(com.makentmgreatagain.init.ModItems.crystal_xen_unstable, -1, new IngredientProfile("狂躁X", CAT_NUCLEAR, 0xB84DFF, 22.0F, 14.0F,
				10, 16, 14, 30, 4.0F, 0F, 60, true, true, Potion.moveSpeed.id, 3600, 2, "不稳态跃迁"));
		regItem(com.makentmgreatagain.init.ModItems.ingot_helicopter, -1, new IngredientProfile("曼巴", CAT_NUCLEAR, 0x9F4DFF, 14.0F, 18.0F,
				14, 10, 12, 24, 0F, 20.0F, 24, true, false, Potion.jump.id, 3600, 2, "紫金荣光"));
		regItem(com.makentmgreatagain.init.ModItems.nugget_helicopter, -1, new IngredientProfile("牢大", CAT_NUCLEAR, 0xB070FF, 10.0F, 14.0F,
				12, 10, 10, 18, 0F, 10.0F, 12, true, false, Potion.jump.id, 2400, 1, "紫金回响"));
		regItem(com.makentmgreatagain.init.ModItems.powder_salt, -1, new IngredientProfile("海盐", CAT_FRUIT, 0xEEF4F7, 2.0F, 10.0F,
				-4, 16, 8, 6, 0F, 0F, 0, false, false, Potion.waterBreathing.id, 2400, 0, "海盐提鲜"));
		regItem(com.makentmgreatagain.init.ModItems.distill_lees, -1, new IngredientProfile("曲糟", CAT_GRAIN, 0xB87A38, 1.5F, 3.0F,
				8, 4, 4, 3, 0F, 0F, 2, false, false, Potion.field_76443_y.id, 20, 0, "精馏曲糟"));
		regItem(com.makentmgreatagain.init.ModItems.aroma_concentrate, -1, new IngredientProfile("凝香", CAT_HERB, 0xF2BA4E, 2.0F, 6.0F,
				10, 5, 3, 4, 0F, 0F, 5, false, false, Potion.regeneration.id, 600, 0, "真空凝香"));
		regItem(com.makentmgreatagain.init.ModItems.meth_pill, -1, new IngredientProfile("冰晶", CAT_HERB, 0x42E8FF, 6.0F, 12.0F,
				8, 16, 26, 8, 0F, 120.0F, 10, true, false, Potion.digSpeed.id, 3600, 1, "透心凉"));
		regItem(com.makentmgreatagain.init.ModItems.arsenic_trioxide, -1, new IngredientProfile("白砷", CAT_TOXIC, 0xE8ECEF, 0.0F, -32.0F,
				0, 12, 46, 22, 0F, 0F, 0, false, false, Potion.poison.id, 600, 2, "剧毒砒霜"));

		// 欧罗巴深海异星鱼酿（木酒桶奇特发酵彩蛋：强酸鲱鱼露 / 硫鳐烈酿 / 毒鳗潜酿 / 熔铁炙酿）
		regItem(com.makentmgreatagain.init.ModItems.europa_whole_fluorofin, -1, new IngredientProfile("酸灯鱼露", CAT_HERB, 0x7CE6CC, 12.0F, 6.0F,
				4, 42, 16, 12, 0F, 0F, 8, true, false, Potion.waterBreathing.id, 3600, 0, "酸鲜鲱韵"));
		regItem(com.makentmgreatagain.init.ModItems.europa_whole_sulfur_ray, -1, new IngredientProfile("硫鳐烈酿", CAT_HERB, 0xD99A38, 16.0F, 4.0F,
				6, 28, 22, 24, 0F, 0F, 6, false, false, Potion.resistance.id, 2400, 0, "硫香厚腻"));
		regItem(com.makentmgreatagain.init.ModItems.europa_whole_nitrosyl_eel, -1, new IngredientProfile("毒鳗深酿", CAT_NUCLEAR, 0xB83242, 22.0F, 8.0F,
				2, 34, 28, 36, 0F, 0F, 12, true, true, Potion.digSpeed.id, 2800, 1, "深渊麻烈"));
		regItem(com.makentmgreatagain.init.ModItems.europa_whole_vent_chimera, -1, new IngredientProfile("熔铁鱼酿", CAT_NUCLEAR, 0xD96528, 20.0F, 10.0F,
				4, 18, 30, 34, 0F, 0F, 10, false, true, Potion.fireResistance.id, 3600, 0, "铁火焦香"));
		regItem(com.makentmgreatagain.init.ModItems.acid_fish_raw, -1, new IngredientProfile("酸鱼鲜酿", CAT_HERB, 0x9AD8C8, 8.0F, 9.0F,
				8, 26, 12, 8, 0F, 0F, 4, false, false, Potion.waterBreathing.id, 2400, 0, "微酸海鲜"));

		regItem(com.makentmgreatagain.init.ModTarkovFood.get("pack_sugar"), -1, new IngredientProfile("方糖", CAT_GRAIN, 0xFFF9EC, 14.0F, 12.0F,
				38, 2, 0, 2, 0F, 0F, 0, false, false, Potion.moveSpeed.id, 1800, 0, "诺文斯克甘甜"));
		regItem(com.makentmgreatagain.init.ModTarkovFood.get("bar_alyonka"), -1, new IngredientProfile("阿廖卡", CAT_FRUIT, 0x6E3F24, 6.0F, 15.0F,
				34, 4, 20, 4, 0F, 0F, 0, false, false, Potion.regeneration.id, 1200, 0, "浓醇牛奶巧"));
		regItem(com.makentmgreatagain.init.ModTarkovFood.get("can_condensed_milk"), -1, new IngredientProfile("炼乳", CAT_FRUIT, 0xFAF1D6, -2.0F, 15.0F,
				42, 2, 2, -6, 0F, 10.0F, 0, false, false, Potion.regeneration.id, 1200, 0, "苏维埃奶香"));
		regItem(com.makentmgreatagain.init.ModTarkovFood.get("bottle_moonshine"), -1, new IngredientProfile("月光私酒", CAT_GRAIN, 0xE8F4FA, 32.0F, 14.0F,
				8, 4, 10, 34, 0F, 0F, 0, false, true, Potion.damageBoost.id, 2400, 1, "六次精馏"));
		regItem(com.makentmgreatagain.init.ModTarkovFood.get("bottle_vodka"), -1, new IngredientProfile("塔科夫伏特加", CAT_GRAIN, 0xE6EEF2, 24.0F, 12.0F,
				6, 4, 10, 26, 0F, 0F, 0, false, false, Potion.resistance.id, 1800, 0, "火焰之水"));
		regItem(com.makentmgreatagain.init.ModTarkovFood.get("bottle_whiskey"), -1, new IngredientProfile("桦炭威士忌", CAT_WOOD, 0xC97A2B, 22.0F, 15.0F,
				14, 6, 18, 20, 0F, 0F, 0, false, false, Potion.resistance.id, 2400, 1, "白桦炭滤"));
		regItem(com.makentmgreatagain.init.ModTarkovFood.get("bottle_beer"), -1, new IngredientProfile("街区精酿", CAT_GRAIN, 0xE0A838, 8.0F, 13.0F,
				18, 8, 16, 4, 0F, 0F, 0, false, false, Potion.digSpeed.id, 1800, 0, "绵密麦泡"));
		regItem(com.makentmgreatagain.init.ModTarkovFood.get("bread_baguette"), -1, new IngredientProfile("法棍", CAT_GRAIN, 0xD19C54, 10.0F, 12.0F,
				16, 6, 10, 4, 0F, 0F, 0, false, false, Potion.field_76443_y.id, 60, 0, "法式烘焙麦香"));

		// 矿辞通配（兼容跨模组作物与粉末）
		regOre("cropWheat", ITEMS.get(new ItemKey(Items.wheat, -1)));
		regOre("cropPotato", ITEMS.get(new ItemKey(Items.potato, -1)));
		regOre("cropApple", ITEMS.get(new ItemKey(Items.apple, -1)));
		regOre("logWood", ITEMS.get(new ItemKey(Item.getItemFromBlock(Blocks.log), -1)));
		regOre("plankWood", ITEMS.get(new ItemKey(Item.getItemFromBlock(Blocks.planks), -1)));
		regOre("dustSulfur", ITEMS.get(new ItemKey(ModItems.sulfur, -1)));
		regOre("dustUranium", ITEMS.get(new ItemKey(ModItems.powder_uranium, -1)));
		regOre("dustCobalt", ITEMS.get(new ItemKey(ModItems.powder_cobalt, -1)));
	}

	public static void regFluid(FluidType type, FluidProfile profile) {
		if(type == null || profile == null) return;
		FLUIDS.put(type.getName(), profile);
	}

	public static void regItem(Item item, int meta, IngredientProfile profile) {
		if(item == null || profile == null) return;
		ITEMS.put(new ItemKey(item, meta), profile);
	}

	public static void regOre(String oreName, IngredientProfile profile) {
		if(oreName == null || profile == null) return;
		ORES.put(oreName, profile);
	}

	/** 任意流体都能拿到独特且有意思的档案：优先查表，未显式注册的流体按全部 HBM 流体特性 + 温度 + 名称动态生成。 */
	public static FluidProfile resolveFluid(FluidType type) {
		init();
		if(type == null || type == Fluids.NONE) {
			return FLUIDS.get(Fluids.WATER.getName());
		}
		FluidProfile direct = FLUIDS.get(type.getName());
		if(direct != null) return direct;

		int color = type.getColor();
		if((color & 0xFFFFFF) == 0) color = 0x7EB8D9;
		String name = type.getName() != null ? type.getName() : "";
		int hash = Math.abs(name.hashCode());
		int temp = type.temperature;

		boolean amat = hasTraitNamed(type, "amat");
		boolean plasma = hasTraitNamed(type, "plasma") || name.contains("PLASMA");
		boolean rad = type.hasTrait(FT_VentRadiation.class) || type.symbol == EnumSymbol.RADIATION;
		boolean corr = type.hasTrait(FT_Corrosive.class) || type.symbol == EnumSymbol.ACID;
		boolean hasToxin = type.hasTrait(FT_Toxin.class);
		boolean hasPoisonTrait = type.hasTrait(FT_Poison.class);
		boolean comb = type.hasTrait(FT_Combustible.class) || type.hasTrait(FT_Flammable.class);
		boolean delicious = hasTraitNamed(type, "delicious");
		boolean gaseous = hasTraitNamed(type, "gaseous") || hasTraitNamed(type, "gaseous_art");
		boolean viscous = hasTraitNamed(type, "viscous");
		boolean pwrMod = type.hasTrait(FT_PWRModerator.class);
		boolean phero = type.hasTrait(FT_Pheromone.class);
		boolean leadCon = hasTraitNamed(type, "leadContainer") || name.contains("LEAD") || name.contains("MERCURY") || name.contains("CADMIUM");
		boolean asphyxiant = type.symbol == EnumSymbol.ASPHYXIANT;
		boolean chemWeapon = (type == Fluids.PHOSGENE || type == Fluids.MUSTARDGAS || type == Fluids.CHLORINE);
		boolean steamLike = name.contains("STEAM");
		boolean cryo = temp <= -50;
		boolean molten = temp >= 300;
		boolean extremeHot = temp >= 800;
		boolean nfpaToxic = !delicious && !steamLike && !cryo && type.poison >= 2;
		boolean isToxic = corr || hasToxin || hasPoisonTrait || chemWeapon || nfpaToxic || leadCon || extremeHot;

		// 1) 反物质 / 反Sa326 流体：极端湮灭危害基底
		if(amat) {
			String pref = (type == Fluids.ASCHRAB) ? "反Sa326" : shortFluidPrefix(type, "反物质");
			return new FluidProfile(pref, color, 72.0F, -12.0F,
					4, 20, 24, 62, 16.0F, 0F, 80, true, true, false,
					Potion.harm.id, 20, 2, "反物质湮灭");
		}
		// 2) 等离子体流体：超高热聚变灼烧基底
		if(plasma) {
			int harmAmp = (temp >= 5000 || type == Fluids.PLASMA_BF) ? 2 : 1;
			return new FluidProfile(shortFluidPrefix(type, "等离子"), color, 58.0F, -8.0F,
					2, 14, 18, 72, 10.0F, 0F, 50, true, true, false,
					Potion.harm.id, 20, harmAmp, "恒星聚变");
		}

		// 3) 综合全部流体特性、NFPA 毒/燃/反应值与温度动态合成真实匹配的属性
		float baseAbv = 6.0F;
		float harmony = 10.0F;
		int sweet = 8 + (hash % 8);
		int sour = 8 + ((hash >> 3) % 8);
		int bitter = 10 + ((hash >> 6) % 8);
		int spicy = 8 + ((hash >> 9) % 8);
		float radAdd = 0.0F;
		float cleanse = 0.0F;
		int xp = 0;
		boolean glow = false;
		int pot = -1;
		int potDur = 2200;
		int potAmp = 0;
		String tag = "特异基底";

		if(delicious) {
			baseAbv += 6.0F; harmony += 10.0F; sweet += 20;
			pot = Potion.regeneration.id; potDur = 2400; tag = "佳肴原液";
		}
		if(phero) {
			baseAbv += 16.0F; harmony += 4.0F; spicy += 18; xp += 12;
			pot = Potion.damageBoost.id; potDur = 2800; potAmp = 1; tag = "生物费洛蒙";
		}
		if(pwrMod) {
			harmony += 5.0F; cleanse += 20.0F;
			pot = Potion.resistance.id; potDur = 2800; tag = "中子慢化";
		}
		if(rad) {
			FT_VentRadiation vr = type.getTrait(FT_VentRadiation.class);
			float rmb = vr != null ? vr.getRadPerMB() : 0.02F;
			radAdd += Math.min(35.0F, Math.max(2.0F, rmb * 180.0F));
			baseAbv += 12.0F; spicy += 16; xp += 15; glow = true;
			if(pot < 0 && !isToxic) { pot = Potion.nightVision.id; potDur = 3200; }
			tag = "放射同位素";
		}
		if(comb) {
			FT_Combustible fc = type.getTrait(FT_Combustible.class);
			long energy = fc != null ? fc.getCombustionEnergy() : 100_000L;
			float fuelScale = Math.min(34.0F, 14.0F + (float) Math.log10(Math.max(10.0D, energy)) * 3.0F);
			baseAbv += fuelScale; spicy += 24;
			if(pot < 0 && !isToxic) {
				pot = Potion.moveSpeed.id; potDur = 2400; potAmp = energy >= 500_000L ? 1 : 0;
			}
			tag = "高能烈燃";
		}
		// 强腐蚀 / 酸碱：绝不给正面急迫，按腐蚀等级直接施加对应阶数的瞬间伤害或剧毒
		if(corr) {
			FT_Corrosive fc = type.getTrait(FT_Corrosive.class);
			int rating = fc != null ? fc.getRating() : 30;
			sour += Math.min(72, 30 + rating / 2);
			spicy += 22;
			harmony -= (rating >= 60 ? 22.0F : (rating >= 40 ? 16.0F : 10.0F));
			if(rating >= 75) {
				pot = Potion.harm.id; potDur = 20; potAmp = 2; tag = "强酸蚀骨";
			} else if(rating >= 50) {
				pot = Potion.harm.id; potDur = 20; potAmp = 1; tag = "强酸蚀喉";
			} else if(rating >= 25) {
				pot = Potion.harm.id; potDur = 20; potAmp = 0; tag = "酸蚀刺激";
			} else {
				pot = Potion.poison.id; potDur = 20 * 10; potAmp = 0; tag = "酸蚀刺激";
			}
		}
		// 毒剂（FT_Toxin，含直伤毒气如胂/湿氯气与药水毒雾）
		if(hasToxin) {
			FT_Toxin tox = type.getTrait(FT_Toxin.class);
			bitter += 26; spicy += 18; harmony -= 15.0F;
			boolean directDmg = false;
			float maxDps = 0.0F;
			if(tox != null && tox.entries != null) {
				for(int i = 0; i < tox.entries.size(); i++) {
					ToxinEntry te = tox.entries.get(i);
					if(te instanceof ToxinDirectDamage) {
						ToxinDirectDamage dd = (ToxinDirectDamage) te;
						directDmg = true;
						float dps = dd.delay > 0 ? (dd.amount * 20.0F / dd.delay) : dd.amount;
						if(dps > maxDps) maxDps = dps;
					}
				}
			}
			if(directDmg) {
				pot = Potion.harm.id; potDur = 20; potAmp = maxDps >= 2.0F ? 1 : 0;
			} else if(pot < 0 || pot != Potion.harm.id) {
				pot = Potion.poison.id; potDur = 20 * 12; potAmp = 1;
			}
			tag = "毒剂灼肺";
		}
		// 传统毒液（FT_Poison，如水银、酸气、苦痛液等）
		if(hasPoisonTrait) {
			FT_Poison fp = type.getTrait(FT_Poison.class);
			bitter += 28; spicy += 14; harmony -= 14.0F;
			if(fp != null && fp.isWithering()) {
				if(pot != Potion.harm.id) {
					pot = Potion.wither.id; potDur = 20 * 10; potAmp = Math.min(2, Math.max(0, fp.getLevel() / 2));
				}
			} else if(pot != Potion.harm.id) {
				pot = Potion.poison.id; potDur = 20 * 12; potAmp = fp != null ? Math.min(2, Math.max(0, fp.getLevel())) : 0;
			}
			if("特异基底".equals(tag) || "高能烈燃".equals(tag)) tag = "剧毒辛烈";
		}
		// 化学武器毒气 & NFPA 高毒等级（如光气、芥子气、氯气、苯胺、二硝基苯、重金属液）
		if(chemWeapon || (nfpaToxic && type.poison >= 4)) {
			bitter += 32; spicy += 20; harmony -= 18.0F;
			if(type == Fluids.PHOSGENE || type == Fluids.MUSTARDGAS) {
				pot = Potion.harm.id; potDur = 20; potAmp = 1;
			} else if(pot != Potion.harm.id) {
				pot = Potion.wither.id; potDur = 20 * 12; potAmp = 1;
			}
			tag = "剧毒呛肺";
		} else if(nfpaToxic && type.poison == 3 && pot != Potion.harm.id && pot != Potion.wither.id) {
			bitter += 24; harmony -= 12.0F;
			pot = Potion.poison.id; potDur = 20 * 12; potAmp = 0;
			if("特异基底".equals(tag) || "高能烈燃".equals(tag)) tag = "工业毒液";
		} else if(leadCon && pot != Potion.harm.id && pot != Potion.wither.id) {
			bitter += 22; harmony -= 12.0F;
			pot = Potion.poison.id; potDur = 20 * 12; potAmp = 1;
			tag = "重金属毒";
		} else if(nfpaToxic && pot < 0) {
			bitter += 16; harmony -= 7.0F;
			pot = Potion.confusion.id; potDur = 20 * 10; potAmp = 0;
			if("特异基底".equals(tag) || "高能烈燃".equals(tag)) tag = "工业杂液";
		}
		// 窒息性气体（CO2、氨、氙、氦等）
		if(asphyxiant && !corr && !hasToxin && !chemWeapon) {
			harmony -= 6.0F;
			if(pot < 0) { pot = Potion.weakness.id; potDur = 20 * 12; potAmp = 0; }
			if("特异基底".equals(tag)) tag = "窒息气闷";
		}
		// 超低温 / 熔融超高温
		if(cryo) {
			spicy = Math.max(0, spicy - 16); sweet += 8; harmony += 4.0F;
			if(pot < 0) { pot = Potion.fireResistance.id; potDur = 3200; }
			tag = "冰晶极寒";
		} else if(extremeHot) {
			baseAbv += 18.0F; spicy += 38; glow = true; xp += 10; harmony -= 10.0F;
			if(pot != Potion.harm.id) {
				pot = Potion.harm.id; potDur = 20; potAmp = temp >= 1500 ? 1 : 0;
			}
			tag = "熔融炽灼";
		} else if(molten) {
			baseAbv += 14.0F; spicy += 26; glow = true; xp += 8;
			if(pot < 0) { pot = Potion.fireResistance.id; potDur = 3200; }
			if("特异基底".equals(tag)) tag = "熔融炽烈";
		}
		if(gaseous) {
			bitter = Math.max(0, bitter - 6); sour += 10;
			if(pot < 0 && !isToxic) { pot = Potion.jump.id; potDur = 2400; potAmp = 1; }
			if("特异基底".equals(tag)) tag = "高压气泡";
		}
		if(viscous) {
			sweet += 6; bitter += 8;
			if(pot < 0 && !isToxic) { pot = Potion.resistance.id; potDur = 2400; }
			if("特异基底".equals(tag)) tag = "厚重挂杯";
		}
		if(pot < 0) {
			int[] fallbackPots = new int[] {
					Potion.moveSpeed.id, Potion.digSpeed.id, Potion.resistance.id,
					Potion.jump.id, Potion.waterBreathing.id, Potion.nightVision.id
			};
			pot = fallbackPots[hash % fallbackPots.length];
		}

		return new FluidProfile(shortFluidPrefix(type, "异液"), color, Math.min(75.0F, baseAbv), harmony,
				sweet, sour, bitter, spicy, radAdd, cleanse, xp, glow, isToxic, false,
				pot, potDur, potAmp, tag);
	}

	/** 抽取任意基底流体基于自身特性（腐蚀/剧毒/毒剂/反物质/高温/超低温/易燃/美味等）的真实衍生药效。 */
	public static List<BrewEffect> extractFluidExtraEffects(FluidType type) {
		List<BrewEffect> extras = new ArrayList<BrewEffect>();
		if(type == null || type == Fluids.NONE) return extras;
		String name = type.getName() != null ? type.getName() : "";

		boolean amat = hasTraitNamed(type, "amat");
		boolean plasma = hasTraitNamed(type, "plasma") || name.contains("PLASMA");
		boolean corr = type.hasTrait(FT_Corrosive.class) || type.symbol == EnumSymbol.ACID;
		boolean hasToxin = type.hasTrait(FT_Toxin.class);
		boolean hasPoisonTrait = type.hasTrait(FT_Poison.class);
		boolean polluting = type.hasTrait(FT_Polluting.class);
		boolean delicious = hasTraitNamed(type, "delicious");
		boolean chemWeapon = (type == Fluids.PHOSGENE || type == Fluids.MUSTARDGAS || type == Fluids.CHLORINE);
		boolean leadCon = hasTraitNamed(type, "leadContainer") || name.contains("LEAD") || name.contains("MERCURY") || name.contains("CADMIUM");
		boolean asphyxiant = type.symbol == EnumSymbol.ASPHYXIANT;
		boolean hazardous = corr || hasToxin || hasPoisonTrait || polluting || chemWeapon || leadCon || asphyxiant
				|| (!delicious && !name.contains("STEAM") && type.temperature > -50 && type.poison >= 1);

		// 1) 腐蚀性流体：按腐蚀等级给予不同强度的瞬间伤害 (Potion.harm) + 蚀骨凋零/中毒
		if(corr) {
			FT_Corrosive fc = type.getTrait(FT_Corrosive.class);
			int rating = fc != null ? fc.getRating() : 30;
			if(rating >= 90) {
				extras.add(new BrewEffect(Potion.harm.id, 20, 3));
				extras.add(new BrewEffect(Potion.wither.id, 20 * 15, 1));
			} else if(rating >= 65) {
				extras.add(new BrewEffect(Potion.harm.id, 20, 2));
				extras.add(new BrewEffect(Potion.wither.id, 20 * 12, 1));
			} else if(rating >= 40) {
				extras.add(new BrewEffect(Potion.harm.id, 20, 1));
				extras.add(new BrewEffect(Potion.wither.id, 20 * 10, 0));
			} else {
				extras.add(new BrewEffect(Potion.harm.id, 20, 0));
				extras.add(new BrewEffect(Potion.poison.id, 20 * 8, 0));
			}
		}

		// 2) 有毒化学 (FT_Toxin)：直接提取全部特有药水效果与直伤，并保证赋予凋零效果
		if(hasToxin) {
			FT_Toxin tox = type.getTrait(FT_Toxin.class);
			boolean addedWither = false;
			if(tox != null && tox.entries != null) {
				for(int i = 0; i < tox.entries.size(); i++) {
					ToxinEntry te = tox.entries.get(i);
					if(te instanceof ToxinDirectDamage) {
						ToxinDirectDamage dd = (ToxinDirectDamage) te;
						float dps = dd.delay > 0 ? (dd.amount * 20.0F / dd.delay) : dd.amount;
						int harmAmp = dps >= 8.0F ? 2 : (dps >= 3.0F ? 1 : 0);
						extras.add(new BrewEffect(Potion.harm.id, 20, harmAmp));
						extras.add(new BrewEffect(Potion.wither.id, 20 * 10, dps >= 6.0F ? 1 : 0));
						addedWither = true;
					} else if(te instanceof ToxinEffects) {
						ToxinEffects effs = (ToxinEffects) te;
						for(int k = 0; k < effs.effects.size(); k++) {
							PotionEffect pe = effs.effects.get(k);
							if(pe != null) {
								if(pe.getPotionID() == Potion.wither.id) addedWither = true;
								extras.add(new BrewEffect(pe.getPotionID(), Math.max(120, pe.getDuration() * 2), pe.getAmplifier()));
							}
						}
					}
				}
			}
			if(!addedWither) {
				extras.add(new BrewEffect(Potion.wither.id, 20 * 10, 0));
			}
		}

		// 3) 有毒化学 (FT_Poison / HBM poison 等级)：赋予凋零效果
		if(hasPoisonTrait) {
			FT_Poison fp = type.getTrait(FT_Poison.class);
			if(fp != null) {
				if(fp.isWithering()) {
					extras.add(new BrewEffect(Potion.wither.id, 20 * (10 + fp.getLevel() * 2), Math.min(2, fp.getLevel() / 2)));
					if(fp.getLevel() >= 3) {
						extras.add(new BrewEffect(Potion.harm.id, 20, 1));
					}
				} else {
					extras.add(new BrewEffect(Potion.wither.id, 20 * (8 + fp.getLevel() * 2), Math.min(1, fp.getLevel() / 2)));
					extras.add(new BrewEffect(Potion.poison.id, 20 * (10 + fp.getLevel() * 3), Math.min(2, fp.getLevel())));
				}
			}
		} else if(!delicious && !hasToxin && type.poison >= 1) {
			int wAmp = type.poison >= 3 ? 1 : 0;
			int wSec = type.poison >= 3 ? 12 : (type.poison == 2 ? 10 : 6);
			extras.add(new BrewEffect(Potion.wither.id, 20 * wSec, wAmp));
		}

		// 3B) 污染物 (FT_Polluting)：喝下或溅到给予中毒效果
		if(polluting && !delicious) {
			FT_Polluting pol = type.getTrait(FT_Polluting.class);
			float weight = 0.0F;
			if(pol != null) {
				for(Float v : pol.releaseMap.values()) if(v != null) weight += v.floatValue();
				for(Float v : pol.burnMap.values()) if(v != null) weight += v.floatValue() * 0.5F;
			}
			int pAmp = weight >= 0.01F ? 1 : 0;
			extras.add(new BrewEffect(Potion.poison.id, 20 * (pAmp > 0 ? 16 : 12), pAmp));
		}

		// 4) 军用毒气（光气/芥子气/氯气）与重金属/含铅液体
		if(type == Fluids.PHOSGENE || type == Fluids.MUSTARDGAS) {
			extras.add(new BrewEffect(Potion.harm.id, 20, 1));
			extras.add(new BrewEffect(Potion.wither.id, 20 * 12, 1));
			extras.add(new BrewEffect(Potion.blindness.id, 20 * 10, 0));
		} else if(type == Fluids.CHLORINE) {
			extras.add(new BrewEffect(Potion.harm.id, 20, 0));
			extras.add(new BrewEffect(Potion.poison.id, 20 * 12, 1));
			extras.add(new BrewEffect(Potion.blindness.id, 20 * 6, 0));
		}
		if(leadCon) {
			extras.add(new BrewEffect(Potion.poison.id, 20 * 12, 0));
			extras.add(new BrewEffect(Potion.moveSlowdown.id, 20 * 14, 0));
		}
		if(type == Fluids.OIL || type == Fluids.CRACKOIL || type == Fluids.COALOIL || type == Fluids.BITUMEN) {
			extras.add(new BrewEffect(Potion.confusion.id, 20 * 12, 0));
		}

		// 5) 特色高危/奇异基底保留高风险高回报特性
		if(amat) {
			extras.add(new BrewEffect(Potion.harm.id, 20, 2));
			extras.add(new BrewEffect(Potion.damageBoost.id, 20 * 180, 1));
			extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 180, 1));
		} else if(plasma) {
			extras.add(new BrewEffect(Potion.harm.id, 20, (type.temperature >= 5000 || type == Fluids.PLASMA_BF) ? 2 : 1));
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 240, 0));
			extras.add(new BrewEffect(Potion.damageBoost.id, 20 * 180, 1));
		} else if(type == Fluids.DEATH) {
			extras.add(new BrewEffect(Potion.damageBoost.id, 20 * 180, 1));
		} else if(type == Fluids.SCHRABIDIC) {
			extras.add(new BrewEffect(Potion.resistance.id, 20 * 180, 1));
		} else if(type == Fluids.BALEFIRE) {
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 240, 0));
		} else if(type == Fluids.ENDERJUICE) {
			extras.add(new BrewEffect(Potion.jump.id, 20 * 210, 1));
		} else if(type == Fluids.NITAN) {
			extras.add(new BrewEffect(Potion.digSpeed.id, 20 * 210, 1));
			extras.add(new BrewEffect(Potion.jump.id, 20 * 180, 1));
		} else if(type == Fluids.LAVA) {
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 240, 0));
			extras.add(new BrewEffect(Potion.damageBoost.id, 20 * 160, 1));
		} else if(type == Fluids.FISHOIL) {
			extras.add(new BrewEffect(Potion.nightVision.id, 20 * 200, 0));
		}

		// 6) 温度物理效应（超低温防烧+极寒冻僵；超高温熔融烫伤+抗火）
		if(type.temperature <= -50) {
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 180, 0));
			if(type.temperature <= -150) {
				extras.add(new BrewEffect(Potion.moveSlowdown.id, 20 * 8, 0));
			} else if(!hazardous) {
				extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 150, 0));
			}
		} else if(type.temperature >= 800 && !plasma && type != Fluids.LAVA && type != Fluids.BALEFIRE) {
			extras.add(new BrewEffect(Potion.harm.id, 20, type.temperature >= 1500 ? 1 : 0));
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 180, 0));
		} else if(type.temperature >= 300 && !hazardous) {
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 180, 0));
		}

		if(delicious) {
			extras.add(new BrewEffect(Potion.field_76444_x.id, 20 * 160, 0));
		}
		// 仅非毒/非腐蚀/非窒息的安全基底才给通用正面衍生效果（防止强酸/毒气平白附带加速力量）
		if(!hazardous) {
			if(hasTraitNamed(type, "gaseous") || hasTraitNamed(type, "gaseous_art")) {
				extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 140, 0));
			}
			if(hasTraitNamed(type, "viscous")) {
				extras.add(new BrewEffect(Potion.resistance.id, 20 * 150, 0));
			}
			if(type.hasTrait(FT_Combustible.class) || type.hasTrait(FT_Flammable.class)) {
				extras.add(new BrewEffect(Potion.damageBoost.id, 20 * 150, 0));
			}
		}
		return extras;
	}

	/**
	 * 按特性注册名安全查询流体特性，不直接硬引用 {@code FluidTraitSimple$FT_Gaseous} 等内部类，
	 * 兼容 NTM 本体与 NTM: Space（后者将 {@code FT_Gaseous} 移至顶层类）。
	 */
	private static boolean hasTraitNamed(FluidType type, String traitName) {
		if(type == null || traitName == null) return false;
		Class<? extends FluidTrait> clazz = FluidTrait.traitNameMap.get(traitName);
		return clazz != null && type.hasTrait(clazz);
	}

	/**
	 * 双端安全的流体名称读取：
	 * <ul>
	 *   <li>HBM 的 {@code FluidType.getLocalizedName()} 带 {@code @SideOnly(Side.CLIENT)}，而
	 *       {@code I18nUtil.resolveKey()} 在专用服务端会返回调试串 {@code "I18N CALL SERVERSIDE - GREAT JOB"}；</li>
	 *   <li>客户端直接返回当前语言本地化名；服务端写入标准翻译键 {@code hbmfluid.xxx}，由各客户端展示时通过
	 *       {@link BrewLocalization#resolveFluidTokens(String)} 按各自语言实时翻译。</li>
	 * </ul>
	 */
	public static String getSafeFluidName(FluidType type) {
		if(type == null || type == Fluids.NONE) return "";
		String key = type.getUnlocalizedName();
		if(cpw.mods.fml.common.FMLCommonHandler.instance().getEffectiveSide().isClient()) {
			if(key != null && key.length() > 0) {
				String translated = net.minecraft.util.StatCollector.translateToLocal(key);
				if(translated != null && translated.length() > 0 && !translated.equals(key)) {
					return translated;
				}
				try {
					String loc = com.hbm.util.i18n.I18nUtil.resolveKey(key);
					if(loc != null && loc.length() > 0 && !loc.equals(key)
							&& !loc.contains("I18N CALL SERVERSIDE")) {
						return loc;
					}
				} catch(Throwable ignored) {}
			}
			String raw = type.getName();
			return raw != null ? raw : "";
		}
		if(key != null && key.length() > 0) {
			return key;
		}
		String raw = type.getName();
		return raw != null ? raw : "";
	}

	private static String shortFluidPrefix(FluidType type, String fallback) {
		try {
			return smartShortName(getSafeFluidName(type), fallback);
		} catch(Throwable ignored) {}
		return fallback;
	}

	/**
	 * 判定物品是否允许放入自由配料槽（SLOT_ING_1..3）：
	 * 禁止一切实体方块与机器，仅允许纯物品及植物/花草/真菌（大麻、烟草、毛地黄、颠茄、芥子柳、蘑菇、发光真菌）。
	 * 注意：陈酿器皿槽（SLOT_CATALYST）仍允许放木头、石头、黑曜石、钢桶、冰块等器皿方块。
	 */
	public static boolean isAllowedIngredient(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		// 无标酒瓶禁止放入酿造机
		if(ItemIndustrialBottle.isBlind(stack)) return false;
		if(stack.getItem() instanceof ItemBlock) {
			Block b = Block.getBlockFromItem(stack.getItem());
			return b instanceof BlockBush
					|| b == Blocks.cactus
					|| b == Blocks.tnt
					|| HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.EXPLOSIVE) > 0.0F
					|| (ModBlocks.plant_flower != null && b == ModBlocks.plant_flower)
					|| (ModBlocks.plant_tall != null && b == ModBlocks.plant_tall)
					|| (ModBlocks.mush != null && b == ModBlocks.mush);
		}
		return true;
	}

	/** 任意合法原料物品都能解析风味：优先成品酒复酿与精确表，再查矿辞与药水/辐射/食物/物品特征兜底。 */
	public static IngredientProfile resolveIngredient(ItemStack stack) {
		init();
		if(stack == null || stack.getItem() == null) return null;
		Item item = stack.getItem();
		int meta = stack.getItemDamage();

		// 0) 已酿好的成品酒瓶投入配料槽：继承其液色、酒精度、风味、辐射/清辐与经验（药效由 BrewEngine 选一半以上继续叠加）
		// 复酿成品酒不截取旧酒名作为新酒词根，新酒名仅由实际酿造原料/流体成分决定
		if(ItemIndustrialBottle.isFilled(stack)) {
			BrewData child = BrewData.fromStack(stack);
			if(child != null) {
				// 陈年老醋回炉复酿：作为极品酸爽催化引子大幅提升和谐度与风味
				if(child.hasCellarFlag(BrewData.CELLAR_BIT_VINEGAR)) {
					return new IngredientProfile("陈醋", CAT_HERB, child.color, 4.0F, 11.0F,
							10, 44, 8, 6,
							child.residualRad, Math.max(15.0F, child.cleanseRad * 0.75F),
							Math.max(12, Math.round(child.xpBonus * 0.65F)), child.cherenkovGlow, false,
							Potion.digSpeed.id, 20 * 180, 0, "老醋引香");
				}
				float abvAdd = Math.max(4.0F, Math.min(34.0F, child.abv * 0.38F));
				// 克制复酿的基础和谐度（避免多瓶相加无脑锁死 S+；差酒复酿反而拉低和谐度）
				float harmAdd = Math.max(-8.0F, Math.min(7.0F, 1.5F + (child.score - 65.0F) * 0.16F));
				return new IngredientProfile("", CAT_HERB, child.color, abvAdd, harmAdd,
						Math.round(child.sweet * 0.42F), Math.round(child.sour * 0.42F),
						Math.round(child.bitter * 0.42F), Math.round(child.spicy * 0.42F),
						child.residualRad, child.cleanseRad * 0.65F,
						Math.round(child.xpBonus * 0.55F), child.cherenkovGlow, child.igniteBurp,
						-1, 0, 0, "复酿勾兑");
			}
		}

		IngredientProfile exact = ITEMS.get(new ItemKey(item, meta));
		if(exact != null) return exact;
		IngredientProfile wild = ITEMS.get(new ItemKey(item, -1));
		if(wild != null) return wild;

		int[] oreIds = OreDictionary.getOreIDs(stack);
		for(int i = 0; i < oreIds.length; i++) {
			String name = OreDictionary.getOreName(oreIds[i]);
			IngredientProfile oreProf = ORES.get(name);
			if(oreProf != null) return oreProf;
		}

		// 通用自由度兜底：根据实际投入物品的药水/辐射/食物/矿辞/名称特征动态推导成分，避免千篇一律
		// 1) 原版药水瓶：直接抽取其真实药水颜色与主效果
		if(item instanceof ItemPotion) {
			@SuppressWarnings("unchecked")
			List<PotionEffect> potList = ((ItemPotion) item).getEffects(stack);
			if(potList != null && !potList.isEmpty()) {
				PotionEffect first = potList.get(0);
				int pid = first.getPotionID();
				int col = (pid >= 0 && pid < Potion.potionTypes.length && Potion.potionTypes[pid] != null)
						? Potion.potionTypes[pid].getLiquidColor() : 0x8A5CFF;
				return new IngredientProfile("药露", CAT_HERB, col, 6.0F, 12.0F,
						16, 12, 14, 8, 0F, 0F, 6, false, false,
						pid, Math.max(1200, first.getDuration()), first.getAmplifier(), "药剂融合");
			}
		}

		// 1B) 所有核反应堆燃料棒 / 核燃料芯块通用解析（RBMK/ZIRNOX/PWR/WATZ/RTG/繁殖棒等，无论新棒还是乏料均有真实核属性）
		if(item instanceof ItemRBMKRod) {
			ItemRBMKRod rod = (ItemRBMKRod) item;
			float itemRad = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.RADIATION);
			// 纯只读方式读取富集度与堆芯温度，不修改未初始化物品的 NBT
			double enrichment = 1.0D;
			double coreHeat = 20.0D;
			if(stack.hasTagCompound()) {
				if(rod.yield > 0.0D && stack.stackTagCompound.hasKey("yield")) {
					enrichment = Math.max(0.0D, Math.min(1.0D, stack.stackTagCompound.getDouble("yield") / rod.yield));
				}
				if(stack.stackTagCompound.hasKey("core")) {
					coreHeat = stack.stackTagCompound.getDouble("core");
				}
			}
			float depleted = (float) (1.0D - enrichment);
			double react = Math.max(0.0D, rod.reactivity);
			float radAdd = Math.min(500.0F, Math.max(8.0F, itemRad * 0.85F + (float) react * 0.25F + depleted * 40.0F));
			float abvAdd = Math.min(28.0F, 12.0F + (float) Math.log1p(Math.max(1.0D, react)) * 3.5F);
			int xp = Math.min(55, 16 + (int) Math.min(25, react * 0.45D) + Math.round(depleted * 15.0F));
			int dur = Math.min(6000, 2400 + (int) Math.min(2400, react * 35.0D) + Math.round(depleted * 800.0F));
			int amp = (react >= 35.0D || rod.heat >= 2.0D || depleted >= 0.4F) ? 2 : 1;
			int pid = (react >= 20.0D || rod.heat >= 1.2D) ? Potion.damageBoost.id : Potion.digSpeed.id;
			boolean hot = (rod.heat >= 1.5D || react >= 25.0D || coreHeat >= 300.0D || itemRad >= 10.0F);
			int col = (rod.colorTint != 0) ? (rod.colorTint | 0x204838) : 0x3BFF9E;
			String tag = depleted >= 0.40F ? "乏料强辐"
					: ((rod.selfRate > 0.0D || react >= 35.0D) ? "临界裂变"
					: (coreHeat >= 300.0D || rod.heat >= 2.0D ? "堆芯炽热" : "高浓裂变"));
			String rodName = extractFuelRodShortName(stack, "燃料棒");
			return new IngredientProfile(rodName, CAT_NUCLEAR, col, abvAdd, 5.0F,
					2, 12, 22, Math.min(52, 22 + (int) Math.min(26, react * 0.5D + rod.heat * 5.0D)),
					radAdd, 0F, xp, true, hot, pid, dur, amp, tag);
		}
		if(isNuclearFuelItem(item)) {
			float itemRad = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.RADIATION);
			float radAdd = Math.min(400.0F, Math.max(6.0F, itemRad * 0.80F));
			float abvAdd = Math.min(24.0F, 11.0F + (float) Math.log1p(Math.max(1.0F, itemRad)) * 3.2F);
			int dur = (int) Math.min(5400, 2200 + itemRad * 60.0F);
			int amp = itemRad >= 12.0F ? 2 : 1;
			int pid = itemRad >= 6.0F ? Potion.damageBoost.id : Potion.digSpeed.id;
			int xp = (int) Math.min(45, Math.max(12, 10 + itemRad * 1.2F));
			String rodName = extractFuelRodShortName(stack, "燃料棒");
			return new IngredientProfile(rodName, CAT_NUCLEAR, itemRad >= 10.0F ? 0x3BFF9E : 0x4CE6FF,
					abvAdd, 4.0F, 2, 10, 20, Math.min(46, 20 + (int) Math.min(22, itemRad)),
					radAdd, 0F, xp, true, itemRad >= 8.0F, pid, dur, amp,
					itemRad >= 12.0F ? "核芯裂变" : "堆芯燃料");
		}

		// 1C) 电池 / 储能元件：按真实剩余电量区分「带电麻舌」与「空电酸涩」
		if(item instanceof IBatteryItem) {
			IBatteryItem bat = (IBatteryItem) item;
			long maxCharge = Math.max(1L, bat.getMaxCharge(stack));
			long curCharge = Math.max(0L, bat.getCharge(stack));
			double ratio = Math.min(1.0D, (double) curCharge / (double) maxCharge);
			if(ratio >= 0.15D) {
				float abvAdd = (float) (10.0D + ratio * 12.0D);
				int dur = 20 * (120 + (int) Math.round(ratio * 150.0D));
				int amp = ratio >= 0.75D ? 1 : 0;
				return new IngredientProfile(shortLabel(stack, "电解"), CAT_NUCLEAR, 0x46C8FF,
						abvAdd, 4.0F + (float) (ratio * 5.0D),
						4, 18, 16, 20 + (int) (ratio * 18.0D),
						0F, 0F, 12 + (int) (ratio * 18.0D), true, false,
						Potion.moveSpeed.id, dur, amp, "带电麻舌");
			}
			return new IngredientProfile(shortLabel(stack, "废电"), CAT_INDUSTRIAL, 0x56605A,
					3.0F, -8.0F, 0, 26, 28, 10, 0F, 0F, 2, false, false,
					Potion.digSpeed.id, 1200, 0, "漏液酸苦");
		}

		// 1D) 附魔书：直接读附魔词条，走出「附魔药酒」风味，不再掉进工业杂料
		if(item instanceof ItemEnchantedBook) {
			@SuppressWarnings("unchecked")
			Map<Integer, Integer> enchs = EnchantmentHelper.getEnchantments(stack);
			if(enchs != null && !enchs.isEmpty()) {
				BrewEffect first = mapEnchantToBrewEffect(enchs);
				int pid = first != null ? first.potionId : Potion.digSpeed.id;
				int dur = first != null ? first.durationTicks : 2600;
				int amp = first != null ? first.amplifier : 1;
				return new IngredientProfile("附魔", CAT_HERB, 0x9B6BFF,
						8.0F, 11.0F, 14, 10, 14, 10,
						0F, 0F, 24 + enchs.size() * 12, true, false,
						pid, dur, amp, "纸墨附魔");
			}
		}

		// 1E) 流体容器自动解包（HBM 储罐/流体桶 或 Forge 流体桶）：直接取出里头的液体入酒
		FluidType containedHbm = extractContainedHbmFluid(stack);
		if(containedHbm != null && containedHbm != Fluids.NONE) {
			FluidProfile cfp = resolveFluid(containedHbm);
			return new IngredientProfile(cfp.namePrefix, cfp.toxic ? CAT_TOXIC : (cfp.cherenkov ? CAT_NUCLEAR : CAT_HERB),
					cfp.color, Math.max(4.0F, Math.min(26.0F, cfp.baseAbv * 0.65F)),
					Math.max(-10.0F, Math.min(12.0F, cfp.harmonyBase * 0.55F)),
					cfp.sweet, cfp.sour, cfp.bitter, cfp.spicy,
					cfp.radAdd, cfp.cleanseRad, cfp.xpBonus, cfp.cherenkov,
					containedHbm.temperature >= 300, cfp.potionId, cfp.potionDur, cfp.potionAmp, cfp.tag);
		}

		// 2) 任意带辐射的物品：按实际活度分段映射不同强度与风味
		float itemRad = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.RADIATION);
		if(itemRad > 0.01F) {
			float radAdd = Math.min(300.0F, Math.max(0.5F, itemRad * 0.75F));
			int dur = (int) Math.min(6000, 1800 + itemRad * 80.0F);
			int amp = itemRad >= 15.0F ? 2 : (itemRad >= 3.0F ? 1 : 0);
			int pid = itemRad >= 8.0F ? Potion.damageBoost.id : (itemRad >= 2.0F ? Potion.digSpeed.id : Potion.nightVision.id);
			int xp = (int) Math.min(45, Math.max(4, itemRad * 1.5F));
			float abvAdd = Math.min(24.0F, 8.0F + (float) Math.log1p(itemRad) * 4.0F);
			int col = itemRad >= 10.0F ? 0x3BFF9E : 0x52E6FF;
			return new IngredientProfile("同位素", CAT_NUCLEAR, col, abvAdd, 6.0F,
					4, 10, 16, Math.min(45, 16 + (int) itemRad), radAdd, 0F, xp, true, itemRad >= 12.0F,
					pid, dur, amp, itemRad >= 10.0F ? "高能电离" : "微辐辛香");
		}

		// 3) 任意未显式注册的食物：依据实际饱食度、饱和度、肉类属性动态生成独立风味与药效
		if(item instanceof ItemFood) {
			ItemFood food = (ItemFood) item;
			int heal = Math.max(1, food.func_150905_g(stack));
			float sat = Math.max(0.1F, food.func_150906_h(stack));
			boolean meat = food.isWolfsFavoriteMeat();
			int hash = Math.abs((item.getUnlocalizedName() + ":" + meta).hashCode());
			int dur = Math.min(4800, 1200 + heal * 260 + (int) (sat * 600));
			int amp = (heal >= 8 || sat >= 0.8F) ? 1 : 0;
			int pid;
			String tag;
			int cat;
			int col;
			if(meat) {
				pid = (hash % 2 == 0) ? Potion.damageBoost.id : Potion.resistance.id;
				tag = "醇厚肉香";
				cat = CAT_GRAIN;
				col = 0xB86240;
			} else if(heal >= 6) {
				pid = (hash % 2 == 0) ? Potion.regeneration.id : Potion.field_76444_x.id; // 伤害吸收
				tag = "饱满佳肴";
				cat = CAT_FRUIT;
				col = 0xE0A84B;
			} else {
				pid = (hash % 3 == 0) ? Potion.moveSpeed.id : (hash % 3 == 1 ? Potion.jump.id : Potion.digSpeed.id);
				tag = "清甜食韵";
				cat = CAT_FRUIT;
				col = 0xD98A52;
			}
			String prefix = shortLabel(stack, meat ? "肉酿" : "鲜酿");
			return new IngredientProfile(prefix, cat, col, Math.min(16.0F, 4.0F + heal * 1.1F), 7.0F + Math.min(6.0F, heal * 0.6F),
					meat ? 8 : (14 + heal * 2), 6 + (hash % 12), meat ? 16 : 6, meat ? (14 + heal) : 4,
					0F, 0F, heal >= 6 ? 8 : 0, false, false, pid, dur, amp, tag);
		}

		// 4) 按矿辞类型动态推导（宝石/晶体、金属/矿粉、作物/蔬果、花草/染料等）
		for(int i = 0; i < oreIds.length; i++) {
			String ore = OreDictionary.getOreName(oreIds[i]);
			if(ore == null) continue;
			int h = Math.abs(ore.hashCode());
			if(ore.startsWith("gem") || ore.startsWith("crystal")) {
				int pid = (h % 3 == 0) ? Potion.digSpeed.id : (h % 3 == 1 ? Potion.nightVision.id : Potion.resistance.id);
				int col = 0x48D8E6 ^ ((h & 0x3F3F3F));
				return new IngredientProfile(shortLabel(stack, "晶萃"), CAT_HERB, col, 6.0F, 12.0F,
						12, 10, 8, 8, 0F, 5.0F, 18, true, false, pid, 3200, 1, "晶萃清韵");
			}
			if(ore.startsWith("crop") || ore.startsWith("listAllfruit") || ore.startsWith("listAllberry") || ore.startsWith("listAllveggie") || ore.startsWith("seed")) {
				int pid = (h % 3 == 0) ? Potion.regeneration.id : (h % 3 == 1 ? Potion.moveSpeed.id : Potion.jump.id);
				int col = 0x98C952 ^ ((h & 0x3F2F1F));
				return new IngredientProfile(shortLabel(stack, "田园"), CAT_FRUIT, col, 9.0F, 10.0F,
						22, 14, 6, 4, 0F, 0F, 0, false, false, pid, 2200, 0, "田园鲜果");
			}
			if(ore.startsWith("flower") || ore.startsWith("treeLeaves") || ore.startsWith("treeSapling") || ore.startsWith("dye")) {
				int pid = (h % 3 == 0) ? Potion.regeneration.id : (h % 3 == 1 ? Potion.waterBreathing.id : Potion.nightVision.id);
				int col = 0x7BC47F ^ ((h & 0x5F3F5F));
				return new IngredientProfile(shortLabel(stack, "花草"), CAT_HERB, col, 5.0F, 9.0F,
						14, 12, 16, 4, 0F, 0F, 4, false, false, pid, 2600, 0, "草木幽香");
			}
			if(ore.startsWith("ingot") || ore.startsWith("dust") || ore.startsWith("nugget") || ore.startsWith("plate")) {
				int pid = (h % 3 == 0) ? Potion.resistance.id : (h % 3 == 1 ? Potion.fireResistance.id : Potion.damageBoost.id);
				int amp = (ore.contains("Titanium") || ore.contains("Tungsten") || ore.contains("Diamond") || ore.contains("Gold") || ore.contains("Steel")) ? 1 : 0;
				int col = 0x8A9AA8 ^ ((h & 0x3F3F3F));
				return new IngredientProfile(shortLabel(stack, "矿冽"), CAT_NUCLEAR, col, 10.0F, 1.0F,
						4, 10, 22, 22, 0F, 8.0F, 6, false, false, pid, 2800, amp, "矿物醇冽");
			}
		}

		// 4B) 固体燃料热值嗅探（煤块/焦炭/火箭燃料块/木馏油压块等未单独注册的可燃物）
		int burnTime = TileEntityFurnace.getItemBurnTime(stack);
		if(burnTime >= 400) {
			double logBurn = Math.log10(Math.max(10.0D, burnTime));
			float abvAdd = (float) Math.min(24.0D, 6.0D + logBurn * 3.8D);
			boolean hotFuel = burnTime >= 1600;
			int spicyAdd = Math.min(44, 12 + (int) (logBurn * 7.0D));
			return new IngredientProfile(shortLabel(stack, "焦炭"), CAT_NUCLEAR, hotFuel ? 0xC45828 : 0x524844,
					abvAdd, hotFuel ? 2.0F : -2.0F,
					2, 6, 24, spicyAdd, 0F, 0F, hotFuel ? 8 : 3, false, hotFuel,
					hotFuel ? Potion.fireResistance.id : Potion.damageBoost.id, 20 * (90 + (int) (logBurn * 30.0D)), 0,
					hotFuel ? "焦油烈气" : "煤焦呛口");
		}

		// 4C) HBM 坩埚材质系统直连（零件/废料/板材/线材/弹壳等自动取真实金属色与材质风味）
		List<MaterialStack> matList = Mats.getMaterialsFromItem(stack);
		if(matList != null && !matList.isEmpty() && matList.get(0) != null && matList.get(0).material != null) {
			NTMMaterial mat = matList.get(0).material;
			int matCol = (mat.moltenColor != 0) ? mat.moltenColor : mat.solidColorLight;
			if(mat == Mats.MAT_GOLD) {
				return new IngredientProfile(shortLabel(stack, "金箔"), CAT_HERB, matCol,
						7.0F, 8.0F, 12, 6, 10, 6, 0F, 0F, 18, false, false,
						Potion.field_76444_x.id, 2400, 1, "金箔挂杯");
			}
			if(mat == Mats.MAT_LEAD || mat == Mats.MAT_BISMUTH) {
				return new IngredientProfile(shortLabel(stack, "铅沉"), CAT_NUCLEAR, matCol,
						6.0F, 1.0F, 2, 10, 22, 12, 0F, 18.0F, 4, false, false,
						Potion.resistance.id, 2600, 0, "铅质沉底");
			}
			if(mat == Mats.MAT_COPPER) {
				return new IngredientProfile(shortLabel(stack, "铜韵"), CAT_NUCLEAR, matCol,
						8.0F, 5.0F, 6, 4, 8, 12, 0F, 0F, 6, false, false,
						Potion.digSpeed.id, 2400, 0, "铜釜清冽");
			}
			if(mat == Mats.MAT_TITANIUM || mat == Mats.MAT_TUNGSTEN || mat == Mats.MAT_STEEL || mat == Mats.MAT_DURA || mat == Mats.MAT_TCALLOY) {
				return new IngredientProfile(shortLabel(stack, "硬钢"), CAT_NUCLEAR, matCol,
						9.0F, 1.0F, 2, 8, 22, 18, 0F, 6.0F, 6, false, false,
						Potion.resistance.id, 2600, 1, "冷钢涩韵");
			}
			return new IngredientProfile(shortLabel(stack, "熔金"), CAT_INDUSTRIAL, matCol,
					5.0F, -4.0F, 2, 10, 24, 16, 0F, 0F, 4, false, false,
					Potion.resistance.id, 1800, 0, "重金属涩");
		}

		// 5) 双语语义词根嗅探 + 非食用杂料兜底：让陌生第三方模组物品的颜色、风味、效果与名称严丝合缝
		IngredientProfile semantic = resolveBySemanticStems(stack);
		if(semantic != null) return semantic;

		int hash = Math.abs((item.getUnlocalizedName() + ":" + meta).hashCode());
		int col = 0x42464A | (hash & 0x6F6F5F);
		boolean isGear = (item instanceof ItemTool) || (item instanceof ItemSword)
				|| (item instanceof ItemArmor) || (item instanceof ItemBow);
		if(isGear) {
			int[] gearPots = new int[] { Potion.resistance.id, Potion.damageBoost.id, Potion.digSpeed.id };
			String[] gearTags = new String[] { "淬铁腥味", "冷钢涩韵", "兵刃铁锈" };
			int idx = hash % gearPots.length;
			return new IngredientProfile(shortLabel(stack, "铁酿"), CAT_INDUSTRIAL, col, 4.0F + (hash % 6), -7.0F + (hash % 4),
					2, 8 + (hash % 8), 24 + ((hash >> 3) % 14), 16 + ((hash >> 6) % 14),
					0F, 0F, 3, false, false,
					gearPots[idx], 1400 + (hash % 3) * 300, 0, gearTags[idx]);
		}
		int[] fallbackPots = new int[] {
				Potion.digSpeed.id, Potion.moveSpeed.id, Potion.resistance.id,
				Potion.fireResistance.id, Potion.jump.id, Potion.nightVision.id
		};
		String[] fallbackTags = new String[] { "机油铁锈", "焊锡焦味", "工业异物", "怪异杂料", "重金属涩", "古怪残渣" };
		int idx = hash % fallbackPots.length;
		return new IngredientProfile(shortLabel(stack, "奇酿"), CAT_INDUSTRIAL, col, 3.0F + (hash % 6), -9.0F + (hash % 5),
				2 + (hash % 6), 10 + ((hash >> 3) % 14), 26 + ((hash >> 6) % 18), 14 + ((hash >> 9) % 16),
				0F, 0F, 2, false, false,
				fallbackPots[idx], 1200 + (hash % 3) * 300, 0, fallbackTags[idx]);
	}

	/** 抽取单件原料的额外联动药效（原版药水全效果 + 高阶/特色原料双效加成，决定具体等级与时长）。 */
	public static List<BrewEffect> extractExtraEffects(ItemStack stack) {
		List<BrewEffect> extras = new ArrayList<BrewEffect>();
		if(stack == null || stack.getItem() == null) return extras;
		Item item = stack.getItem();
		int meta = stack.getItemDamage();

		// 原版药水瓶：将其携带的全部药水效果完整融入酒液
		if(item instanceof ItemPotion) {
			@SuppressWarnings("unchecked")
			List<PotionEffect> potList = ((ItemPotion) item).getEffects(stack);
			if(potList != null) {
				for(int i = 0; i < potList.size(); i++) {
					PotionEffect pe = potList.get(i);
					extras.add(new BrewEffect(pe.getPotionID(), Math.max(1200, (int) (pe.getDuration() * 1.35F)), pe.getAmplifier()));
				}
			}
			return extras;
		}

		// 核燃料棒 / 核芯块：附带真实的裂变热能、切伦科夫夜视与高能机动效果
		if(item instanceof ItemRBMKRod) {
			ItemRBMKRod rod = (ItemRBMKRod) item;
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 240, 0));
			extras.add(new BrewEffect(Potion.nightVision.id, 20 * 260, 0));
			if(rod.reactivity >= 25.0D || rod.heat >= 1.5D || rod.selfRate > 0.0D) {
				extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 200, 1));
			}
			return extras;
		}
		if(isNuclearFuelItem(item)) {
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 200, 0));
			extras.add(new BrewEffect(Potion.nightVision.id, 20 * 220, 0));
			return extras;
		}
		if(item == ModItems.meltdown_tool) {
			extras.add(new BrewEffect(Potion.damageBoost.id, 20 * 200, 1));
			return extras;
		}
		if(item == com.makentmgreatagain.init.ModItems.meth_pill) {
			if(HbmPotion.radx != null) extras.add(new BrewEffect(HbmPotion.radx.id, 20 * 180, 0));
			extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 180, 0));
			extras.add(new BrewEffect(Potion.weakness.id, 20 * 120, 1));
			return extras;
		}
		// 任意附魔物品/附魔书：将附魔词条一并转化为酒液效果
		appendEnchantEffects(stack, extras);
		// 流体容器解包：附带其内部流体的额外联动效果
		FluidType containedFluid = extractContainedHbmFluid(stack);
		if(containedFluid != null && containedFluid != Fluids.NONE) {
			extras.addAll(extractFluidExtraEffects(containedFluid));
		}

		// 高阶特色原料附带专属第二/第三效果
		if(item == Items.golden_apple && meta == 0) {
			extras.add(new BrewEffect(Potion.field_76444_x.id, 20 * 180, 1)); // 伤害吸收 II
			extras.add(new BrewEffect(Potion.resistance.id, 20 * 150, 0));
		} else if(item == Items.golden_apple && meta == 1) {
			extras.add(new BrewEffect(Potion.field_76444_x.id, 20 * 300, 3)); // 伤害吸收 IV
			extras.add(new BrewEffect(Potion.regeneration.id, 20 * 180, 2));
			extras.add(new BrewEffect(Potion.fireResistance.id, 20 * 300, 0));
		} else if(item == Items.ghast_tear) {
			extras.add(new BrewEffect(Potion.field_76434_w.id, 20 * 240, 1)); // 生命提升 II
		} else if(item == Items.golden_carrot) {
			extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 180, 0));
		} else if(item == Items.blaze_powder || item == Items.magma_cream) {
			extras.add(new BrewEffect(Potion.damageBoost.id, 20 * 180, 1));
		} else if(item == ModItems.bottle_quantum || item == ModItems.bottle_sparkle) {
			extras.add(new BrewEffect(Potion.digSpeed.id, 20 * 240, 1));
			extras.add(new BrewEffect(Potion.jump.id, 20 * 200, 1));
		} else if(item == ModItems.radaway || item == ModItems.pill_herbal) {
			extras.add(new BrewEffect(Potion.field_76434_w.id, 20 * 210, 0)); // 生命提升
		} else if(item == ModItems.radaway_strong) {
			extras.add(new BrewEffect(Potion.regeneration.id, 20 * 180, 1));
			extras.add(new BrewEffect(Potion.field_76434_w.id, 20 * 240, 1));
		} else if(item == ModItems.radaway_flush) {
			extras.add(new BrewEffect(Potion.regeneration.id, 20 * 240, 2));
			extras.add(new BrewEffect(Potion.resistance.id, 20 * 240, 1));
			if(HbmPotion.radx != null) extras.add(new BrewEffect(HbmPotion.radx.id, 20 * 300, 0));
		} else if(item == ModItems.syringe_metal_super || item == ModItems.med_bag) {
			extras.add(new BrewEffect(Potion.field_76444_x.id, 20 * 240, 1));
			extras.add(new BrewEffect(Potion.resistance.id, 20 * 180, 0));
		} else if(item == ModItems.syringe_metal_medx) {
			extras.add(new BrewEffect(Potion.field_76444_x.id, 20 * 240, 1));
		} else if(item == ModItems.syringe_metal_psycho) {
			extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 210, 1));
			extras.add(new BrewEffect(Potion.resistance.id, 20 * 210, 0));
		} else if(item == ModItems.syringe_awesome || item == ModItems.syringe_mkunicorn) {
			extras.add(new BrewEffect(Potion.regeneration.id, 20 * 240, 1));
			extras.add(new BrewEffect(Potion.resistance.id, 20 * 240, 1));
			extras.add(new BrewEffect(Potion.digSpeed.id, 20 * 240, 1));
		} else if(item == ModItems.apple_lead) {
			extras.add(new BrewEffect(Potion.field_76444_x.id, 20 * 240, 1));
			if(HbmPotion.radx != null) extras.add(new BrewEffect(HbmPotion.radx.id, 20 * 240, 0));
		} else if(item == ModItems.apple_euphemium) {
			extras.add(new BrewEffect(Potion.regeneration.id, 20 * 300, 2));
			extras.add(new BrewEffect(Potion.field_76444_x.id, 20 * 300, 3));
		} else if(item == ModItems.bottle_rad) {
			extras.add(new BrewEffect(Potion.nightVision.id, 20 * 240, 0));
			extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 240, 1));
		} else if(item == ModItems.bottle_mercury) {
			extras.add(new BrewEffect(Potion.poison.id, 20 * 14, 0));
		} else if(item == ModItems.apple_schrabidium || item == ModItems.ingot_euphemium) {
			extras.add(new BrewEffect(Potion.regeneration.id, 20 * 240, 2));
			extras.add(new BrewEffect(Potion.field_76444_x.id, 20 * 300, 2));
			extras.add(new BrewEffect(Potion.digSpeed.id, 20 * 300, 1));
		} else if(item == com.makentmgreatagain.init.ModItems.crystal_xen
				|| item == com.makentmgreatagain.init.ModItems.crystal_xen_unstable) {
			extras.add(new BrewEffect(Potion.nightVision.id, 20 * 300, 0));
			extras.add(new BrewEffect(Potion.jump.id, 20 * 240, 1));
		} else if(ModBlocks.plant_flower != null && item == Item.getItemFromBlock(ModBlocks.plant_flower)) {
			if(meta == EnumFlowerType.FOXGLOVE.ordinal()) {
				extras.add(new BrewEffect(Potion.field_76434_w.id, 20 * 210, 1)); // 毛地黄：强心生命提升 II
			} else if(meta == EnumFlowerType.NIGHTSHADE.ordinal()) {
				extras.add(new BrewEffect(Potion.nightVision.id, 20 * 240, 0)); // 颠茄：暗夜夜视
			} else if(meta == EnumFlowerType.WEED.ordinal()) {
				extras.add(new BrewEffect(Potion.jump.id, 20 * 200, 0)); // 大麻：轻盈跳跃
			}
		} else if(ModItems.plant_item != null && item == ModItems.plant_item) {
			if(meta == EnumPlantType.MUSTARDWILLOW.ordinal()) {
				extras.add(new BrewEffect(Potion.resistance.id, 20 * 240, 0));
			} else if(meta == EnumPlantType.TOBACCO.ordinal()) {
				extras.add(new BrewEffect(Potion.resistance.id, 20 * 180, 0));
			}
		} else if(ModBlocks.mush != null && item == Item.getItemFromBlock(ModBlocks.mush)) {
			extras.add(new BrewEffect(Potion.digSpeed.id, 20 * 200, 0));
		} else if(com.makentmgreatagain.init.ModBlocks.giant_plant_stem != null
				&& item == Item.getItemFromBlock(com.makentmgreatagain.init.ModBlocks.giant_plant_stem)) {
			if(meta == BlockGiantHbmFlora.STEM_HEMP) {
				extras.add(new BrewEffect(Potion.jump.id, 20 * 260, 1));
			} else if(meta == BlockGiantHbmFlora.STEM_WILLOW) {
				extras.add(new BrewEffect(Potion.resistance.id, 20 * 300, 1));
			} else if(meta == BlockGiantHbmFlora.STEM_FOXGLOVE) {
				extras.add(new BrewEffect(Potion.field_76434_w.id, 20 * 280, 1));
			} else if(meta == BlockGiantHbmFlora.STEM_TOBACCO) {
				extras.add(new BrewEffect(Potion.resistance.id, 20 * 240, 0));
			} else if(meta == BlockGiantHbmFlora.STEM_NIGHTSHADE) {
				extras.add(new BrewEffect(Potion.nightVision.id, 20 * 320, 0));
			}
		} else if(com.makentmgreatagain.init.ModBlocks.giant_plant_canopy != null
				&& item == Item.getItemFromBlock(com.makentmgreatagain.init.ModBlocks.giant_plant_canopy)) {
			if(meta == BlockGiantHbmFlora.CANOPY_HEMP) {
				extras.add(new BrewEffect(Potion.jump.id, 20 * 260, 1));
			} else if(meta == BlockGiantHbmFlora.CANOPY_WILLOW) {
				extras.add(new BrewEffect(Potion.resistance.id, 20 * 280, 1));
			} else if(meta == BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL) {
				extras.add(new BrewEffect(Potion.field_76434_w.id, 20 * 300, 1));
			} else if(meta == BlockGiantHbmFlora.CANOPY_FOXGLOVE_STAMEN) {
				extras.add(new BrewEffect(Potion.field_76434_w.id, 20 * 360, 2)); // 金蕊圣露：生命提升 III
				extras.add(new BrewEffect(Potion.resistance.id, 20 * 300, 1));
			} else if(meta == BlockGiantHbmFlora.CANOPY_TOBACCO) {
				extras.add(new BrewEffect(Potion.resistance.id, 20 * 260, 0));
			} else if(meta == BlockGiantHbmFlora.CANOPY_NIGHTSHADE) {
				extras.add(new BrewEffect(Potion.nightVision.id, 20 * 360, 0));
				extras.add(new BrewEffect(Potion.moveSpeed.id, 20 * 300, 1));
			}
		} else if(item == ModItems.lemon) {
			extras.add(new BrewEffect(Potion.digSpeed.id, 20 * 160, 0));
		}
		return extras;
	}

	/**
	 * 汇总原料的特有非药水属性（瞬间疗伤、净化负面、液体饱食、极寒灭火、清醒护肝、专属触发机制），
	 * 保证如超级消辐宁+铅苹果等组合的所有特色属性完整叠加不丢失！
	 */
	public static void applyItemSpecialAttributes(ItemStack stack, BrewData out) {
		if(stack == null || stack.getItem() == null || out == null) return;
		Item item = stack.getItem();
		int meta = stack.getItemDamage();

		// 1) 成品酒复酿：继承子酒瓶的全部特有非药水属性
		if(ItemIndustrialBottle.isFilled(stack)) {
			BrewData child = BrewData.fromStack(stack);
			if(child != null) {
				out.instantHeal = Math.min(24.0F, out.instantHeal + child.instantHeal * 0.65F);
				if(child.cureDebuffs) out.cureDebuffs = true;
				out.restoreFood = Math.min(20, out.restoreFood + Math.round(child.restoreFood * 0.6F));
				if(child.extinguishFire) out.extinguishFire = true;
				if(child.antiDizzy) out.antiDizzy = true;
				if(out.specialTrait == BrewData.TRAIT_NONE && child.specialTrait != BrewData.TRAIT_NONE) {
					out.specialTrait = child.specialTrait;
				}
			}
			return;
		}

		// 2) 医疗 / 消辐 / 解毒 / 醒酒类专属机制
		if(item == ModItems.radaway_flush) {
			out.instantHeal = Math.min(24.0F, out.instantHeal + 6.0F);
			out.cureDebuffs = true;
			out.antiDizzy = true;
		} else if(item == ModItems.radaway_strong) {
			out.instantHeal = Math.min(24.0F, out.instantHeal + 3.0F);
			out.cureDebuffs = true;
		} else if(item == ModItems.syringe_metal_stimpak) {
			out.instantHeal = Math.min(24.0F, out.instantHeal + 6.0F);
		} else if(item == ModItems.syringe_metal_super) {
			out.instantHeal = Math.min(24.0F, out.instantHeal + 14.0F);
		} else if(item == ModItems.med_bag) {
			out.instantHeal = Math.min(24.0F, out.instantHeal + 12.0F);
			out.cureDebuffs = true;
		} else if(item == ModItems.syringe_awesome || item == ModItems.syringe_mkunicorn) {
			out.instantHeal = Math.min(24.0F, out.instantHeal + 10.0F);
			out.cureDebuffs = true;
		} else if(item == ModItems.siox || item == ModItems.syringe_antidote
				|| item == Items.milk_bucket || item == ModItems.chocolate_milk || item == ModItems.med_ipecac) {
			out.cureDebuffs = true;
		} else if(item == ModItems.xanax || item == ModItems.fmn || item == ModItems.five_htp
				|| item == ModItems.coffee || item == ModItems.coffee_radium) {
			out.antiDizzy = true;
		} else if(item == ModItems.apple_euphemium || (item == Items.golden_apple && meta == 1)) {
			out.instantHeal = Math.min(24.0F, out.instantHeal + 12.0F);
			out.cureDebuffs = true;
		} else if(item == Items.golden_apple && meta == 0) {
			out.instantHeal = Math.min(24.0F, out.instantHeal + 4.0F);
		} else if(item == Items.snowball) {
			out.extinguishFire = true;
		}

		// 3) 食物/口粮类自动附加液体饱食度
		if(item instanceof ItemFood) {
			int heal = ((ItemFood) item).func_150905_g(stack);
			if(heal > 0) {
				out.restoreFood = Math.min(20, out.restoreFood + Math.max(2, heal));
			}
		} else if(item == ModItems.balefire_and_ham || item == ModItems.balefire_scrambled) {
			out.restoreFood = Math.min(20, out.restoreFood + 8);
		}

		// 4) 特有主动触发机制（非固定药水玩法）
		if(item == Items.ender_pearl
				|| item == com.makentmgreatagain.init.ModItems.crystal_xen
				|| item == com.makentmgreatagain.init.ModItems.crystal_xen_unstable) {
			out.specialTrait = BrewData.TRAIT_PHASE_BLINK;
		} else if(item == ModItems.egg_balefire_shard || item == Items.blaze_powder
				|| item == Items.gunpowder || item == ModItems.balefire_and_ham
				|| item == ModItems.meltdown_tool) {
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_THERMAL_SHOCK;
		} else if(item instanceof ItemRBMKRod) {
			ItemRBMKRod rod = (ItemRBMKRod) item;
			if(out.specialTrait == BrewData.TRAIT_NONE) {
				out.specialTrait = (rod.heat >= 2.5D || rod.selfRate > 0.0D)
						? BrewData.TRAIT_THERMAL_SHOCK : BrewData.TRAIT_RAD_PULSE;
			}
		} else if(isNuclearFuelItem(item)) {
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_RAD_PULSE;
		} else if(item == ModItems.apple_lead || item == ModItems.powder_cadmium
				|| (item == ModItems.plant_item && meta == EnumPlantType.MUSTARDWILLOW.ordinal())) {
			out.antiDizzy = true;
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_IRON_STOMACH;
		} else if(item instanceof IBatteryItem) {
			IBatteryItem bat = (IBatteryItem) item;
			long maxCharge = Math.max(1L, bat.getMaxCharge(stack));
			if(bat.getCharge(stack) * 100L / maxCharge >= 15L) {
				if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_ARC_DISCHARGE;
			}
		} else if((ModBlocks.plant_flower != null && item == Item.getItemFromBlock(ModBlocks.plant_flower))
				|| (ModBlocks.mush != null && item == Item.getItemFromBlock(ModBlocks.mush))
				|| item == ModItems.pill_herbal) {
			if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_BOTANICAL_AURA;
		} else if(com.makentmgreatagain.init.ModBlocks.giant_plant_stem != null
				&& item == Item.getItemFromBlock(com.makentmgreatagain.init.ModBlocks.giant_plant_stem)) {
			if(meta == BlockGiantHbmFlora.STEM_WILLOW) {
				out.antiDizzy = true;
				if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_IRON_STOMACH;
			} else {
				if(meta == BlockGiantHbmFlora.STEM_FOXGLOVE) {
					out.instantHeal = Math.min(24.0F, out.instantHeal + 3.0F);
				}
				if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_BOTANICAL_AURA;
			}
		} else if(com.makentmgreatagain.init.ModBlocks.giant_plant_canopy != null
				&& item == Item.getItemFromBlock(com.makentmgreatagain.init.ModBlocks.giant_plant_canopy)) {
			if(meta == BlockGiantHbmFlora.CANOPY_WILLOW) {
				out.antiDizzy = true;
				if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_IRON_STOMACH;
			} else if(meta == BlockGiantHbmFlora.CANOPY_FOXGLOVE_STAMEN) {
				out.instantHeal = Math.min(24.0F, out.instantHeal + 8.0F);
				out.cureDebuffs = true;
				if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_BOTANICAL_AURA;
			} else {
				if(meta == BlockGiantHbmFlora.CANOPY_FOXGLOVE_PETAL) {
					out.instantHeal = Math.min(24.0F, out.instantHeal + 4.0F);
				}
				if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_BOTANICAL_AURA;
			}
		}
		// 附魔物品/附魔书的特有机制映射（火焰附加→烈焰冲击，时运/抢夺→灵感涌现，经验加持）
		applyEnchantSpecialAttributes(stack, out);
	}

	/** 解包 HBM 流体储罐或原版/Forge 流体桶内部的 HBM 流体类型。 */
	public static FluidType extractContainedHbmFluid(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return null;
		Item item = stack.getItem();
		if(item instanceof ItemFluidTank) {
			FluidType ft = Fluids.fromID(stack.getItemDamage());
			return (ft != null && ft != Fluids.NONE) ? ft : null;
		}
		FluidStack fs = FluidContainerRegistry.getFluidForFilledItem(stack);
		if(fs == null && item instanceof IFluidContainerItem) {
			fs = ((IFluidContainerItem) item).getFluid(stack);
		}
		if(fs != null && fs.getFluid() != null && fs.amount > 0) {
			String fname = fs.getFluid().getName();
			if(fname != null) {
				FluidType hbmFt = Fluids.fromName(fname.toUpperCase(java.util.Locale.ROOT));
				if(hbmFt != null && hbmFt != Fluids.NONE) return hbmFt;
			}
		}
		return null;
	}

	@SuppressWarnings("unchecked")
	private static BrewEffect mapEnchantToBrewEffect(Map<Integer, Integer> enchs) {
		if(enchs == null || enchs.isEmpty()) return null;
		for(Map.Entry<Integer, Integer> e : enchs.entrySet()) {
			BrewEffect eff = singleEnchantToEffect(e.getKey().intValue(), e.getValue().intValue());
			if(eff != null) return eff;
		}
		return null;
	}

	@SuppressWarnings("unchecked")
	private static void appendEnchantEffects(ItemStack stack, List<BrewEffect> out) {
		if(stack == null || (!stack.isItemEnchanted() && !(stack.getItem() instanceof ItemEnchantedBook))) return;
		Map<Integer, Integer> enchs = EnchantmentHelper.getEnchantments(stack);
		if(enchs == null || enchs.isEmpty()) return;
		int added = 0;
		for(Map.Entry<Integer, Integer> e : enchs.entrySet()) {
			if(added >= 3) break;
			BrewEffect eff = singleEnchantToEffect(e.getKey().intValue(), e.getValue().intValue());
			if(eff != null) {
				out.add(eff);
				added++;
			}
		}
	}

	private static BrewEffect singleEnchantToEffect(int id, int lvl) {
		int amp = Math.max(0, Math.min(2, (lvl - 1) / 2));
		int dur = 20 * (140 + Math.min(4, lvl) * 35);
		if(id == Enchantment.fireAspect.effectId || id == Enchantment.flame.effectId || id == Enchantment.fireProtection.effectId) {
			return new BrewEffect(Potion.fireResistance.id, dur, 0);
		}
		if(id == Enchantment.sharpness.effectId || id == Enchantment.smite.effectId
				|| id == Enchantment.baneOfArthropods.effectId || id == Enchantment.power.effectId) {
			return new BrewEffect(Potion.damageBoost.id, dur, amp);
		}
		if(id == Enchantment.efficiency.effectId) {
			return new BrewEffect(Potion.digSpeed.id, dur, amp);
		}
		if(id == Enchantment.protection.effectId || id == Enchantment.blastProtection.effectId
				|| id == Enchantment.projectileProtection.effectId || id == Enchantment.thorns.effectId) {
			return new BrewEffect(Potion.resistance.id, dur, amp);
		}
		if(id == Enchantment.featherFalling.effectId) {
			return new BrewEffect(Potion.jump.id, dur, amp);
		}
		if(id == Enchantment.respiration.effectId || id == Enchantment.aquaAffinity.effectId) {
			return new BrewEffect(Potion.waterBreathing.id, dur, 0);
		}
		if(id == Enchantment.fortune.effectId || id == Enchantment.looting.effectId) {
			return new BrewEffect(Potion.moveSpeed.id, dur, amp);
		}
		return null;
	}

	@SuppressWarnings("unchecked")
	private static void applyEnchantSpecialAttributes(ItemStack stack, BrewData out) {
		if(stack == null || out == null) return;
		if(!stack.isItemEnchanted() && !(stack.getItem() instanceof ItemEnchantedBook)) return;
		Map<Integer, Integer> enchs = EnchantmentHelper.getEnchantments(stack);
		if(enchs == null || enchs.isEmpty()) return;
		for(Map.Entry<Integer, Integer> e : enchs.entrySet()) {
			int id = e.getKey().intValue();
			int lvl = e.getValue().intValue();
			out.xpBonus += 10 + lvl * 5;
			if(id == Enchantment.fireAspect.effectId || id == Enchantment.flame.effectId) {
				out.igniteBurp = true;
				if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_THERMAL_SHOCK;
			} else if(id == Enchantment.fortune.effectId || id == Enchantment.looting.effectId) {
				if(out.specialTrait == BrewData.TRAIT_NONE) out.specialTrait = BrewData.TRAIT_LUCKY_SURGE;
			}
		}
	}

	/** 双语语义词根嗅探：对未注册的第三方模组物品，按名称关键字推导合乎直觉的液色、风味与效果。 */
	private static IngredientProfile resolveBySemanticStems(ItemStack stack) {
		String raw = "";
		try { raw = stack.getDisplayName(); } catch(Throwable ignored) {}
		String unloc = stack.getItem().getUnlocalizedName(stack);
		String probe = ((raw != null ? raw : "") + " " + (unloc != null ? unloc : "")).toLowerCase(java.util.Locale.ROOT);
		if(probe.trim().length() == 0) return null;

		if(containsAny(probe, "冰", "霜", "雪", "寒", "冻", "cryo", "frost", "ice", "snow", "glaci")) {
			return new IngredientProfile(shortLabel(stack, "霜酿"), CAT_HERB, 0x8CE6FF,
					7.0F, 5.0F, 12, 10, 6, -6, 0F, 0F, 5, false, false,
					Potion.fireResistance.id, 2400, 0, "冰渣冻牙");
		}
		if(containsAny(probe, "火", "炎", "焰", "熔", "炽", "灼", "blaze", "flame", "pyro", "magma", "inferno", "ember")) {
			return new IngredientProfile(shortLabel(stack, "焰酿"), CAT_NUCLEAR, 0xFF6B24,
					14.0F, 3.0F, 4, 6, 14, 34, 0F, 0F, 8, false, true,
					Potion.damageBoost.id, 2200, 0, "余烬焦香");
		}
		if(containsAny(probe, "电", "雷", "磁", "等离子", "特斯拉", "volt", "tesla", "plasma", "arc", "electro", "lightning", "spark")) {
			return new IngredientProfile(shortLabel(stack, "电酿"), CAT_NUCLEAR, 0x52D0FF,
					12.0F, 3.0F, 4, 16, 14, 22, 0F, 0F, 10, true, false,
					Potion.moveSpeed.id, 2400, 1, "电弧酥麻");
		}
		if(containsAny(probe, "虚空", "末影", "量子", "星辰", "星界", "异界", "void", "ender", "quantum", "astral", "cosmos", "aether")) {
			return new IngredientProfile(shortLabel(stack, "星酿"), CAT_HERB, 0x8A5CFF,
					11.0F, 7.0F, 10, 12, 14, 12, 0F, 0F, 16, true, false,
					Potion.nightVision.id, 2800, 0, "虚空发飘");
		}
		if(containsAny(probe, "毒", "酸", "腐", "瘴", "venom", "acid", "toxic", "blight", "rot")) {
			return new IngredientProfile(shortLabel(stack, "酸毒"), CAT_TOXIC, 0x6AA832,
					9.0F, -10.0F, 0, 32, 28, 16, 0F, 0F, 4, false, false,
					Potion.poison.id, 20 * 12, 0, "酸腐刺鼻");
		}
		if(containsAny(probe, "血", "肉", "心", "骨", "blood", "flesh", "heart", "crimson")) {
			return new IngredientProfile(shortLabel(stack, "猩酿"), CAT_GRAIN, 0xA82028,
					10.0F, 2.0F, 8, 10, 20, 14, 0F, 0F, 6, false, false,
					Potion.damageBoost.id, 2200, 0, "铁腥浓稠");
		}
		return null;
	}

	private static boolean containsAny(String haystack, String... needles) {
		for(int i = 0; i < needles.length; i++) {
			if(haystack.contains(needles[i])) return true;
		}
		return false;
	}

	/** 判断物品是否属于 HBM 各类核反应堆燃料棒或燃料芯块（覆盖 RBMK/ZIRNOX/PWR/WATZ/RTG/繁殖棒等）。 */
	public static boolean isNuclearFuelItem(Item item) {
		if(item == null) return false;
		return (item instanceof ItemRBMKRod)
				|| (item instanceof ItemZirnoxRod)
				|| (item instanceof ItemPWRFuel)
				|| (item instanceof ItemFuelRod)
				|| (item instanceof ItemRBMKPellet)
				|| (item instanceof ItemRTGPellet)
				|| (item instanceof ItemWatzPellet)
				|| (item instanceof ItemBreedingRod)
				|| (item instanceof ItemPileRod)
				|| (item instanceof ItemPileRodMK2);
	}

	/** 从已本地化的燃料棒显示名中提取同位素代号（客户端实时解析专用）。 */
	public static String extractFuelRodShortNameFromText(String raw, String fallback) {
		if(raw == null) return fallback;
		String s = raw.replaceAll("§.", "").trim();
		int sp = s.indexOf(' ');
		if(sp >= 2 && sp <= 10) {
			String lead = s.substring(0, sp).trim();
			boolean asciiCode = true;
			boolean hasAlphaNum = false;
			for(int i = 0; i < lead.length(); i++) {
				char c = lead.charAt(i);
				if((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
					hasAlphaNum = true;
				} else if(c != '-' && c != '_') {
					asciiCode = false;
					break;
				}
			}
			if(asciiCode && hasAlphaNum) return lead;
		}
		return smartShortName(s, fallback);
	}

	/** 从燃料棒提取简练同位素代号：客户端直接截取，服务端写入可按客户端语言实时解析的物品标记。 */
	private static String extractFuelRodShortName(ItemStack stack, String fallback) {
		if(stack == null || stack.getItem() == null) return fallback;
		try {
			if(!stack.hasDisplayName() && !FMLCommonHandler.instance().getEffectiveSide().isClient()) {
				String token = encodeItemToken("bf", stack, fallback);
				if(token != null) return token;
			}
			return extractFuelRodShortNameFromText(stack.getDisplayName(), fallback);
		} catch(Throwable ignored) {}
		return fallback;
	}

	/**
	 * 双端安全的固体原料全名读取：
	 * 客户端直接返回当前语言显示名；服务端写入 {@code [[bi:modid:name@meta]]}，
	 * 由客户端展示时按各自语言实时翻译，避免独立服务端把英文名写死进酒瓶 NBT。
	 */
	public static String getSafeItemName(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return "";
		try {
			if(!stack.hasDisplayName() && !FMLCommonHandler.instance().getEffectiveSide().isClient()) {
				String token = encodeItemToken("bi", stack, null);
				if(token != null) return token;
			}
			String disp = stack.getDisplayName();
			return disp != null ? disp.replaceAll("§.", "").trim() : "";
		} catch(Throwable ignored) {}
		String unloc = stack.getUnlocalizedName();
		return unloc != null ? unloc : "";
	}

	private static String encodeItemToken(String kind, ItemStack stack, String fallback) {
		GameRegistry.UniqueIdentifier uid = GameRegistry.findUniqueIdentifierFor(stack.getItem());
		if(uid == null || uid.modId == null || uid.name == null) return null;
		StringBuilder sb = new StringBuilder(40);
		sb.append("[[").append(kind).append(':').append(uid.modId).append(':').append(uid.name)
				.append('@').append(stack.getItemDamage());
		if(fallback != null) {
			String cleanFb = fallback.replace("|", "").replace("]", "").replace("~", "").trim();
			sb.append('~').append(cleanFb);
		}
		sb.append("]]");
		return sb.toString();
	}

	public static boolean isFuelRodToken(String s) {
		return s != null && s.startsWith("[[bf:") && s.endsWith("]]");
	}

	public static int estimateTokenVisualLength(String s) {
		if(s == null) return 0;
		if(s.startsWith("[[bf:") && s.endsWith("]]")) return 6;
		if((s.startsWith("[[bs:") || s.startsWith("[[bi:")) && s.endsWith("]]")) return 2;
		return s.length();
	}

	private static String shortLabel(ItemStack stack, String fallback) {
		if(stack == null || stack.getItem() == null) return fallback;
		try {
			if(!stack.hasDisplayName() && !FMLCommonHandler.instance().getEffectiveSide().isClient()) {
				String token = encodeItemToken("bs", stack, fallback);
				if(token != null) return token;
			}
			return smartShortName(stack.getDisplayName(), fallback);
		} catch(Throwable ignored) {}
		return fallback;
	}

	/**
	 * 智能提取物品/流体的核心名词短名，避免暴力截前两字或拦腰截断双字词（如「穿在木棍上的棉花糖 -> 穿在」「达洛夫快速熔毁装置 -> 毁装置」）：
	 * <ul>
	 *   <li>中文：优先取最后一个「的」之后的核心名词，循环剥离泛用尾部设备/形态词（溶液/装置/模块/燃料棒等），
	 *       超 4 字时按末字是否单字中心语决定取尾 3 字或尾 2 字；</li>
	 *   <li>英文：剥离括号与 {@code on a / in a / with} 修饰短语，取核心词（如 {@code Marshmallow on a Stick} → {@code Marshmallow}）。</li>
	 * </ul>
	 */
	public static String smartShortName(String raw, String fallback) {
		if(raw == null) return fallback;
		String s = raw.replaceAll("§.", "");
		s = s.replaceAll("\\([^)]*\\)", "").replaceAll("（[^）]*）", "")
				.replaceAll("\\[[^\\]]*\\]", "").replaceAll("【[^】]*】", "").trim();
		if(s.length() == 0) return fallback;

		boolean hasCjk = false;
		for(int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if(c >= '\u4e00' && c <= '\u9fff') { hasCjk = true; break; }
		}

		if(hasCjk) {
			int de = s.lastIndexOf('的');
			if(de >= 0 && de + 1 < s.length()) {
				s = s.substring(de + 1).trim();
			}
			int sep = Math.max(s.lastIndexOf('·'), Math.max(s.lastIndexOf('-'), s.lastIndexOf(' ')));
			if(sep >= 0 && sep + 1 < s.length()) {
				String tail = s.substring(sep + 1).trim();
				if(tail.length() >= 2) s = tail;
			}
			// 剥离泛用容器/形态/设备尾词（避免「达洛夫快速熔毁装置」被拦腰截成「毁装置」）
			String[] fillers = new String[] {
					"燃料棒", "控制棒", "溶液", "液体", "原液", "方块", "物品", "组件", "零件", "部件",
					"粉末", "装置", "设备", "仪器", "模块", "单元", "核心", "机器", "系统", "容器", "工具", "材料", "原料"
			};
			boolean stripped = true;
			while(stripped && s.length() > 3) {
				stripped = false;
				for(int i = 0; i < fillers.length; i++) {
					if(s.length() > fillers[i].length() + 1 && s.endsWith(fillers[i])) {
						s = s.substring(0, s.length() - fillers[i].length()).trim();
						stripped = true;
						break;
					}
				}
			}
			if(s.length() >= 2 && s.length() <= 4) return s;
			if(s.length() > 4) {
				char lastCh = s.charAt(s.length() - 1);
				String headNouns = "机堆棒瓶罐桶枪剑甲帽靴糖果花草药酒水油酸盐粉锭矿晶石木肉饼汤茶奶弹炮核球片丸糕豆莓瓜梨桃杏枣露浆膏汁";
				if(headNouns.indexOf(lastCh) >= 0) {
					return s.substring(s.length() - 3);
				}
				return s.substring(s.length() - 2);
			}
			return fallback;
		} else {
			String lower = s.toLowerCase(java.util.Locale.ROOT);
			String[] stripAfter = new String[] { " on a ", " on ", " in a ", " in ", " with " };
			for(int i = 0; i < stripAfter.length; i++) {
				int idx = lower.indexOf(stripAfter[i]);
				if(idx >= 3) {
					s = s.substring(0, idx).trim();
					lower = s.toLowerCase(java.util.Locale.ROOT);
					break;
				}
			}
			int ofIdx = lower.lastIndexOf(" of ");
			if(ofIdx >= 0 && ofIdx + 4 < s.length()) {
				s = s.substring(ofIdx + 4).trim();
				lower = s.toLowerCase(java.util.Locale.ROOT);
			}
			// 剥离英文前导冠词（the / a / an）
			if(lower.startsWith("the ")) s = s.substring(4).trim();
			else if(lower.startsWith("an ")) s = s.substring(3).trim();
			else if(lower.startsWith("a ")) s = s.substring(2).trim();

			// 剥离泛用英文尾部设备/容器词（如 "Osmiridic Solution" → "Osmiridic"，"Meltdown Applicator" → "Meltdown"）
			String[] rawWords = s.split("\\s+");
			int end = rawWords.length;
			String[] enFillers = new String[] {
					"solution", "liquid", "fluid", "device", "applicator", "module", "unit",
					"component", "part", "assembly", "block", "item", "powder", "dust",
					"rod", "core", "machine", "system", "tool", "container"
			};
			while(end > 1) {
				String tailLow = rawWords[end - 1].toLowerCase(java.util.Locale.ROOT);
				boolean matched = false;
				for(int i = 0; i < enFillers.length; i++) {
					if(enFillers[i].equals(tailLow)) { matched = true; break; }
				}
				if(matched) end--;
				else break;
			}
			if(end == 0) return fallback;
			if(end == 1) return rawWords[0].length() > 14 ? rawWords[0].substring(0, 14) : rawWords[0];
			String last = rawWords[end - 1];
			String prev = rawWords[end - 2];
			if(prev.length() + 1 + last.length() <= 14) return prev + " " + last;
			return last.length() > 14 ? last.substring(0, 14) : last;
		}
	}

	/** 读取陈酿/辐照槽的放射源活度（RAD/s），供伽马速陈计算使用。 */
	public static float getCatalystRadiation(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return 0.0F;
		return Math.max(0.0F, HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.RADIATION));
	}

	/** 判断陈酿槽是否为天然木质增香/滤醇材料（橡木/木板/木炭等）。 */
	public static boolean isNaturalAgingWood(ItemStack stack) {
		return getVesselType(stack) == VESSEL_WOOD;
	}

	/**
	 * 返回基底流体在酿酒产线中的工艺阶梯：
	 * <ul>
	 *   <li>{@code 2}：精馏塔 (WD) 精馏基液（谷物酒心 / 果香原液 / 核子精馏液 / 异星精华液）—— 满血 + 对口加成；</li>
	 *   <li>{@code 1}：工业发酵器/酒窖发酵原醪（麦芽汁 / 果酒原醪 / 核子糖浆 / 异星发酵液）—— 中档品质；</li>
	 *   <li>{@code 0}：水 / 乙醇及其他普通基液直酿 —— 零门槛但品质与属性低一档（保留欧皇概率）。</li>
	 * </ul>
	 */
	public static int getFluidBrewTier(FluidType ft) {
		if(ft == null) return 0;
		if(isModFluid(ft, ModFluids.GRAIN_SPIRIT)
				|| isModFluid(ft, ModFluids.FRUIT_BRANDY)
				|| isModFluid(ft, ModFluids.NUKA_DISTILLATE)
				|| isModFluid(ft, ModFluids.XEN_ESSENCE)) {
			return 2;
		}
		if(isModFluid(ft, ModFluids.MALT_WORT)
				|| isModFluid(ft, ModFluids.FRUIT_MUST)
				|| isModFluid(ft, ModFluids.NUKA_SYRUP)
				|| isModFluid(ft, ModFluids.XEN_NECTAR)) {
			return 1;
		}
		return 0;
	}

	/** 判断精馏塔 (WD) 产出的精馏基液是否与当前酿造路线/配料流派对口匹配。 */
	public static boolean isDistilledFluidMatched(FluidType ft, int routeId,
			int grainCount, int fruitCount, int herbCount, int nucCount) {
		if(ft == null) return false;
		if(isModFluid(ft, ModFluids.GRAIN_SPIRIT)) {
			return routeId == BrewData.ROUTE_DISTILL || grainCount > 0;
		}
		if(isModFluid(ft, ModFluids.FRUIT_BRANDY)) {
			return routeId == BrewData.ROUTE_CRAFT || fruitCount > 0;
		}
		if(isModFluid(ft, ModFluids.NUKA_DISTILLATE)) {
			return routeId == BrewData.ROUTE_CRAFT || routeId == BrewData.ROUTE_NUCLEAR
					|| fruitCount > 0 || grainCount > 0 || nucCount > 0;
		}
		if(isModFluid(ft, ModFluids.XEN_ESSENCE)) {
			return routeId == BrewData.ROUTE_NUCLEAR || routeId == BrewData.ROUTE_PHARMA
					|| nucCount > 0 || herbCount > 0;
		}
		return false;
	}

	private static boolean isModFluid(FluidType ft, ModFluids.FluidDef def) {
		return ft != null && def != null && def.type != null && ft == def.type;
	}

	/** 判定陈酿/器皿槽（SLOT_CATALYST）对应的独特酿造法类型。 */
	public static int getVesselType(ItemStack stack) {
		init();
		if(stack == null || stack.getItem() == null) return VESSEL_NONE;
		if(ItemIndustrialBottle.isBlind(stack)) return VESSEL_NONE;

		// 1. 放射性物品优先走伽马辐照速陈（不消耗）
		if(getCatalystRadiation(stack) > 0.05F) return VESSEL_GAMMA;

		Item item = stack.getItem();
		int meta = stack.getItemDamage();
		Block block = Block.getBlockFromItem(item);

		// 2. 玄武黑曜石地窖瓮（不消耗）
		if(block == Blocks.obsidian) return VESSEL_OBSIDIAN;

		// 3. 石桶 / 陶瓮地窖陈酿（石头/圆石/石砖/砖块/陶瓦/砂岩/黏土/Eeloo石材）
		if(block == Blocks.stone || block == Blocks.cobblestone || block == Blocks.stonebrick
				|| block == Blocks.brick_block || block == Blocks.hardened_clay || block == Blocks.stained_hardened_clay
				|| block == Blocks.sandstone || block == Blocks.mossy_cobblestone
				|| block == com.makentmgreatagain.init.ModBlocks.eeloo_rock
				|| block == com.makentmgreatagain.init.ModBlocks.eeloo_cobblestone
				|| block == com.makentmgreatagain.init.ModBlocks.eeloo_stone_bricks
				|| block == com.makentmgreatagain.init.ModBlocks.eeloo_chiseled_stone_bricks
				|| item == Items.brick || item == Items.clay_ball) {
			return VESSEL_STONE;
		}

		// 4. 冰窖 / 液氧桶冷萃
		if(block == Blocks.ice || block == Blocks.packed_ice || block == Blocks.snow
				|| item == Items.snowball
				|| (ModBlocks.lox_barrel != null && block == ModBlocks.lox_barrel)) {
			return VESSEL_CRYO;
		}

		// 5. 铜釜脱硫精陈
		if((ModItems.ingot_copper != null && item == ModItems.ingot_copper)
				|| (ModBlocks.block_copper != null && block == ModBlocks.block_copper)) {
			return VESSEL_COPPER;
		}

		// 6. 铅盾 / 工业金属流体桶屏蔽净酿
		if((ModItems.ingot_lead != null && item == ModItems.ingot_lead)
				|| (ModItems.ingot_steel != null && item == ModItems.ingot_steel)
				|| (ModBlocks.block_lead != null && block == ModBlocks.block_lead)
				|| (ModBlocks.block_steel != null && block == ModBlocks.block_steel)
				|| (ModBlocks.barrel_steel != null && block == ModBlocks.barrel_steel)
				|| (ModBlocks.barrel_tcalloy != null && block == ModBlocks.barrel_tcalloy)
				|| (ModBlocks.barrel_plastic != null && block == ModBlocks.barrel_plastic)) {
			return VESSEL_LEAD;
		}

		// 7. 木桶 / 木炭自然陈酿
		if(block == Blocks.log || block == Blocks.log2 || block == Blocks.planks
				|| (item == Items.coal && meta == 1)) {
			return VESSEL_WOOD;
		}

		// 矿辞兼容：其他模组木头、铜锭、铅锭、石头
		int[] oreIds = OreDictionary.getOreIDs(stack);
		for(int i = 0; i < oreIds.length; i++) {
			String ore = OreDictionary.getOreName(oreIds[i]);
			if("logWood".equals(ore) || "plankWood".equals(ore)) return VESSEL_WOOD;
			if("ingotCopper".equals(ore) || "blockCopper".equals(ore)) return VESSEL_COPPER;
			if("ingotLead".equals(ore) || "blockLead".equals(ore)) return VESSEL_LEAD;
			if("stone".equals(ore) || "cobblestone".equals(ore)) return VESSEL_STONE;
		}
		return VESSEL_NONE;
	}

	/** 判断该陈酿器皿是否可反复使用（不消耗）：放射源、黑曜石、流体桶、金属块、液氧桶均不消耗。 */
	public static boolean isVesselReusable(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		if(getCatalystRadiation(stack) > 0.05F) return true;
		Block block = Block.getBlockFromItem(stack.getItem());
		if(block == Blocks.obsidian) return true;
		if(ModBlocks.block_copper != null && block == ModBlocks.block_copper) return true;
		if(ModBlocks.block_lead != null && block == ModBlocks.block_lead) return true;
		if(ModBlocks.block_steel != null && block == ModBlocks.block_steel) return true;
		if(ModBlocks.barrel_steel != null && block == ModBlocks.barrel_steel) return true;
		if(ModBlocks.barrel_tcalloy != null && block == ModBlocks.barrel_tcalloy) return true;
		if(ModBlocks.barrel_plastic != null && block == ModBlocks.barrel_plastic) return true;
		if(ModBlocks.lox_barrel != null && block == ModBlocks.lox_barrel) return true;
		return false;
	}

	public static List<String> getAllRegisteredFluidNames() {
		init();
		return new ArrayList<String>(FLUIDS.keySet());
	}

	/** 判断流体是否在酿造注册表中有显式档案（供 NEI U 键风味卡判定使用）。 */
	public static boolean hasExplicitFluid(FluidType type) {
		init();
		return type != null && type != Fluids.NONE && FLUIDS.containsKey(type.getName());
	}

	/** 判断物品是否在酿造注册表中有显式档案或矿辞档案（供 NEI U 键风味卡判定使用）。 */
	public static boolean hasExplicitIngredient(ItemStack stack) {
		init();
		if(stack == null || stack.getItem() == null) return false;
		Item item = stack.getItem();
		int meta = stack.getItemDamage();
		if(ITEMS.containsKey(new ItemKey(item, meta)) || ITEMS.containsKey(new ItemKey(item, -1))) {
			return true;
		}
		int[] oreIds = OreDictionary.getOreIDs(stack);
		for(int i = 0; i < oreIds.length; i++) {
			if(ORES.containsKey(OreDictionary.getOreName(oreIds[i]))) return true;
		}
		return false;
	}
}
