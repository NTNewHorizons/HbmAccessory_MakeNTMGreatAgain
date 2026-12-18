package com.makentmgreatagain.compat.nei;

import static codechicken.lib.gui.GuiDraw.drawTexturedModalRect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.hbm.blocks.generic.BlockNTMFlower.EnumFlowerType;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ItemEnums.EnumPlantType;
import com.hbm.items.ModItems;
import com.hbm.items.food.ItemConserve;
import com.hbm.items.machine.ItemFluidIcon;
import com.hbm.lib.RefStrings;
import com.makentmgreatagain.brew.BrewCatalog;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.brew.BrewEngine;
import com.makentmgreatagain.brew.BrewLocalization;
import com.makentmgreatagain.brew.BrewRegistry;
import com.makentmgreatagain.brew.BrewRegistry.FluidProfile;
import com.makentmgreatagain.brew.BrewRegistry.IngredientProfile;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.init.ModTarkovFood;
import com.makentmgreatagain.items.ItemIndustrialBottle;
import com.makentmgreatagain.tileentity.TileEntityBrewVat;

import codechicken.nei.NEIServerUtils;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 敞口酿酒大桶（木/砖/铅/冰/地狱岩 5 种桶）的 NEI 配方与用途页。
 *
 * <p>布局与 {@link IndustrialBrewerHandler} 保持一致：左侧原料/基底流体/空瓶、中间对应酒桶方块、
 * 右侧成品酒瓶、左下角工艺摘要、右下角无电标注；支持对任意酒瓶按 R 查桶酿配方，对任意酒桶按 U 查该桶专属配方。</p>
 */
public class BrewVatHandler extends TemplateRecipeHandler {

	public static final String KEY = "makentmgreatagain.brew_vat";

	private static final int MACHINE_X = 75;
	private static final int MACHINE_Y = 31;
	private static final int EXTRA_X = 75;
	private static final int EXTRA_Y = 10;

	private static final class VatEntry {
		final String title;
		final String summary;
		final String[] vatTooltip;
		final List<Object> inputGroups;
		final List<ItemStack> vatBlocks;
		final List<ItemStack> extraOptions;
		final List<ItemStack> outputs;
		final String signatureName;
		final boolean isCellar;

		VatEntry(String title, String summary, String[] vatTooltip,
				List<Object> inputGroups, List<ItemStack> vatBlocks, List<ItemStack> extraOptions,
				List<ItemStack> outputs, String signatureName, boolean isCellar) {
			this.title = title;
			this.summary = summary;
			this.vatTooltip = vatTooltip;
			this.inputGroups = inputGroups;
			this.vatBlocks = vatBlocks;
			this.extraOptions = extraOptions;
			this.outputs = outputs;
			this.signatureName = signatureName;
			this.isCellar = isCellar;
		}
	}

	public class VatCachedRecipe extends TemplateRecipeHandler.CachedRecipe {

		public final VatEntry entry;
		public final PositionedStack[] input;
		public final PositionedStack[] output;
		public final PositionedStack vat;
		public final PositionedStack extra;
		public final boolean hasExtra;

		public VatCachedRecipe(VatEntry entry) {
			this.entry = entry;

			int[][] inPos = getInputSlotPositions(entry.inputGroups.size());
			this.input = new PositionedStack[entry.inputGroups.size()];
			for(int i = 0; i < entry.inputGroups.size(); i++) {
				this.input[i] = new PositionedStack(entry.inputGroups.get(i), inPos[i][0], inPos[i][1]);
			}

			int[][] outPos = getOutputSlotPositions(entry.outputs.size());
			this.output = new PositionedStack[entry.outputs.size()];
			for(int i = 0; i < entry.outputs.size(); i++) {
				this.output[i] = new PositionedStack(entry.outputs.get(i), outPos[i][0], outPos[i][1]);
			}

			if(entry.extraOptions != null && !entry.extraOptions.isEmpty()) {
				this.extra = new PositionedStack(entry.extraOptions, EXTRA_X, EXTRA_Y);
				this.hasExtra = true;
			} else {
				this.extra = null;
				this.hasExtra = false;
			}

			List<ItemStack> centerVats = (entry.vatBlocks != null && !entry.vatBlocks.isEmpty())
					? entry.vatBlocks : allVats();
			this.vat = new PositionedStack(centerVats, MACHINE_X, this.hasExtra ? MACHINE_Y + 7 : MACHINE_Y);
		}

		@Override
		public List<PositionedStack> getIngredients() {
			return getCycledIngredients(cycleticks / 20, Arrays.asList(this.input));
		}

		@Override
		public PositionedStack getResult() {
			return null;
		}

		@Override
		public List<PositionedStack> getOtherStacks() {
			List<PositionedStack> other = new ArrayList<PositionedStack>(this.output.length + 2);
			other.addAll(Arrays.asList(this.output));
			other.add(this.vat);
			if(this.extra != null) other.add(this.extra);
			return getCycledIngredients(cycleticks / 20, other);
		}
	}

	/* ---- 槽位坐标（与工业酿造机 NEI 页保持完全一致） ---- */

	private static int[][] getInputSlotPositions(int count) {
		switch(count) {
		case 1: return new int[][] { { 48, 24 } };
		case 2: return new int[][] { { 30, 24 }, { 48, 24 } };
		case 3: return new int[][] { { 12, 24 }, { 30, 24 }, { 48, 24 } };
		case 4: return new int[][] { { 30, 15 }, { 48, 15 }, { 30, 33 }, { 48, 33 } };
		case 5: return new int[][] { { 12, 15 }, { 30, 15 }, { 48, 15 }, { 12, 33 }, { 30, 33 } };
		default: return new int[][] { { 12, 15 }, { 30, 15 }, { 48, 15 }, { 12, 33 }, { 30, 33 }, { 48, 33 } };
		}
	}

	private static int[][] getOutputSlotPositions(int count) {
		switch(count) {
		case 1: return new int[][] { { 102, 24 } };
		case 2: return new int[][] { { 102, 24 }, { 120, 24 } };
		case 3: return new int[][] { { 102, 24 }, { 120, 24 }, { 138, 24 } };
		default: return new int[][] { { 102, 15 }, { 120, 15 }, { 102, 33 }, { 120, 33 } };
		}
	}

	private static String tr(String key) {
		return StatCollector.translateToLocal(key);
	}

