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
import net.minecraft.potion.Potion;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 工业酿造机（Industrial Brewer）的 NEI 配方页。
 *
 * <p>遵循 HBM 通用 NEI 卡片风格（左输入、中机器+可选顶格陈酿剂/放射源、右成品酒瓶+副产、底行工艺参数），
 * 同时适配自由混酿系统：</p>
 * <ul>
 *   <li>4 张工艺路线总览卡（低温精酿 / 高温精馏 / 药理萃取 / 核子特调），完整呈现各路线副产流体与固体；</li>
 *   <li>6 张经典常规名酒配方卡（隐藏所有奇葩彩蛋配方，保留探索惊喜）；</li>
 *   <li>对任意已注册基底流体或特调原料按 U 键时，动态生成「自由混酿风味卡」，直观展示该原料的度数、风味倾向与主要效果。</li>
 * </ul>
 */
public class IndustrialBrewerHandler extends TemplateRecipeHandler {

	public static final String KEY = "makentmgreatagain.industrial_brewer";

	private static final int MACHINE_X = 75;
	private static final int MACHINE_Y = 31;
	private static final int EXTRA_X = 75;
	private static final int EXTRA_Y = 10;

	/** 单条 NEI 酿造条目定义（纯数据，便于匹配查询与渲染）。 */
	private static final class BrewerEntry {
		final String title;
		final String dialSummary;
		final String[] machineTooltip;
		final List<Object> inputGroups;
		final List<ItemStack> catalystOptions;
		final List<ItemStack> outputs;
		final String signatureName; // 非空时表示具体名酒/藏酒（供 R 键按成品酒名精准反查）
		final boolean isCellar;

		BrewerEntry(String title, String dialSummary, String[] machineTooltip,
				List<Object> inputGroups, List<ItemStack> catalystOptions,
				List<ItemStack> outputs, String signatureName) {
			this(title, dialSummary, machineTooltip, inputGroups, catalystOptions, outputs, signatureName, false);
		}

		BrewerEntry(String title, String dialSummary, String[] machineTooltip,
				List<Object> inputGroups, List<ItemStack> catalystOptions,
				List<ItemStack> outputs, String signatureName, boolean isCellar) {
			this.title = title;
			this.dialSummary = dialSummary;
			this.machineTooltip = machineTooltip;
			this.inputGroups = inputGroups;
			this.catalystOptions = catalystOptions;
			this.outputs = outputs;
			this.signatureName = signatureName;
			this.isCellar = isCellar;
		}
	}

	public class BrewerCachedRecipe extends TemplateRecipeHandler.CachedRecipe {

		public final BrewerEntry entry;
		public final PositionedStack[] input;
		public final PositionedStack[] output;
		public final PositionedStack machine;
		public final PositionedStack extra;
		public final boolean hasExtra;

		public BrewerCachedRecipe(BrewerEntry entry) {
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
			return null;
		}

		@Override
		public List<PositionedStack> getOtherStacks() {
			List<PositionedStack> other = new ArrayList<PositionedStack>(this.output.length + 2);
			other.addAll(Arrays.asList(this.output));
			other.add(this.machine);
			if(this.extra != null) other.add(this.extra);
			return getCycledIngredients(cycleticks / 20, other);
		}
	}

	/* ---- 槽位坐标（与 HBM 通用页一致） ---- */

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

	/* ---- 标准条目构建（4 路线总览 + 8 经典常规名酒；彩蛋配方完全隐藏） ---- */

	private static List<BrewerEntry> buildCatalog() {
		BrewRegistry.init();
		List<BrewerEntry> list = new ArrayList<BrewerEntry>(12);

		// ==================== 第一部分：4 条工艺路线总览 ====================

		// 1. 低温精酿
		list.add(buildRouteEntry(
				tr("mnga.brew.nei.route.craft.title"),
				tr("mnga.brew.nei.route.craft.dial"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.nei.route.craft.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.craft.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.craft.tip2"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.craft.tip3"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.craft.tip4"),
						EnumChatFormatting.AQUA + tr("mnga.brew.nei.route.craft.tip5")
				},
				fluidList(
						fluidOf(ModFluids.MALT_WORT),
						fluidOf(ModFluids.FRUIT_MUST),
						Fluids.WATER,
						Fluids.XPJUICE),
				stackList(
						new ItemStack(Items.wheat),
						new ItemStack(Items.apple),
						new ItemStack(Items.sugar),
						new ItemStack(Items.melon),
						new ItemStack(Items.dye, 1, 3),
						safeItem(ModTarkovFood.get("can_condensed_milk"))),
				oakAgingList(),
				BrewData.ROUTE_CRAFT, 75.0D, 1,
				fluidOfOrFallback(ModFluids.MALT_WORT, Fluids.WATER),
				new ItemStack[] { new ItemStack(Items.wheat), new ItemStack(Items.apple), null },
				new ItemStack(Blocks.log, 1, 0),
				outputsOf(
						fluidIcon(Fluids.CARBONDIOXIDE, 60),
						safeItem(ModItems.biomass))));

		// 2. 高温精馏
		list.add(buildRouteEntry(
				tr("mnga.brew.nei.route.distill.title"),
				tr("mnga.brew.nei.route.distill.dial"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.nei.route.distill.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.distill.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.distill.tip2"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.distill.tip3"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.distill.tip4"),
						EnumChatFormatting.AQUA + tr("mnga.brew.nei.route.distill.tip5")
				},
				fluidList(
						Fluids.ETHANOL,
						fluidOf(ModFluids.MALT_WORT),
						fluidOf(ModFluids.FUSEL_OIL),
						Fluids.SEEDSLURRY),
				stackList(
						new ItemStack(Items.potato),
						new ItemStack(Items.wheat),
						new ItemStack(Items.reeds),
						new ItemStack(Items.sugar),
						new ItemStack(Items.baked_potato)),
				charcoalFirstAgingList(),
				BrewData.ROUTE_DISTILL, 112.0D, 2,
				Fluids.ETHANOL,
				new ItemStack[] { new ItemStack(Items.potato), new ItemStack(Items.wheat), null },
				new ItemStack(Items.coal, 1, 1),
				outputsOf(
						fluidIcon(fluidOf(ModFluids.METHANOL), 60),
						fluidIcon(fluidOf(ModFluids.FUSEL_OIL), 60),
						safeItem(ModItems.biomass))));

		// 3. 药理萃取（搭配石桶/黑曜石窖藏展示）
		list.add(buildRouteEntry(
				tr("mnga.brew.nei.route.pharma.title"),
				tr("mnga.brew.nei.route.pharma.dial"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.nei.route.pharma.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.pharma.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.pharma.tip2"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.pharma.tip3"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.pharma.tip4"),
						EnumChatFormatting.AQUA + tr("mnga.brew.nei.route.pharma.tip5")
				},
				fluidList(
						Fluids.WATER,
						Fluids.ETHANOL,
						fluidOf(ModFluids.NUKA_SYRUP),
						fluidOf(ModFluids.XEN_NECTAR)),
				stackList(
						new ItemStack(Items.nether_wart),
						flowerStack(EnumFlowerType.FOXGLOVE),
						safeItem(ModItems.pill_herbal),
						safeItem(ModItems.radaway),
						safeItem(ModItems.radx),
						new ItemStack(Items.golden_carrot),
						safeItem(ModItems.coffee)),
				stoneAgingList(),
				BrewData.ROUTE_PHARMA, 92.0D, 2,
				Fluids.WATER,
				new ItemStack[] { new ItemStack(Items.nether_wart), new ItemStack(Items.golden_carrot), null },
				new ItemStack(Blocks.stonebrick, 1, 0),
				outputsOf(
						fluidIcon(fluidOf(ModFluids.FUSEL_OIL), 50),
						safeItem(ModItems.powder_fertilizer))));

		// 4. 核子特调
		list.add(buildRouteEntry(
				tr("mnga.brew.nei.route.nuclear.title"),
				tr("mnga.brew.nei.route.nuclear.dial"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.nei.route.nuclear.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.nuclear.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.nuclear.tip2"),
						EnumChatFormatting.YELLOW + tr("mnga.brew.nei.route.nuclear.tip3"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.route.nuclear.tip4"),
						EnumChatFormatting.AQUA + tr("mnga.brew.nei.route.nuclear.tip5")
				},
				fluidList(
						Fluids.HEAVYWATER,
						fluidOf(ModFluids.NUKA_SYRUP),
						fluidOf(ModFluids.XEN_NECTAR),
						Fluids.ETHANOL),
				stackList(
						safeItem(ModItems.bottle_nuka),
						new ItemStack(Items.glowstone_dust),
						new ItemStack(Items.ender_pearl),
						safeItem(ModItems.powder_cobalt),
						safeItem(ModItems.powder_uranium)),
				gammaCatalystList(),
				BrewData.ROUTE_NUCLEAR, 135.0D, 1,
				fluidOfOrFallback(ModFluids.NUKA_SYRUP, Fluids.ETHANOL),
				new ItemStack[] { safeItem(ModItems.bottle_nuka), new ItemStack(Items.glowstone_dust), null },
				safeItem(ModItems.powder_cobalt),
				outputsOf(
						fluidIcon(Fluids.HEAVYWATER, 40),
						fluidIcon(Fluids.COLLOID, 50),
						safeItem(ModItems.niter))));

		// ==================== 第二部分：8 款经典常规名酒配方 ====================

		// 经典 1：波尔多传世红酒
		if(fluidOf(ModFluids.FRUIT_MUST) != null) {
			list.add(buildClassicEntry(
					"波尔多传世红酒",
					tr("mnga.brew.nei.classic.bordeaux.dial"),
					new String[] {
							EnumChatFormatting.GOLD + tr("mnga.brew.nei.classic.bordeaux.tip0"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.bordeaux.tip1"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.bordeaux.tip2")
					},
					fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY)),
					Arrays.<List<ItemStack>>asList(
							stackList(new ItemStack(Items.apple), new ItemStack(Items.golden_apple, 1, 0))),
					oakAgingList(),
					BrewData.ROUTE_CRAFT, 75.0D, 3,
					fluidOf(ModFluids.FRUIT_MUST),
					new ItemStack[] { new ItemStack(Items.apple), null, null },
					new ItemStack(Blocks.log, 1, 0),
					outputsOf(
							fluidIcon(Fluids.CARBONDIOXIDE, 60),
							safeItem(ModItems.biomass))));
		}

