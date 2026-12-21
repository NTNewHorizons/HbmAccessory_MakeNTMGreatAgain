package com.makentmgreatagain.blocks;

import java.util.Random;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.tileentity.TileEntityAdvancedAutocrafter;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

/**
 * 高级自动工作台。
 */
public class BlockAdvancedAutocrafter extends BlockContainer {

	@SideOnly(Side.CLIENT)
	private IIcon iconTop;
	@SideOnly(Side.CLIENT)
	private IIcon iconBottom;

	public BlockAdvancedAutocrafter() {
		super(Material.iron);
		setHardness(5.0F);
		setResistance(15.0F);
		setStepSound(soundTypeMetal);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityAdvancedAutocrafter();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.blockIcon = reg.registerIcon(MakeNTMGreatAgain.MODID + ":machine_advanced_autocrafter_side");
		this.iconTop = reg.registerIcon(MakeNTMGreatAgain.MODID + ":machine_advanced_autocrafter_top");
		this.iconBottom = reg.registerIcon(MakeNTMGreatAgain.MODID + ":machine_advanced_autocrafter_bottom");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		if(side == 1) return this.iconTop;
		if(side == 0) return this.iconBottom;
		return this.blockIcon;
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) return true;
		if(player.isSneaking()) return false;
		if(world.getTileEntity(x, y, z) instanceof TileEntityAdvancedAutocrafter) {
			player.openGui(MakeNTMGreatAgain.instance, MakeNTMGreatAgain.GUI_ADVANCED_AUTOCRAFTER, world, x, y, z);
			return true;
		}
		return false;
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		TileEntity te = world.getTileEntity(x, y, z);
		if(te instanceof TileEntityAdvancedAutocrafter) {
			TileEntityAdvancedAutocrafter crafter = (TileEntityAdvancedAutocrafter) te;
			Random rand = world.rand;
			for(int i = 0; i < crafter.getSizeInventory(); i++) {
				ItemStack stack = crafter.getStackInSlot(i);
				if(stack != null) {
					float rx = rand.nextFloat() * 0.8F + 0.1F;
					float ry = rand.nextFloat() * 0.8F + 0.1F;
					float rz = rand.nextFloat() * 0.8F + 0.1F;
					while(stack.stackSize > 0) {
						int dropCount = Math.min(stack.stackSize, rand.nextInt(21) + 10);
						stack.stackSize -= dropCount;
						ItemStack drop = new ItemStack(stack.getItem(), dropCount, stack.getItemDamage());
						if(stack.hasTagCompound()) {
							drop.setTagCompound((NBTTagCompound) stack.getTagCompound().copy());
						}
						EntityItem ei = new EntityItem(world, x + rx, y + ry, z + rz, drop);
						ei.motionX = rand.nextGaussian() * 0.05F;
						ei.motionY = rand.nextGaussian() * 0.05F + 0.2F;
						ei.motionZ = rand.nextGaussian() * 0.05F;
						world.spawnEntityInWorld(ei);
					}
					crafter.setInventorySlotContents(i, null);
				}
			}
			world.func_147453_f(x, y, z, block);
		}
		super.breakBlock(world, x, y, z, block, meta);
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		TileEntity te = world.getTileEntity(x, y, z);
		return te instanceof TileEntityAdvancedAutocrafter ? ((TileEntityAdvancedAutocrafter) te).getComparatorValue() : 0;
	}
}
