package com.makentmgreatagain.compat.nei;

import static codechicken.lib.gui.GuiDraw.drawTexturedModalRect;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.hbm.inventory.FluidStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemFluidIcon;
import com.hbm.lib.RefStrings;
import com.makentmgreatagain.alchemy_sword.AlchemySwordGrowth;
import com.makentmgreatagain.alchemy_sword.AlchemySwordItems;
import com.makentmgreatagain.alchemy_sword.ItemAlchemySword;
import com.makentmgreatagain.alchemy_sword.SwordInfusionData;
import com.makentmgreatagain.alchemy_sword.SwordInfusionEngine;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer;

import codechicken.nei.NEIServerUtils;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 淬炼魔剑工业酿造机 NEI 配方页：
 * <ul>
 *   <li>明确划分为「剑阶段 5+ 流体淬炼」（全部 7 种核心 DamageMode）与「剑阶段 10+ 全配料特调」（配料 + 催陈 + 危险原料无害化说明）；</li>
 *   <li>对着任意 HBM 流体按 U 键时，自动生成实时 5+ 流体淬炼结果预览卡。</li>
 * </ul>
 */
public class SwordInfusionHandler extends TemplateRecipeHandler {

	public static final String KEY = "makentmgreatagain.alchemy_sword_infusion";

	private static final int MACHINE_X = 75;
	private static final int MACHINE_Y = 31;
	private static final int EXTRA_X = 75;
	private static final int EXTRA_Y = 10;

	private static final class InfusionEntry {
		final String headerBadge;
		final String footerSummary;
		final String[] machineTooltip;
		final List<Object> inputGroups;
		final List<ItemStack> catalystOptions;
		final ItemStack outputSword;
		final int requiredStage;

		InfusionEntry(String headerBadge, String footerSummary, String[] machineTooltip,
				List<Object> inputGroups, List<ItemStack> catalystOptions,
				ItemStack outputSword, int requiredStage) {
			this.headerBadge = headerBadge;
			this.footerSummary = footerSummary;
			this.machineTooltip = machineTooltip;
			this.inputGroups = inputGroups;
			this.catalystOptions = catalystOptions;
			this.outputSword = outputSword;
			this.requiredStage = requiredStage;
		}
	}

	public class SwordInfusionCachedRecipe extends TemplateRecipeHandler.CachedRecipe {

		public final InfusionEntry entry;
		public final PositionedStack[] input;
		public final PositionedStack output;
		public final PositionedStack machine;
		public final PositionedStack extra;
		public final boolean hasExtra;

		public SwordInfusionCachedRecipe(InfusionEntry entry) {
			this.entry = entry;

			int[][] inPos = getInputSlotPositions(entry.inputGroups.size());
			this.input = new PositionedStack[entry.inputGroups.size()];
			for(int i = 0; i < entry.inputGroups.size(); i++) {
				this.input[i] = new PositionedStack(entry.inputGroups.get(i), inPos[i][0], inPos[i][1]);
			}

			this.output = new PositionedStack(entry.outputSword, 111, 24);

			if(entry.catalystOptions != null && !entry.catalystOptions.isEmpty()) {
				this.extra = new PositionedStack(entry.catalystOptions, EXTRA_X, EXTRA_Y);
				this.hasExtra = true;
			} else {
				this.extra = null;
				this.hasExtra = false;
			}

			this.machine = new PositionedStack(
					new ItemStack(ModBlocks.machine_industrial_brewer),
					MACHINE_X, this.hasExtra ? MACHINE_Y + 7 : MACHINE_Y);
		}

		@Override
		public List<PositionedStack> getIngredients() {
			return getCycledIngredients(cycleticks / 20, Arrays.asList(this.input));
		}

		@Override
		public PositionedStack getResult() {
			return this.output;
		}

		@Override
		public List<PositionedStack> getOtherStacks() {
			List<PositionedStack> other = new ArrayList<PositionedStack>(2);
			other.add(this.machine);
			if(this.extra != null) other.add(this.extra);
			return getCycledIngredients(cycleticks / 20, other);
		}
	}

