package com.makentmgreatagain.brew;

import java.util.Random;

import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType;
import com.hbm.blocks.generic.BlockTallPlant.EnumTallFlower;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ItemEnums.EnumPlantType;
import com.hbm.items.ModItems;
import com.hbm.items.food.ItemConserve;
import com.hbm.potion.HbmPotion;
import com.makentmgreatagain.brew.BrewData.BrewEffect;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.init.ModTarkovFood;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;

/**
 * 工业酿造机：风味自由协同加成 + 10 款隐藏传奇特调配方。
 *
 * <p>设计原则：绝不限制玩家自由混搭，任何组合都能酿出合理成品；
 * 当玩家自由探索出经典搭配或隐藏传奇组合时，额外赋予专属传奇酒名、高分奖励、风味词条与特色效果！</p>
 */
public final class BrewLegendary {

	private BrewLegendary() {}

	public static void applySynergiesAndLegends(FluidType baseFluid, ItemStack[] ingredients, ItemStack catalyst, BrewData out) {
		applySynergiesAndLegends(baseFluid, ingredients, catalyst, out, null, false, 1.0F, 0, 72.0F);
	}

	public static void applySynergiesAndLegends(FluidType baseFluid, ItemStack[] ingredients, ItemStack catalyst,
			BrewData out, Random rand, boolean scorched) {
		applySynergiesAndLegends(baseFluid, ingredients, catalyst, out, rand, scorched, 1.0F, 0, 72.0F);
	}

	public static void applySynergiesAndLegends(FluidType baseFluid, ItemStack[] ingredients, ItemStack catalyst,
			BrewData out, Random rand, boolean scorched,
			float tierDurMult, int tierAmpPenalty, float tierFloor) {
		applySynergiesAndLegends(baseFluid, ingredients, catalyst, out, rand, scorched,
				tierDurMult, tierAmpPenalty, tierFloor, false);
	}