	private static String trf(String key, Object... args) {
		return StatCollector.translateToLocalFormatted(key, args);
	}

	/* ---- 全量酒桶配方目录（5 桶总览 + 全部 57 款目录酒） ---- */

	private static List<VatEntry> buildCatalog() {
		BrewRegistry.init();
		List<VatEntry> list = new ArrayList<VatEntry>(64);

		// ==================== 第一部分：5 种酒桶总览 ====================

		// 1. 木酒桶
		list.add(buildVatOverview(
				tr("mnga.brew.vat_nei.ov.wood.title"),
				tr("mnga.brew.vat_nei.ov.wood.summary"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.vat_nei.ov.wood.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.wood.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.wood.tip2"),
						EnumChatFormatting.AQUA + tr("mnga.brew.vat_nei.ov.common_op")
				},
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.FRUIT_MUST), Fluids.WATER, Fluids.XPJUICE),
				stackList(new ItemStack(Items.apple), new ItemStack(Items.wheat), new ItemStack(Items.sugar), new ItemStack(Items.dye, 1, 3)),
				vatsOf(ModBlocks.brew_vat_wood),
				BrewData.ROUTE_CRAFT, 75.0D,
				fluidOfOrFallback(ModFluids.FRUIT_MUST, Fluids.WATER),
				new ItemStack[] { new ItemStack(Items.apple), new ItemStack(Items.wheat) },
				new ItemStack(Blocks.log, 1, 0)));

		// 2. 砖酒缸
		list.add(buildVatOverview(
				tr("mnga.brew.vat_nei.ov.brick.title"),
				tr("mnga.brew.vat_nei.ov.brick.summary"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.vat_nei.ov.brick.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.brick.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.brick.tip2"),
						EnumChatFormatting.AQUA + tr("mnga.brew.vat_nei.ov.common_op")
				},
				fluidList(Fluids.WATER, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.FRUIT_MUST), Fluids.ETHANOL),
				stackList(new ItemStack(Items.nether_wart), flowerStack(EnumFlowerType.FOXGLOVE),
						safeItem(ModItems.pill_herbal), safeItem(ModItems.radaway), new ItemStack(Items.wheat)),
				vatsOf(ModBlocks.brew_vat_brick),
				BrewData.ROUTE_PHARMA, 92.0D,
				Fluids.WATER,
				new ItemStack[] { new ItemStack(Items.nether_wart), new ItemStack(Items.golden_carrot) },
				new ItemStack(Blocks.brick_block, 1)));

		// 3. 铅酒桶
		list.add(buildVatOverview(
				tr("mnga.brew.vat_nei.ov.lead.title"),
				tr("mnga.brew.vat_nei.ov.lead.summary"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.vat_nei.ov.lead.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.lead.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.lead.tip2"),
						EnumChatFormatting.AQUA + tr("mnga.brew.vat_nei.ov.common_op")
				},
				fluidList(Fluids.HEAVYWATER, fluidOf(ModFluids.XEN_NECTAR), Fluids.WATER, Fluids.ETHANOL),
				stackList(safeItem(ModItems.radaway), safeItem(ModItems.powder_cobalt),
						safeItem(ModItems.powder_uranium), safeItem(com.makentmgreatagain.init.ModItems.crystal_xen)),
				vatsOf(ModBlocks.brew_vat_lead),
				BrewData.ROUTE_NUCLEAR, 135.0D,
				Fluids.ETHANOL,
				new ItemStack[] { safeItem(ModItems.radaway), new ItemStack(Items.nether_wart) },
				safeBlock(com.hbm.blocks.ModBlocks.block_lead)));

		// 4. 冰酒桶
		list.add(buildVatOverview(
				tr("mnga.brew.vat_nei.ov.ice.title"),
				tr("mnga.brew.vat_nei.ov.ice.summary"),
				new String[] {
						EnumChatFormatting.AQUA + tr("mnga.brew.vat_nei.ov.ice.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.ice.tip1"),
						EnumChatFormatting.YELLOW + tr("mnga.brew.vat_nei.ov.ice.tip2"),
						EnumChatFormatting.AQUA + tr("mnga.brew.vat_nei.ov.common_op")
				},
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.MALT_WORT), Fluids.WATER,
						Fluids.ESTRADIOL != null ? Fluids.ESTRADIOL : Fluids.WATER),
				stackList(new ItemStack(Items.wheat), new ItemStack(Items.apple),
						safeItem(ModItems.lemon), new ItemStack(Items.sugar)),
				vatsOf(ModBlocks.brew_vat_ice),
				BrewData.ROUTE_CRAFT, 75.0D,
				fluidOfOrFallback(ModFluids.FRUIT_MUST, Fluids.WATER),
				new ItemStack[] { new ItemStack(Items.apple), new ItemStack(Items.sugar) },
				new ItemStack(Blocks.packed_ice, 1)));

		// 5. 地狱岩酒桶
		list.add(buildVatOverview(
				tr("mnga.brew.vat_nei.ov.nether.title"),
				tr("mnga.brew.vat_nei.ov.nether.summary"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.vat_nei.ov.nether.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.nether.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.ov.nether.tip2"),
						EnumChatFormatting.AQUA + tr("mnga.brew.vat_nei.ov.common_op")
				},
				fluidList(Fluids.ETHANOL, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT),
						fluidOf(ModFluids.FRUIT_MUST)),
				stackList(new ItemStack(Items.wheat), new ItemStack(Items.potato),
						new ItemStack(Items.reeds), new ItemStack(Items.clay_ball)),
				vatsOf(ModBlocks.brew_vat_netherrack),
				BrewData.ROUTE_DISTILL, 112.0D,
				Fluids.ETHANOL,
				new ItemStack[] { new ItemStack(Items.potato), new ItemStack(Items.wheat) },
				safeItem(ModItems.ingot_copper)));

		// ==================== 第二部分：8 款经典名酒 ====================

		List<ItemStack> oakOrCharcoal = oakAgingList();
		List<ItemStack> charcoalFirst = charcoalFirstAgingList();
		List<ItemStack> clayList = stackList(new ItemStack(Items.clay_ball), new ItemStack(Items.brick));
		List<ItemStack> sweetList = stackList(new ItemStack(Items.sugar), safeItem(ModTarkovFood.get("pack_sugar")));
		List<ItemStack> cocoaList = stackList(new ItemStack(Items.dye, 1, 3), safeItem(ModTarkovFood.get("bar_alyonka")));
		List<ItemStack> milkList = stackList(new ItemStack(Items.milk_bucket), safeItem(ModTarkovFood.get("can_condensed_milk")));

		// 1. 波尔多传世红酒（木酒桶）
		addCatalogVatBrew(list, "波尔多传世红酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.apple), new ItemStack(Items.golden_apple, 1, 0))),
				vatsOf(ModBlocks.brew_vat_wood),
				tr("mnga.brew.vat_nei.sum.wood_1d"),
				tr("mnga.brew.vat_nei.note.wood_oak"));

		// 2. 高地单麦威士忌（地狱岩酒桶 + 扔橡木/木炭）
		addCatalogVatBrew(list, "高地单麦威士忌",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat), new ItemStack(Items.bread), safeItem(ModTarkovFood.get("bread_baguette"))),
						oakOrCharcoal),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_oak"));

		// 3. 诺文斯克月光私酒（地狱岩酒桶 + 土豆 + 糖 + 木炭/橡木）
		addCatalogVatBrew(list, "诺文斯克月光私酒",
				fluidList(Fluids.ETHANOL, Fluids.WATER, fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.potato), new ItemStack(Items.baked_potato)),
						sweetList,
						charcoalFirst),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_oak"));

		// 4. 废土战地圣水（砖酒缸 / 铅酒桶）
		addCatalogVatBrew(list, "废土战地圣水",
				fluidList(Fluids.WATER, Fluids.ETHANOL, fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY)),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(ModItems.radaway)),
						stackList(new ItemStack(Items.golden_apple, 1, 0), new ItemStack(Items.ghast_tear))),
				vatsOf(ModBlocks.brew_vat_brick, ModBlocks.brew_vat_lead),
				tr("mnga.brew.vat_nei.sum.brick_lead_1d"),
				tr("mnga.brew.vat_nei.note.pharma_auto"));

		// 5. 量子香槟（木 / 冰 / 砖酒桶）
		addCatalogVatBrew(list, "量子香槟",
				fluidList(fluidOf(ModFluids.NUKA_SYRUP), fluidOf(ModFluids.NUKA_DISTILLATE), Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(ModItems.bottle_quantum), safeItem(ModItems.bottle_sparkle)),
						stackList(new ItemStack(Items.sugar), new ItemStack(Items.glowstone_dust), safeItem(ModTarkovFood.get("pack_sugar")))),
				vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_ice, ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		// 6. 异星暮光甘露（铅酒桶 / 任意桶）
		addCatalogVatBrew(list, "异星暮光甘露",
				fluidList(fluidOf(ModFluids.XEN_NECTAR), fluidOf(ModFluids.XEN_ESSENCE), Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(com.makentmgreatagain.init.ModItems.crystal_xen),
								safeItem(com.makentmgreatagain.init.ModItems.crystal_xen_unstable))),
				vatsOf(ModBlocks.brew_vat_lead, ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.lead_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		// 7. 古法百草陶瓮酒（砖酒缸）
		addCatalogVatBrew(list, "古法百草陶瓮酒",
				fluidList(Fluids.WATER, fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(flowerStack(EnumFlowerType.FOXGLOVE), safeItem(ModItems.pill_herbal))),
				vatsOf(ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.brick_1d"),
				tr("mnga.brew.vat_nei.note.brick_stone"));

		// 8. 镉柳净辐青酿（铅酒桶）
		addCatalogVatBrew(list, "镉柳净辐青酿",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(ModItems.plant_item != null ? new ItemStack(ModItems.plant_item, 1, EnumPlantType.MUSTARDWILLOW.ordinal()) : null,
								flowerStack(EnumFlowerType.CD0))),
				vatsOf(ModBlocks.brew_vat_lead),
				tr("mnga.brew.vat_nei.sum.lead_1d"),
				tr("mnga.brew.vat_nei.note.lead_shield"));

		// ==================== 第三部分：其余 5 款传奇 / 彩蛋酒 ====================

		addCatalogVatBrew(list, "翡翠飞叶苦艾酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(stackList(flowerStack(EnumFlowerType.WEED))),
				vatsOf(ModBlocks.brew_vat_brick, ModBlocks.brew_vat_ice),
				tr("mnga.brew.vat_nei.sum.brick_ice_1d"),
				tr("mnga.brew.vat_nei.note.pharma_auto"));

		addCatalogVatBrew(list, "废土烟枪重泥煤",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(flowerStack(EnumFlowerType.TOBACCO),
								ModItems.plant_item != null ? new ItemStack(ModItems.plant_item, 1, EnumPlantType.TOBACCO.ordinal()) : null,
								safeItem(ModItems.cigarette)),
						stackList(safeBlock(com.hbm.blocks.ModBlocks.mush)),
						oakOrCharcoal),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_oak"));

		addCatalogVatBrew(list, "切尔诺贝利之泪",
				fluidList(Fluids.HEAVYWATER, Fluids.HEAVYWATER_HOT, fluidOf(ModFluids.XEN_ESSENCE)),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(ModItems.powder_cobalt), safeItem(ModItems.powder_uranium), safeItem(ModItems.powder_plutonium))),
				vatsOf(ModBlocks.brew_vat_lead),
				tr("mnga.brew.vat_nei.sum.lead_1d"),
				tr("mnga.brew.vat_nei.note.lead_gamma"));

		addCatalogVatBrew(list, "冰冰冰",
				fluidList(Fluids.WATER),
				Arrays.<List<ItemStack>>asList(stackList(safeItem(com.makentmgreatagain.init.ModItems.meth_pill))),
				vatsOf(ModBlocks.brew_vat_ice, ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		addCatalogVatBrew(list, "曼巴特调 · 24号",
				fluidList(Fluids.WATER, Fluids.MUG, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(com.makentmgreatagain.init.ModItems.ingot_helicopter),
								safeItem(com.makentmgreatagain.init.ModItems.nugget_helicopter)),
						stackList(safeItem(ModItems.coffee), safeItem(ModItems.bottle_nuka), safeItem(ModItems.bottle_quantum))),
				vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_lead),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		// ==================== 第四部分：6 款路线 / 器皿代表酒 ====================

		addCatalogVatBrew(list, "木桶精酿果酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.apple), new ItemStack(Items.melon), new ItemStack(Items.sugar))),
				vatsOf(ModBlocks.brew_vat_wood),
				tr("mnga.brew.vat_nei.sum.wood_1d"),
				tr("mnga.brew.vat_nei.note.wood_oak"));

		addCatalogVatBrew(list, "铜釜脱硫烈酒",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat), new ItemStack(Items.potato))),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_copper"));

		addCatalogVatBrew(list, "石瓮草本药酒",
				fluidList(Fluids.WATER, fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.nether_wart), new ItemStack(Items.golden_carrot), safeItem(ModItems.pill_herbal))),
				vatsOf(ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.brick_1d"),
				tr("mnga.brew.vat_nei.note.brick_stone"));

		addCatalogVatBrew(list, "铅盾净酿酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(ModItems.radaway), safeItem(ModItems.radx), new ItemStack(Items.nether_wart))),
				vatsOf(ModBlocks.brew_vat_lead),
				tr("mnga.brew.vat_nei.sum.lead_1d"),
				tr("mnga.brew.vat_nei.note.lead_shield"));

		addCatalogVatBrew(list, "冰窖冷萃酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.apple), safeItem(ModItems.lemon), new ItemStack(Items.sugar))),
				vatsOf(ModBlocks.brew_vat_ice),
				tr("mnga.brew.vat_nei.sum.ice_1d"),
				tr("mnga.brew.vat_nei.note.ice_cold"));

		addCatalogVatBrew(list, "醒神清露",
				fluidList(Fluids.WATER, fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY),
						fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.apple), new ItemStack(Items.wheat), new ItemStack(Items.sugar))),
				vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_ice),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		// ==================== 第五部分：15 款桶内窖藏陈化酒 ====================

		ItemStack sampleBaseBottle = BrewCatalog.createTabIconBottle();
		if(sampleBaseBottle == null) sampleBaseBottle = ItemIndustrialBottle.createEmpty(1);

		addCatalogVatCellar(list, "深水工程酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(fluidIcon(Fluids.WATER, 1000), new ItemStack(Items.water_bucket))),
				allVats(), null);

		addCatalogVatCellar(list, "压窖保命酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.bedrock)), stackList(safeBlock(Blocks.obsidian))),
				allVats(), null);

		addCatalogVatCellar(list, "稳态隔绝酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.end_stone), safeBlock(Blocks.ender_chest))),
				allVats(), null);

		addCatalogVatCellar(list, "金窖保养酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.gold_block), safeBlock(Blocks.diamond_block), safeBlock(Blocks.emerald_block)),
						stackList(safeBlock(Blocks.bookshelf))),
				allVats(), null);

		addCatalogVatCellar(list, "催产菌酿", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.mycelium), safeBlock(Blocks.red_mushroom), safeBlock(Blocks.brown_mushroom))),
				allVats(), null);

		addCatalogVatCellar(list, "核池冷酿", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.ice), safeBlock(Blocks.packed_ice))),
				vatsOf(ModBlocks.brew_vat_ice, ModBlocks.brew_vat_lead, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_wood),
				gammaCatalystList());

		addCatalogVatCellar(list, "工坊催产酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.furnace), safeBlock(Blocks.netherrack), new ItemStack(Items.lava_bucket))),
				vatsOf(ModBlocks.brew_vat_netherrack, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_wood, ModBlocks.brew_vat_lead),
				null);

		addCatalogVatCellar(list, "机房充能酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.redstone_block))),
				allVats(), null);

		addCatalogVatCellar(list, "清肺排毒酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(com.hbm.blocks.ModBlocks.block_lead),
								safeBlock(com.hbm.blocks.ModBlocks.brick_concrete),
								safeBlock(Blocks.stonebrick))),
				vatsOf(ModBlocks.brew_vat_lead, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_wood, ModBlocks.brew_vat_netherrack),
				gammaCatalystList());

		addCatalogVatCellar(list, "拆迁工兵酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.iron_block), safeBlock(Blocks.anvil), safeBlock(Blocks.crafting_table))),
				allVats(), null);

		addCatalogVatCellar(list, "高空施工酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.glass), new ItemStack(Items.feather))),
				allVats(), null);

		addCatalogVatCellar(list, "防爆工兵酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.obsidian)), stackList(safeBlock(Blocks.tnt))),
				allVats(), null);

		addCatalogVatCellar(list, "天然起泡酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.planks), safeBlock(Blocks.log))),
				vatsOf(ModBlocks.brew_vat_ice, ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick),
				null);

		addCatalogVatCellar(list, "陈年老醋", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.stonebrick), safeBlock(Blocks.stone))),
				vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_netherrack, ModBlocks.brew_vat_lead, ModBlocks.brew_vat_brick),
				null);

		addCatalogVatCellar(list, "三十年镇窖老酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.log), safeBlock(Blocks.bookshelf), safeBlock(Blocks.stonebrick))),
				allVats(), null);

		// ==================== 第六部分：23 款国内外知名名酒 ====================

		addCatalogVatBrew(list, "飞天茅台",
				fluidList(fluidOf(ModFluids.GRAIN_SPIRIT), fluidOf(ModFluids.MALT_WORT)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.maotai"));

		addCatalogVatBrew(list, "茅台王子酒",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.maotai"));

		addCatalogVatBrew(list, "茅台迎宾酒",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.maotai"));

		addCatalogVatBrew(list, "茅台镇老酒",
				fluidList(Fluids.ETHANOL, Fluids.WATER, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.maotai"));

		addCatalogVatBrew(list, "飞大茅台",
				fluidList(Fluids.WATER, Fluids.ETHANOL, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.maotai"));

		addCatalogVatBrew(list, "五粮液",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat)),
						stackList(new ItemStack(Items.potato), new ItemStack(Items.baked_potato))),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_copper"));

		addCatalogVatBrew(list, "汾酒",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat)),
						stackList(safeBlock(Blocks.yellow_flower))),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_copper"));

		addCatalogVatBrew(list, "绍兴女儿红",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				vatsOf(ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.brick_1d"),
				tr("mnga.brew.vat_nei.note.brick_stone"));

		addCatalogVatBrew(list, "桂花陈酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.yellow_flower), new ItemStack(Blocks.double_plant, 1, 0)),
						sweetList),
				vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_ice),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		addCatalogVatBrew(list, "草原奶酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL, fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(milkList, sweetList),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.milk_ok"));

		addCatalogVatBrew(list, "日本清酒",
				fluidList(Fluids.WATER, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat)),
						stackList(new ItemStack(Items.snowball))),
				vatsOf(ModBlocks.brew_vat_ice, ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.ice_1d"),
				tr("mnga.brew.vat_nei.note.ice_sake"));

		addCatalogVatBrew(list, "梅酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.apple)), sweetList),
				vatsOf(ModBlocks.brew_vat_brick, ModBlocks.brew_vat_ice),
				tr("mnga.brew.vat_nei.sum.brick_ice_1d"),
				tr("mnga.brew.vat_nei.note.umeshu_no_oak"));

		addCatalogVatBrew(list, "真露烧酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL, fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.potato), new ItemStack(Items.baked_potato)),
						stackList(new ItemStack(Items.coal, 1, 1))),
				vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_ice),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		addCatalogVatBrew(list, "俄罗斯伏特加",
				fluidList(Fluids.ETHANOL, fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.potato), new ItemStack(Items.baked_potato)),
						stackList(new ItemStack(Items.snowball), safeBlock(Blocks.ice), safeBlock(Blocks.packed_ice))),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_ice"));

		addCatalogVatBrew(list, "干邑白兰地",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.apple), new ItemStack(Items.golden_apple))),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_copper"));

		addCatalogVatBrew(list, "伦敦干金酒",
				fluidList(Fluids.ETHANOL, Fluids.WATER, fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Blocks.sapling, 1, 1))),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_copper"));

		addCatalogVatBrew(list, "野格利口酒",
				fluidList(Fluids.ETHANOL, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Blocks.tallgrass, 1, 2), safeBlock(Blocks.red_flower)),
						sweetList),
				vatsOf(ModBlocks.brew_vat_brick, ModBlocks.brew_vat_wood, ModBlocks.brew_vat_ice),
				tr("mnga.brew.vat_nei.sum.brick_1d"),
				tr("mnga.brew.vat_nei.note.pharma_auto"));

		addCatalogVatBrew(list, "慕尼黑黑啤",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), cocoaList),
				vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_ice),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		addCatalogVatBrew(list, "百利甜酒",
				fluidList(Fluids.ETHANOL, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(milkList, cocoaList),
				vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.wood_brick_1d"),
				tr("mnga.brew.vat_nei.note.milk_ok"));

		addCatalogVatBrew(list, "龙舌兰酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL, fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.cactus))),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_copper"));

		addCatalogVatBrew(list, "黑朗姆酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL, fluidOf(ModFluids.NUKA_SYRUP), fluidOf(ModFluids.NUKA_DISTILLATE)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.reeds)), sweetList),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_copper"));

		addCatalogVatBrew(list, "波本威士忌",
				fluidList(Fluids.ETHANOL, Fluids.WATER, fluidOf(ModFluids.NUKA_DISTILLATE)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), oakOrCharcoal),
				vatsOf(ModBlocks.brew_vat_netherrack),
				tr("mnga.brew.vat_nei.sum.nether_half"),
				tr("mnga.brew.vat_nei.note.nether_oak"));

		addCatalogVatBrew(list, "扎啤",
				fluidList(Fluids.ESTRADIOL != null ? Fluids.ESTRADIOL : Fluids.WATER),
				Arrays.<List<ItemStack>>asList(sweetList, stackList(new ItemStack(Items.dye, 1, 5))),
				vatsOf(ModBlocks.brew_vat_ice, ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick),
				tr("mnga.brew.vat_nei.sum.ice_1d"),
				tr("mnga.brew.vat_nei.note.general_ferment"));

		ItemStack cannedFried = ModItems.canned_conserve != null
				? new ItemStack(ModItems.canned_conserve, 1, ItemConserve.EnumFoodType.FRIED.ordinal()) : null;
		addCatalogVatBrew(list, "9号套餐",
				fluidList(Fluids.HOTOIL, Fluids.HOTOIL_DS),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.cooked_chicken)),
						stackList(safeItem(ModItems.nugget)),
						stackList(cannedFried),
						sweetList),
				allVats(),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.big_smoke"));

		addCatalogVatBrew(list, "铀子厨特调",
				fluidList(Fluids.SLOP),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(ModItems.billet_uranium)),
						stackList(safeItem(ModItems.pellet_charged)),
						stackList(new ItemStack(Items.iron_sword))),
				allVats(),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.yuzusoft"));

		addCatalogVatBrew(list, "无水乙醇",
				fluidList(Fluids.ETHANOL),
				null,
				allVats(),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.anhydrous_ethanol"));

		ItemStack depletedLeadPellet = ModItems.pellet_rtg_depleted != null
				? new ItemStack(ModItems.pellet_rtg_depleted, 1,
						com.hbm.items.machine.ItemRTGPelletDepleted.DepletedRTGMaterial.LEAD.ordinal()) : null;
		addCatalogVatBrew(list, "快速衰变",
				fluidList(ModFluids.TRANSURANIC_WASTE_MIX.type, ModFluids.DECAY_MUON_VAPOR.type),
				Arrays.<List<ItemStack>>asList(
						stackList(
								safeItem(com.makentmgreatagain.init.ModItems.pellet_tc388),
								safeItem(ModItems.pellet_rtg_americium),
								safeItem(ModItems.pellet_rtg_radium),
								depletedLeadPellet,
								safeItem(com.makentmgreatagain.init.ModItems.tachyon_capsule))),
				allVats(),
				tr("mnga.brew.vat_nei.sum.any_1d"),
				tr("mnga.brew.vat_nei.note.rapid_decay"));

		return list;
	}

	private static VatEntry buildVatOverview(String title, String summary, String[] tooltip,
			List<ItemStack> fluidOptions, List<ItemStack> ingOptions, List<ItemStack> vatBlocks,
			int routeId, double tempC, FluidType sampleFluid, ItemStack[] sampleIngs, ItemStack sampleCatalyst) {
		List<Object> inputs = new ArrayList<Object>(3);
		if(!fluidOptions.isEmpty()) inputs.add(fluidOptions);
		if(!ingOptions.isEmpty()) inputs.add(ingOptions);
		inputs.add(emptyBottleList());

		BrewData sample = BrewEngine.evaluate(sampleFluid, sampleIngs, sampleCatalyst,
				routeId, tempC, tempC, 1, "", "酒窖自然酿", 1, 1L);
		List<ItemStack> outs = outputsOf(ItemIndustrialBottle.createFilled(sample));

		return new VatEntry(title, summary, tooltip, inputs, vatBlocks, null, outs, null, false);
	}

	private static void addCatalogVatBrew(List<VatEntry> list, String autoName,
			List<ItemStack> fluidOptions, List<List<ItemStack>> ingGroups, List<ItemStack> vatBlocks,
			String summary, String note) {
		BrewCatalog.CatalogEntry ce = BrewCatalog.findByAutoName(autoName);
		if(ce == null) return;
		ItemStack outBottle = ce.createStack(com.makentmgreatagain.init.ModItems.industrial_bottle);
		if(outBottle == null) return;

		List<Object> inputs = new ArrayList<Object>(5);
		if(fluidOptions != null && !fluidOptions.isEmpty()) inputs.add(fluidOptions);
		if(ingGroups != null) {
			for(List<ItemStack> g : ingGroups) {
				if(g != null && !g.isEmpty()) inputs.add(g);
			}
		}
		inputs.add(emptyBottleList());

		List<String> tip = new ArrayList<String>(4);
		tip.add(EnumChatFormatting.GOLD + BrewLocalization.localizeAutoName(autoName));
		tip.add(EnumChatFormatting.YELLOW + summary);
		if(note != null && note.length() > 0) {
			tip.add(EnumChatFormatting.GRAY + note);
		}
		tip.add(EnumChatFormatting.DARK_AQUA + tr("mnga.brew.vat_nei.op_short"));

		list.add(new VatEntry(autoName, summary, tip.toArray(new String[tip.size()]),
				inputs, vatBlocks, null, outputsOf(outBottle), autoName, false));
	}

	private static void addCatalogVatCellar(List<VatEntry> list, String autoName,
			ItemStack baseBottle, List<List<ItemStack>> envGroups,
			List<ItemStack> vatBlocks, List<ItemStack> extraOptions) {
		BrewCatalog.CatalogEntry ce = BrewCatalog.findByAutoName(autoName);
		if(ce == null) return;
		ItemStack outBottle = ce.createStack(com.makentmgreatagain.init.ModItems.industrial_bottle);
		if(outBottle == null) return;

		List<Object> inputs = new ArrayList<Object>(4);
		if(baseBottle != null && baseBottle.getItem() != null) inputs.add(baseBottle);
		if(envGroups != null) {
			for(List<ItemStack> g : envGroups) {
				if(g != null && !g.isEmpty()) inputs.add(g);
			}
		}

		String[] tip = new String[] {
				EnumChatFormatting.LIGHT_PURPLE + BrewLocalization.localizeAutoName(autoName),
				EnumChatFormatting.YELLOW + trf("mnga.brew.label.guide", tr(ce.guideLangKey)),
				EnumChatFormatting.GRAY + tr("mnga.brew.vat_nei.cellar_tip1"),
				EnumChatFormatting.DARK_AQUA + tr("mnga.brew.vat_nei.cellar_tip2")
		};
		list.add(new VatEntry(autoName, tr(ce.dialLangKey), tip, inputs, vatBlocks, extraOptions,
				outputsOf(outBottle), autoName, true));
	}

	/* ---- 动态 U 键：自由桶酿风味速览 ---- */

	private static VatEntry buildDynamicFluidEntry(FluidType ft) {
		FluidProfile fp = BrewRegistry.resolveFluid(ft);
		int route = fp.cherenkov ? BrewData.ROUTE_NUCLEAR
				: (fp.baseAbv >= 28.0F ? BrewData.ROUTE_DISTILL : BrewData.ROUTE_CRAFT);
		double temp = route == BrewData.ROUTE_NUCLEAR ? 135.0D : (route == BrewData.ROUTE_DISTILL ? 112.0D : 75.0D);
		List<ItemStack> vats = route == BrewData.ROUTE_NUCLEAR ? vatsOf(ModBlocks.brew_vat_lead)
				: (route == BrewData.ROUTE_DISTILL ? vatsOf(ModBlocks.brew_vat_netherrack)
						: vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_ice));

		BrewData preview = BrewEngine.evaluate(ft, new ItemStack[3], null,
				route, temp, temp, 1, "", "酒桶参考", 1, 1L);

		List<Object> inputs = new ArrayList<Object>(2);
		inputs.add(fluidIcon(ft, TileEntityBrewVat.BOTTLE_MB));
		inputs.add(emptyBottleList());

		String tagLoc = BrewLocalization.localizeTag(fp.tag);
		String summary = trf("mnga.brew.nei.dyn.fluid.dial", String.format(Locale.ROOT, "%.0f", fp.baseAbv), tagLoc);
		List<String> tip = new ArrayList<String>();
		tip.add(EnumChatFormatting.AQUA + trf("mnga.brew.nei.dyn.fluid.title", ft.getLocalizedName()));
		tip.add(EnumChatFormatting.GRAY + trf("mnga.brew.nei.dyn.fluid.abv_tag",
				String.format(Locale.ROOT, "%.1f", fp.baseAbv), tagLoc));
		tip.add(EnumChatFormatting.GRAY + trf("mnga.brew.label.radar", fp.sweet, fp.sour, fp.bitter, fp.spicy));
		if(fp.cleanseRad > 0.0F) tip.add(EnumChatFormatting.GREEN + trf("mnga.brew.nei.dyn.cleanse", String.format(Locale.ROOT, "%.0f", fp.cleanseRad)));
		if(fp.radAdd > 0.0F) tip.add(EnumChatFormatting.YELLOW + trf("mnga.brew.nei.dyn.rad", String.format(Locale.ROOT, "%.1f", fp.radAdd)));
		if(fp.xpBonus > 0) tip.add(EnumChatFormatting.GREEN + trf("mnga.brew.nei.dyn.xp", fp.xpBonus));
		if(fp.potionId >= 0) tip.add(EnumChatFormatting.LIGHT_PURPLE + trf("mnga.brew.nei.dyn.effect", getPotionName(fp.potionId)));
		tip.add(EnumChatFormatting.DARK_AQUA + tr("mnga.brew.vat_nei.dyn_hint"));

		return new VatEntry(tr("mnga.brew.nei.dyn.fluid.card"), summary, tip.toArray(new String[tip.size()]),
				inputs, vats, null, outputsOf(ItemIndustrialBottle.createFilled(preview)), null, false);
	}

	private static VatEntry buildDynamicIngredientEntry(ItemStack stack) {
		ItemStack single = stack.copy();
		single.stackSize = 1;
		IngredientProfile ip = BrewRegistry.resolveIngredient(single);
		if(ip == null) return null;

		int route;
		double temp;
		List<ItemStack> vats;
		switch(ip.category) {
		case BrewRegistry.CAT_HERB:
			route = BrewData.ROUTE_PHARMA;
			temp = 92.0D;
			vats = vatsOf(ModBlocks.brew_vat_brick, ModBlocks.brew_vat_lead);
			break;
		case BrewRegistry.CAT_NUCLEAR:
			route = BrewData.ROUTE_NUCLEAR;
			temp = 135.0D;
			vats = vatsOf(ModBlocks.brew_vat_lead);
			break;
		default:
			route = BrewData.ROUTE_CRAFT;
			temp = 75.0D;
			vats = vatsOf(ModBlocks.brew_vat_wood, ModBlocks.brew_vat_brick, ModBlocks.brew_vat_ice, ModBlocks.brew_vat_netherrack);
			break;
		}

		BrewData preview = BrewEngine.evaluate(Fluids.WATER, new ItemStack[] { single }, null,
				route, temp, temp, 1, "", "酒桶参考", 1, 1L);

		List<Object> inputs = new ArrayList<Object>(3);
		inputs.add(fluidIcon(Fluids.WATER, TileEntityBrewVat.BOTTLE_MB));
		inputs.add(single);
		inputs.add(emptyBottleList());

		String sign = ip.abvDelta >= 0 ? "+" : "";
		String tagLoc = BrewLocalization.localizeTag(ip.tag);
		String summary = trf("mnga.brew.nei.dyn.ing.dial", sign + String.format(Locale.ROOT, "%.0f", ip.abvDelta), tagLoc);
		List<String> tip = new ArrayList<String>();
		tip.add(EnumChatFormatting.GOLD + trf("mnga.brew.nei.dyn.ing.title", single.getDisplayName()));
		tip.add(EnumChatFormatting.GRAY + trf("mnga.brew.nei.dyn.ing.profile",
				String.format(Locale.ROOT, "%+d", ip.sweet),
				String.format(Locale.ROOT, "%+d", ip.sour),
				String.format(Locale.ROOT, "%+d", ip.bitter),
				String.format(Locale.ROOT, "%+d", ip.spicy)));
		if(ip.cleanseRad > 0.0F) tip.add(EnumChatFormatting.GREEN + trf("mnga.brew.nei.dyn.cleanse", String.format(Locale.ROOT, "%.0f", ip.cleanseRad)));
		if(ip.radAdd > 0.0F) tip.add(EnumChatFormatting.YELLOW + trf("mnga.brew.nei.dyn.rad", String.format(Locale.ROOT, "%.1f", ip.radAdd)));
		if(ip.xpBonus > 0) tip.add(EnumChatFormatting.GREEN + trf("mnga.brew.nei.dyn.xp", ip.xpBonus));
		if(ip.potionId >= 0) tip.add(EnumChatFormatting.LIGHT_PURPLE + trf("mnga.brew.nei.dyn.effect", getPotionName(ip.potionId)));
		tip.add(EnumChatFormatting.DARK_AQUA + tr("mnga.brew.vat_nei.dyn_hint"));

		return new VatEntry(tr("mnga.brew.nei.dyn.ing.card"), summary, tip.toArray(new String[tip.size()]),
				inputs, vats, null, outputsOf(ItemIndustrialBottle.createFilled(preview)), null, false);
	}

	/* ---- 查询与匹配 ---- */

	private static boolean isVatBlock(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		Item it = stack.getItem();
		return it == Item.getItemFromBlock(ModBlocks.brew_vat_wood)
				|| it == Item.getItemFromBlock(ModBlocks.brew_vat_brick)
				|| it == Item.getItemFromBlock(ModBlocks.brew_vat_lead)
				|| it == Item.getItemFromBlock(ModBlocks.brew_vat_ice)
				|| it == Item.getItemFromBlock(ModBlocks.brew_vat_netherrack);
	}

	private static boolean isFluidIcon(ItemStack stack) {
		return stack != null && stack.getItem() == ModItems.fluid_icon;
	}

	private static boolean isBottleItem(ItemStack stack) {
		return stack != null && stack.getItem() instanceof ItemIndustrialBottle;
	}

	private static boolean matchesStack(ItemStack target, ItemStack query) {
		if(target == null || query == null) return false;
		if(isFluidIcon(target) && isFluidIcon(query)) {
			return target.getItemDamage() == query.getItemDamage();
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

	private static boolean vatListContains(List<ItemStack> vats, ItemStack query) {
		if(vats == null || query == null) return false;
		for(int i = 0; i < vats.size(); i++) {
			if(matchesStack(vats.get(i), query)) return true;
		}
		return false;
	}

	private static boolean entryProduces(VatEntry e, ItemStack query) {
		if(isBottleItem(query)) {
			if(ItemIndustrialBottle.isFilled(query)) {
				BrewData data = BrewData.fromStack(query);
				if(data != null && data.autoName != null && data.autoName.length() > 0) {
					return e.signatureName != null && e.signatureName.equals(data.autoName);
				}
			}
			return true;
		}
		for(ItemStack out : e.outputs) {
			if(matchesStack(out, query)) return true;
		}
		return false;
	}

	private static boolean entryConsumes(VatEntry e, ItemStack query) {
		for(Object in : e.inputGroups) {
			if(matchesObject(in, query)) return true;
		}
		if(e.extraOptions != null) {
			for(ItemStack ex : e.extraOptions) {
				if(matchesStack(ex, query)) return true;
			}
		}
		return false;
	}

	private void buildAll() {
		arecipes.clear();
		for(VatEntry e : buildCatalog()) {
			arecipes.add(new VatCachedRecipe(e));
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
		// 对酒桶方块按 R 时不劫持工作台合成配方；只有查酒瓶成品时展示桶酿页
		if(isVatBlock(result)) return;

		List<VatEntry> catalog = buildCatalog();
		for(VatEntry e : catalog) {
			if(entryProduces(e, result)) {
				arecipes.add(new VatCachedRecipe(e));
			}
		}
		if(arecipes.isEmpty() && isBottleItem(result)) {
			for(VatEntry e : catalog) {
				arecipes.add(new VatCachedRecipe(e));
			}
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
		List<VatEntry> catalog = buildCatalog();

		// 对任意酒桶按 U：精准筛出该桶可酿/可陈化的全部配方
		if(isVatBlock(ingredient)) {
			for(VatEntry e : catalog) {
				if(vatListContains(e.vatBlocks, ingredient)) {
					arecipes.add(new VatCachedRecipe(e));
				}
			}
			return;
		}

		for(VatEntry e : catalog) {
			if(entryConsumes(e, ingredient)) {
				arecipes.add(new VatCachedRecipe(e));
			}
		}

		if(isFluidIcon(ingredient)) {
			FluidType ft = Fluids.fromID(ingredient.getItemDamage());
			if(BrewRegistry.hasExplicitFluid(ft)) {
				arecipes.add(new VatCachedRecipe(buildDynamicFluidEntry(ft)));
			}
		} else if(BrewRegistry.hasExplicitIngredient(ingredient)) {
			VatEntry dyn = buildDynamicIngredientEntry(ingredient);
			if(dyn != null) arecipes.add(new VatCachedRecipe(dyn));
		}
	}

	/* ---- 渲染与悬浮提示 ---- */

	@Override
	public String getRecipeName() {
		return tr("mnga.brew.vat_nei.title");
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
		VatCachedRecipe rec = (VatCachedRecipe) this.arecipes.get(recipe);

		for(PositionedStack pos : rec.input) drawSlot(pos.relx, pos.rely);
		for(PositionedStack pos : rec.output) drawSlot(pos.relx, pos.rely);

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
		VatCachedRecipe rec = (VatCachedRecipe) this.arecipes.get(recipe);
		FontRenderer font = Minecraft.getMinecraft().fontRenderer;

		if(rec.entry.summary != null && rec.entry.summary.length() > 0) {
			font.drawString(rec.entry.summary, 6, 57, 0x404040);
		}

		if(rec.entry.isCellar) {
			String rightStr = tr("mnga.brew.vat_nei.cellar_tag");
			font.drawString(rightStr, 164 - font.getStringWidth(rightStr), 57, 0x404040);
		}
	}

	@Override
	public List<String> handleItemTooltip(GuiRecipe gui, ItemStack stack, List<String> currenttip, int recipe) {
		if(recipe >= 0 && recipe < this.arecipes.size() && stack != null) {
			VatCachedRecipe rec = (VatCachedRecipe) this.arecipes.get(recipe);
			if(isVatBlock(stack) && rec.entry.vatTooltip != null) {
				for(String line : rec.entry.vatTooltip) {
					currenttip.add(line);
				}
				com.makentmgreatagain.client.BrewTooltipHelper.formatTooltip(
						currenttip,
						"nei_vat:" + rec.entry.title + ":" + recipe,
						1,
						com.makentmgreatagain.client.BrewTooltipHelper.DEFAULT_MAX_WIDTH_PX);
			}
		}
		return currenttip;
	}

	/* ---- 工具方法 ---- */

	private static FluidType fluidOf(ModFluids.FluidDef def) {
		return (def != null && def.type != null) ? def.type : null;
	}

	private static FluidType fluidOfOrFallback(ModFluids.FluidDef def, FluidType fallback) {
		FluidType ft = fluidOf(def);
		return ft != null ? ft : fallback;
	}

	private static ItemStack fluidIcon(FluidType type, int amount) {
		if(type == null || type == Fluids.NONE || amount <= 0) return null;
		return ItemFluidIcon.make(new FluidStack(type, amount));
	}

	private static List<ItemStack> fluidList(FluidType... types) {
		List<ItemStack> out = new ArrayList<ItemStack>(types.length);
		for(FluidType ft : types) {
			ItemStack icon = fluidIcon(ft, TileEntityBrewVat.BOTTLE_MB);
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

	private static List<ItemStack> outputsOf(ItemStack... items) {
		return stackList(items);
	}

	private static ItemStack safeItem(Item item) {
		return item != null ? new ItemStack(item, 1) : null;
	}

	private static ItemStack safeBlock(Block block) {
		if(block == null) return null;
		Item item = Item.getItemFromBlock(block);
		return item != null ? new ItemStack(item, 1) : null;
	}

	private static List<ItemStack> vatsOf(Block... blocks) {
		List<ItemStack> out = new ArrayList<ItemStack>(blocks.length);
		for(Block b : blocks) {
			ItemStack s = safeBlock(b);
			if(s != null) out.add(s);
		}
		return out;
	}

	private static List<ItemStack> allVats() {
		return vatsOf(
				ModBlocks.brew_vat_wood,
				ModBlocks.brew_vat_brick,
				ModBlocks.brew_vat_lead,
				ModBlocks.brew_vat_ice,
				ModBlocks.brew_vat_netherrack);
	}

	private static ItemStack flowerStack(EnumFlowerType type) {
		return (com.hbm.blocks.ModBlocks.plant_flower != null && type != null)
				? new ItemStack(com.hbm.blocks.ModBlocks.plant_flower, 1, type.ordinal()) : null;
	}

	private static List<ItemStack> emptyBottleList() {
		return stackList(ItemIndustrialBottle.createEmpty(1));
	}

	private static List<ItemStack> oakAgingList() {
		return stackList(
				new ItemStack(Blocks.log, 1, 0),
				new ItemStack(Blocks.planks, 1, 0),
				new ItemStack(Items.coal, 1, 1));
	}

	private static List<ItemStack> charcoalFirstAgingList() {
		return stackList(
				new ItemStack(Items.coal, 1, 1),
				new ItemStack(Blocks.log, 1, 0),
				new ItemStack(Blocks.planks, 1, 0));
	}

	private static List<ItemStack> gammaCatalystList() {
		return stackList(
				safeItem(ModItems.powder_cobalt),
				safeItem(ModItems.powder_uranium),
				safeItem(ModItems.powder_plutonium));
	}

	private static String getPotionName(int potionId) {
		if(potionId < 0 || potionId >= Potion.potionTypes.length || Potion.potionTypes[potionId] == null) {
			return tr("mnga.brew.nei.effect.special");
		}
		return StatCollector.translateToLocal(Potion.potionTypes[potionId].getName());
	}
}