	private static int[][] getInputSlotPositions(int count) {
		switch(count) {
		case 1: return new int[][] { { 48, 24 } };
		case 2: return new int[][] { { 30, 24 }, { 48, 24 } };
		case 3: return new int[][] { { 12, 24 }, { 30, 24 }, { 48, 24 } };
		case 4: return new int[][] { { 30, 15 }, { 48, 15 }, { 30, 33 }, { 48, 33 } };
		default: return new int[][] { { 12, 15 }, { 30, 15 }, { 48, 15 }, { 12, 33 }, { 30, 33 } };
		}
	}

	/* ===================== 配方目录构建 ===================== */

	private static List<InfusionEntry> buildCatalog() {
		List<InfusionEntry> list = new ArrayList<InfusionEntry>(14);
		if(AlchemySwordItems.alchemy_sword == null) return list;

		// ==================== 第一部分：剑阶段 5+ 流体淬炼（7 种 DamageMode） ====================

		list.add(buildStage5Entry(
				"mnga.alchemy_sword.nei.s5.normal.footer",
				"mnga.alchemy_sword.nei.s5.normal.desc",
				Fluids.CRYOGEL,
				fluidList(Fluids.CRYOGEL, Fluids.WATER, Fluids.COOLANT, fluidOf(ModFluids.MALT_WORT))));

		list.add(buildStage5Entry(
				"mnga.alchemy_sword.nei.s5.acid.footer",
				"mnga.alchemy_sword.nei.s5.acid.desc",
				Fluids.SULFURIC_ACID,
				fluidList(Fluids.SULFURIC_ACID, Fluids.NITRIC_ACID, Fluids.PEROXIDE, fluidOf(ModFluids.HYDROFLUORIC_ACID))));

		list.add(buildStage5Entry(
				"mnga.alchemy_sword.nei.s5.rad.footer",
				"mnga.alchemy_sword.nei.s5.rad.desc",
				Fluids.HEAVYWATER,
				fluidList(Fluids.HEAVYWATER, Fluids.HEAVYWATER_HOT, Fluids.WASTEGAS, Fluids.REDMUD)));

		list.add(buildStage5Entry(
				"mnga.alchemy_sword.nei.s5.thermal.footer",
				"mnga.alchemy_sword.nei.s5.thermal.desc",
				Fluids.LAVA,
				fluidList(Fluids.LAVA, Fluids.ETHANOL, Fluids.GASOLINE, Fluids.HOTOIL)));

		list.add(buildStage5Entry(
				"mnga.alchemy_sword.nei.s5.electric.footer",
				"mnga.alchemy_sword.nei.s5.electric.desc",
				Fluids.IONGEL,
				fluidList(Fluids.IONGEL, Fluids.PLASMA_DT, Fluids.PLASMA_HD, Fluids.MERCURY)));

		list.add(buildStage5Entry(
				"mnga.alchemy_sword.nei.s5.true.footer",
				"mnga.alchemy_sword.nei.s5.true.desc",
				Fluids.STELLAR_FLUX,
				fluidList(Fluids.STELLAR_FLUX, Fluids.ASCHRAB, Fluids.AMAT, Fluids.fromName("DIGAMMA"))));

		list.add(buildStage5Entry(
				"mnga.alchemy_sword.nei.s5.direct.footer",
				"mnga.alchemy_sword.nei.s5.direct.desc",
				Fluids.SCHRABIDIC,
				fluidList(Fluids.SCHRABIDIC, Fluids.BALEFIRE, Fluids.BLOOD, Fluids.XPJUICE)));

		// ==================== 第二部分：剑阶段 10+ 全配料特调（安全无害化词条范例） ====================

		// 1. 引力奇点冲击（反物质/奇点/黑洞 -> 向心拉怪 + 无破坏冲击波）
		List<ItemStack> gravityIngs = stackList(
				safeHbmItem("singularity"),
				safeHbmItem("cell_antimatter"),
				safeHbmItem("pellet_antimatter"),
				safeHbmItem("black_hole"));
		list.add(buildStage10Entry(
				"mnga.alchemy_sword.nei.s10.gravity.footer",
				"mnga.alchemy_sword.nei.s10.gravity.desc",
				"mnga.alchemy_sword.nei.s10.gravity.safe",
				Fluids.AMAT,
				fluidList(Fluids.AMAT, Fluids.STELLAR_FLUX, Fluids.ASCHRAB),
				gravityIngs,
				stackList(new ItemStack(Items.ender_pearl), safeHbmItem("ingot_schrabidium")),
				stackList(new ItemStack(Blocks.obsidian)),
				BrewData.ROUTE_NUCLEAR, 3, 3));

		// 2. 剧毒禁疗流血（白砷/深渊毒鳗/蜘蛛眼 -> 禁疗百分比流血 + 破甲）
		List<ItemStack> poisonIngs = stackList(
				safeItem(com.makentmgreatagain.init.ModItems.arsenic_trioxide),
				safeItem(com.makentmgreatagain.init.ModItems.europa_whole_nitrosyl_eel),
				new ItemStack(Items.fermented_spider_eye),
				new ItemStack(Items.spider_eye));
		list.add(buildStage10Entry(
				"mnga.alchemy_sword.nei.s10.bleed.footer",
				"mnga.alchemy_sword.nei.s10.bleed.desc",
				"mnga.alchemy_sword.nei.s10.bleed.safe",
				Fluids.SULFURIC_ACID,
				fluidList(Fluids.SULFURIC_ACID, Fluids.SCHRABIDIC, fluidOf(ModFluids.HYDROFLUORIC_ACID)),
				poisonIngs,
				stackList(safeHbmItem("particle_digamma"), new ItemStack(Items.nether_wart)),
				stackList(new ItemStack(Blocks.stonebrick, 1, 0), new ItemStack(Blocks.obsidian)),
				BrewData.ROUTE_PHARMA, 2, 2));

		// 3. 电磁麻痹连锁（EMP / 充能粒子 -> 电弧麻痹 + 连锁扩张）
		List<ItemStack> empIngs = stackList(
				safeHbmItem("pellet_charged"),
				safeHbmItem("grenade_emp"),
				safeHbmItem("battery_generic"),
				safeHbmItem("coil_copper"));
		list.add(buildStage10Entry(
				"mnga.alchemy_sword.nei.s10.emp.footer",
				"mnga.alchemy_sword.nei.s10.emp.desc",
				"mnga.alchemy_sword.nei.s10.emp.safe",
				Fluids.IONGEL,
				fluidList(Fluids.IONGEL, Fluids.PLASMA_DT, Fluids.MERCURY),
				empIngs,
				stackList(safeHbmItem("coil_tungsten"), new ItemStack(Items.redstone)),
				stackList(safeHbmItem("ingot_copper"), safeBlock(com.hbm.blocks.ModBlocks.block_copper)),
				BrewData.ROUTE_NUCLEAR, 2, 2));

		// 4. 蓝闪双刃辐射（恶魔核心/死人开关/核燃料 -> 纯实体蓝闪脉冲 + 可控双刃剑）
		List<ItemStack> demonIngs = stackList(
				safeHbmItem("demon_core_open"),
				safeHbmItem("detonator_deadman"),
				safeHbmItem("powder_plutonium"),
				safeHbmItem("billet_uranium"));
		list.add(buildStage10Entry(
				"mnga.alchemy_sword.nei.s10.demon.footer",
				"mnga.alchemy_sword.nei.s10.demon.desc",
				"mnga.alchemy_sword.nei.s10.demon.safe",
				Fluids.BALEFIRE,
				fluidList(Fluids.BALEFIRE, Fluids.HEAVYWATER, Fluids.WASTEGAS),
				demonIngs,
				stackList(new ItemStack(Items.gunpowder), safeHbmItem("egg_balefire_shard")),
				stackList(safeHbmItem("powder_cobalt"), safeHbmItem("powder_uranium")),
				BrewData.ROUTE_DISTILL, 3, 3));

		// 5. 混沌挑飞极寒（故障物品/耐摔合金/异星晶 -> 混沌倍率 + 挑飞坠落真伤 + 极寒碎甲）
		List<ItemStack> chaosIngs = stackList(
				safeHbmItem("glitch"),
				safeHbmItem("ingot_euphemium"),
				safeItem(com.makentmgreatagain.init.ModItems.crystal_xen),
				new ItemStack(Items.ender_pearl));
		list.add(buildStage10Entry(
				"mnga.alchemy_sword.nei.s10.chaos.footer",
				"mnga.alchemy_sword.nei.s10.chaos.desc",
				"mnga.alchemy_sword.nei.s10.chaos.safe",
				Fluids.XPJUICE,
				fluidList(Fluids.XPJUICE, Fluids.CRYOGEL, Fluids.ETHANOL),
				chaosIngs,
				stackList(new ItemStack(Items.snowball), new ItemStack(Items.feather)),
				stackList(new ItemStack(Blocks.packed_ice), new ItemStack(Blocks.ice)),
				BrewData.ROUTE_CRAFT, 0, 3));

		// 6. 圣佑虹吸续航（金苹果/粉金苹果/医疗包 + 铅盾催陈 -> 生命虹吸 + 护体圣佑）
		List<ItemStack> wardIngs = stackList(
				new ItemStack(Items.golden_apple, 1, 0),
				safeHbmItem("apple_euphemium"),
				safeHbmItem("apple_lead"),
				safeHbmItem("med_bag"));
		list.add(buildStage10Entry(
				"mnga.alchemy_sword.nei.s10.ward.footer",
				"mnga.alchemy_sword.nei.s10.ward.desc",
				"mnga.alchemy_sword.nei.s10.ward.safe",
				Fluids.BLOOD,
				fluidList(Fluids.BLOOD, Fluids.WATER, Fluids.ETHANOL),
				wardIngs,
				stackList(safeHbmItem("radaway_flush"), new ItemStack(Items.golden_carrot)),
				stackList(safeBlock(com.hbm.blocks.ModBlocks.block_lead), safeHbmItem("ingot_lead")),
				BrewData.ROUTE_CRAFT, 1, 2));

		return list;
	}