	public static void applySynergiesAndLegends(FluidType baseFluid, ItemStack[] ingredients, ItemStack catalyst,
			BrewData out, Random rand, boolean scorched,
			float tierDurMult, int tierAmpPenalty, float tierFloor, boolean hasOtherFluids) {
		boolean isGrainSpirit = isFluid(baseFluid, ModFluids.GRAIN_SPIRIT);
		boolean isFruitBrandy = isFluid(baseFluid, ModFluids.FRUIT_BRANDY);
		boolean isNukaDist = isFluid(baseFluid, ModFluids.NUKA_DISTILLATE);
		boolean isXenEssence = isFluid(baseFluid, ModFluids.XEN_ESSENCE);
		boolean isMaltAny = isGrainSpirit || isFluid(baseFluid, ModFluids.MALT_WORT);
		boolean isFruitAny = isFruitBrandy || isFluid(baseFluid, ModFluids.FRUIT_MUST);
		boolean isNukaAny = isNukaDist || isFluid(baseFluid, ModFluids.NUKA_SYRUP);
		boolean isXenAny = isXenEssence || isFluid(baseFluid, ModFluids.XEN_NECTAR);
		boolean isBasicLiquid = (baseFluid == Fluids.WATER || baseFluid == Fluids.ETHANOL);
		boolean hasAroma = hasAnyItem(ingredients, com.makentmgreatagain.init.ModItems.aroma_concentrate);
		// ---- 1. 自由混搭风味协同（鼓励多维度自由创意搭配）----
		boolean hasSugarSweet = hasAnyItem(ingredients, Items.sugar, ModTarkovFood.get("pack_sugar"), ModTarkovFood.get("can_condensed_milk"), ModItems.cotton_candy);
		boolean hasMilk = hasAnyItem(ingredients, Items.milk_bucket, ModTarkovFood.get("can_condensed_milk"));
		boolean hasSweet = hasSugarSweet || hasMilk;
		boolean hasCocoa = hasItemMeta(ingredients, Items.dye, 3) || hasAnyItem(ingredients, ModTarkovFood.get("bar_alyonka"));
		boolean hasIce = hasAnyItem(ingredients, Items.snowball, Item.getItemFromBlock(Blocks.ice), Item.getItemFromBlock(Blocks.packed_ice))
				|| out.agingMode == BrewData.AGING_CRYO;
		boolean hasSalt = hasAnyItem(ingredients, com.makentmgreatagain.init.ModItems.powder_salt);
		boolean hasFruit = hasAnyItem(ingredients, Items.apple, Items.golden_apple, Items.melon, ModItems.lemon) || isFruitAny;
		boolean hasCoffee = hasAnyItem(ingredients, ModItems.coffee, ModItems.coffee_radium) || baseFluid == Fluids.MUG || baseFluid == Fluids.MUG_HOT;
		boolean hasCharcoal = hasItemMeta(ingredients, Items.coal, 1)
				|| (catalyst != null && catalyst.getItem() == Items.coal && catalyst.getItemDamage() == 1);
		boolean hasOakOrCharcoal = hasAnyItem(ingredients, Item.getItemFromBlock(Blocks.log), Item.getItemFromBlock(Blocks.planks))
				|| hasCharcoal
				|| BrewRegistry.isNaturalAgingWood(catalyst);
		boolean hasWheat = hasAnyItem(ingredients, Items.wheat);
		boolean hasPotato = hasAnyItem(ingredients, Items.potato, Items.baked_potato);
		boolean hasClayOrBrick = hasAnyItem(ingredients, Items.clay_ball, Items.brick);
		boolean hasReeds = hasAnyItem(ingredients, Items.reeds);
		boolean hasCactus = hasAnyItem(ingredients, Item.getItemFromBlock(Blocks.cactus));
		boolean hasDandelion = hasAnyItem(ingredients, Item.getItemFromBlock(Blocks.yellow_flower));
		boolean hasSunflower = hasItemMeta(ingredients, Item.getItemFromBlock(Blocks.double_plant), 0);
		boolean hasPoppy = hasAnyItem(ingredients, Item.getItemFromBlock(Blocks.red_flower));
		boolean hasSpruce = hasItemMeta(ingredients, Item.getItemFromBlock(Blocks.sapling), 1);
		boolean hasFern = hasItemMeta(ingredients, Item.getItemFromBlock(Blocks.tallgrass), 2);
		boolean hasPurpleDye = hasItemMeta(ingredients, Items.dye, 5);
		FluidType estradiolFluid = getHbmFluidSafe("ESTRADIOL");
		boolean hasEstradiol = (estradiolFluid != null && baseFluid == estradiolFluid)
				|| hasAnyItem(ingredients, ModItems.pill_red);

		Item flowerItem = ModBlocks.plant_flower != null ? Item.getItemFromBlock(ModBlocks.plant_flower) : null;
		Item tallItem = ModBlocks.plant_tall != null ? Item.getItemFromBlock(ModBlocks.plant_tall) : null;
		Item mushItem = ModBlocks.mush != null ? Item.getItemFromBlock(ModBlocks.mush) : null;
		boolean hasWeed = hasItemMeta(ingredients, flowerItem, EnumFlowerType.WEED.ordinal())
				|| hasItemMeta(ingredients, tallItem, EnumTallFlower.WEED.ordinal());
		boolean hasTobacco = hasItemMeta(ingredients, flowerItem, EnumFlowerType.TOBACCO.ordinal())
				|| hasItemMeta(ingredients, ModItems.plant_item, EnumPlantType.TOBACCO.ordinal())
				|| hasAnyItem(ingredients, ModItems.cigarette);
		boolean hasFoxglove = hasItemMeta(ingredients, flowerItem, EnumFlowerType.FOXGLOVE.ordinal());
		boolean hasMustardWillow = hasItemMeta(ingredients, ModItems.plant_item, EnumPlantType.MUSTARDWILLOW.ordinal())
				|| hasItemMeta(ingredients, flowerItem, EnumFlowerType.CD0.ordinal())
				|| hasItemMeta(ingredients, flowerItem, EnumFlowerType.CD1.ordinal())
				|| hasItemMeta(ingredients, tallItem, EnumTallFlower.CD2.ordinal())
				|| hasItemMeta(ingredients, tallItem, EnumTallFlower.CD3.ordinal())
				|| hasItemMeta(ingredients, tallItem, EnumTallFlower.CD4.ordinal());
		boolean hasGlowMush = hasAnyItem(ingredients, mushItem);
		boolean hasLemon = hasAnyItem(ingredients, ModItems.lemon);
		boolean hasStoneVessel = out.agingMode == BrewData.AGING_STONE;
		boolean hasLeadVessel = out.agingMode == BrewData.AGING_LEAD;

		if(hasCocoa && hasSweet) {
			addBonus(out, 6.0F, "丝绒奶巧");
		}
		if(hasIce && out.abv >= 25.0F) {
			addBonus(out, 5.0F, "冰火交融");
			out.spicy = Math.max(0, out.spicy - 10);
		}
		if(hasSalt && hasFruit) {
			addBonus(out, 5.0F, "海盐果韵");
		}
		if(hasCoffee && out.abv >= 20.0F) {
			addBonus(out, 6.0F, "爱尔兰咖香");
		}
		if(hasTobacco && hasOakOrCharcoal) {
			addBonus(out, 6.0F, "重泥煤烟熏");
		}
		if(hasWeed && hasSweet) {
			addBonus(out, 6.0F, "草本飞云");
		}
		if(hasMustardWillow && (hasLeadVessel || hasAnyItem(ingredients, ModItems.radaway, ModItems.radx))) {
			addBonus(out, 7.0F, "镉铅净滤");
			out.cleanseRad += 25.0F;
		}
		if(hasLemon && out.agingMode == BrewData.AGING_CRYO) {
			addBonus(out, 6.0F, "冰柠冷萃");
		}
		if(hasFoxglove && hasStoneVessel) {
			addBonus(out, 7.0F, "古法草药瓮");
		}
		if(hasAnyItem(ingredients, ModItems.meltdown_tool) && hasNuclearFuel(ingredients)) {
			addBonus(out, 8.0F, "堆芯正空泡");
			out.cherenkovGlow = true;
			out.igniteBurp = true;
			out.residualRad = Math.max(out.residualRad, 3.6F);
			if(out.specialTrait == BrewData.TRAIT_NONE) {
				out.specialTrait = BrewData.TRAIT_RAD_PULSE;
			}
		}

		// ---- 2. 10 款隐藏传奇秘酿（满足条件即升格为传说名酒！）----

		// 传奇 1：切尔诺贝利之泪（重水/异星精华基底 + 钴/铀料 + 伽马速陈 + 核子特调）
		if((baseFluid == Fluids.HEAVYWATER || baseFluid == Fluids.HEAVYWATER_HOT || isXenEssence)
				&& hasAnyItem(ingredients, ModItems.powder_cobalt, ModItems.powder_uranium, ModItems.powder_plutonium)
				&& (out.agingMode == BrewData.AGING_GAMMA || out.agingMode == BrewData.AGING_OVERDOSE)
				&& out.routeId == BrewData.ROUTE_NUCLEAR) {
			applyLegend(out, "切尔诺贝利之泪", 0x2CE6FF, 0x38F2FF, 18.0F, tierFloor, true, false, "冰蓝绝唱", "电离悲歌");
			out.cleanseRad = Math.max(out.cleanseRad, 35.0F);
			addScaledEffect(out, Potion.nightVision.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 1, tierDurMult, tierAmpPenalty);
			if(HbmPotion.radx != null) addScaledEffect(out, HbmPotion.radx.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 2：量子香槟（核子精馏液/核子糖浆/乙醇/水 + 量子/星耀核子可乐 + 糖/萤石）
		if((isNukaAny || isBasicLiquid)
				&& hasAnyItem(ingredients, ModItems.bottle_quantum, ModItems.bottle_sparkle)
				&& (hasSweet || hasAnyItem(ingredients, Items.glowstone_dust))) {
			applyLegend(out, "量子香槟", 0x33EBFF, 0x66F5FF, 18.0F, tierFloor, true, false, "星耀气泡", "量子微醺");
			out.xpBonus = Math.max(out.xpBonus, 45);
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.digSpeed.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 3：野火生命之水（野火基底或野火碎片 + 烈焰粉 + 高温精馏）
		if((baseFluid == Fluids.BALEFIRE || hasAnyItem(ingredients, ModItems.egg_balefire_shard))
				&& hasAnyItem(ingredients, Items.blaze_powder, Items.magma_cream)
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyLegend(out, "野火生命之水", 0x6CFF38, 0x99FF55, 20.0F, tierFloor, true, true, "绿焰生命水", "96度烈魂");
			out.abv = Math.max(out.abv, 96.0F);
			addScaledEffect(out, Potion.fireResistance.id, 20 * 300, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 2, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 4：曼巴特调 · 24号（任意基底 + 耐摔合金锭/粒 + 咖啡或核子可乐）
		if(hasAnyItem(ingredients, com.makentmgreatagain.init.ModItems.ingot_helicopter, com.makentmgreatagain.init.ModItems.nugget_helicopter)
				&& (hasCoffee || hasAnyItem(ingredients, ModItems.bottle_nuka, ModItems.bottle_quantum))) {
			applyLegend(out, "曼巴特调 · 24号", 0x8D38FF, 0xFFD24D, 22.0F, tierFloor, true, false, "紫金荣光", "曼巴精神");
			out.xpBonus = Math.max(out.xpBonus, 24);
			addScaledEffect(out, Potion.jump.id, 20 * 240, 2, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 180, 1, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 5：波尔多百年红酒（果香原液/果酒原醪/水/乙醇 + 苹果/金苹果 + 橡木自然深陈 + 低温精酿）
		if((isFruitAny || isBasicLiquid)
				&& hasAnyItem(ingredients, Items.apple, Items.golden_apple)
				&& hasOakOrCharcoal && out.agingMode == BrewData.AGING_NATURAL
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyLegend(out, "波尔多传世红酒", 0x7A1128, 0xFFD24D, 18.0F, tierFloor, false, false, "红宝石挂杯", "庄园橡木");
			out.residualRad = 0.0F;
			addScaledEffect(out, Potion.regeneration.id, 20 * 120, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 1：茅台系列（谷物酒心/麦芽汁/乙醇/水 + 小麦 + 黏土球/红砖 + 高温蒸馏；谷物酒心+石瓮大幅压低假酒率、易出飞天茅台）
		if((isMaltAny || isBasicLiquid)
				&& hasWheat && hasClayOrBrick
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyMaotaiTierOrCounterfeit(baseFluid, out, hasStoneVessel, hasAroma, rand, scorched, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 2：五粮液（谷物酒心/麦芽汁/水/乙醇 + 小麦 + 土豆/烤土豆 + 高温蒸馏）
		if((isMaltAny || isBasicLiquid)
				&& hasWheat && hasPotato && !hasClayOrBrick
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "五粮液", 0xF2EFE4, 0xFFD24D, 16.0F, tierFloor, 52.0F, "浓香典范", "五谷谐调");
			out.residualRad = 0.0F;
			addScaledEffect(out, Potion.damageBoost.id, 20 * 210, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.digSpeed.id, 20 * 210, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 6：高地单麦威士忌（谷物酒心/麦芽汁 + 小麦/面包，或普通水/乙醇 + 面包 + 橡木/木炭 + 高温精馏）
		boolean hasBreadOnly = hasAnyItem(ingredients, Items.bread, ModTarkovFood.get("bread_baguette"));
		if(((isMaltAny && (hasWheat || hasBreadOnly)) || (isBasicLiquid && hasBreadOnly))
				&& hasOakOrCharcoal && out.routeId == BrewData.ROUTE_DISTILL) {
			applyLegend(out, "高地单麦威士忌", 0xC97622, 0xE6B84C, 17.0F, tierFloor, false, false, "泥煤烟熏", "单桶麦芽");
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 7：废土战地圣水（抗辐宁 + 金苹果/幽灵泪 + 药理萃取）
		if(hasAnyItem(ingredients, ModItems.radaway)
				&& hasAnyItem(ingredients, Items.golden_apple, Items.ghast_tear)
				&& out.routeId == BrewData.ROUTE_PHARMA) {
			applyLegend(out, "废土战地圣水", 0xFFB84D, 0xFFE680, 18.0F, tierFloor, false, false, "战地灵药", "清辐回春");
			out.cleanseRad = Math.max(out.cleanseRad, 150.0F);
			out.residualRad = 0.0F;
			addScaledEffect(out, Potion.regeneration.id, 20 * 150, 1, tierDurMult, tierAmpPenalty);
			if(HbmPotion.radx != null) addScaledEffect(out, HbmPotion.radx.id, 20 * 300, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 8：异星暮光甘露（异星精华液/异星发酵液/水/乙醇 + X晶体）
		if((isXenAny || isBasicLiquid)
				&& hasAnyItem(ingredients, com.makentmgreatagain.init.ModItems.crystal_xen, com.makentmgreatagain.init.ModItems.crystal_xen_unstable)) {
			applyLegend(out, "异星暮光甘露", 0x7A5CFF, 0xC77DFF, 20.0F, tierFloor, true, false, "异界极光", "星尘回甘");
			out.xpBonus = Math.max(out.xpBonus, 120);
			addScaledEffect(out, Potion.nightVision.id, 20 * 300, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.digSpeed.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.jump.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 9：诺文斯克月光私酒（谷物酒心/乙醇/水 + 土豆 + 糖/方糖 + 木炭 + 高温精馏）
		if((isGrainSpirit || isBasicLiquid)
				&& hasAnyItem(ingredients, Items.potato, Items.baked_potato)
				&& hasSweet && hasOakOrCharcoal
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyLegend(out, "诺文斯克月光私酒", 0xE6F4FA, 0xB8E2F2, 16.0F, tierFloor, false, true, "六次精馏", "藏身处私酿");
			out.abv = 79.0F;
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 10（经典可查）：古法百草陶瓮酒（毛地黄/草药膏 + 石桶/黑曜石窖藏 + 药理萃取）
		if((hasFoxglove || hasAnyItem(ingredients, ModItems.pill_herbal))
				&& hasStoneVessel
				&& out.routeId == BrewData.ROUTE_PHARMA) {
			applyLegend(out, "古法百草陶瓮酒", 0x5FB86A, 0xD4B56A, 17.0F, tierFloor, false, false, "石瓮百草", "强心回春");
			out.residualRad = 0.0F;
			out.cleanseRad = Math.max(out.cleanseRad, 60.0F);
			addScaledEffect(out, Potion.regeneration.id, 20 * 210, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 11（经典可查）：镉柳净辐青酿（富镉芥子柳 + 铅盾桶或抗辐宁）
		if(hasMustardWillow && (hasLeadVessel || hasAnyItem(ingredients, ModItems.radaway, ModItems.radx))) {
			applyLegend(out, "镉柳净辐青酿", 0x3AC29E, 0x80F2D4, 17.0F, tierFloor, false, false, "富镉柳韵", "铅盾清辐");
			out.residualRad = 0.0F;
			out.cleanseRad = Math.max(out.cleanseRad, 120.0F);
			if(HbmPotion.radx != null) addScaledEffect(out, HbmPotion.radx.id, 20 * 360, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 12（隐藏彩蛋）：翡翠飞叶苦艾酒（大麻 + 石桶/冰窖 + 药理萃取）
		if(hasWeed
				&& (hasStoneVessel || out.agingMode == BrewData.AGING_CRYO)
				&& out.routeId == BrewData.ROUTE_PHARMA) {
			applyLegend(out, "翡翠飞叶苦艾酒", 0x38D96C, 0xA8FF78, 20.0F, tierFloor, true, false, "绿精灵", "飘逸隐踪");
			out.abv = Math.max(out.abv, 68.0F);
			addScaledEffect(out, Potion.invisibility.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.nightVision.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.jump.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 13（隐藏彩蛋）：废土烟枪重泥煤（烟草/烟叶/香烟 + 发光真菌 + 木桶陈酿 + 高温精馏）
		if(hasTobacco && hasGlowMush && hasOakOrCharcoal && out.routeId == BrewData.ROUTE_DISTILL) {
			applyLegend(out, "废土烟枪重泥煤", 0x8F5A24, 0x62FF7A, 19.0F, tierFloor, true, true, "焦烟核菌", "老兵烈魂");
			out.abv = Math.max(out.abv, 64.0F);
			addScaledEffect(out, Potion.damageBoost.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.nightVision.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 传奇 / 专属特调：「快速衰变」（超重核废混液 / 衰变μ子气 任一或多种 + Tx-388/镅-241/镭-226/枯竭铅靶丸/快子胶囊 任一或多种）
		if(isRapidDecayCombo(baseFluid, ingredients)) {
			out.autoName = "快速衰变";
			out.color = 0x39FF4A;
			out.sealColor = 0x26E645;
			out.cherenkovGlow = true;
			out.igniteBurp = false;
			out.abv = 38.8F;
			out.score = Math.max(tierFloor, Math.min(100.0F, Math.round((out.score + 18.0F) * 10.0F) / 10.0F));
			out.antiDizzy = true;
			out.instantHeal = 0.0F;
			out.restoreFood = 0;
			out.cureDebuffs = false;
			out.specialTrait = BrewData.TRAIT_NONE;
			out.residualRad = 200.0F;
			out.cleanseRad = 0.0F;
			out.hazRadiation = 0.0F;
			out.hazHot = 0.0F;
			out.sweet = 10;
			out.sour = 34;
			out.bitter = 42;
			out.spicy = 58;
			out.flavorTags.clear();
			out.flavorTags.add("★ 传说秘酿");
			out.flavorTags.add("荧光绿衰变");
			out.flavorTags.add("乌鸦封标");
			out.effects.clear();
			out.effects.add(new BrewEffect(Potion.moveSpeed.id, 20 * 60 * 30, 2)); // 速度 III · 30 分钟
			out.effects.add(new BrewEffect(Potion.digSpeed.id, 20 * 60 * 30, 5));  // 急迫 VI · 30 分钟
			return;
		}

		// 传奇 14（隐藏彩蛋）：切伦科夫临界鸡尾酒（任意基底 + 辐照过载变异 + 核子特调）
		if(out.agingMode == BrewData.AGING_OVERDOSE && out.routeId == BrewData.ROUTE_NUCLEAR) {
			applyLegend(out, "切伦科夫临界鸡尾酒", 0x1CC8FF, 0x5CF2FF, 16.0F, tierFloor, true, true, "临界蓝闪", "狂暴超频");
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 2, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 180, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 180, 1, tierDurMult, tierAmpPenalty);
			return;
		}

		// ---- 3. 国内外经典名酒（与上述 14 款废土传奇及彼此均互不冲突，全部支持直酿/原醪/精馏三阶梯）----

		// 名酒 3：汾酒（谷物酒心/麦芽汁/水/乙醇 + 小麦 + 蒲公英 + 铜釜蒸馏 + 高温蒸馏）
		if((isMaltAny || isBasicLiquid)
				&& hasWheat && hasDandelion
				&& out.agingMode == BrewData.AGING_COPPER
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "汾酒", 0xEDF5F7, 0x78D4E6, 15.0F, tierFloor, 48.0F, "清香纯正", "一清到底");
			out.antiDizzy = true;
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 210, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.nightVision.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 4：绍兴女儿红（谷物酒心/麦芽汁/水/乙醇 + 小麦 + 黏土球/红砖 + 石瓮窖藏 + 低温发酵）
		if((isMaltAny || isBasicLiquid)
				&& hasWheat && hasClayOrBrick && hasStoneVessel
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyFamous(out, "绍兴女儿红", 0xB86A24, 0xD93B3B, 16.0F, tierFloor, 16.0F, "坛藏黄酒", "温润醇厚");
			out.restoreFood = Math.max(out.restoreFood, 5);
			out.cleanseRad = Math.max(out.cleanseRad, 25.0F);
			out.residualRad = 0.0F;
			addScaledEffect(out, Potion.regeneration.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 5：桂花陈酒（果香原液/果酒原醪/水/乙醇 + 蒲公英/向日葵 + 糖 + 低温发酵）
		if((isFruitAny || isBasicLiquid)
				&& (hasDandelion || hasSunflower) && hasSugarSweet
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyFamous(out, "桂花陈酒", 0xE8B938, 0xFFE066, 15.0F, tierFloor, 18.0F, "金桂幽香", "清甜绵柔");
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.jump.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.regeneration.id, 20 * 120, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 6：草原奶酒（谷物酒心/水/乙醇 + 牛奶桶 + 糖 + 高温蒸馏）
		if((isGrainSpirit || isBasicLiquid)
				&& hasMilk && hasSugarSweet
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "草原奶酒", 0xF4EFE2, 0x8FD4E8, 15.0F, tierFloor, 38.0F, "奶香凛冽", "草原豪情");
			out.cureDebuffs = true;
			addScaledEffect(out, Potion.resistance.id, 20 * 210, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.fireResistance.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 7：日本清酒（谷物酒心/麦芽汁/水/乙醇 + 小麦 + 雪球或冰窖冷萃 + 低温发酵）
		if((isMaltAny || isBasicLiquid)
				&& hasWheat && hasIce
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyFamous(out, "日本清酒", 0xEFF3F5, 0xC8E4F0, 15.0F, tierFloor, 16.0F, "淡丽辛口", "冰泉米酿");
			out.antiDizzy = true;
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.digSpeed.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 8：梅酒（果香原液/果酒原醪/水/乙醇 + 苹果 + 糖 + 低温发酵，不含橡木）
		if((isFruitAny || isBasicLiquid)
				&& hasAnyItem(ingredients, Items.apple) && hasSugarSweet && !hasOakOrCharcoal
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyFamous(out, "梅酒", 0xD99A32, 0xF0C05A, 15.0F, tierFloor, 14.0F, "青梅酸甜", "果韵清雅");
			out.restoreFood = Math.max(out.restoreFood, 4);
			addScaledEffect(out, Potion.regeneration.id, 20 * 150, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 150, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 9：真露烧酒（谷物酒心/水/乙醇 + 土豆 + 木炭 + 低温发酵）
		if((isGrainSpirit || isBasicLiquid)
				&& hasPotato && hasCharcoal
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyFamous(out, "真露烧酒", 0xE8F6FA, 0x4CC98A, 14.0F, tierFloor, 20.0F, "竹炭净滤", "清爽易饮");
			out.antiDizzy = true;
			out.cleanseRad = Math.max(out.cleanseRad, 20.0F);
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 10：俄罗斯伏特加（谷物酒心/乙醇/水 + 土豆 + 雪球或冰窖冷萃 + 高温蒸馏）
		if((isGrainSpirit || isBasicLiquid)
				&& hasPotato && hasIce
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "俄罗斯伏特加", 0xE2F2FA, 0x8CD4F5, 16.0F, tierFloor, 40.0F, "极寒冽净", "战斗民族");
			out.cleanseRad = Math.max(out.cleanseRad, 30.0F);
			addScaledEffect(out, Potion.resistance.id, 20 * 180, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 11：干邑白兰地（果香原液/果酒原醪/水/乙醇 + 苹果/金苹果 + 橡木桶或铜釜 + 高温蒸馏）
		if((isFruitAny || isBasicLiquid)
				&& hasAnyItem(ingredients, Items.apple, Items.golden_apple)
				&& (out.agingMode == BrewData.AGING_NATURAL || out.agingMode == BrewData.AGING_COPPER || hasOakOrCharcoal)
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "干邑白兰地", 0xA8531E, 0xE6B84C, 17.0F, tierFloor, 42.0F, "生命之水", "橡木果香");
			out.residualRad = 0.0F;
			addScaledEffect(out, Potion.regeneration.id, 20 * 150, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 12：伦敦干金酒（谷物酒心/乙醇/水 + 云杉树苗 + 高温蒸馏）
		if((isGrainSpirit || isBasicLiquid)
				&& hasSpruce
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "伦敦干金酒", 0xE3F2EC, 0x78C8A8, 15.0F, tierFloor, 45.0F, "杜松清香", "干冽通透");
			out.antiDizzy = true;
			addScaledEffect(out, Potion.nightVision.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 210, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 13：野格利口酒（异星精华/谷物酒心/麦芽汁/乙醇/水 + 蕨或虞美人 + 糖 + 药理萃取）
		if((isXenEssence || isMaltAny || isBasicLiquid)
				&& (hasFern || hasPoppy) && hasSugarSweet
				&& out.routeId == BrewData.ROUTE_PHARMA) {
			applyFamous(out, "野格利口酒", 0x3E2314, 0xE87A24, 16.0F, tierFloor, 35.0F, "56味草本", "冰饮绝配");
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 210, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.regeneration.id, 20 * 120, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 14：百利甜酒（核子精馏液/谷物酒心/麦芽汁/乙醇/水 + 牛奶桶 + 可可豆/阿廖卡 + 低温发酵）
		if((isNukaDist || isMaltAny || isBasicLiquid)
				&& hasMilk && hasCocoa
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyFamous(out, "百利甜酒", 0xC7A27A, 0xE8C89E, 15.0F, tierFloor, 17.0F, "丝绒奶香", "可可甜润");
			out.restoreFood = Math.max(out.restoreFood, 4);
			out.cureDebuffs = true;
			addScaledEffect(out, Potion.regeneration.id, 20 * 150, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 15：慕尼黑黑啤（谷物酒心/麦芽汁/水/乙醇 + 小麦 + 可可豆/阿廖卡 + 低温发酵）
		if((isMaltAny || isBasicLiquid)
				&& hasWheat && hasCocoa
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyFamous(out, "慕尼黑黑啤", 0x4A2A16, 0xD49B38, 15.0F, tierFloor, 6.0F, "焦香麦芽", "绵密黑泡");
			out.restoreFood = Math.max(out.restoreFood, 6);
			addScaledEffect(out, Potion.digSpeed.id, 20 * 210, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 16：龙舌兰酒（谷物酒心/水/乙醇 + 仙人掌 + 高温蒸馏）
		if((isGrainSpirit || isBasicLiquid)
				&& hasCactus
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "龙舌兰酒", 0xE3C45B, 0xF2B830, 15.0F, tierFloor, 40.0F, "荒漠烈焰", "盐柠绝配");
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 150, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.fireResistance.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 17：黑朗姆酒（核子精馏液/核子糖浆/水/乙醇 + 甘蔗 + 糖 + 高温蒸馏）
		if((isNukaAny || isBasicLiquid)
				&& hasReeds && hasSugarSweet
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "黑朗姆酒", 0x6E3514, 0xD9963B, 15.0F, tierFloor, 43.0F, "加勒比焦糖", "航海烈魂");
			addScaledEffect(out, Potion.waterBreathing.id, 20 * 300, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 18：波本威士忌（核子精馏液/乙醇/水 + 小麦 + 橡木/木炭 + 高温蒸馏）
		if((isNukaDist || isBasicLiquid)
				&& hasWheat && hasOakOrCharcoal && !hasClayOrBrick
				&& out.routeId == BrewData.ROUTE_DISTILL) {
			applyFamous(out, "波本威士忌", 0xBA661E, 0xE09C3B, 16.0F, tierFloor, 45.0F, "焦炭橡木", "美式醇烈");
			addScaledEffect(out, Potion.damageBoost.id, 20 * 150, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.fireResistance.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			return;
		}

		// 名酒 19：扎啤（雌二醇溶液/红色药丸 + 糖类物质 + 紫色染料 + 低温发酵）
		if(hasEstradiol && hasSugarSweet && hasPurpleDye
				&& out.routeId == BrewData.ROUTE_CRAFT) {
			applyFamous(out, "扎啤", 0x6E2C9E, 0xD4B65E, 16.0F, tierFloor, 5.5F, "紫韵扎啤", "绵密冰泡");
			out.restoreFood = Math.max(out.restoreFood, 5);
			out.antiDizzy = true;
			out.residualRad = 0.0F;
			Potion astolfization = getHbmPotionSafe("astolfization");
			if(astolfization != null) {
				for(int i = out.effects.size() - 1; i >= 0; i--) {
					if(out.effects.get(i).potionId == astolfization.id) {
						out.effects.remove(i);
					}
				}
			}
			addScaledEffect(out, Potion.moveSpeed.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.jump.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.regeneration.id, 20 * 120, 0, tierDurMult, tierAmpPenalty);
			Potion estradiol = getHbmPotionSafe("estradiol");
			if(estradiol != null) {
				addScaledEffect(out, estradiol.id, 20 * 300, 0, tierDurMult, tierAmpPenalty);
			}
			return;
		}

		// 名酒 20 / 彩蛋：「9号套餐」Big Smoke（热原油 + 糖 + 熟鸡肉/鸡块/炸鸡罐头至少 2 种，酒桶可全放 4 种）
		if(isBigSmokeCombo(baseFluid, ingredients)) {
			out.autoName = "9号套餐";
			out.color = 0x2C150A;
			out.sealColor = 0x1E8C2E;
			out.cherenkovGlow = false;
			out.igniteBurp = false;
			out.abv = 9.0F;
			out.score = Math.max(tierFloor, Math.min(100.0F, Math.round((out.score + 16.0F) * 10.0F) / 10.0F));
			out.antiDizzy = true;
			out.residualRad = 0.0F;
			out.hazHot = 0.0F;
			out.sweet = 78;
			out.sour = 8;
			out.bitter = 6;
			out.spicy = 12;
			out.flavorTags.clear();
			out.flavorTags.add("Big Smoke");
			out.flavorTags.add("两份九号");
			out.flavorTags.add("可乐炸鸡");
			out.effects.clear();
			out.effects.add(new BrewEffect(Potion.field_76443_y.id, 20 * 1800, 0));
			out.effects.add(new BrewEffect(Potion.moveSlowdown.id, 20 * 60, 0));
			out.effects.add(new BrewEffect(Potion.weakness.id, 20 * 60, 0));
			return;
		}

		// 名酒 21 / 彩蛋：「铀子厨特调」（洗矿废水/采矿废液 + 铀坯料 + 电离粒子 + 铁剑）
		if(isYuzusoftCombo(baseFluid, ingredients)) {
			out.autoName = "铀子厨特调";
			out.color = 0x8CE88C;
			out.sealColor = 0x5AD268;
			out.cherenkovGlow = false;
			out.igniteBurp = false;
			out.abv = 18.0F;
			out.score = Math.max(tierFloor, Math.min(100.0F, Math.round((out.score + 16.0F) * 10.0F) / 10.0F));
			out.residualRad = 0.721F;
			out.cleanseRad = 0.0F;
			out.flavorTags.clear();
			out.flavorTags.add("柚子厨");
			out.flavorTags.add("Ciallo～");
			out.flavorTags.add("0.721 rad");
			out.effects.clear();
			out.effects.add(new BrewEffect(Potion.moveSpeed.id, 20 * 180, 1));
			out.effects.add(new BrewEffect(Potion.weakness.id, 20 * 180, 0));
			out.effects.add(new BrewEffect(Potion.digSlowdown.id, 20 * 180, 0));
			return;
		}

		// 常规/工业特酿：「无水乙醇」（仅使用乙醇基底，允许添加固体物品，但混入其他流体时不可制作）
		if(!hasOtherFluids && isAnhydrousEthanolCombo(baseFluid, ingredients)) {
			out.autoName = "无水乙醇";
			out.abv = 99.5F;
			out.igniteBurp = true;
			out.color = 0xE6F7FF;
			out.score = Math.max(tierFloor, Math.min(100.0F, Math.round((out.score + 12.0F) * 10.0F) / 10.0F));
			out.sealColor = BrewData.computeSealColor(out.score, out.cherenkovGlow);
			if(out.flavorTags.size() >= 4) out.flavorTags.remove(out.flavorTags.size() - 1);
			if(!out.flavorTags.contains("99.5°纯醇")) out.flavorTags.add(0, "99.5°纯醇");
			if(out.flavorTags.size() < 4 && !out.flavorTags.contains("高纯脱水")) out.flavorTags.add("高纯脱水");
		}
	}

	/** 判断是否满足「无水乙醇」条件：基底必须为乙醇，允许固体配料，但禁止任何其他流体容器或成品酒复酿混入。 */
	public static boolean isAnhydrousEthanolCombo(FluidType baseFluid, ItemStack[] ingredients) {
		if(baseFluid != Fluids.ETHANOL) return false;
		if(ingredients == null) return true;
		for(int i = 0; i < ingredients.length; i++) {
			ItemStack st = ingredients[i];
			if(st == null || st.getItem() == null) continue;
			Item it = st.getItem();
			if(it == Items.water_bucket || it == Items.milk_bucket || it == Items.lava_bucket) {
				return false;
			}
			if(com.makentmgreatagain.items.ItemIndustrialBottle.isFilled(st)) {
				return false;
			}
			if(it instanceof IFluidContainerItem) {
				FluidStack fs = ((IFluidContainerItem) it).getFluid(st);
				if(fs != null && fs.amount > 0) return false;
			}
			FluidStack regFs = FluidContainerRegistry.getFluidForFilledItem(st);
			if(regFs != null && regFs.amount > 0) {
				return false;
			}
		}
		return true;
	}

	/** 判断流体是否属于「快速衰变」配方允许的核废/衰变流体（超重核废混液、衰变μ子气）。 */
	public static boolean isRapidDecayFluid(FluidType fluid) {
		return isFluid(fluid, ModFluids.TRANSURANIC_WASTE_MIX)
				|| isFluid(fluid, ModFluids.DECAY_MUON_VAPOR);
	}

	/** 判断单个固体原料是否属于「快速衰变」配方允许的 5 种物品之一。 */
	public static boolean isRapidDecayItem(ItemStack st) {
		if(st == null || st.getItem() == null) return false;
		Item it = st.getItem();
		if(it == com.makentmgreatagain.init.ModItems.pellet_tc388
				|| it == ModItems.pellet_rtg_americium
				|| it == ModItems.pellet_rtg_radium
				|| it == com.makentmgreatagain.init.ModItems.tachyon_capsule) {
			return true;
		}
		return it == ModItems.pellet_rtg_depleted
				&& st.getItemDamage() == com.hbm.items.machine.ItemRTGPelletDepleted.DepletedRTGMaterial.LEAD.ordinal();
	}

	/** 判断是否满足「快速衰变」配方（超重核废混液/衰变μ子气 任意一种或多种 + 指定靶丸/快子胶囊 任意一种或多种）。 */
	public static boolean isRapidDecayCombo(FluidType baseFluid, ItemStack[] ingredients) {
		if(!isRapidDecayFluid(baseFluid) || ingredients == null) {
			return false;
		}
		for(int i = 0; i < ingredients.length; i++) {
			if(isRapidDecayItem(ingredients[i])) {
				return true;
			}
		}
		return false;
	}

	/** 判断是否满足「铀子厨特调」配方（洗矿废水/采矿废液 + 铀坯料 + 电离粒子 + 铁剑）。 */
	public static boolean isYuzusoftCombo(FluidType baseFluid, ItemStack[] ingredients) {
		if(baseFluid == null || baseFluid != Fluids.SLOP) {
			return false;
		}
		return hasAnyItem(ingredients, ModItems.billet_uranium)
				&& hasAnyItem(ingredients, ModItems.pellet_charged)
				&& hasAnyItem(ingredients, Items.iron_sword);
	}

	/** 判断是否满足「9号套餐」Big Smoke 配方（热原油 + 糖 + 熟鸡肉/鸡块/炸鸡罐头至少 2 种）。 */
	public static boolean isBigSmokeCombo(FluidType baseFluid, ItemStack[] ingredients) {
		if(baseFluid == null || (baseFluid != Fluids.HOTOIL && baseFluid != Fluids.HOTOIL_DS)) {
			return false;
		}
		boolean hasSugar = hasAnyItem(ingredients, Items.sugar, ModTarkovFood.get("pack_sugar"), ModItems.cotton_candy);
		if(!hasSugar) return false;
		int chickenKinds = 0;
		if(hasAnyItem(ingredients, Items.cooked_chicken)) chickenKinds++;
		if(hasAnyItem(ingredients, ModItems.nugget)) chickenKinds++;
		if(hasItemMeta(ingredients, ModItems.canned_conserve, ItemConserve.EnumFoodType.FRIED.ordinal())) chickenKinds++;
		return chickenKinds >= 2;
	}

	private static final String[] MAOTAI_FAKE_NAMES = new String[] {
			"飞大茅台",
			"茅台内供特供酒",
			"茅台镇散装假酒",
			"勾兑酱香酒精水"
	};

	/**
	 * 茅台品质分级与假酒判定：
	 * <ul>
	 *   <li>使用精馏塔产出的「谷物酒心」+ 石瓮窖藏时假酒率压低至 4%~10%，高分稳定冲出「飞天茅台」；</li>
	 *   <li>使用麦芽汁或普通水/乙醇亦可酿出，但假酒率更高、均分偏低（仍保留概率出高品阶）。</li>
	 * </ul>
	 */
	private static void applyMaotaiTierOrCounterfeit(FluidType baseFluid, BrewData out,
			boolean hasStoneVessel, boolean hasAroma, Random rand, boolean scorched,
			float tierDurMult, int tierAmpPenalty) {
		boolean isSpirit = isFluid(baseFluid, ModFluids.GRAIN_SPIRIT);
		boolean isMalt = isSpirit || isFluid(baseFluid, ModFluids.MALT_WORT);

		// 1) 假酒概率检定（仅真实灌瓶时触发；GUI 预览 rand==null 稳定展示预期正品档位）
		if(rand != null) {
			float fakeChance;
			if(isSpirit && hasStoneVessel && !scorched && out.score >= 82.0F) {
				fakeChance = hasAroma ? 0.03F : 0.06F;
			} else if(isMalt && hasStoneVessel && !scorched && out.score >= 85.0F) {
				fakeChance = hasAroma ? 0.08F : 0.14F;
			} else if(isMalt && hasStoneVessel && !scorched && out.score >= 70.0F) {
				fakeChance = 0.28F;
			} else {
				fakeChance = 0.56F;
				if(!isMalt) fakeChance += (baseFluid == Fluids.WATER ? 0.16F : 0.08F);
				if(!hasStoneVessel) fakeChance += 0.10F;
				if(scorched) fakeChance += 0.14F;
				if(hasAroma) fakeChance -= 0.10F;
				if(fakeChance > 0.82F) fakeChance = 0.82F;
				if(fakeChance < 0.04F) fakeChance = 0.04F;
			}
			if(rand.nextFloat() < fakeChance) {
				String fakeName = MAOTAI_FAKE_NAMES[rand.nextInt(MAOTAI_FAKE_NAMES.length)];
				out.autoName = fakeName;
				out.color = 0xDFDEC6;
				out.sealColor = 0x9E8E72;
				out.cherenkovGlow = false;
				out.igniteBurp = false;
				out.abv = 52.0F;
				out.score = Math.round((26.0F + rand.nextFloat() * 19.0F) * 10.0F) / 10.0F;
				out.antiDizzy = false;
				out.flavorTags.clear();
				out.flavorTags.add("高仿假酒");
				out.flavorTags.add("酒精勾兑");
				out.flavorTags.add("入口辣喉");
				out.effects.clear();
				out.effects.add(new BrewEffect(Potion.confusion.id, 20 * 8, 0));
				out.effects.add(new BrewEffect(Potion.moveSlowdown.id, 20 * 10, 0));
				return;
			}
		}

		// 2) 正品茅台：按原料阶梯与石瓮工艺划分 4 个品质档位
		float craftBonus = (isSpirit ? 7.0F : (isMalt ? 4.0F : 0.0F)) + (hasStoneVessel ? 5.0F : 0.0F);
		float floor = isSpirit ? 72.0F : (isMalt ? 62.0F : 48.0F);
		float finalScore = Math.max(floor, Math.min(100.0F, Math.round((out.score + craftBonus) * 10.0F) / 10.0F));
		out.score = finalScore;
		out.cherenkovGlow = false;
		out.residualRad = 0.0F;

		if(finalScore >= 88.0F && hasStoneVessel && (isMalt || hasAroma)) {
			// 顶配：飞天茅台
			out.autoName = "飞天茅台";
			out.color = 0xF7F1DE;
			out.sealColor = 0xFFCC22;
			out.abv = 53.0F;
			out.antiDizzy = true;
			out.flavorTags.clear();
			out.flavorTags.add("★ 传说秘酿");
			out.flavorTags.add("53度酱香");
			out.flavorTags.add("空杯留香");
			addScaledEffect(out, Potion.resistance.id, 20 * 240, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.regeneration.id, 20 * 150, 1, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.damageBoost.id, 20 * 240, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.field_76443_y.id, 80, 0, tierDurMult, tierAmpPenalty);
		} else if(finalScore >= 80.0F && (isMalt || hasStoneVessel)) {
			// 高阶：茅台王子酒
			out.autoName = "茅台王子酒";
			out.color = 0xF0E9D2;
			out.sealColor = 0xE6B84C;
			out.abv = 53.0F;
			out.flavorTags.clear();
			out.flavorTags.add("★ 名酒传承");
			out.flavorTags.add("酱香醇厚");
			out.flavorTags.add("回味悠长");
			addScaledEffect(out, Potion.regeneration.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 210, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.damageBoost.id, 20 * 180, 0, tierDurMult, tierAmpPenalty);
		} else if(finalScore >= 70.0F) {
			// 入门：茅台迎宾酒
			out.autoName = "茅台迎宾酒";
			out.color = 0xEAE3CC;
			out.sealColor = 0xCFA554;
			out.abv = 53.0F;
			out.flavorTags.clear();
			out.flavorTags.add("★ 名酒传承");
			out.flavorTags.add("入门酱香");
			out.flavorTags.add("绵柔顺口");
			addScaledEffect(out, Potion.regeneration.id, 20 * 120, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 150, 0, tierDurMult, tierAmpPenalty);
		} else {
			// 基础镇产：茅台镇老酒
			out.autoName = "茅台镇老酒";
			out.color = 0xE0D9C4;
			out.sealColor = 0xB0925C;
			out.abv = 52.0F;
			out.flavorTags.clear();
			out.flavorTags.add("★ 名酒传承");
			out.flavorTags.add("镇产酱香");
			out.flavorTags.add("微焦粮香");
			addScaledEffect(out, Potion.damageBoost.id, 20 * 120, 0, tierDurMult, tierAmpPenalty);
			addScaledEffect(out, Potion.resistance.id, 20 * 120, 0, tierDurMult, tierAmpPenalty);
		}
	}

	private static void applyFamous(BrewData out, String name, int color, int sealColor,
			float scoreAdd, float minFloor, float targetAbv, String tag1, String tag2) {
		out.autoName = name;
		out.color = color;
		out.cherenkovGlow = false;
		out.abv = targetAbv;
		float scaledAdd = Math.min(7.5F, scoreAdd * 0.38F);
		out.score = Math.max(minFloor, Math.min(100.0F, Math.round((out.score + scaledAdd) * 10.0F) / 10.0F));
		out.sealColor = sealColor;
		out.flavorTags.clear();
		out.flavorTags.add("★ 名酒传承");
		if(tag1 != null) out.flavorTags.add(tag1);
		if(tag2 != null) out.flavorTags.add(tag2);
	}

	private static void addBonus(BrewData out, float scoreAdd, String tag) {
		out.score = Math.min(100.0F, Math.round((out.score + scoreAdd) * 10.0F) / 10.0F);
		if(tag != null && !out.flavorTags.contains(tag)) {
			if(out.flavorTags.size() >= 4) out.flavorTags.remove(out.flavorTags.size() - 1);
			out.flavorTags.add(0, tag);
		}
		out.sealColor = BrewData.computeSealColor(out.score, out.cherenkovGlow);
	}

	private static void applyLegend(BrewData out, String name, int color, int sealColor,
			float scoreAdd, float minFloor, boolean cherenkov, boolean ignite, String tag1, String tag2) {
		out.autoName = name;
		out.color = color;
		out.cherenkovGlow = cherenkov;
		if(ignite) out.igniteBurp = true;
		float scaledAdd = Math.min(7.5F, scoreAdd * 0.38F);
		out.score = Math.max(minFloor, Math.min(100.0F, Math.round((out.score + scaledAdd) * 10.0F) / 10.0F));
		out.sealColor = sealColor;
		out.flavorTags.clear();
		out.flavorTags.add("★ 传说秘酿");
		if(tag1 != null) out.flavorTags.add(tag1);
		if(tag2 != null) out.flavorTags.add(tag2);
	}

	private static void addScaledEffect(BrewData out, int potionId, int dur, int amp,
			float tierDurMult, int tierAmpPenalty) {
		int scaledDur = Math.max(60, Math.min(20 * 720, Math.round(dur * tierDurMult)));
		int scaledAmp = BrewData.isSingleLevelPotion(potionId) ? 0 : Math.max(0, amp - tierAmpPenalty);
		addOrUpgradeEffect(out, potionId, scaledDur, scaledAmp);
	}

	private static void addOrUpgradeEffect(BrewData out, int potionId, int dur, int amp) {
		for(int i = 0; i < out.effects.size(); i++) {
			BrewEffect e = out.effects.get(i);
			if(e.potionId == potionId) {
				out.effects.set(i, new BrewEffect(potionId, Math.max(e.durationTicks, dur), Math.max(e.amplifier, amp)));
				return;
			}
		}
		if(out.effects.size() >= 6) out.effects.remove(out.effects.size() - 1);
		out.effects.add(new BrewEffect(potionId, dur, amp));
	}

	private static boolean isFluid(FluidType actual, ModFluids.FluidDef def) {
		return actual != null && def != null && def.type != null && actual == def.type;
	}

	private static Potion getHbmPotionSafe(String fieldName) {
		try {
			java.lang.reflect.Field f = HbmPotion.class.getField(fieldName);
			Object val = f.get(null);
			return (val instanceof Potion) ? (Potion) val : null;
		} catch(Throwable ignored) {
			return null;
		}
	}

	private static FluidType getHbmFluidSafe(String fieldName) {
		try {
			java.lang.reflect.Field f = Fluids.class.getField(fieldName);
			Object val = f.get(null);
			return (val instanceof FluidType) ? (FluidType) val : null;
		} catch(Throwable ignored) {
			return null;
		}
	}

	private static boolean hasNuclearFuel(ItemStack[] ings) {
		if(ings == null) return false;
		for(int i = 0; i < ings.length; i++) {
			ItemStack st = ings[i];
			if(st != null && st.getItem() != null && BrewRegistry.isNuclearFuelItem(st.getItem())) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasAnyItem(ItemStack[] ings, Item... targets) {
		if(ings == null || targets == null) return false;
		for(int i = 0; i < ings.length; i++) {
			if(ings[i] == null || ings[i].getItem() == null) continue;
			Item it = ings[i].getItem();
			for(int j = 0; j < targets.length; j++) {
				if(targets[j] != null && it == targets[j]) return true;
			}
		}
		return false;
	}

	private static boolean hasItemMeta(ItemStack[] ings, Item target, int meta) {
		if(ings == null || target == null) return false;
		for(int i = 0; i < ings.length; i++) {
			if(ings[i] != null && ings[i].getItem() == target && ings[i].getItemDamage() == meta) return true;
		}
		return false;
	}
}
