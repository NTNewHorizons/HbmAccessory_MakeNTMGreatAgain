package com.makentmgreatagain.blocks;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.IPersistentInfoProvider;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.tileentity.IPersistentNBT;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.hbm.util.BobMathUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.tileentity.TileEntityUndergroundDrill;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 地下开采钻（一体化 3×6×6 重型工业钻采多方块）：
 * <ul>
 *   <li>完整 3×3×6 连续底盘与机架：{@code X ∈ [-1, +1], Y ∈ [0, 2], Z ∈ [-5, 0]}；</li>
 *   <li>前段 3×3×2 门架钻塔顶部：{@code X ∈ [-1, +1], Y ∈ [3, 5], Z ∈ [-1, 0]}；</li>
 *   <li>两侧共 4 个齐平能源/流体接口：{@code (±1, 0, -2)} 与 {@code (±1, 0, -4)}。</li>
 * </ul>
 */
public class BlockUndergroundDrill extends BlockDummyable implements IPersistentInfoProvider {

	private static final int[] MAST_TOP_DIM = new int[] { 5, -3, 1, 1, 0, 1 };

	public BlockUndergroundDrill() {
		super(Material.iron);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntityUndergroundDrill();
		if(meta >= 6) return new TileEntityProxyCombo(false, true, true);
		return null;
	}

	@Override
	public int[] getDimensions() {
		// U=2 (Y=0..2), D=0, N=1, S=1 (X=-1..+1), W=0, E=5 (Z=-5..0) -> 完整 3×3×6 矩形底盘与机身
		return new int[] { 2, 0, 1, 1, 0, 5 };
	}

	@Override
	public int getOffset() {
		return 0;
	}

	@Override
	public int[][] getAllDimensions() {
		return new int[][] {
			getDimensions(),
			MAST_TOP_DIM
		};
	}

	@Override
	protected boolean checkRequirement(World world, int x, int y, int z, ForgeDirection dir, int o) {
		return super.checkRequirement(world, x, y, z, dir, o)
				&& MultiblockHandlerXR.checkSpace(world, x + dir.offsetX * o, y + dir.offsetY * o, z + dir.offsetZ * o, MAST_TOP_DIM, x, y, z, dir);
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		return rotatePorts(new int[][] {
			{-2, 0, 1, ForgeDirection.SOUTH.ordinal()},
			{-4, 0, 1, ForgeDirection.SOUTH.ordinal()},
			{-2, 0, -1, ForgeDirection.NORTH.ordinal()},
			{-4, 0, -1, ForgeDirection.NORTH.ordinal()}
		}, dir);
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);
		MultiblockHandlerXR.fillSpace(world, x + dir.offsetX * o, y + dir.offsetY * o, z + dir.offsetZ * o, MAST_TOP_DIM, this, dir);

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
			FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance, MakeNTMGreatAgain.GUI_UNDERGROUND_DRILL, world, pos[0], pos[1], pos[2]);
			return true;
		} else {
			return true;
		}
	}

	@Override
	public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
		return IPersistentNBT.getDrops(world, x, y, z, this);
	}

	@Override
	public void addInformation(ItemStack stack, NBTTagCompound persistentTag, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GREEN + BobMathUtil.getShortNumber(persistentTag.getLong("power")) + "HE");
		for(int i = 0; i < 2; i++) {
			FluidTank tank = new FluidTank(Fluids.NONE, 0);
			tank.readFromNBT(persistentTag, "t" + i);
			list.add(EnumChatFormatting.YELLOW + "" + tank.getFill() + "/" + tank.getMaxFill() + "mB " + tank.getTankType().getLocalizedName());
		}
	}
}