	private static InfusionEntry buildStage5Entry(String footerKey, String descKey,
			FluidType sampleFluid, List<ItemStack> fluidIcons) {
		FluidType ft = (sampleFluid != null && sampleFluid != Fluids.NONE) ? sampleFluid : Fluids.WATER;
		ItemStack inSword = createStageSword(AlchemySwordGrowth.STAGE_FLUID_UNLOCK);
		ItemStack outSword = createInfusedPreviewSword(AlchemySwordGrowth.STAGE_FLUID_UNLOCK, ft, null, null, 0, 0, 0);
		SwordInfusionData data = SwordInfusionData.readFromStack(outSword);

		List<Object> inputs = new ArrayList<Object>(2);
		inputs.add(inSword);
		if(!fluidIcons.isEmpty()) inputs.add(fluidIcons);

		String modeName = data != null ? data.damageMode.getLocalizedName() : "";
		String[] tip = new String[] {
				EnumChatFormatting.AQUA + tr("mnga.alchemy_sword.nei.s5.header"),
				EnumChatFormatting.GOLD + trf("mnga.alchemy_sword.nei.tip.mode_line", modeName),
				EnumChatFormatting.GRAY + tr(descKey),
				EnumChatFormatting.YELLOW + tr("mnga.alchemy_sword.nei.s5.rule"),
				EnumChatFormatting.DARK_GRAY + tr("mnga.alchemy_sword.nei.tip.keep_stage")
		};
		return new InfusionEntry(
				EnumChatFormatting.DARK_AQUA + tr("mnga.alchemy_sword.nei.badge.s5"),
				tr(footerKey),
				tip, inputs, null, outSword, AlchemySwordGrowth.STAGE_FLUID_UNLOCK);
	}

