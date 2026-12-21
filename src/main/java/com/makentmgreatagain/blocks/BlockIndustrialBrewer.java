package com.makentmgreatagain.blocks;

import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 工业酿造机（Industrial Brewer）：沿用旧版催化重整装置（1.0.27_X4775）的 3D 模型、UV 与三段阶梯式多方块结构。
 * 支持多路线自由特调、伽马辐照速陈、自定义酒标 NBT 与专属酒瓶灌装。
 */
public class BlockIndustrialBrewer extends BlockDummyable {

	private static final int[] UPPER_RIGHT_DIM = new int[] { 3, -3, 1, 0, -1, 2 };
	private static final int[] TOWER_LEFT_DIM = new int[] { 6, -3, 1, 1, 2, 0 };

	public BlockIndustrialBrewer() {
		super(Material.iron);
		setHardness(5.0F);
		setResistance(15.0F);
		setStepSound(soundTypeMetal);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntityIndustrialBrewer();
		if(meta >= 6) return new TileEntityProxyCombo().inventory().fluid().power();
		return null;
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) return true;
		if(!player.isSneaking()) {
			int[] pos = this.findCore(world, x, y, z);
			if(pos == null) return false;
			TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
			if(te instanceof TileEntityIndustrialBrewer) {
				((TileEntityIndustrialBrewer) te).noteOperator(player.getCommandSenderName());
			}
			FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance,
					MakeNTMGreatAgain.GUI_INDUSTRIAL_BREWER, world, pos[0], pos[1], pos[2]);
			return true;
		}
		return false;
	}

	@Override
	protected boolean checkRequirement(World world, int x, int y, int z, ForgeDirection dir, int o) {
		return super.checkRequirement(world, x, y, z, dir, o)
				&& MultiblockHandlerXR.checkSpace(world, x + dir.offsetX * o, y + dir.offsetY * o, z + dir.offsetZ * o, UPPER_RIGHT_DIM, x, y, z, dir)
				&& MultiblockHandlerXR.checkSpace(world, x + dir.offsetX * o, y + dir.offsetY * o, z + dir.offsetZ * o, TOWER_LEFT_DIM, x, y, z, dir);
	}

	/**
	 * 返回相对核心（core）的 6 个地面齐平接口偏移：{dx, dy, dz, 外法向 ordinal}。
	 * 与 {@link BlockIndustrialFermenter#getPortOffsets(ForgeDirection)} 保持同一套核心坐标系，
	 * 供 {@link TileEntityIndustrialBrewer} 直接基于核心坐标注册电力/流体 TilePort。
	 */
	public static List<int[]> getPortOffsets(ForgeDirection dir) {
		ForgeDirection rot = dir.getRotation(ForgeDirection.DOWN);
		List<int[]> ports = new ArrayList<int[]>(6);

		// 前后长边（dir- / dir+）：各 2 个接口（X = -1, +1；Z = ±1；y = 0）
		for(int sideX : new int[] { -1, 1 }) {
			int sx = rot.offsetX * sideX;
			int sz = rot.offsetZ * sideX;
			ports.add(new int[] { sx - dir.offsetX, 0, sz - dir.offsetZ, dir.getOpposite().ordinal() });
			ports.add(new int[] { sx + dir.offsetX, 0, sz + dir.offsetZ, dir.ordinal() });
		}

		// 左右短边（rot+ / rot-）：各 1 个接口（X = ±2；Z = 0；y = 0）
		ports.add(new int[] { rot.offsetX * 2, 0, rot.offsetZ * 2, rot.ordinal() });
		ports.add(new int[] { -rot.offsetX * 2, 0, -rot.offsetZ * 2, rot.getOpposite().ordinal() });

		return ports;
	}

	/** 返回相对“玩家放置点”的接口坐标（BlockDummyable 预览与 fillSpace 均基于放置点加偏移）。 */
	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		List<int[]> offsets = getPortOffsets(dir);
		int[][] ports = new int[offsets.size()][4];
		for(int i = 0; i < offsets.size(); i++) {
			int[] p = offsets.get(i);
			ports[i][0] = p[0] - dir.offsetX * getOffset();
			ports[i][1] = p[1];
			ports[i][2] = p[2] - dir.offsetZ * getOffset();
			ports[i][3] = p[3];
		}
		return ports;
	}

	@Override
	protected void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);
		int cx = x + dir.offsetX * o;
		int cy = y + dir.offsetY * o;
		int cz = z + dir.offsetZ * o;
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, UPPER_RIGHT_DIM, this, dir);
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, TOWER_LEFT_DIM, this, dir);

		// getAllPorts(dir) 已减过 dir * getOffset()（相对放置点 x,y,z），因此直接加在 x,y,z 上即精准落到核心+接口位
		for(int[] port : getAllPorts(dir)) {
			this.makeExtra(world, x + port[0], y + port[1], z + port[2]);
		}
	}

	@Override
	public int[] getDimensions() {
		return new int[] { 2, 0, 1, 1, 2, 2 };
	}

	@Override
	public int getOffset() {
		return 1;
	}

	@Override
	public int[][] getAllDimensions() {
		return new int[][] {
			getDimensions(),
			UPPER_RIGHT_DIM,
			TOWER_LEFT_DIM
		};
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityIndustrialBrewer.class, new AddonRedstoneHelper.ComparatorReader() {
			@Override
			public int read(TileEntity core) {
				return ((TileEntityIndustrialBrewer) core).getComparatorValue();
			}
		});
	}
}
