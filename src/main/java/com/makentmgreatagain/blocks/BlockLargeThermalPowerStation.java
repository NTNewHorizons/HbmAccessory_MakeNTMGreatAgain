package com.makentmgreatagain.blocks;

import com.hbm.blocks.BlockDummyable;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.util.fauxpointtwelve.BlockPos;
import com.makentmgreatagain.tileentity.TileEntityLargeThermalPowerStation;
import com.makentmgreatagain.tileentity.TileEntityLargeThermalPowerStationPort;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModAchievements;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 大型火力发电站：7×9×5 主体 + 14 格总高烟囱的多方块机器。
 *
 * <p>模型以核心格 (0, 0, 0) 为中心，沿 X 轴宽 7 格（−3.5…3.5）、沿 Z 轴长 9 格（−4.5…4.5）、
 * 底部厂房高 5 格（Y=0…5），后部高架火炬风主烟囱额外伸出 9 格至 Y=14（Y=5…13 由额外多方块碰撞体填充）。</p>
 *
 * <p>两个长侧面各 3 个接口（共 6 个），位于最底层（X=±3, Y=0, Z=−3, 0, +3）：
 * 每个接口由专用代理 TE 暴露物品、流体输入和电力输出接口；实际资源转发依赖核心
 * TE 实现相应库存、流体发送/接收与电力 provider 接口。右键打开操作 GUI。</p>
 */
public class BlockLargeThermalPowerStation extends BlockDummyable {

	public BlockLargeThermalPowerStation() {
		super(Material.iron);
	}

	@Override
	public int[] getDimensions() {
		// {上, 下, 北, 南, 西, 东}：高 5 格、长 9 格、宽 7 格，核心格居中
		return new int[] {4, 0, 4, 4, 3, 3};
	}

	/**
	 * 烟囱额外碰撞范围（相对于核心格）：Y=+5..+13（共 9 格高），X=-1..+1，Z=-4..-2（模型坐标系朝南）。
	 */
	private static final int[] CHIMNEY_DIMENSIONS = new int[] {13, -5, 4, -2, 1, 1};

	/**
	 * 前部 4 格锅炉区顶层额外碰撞范围（相对于核心格）：Y=+5（总高 6 格），X=-3..+3，Z=+1..+4（模型坐标系朝南）。
	 */
	private static final int[] BOILER_TOP_DIMENSIONS = new int[] {5, -5, -1, 4, 3, 3};

	@Override
	public int getOffset() {
		// 点击正面（南侧）最外一列时，核心格在点击格向里 4 格处
		return 4;
	}

	@Override
	protected int getMetaForCore(World world, int x, int y, int z, EntityPlayer player, int original) {
		ModAchievements.unlock(player, ModAchievements.good_is_big);
		return super.getMetaForCore(world, x, y, z, player, original);
	}

	/**
	 * 6 个接口相对核心格的偏移（朝南时）：X=±3 两个长侧面，Z=−3, 0, +3，全部在最底层 Y=0。
	 */
	private static final int[][] PORTS_MODEL = {
			{ 3, 0, -3, ForgeDirection.EAST.ordinal()},
			{ 3, 0,  0, ForgeDirection.EAST.ordinal()},
			{ 3, 0,  3, ForgeDirection.EAST.ordinal()},
			{-3, 0, -3, ForgeDirection.WEST.ordinal()},
			{-3, 0,  0, ForgeDirection.WEST.ordinal()},
			{-3, 0,  3, ForgeDirection.WEST.ordinal()},
	};

	private static int[] rotateXZ(int x, int z, ForgeDirection dir) {
		switch(dir) {
		case EAST:	return new int[] { z, -x};
		case NORTH:	return new int[] {-x, -z};
		case WEST:	return new int[] {-z,  x};
		case SOUTH:
		default:	return new int[] { x,  z};
		}
	}

	private static ForgeDirection rotateFace(ForgeDirection face, ForgeDirection dir) {
		int[] r = rotateXZ(face.offsetX, face.offsetZ, dir);
		for(ForgeDirection d : new ForgeDirection[] {ForgeDirection.NORTH, ForgeDirection.SOUTH, ForgeDirection.WEST, ForgeDirection.EAST}) {
			if(d.offsetX == r[0] && d.offsetZ == r[1]) return d;
		}
		return face;
	}