	private static InfusionEntry buildStage10Entry(String footerKey, String descKey, String safeKey,
			FluidType sampleFluid, List<ItemStack> fluidIcons,
			List<ItemStack> ing1Options, List<ItemStack> ing2Options, List<ItemStack> catalystOptions,
			int routeId, int tempTier, int agingTier) {
		FluidType ft = (sampleFluid != null && sampleFluid != Fluids.NONE) ? sampleFluid : Fluids.WATER;
		ItemStack sampleIng1 = ing1Options.isEmpty() ? null : ing1Options.get(0);
		ItemStack sampleIng2 = ing2Options.isEmpty() ? null : ing2Options.get(0);
		ItemStack sampleCat = (catalystOptions == null || catalystOptions.isEmpty()) ? null : catalystOptions.get(0);

		ItemStack inSword = createStageSword(AlchemySwordGrowth.STAGE_FULL_UNLOCK);
		ItemStack outSword = createInfusedPreviewSword(
				AlchemySwordGrowth.STAGE_FULL_UNLOCK, ft,
				new ItemStack[] { sampleIng1, sampleIng2, null },
				sampleCat, routeId, tempTier, agingTier);

		List<Object> inputs = new ArrayList<Object>(4);
		inputs.add(inSword);
		if(!fluidIcons.isEmpty()) inputs.add(fluidIcons);
		if(!ing1Options.isEmpty()) inputs.add(ing1Options);
		if(!ing2Options.isEmpty()) inputs.add(ing2Options);

		String[] tip = new String[] {
				EnumChatFormatting.LIGHT_PURPLE + tr("mnga.alchemy_sword.nei.s10.header"),
				EnumChatFormatting.GRAY + tr(descKey),
				EnumChatFormatting.GREEN + tr(safeKey),
				EnumChatFormatting.YELLOW + tr("mnga.alchemy_sword.nei.s10.rule"),
				EnumChatFormatting.DARK_GRAY + tr("mnga.alchemy_sword.nei.tip.keep_stage")
		};
		return new InfusionEntry(
				EnumChatFormatting.DARK_PURPLE + tr("mnga.alchemy_sword.nei.badge.s10"),
				tr(footerKey),
				tip, inputs, catalystOptions, outSword, AlchemySwordGrowth.STAGE_FULL_UNLOCK);
	}

