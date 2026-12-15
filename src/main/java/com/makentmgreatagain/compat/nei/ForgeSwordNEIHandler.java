package com.makentmgreatagain.compat.nei;

import static codechicken.lib.gui.GuiDraw.drawTexturedModalRect;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.ModBlocks;
import com.hbm.items.ModItems;
import com.hbm.lib.RefStrings;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.forgesword.ForgeSwordItems;
import com.makentmgreatagain.forgesword.ItemAlloyBillet;
import com.makentmgreatagain.forgesword.ItemCustomForgeSword;
import com.makentmgreatagain.forgesword.ItemSwordPart;
import com.makentmgreatagain.forgesword.QuenchFluidType;
import com.makentmgreatagain.forgesword.SwordPartType;

import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * 定制锻刀流程 NEI 说明页：展示叠料起坯 → 铁砧压模 → 工作台拼胚 → 电弧炉控温 + 分级铁砧锤打 → 可选流体淬火。
 */
public class ForgeSwordNEIHandler extends TemplateRecipeHandler {

	public static final String KEY = "makentmgreatagain.custom_forge_sword";

	private static final int SLOT_Y = 22;

	public class StepEntry extends CachedRecipe {

		public final List<PositionedStack> inputs = new ArrayList<PositionedStack>();
		public final PositionedStack output;
		public final String titleKey;
		public final String noteKey;

		public StepEntry(List<ItemStack> inList, ItemStack catalyst, ItemStack out, String titleKey, String noteKey) {
			if(inList.size() == 1) {
				this.inputs.add(new PositionedStack(inList.get(0), 42, SLOT_Y));
			} else if(inList.size() == 2) {
				this.inputs.add(new PositionedStack(inList.get(0), 22, SLOT_Y));
				this.inputs.add(new PositionedStack(inList.get(1), 44, SLOT_Y));
			} else if(inList.size() >= 3) {
				this.inputs.add(new PositionedStack(inList.get(0), 10, SLOT_Y));
				this.inputs.add(new PositionedStack(inList.get(1), 30, SLOT_Y));
				this.inputs.add(new PositionedStack(inList.get(2), 50, SLOT_Y));
			}
			if(catalyst != null) {
				this.inputs.add(new PositionedStack(catalyst, 75, 31));
			}
			this.output = new PositionedStack(out, 112, SLOT_Y);
			this.titleKey = titleKey;
			this.noteKey = noteKey;
		}

		@Override
		public List<PositionedStack> getIngredients() {
			return this.inputs;
		}

		@Override
		public PositionedStack getResult() {
			return this.output;
		}
	}

