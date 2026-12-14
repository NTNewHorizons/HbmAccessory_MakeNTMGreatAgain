package com.makentmgreatagain.europa;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/**
 * 工作台无序修复带有强酸腐蚀度（{@code mnga_acid_corr}）的护甲：
 * 1 件已腐蚀护甲 + 1~8 个耐酸防腐覆层 → 按覆层剩余时长按比例消减腐蚀度（每 180 秒抵 1%，15 分钟覆层修 5%）。
 */
public class RecipeRepairCorrodedArmor implements IRecipe {

	/** 每 1% 腐蚀度所需的覆层有效防护秒数（900 秒 / 15 分钟 = 5%）。 */
	public static final float SECONDS_PER_PERCENT = 180.0F;

	/** 计算单个耐酸覆层可清除的腐蚀百分比（0 表示剩余时长不足半格/无效，不允许白嫖）。 */
	public static int getRepairPercent(ItemStack cladding) {
		if(!ItemAcidProofMod.isSupportedAcidCladding(cladding)) return 0;
		if(ItemAcidProofMod.isInfiniteCladding(cladding)) {
			return 100;
		}
		int remainingSec = ItemAcidProofMod.getRemainingSeconds(cladding);
		if(remainingSec <= 0) return 0;
		return Math.min(100, Math.round(remainingSec / SECONDS_PER_PERCENT));
	}

	private static int getArmorCorrosion(ItemStack stack) {
		if(stack == null || stack.getItem() == null || stack.stackTagCompound == null) return 0;
		if(!stack.stackTagCompound.hasKey(BlockAcidNuclearSeawater.TAG_ARMOR_ACID_CORR)) return 0;
		return Math.max(0, stack.stackTagCompound.getInteger(BlockAcidNuclearSeawater.TAG_ARMOR_ACID_CORR));
	}

	@Override
	public boolean matches(InventoryCrafting inv, World world) {
		ItemStack armor = null;
		int claddingCount = 0;

		for(int i = 0; i < inv.getSizeInventory(); i++) {
			ItemStack st = inv.getStackInSlot(i);
			if(st == null) continue;
			if(ItemAcidProofMod.isSupportedAcidCladding(st)) {
				if(getRepairPercent(st) <= 0) return false;
				claddingCount++;
				if(claddingCount > 8) return false;
			} else if(getArmorCorrosion(st) > 0) {
				if(armor != null) return false;
				armor = st;
			} else {
				return false;
			}
		}

		return armor != null && claddingCount > 0;
	}

	@Override
	public ItemStack getCraftingResult(InventoryCrafting inv) {
		ItemStack armor = null;
		int claddingCount = 0;
		int totalRepair = 0;

		for(int i = 0; i < inv.getSizeInventory(); i++) {
			ItemStack st = inv.getStackInSlot(i);
			if(st == null) continue;
			if(ItemAcidProofMod.isSupportedAcidCladding(st)) {
				int rep = getRepairPercent(st);
				if(rep <= 0) return null;
				claddingCount++;
				if(claddingCount > 8) return null;
				totalRepair += rep;
			} else if(getArmorCorrosion(st) > 0) {
				if(armor != null) return null;
				armor = st;
			} else {
				return null;
			}
		}

		if(armor == null || claddingCount <= 0 || totalRepair <= 0) return null;

		ItemStack out = armor.copy();
		out.stackSize = 1;
		NBTTagCompound tag = out.stackTagCompound;
		if(tag == null) return out;

		int cur = Math.max(0, tag.getInteger(BlockAcidNuclearSeawater.TAG_ARMOR_ACID_CORR));
		int next = cur - totalRepair;
		if(next <= 0) {
			tag.removeTag(BlockAcidNuclearSeawater.TAG_ARMOR_ACID_CORR);
			if(tag.hasNoTags()) {
				out.stackTagCompound = null;
			}
		} else {
			tag.setInteger(BlockAcidNuclearSeawater.TAG_ARMOR_ACID_CORR, next);
		}
		return out;
	}

	@Override
	public int getRecipeSize() {
		return 9;
	}

	@Override
	public ItemStack getRecipeOutput() {
		return null;
	}
}