	private static InfusionEntry buildDynamicFluidEntry(FluidType ft) {
		ItemStack inSword = createStageSword(AlchemySwordGrowth.STAGE_FLUID_UNLOCK);
		ItemStack outSword = createInfusedPreviewSword(AlchemySwordGrowth.STAGE_FLUID_UNLOCK, ft, null, null, 0, 0, 0);
		SwordInfusionData data = SwordInfusionData.readFromStack(outSword);
		String modeName = data != null ? data.damageMode.getLocalizedName() : "";

		List<Object> inputs = new ArrayList<Object>(2);
		inputs.add(inSword);
		ItemStack icon = fluidIcon(ft, TileEntityIndustrialBrewer.FLUID_PER_BOTTLE);
		if(icon != null) inputs.add(icon);

		String footer = trf("mnga.alchemy_sword.nei.dyn.footer",
				modeName,
				String.format(Locale.ROOT, "%.2f", Float.valueOf(data != null ? data.damageMultiplier : 1.0F)));
		String[] tip = new String[] {
				EnumChatFormatting.AQUA + tr("mnga.alchemy_sword.nei.s5.header"),
				EnumChatFormatting.GOLD + trf("mnga.alchemy_sword.nei.tip.mode_line", modeName),
				EnumChatFormatting.YELLOW + tr("mnga.alchemy_sword.nei.s5.rule"),
				EnumChatFormatting.DARK_GRAY + tr("mnga.alchemy_sword.nei.tip.keep_stage")
		};
		return new InfusionEntry(
				EnumChatFormatting.DARK_AQUA + tr("mnga.alchemy_sword.nei.badge.s5"),
				footer, tip, inputs, null, outSword, AlchemySwordGrowth.STAGE_FLUID_UNLOCK);
	}

	private static ItemStack createStageSword(int stage) {
		ItemStack st = new ItemStack(AlchemySwordItems.alchemy_sword, 1);
		AlchemySwordGrowth.setStage(st, stage);
		return st;
	}

	private static ItemStack createInfusedPreviewSword(int stage, FluidType ft,
			ItemStack[] ings, ItemStack catalyst, int routeId, int tempTier, int agingTier) {
		ItemStack st = createStageSword(stage);
		SwordInfusionData data = SwordInfusionEngine.evaluate(stage, ft, ings, catalyst, routeId, tempTier, agingTier);
		data.writeToStack(st);
		return st;
	}