	/** 4 个接口相对核心格的坐标（已按机器朝向旋转）。 */
	public int[][] getPortsAtCore(ForgeDirection dir) {
		int[][] out = new int[PORTS_MODEL.length][4];
		for(int i = 0; i < PORTS_MODEL.length; i++) {
			int[] p = rotateXZ(PORTS_MODEL[i][0], PORTS_MODEL[i][2], dir);
			ForgeDirection face = rotateFace(ForgeDirection.getOrientation(PORTS_MODEL[i][3]), dir);
			out[i] = new int[] {p[0], PORTS_MODEL[i][1], p[1], face.ordinal()};
		}
		return out;
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		int[][] ports = getPortsAtCore(dir);
		for(int[] port : ports) {
			port[0] -= dir.offsetX * getOffset();
			port[2] -= dir.offsetZ * getOffset();
		}
		return ports;
	}

	@Override
	protected boolean checkRequirement(World world, int x, int y, int z, ForgeDirection dir, int o) {
		if(!super.checkRequirement(world, x, y, z, dir, o)) return false;

		int cx = x + dir.offsetX * o, cy = y + dir.offsetY * o, cz = z + dir.offsetZ * o;
		if(!MultiblockHandlerXR.checkSpace(world, cx, cy, cz, CHIMNEY_DIMENSIONS, x, y, z, dir)) return false;
		return MultiblockHandlerXR.checkSpace(world, cx, cy, cz, BOILER_TOP_DIMENSIONS, x, y, z, dir);
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);

		// 填充烟囱上方 Y=5..13 以及前部 4 格锅炉区顶层 Y=5（总高 6 格）的多方块碰撞格
		int cx = x + dir.offsetX * o, cy = y + dir.offsetY * o, cz = z + dir.offsetZ * o;
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, CHIMNEY_DIMENSIONS, this, dir);
		MultiblockHandlerXR.fillSpace(world, cx, cy, cz, BOILER_TOP_DIMENSIONS, this, dir);

		// 端口格升级为 extra 元数据并确保代理 TE 立即就位且缓存核心坐标
		for(int[] port : getPortsAtCore(dir)) {
			int px = cx + port[0], py = cy + port[1], pz = cz + port[2];
			this.makeExtra(world, px, py, pz);
			TileEntity portTe = world.getTileEntity(px, py, pz);
			if(!(portTe instanceof TileEntityLargeThermalPowerStationPort)) {
				portTe = new TileEntityLargeThermalPowerStationPort();
				world.setTileEntity(px, py, pz, portTe);
			}
			((TileEntityLargeThermalPowerStationPort) portTe).cachedPosition = new BlockPos(cx, cy, cz);
			portTe.markDirty();
		}
	}

	@Override
	public void onBlockAdded(World world, int x, int y, int z) {
		super.onBlockAdded(world, x, y, z);

		if(world.isRemote) {
			int meta = world.getBlockMetadata(x, y, z);
			if(hasExtra(meta) && world.getTileEntity(x, y, z) == null) {
				TileEntity te = createNewTileEntity(world, meta);
				if(te != null) {
					te.xCoord = x;
					te.yCoord = y;
					te.zCoord = z;
					world.setTileEntity(x, y, z, te);
				}
			}
		}
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntityLargeThermalPowerStation();
		// 接口格：物品 + 流体接收代理，以及电力/流体发送桥接
		if(hasExtra(meta)) return new TileEntityLargeThermalPowerStationPort();
		return null;
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return com.makentmgreatagain.util.AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityLargeThermalPowerStation.class,
				new com.makentmgreatagain.util.AddonRedstoneHelper.ComparatorReader() {
					@Override public int read(TileEntity core) { return ((TileEntityLargeThermalPowerStation) core).getComparatorValue(); }
				});
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) return true;
		int[] core = findCore(world, x, y, z);
		if(core == null || !(world.getTileEntity(core[0], core[1], core[2]) instanceof TileEntityLargeThermalPowerStation)) return false;
		FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance,
				MakeNTMGreatAgain.GUI_LARGE_THERMAL_POWER_STATION, world, core[0], core[1], core[2]);
		return true;
	}
}
