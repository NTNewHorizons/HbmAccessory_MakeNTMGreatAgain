package com.makentmgreatagain.items;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/**
 * 锆钛耐蚀电弧电极（1000 次耐久）：
 * <ul>
 *   <li>定位精准卡在 HBM Desh 电极（500）与土星合金电极（1500）之间；</li>
 *   <li>沿用与 {@code ItemArcElectrode} 相同的 NBT 键 {@code "durability"}，
 *       经 {@code ElectrodeHook} 兼容 HBM 大型电弧炉与本附属大型催化化工厂；</li>
 *   <li>烧尽后变为原版焦电极，不改动任何 HBM 本体源码。</li>
 * </ul>
 */
public class ItemZircaloyElectrode extends Item {

	public static final int MAX_DURABILITY = 1000;

	public ItemZircaloyElectrode() {
		setFull3D();
		setMaxStackSize(1);
		setUnlocalizedName("zircaloy_ti_electrode");
		setTextureName(MakeNTMGreatAgain.MODID + ":zircaloy_ti_electrode");
		setCreativeTab(ModCreativeTabs.TAB_GEAR);
	}

	public static int getDurability(ItemStack stack) {
		if(stack == null || !stack.hasTagCompound()) return 0;
		return stack.stackTagCompound.getInteger("durability");
	}

	/** 消耗 1 点电极耐久；达到上限（1000）返回 true 表示烧毁。 */
	public static boolean damageElectrode(ItemStack stack) {
		if(stack == null) return false;
		if(!stack.hasTagCompound()) {
			stack.stackTagCompound = new NBTTagCompound();
		}
		int durability = stack.stackTagCompound.getInteger("durability") + 1;
		stack.stackTagCompound.setInteger("durability", durability);
		return durability >= MAX_DURABILITY;
	}

	@Override
	public boolean showDurabilityBar(ItemStack stack) {
		return getDurability(stack) > 0;
	}

	@Override
	public double getDurabilityForDisplay(ItemStack stack) {
		return Math.min(1.0D, (double) getDurability(stack) / (double) MAX_DURABILITY);
	}
}
