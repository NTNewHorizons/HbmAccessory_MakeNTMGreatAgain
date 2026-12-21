package com.makentmgreatagain.blocks;

import com.makentmgreatagain.util.AddonRedstoneHelper;

import com.hbm.blocks.BlockDummyable;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModAchievements;
import com.makentmgreatagain.tileentity.TileEntityHybridCatalyticFractionTower;
import com.makentmgreatagain.tileentity.TileEntityHybridTowerPort;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 混合催化分馏塔（4×9×32 双塔催化重整装置）。
 *
 * <ul>
 *   <li>尺寸：{@code {31, 0, 1, 2, 4, 4}}（宽 4 × 长 9 × 高 32），核心位于底座中心 {@code (x=1, y=0, z=4)}；</li>
 *   <li>接口：底座 {@code y = 0} 四周共 10 个齐平流体/管道接口（短边各 2 个、东长边 4 个、西长边 2 个），与模型 {@code machinePort} 一一对应；</li>
 *   <li>碰撞箱：开启精细碰撞（{@link #useDetailedHitbox()}），底座、双塔、立罐/卧罐、9/18/27 格检修平台均可站人，空旷区域无空气墙；</li>
 *   <li>直梯：覆盖 {@link #isLadder}，玩家可沿东侧直梯（{@code y = 1..27}）穿过各层预留梯口直达 9 / 18 / 27 格检修平台。</li>
 * </ul>
 */
public class BlockHybridCatalyticFractionTower extends BlockDummyable {

	/** 结构总高（格） */
	public static final int HEIGHT = 32;

	/**
	 * 未旋转坐标系（{@code dir == WEST, rot == NORTH}）下相对核心的 11 个底台接口：
	 * {@code {dx, dy, dz, ForgeDirection.ordinal()}}。
	 * 北/南短边各 2 个（dx = -1, +1），东长边 4 个（dz = -3, -1, +1, +3），西长边 3 个（dz = -2, 0, +2）。
	 */
	private static final int[][] BASE_PORTS = {
		{ -1, 0, -4, ForgeDirection.NORTH.ordinal() },
		{  1, 0, -4, ForgeDirection.NORTH.ordinal() },
		{ -1, 0,  4, ForgeDirection.SOUTH.ordinal() },
		{  1, 0,  4, ForgeDirection.SOUTH.ordinal() },
		{  2, 0, -3, ForgeDirection.EAST.ordinal()  },
		{  2, 0, -1, ForgeDirection.EAST.ordinal()  },
		{  2, 0,  1, ForgeDirection.EAST.ordinal()  },
		{  2, 0,  3, ForgeDirection.EAST.ordinal()  },
		{ -1, 0, -2, ForgeDirection.WEST.ordinal()  },
		{ -1, 0,  0, ForgeDirection.WEST.ordinal()  },
		{ -1, 0,  2, ForgeDirection.WEST.ordinal()  }
	};

	public BlockHybridCatalyticFractionTower() {
		super(Material.iron);

		// ==================== 精细碰撞箱（未旋转坐标系：dir == WEST, rot == NORTH） ====================
		// 1. 4×9×1 混凝土底座
		this.bounding.add(AxisAlignedBB.getBoundingBox(-1.5D, 0.0D, -4.5D,  2.5D,  1.0D,  4.5D));

		// 2. 底层设备区（y = 1..8.75，9 格平台下方）：除东侧直梯入口 1 格 [1.5..2.5, -1.5..-0.5] 外全部实心，避免穿模进管网/辅助罐
		this.bounding.add(AxisAlignedBB.getBoundingBox(-1.5D, 1.0D, -4.5D,  1.5D,  8.75D,  2.5D)); // 9格平台下主体设备区
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D, 1.0D, -4.5D,  2.5D,  8.75D, -1.5D)); // 东侧直梯以北设备区
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D, 1.0D, -0.5D,  2.5D,  8.75D,  2.5D)); // 东侧直梯以南设备区

		// 3. 南端重整立罐组（y = 1..6.625）与双层卧罐（y = 1..3.5），上方空旷处不设空气墙
		this.bounding.add(AxisAlignedBB.getBoundingBox(-1.5D, 1.0D,  2.5D,  1.5D,  6.625D, 4.5D));
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D, 1.0D,  2.5D,  2.5D,  3.5D,   4.5D));

		// 4. 双分馏主塔上部（蓝塔 + 橙塔，y = 9..32）
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.5D, 9.0D, -3.5D,  1.5D, 32.0D, -1.5D)); // 蓝塔
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.5D, 9.0D, -0.5D,  1.5D, 32.0D,  1.5D)); // 橙塔

		// 5. 直梯背板（紧贴梯井西侧，y = 8.75..28 与底层设备区无缝衔接且与 x = 1.50 齐平，避免向上爬至第一层平台时被凸檐卡住）
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.0D, 8.75D, -1.5D, 1.5D, 28.0D, -0.5D));

		// 5. 9 格检修平台（可站人，梯井 [1.5..2.5, -1.5..-0.5] 留空便于上下攀爬）
		this.bounding.add(AxisAlignedBB.getBoundingBox(-1.5D, 8.75D, -4.5D, -0.5D,  9.0D,  2.5D)); // 西侧全长走道
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.5D, 8.75D, -4.5D,  1.5D,  9.0D, -3.5D)); // 北端过道
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.5D, 8.75D,  1.5D,  1.5D,  9.0D,  2.5D)); // 南端过道
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D, 8.75D, -4.5D,  2.5D,  9.0D, -1.5D)); // 东侧北段（梯口以北）
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D, 8.75D, -0.5D,  2.5D,  9.0D,  2.5D)); // 东侧南段（梯口以南）

		// 6. 18 格检修平台（可站人，梯井留空）
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.188D, 17.75D, -4.25D, 1.5D, 18.0D, -3.5D)); // 北端平台
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.188D, 17.75D,  1.5D,  1.5D, 18.0D,  2.25D)); // 南端平台
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D,   17.75D, -4.25D, 2.5D, 18.0D, -1.5D)); // 东侧北段
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D,   17.75D, -0.5D,  2.5D, 18.0D,  2.25D)); // 东侧南段

		// 7. 27 格检修平台（可站人，梯井留空）
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.188D, 26.75D, -4.25D, 1.5D, 27.0D, -3.5D)); // 北端平台
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.188D, 26.75D,  1.5D,  1.5D, 27.0D,  2.25D)); // 南端平台
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D,   26.75D, -4.25D, 2.5D, 27.0D, -1.5D)); // 东侧北段
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.5D,   26.75D, -0.5D,  2.5D, 27.0D,  2.25D)); // 东侧南段
	}

	@Override
	public boolean useDetailedHitbox() {
		return true;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12)
			return new TileEntityHybridCatalyticFractionTower();
		if(meta >= extra)
			return new TileEntityHybridTowerPort();
		return null;
	}

	@Override
	public int[] getDimensions() {
		// {上, 下, 朝向+, 朝向-, 左, 右} → dir==WEST(rot=NORTH) 时 W=1, E=2, N=4, S=4，宽 4 × 长 9 × 高 32
		return new int[] { HEIGHT - 1, 0, 2, 1, 4, 4 };
	}

	@Override
	public int getOffset() {
		return 2;
	}

	@Override
	protected int getMetaForCore(World world, int x, int y, int z, EntityPlayer player, int original) {
		ModAchievements.unlock(player, ModAchievements.big_is_good);
		return super.getMetaForCore(world, x, y, z, player, original);
	}

	/**
	 * 返回相对核心格的 10 个接口：{dx, dy, dz, ForgeDirection.ordinal()}。
	 * 与 {@link BlockDummyable#getAABBRotationOffset} 使用完全一致的 {@code rot = dir.getRotation(UP)} 旋转。
	 */
	public static int[][] getCorePorts(ForgeDirection dir) {
		ForgeDirection rot = dir.getRotation(ForgeDirection.UP);
		int[][] out = new int[BASE_PORTS.length][4];
		for(int i = 0; i < BASE_PORTS.length; i++) {
			int bx = BASE_PORTS[i][0];
			int by = BASE_PORTS[i][1];
			int bz = BASE_PORTS[i][2];
			ForgeDirection side = ForgeDirection.getOrientation(BASE_PORTS[i][3]);
			int rx, rz;
			ForgeDirection rSide;
			if(rot == ForgeDirection.EAST) {
				rx = -bz; rz = bx; rSide = rotateDirCW(side);
			} else if(rot == ForgeDirection.SOUTH) {
				rx = -bx; rz = -bz; rSide = side.getOpposite();
			} else if(rot == ForgeDirection.WEST) {
				rx = bz; rz = -bx; rSide = rotateDirCCW(side);
			} else {
				rx = bx; rz = bz; rSide = side;
			}
			out[i][0] = rx;
			out[i][1] = by;
			out[i][2] = rz;
			out[i][3] = rSide.ordinal();
		}
		return out;
	}

	private static ForgeDirection rotateDirCW(ForgeDirection d) {
		switch(d) {
		case NORTH: return ForgeDirection.EAST;
		case EAST:  return ForgeDirection.SOUTH;
		case SOUTH: return ForgeDirection.WEST;
		case WEST:  return ForgeDirection.NORTH;
		default:    return d;
		}
	}

	private static ForgeDirection rotateDirCCW(ForgeDirection d) {
		switch(d) {
		case NORTH: return ForgeDirection.WEST;
		case WEST:  return ForgeDirection.SOUTH;
		case SOUTH: return ForgeDirection.EAST;
		case EAST:  return ForgeDirection.NORTH;
		default:    return d;
		}
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		// BlockDummyable 预览渲染中 o = -getOffset()，计算 origin + port - facing * (-getOffset()) = origin + port + facing * getOffset()
		// 因此这里必须返回 corePort - dir * getOffset() 才能与核心接口完全重合
		int[][] corePorts = getCorePorts(dir);
		int o = getOffset();
		int[][] result = new int[corePorts.length][4];
		for(int i = 0; i < corePorts.length; i++) {
			result[i][0] = corePorts[i][0] - dir.offsetX * o;
			result[i][1] = corePorts[i][1] - dir.offsetY * o;
			result[i][2] = corePorts[i][2] - dir.offsetZ * o;
			result[i][3] = corePorts[i][3];
		}
		return result;
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);

		int cx = x + dir.offsetX * o;
		int cy = y + dir.offsetY * o;
		int cz = z + dir.offsetZ * o;
		for(int[] p : getCorePorts(dir)) {
			this.makeExtra(world, cx + p[0], cy + p[1], cz + p[2]);
		}
	}

	/** 东侧直梯井（未旋转坐标 lx = 2, lz = -1, dy = 1..27）允许玩家像原版梯子一样上下攀爬 */
	@Override
	public boolean isLadder(IBlockAccess world, int x, int y, int z, EntityLivingBase entity) {
		int[] core = this.findCore(world, x, y, z);
		if(core == null) return false;

		int dy = y - core[1];
		if(dy < 1 || dy > 27) return false;

		int dx = x - core[0];
		int dz = z - core[2];
		ForgeDirection dir = ForgeDirection.getOrientation(world.getBlockMetadata(core[0], core[1], core[2]) - offset);
		ForgeDirection rot = dir.getRotation(ForgeDirection.UP);

		int lx, lz;
		if(rot == ForgeDirection.EAST) {
			lx = dz; lz = -dx;
		} else if(rot == ForgeDirection.SOUTH) {
			lx = -dx; lz = -dz;
		} else if(rot == ForgeDirection.WEST) {
			lx = -dz; lz = dx;
		} else {
			lx = dx; lz = dz;
		}
		return lx == 2 && lz == -1;
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) return true;

		int[] pos = this.findCore(world, x, y, z);
		if(pos == null) return false;

		if(!(world.getTileEntity(pos[0], pos[1], pos[2]) instanceof TileEntityHybridCatalyticFractionTower))
			return false;

		FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance,
				MakeNTMGreatAgain.GUI_HYBRID_CATALYTIC_FRACTION_TOWER, world, pos[0], pos[1], pos[2]);

		return true;
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityHybridCatalyticFractionTower.class, new AddonRedstoneHelper.ComparatorReader() {
			@Override
			public int read(TileEntity core) {
				return ((TileEntityHybridCatalyticFractionTower) core).getComparatorValue();
			}
		});
	}
}
