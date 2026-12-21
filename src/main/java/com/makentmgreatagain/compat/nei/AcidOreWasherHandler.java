package com.makentmgreatagain.compat.nei;

import static codechicken.lib.gui.GuiDraw.drawTexturedModalRect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.hbm.inventory.FluidStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemFluidIcon;
import com.hbm.lib.RefStrings;
import com.hbm.util.ItemStackUtil;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.recipes.AcidOreWasherRecipes;
import com.makentmgreatagain.recipes.AcidOreWasherRecipes.WasherOutput;
import com.makentmgreatagain.recipes.AcidOreWasherRecipes.WasherRecipe;

import codechicken.nei.NEIServerUtils;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

/**
 * 工业酸洗洗矿机（Industrial Acid Ore Washer）的 NEI 配方页：
 * 左列展示矿岩 + 酸洗流体，中间展示机器图标，右侧清晰平铺副产气体 + 最多 6 项独立概率与区间数量产物。
 */
public class AcidOreWasherHandler extends TemplateRecipeHandler {

	public static final String KEY = "makentmgreatagain.acid_ore_washer";

	private static final int MACHINE_X = 66;
	private static final int MACHINE_Y = 31;

	public class WasherCachedRecipe extends TemplateRecipeHandler.CachedRecipe {

		public final WasherRecipe recipe;
		public final PositionedStack[] input;
		public final PositionedStack[] output;
		public final PositionedStack machine;

		public WasherCachedRecipe(WasherRecipe recipe) {
			this.recipe = recipe;

			List<Object> inItems = new ArrayList<Object>(2);
			ItemStack[] solidDisplays = recipe.getDisplaySolidInputs();
			if(solidDisplays.length > 0) {
				inItems.add(solidDisplays.length == 1 ? solidDisplays[0] : solidDisplays);
			}
			if(recipe.fluidInput != null) {
				inItems.add(ItemFluidIcon.make(recipe.fluidInput));
			}

			int[][] inPos = (inItems.size() == 1)
					? new int[][] { { 39, 24 } }
					: new int[][] { { 21, 24 }, { 39, 24 } };
			this.input = new PositionedStack[inItems.size()];
			for(int i = 0; i < inItems.size(); i++) {
				this.input[i] = new PositionedStack(inItems.get(i), inPos[i][0], inPos[i][1]);
			}

			List<ItemStack> outItems = new ArrayList<ItemStack>(7);
			if(recipe.fluidOutput != null && recipe.fluidOutput.type != Fluids.NONE && recipe.fluidOutput.fill > 0) {
				outItems.add(ItemFluidIcon.make(recipe.fluidOutput));
			}
			for(int i = 0; i < recipe.outputs.size(); i++) {
				WasherOutput out = recipe.outputs.get(i);
				ItemStack display = out.stack.copy();
				display.stackSize = out.maxCount;
				String range = (out.minCount == out.maxCount)
						? (out.minCount + "x")
						: (out.minCount + "~" + out.maxCount + "x");
				int pct = Math.round(out.chance * 100.0F);
				String label = EnumChatFormatting.YELLOW + "" + pct + "% " + EnumChatFormatting.GRAY + "(" + range + ")";
				display = ItemStackUtil.addTooltipToStack(display, label);
				outItems.add(display);
			}

			int[][] outPos = getOutputPositions(outItems.size());
			this.output = new PositionedStack[outItems.size()];
			for(int i = 0; i < outItems.size(); i++) {
				this.output[i] = new PositionedStack(outItems.get(i), outPos[i][0], outPos[i][1]);
			}

			this.machine = new PositionedStack(new ItemStack(ModBlocks.machine_acid_ore_washer), MACHINE_X, MACHINE_Y);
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

	private static int[][] getOutputPositions(int count) {
		int[][] grid = new int[][] {
			{  93,  6 }, { 111,  6 }, { 129,  6 },
			{  93, 24 }, { 111, 24 }, { 129, 24 },
			{ 147, 24 }
		};
		if(count <= 3) {
			return new int[][] { { 93, 24 }, { 111, 24 }, { 129, 24 } };
		}
		if(count <= 6) {
			return new int[][] {
				{  93, 15 }, { 111, 15 }, { 129, 15 },
				{  93, 33 }, { 111, 33 }, { 129, 33 }
			};
		}
		return grid;
	}

	private static boolean isMachine(ItemStack stack) {
		return stack != null && ModBlocks.machine_acid_ore_washer != null
				&& stack.getItem() == Item.getItemFromBlock(ModBlocks.machine_acid_ore_washer);
	}

	private static boolean sameFluid(FluidStack fluid, ItemStack stack) {
		if(fluid == null || stack == null || stack.getItem() != ModItems.fluid_icon) return false;
		FluidType type = Fluids.fromID(stack.getItemDamage());
		return type != null && fluid.type == type;
	}

	private static boolean produces(WasherRecipe r, ItemStack stack) {
		if(sameFluid(r.fluidOutput, stack)) return true;
		for(int i = 0; i < r.outputs.size(); i++) {
			if(NEIServerUtils.areStacksSameTypeCrafting(r.outputs.get(i).stack, stack)) return true;
		}
		return false;
	}

	private static boolean consumes(WasherRecipe r, ItemStack stack) {
		if(sameFluid(r.fluidInput, stack)) return true;
		return r.solidInput != null && r.solidInput.matchesRecipe(stack, true);
	}

	private void buildAll() {
		arecipes.clear();
		for(WasherRecipe r : AcidOreWasherRecipes.getAll()) {
			arecipes.add(new WasherCachedRecipe(r));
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
		for(WasherRecipe r : AcidOreWasherRecipes.getAll()) {
			if(produces(r, result)) arecipes.add(new WasherCachedRecipe(r));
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
		for(WasherRecipe r : AcidOreWasherRecipes.getAll()) {
			if(consumes(r, ingredient)) arecipes.add(new WasherCachedRecipe(r));
		}
	}

	@Override
	public String getRecipeName() {
		return ModBlocks.machine_acid_ore_washer != null
				? ModBlocks.machine_acid_ore_washer.getLocalizedName()
				: "Acid Ore Washer";
	}

	@Override
	public String getGuiTexture() {
		return RefStrings.MODID + ":textures/gui/nei/gui_nei.png";
	}

	@Override
	public void drawBackground(int recipe) {
		super.drawBackground(recipe);
		WasherCachedRecipe rec = (WasherCachedRecipe) this.arecipes.get(recipe);
		for(PositionedStack pos : rec.input) drawSlot(pos.relx, pos.rely);
		for(PositionedStack pos : rec.output) drawSlot(pos.relx, pos.rely);
		drawTexturedModalRect(MACHINE_X - 1, 14, 59, 87, 18, 36);
	}

	private static void drawSlot(int x, int y) {
		drawTexturedModalRect(x - 1, y - 1, 5, 87, 18, 18);
	}
}
