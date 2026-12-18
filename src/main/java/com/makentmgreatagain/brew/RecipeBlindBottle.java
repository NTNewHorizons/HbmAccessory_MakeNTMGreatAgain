package com.makentmgreatagain.brew;

import com.makentmgreatagain.items.ItemIndustrialBottle;

import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

/**
 * 盲盒贴标无序配方：任意成品酒瓶 + 1 张纸 = 贴上空白封条的「无标酒瓶」（保留全部真实属性，喝完揭晓真身）。
 */
public class RecipeBlindBottle implements IRecipe {

	/** 校验合成矩阵是否严格匹配「1 瓶有标满酒瓶 + 1 张纸」。 */
	public static boolean matchesMatrix(IInventory inv) {
		if(inv == null) return false;
		ItemStack bottle = null;
		boolean hasPaper = false;
		for(int i = 0; i < inv.getSizeInventory(); i++) {
			ItemStack st = inv.getStackInSlot(i);
			if(st == null) continue;
			if(ItemIndustrialBottle.isFilled(st)) {
				if(bottle != null) return false;
				BrewData d = BrewData.fromStack(st);
				if(d == null || d.blindLabel) return false;
				bottle = st;
			} else if(st.getItem() == Items.paper) {
				if(hasPaper) return false;
				hasPaper = true;
			} else {
				return false;
			}
		}
		return bottle != null && hasPaper;
	}

	/**
	 * 贴标只变更酒标而不倒空瓶内酒液：在 {@code ItemCraftedEvent} 触发、工作台扣除原料之前
	 * 标记原满瓶跳过本次空瓶返还，同时保持其它消耗酒液的配方/燃料正常返还空瓶。
	 */
	public static boolean suppressContainerReturnOnCraft(ItemStack crafted, IInventory craftMatrix) {
		if(!ItemIndustrialBottle.isBlind(crafted) || !matchesMatrix(craftMatrix)) {
			return false;
		}
		for(int i = 0; i < craftMatrix.getSizeInventory(); i++) {
			ItemStack st = craftMatrix.getStackInSlot(i);
			if(ItemIndustrialBottle.isFilled(st)) {
				ItemIndustrialBottle.markSuppressContainer(st);
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean matches(InventoryCrafting inv, World world) {
		return matchesMatrix(inv);
	}

	@Override
	public ItemStack getCraftingResult(InventoryCrafting inv) {
		for(int i = 0; i < inv.getSizeInventory(); i++) {
			ItemStack st = inv.getStackInSlot(i);
			if(ItemIndustrialBottle.isFilled(st)) {
				BrewData d = BrewData.fromStack(st);
				if(d == null) return null;
				BrewData copy = d.copy();
				copy.blindLabel = true;
				ItemStack out = ItemIndustrialBottle.createFilled(copy);
				if(st.hasTagCompound() && st.stackTagCompound.hasKey("decayTimer") && out.hasTagCompound()) {
					out.stackTagCompound.setInteger("decayTimer", st.stackTagCompound.getInteger("decayTimer"));
				}
				return out;
			}
		}
		return null;
	}

	@Override
	public int getRecipeSize() {
		return 2;
	}

	@Override
	public ItemStack getRecipeOutput() {
		return ItemIndustrialBottle.createEmpty(1);
	}
}
