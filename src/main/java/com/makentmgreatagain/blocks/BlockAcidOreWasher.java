package com.makentmgreatagain.blocks;

import com.makentmgreatagain.util.AddonRedstoneHelper;

import com.hbm.blocks.BlockDummyable;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.tileentity.TileEntityAcidOreWasher;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 工业酸洗洗矿机（7×3×4 重工业多方块，沿用 HBM 原版洗矿机厚重底盘与 8 接口布局）。
 */
public class BlockAcidOreWasher extends BlockDummyable {

	public BlockAcidOreWasher() {
		super(Material.iron);

		// 1 格厚重型混凝土基座
		this.bounding.add(AxisAlignedBB.getBoundingBox(-3.5, 0, -1.5, 3.5, 1, 1.5));
		// 前端酸洗釜
		this.bounding.add(AxisAlignedBB.getBoundingBox(0.5, 1, -1.5, 3.5, 3.25, 1.5));
		// 中段双刀粉碎仓
		this.bounding.add(AxisAlignedBB.getBoundingBox(-2.25, 1, -1.5, 0.25, 3.25, -0.75));
		this.bounding.add(AxisAlignedBB.getBoundingBox(-2.25, 1, 0.75, 0.25, 3.25, 1.5));
		this.bounding.add(AxisAlignedBB.getBoundingBox(-2.25, 1, -1.5, -2, 3.25, 1.5));
		this.bounding.add(AxisAlignedBB.getBoundingBox(0, 1, -1.5, 0.25, 3.25, 1.5));
		this.bounding.add(AxisAlignedBB.getBoundingBox(-2, 1, -0.75, 0, 2, 0.75));
		// 尾端双塔氯气洗气与管汇区
		this.bounding.add(AxisAlignedBB.getBoundingBox(-3.4, 1, -1.3, -2.25, 4.0, 1.3));
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntityAcidOreWasher();
		if(meta >= 6) return new TileEntityProxyCombo().inventory().power().fluid();
		return null;
	}

	@Override
	public int[] getDimensions() {
		return new int[] { 3, 0, 3, 3, 1, 1 };
	}

	@Override
	public int getOffset() {
		return 3;
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		return rotatePorts(new int[][] {
			{ 0, 0,  3, ForgeDirection.SOUTH.ordinal() },
			{ 0, 0, -3, ForgeDirection.NORTH.ordinal() },
			{ 1, 0,  0, ForgeDirection.EAST.ordinal() },
			{-1, 0,  0, ForgeDirection.WEST.ordinal() },
			{ 1, 0,  2, ForgeDirection.EAST.ordinal() },
			{-1, 0,  2, ForgeDirection.WEST.ordinal() },
			{ 1, 0, -2, ForgeDirection.EAST.ordinal() },
			{-1, 0, -2, ForgeDirection.WEST.ordinal() }
		}, dir);
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);

		for(int[] offset : getAllPorts(dir)) {
			this.makeExtra(world, x + offset[0], y + offset[1], z + offset[2]);
		}
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) {
			return true;
		} else if(!player.isSneaking()) {
			int[] pos = this.findCore(world, x, y, z);
			if(pos == null) return false;
			FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance,
					MakeNTMGreatAgain.GUI_ACID_ORE_WASHER, world, pos[0], pos[1], pos[2]);
			return true;
		} else {
			return false;
		}
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityAcidOreWasher.class, new AddonRedstoneHelper.ComparatorReader() {
			@Override
			public int read(TileEntity core) {
				return ((TileEntityAcidOreWasher) core).getComparatorValue();
			}
		});
	}
}