		// 经典 2：高地单麦威士忌
		if(fluidOf(ModFluids.MALT_WORT) != null) {
			list.add(buildClassicEntry(
					"高地单麦威士忌",
					tr("mnga.brew.nei.classic.whisky.dial"),
					new String[] {
							EnumChatFormatting.GOLD + tr("mnga.brew.nei.classic.whisky.tip0"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.whisky.tip1"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.whisky.tip2")
					},
					fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
					Arrays.<List<ItemStack>>asList(
							stackList(new ItemStack(Items.wheat), new ItemStack(Items.bread), safeItem(ModTarkovFood.get("bread_baguette")))),
					oakAgingList(),
					BrewData.ROUTE_DISTILL, 112.0D, 3,
					fluidOf(ModFluids.MALT_WORT),
					new ItemStack[] { new ItemStack(Items.wheat), null, null },
					new ItemStack(Blocks.log, 1, 0),
					outputsOf(
							fluidIcon(fluidOf(ModFluids.METHANOL), 60),
							safeItem(ModItems.biomass))));
		}

		// 经典 3：诺文斯克月光私酒
		list.add(buildClassicEntry(
				"诺文斯克月光私酒",
				tr("mnga.brew.nei.classic.moonshine.dial"),
				new String[] {
						EnumChatFormatting.GOLD + tr("mnga.brew.nei.classic.moonshine.tip0"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.moonshine.tip1"),
						EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.moonshine.tip2")
				},
				fluidList(Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.potato), new ItemStack(Items.baked_potato)),
						stackList(new ItemStack(Items.sugar), safeItem(ModTarkovFood.get("pack_sugar")))),
				charcoalFirstAgingList(),
				BrewData.ROUTE_DISTILL, 112.0D, 3,
				Fluids.ETHANOL,
				new ItemStack[] { new ItemStack(Items.potato), new ItemStack(Items.sugar), null },
				new ItemStack(Items.coal, 1, 1),
				outputsOf(
						fluidIcon(fluidOf(ModFluids.FUSEL_OIL), 60),
						safeItem(ModItems.biomass))));

		// 经典 4：废土战地圣水
		if(ModItems.radaway != null) {
			list.add(buildClassicEntry(
					"废土战地圣水",
					tr("mnga.brew.nei.classic.elixir.dial"),
					new String[] {
							EnumChatFormatting.GOLD + tr("mnga.brew.nei.classic.elixir.tip0"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.elixir.tip1"),
							EnumChatFormatting.GREEN + tr("mnga.brew.nei.classic.elixir.tip2")
					},
					fluidList(Fluids.WATER, Fluids.ETHANOL, fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY)),
					Arrays.<List<ItemStack>>asList(
							stackList(new ItemStack(ModItems.radaway)),
							stackList(new ItemStack(Items.golden_apple, 1, 0), new ItemStack(Items.ghast_tear))),
					null,
					BrewData.ROUTE_PHARMA, 92.0D, 2,
					Fluids.WATER,
					new ItemStack[] { new ItemStack(ModItems.radaway), new ItemStack(Items.golden_apple, 1, 0), null },
					null,
					outputsOf(
							fluidIcon(fluidOf(ModFluids.FUSEL_OIL), 50),
							safeItem(ModItems.powder_fertilizer))));
		}

		// 经典 5：量子香槟
		if(ModItems.bottle_quantum != null || ModItems.bottle_sparkle != null) {
			FluidType base = fluidOfOrFallback(ModFluids.NUKA_SYRUP, Fluids.ETHANOL);
			ItemStack nukaSample = ModItems.bottle_quantum != null
					? new ItemStack(ModItems.bottle_quantum) : new ItemStack(ModItems.bottle_sparkle);
			list.add(buildClassicEntry(
					"量子香槟",
					tr("mnga.brew.nei.classic.quantum.dial"),
					new String[] {
							EnumChatFormatting.AQUA + tr("mnga.brew.nei.classic.quantum.tip0"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.quantum.tip1"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.quantum.tip2")
					},
					fluidList(fluidOf(ModFluids.NUKA_SYRUP), fluidOf(ModFluids.NUKA_DISTILLATE), Fluids.ETHANOL),
					Arrays.<List<ItemStack>>asList(
							stackList(safeItem(ModItems.bottle_quantum), safeItem(ModItems.bottle_sparkle)),
							stackList(new ItemStack(Items.sugar), new ItemStack(Items.glowstone_dust), safeItem(ModTarkovFood.get("pack_sugar")))),
					null,
					BrewData.ROUTE_CRAFT, 75.0D, 1,
					base,
					new ItemStack[] { nukaSample, new ItemStack(Items.sugar), null },
					null,
					outputsOf(
							fluidIcon(Fluids.CARBONDIOXIDE, 60),
							safeItem(ModItems.biomass))));
		}

		// 经典 6：异星暮光甘露
		if(fluidOf(ModFluids.XEN_NECTAR) != null && com.makentmgreatagain.init.ModItems.crystal_xen != null) {
			list.add(buildClassicEntry(
					"异星暮光甘露",
					tr("mnga.brew.nei.classic.xen.dial"),
					new String[] {
							EnumChatFormatting.LIGHT_PURPLE + tr("mnga.brew.nei.classic.xen.tip0"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.xen.tip1"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.xen.tip2")
					},
					fluidList(fluidOf(ModFluids.XEN_NECTAR), fluidOf(ModFluids.XEN_ESSENCE)),
					Arrays.<List<ItemStack>>asList(
							stackList(
									safeItem(com.makentmgreatagain.init.ModItems.crystal_xen),
									safeItem(com.makentmgreatagain.init.ModItems.crystal_xen_unstable))),
					null,
					BrewData.ROUTE_NUCLEAR, 135.0D, 3,
					fluidOf(ModFluids.XEN_NECTAR),
					new ItemStack[] { new ItemStack(com.makentmgreatagain.init.ModItems.crystal_xen), null, null },
					null,
					outputsOf(
							fluidIcon(Fluids.HEAVYWATER, 40),
							safeItem(ModItems.niter))));
		}

		// 经典 7：古法百草陶瓮酒（展示 HBM 草药 + 石桶/黑曜石窖藏）
		if(com.hbm.blocks.ModBlocks.plant_flower != null || ModItems.pill_herbal != null) {
			ItemStack herbSample = com.hbm.blocks.ModBlocks.plant_flower != null
					? flowerStack(EnumFlowerType.FOXGLOVE) : new ItemStack(ModItems.pill_herbal);
			list.add(buildClassicEntry(
					"古法百草陶瓮酒",
					tr("mnga.brew.nei.classic.herbal.dial"),
					new String[] {
							EnumChatFormatting.GREEN + tr("mnga.brew.nei.classic.herbal.tip0"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.herbal.tip1"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.herbal.tip2")
					},
					fluidList(Fluids.WATER, fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.ETHANOL),
					Arrays.<List<ItemStack>>asList(
							stackList(flowerStack(EnumFlowerType.FOXGLOVE), safeItem(ModItems.pill_herbal))),
					stoneAgingList(),
					BrewData.ROUTE_PHARMA, 92.0D, 3,
					Fluids.WATER,
					new ItemStack[] { herbSample, null, null },
					new ItemStack(Blocks.obsidian, 1, 0),
					outputsOf(
							fluidIcon(fluidOf(ModFluids.FUSEL_OIL), 50),
							safeItem(ModItems.powder_fertilizer))));
		}

		// 经典 8：镉柳净辐青酿（展示富集镉的芥子柳 + 铅盾/钢桶净酿）
		if(ModItems.plant_item != null) {
			ItemStack willowLeaf = new ItemStack(ModItems.plant_item, 1, EnumPlantType.MUSTARDWILLOW.ordinal());
			list.add(buildClassicEntry(
					"镉柳净辐青酿",
					tr("mnga.brew.nei.classic.willow.dial"),
					new String[] {
							EnumChatFormatting.AQUA + tr("mnga.brew.nei.classic.willow.tip0"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.willow.tip1"),
							EnumChatFormatting.GRAY + tr("mnga.brew.nei.classic.willow.tip2"),
							EnumChatFormatting.GREEN + tr("mnga.brew.nei.classic.willow.tip3")
					},
					fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER, Fluids.ETHANOL),
					Arrays.<List<ItemStack>>asList(
							stackList(willowLeaf, flowerStack(EnumFlowerType.CD0))),
					leadAgingList(),
					BrewData.ROUTE_PHARMA, 92.0D, 2,
					fluidOfOrFallback(ModFluids.MALT_WORT, Fluids.WATER),
					new ItemStack[] { willowLeaf, null, null },
					safeBlock(com.hbm.blocks.ModBlocks.barrel_steel),
					outputsOf(
							fluidIcon(fluidOf(ModFluids.FUSEL_OIL), 50),
							safeItem(ModItems.powder_fertilizer))));
		}

		// ==================== 第三部分：其余 26 款创造目录藏酒（名酒/器皿/暗窖陈化） ====================
		appendCatalogGuideEntries(list);

		return list;
	}

	private static void appendCatalogGuideEntries(List<BrewerEntry> list) {
		ItemStack sampleBaseBottle = BrewCatalog.createTabIconBottle();
		if(sampleBaseBottle == null) sampleBaseBottle = ItemIndustrialBottle.createEmpty(1);

		// 其余 5 款安全传奇 / 彩蛋酒
		addCatalogBrewEntry(list, "翡翠飞叶苦艾酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(flowerStack(EnumFlowerType.WEED))),
				mergeLists(stoneAgingList(), cryoAgingList()));

		addCatalogBrewEntry(list, "废土烟枪重泥煤",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(flowerStack(EnumFlowerType.TOBACCO),
								ModItems.plant_item != null ? new ItemStack(ModItems.plant_item, 1, EnumPlantType.TOBACCO.ordinal()) : null,
								safeItem(ModItems.cigarette)),
						stackList(safeBlock(com.hbm.blocks.ModBlocks.mush))),
				oakAgingList());

		addCatalogBrewEntry(list, "切尔诺贝利之泪",
				fluidList(Fluids.HEAVYWATER, Fluids.HEAVYWATER_HOT),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(ModItems.powder_cobalt), safeItem(ModItems.powder_uranium), safeItem(ModItems.powder_plutonium))),
				gammaCatalystList());

		addCatalogBrewEntry(list, "冰冰冰",
				fluidList(Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(com.makentmgreatagain.init.ModItems.meth_pill))),
				null);

		addCatalogBrewEntry(list, "曼巴特调 · 24号",
				fluidList(Fluids.WATER, Fluids.MUG, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(com.makentmgreatagain.init.ModItems.ingot_helicopter),
								safeItem(com.makentmgreatagain.init.ModItems.nugget_helicopter)),
						stackList(safeItem(ModItems.coffee), safeItem(ModItems.bottle_nuka), safeItem(ModItems.bottle_quantum))),
				null);

		// 6 款路线 / 器皿 / 特殊事件代表酒
		addCatalogBrewEntry(list, "木桶精酿果酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.apple), new ItemStack(Items.melon), new ItemStack(Items.sugar))),
				oakAgingList());

		addCatalogBrewEntry(list, "铜釜脱硫烈酒",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat), new ItemStack(Items.potato))),
				copperAgingList());

		addCatalogBrewEntry(list, "石瓮草本药酒",
				fluidList(Fluids.WATER, fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.nether_wart), new ItemStack(Items.golden_carrot), safeItem(ModItems.pill_herbal))),
				stoneAgingList());

		addCatalogBrewEntry(list, "铅盾净酿酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(ModItems.radaway), safeItem(ModItems.radx), new ItemStack(Items.nether_wart))),
				leadAgingList());

		addCatalogBrewEntry(list, "冰窖冷萃酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.apple), safeItem(ModItems.lemon), new ItemStack(Items.sugar))),
				cryoAgingList());

		addCatalogBrewEntry(list, "醒神清露",
				fluidList(Fluids.WATER, fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY),
						fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.apple), new ItemStack(Items.wheat), new ItemStack(Items.sugar))),
				null);

		// 12 款 HBM 暗窖隐藏地窖酒
		addCatalogCellarEntry(list, "深水工程酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(fluidIcon(Fluids.WATER, 1000), new ItemStack(Items.water_bucket))),
				null);

		addCatalogCellarEntry(list, "压窖保命酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.bedrock)),
						stackList(safeBlock(Blocks.obsidian))),
				null);

		addCatalogCellarEntry(list, "稳态隔绝酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.end_stone), safeBlock(Blocks.ender_chest))),
				null);

		addCatalogCellarEntry(list, "金窖保养酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.gold_block), safeBlock(Blocks.diamond_block), safeBlock(Blocks.emerald_block)),
						stackList(safeBlock(Blocks.bookshelf))),
				null);

		addCatalogCellarEntry(list, "催产菌酿", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.mycelium), safeBlock(Blocks.red_mushroom), safeBlock(Blocks.brown_mushroom))),
				null);

		addCatalogCellarEntry(list, "核池冷酿", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.ice), safeBlock(Blocks.packed_ice))),
				gammaCatalystList());

		addCatalogCellarEntry(list, "工坊催产酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.furnace), safeBlock(Blocks.netherrack), new ItemStack(Items.lava_bucket))),
				null);

		addCatalogCellarEntry(list, "机房充能酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.redstone_block))),
				null);

		addCatalogCellarEntry(list, "清肺排毒酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(com.hbm.blocks.ModBlocks.block_lead),
								safeBlock(com.hbm.blocks.ModBlocks.brick_concrete),
								safeBlock(Blocks.stonebrick))),
				gammaCatalystList());

		addCatalogCellarEntry(list, "拆迁工兵酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.iron_block), safeBlock(Blocks.anvil), safeBlock(Blocks.crafting_table))),
				null);

		addCatalogCellarEntry(list, "高空施工酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.glass), new ItemStack(Items.feather))),
				null);

		addCatalogCellarEntry(list, "防爆工兵酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.obsidian)),
						stackList(safeBlock(Blocks.tnt))),
				null);

		// 3 款暗窖自然演进风味酒
		addCatalogCellarEntry(list, "天然起泡酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.planks), safeBlock(Blocks.log))),
				null);

		addCatalogCellarEntry(list, "陈年老醋", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.stonebrick), safeBlock(Blocks.stone))),
				null);

		addCatalogCellarEntry(list, "三十年镇窖老酒", sampleBaseBottle,
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.log), safeBlock(Blocks.bookshelf), safeBlock(Blocks.stonebrick))),
				null);

		// 国内外知名名酒（18 大系列 · 含茅台品质分级与假酒）
		List<ItemStack> clayList = stackList(new ItemStack(Items.clay_ball), new ItemStack(Items.brick));
		List<ItemStack> sweetList = stackList(new ItemStack(Items.sugar), safeItem(ModTarkovFood.get("pack_sugar")));
		List<ItemStack> cocoaList = stackList(new ItemStack(Items.dye, 1, 3), safeItem(ModTarkovFood.get("bar_alyonka")));
		List<ItemStack> milkList = stackList(new ItemStack(Items.milk_bucket), safeItem(ModTarkovFood.get("can_condensed_milk")));

		addCatalogBrewEntry(list, "飞天茅台",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				stoneAgingList());

		addCatalogBrewEntry(list, "茅台王子酒",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				stoneAgingList());

		addCatalogBrewEntry(list, "茅台迎宾酒",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				stoneAgingList());

		addCatalogBrewEntry(list, "茅台镇老酒",
				fluidList(Fluids.ETHANOL, Fluids.WATER, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				null);

		addCatalogBrewEntry(list, "飞大茅台",
				fluidList(Fluids.WATER, Fluids.ETHANOL, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				null);

		addCatalogBrewEntry(list, "五粮液",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat)),
						stackList(new ItemStack(Items.potato), new ItemStack(Items.baked_potato))),
				stoneAgingList());

		addCatalogBrewEntry(list, "汾酒",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat)),
						stackList(safeBlock(Blocks.yellow_flower))),
				copperAgingList());

		addCatalogBrewEntry(list, "绍兴女儿红",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), clayList),
				stoneAgingList());

		addCatalogBrewEntry(list, "桂花陈酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(safeBlock(Blocks.yellow_flower), new ItemStack(Blocks.double_plant, 1, 0)),
						sweetList),
				null);

		addCatalogBrewEntry(list, "草原奶酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(milkList, sweetList),
				null);

		addCatalogBrewEntry(list, "日本清酒",
				fluidList(Fluids.WATER, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT)),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.wheat)),
						stackList(new ItemStack(Items.snowball))),
				cryoAgingList());

		addCatalogBrewEntry(list, "梅酒",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY), Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.apple)), sweetList),
				null);

		addCatalogBrewEntry(list, "真露烧酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.potato), new ItemStack(Items.baked_potato)),
						stackList(new ItemStack(Items.coal, 1, 1))),
				null);

		addCatalogBrewEntry(list, "俄罗斯伏特加",
				fluidList(Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.potato), new ItemStack(Items.baked_potato)),
						stackList(new ItemStack(Items.snowball))),
				cryoAgingList());

		addCatalogBrewEntry(list, "干邑白兰地",
				fluidList(fluidOf(ModFluids.FRUIT_MUST), fluidOf(ModFluids.FRUIT_BRANDY)),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.apple), new ItemStack(Items.golden_apple))),
				mergeLists(oakAgingList(), copperAgingList()));

		addCatalogBrewEntry(list, "伦敦干金酒",
				fluidList(Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Blocks.sapling, 1, 1))),
				copperAgingList());

		addCatalogBrewEntry(list, "野格利口酒",
				fluidList(Fluids.ETHANOL, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Blocks.tallgrass, 1, 2), safeBlock(Blocks.red_flower)),
						sweetList),
				stoneAgingList());

		addCatalogBrewEntry(list, "慕尼黑黑啤",
				fluidList(fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat)), cocoaList),
				null);

		addCatalogBrewEntry(list, "百利甜酒",
				fluidList(Fluids.ETHANOL, fluidOf(ModFluids.MALT_WORT), fluidOf(ModFluids.GRAIN_SPIRIT), Fluids.WATER),
				Arrays.<List<ItemStack>>asList(milkList, cocoaList),
				null);

		addCatalogBrewEntry(list, "龙舌兰酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(stackList(safeBlock(Blocks.cactus))),
				oakAgingList());

		addCatalogBrewEntry(list, "黑朗姆酒",
				fluidList(Fluids.WATER, Fluids.ETHANOL),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.reeds)), sweetList),
				oakAgingList());

		addCatalogBrewEntry(list, "波本威士忌",
				fluidList(Fluids.ETHANOL, Fluids.WATER),
				Arrays.<List<ItemStack>>asList(stackList(new ItemStack(Items.wheat))),
				oakAgingList());

		addCatalogBrewEntry(list, "扎啤",
				fluidList(Fluids.ESTRADIOL != null ? Fluids.ESTRADIOL : Fluids.WATER),
				Arrays.<List<ItemStack>>asList(
						sweetList,
						stackList(new ItemStack(Items.dye, 1, 5))),
				cryoAgingList());

		ItemStack cannedFried = ModItems.canned_conserve != null
				? new ItemStack(ModItems.canned_conserve, 1, ItemConserve.EnumFoodType.FRIED.ordinal()) : null;
		addCatalogBrewEntry(list, "9号套餐",
				fluidList(Fluids.HOTOIL, Fluids.HOTOIL_DS),
				Arrays.<List<ItemStack>>asList(
						stackList(new ItemStack(Items.cooked_chicken), safeItem(ModItems.nugget), cannedFried),
						stackList(safeItem(ModItems.nugget), cannedFried, new ItemStack(Items.cooked_chicken)),
						sweetList),
				null);

		addCatalogBrewEntry(list, "铀子厨特调",
				fluidList(Fluids.SLOP),
				Arrays.<List<ItemStack>>asList(
						stackList(safeItem(ModItems.billet_uranium)),
						stackList(safeItem(ModItems.pellet_charged)),
						stackList(new ItemStack(Items.iron_sword))),
				null);

		addCatalogBrewEntry(list, "无水乙醇",
				fluidList(Fluids.ETHANOL),
				null,
				null);

		ItemStack depletedLeadPellet = ModItems.pellet_rtg_depleted != null
				? new ItemStack(ModItems.pellet_rtg_depleted, 1,
						com.hbm.items.machine.ItemRTGPelletDepleted.DepletedRTGMaterial.LEAD.ordinal()) : null;
		addCatalogBrewEntry(list, "快速衰变",
				fluidList(ModFluids.TRANSURANIC_WASTE_MIX.type, ModFluids.DECAY_MUON_VAPOR.type),
				Arrays.<List<ItemStack>>asList(
						stackList(
								safeItem(com.makentmgreatagain.init.ModItems.pellet_tc388),
								safeItem(ModItems.pellet_rtg_americium),
								safeItem(ModItems.pellet_rtg_radium),
								depletedLeadPellet,
								safeItem(com.makentmgreatagain.init.ModItems.tachyon_capsule))),
				null);
	}

	private static void addCatalogBrewEntry(List<BrewerEntry> list, String autoName,
			List<ItemStack> fluidOptions, List<List<ItemStack>> ingGroups, List<ItemStack> catalystOptions) {
		BrewCatalog.CatalogEntry ce = BrewCatalog.findByAutoName(autoName);
		if(ce == null) return;
		ItemStack outBottle = ce.createStack(com.makentmgreatagain.init.ModItems.industrial_bottle);
		if(outBottle == null) return;

		List<Object> inputs = new ArrayList<Object>(4);
		if(fluidOptions != null && !fluidOptions.isEmpty()) inputs.add(fluidOptions);
		if(ingGroups != null) {
			for(List<ItemStack> g : ingGroups) {
				if(g != null && !g.isEmpty()) inputs.add(g);
			}
		}
		inputs.add(emptyBottleList());

		String[] tip = new String[] {
				EnumChatFormatting.GOLD + BrewLocalization.localizeAutoName(autoName),
				EnumChatFormatting.YELLOW + trf("mnga.brew.label.guide", tr(ce.guideLangKey)),
				EnumChatFormatting.DARK_AQUA + tr("mnga.brew.nei.catalog.brew_tip")
		};
		list.add(new BrewerEntry(autoName, tr(ce.dialLangKey), tip, inputs, catalystOptions,
				outputsOf(outBottle), autoName, false));
	}

	private static void addCatalogCellarEntry(List<BrewerEntry> list, String autoName,
			ItemStack baseBottle, List<List<ItemStack>> envGroups, List<ItemStack> extraOptions) {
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
				EnumChatFormatting.GRAY + tr("mnga.brew.nei.catalog.cellar_tip1"),
				EnumChatFormatting.DARK_AQUA + tr("mnga.brew.nei.catalog.cellar_tip2")
		};
		list.add(new BrewerEntry(autoName, tr(ce.dialLangKey), tip, inputs, extraOptions,
				outputsOf(outBottle), autoName, true));
	}

	private static BrewerEntry buildRouteEntry(String title, String dialSummary, String[] tooltip,
			List<ItemStack> fluidOptions, List<ItemStack> ingOptions, List<ItemStack> catalystOptions,
			int routeId, double tempC, int agingTier,
			FluidType sampleFluid, ItemStack[] sampleIngs, ItemStack sampleCatalyst,
			List<ItemStack> extraOutputs) {
		List<Object> inputs = new ArrayList<Object>(3);
		if(!fluidOptions.isEmpty()) inputs.add(fluidOptions);
		if(!ingOptions.isEmpty()) inputs.add(ingOptions);
		inputs.add(emptyBottleList());

		BrewData sample = BrewEngine.evaluate(sampleFluid, sampleIngs, sampleCatalyst,
				routeId, tempC, tempC, agingTier, "", "标准工艺", 1, 1L);
		List<ItemStack> outs = new ArrayList<ItemStack>(extraOutputs.size() + 1);
		outs.add(ItemIndustrialBottle.createFilled(sample));
		outs.addAll(extraOutputs);

		return new BrewerEntry(title, dialSummary, tooltip, inputs, catalystOptions, outs, null);
	}

	private static BrewerEntry buildClassicEntry(String signatureName, String dialSummary, String[] tooltip,
			List<ItemStack> fluidOptions, List<List<ItemStack>> ingGroups, List<ItemStack> catalystOptions,
			int routeId, double tempC, int agingTier,
			FluidType sampleFluid, ItemStack[] sampleIngs, ItemStack sampleCatalyst,
			List<ItemStack> extraOutputs) {
		List<Object> inputs = new ArrayList<Object>(ingGroups.size() + 2);
		if(!fluidOptions.isEmpty()) inputs.add(fluidOptions);
		for(List<ItemStack> g : ingGroups) {
			if(g != null && !g.isEmpty()) inputs.add(g);
		}
		inputs.add(emptyBottleList());

		BrewData sample = BrewEngine.evaluate(sampleFluid, sampleIngs, sampleCatalyst,
				routeId, tempC, tempC, agingTier, "", "名庄典藏", 1, 1L);
		List<ItemStack> outs = new ArrayList<ItemStack>(extraOutputs.size() + 1);
		outs.add(ItemIndustrialBottle.createFilled(sample));
		outs.addAll(extraOutputs);

		return new BrewerEntry(signatureName, dialSummary, tooltip, inputs, catalystOptions, outs, signatureName);
	}

	/* ---- 动态 U 键：自由混酿原料/基底风味档案卡 ---- */

	private static BrewerEntry buildDynamicFluidEntry(FluidType ft) {
		FluidProfile fp = BrewRegistry.resolveFluid(ft);
		int route = fp.cherenkov ? BrewData.ROUTE_NUCLEAR
				: (fp.baseAbv >= 28.0F ? BrewData.ROUTE_DISTILL : BrewData.ROUTE_CRAFT);
		double temp = route == BrewData.ROUTE_NUCLEAR ? 135.0D : (route == BrewData.ROUTE_DISTILL ? 112.0D : 75.0D);

		BrewData preview = BrewEngine.evaluate(ft, new ItemStack[3], null,
				route, temp, temp, 1, "", "自由混酿参考", 1, 1L);

		List<Object> inputs = new ArrayList<Object>(2);
		inputs.add(fluidIcon(ft, TileEntityIndustrialBrewer.FLUID_PER_BOTTLE));
		inputs.add(emptyBottleList());

		List<ItemStack> outs = new ArrayList<ItemStack>(2);
		outs.add(ItemIndustrialBottle.createFilled(preview));
		ItemStack sideFluid = routeSideFluidIcon(route, preview);
		if(sideFluid != null) outs.add(sideFluid);

		String tagLoc = BrewLocalization.localizeTag(fp.tag);
		String dial = trf("mnga.brew.nei.dyn.fluid.dial", String.format(Locale.ROOT, "%.0f", fp.baseAbv), tagLoc);
		List<String> tip = new ArrayList<String>();
		tip.add(EnumChatFormatting.AQUA + trf("mnga.brew.nei.dyn.fluid.title", ft.getLocalizedName()));
		tip.add(EnumChatFormatting.GRAY + trf("mnga.brew.nei.dyn.fluid.abv_tag",
				String.format(Locale.ROOT, "%.1f", fp.baseAbv), tagLoc));
		tip.add(EnumChatFormatting.GRAY + trf("mnga.brew.label.radar", fp.sweet, fp.sour, fp.bitter, fp.spicy));
		if(fp.fermentedSource) tip.add(EnumChatFormatting.GREEN + tr("mnga.brew.nei.dyn.fluid.fermented"));
		if(fp.cleanseRad > 0.0F) tip.add(EnumChatFormatting.GREEN + trf("mnga.brew.nei.dyn.cleanse", String.format(Locale.ROOT, "%.0f", fp.cleanseRad)));
		if(fp.radAdd > 0.0F) tip.add(EnumChatFormatting.YELLOW + trf("mnga.brew.nei.dyn.rad", String.format(Locale.ROOT, "%.1f", fp.radAdd)));
		if(fp.xpBonus > 0) tip.add(EnumChatFormatting.GREEN + trf("mnga.brew.nei.dyn.xp", fp.xpBonus));
		if(fp.potionId >= 0) tip.add(EnumChatFormatting.LIGHT_PURPLE + trf("mnga.brew.nei.dyn.effect", getPotionName(fp.potionId)));
		tip.add(EnumChatFormatting.DARK_AQUA + tr("mnga.brew.nei.dyn.fluid.hint"));

		return new BrewerEntry(tr("mnga.brew.nei.dyn.fluid.card"), dial, tip.toArray(new String[tip.size()]), inputs, null, outs, null);
	}

	private static BrewerEntry buildDynamicIngredientEntry(ItemStack stack) {
		ItemStack single = stack.copy();
		single.stackSize = 1;
		IngredientProfile ip = BrewRegistry.resolveIngredient(single);
		if(ip == null) return null;

		int route;
		double temp;
		switch(ip.category) {
		case BrewRegistry.CAT_HERB:    route = BrewData.ROUTE_PHARMA;  temp = 92.0D;  break;
		case BrewRegistry.CAT_NUCLEAR: route = BrewData.ROUTE_NUCLEAR; temp = 135.0D; break;
		default:                       route = BrewData.ROUTE_CRAFT;   temp = 75.0D;  break;
		}

		// 以清水 + 单一该原料演算通用预览（保证不会意外触发任何多原料彩蛋）
		BrewData preview = BrewEngine.evaluate(Fluids.WATER, new ItemStack[] { single, null, null }, null,
				route, temp, temp, 1, "", "自由混酿参考", 1, 1L);

		List<Object> inputs = new ArrayList<Object>(3);
		inputs.add(fluidIcon(Fluids.WATER, TileEntityIndustrialBrewer.FLUID_PER_BOTTLE));
		inputs.add(single);
		inputs.add(emptyBottleList());

		List<ItemStack> outs = new ArrayList<ItemStack>(2);
		outs.add(ItemIndustrialBottle.createFilled(preview));
		ItemStack sideFluid = routeSideFluidIcon(route, preview);
		if(sideFluid != null) outs.add(sideFluid);

		String sign = ip.abvDelta >= 0 ? "+" : "";
		String tagLoc = BrewLocalization.localizeTag(ip.tag);
		String dial = trf("mnga.brew.nei.dyn.ing.dial", sign + String.format(Locale.ROOT, "%.0f", ip.abvDelta), tagLoc);
		List<String> tip = new ArrayList<String>();
		tip.add(EnumChatFormatting.GOLD + trf("mnga.brew.nei.dyn.ing.title", single.getDisplayName()));
		tip.add(EnumChatFormatting.GRAY + trf("mnga.brew.nei.dyn.ing.cat_abv",
				getCategoryName(ip.category), sign + String.format(Locale.ROOT, "%.1f", ip.abvDelta)));
		tip.add(EnumChatFormatting.GRAY + trf("mnga.brew.nei.dyn.ing.profile",
				String.format(Locale.ROOT, "%+d", ip.sweet),
				String.format(Locale.ROOT, "%+d", ip.sour),
				String.format(Locale.ROOT, "%+d", ip.bitter),
				String.format(Locale.ROOT, "%+d", ip.spicy)));
		tip.add(EnumChatFormatting.GRAY + trf("mnga.brew.nei.dyn.ing.tag", tagLoc));
		if(ip.cleanseRad > 0.0F) tip.add(EnumChatFormatting.GREEN + trf("mnga.brew.nei.dyn.cleanse", String.format(Locale.ROOT, "%.0f", ip.cleanseRad)));
		if(ip.radAdd > 0.0F) tip.add(EnumChatFormatting.YELLOW + trf("mnga.brew.nei.dyn.rad", String.format(Locale.ROOT, "%.1f", ip.radAdd)));
		if(ip.xpBonus > 0) tip.add(EnumChatFormatting.GREEN + trf("mnga.brew.nei.dyn.xp", ip.xpBonus));
		if(ip.potionId >= 0) tip.add(EnumChatFormatting.LIGHT_PURPLE + trf("mnga.brew.nei.dyn.effect", getPotionName(ip.potionId)));
		if(ip.category == BrewRegistry.CAT_WOOD) {
			tip.add(EnumChatFormatting.GREEN + tr("mnga.brew.nei.dyn.ing.wood_hint"));
		}
		tip.add(EnumChatFormatting.DARK_AQUA + tr("mnga.brew.nei.dyn.ing.hint"));

		return new BrewerEntry(tr("mnga.brew.nei.dyn.ing.card"), dial, tip.toArray(new String[tip.size()]), inputs, null, outs, null);
	}

	private static BrewerEntry buildDynamicGammaCatalystEntry(ItemStack stack, float radLevel) {
		ItemStack single = stack.copy();
		single.stackSize = 1;
		// 用低温精酿预览通用伽马速陈效果，避免高活度源意外泄露隐藏彩蛋
		BrewData preview = BrewEngine.evaluate(Fluids.ETHANOL, new ItemStack[] { new ItemStack(Items.sugar), null, null },
				single, BrewData.ROUTE_CRAFT, 75.0D, 75.0D, 1, "", "伽马速陈参考", 1, 1L);

		List<Object> inputs = new ArrayList<Object>(3);
		inputs.add(fluidIcon(Fluids.ETHANOL, TileEntityIndustrialBrewer.FLUID_PER_BOTTLE));
		inputs.add(new ItemStack(Items.sugar));
		inputs.add(emptyBottleList());

		List<ItemStack> outs = new ArrayList<ItemStack>(2);
		outs.add(ItemIndustrialBottle.createFilled(preview));
		outs.add(fluidIcon(Fluids.CARBONDIOXIDE, 60));

		String dial = trf("mnga.brew.nei.dyn.gamma.dial", String.format(Locale.ROOT, "%.1f", radLevel));
		String[] tip = new String[] {
				EnumChatFormatting.YELLOW + trf("mnga.brew.nei.dyn.gamma.title", single.getDisplayName()),
				EnumChatFormatting.GRAY + trf("mnga.brew.nei.dyn.gamma.tip1", String.format(Locale.ROOT, "%.2f", radLevel)),
				EnumChatFormatting.GRAY + tr("mnga.brew.nei.dyn.gamma.tip2"),
				EnumChatFormatting.RED + tr("mnga.brew.nei.dyn.gamma.tip3")
		};
		return new BrewerEntry(tr("mnga.brew.nei.dyn.gamma.card"), dial, tip, inputs, stackList(single), outs, null);
	}

	/* ---- 查询与匹配 ---- */

	private static boolean isMachine(ItemStack stack) {
		return stack != null && stack.getItem() == Item.getItemFromBlock(ModBlocks.machine_industrial_brewer);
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

	private static boolean entryProduces(BrewerEntry e, ItemStack query) {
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

	private static boolean entryConsumes(BrewerEntry e, ItemStack query) {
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
		for(BrewerEntry e : buildCatalog()) {
			arecipes.add(new BrewerCachedRecipe(e));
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
		if(isMachine(result)) {
			buildAll();
			return;
		}
		List<BrewerEntry> catalog = buildCatalog();
		for(BrewerEntry e : catalog) {
			if(entryProduces(e, result)) {
				arecipes.add(new BrewerCachedRecipe(e));
			}
		}
		// 若查询的是普通/自定义成品酒瓶且未命中经典名酒名，则展示完整工艺总览，避免查无结果
		if(arecipes.isEmpty() && isBottleItem(result)) {
			for(BrewerEntry e : catalog) {
				arecipes.add(new BrewerCachedRecipe(e));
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
		if(isMachine(ingredient)) {
			buildAll();
			return;
		}

		for(BrewerEntry e : buildCatalog()) {
			if(entryConsumes(e, ingredient)) {
				arecipes.add(new BrewerCachedRecipe(e));
			}
		}

		// 动态 U 键风味卡：让玩家对着任意已注册基底流体、特调原料或放射源按 U，都能立即查清其酿酒用途
		if(isFluidIcon(ingredient)) {
			FluidType ft = Fluids.fromID(ingredient.getItemDamage());
			if(BrewRegistry.hasExplicitFluid(ft)) {
				arecipes.add(new BrewerCachedRecipe(buildDynamicFluidEntry(ft)));
			}
		} else {
			if(BrewRegistry.hasExplicitIngredient(ingredient)) {
				BrewerEntry dyn = buildDynamicIngredientEntry(ingredient);
				if(dyn != null) arecipes.add(new BrewerCachedRecipe(dyn));
			}
			float rad = BrewRegistry.getCatalystRadiation(ingredient);
			int vessel = BrewRegistry.getVesselType(ingredient);
			if(rad > 0.05F && arecipes.size() < 4) {
				arecipes.add(new BrewerCachedRecipe(buildDynamicGammaCatalystEntry(ingredient, rad)));
			} else if(vessel != BrewRegistry.VESSEL_NONE && vessel != BrewRegistry.VESSEL_GAMMA) {
				BrewerEntry vesselCard = buildDynamicVesselEntry(ingredient, vessel);
				if(vesselCard != null) arecipes.add(new BrewerCachedRecipe(vesselCard));
			}
		}
	}

	/* ---- 渲染与悬浮提示 ---- */

	@Override
	public String getRecipeName() {
		return ModBlocks.machine_industrial_brewer.getLocalizedName();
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
		BrewerCachedRecipe rec = (BrewerCachedRecipe) this.arecipes.get(recipe);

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
		BrewerCachedRecipe rec = (BrewerCachedRecipe) this.arecipes.get(recipe);
		FontRenderer font = Minecraft.getMinecraft().fontRenderer;

		// 左下角：路线 / 推荐温控 / 陈酿参数（或自由原料风味速览）
		if(rec.entry.dialSummary != null && rec.entry.dialSummary.length() > 0) {
			font.drawString(rec.entry.dialSummary, 6, 57, 0x404040);
		}
	}

	@Override
	public List<String> handleItemTooltip(GuiRecipe gui, ItemStack stack, List<String> currenttip, int recipe) {
		if(recipe >= 0 && recipe < this.arecipes.size() && stack != null) {
			BrewerCachedRecipe rec = (BrewerCachedRecipe) this.arecipes.get(recipe);
			if(isMachine(stack) && rec.entry.machineTooltip != null) {
				for(String line : rec.entry.machineTooltip) {
					currenttip.add(line);
				}
				com.makentmgreatagain.client.BrewTooltipHelper.formatTooltip(
						currenttip,
						"nei_brewer:" + rec.entry.title + ":" + recipe,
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

	private static List<ItemStack> outputsOf(ItemStack... items) {
		return stackList(items);
	}

	private static ItemStack safeItem(Item item) {
		return item != null ? new ItemStack(item, 1) : null;
	}

	private static ItemStack safeBlock(net.minecraft.block.Block block) {
		if(block == null) return null;
		Item item = Item.getItemFromBlock(block);
		return item != null ? new ItemStack(item, 1) : null;
	}

	private static List<ItemStack> mergeLists(List<ItemStack> a, List<ItemStack> b) {
		List<ItemStack> out = new ArrayList<ItemStack>();
		if(a != null) out.addAll(a);
		if(b != null) out.addAll(b);
		return out;
	}

	private static List<ItemStack> copperAgingList() {
		return stackList(
				safeItem(ModItems.ingot_copper),
				safeBlock(com.hbm.blocks.ModBlocks.block_copper));
	}

	private static List<ItemStack> cryoAgingList() {
		return stackList(
				safeBlock(Blocks.ice),
				safeBlock(Blocks.packed_ice),
				safeBlock(Blocks.snow),
				new ItemStack(Items.snowball),
				safeBlock(com.hbm.blocks.ModBlocks.lox_barrel));
	}

	private static ItemStack flowerStack(EnumFlowerType type) {
		return (com.hbm.blocks.ModBlocks.plant_flower != null && type != null)
				? new ItemStack(com.hbm.blocks.ModBlocks.plant_flower, 1, type.ordinal()) : null;
	}

	private static List<ItemStack> stoneAgingList() {
		return stackList(
				new ItemStack(Blocks.stonebrick, 1, 0),
				new ItemStack(Blocks.stone, 1, 0),
				new ItemStack(Blocks.brick_block, 1, 0),
				new ItemStack(Blocks.hardened_clay, 1, 0),
				new ItemStack(Blocks.obsidian, 1, 0));
	}

	private static List<ItemStack> leadAgingList() {
		return stackList(
				safeBlock(com.hbm.blocks.ModBlocks.barrel_steel),
				safeBlock(com.hbm.blocks.ModBlocks.block_lead),
				safeItem(ModItems.ingot_lead),
				safeItem(ModItems.ingot_steel));
	}

	private static BrewerEntry buildDynamicVesselEntry(ItemStack stack, int vesselType) {
		ItemStack single = stack.copy();
		single.stackSize = 1;
		boolean reusable = BrewRegistry.isVesselReusable(single);

		int route = vesselType == BrewRegistry.VESSEL_COPPER ? BrewData.ROUTE_DISTILL
				: (vesselType == BrewRegistry.VESSEL_STONE || vesselType == BrewRegistry.VESSEL_OBSIDIAN
						? BrewData.ROUTE_PHARMA : BrewData.ROUTE_CRAFT);
		double temp = route == BrewData.ROUTE_DISTILL ? 112.0D : (route == BrewData.ROUTE_PHARMA ? 92.0D : 75.0D);
		BrewData preview = BrewEngine.evaluate(Fluids.ETHANOL, new ItemStack[] { new ItemStack(Items.apple), null, null },
				single, route, temp, temp, 2, "", "特色器皿参考", 1, 1L);

		List<Object> inputs = new ArrayList<Object>(3);
		inputs.add(fluidIcon(Fluids.ETHANOL, TileEntityIndustrialBrewer.FLUID_PER_BOTTLE));
		inputs.add(new ItemStack(Items.apple));
		inputs.add(emptyBottleList());

		List<ItemStack> outs = new ArrayList<ItemStack>(2);
		outs.add(ItemIndustrialBottle.createFilled(preview));
		ItemStack side = routeSideFluidIcon(route, preview);
		if(side != null) outs.add(side);

		String modeName;
		String effectLine;
		switch(vesselType) {
		case BrewRegistry.VESSEL_OBSIDIAN:
			modeName = tr("mnga.brew.nei.vessel.obsidian.name");
			effectLine = tr("mnga.brew.nei.vessel.obsidian.desc");
			break;
		case BrewRegistry.VESSEL_STONE:
			modeName = tr("mnga.brew.nei.vessel.stone.name");
			effectLine = tr("mnga.brew.nei.vessel.stone.desc");
			break;
		case BrewRegistry.VESSEL_COPPER:
			modeName = tr("mnga.brew.nei.vessel.copper.name");
			effectLine = tr("mnga.brew.nei.vessel.copper.desc");
			break;
		case BrewRegistry.VESSEL_LEAD:
			modeName = tr("mnga.brew.nei.vessel.lead.name");
			effectLine = tr("mnga.brew.nei.vessel.lead.desc");
			break;
		case BrewRegistry.VESSEL_CRYO:
			modeName = tr("mnga.brew.nei.vessel.cryo.name");
			effectLine = tr("mnga.brew.nei.vessel.cryo.desc");
			break;
		default:
			modeName = tr("mnga.brew.nei.vessel.wood.name");
			effectLine = tr("mnga.brew.nei.vessel.wood.desc");
			break;
		}
		String consumeStr = tr(reusable ? "mnga.brew.nei.vessel.reusable" : "mnga.brew.nei.vessel.consume1");
		String dial = trf(reusable ? "mnga.brew.nei.vessel.dial_free" : "mnga.brew.nei.vessel.dial_cost1", modeName);
		String[] tip = new String[] {
				EnumChatFormatting.GOLD + trf("mnga.brew.nei.vessel.title", single.getDisplayName()),
				EnumChatFormatting.AQUA + trf("mnga.brew.nei.vessel.method", modeName, consumeStr),
				EnumChatFormatting.GRAY + effectLine,
				EnumChatFormatting.DARK_AQUA + tr("mnga.brew.nei.vessel.hint")
		};
		return new BrewerEntry(modeName, dial, tip, inputs, stackList(single), outs, null);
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

	private static ItemStack routeSideFluidIcon(int routeId, BrewData preview) {
		switch(routeId) {
		case BrewData.ROUTE_DISTILL:
			if(preview.abv >= 70.0F && fluidOf(ModFluids.FUSEL_OIL) != null) {
				return fluidIcon(fluidOf(ModFluids.FUSEL_OIL), 60);
			}
			return fluidIcon(fluidOf(ModFluids.METHANOL), 60);
		case BrewData.ROUTE_PHARMA:
			return fluidIcon(fluidOf(ModFluids.FUSEL_OIL), 50);
		case BrewData.ROUTE_NUCLEAR:
			return preview.cherenkovGlow ? fluidIcon(Fluids.HEAVYWATER, 40) : fluidIcon(Fluids.COLLOID, 50);
		default:
			return fluidIcon(Fluids.CARBONDIOXIDE, 60);
		}
	}

	private static String getCategoryName(int cat) {
		switch(cat) {
		case BrewRegistry.CAT_GRAIN:   return tr("mnga.brew.nei.cat.grain");
		case BrewRegistry.CAT_FRUIT:   return tr("mnga.brew.nei.cat.fruit");
		case BrewRegistry.CAT_HERB:    return tr("mnga.brew.nei.cat.herb");
		case BrewRegistry.CAT_WOOD:    return tr("mnga.brew.nei.cat.wood");
		case BrewRegistry.CAT_NUCLEAR: return tr("mnga.brew.nei.cat.nuclear");
		case BrewRegistry.CAT_TOXIC:   return tr("mnga.brew.nei.cat.toxic");
		default:                       return tr("mnga.brew.nei.cat.general");
		}
	}

	private static String getPotionName(int potionId) {
		if(potionId < 0 || potionId >= Potion.potionTypes.length || Potion.potionTypes[potionId] == null) {
			return tr("mnga.brew.nei.effect.special");
		}
		return StatCollector.translateToLocal(Potion.potionTypes[potionId].getName());
	}
}