	/* ===================== NEI 查询与匹配 ===================== */

	private static boolean isAlchemySword(ItemStack stack) {
		return stack != null && stack.getItem() instanceof ItemAlchemySword;
	}

	private static boolean isMachine(ItemStack stack) {
		return stack != null && stack.getItem() == Item.getItemFromBlock(ModBlocks.machine_industrial_brewer);
	}

	private static boolean isFluidIcon(ItemStack stack) {
		return stack != null && stack.getItem() == ModItems.fluid_icon;
	}

	private static boolean matchesStack(ItemStack target, ItemStack query) {
		if(target == null || query == null) return false;
		if(isFluidIcon(target) && isFluidIcon(query)) {
			return target.getItemDamage() == query.getItemDamage();
		}
		if(isAlchemySword(target) && isAlchemySword(query)) {
			return true;
		}
		return NEIServerUtils.areStacksSameTypeCrafting(target, query);
	}

	@SuppressWarnings("unchecked")
	private static boolean matchesObject(Object obj, ItemStack query) {
		if(obj instanceof ItemStack) {
			return matchesStack((ItemStack) obj, query);
		}
		if(obj instanceof List) {
			for(Object sub : (List<Object>) obj) {
				if(sub instanceof ItemStack && matchesStack((ItemStack) sub, query)) return true;
			}
		}
		return false;
	}

	private static boolean entryConsumes(InfusionEntry e, ItemStack query) {
		for(Object in : e.inputGroups) {
			if(matchesObject(in, query)) return true;
		}
		if(e.catalystOptions != null) {
			for(ItemStack cat : e.catalystOptions) {
				if(matchesStack(cat, query)) return true;
			}
		}
		return false;
	}

	private void buildAll() {
		arecipes.clear();
		for(InfusionEntry e : buildCatalog()) {
			arecipes.add(new SwordInfusionCachedRecipe(e));
		}
	}

	@Override
	public void loadCraftingRecipes(String outputId, Object... results) {
		if(KEY.equals(outputId)) {
			buildAll();
		} else if(results != null && results.length > 0 && results[0] instanceof ItemStack) {
			loadCraftingRecipes((ItemStack) results[0]);
		} else {
			super.loadCraftingRecipes(outputId, results);
		}
	}

	@Override
	public void loadCraftingRecipes(ItemStack result) {
		arecipes.clear();
		if(result == null) return;
		if(isAlchemySword(result) || isMachine(result)) {
			buildAll();
		}
	}

	@Override
	public void loadUsageRecipes(String inputId, Object... ingredients) {
		if(KEY.equals(inputId)) {
			buildAll();
		} else if(ingredients != null && ingredients.length > 0 && ingredients[0] instanceof ItemStack) {
			loadUsageRecipes((ItemStack) ingredients[0]);
		} else {
			super.loadUsageRecipes(inputId, ingredients);
		}
	}

	@Override
	public void loadUsageRecipes(ItemStack ingredient) {
		arecipes.clear();
		if(ingredient == null) return;
		if(isAlchemySword(ingredient) || isMachine(ingredient)) {
			buildAll();
			return;
		}

		for(InfusionEntry e : buildCatalog()) {
			if(entryConsumes(e, ingredient)) {
				arecipes.add(new SwordInfusionCachedRecipe(e));
			}
		}

		// 任意 HBM 流体按 U 键均动态预览 5+ 阶段流体淬炼结果
		if(isFluidIcon(ingredient)) {
			FluidType ft = Fluids.fromID(ingredient.getItemDamage());
			if(ft != null && ft != Fluids.NONE) {
				arecipes.add(new SwordInfusionCachedRecipe(buildDynamicFluidEntry(ft)));
			}
		}
	}

	/* ===================== NEI 渲染与悬浮提示 ===================== */

	@Override
	public String getRecipeName() {
		return tr("mnga.alchemy_sword.nei.title");
	}

	@Override
	public String getGuiTexture() {
		return RefStrings.MODID + ":textures/gui/nei/gui_nei.png";
	}

