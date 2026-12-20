package com.makentmgreatagain.blocks;

import java.util.List;

import com.hbm.blocks.machine.BlockFluidBarrel;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.tileentity.TileEntityZircaloyBarrel;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * 锆钛合金流体桶（24,000 mB）：耐高温、耐强腐蚀、不可装反物质、免疫欧罗巴酸雨与风暴风蚀。
 */
public class BlockZircaloyBarrel extends BlockFluidBarrel {

	public static final int CAPACITY = 24_000;

	public BlockZircaloyBarrel() {
		super(Material.iron, CAPACITY);
		setBlockName("barrel_zircaloy_ti");
		setBlockTextureName("makentmgreatagain:barrel_zircaloy_ti");
		setStepSound(Block.soundTypeMetal);
		setHardness(3.0F);
		setResistance(15.0F);
		setHarvestLevel("pickaxe", 2);
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityZircaloyBarrel(CAPACITY);
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("tile.barrel_zircaloy_ti.cap"));
		list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocal("tile.barrel_zircaloy_ti.hot"));
		list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocal("tile.barrel_zircaloy_ti.corrosive"));
		list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocal("tile.barrel_zircaloy_ti.storm"));
		list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal("tile.barrel_zircaloy_ti.no_antimatter"));
	}
}
