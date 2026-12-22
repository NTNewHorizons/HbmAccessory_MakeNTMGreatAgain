package com.makentmgreatagain.compat.nei;

import static codechicken.lib.gui.GuiDraw.drawTexturedModalRect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemFluidIcon;
import com.hbm.lib.RefStrings;
import com.hbm.util.ItemStackUtil;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.recipes.UndergroundDrillRecipes;
import com.makentmgreatagain.recipes.UndergroundDrillRecipes.DrillRecipe;

import codechicken.nei.NEIServerUtils;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

/**
 * 地下开采钻（Underground Extraction Drill）的 NEI 配方页：
 * 左侧展示地下目标岩层方块与左侧注入工作流体，中间展示钻机图标，右侧展示双路输出流体，
 * 顶部与底部清晰标明目标岩层、耗电、9 区块范围与单次采空概率及残留方块。
 */
public class UndergroundDrillHandler extends TemplateRecipeHandler {

	public static final String KEY = "makentmgreatagain.underground_drill";

	private static final int MACHINE_X = 66;
	private static final int MACHINE_Y = 31;

	public class DrillCachedRecipe extends TemplateRecipeHandler.CachedRecipe {

		public final DrillRecipe recipe;
		public final PositionedStack[] input;
		public final PositionedStack[] output;
		public final PositionedStack machine;

		public DrillCachedRecipe(DrillRecipe recipe) {
			this.recipe = recipe;

			ItemStack[] targets = new ItemStack[recipe.displayTargets.length];
			String pctText = formatPercent(recipe.drainChance);
			String drainedName = recipe.displayDrained != null ? recipe.displayDrained.getDisplayName() : "";
			String targetTip = EnumChatFormatting.YELLOW
					+ I18nUtil.resolveKey("nei.underground_drill.tip_drain", pctText, drainedName);
			for(int i = 0; i < recipe.displayTargets.length; i++) {
				targets[i] = ItemStackUtil.addTooltipToStack(recipe.displayTargets[i].copy(), targetTip);
			}
			Object targetObj = (targets.length == 1) ? targets[0] : targets;

			ItemStack inFluidIcon = ItemFluidIcon.make(recipe.inputFluid, recipe.inputAmount);
			inFluidIcon = ItemStackUtil.addTooltipToStack(inFluidIcon,
					EnumChatFormatting.AQUA + I18nUtil.resolveKey("nei.underground_drill.tip_input_fluid"));

			this.input = new PositionedStack[] {
				new PositionedStack(targetObj, 19, 24),
				new PositionedStack(inFluidIcon, 39, 24)
			};

			ItemStack out0Icon = makeOutputFluidIcon(recipe.outputFluid0, recipe.output0Min, recipe.output0Max);
			ItemStack out1Icon = makeOutputFluidIcon(recipe.outputFluid1, recipe.output1Min, recipe.output1Max);

			this.output = new PositionedStack[] {
				new PositionedStack(out0Icon, 95, 24),
				new PositionedStack(out1Icon, 115, 24)
			};

			this.machine = new PositionedStack(new ItemStack(ModBlocks.underground_drill), MACHINE_X, MACHINE_Y);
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
			List<PositionedStack> other = new ArrayList<PositionedStack>(this.output.length + 1);
			other.addAll(Arrays.asList(this.output));
			other.add(this.machine);
			return getCycledIngredients(cycleticks / 20, other);
		}
	}

	private static ItemStack makeOutputFluidIcon(FluidType type, int min, int max) {
		ItemStack icon = ItemFluidIcon.make(type, max);
		if(min != max) {
			icon = ItemStackUtil.addTooltipToStack(icon,
					EnumChatFormatting.YELLOW + I18nUtil.resolveKey("nei.underground_drill.tip_range", min, max));
		}
		return icon;
	}

	private static String formatPercent(double chance) {
		double pct = chance * 100.0D;
		if(Math.abs(pct - Math.rint(pct)) < 0.001D) {
			return String.valueOf((int) Math.rint(pct)) + "%";
		}
		return String.format("%.1f%%", pct);
	}

	private static boolean isMachine(ItemStack stack) {
		return stack != null && ModBlocks.underground_drill != null
				&& stack.getItem() == Item.getItemFromBlock(ModBlocks.underground_drill);
	}

	private static boolean sameFluid(FluidType fluid, ItemStack stack) {
		if(fluid == null || stack == null || stack.getItem() != ModItems.fluid_icon) return false;
		FluidType type = Fluids.fromID(stack.getItemDamage());
		return type != null && fluid == type;
	}

	private static boolean produces(DrillRecipe r, ItemStack stack) {
		return sameFluid(r.outputFluid0, stack) || sameFluid(r.outputFluid1, stack);
	}

	private static boolean consumes(DrillRecipe r, ItemStack stack) {
		if(sameFluid(r.inputFluid, stack)) return true;
		for(int i = 0; i < r.displayTargets.length; i++) {
			if(NEIServerUtils.areStacksSameTypeCrafting(r.displayTargets[i], stack)) return true;
		}
		return false;
	}

	private void buildAll() {
		arecipes.clear();
		for(DrillRecipe r : UndergroundDrillRecipes.getAll()) {
			arecipes.add(new DrillCachedRecipe(r));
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
		for(DrillRecipe r : UndergroundDrillRecipes.getAll()) {
			if(produces(r, result)) arecipes.add(new DrillCachedRecipe(r));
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
		for(DrillRecipe r : UndergroundDrillRecipes.getAll()) {
			if(consumes(r, ingredient)) arecipes.add(new DrillCachedRecipe(r));
		}
	}

	@Override
	public String getRecipeName() {
		return ModBlocks.underground_drill != null
				? ModBlocks.underground_drill.getLocalizedName()
				: "Underground Extraction Drill";
	}

	@Override
	public String getGuiTexture() {
		return RefStrings.MODID + ":textures/gui/nei/gui_nei.png";
	}

	@Override
	public void drawBackground(int recipe) {
		super.drawBackground(recipe);
		DrillCachedRecipe rec = (DrillCachedRecipe) this.arecipes.get(recipe);
		for(PositionedStack pos : rec.input) drawSlot(pos.relx, pos.rely);
		for(PositionedStack pos : rec.output) drawSlot(pos.relx, pos.rely);
		drawTexturedModalRect(MACHINE_X - 1, 14, 59, 87, 18, 36);
	}

	private static void drawSlot(int x, int y) {
		drawTexturedModalRect(x - 1, y - 1, 5, 87, 18, 18);
	}
}
