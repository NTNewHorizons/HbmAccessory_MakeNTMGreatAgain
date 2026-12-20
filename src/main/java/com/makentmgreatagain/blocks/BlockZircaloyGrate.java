package com.makentmgreatagain.blocks;

import java.util.List;

import com.hbm.blocks.IRadResistantBlock;
import com.hbm.blocks.generic.BlockGrate;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.compat.HBMVersionCompat;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;

/**
 * 锆钛耐酸金属格栅：复用 HBM 8 档高度工业格栅渲染与放置逻辑，
 * 具备高防爆（90.0F）、耐酸抗蚀、气密（洁净室白名单）与辐射屏蔽属性。
 */
public class BlockZircaloyGrate extends BlockGrate implements IRadResistantBlock {

	@SideOnly(Side.CLIENT)
	private IIcon zircSideIcon;

	public BlockZircaloyGrate() {
		super(Material.iron);
		setBlockName("zircaloy_grate");
		setStepSound(HBMVersionCompat.plateMetalSound());
		setHardness(10.0F);
		setResistance(90.0F);
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setHarvestLevel("pickaxe", 2);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister iconRegister) {
		this.blockIcon = iconRegister.registerIcon(MakeNTMGreatAgain.MODID + ":zircaloy_grate_top");
		this.zircSideIcon = iconRegister.registerIcon(MakeNTMGreatAgain.MODID + ":zircaloy_grate_side");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int metadata) {
		return (side == 0 || side == 1) ? this.blockIcon : this.zircSideIcon;
	}

	@Override
	public int getResistance() {
		return 1;
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		String desc = StatCollector.translateToLocal("tile.zircaloy_grate.desc");
		if(desc != null && !desc.equals("tile.zircaloy_grate.desc")) {
			list.add(EnumChatFormatting.GRAY + desc);
		}
	}
}
