package com.makentmgreatagain.compat.nei;

import static codechicken.lib.gui.GuiDraw.drawTexturedModalRect;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.ModBlocks;
import com.hbm.lib.RefStrings;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.herosword.HeroSwordItems;

import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * 英雄剑特殊淬炼 NEI 配方页（10 阶核爆中心淬炼、16 阶 DFC 钨箱超载辐照）。
 */
public class HeroSwordForgeHandler extends TemplateRecipeHandler {

	public static final String KEY = "makentmgreatagain.hero_sword_forge";

	private static final int SLOT_Y = 22;

	public class SpecialEntry extends CachedRecipe {

		public final List<PositionedStack> inputs = new ArrayList<PositionedStack>();
		public final PositionedStack output;
		public final String titleKey;
		public final String noteKey;

		public SpecialEntry(List<ItemStack> inList, ItemStack catalyst, ItemStack out, String titleKey, String noteKey) {
			if(inList.size() == 1) {
				this.inputs.add(new PositionedStack(inList.get(0), 42, SLOT_Y));
			} else if(inList.size() == 2) {
				this.inputs.add(new PositionedStack(inList.get(0), 22, SLOT_Y));
				this.inputs.add(new PositionedStack(inList.get(1), 44, SLOT_Y));
			} else if(inList.size() >= 3) {
				this.inputs.add(new PositionedStack(inList.get(0), 12, SLOT_Y));
				this.inputs.add(new PositionedStack(inList.get(1), 32, SLOT_Y));
				this.inputs.add(new PositionedStack(inList.get(2), 52, SLOT_Y));
			}
			if(catalyst != null) {
				this.inputs.add(new PositionedStack(catalyst, 75, 31));
			}
			this.output = new PositionedStack(out, 110, SLOT_Y);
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

	private List<SpecialEntry> buildCatalog() {
		List<SpecialEntry> list = new ArrayList<SpecialEntry>();
		if(HeroSwordItems.hero_sword_09_crystallized == null) return list;

		// 1. 10 阶：真实核爆中心 0~10 格淬炼
		List<ItemStack> in10 = new ArrayList<ItemStack>();
		in10.add(new ItemStack(HeroSwordItems.hero_sword_09_crystallized, 1));
		list.add(new SpecialEntry(
				in10,
				new ItemStack(ModBlocks.nuke_gadget, 1),
				new ItemStack(HeroSwordItems.hero_sword_10_nuke_quenched, 1),
				"nei.hero_sword.nuke.title",
				"nei.hero_sword.nuke.note"));

		// 2. 16 阶：DFC 发射器 + 钨箱（>40,000,000 能量，亚戎龙素 4 倍）
		List<ItemStack> in16 = new ArrayList<ItemStack>();
		in16.add(new ItemStack(HeroSwordItems.hero_sword_15_neutron, 1));
		in16.add(new ItemStack(ModBlocks.crate_tungsten, 1));
		list.add(new SpecialEntry(
				in16,
				new ItemStack(ModBlocks.dfc_emitter, 1),
				new ItemStack(HeroSwordItems.hero_sword_16_hero_steel, 1),
				"nei.hero_sword.dfc.title",
				"nei.hero_sword.dfc.note"));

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
		if(result == null) return;
		for(SpecialEntry entry : buildCatalog()) {
			if(entry.output.item != null && entry.output.item.getItem() == result.getItem()) {
				arecipes.add(entry);
			}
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
		if(ingredient == null) return;
		Item it = ingredient.getItem();
		for(SpecialEntry entry : buildCatalog()) {
			boolean match = false;
			for(PositionedStack ps : entry.inputs) {
				if(ps.item != null && ps.item.getItem() == it) {
					match = true;
					break;
				}
			}
			if(match) arecipes.add(entry);
		}
	}

	@Override
	public String getRecipeName() {
		return I18nUtil.resolveKey("nei.hero_sword_forge.name");
	}

	@Override
	public String getGuiTexture() {
		return RefStrings.MODID + ":textures/gui/nei/gui_nei.png";
	}

	@Override
	public void drawBackground(int recipe) {
		super.drawBackground(recipe);
		SpecialEntry entry = (SpecialEntry) arecipes.get(recipe);
		for(PositionedStack ps : entry.inputs) {
			// 中间催化剂位放竖框里，其余原料画普通槽位
			if(ps.relx == 75 && ps.rely == 31) continue;
			drawSlot(ps.relx, ps.rely);
		}
		drawSlot(entry.output.relx, entry.output.rely);
		drawTexturedModalRect(74, 14, 59, 87, 18, 36);
	}

	private static void drawSlot(int x, int y) {
		drawTexturedModalRect(x - 1, y - 1, 5, 87, 18, 18);
	}

	@Override
	public void drawExtras(int recipe) {
		SpecialEntry entry = (SpecialEntry) arecipes.get(recipe);
		Minecraft mc = Minecraft.getMinecraft();
		String title = I18nUtil.resolveKey(entry.titleKey);
		String note = I18nUtil.resolveKey(entry.noteKey);
		int tw = mc.fontRenderer.getStringWidth(title);
		int nw = mc.fontRenderer.getStringWidth(note);
		mc.fontRenderer.drawString(title, Math.max(2, (166 - tw) / 2), 3, 0x3A3A3A);
		mc.fontRenderer.drawString(note, Math.max(2, (166 - nw) / 2), 53, 0x4A4A4A);
	}

	@Override
	public int recipiesPerPage() {
		return 2;
	}
}