	private List<StepEntry> buildCatalog() {
		List<StepEntry> list = new ArrayList<StepEntry>();
		if(ForgeSwordItems.alloy_billet == null || ForgeSwordItems.custom_forge_sword == null) return list;

		ItemStack steelBillet = ItemAlloyBillet.createSampleBillet("steel", 4);
		ItemStack goldBillet = ItemAlloyBillet.createSampleBillet("gold", 2);
		ItemStack blade = ItemSwordPart.createPartFromBillet(SwordPartType.BLADE_VANILLA, steelBillet);
		ItemStack grip = ItemSwordPart.createPartFromBillet(SwordPartType.GRIP_STANDARD, steelBillet);
		ItemStack pommel = ItemSwordPart.createPartFromBillet(SwordPartType.POMMEL_PLAIN, goldBillet);
		ItemStack guard = ItemSwordPart.createPartFromBillet(SwordPartType.GUARD_STRAIGHT, goldBillet);
		ItemStack blank = ItemCustomForgeSword.assembleBlank(blade, grip, pommel, guard);

		ItemStack forged = blank.copy();
		ItemCustomForgeSword.getOrCreateData(forged).setInteger("State", ItemCustomForgeSword.STATE_FORGED);
		ItemCustomForgeSword.recomputeAndCacheDurability(forged);

		ItemStack quenched = forged.copy();
		ItemCustomForgeSword.applyQuenchPreview(quenched, QuenchFluidType.WATER);

		// 1. 叠料起坯
		List<ItemStack> s1 = new ArrayList<ItemStack>();
		s1.add(new ItemStack(ModItems.ingot_steel, 1));
		s1.add(new ItemStack(ModItems.ingot_tungsten, 1));
		list.add(new StepEntry(s1, null, steelBillet,
				"nei.forgesword.step1.title", "nei.forgesword.step1.note"));

		// 2. 铁砧压模出部件（钢模不消耗）
		List<ItemStack> s2 = new ArrayList<ItemStack>();
		s2.add(steelBillet);
		s2.add(new ItemStack(ForgeSwordItems.sword_mold, 1, SwordPartType.BLADE_VANILLA.meta));
		list.add(new StepEntry(s2, new ItemStack(ModBlocks.anvil_steel, 1), blade,
				"nei.forgesword.step2.title", "nei.forgesword.step2.note"));

		// 3. 工作台拼装生剑胚（护手可选）
		List<ItemStack> s3 = new ArrayList<ItemStack>();
		s3.add(blade);
		s3.add(grip);
		s3.add(pommel);
		list.add(new StepEntry(s3, guard, blank,
				"nei.forgesword.step3.title", "nei.forgesword.step3.note"));

		// 4. 电弧炉控温 + Shift+右键架上分级铁砧 + 粉碎锤敲击锻打
		List<ItemStack> s4 = new ArrayList<ItemStack>();
		s4.add(blank);
		s4.add(new ItemStack(ModItems.smashing_hammer, 1));
		list.add(new StepEntry(s4, new ItemStack(ModBlocks.machine_arc_furnace, 1), forged,
				"nei.forgesword.step4.title", "nei.forgesword.step4.note"));

		// 5. 可选流体淬火 vs 直接风冷
		List<ItemStack> s5 = new ArrayList<ItemStack>();
		s5.add(forged);
		s5.add(new ItemStack(Items.water_bucket, 1));
		list.add(new StepEntry(s5, new ItemStack(ModItems.scrap, 1), quenched,
				"nei.forgesword.step5.title", "nei.forgesword.step5.note"));

		return list;
	}

	@Override
	public void loadCraftingRecipes(String outputId, Object... results) {
		if(KEY.equals(outputId)) {
			arecipes.clear();
			arecipes.addAll(buildCatalog());
		} else {
			super.loadCraftingRecipes(outputId, results);
		}
	}

	@Override
	public void loadCraftingRecipes(ItemStack result) {
		arecipes.clear();
		if(result == null || result.getItem() == null) return;
		if(result.getItem() == ForgeSwordItems.alloy_billet
				|| result.getItem() == ForgeSwordItems.sword_part
				|| result.getItem() == ForgeSwordItems.sword_mold
				|| result.getItem() == ForgeSwordItems.custom_forge_sword) {
			arecipes.addAll(buildCatalog());
		}
	}

	@Override
	public void loadUsageRecipes(String inputId, Object... ingredients) {
		if(KEY.equals(inputId)) {
			arecipes.clear();
			arecipes.addAll(buildCatalog());
		} else {
			super.loadUsageRecipes(inputId, ingredients);
		}
	}

	@Override
	public void loadUsageRecipes(ItemStack ingredient) {
		arecipes.clear();
		if(ingredient == null || ingredient.getItem() == null) return;
		if(ingredient.getItem() == ForgeSwordItems.alloy_billet
				|| ingredient.getItem() == ForgeSwordItems.sword_part
				|| ingredient.getItem() == ForgeSwordItems.sword_mold
				|| ingredient.getItem() == ForgeSwordItems.custom_forge_sword
				|| ingredient.getItem() == ModItems.smashing_hammer) {
			arecipes.addAll(buildCatalog());
		}
	}

	@Override
	public String getRecipeName() {
		return I18nUtil.resolveKey("nei.forgesword.title");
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
		drawTexturedModalRect(74, 14, 166, 0, 18, 16);
	}

	@Override
	public void drawExtras(int recipe) {
		if(recipe < 0 || recipe >= arecipes.size()) return;
		CachedRecipe cr = arecipes.get(recipe);
		if(!(cr instanceof StepEntry)) return;
		StepEntry entry = (StepEntry) cr;

		Minecraft mc = Minecraft.getMinecraft();
		mc.fontRenderer.drawString(I18nUtil.resolveKey(entry.titleKey), 6, 4, 0x383838);
		mc.fontRenderer.drawSplitString(I18nUtil.resolveKey(entry.noteKey), 6, 49, 154, 0x4C4C4C);
	}
}