	@Override
	public int recipiesPerPage() {
		return 2;
	}

	@Override
	public void drawBackground(int recipe) {
		super.drawBackground(recipe);
		SwordInfusionCachedRecipe rec = (SwordInfusionCachedRecipe) this.arecipes.get(recipe);

		for(PositionedStack pos : rec.input) drawSlot(pos.relx, pos.rely);
		drawSlot(rec.output.relx, rec.output.rely);

		if(rec.hasExtra) {
			drawTexturedModalRect(74, 7, 77, 87, 18, 50);
		} else {
			drawTexturedModalRect(74, 14, 59, 87, 18, 36);
		}
	}

	private static void drawSlot(int x, int y) {
		drawTexturedModalRect(x - 1, y - 1, 5, 87, 18, 18);
	}

	@Override
	public void drawExtras(int recipe) {
		SwordInfusionCachedRecipe rec = (SwordInfusionCachedRecipe) this.arecipes.get(recipe);
		FontRenderer font = Minecraft.getMinecraft().fontRenderer;
		if(rec.entry.headerBadge != null && rec.entry.headerBadge.length() > 0) {
			font.drawString(rec.entry.headerBadge, 6, 3, 0x303030);
		}
		if(rec.entry.footerSummary != null && rec.entry.footerSummary.length() > 0) {
			font.drawString(rec.entry.footerSummary, 6, 57, 0x404040);
		}
	}

	@Override
	public List<String> handleItemTooltip(GuiRecipe gui, ItemStack stack, List<String> currenttip, int recipe) {
		if(recipe >= 0 && recipe < this.arecipes.size() && stack != null) {
			SwordInfusionCachedRecipe rec = (SwordInfusionCachedRecipe) this.arecipes.get(recipe);
			if(isMachine(stack) && rec.entry.machineTooltip != null) {
				for(String line : rec.entry.machineTooltip) {
					currenttip.add(line);
				}
				com.makentmgreatagain.client.BrewTooltipHelper.formatTooltip(
						currenttip,
						"nei_alchemy_sword:" + rec.entry.requiredStage + ":" + recipe,
						1,
						com.makentmgreatagain.client.BrewTooltipHelper.DEFAULT_MAX_WIDTH_PX);
			}
		}
		return currenttip;
	}

	/* ===================== 辅助方法 ===================== */

	private static String tr(String key) {
		return StatCollector.translateToLocal(key);
	}

	private static String trf(String key, Object... args) {
		return StatCollector.translateToLocalFormatted(key, args);
	}

	private static FluidType fluidOf(ModFluids.FluidDef def) {
		return (def != null && def.type != null) ? def.type : null;
	}

	private static ItemStack fluidIcon(FluidType type, int amount) {
		if(type == null || type == Fluids.NONE || amount <= 0) return null;
		return ItemFluidIcon.make(new FluidStack(type, amount));
	}

	private static List<ItemStack> fluidList(FluidType... types) {
		List<ItemStack> out = new ArrayList<ItemStack>(types.length);
		for(FluidType ft : types) {
			ItemStack icon = fluidIcon(ft, TileEntityIndustrialBrewer.FLUID_PER_BOTTLE);
			if(icon != null) out.add(icon);
		}
		return out;
	}

	private static List<ItemStack> stackList(ItemStack... items) {
		List<ItemStack> out = new ArrayList<ItemStack>(items.length);
		for(ItemStack s : items) {
			if(s != null && s.getItem() != null) out.add(s);
		}
		return out;
	}

	private static ItemStack safeItem(Item item) {
		return item != null ? new ItemStack(item, 1) : null;
	}

	private static ItemStack safeBlock(net.minecraft.block.Block block) {
		return block != null ? new ItemStack(block, 1) : null;
	}

	private static ItemStack safeHbmItem(String fieldName) {
		if(fieldName == null) return null;
		try {
			Class<?> cls = Class.forName("com.hbm.items.ModItems");
			Field f = cls.getField(fieldName);
			Object v = f.get(null);
			if(v instanceof Item) return new ItemStack((Item) v, 1);
		} catch(Throwable ignored) {}
		return null;
	}
}
