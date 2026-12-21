package com.makentmgreatagain.blocks;

import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.tileentity.TileEntityRiserRig;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 海面立管钻机：7×7 平台、16 格高桁架井架。
 *
 * <p>核心格位于 7×7 足迹的中心、结构最底层；模型原点就是核心格底面中心，
 * 所以渲染时不需要额外偏移。放置时通过 {@link #getOffset()} 把整体向远离玩家的
 * 方向推 3 格，使足迹边缘贴着放置格，玩家不会被卡进机器内部。</p>
 *
 * <p>接口共 6 个：±X 两面各 3 个（核心相对 z = -3 / 0 / +3），全部朝外。
 * 每个接口同时挂电力、流体与物品物流代理，因此同一格既能接电、也能接流体输入输出；
 * 核心方块实体则同时实现收电、输电、流体收发与物品库存。</p>
 */
public class BlockRiserRig extends BlockDummyable implements ITooltipProvider {

	public BlockRiserRig() {
		super(Material.iron);

		// ==================== 精细碰撞箱（未旋转坐标系：dir == WEST, rot == NORTH） ====================
		// 渲染器叠加 90°+180°=270° 绕 Y 旋转：OBJ (-Z) 梯子面 → 碰撞箱 +X；OBJ (X) → 碰撞箱 +Z

		// 1. 7×7 底座甲板（y = 0..1.0）
		this.bounding.add(AxisAlignedBB.getBoundingBox(-3.5D, 0.0D, -3.5D,  3.5D, 1.0D,  3.5D));

		// 2. 下层设备区（y = 1.0..3.8125），前缘与下梯踏步面 x = 2.875 齐平，防止顶头卡住
		this.bounding.add(AxisAlignedBB.getBoundingBox(-2.95D, 1.0D, -2.95D,  2.875D, 3.8125D,  2.95D));

		// 3. 中层过渡平台（y = 3.8125..3.9375）及两侧矮护栏（内侧净宽 1.0 格不卡人）
		this.bounding.add(AxisAlignedBB.getBoundingBox(1.875D, 3.8125D, -0.5625D,  2.875D, 3.9375D,  0.5625D));
		this.bounding.add(AxisAlignedBB.getBoundingBox(1.875D, 3.9375D, -0.625D,   2.875D, 4.9375D, -0.50D));
		this.bounding.add(AxisAlignedBB.getBoundingBox(1.875D, 3.9375D,  0.50D,    2.875D, 4.9375D,  0.625D));

		// 4. 中层桁架与立管主体（y = 3.8125..6.25），前缘与上梯踏步面 x = 1.875 齐平
		this.bounding.add(AxisAlignedBB.getBoundingBox(-2.20D, 3.8125D, -2.20D,  1.875D, 6.25D,  2.20D));

		// 5. 上层可走检修平台（y = 6.25..6.5625，四周外沿 ±2.125）；+X 梯口 [1.875..2.125, -0.50..0.50] 留空便于上下攀爬
		this.bounding.add(AxisAlignedBB.getBoundingBox(-2.125D, 6.25D, -2.125D,  1.875D, 6.5625D,  2.125D));
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.875D, 6.25D, -2.125D,  2.125D, 6.5625D, -0.50D));
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.875D, 6.25D,  0.50D,   2.125D, 6.5625D,  2.125D));

		// 6. 上层平台四周护栏（y = 6.5625..7.5625），+X 正中 [-0.50, 0.50] 开口通向上梯
		this.bounding.add(AxisAlignedBB.getBoundingBox(-2.125D,  6.5625D, -2.125D, -1.9375D, 7.5625D,  2.125D)); // 后栏 (-X)
		this.bounding.add(AxisAlignedBB.getBoundingBox(-1.9375D, 6.5625D, -2.125D,  1.9375D, 7.5625D, -1.9375D)); // 左栏 (-Z)
		this.bounding.add(AxisAlignedBB.getBoundingBox(-1.9375D, 6.5625D,  1.9375D,  1.9375D, 7.5625D,  2.125D)); // 右栏 (+Z)
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.9375D, 6.5625D, -2.125D,  2.125D,  7.5625D, -0.50D));   // 前左栏
		this.bounding.add(AxisAlignedBB.getBoundingBox( 1.9375D, 6.5625D,  0.50D,   2.125D,  7.5625D,  2.125D));  // 前右栏

		// 7. 平台中心立管（紧贴中心管径，四周留出 >1.0 格环形走道）与上部井架收分
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.55D,  6.5625D, -0.90D,  0.55D,  8.6D,  0.90D));
		this.bounding.add(AxisAlignedBB.getBoundingBox(-1.02D,  8.6D,    -1.24D,  1.02D, 11.5D,  1.24D));
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.92D, 11.5D,    -1.06D,  0.92D, 14.0D,  1.06D));
		this.bounding.add(AxisAlignedBB.getBoundingBox(-0.94D, 14.0D,    -1.00D,  0.94D, 16.0D,  1.00D));
	}

	@Override
	public boolean useDetailedHitbox() {
		return true;
	}

	/**
	 * 两段直梯（与 {@link BlockDummyable#getAABBRotationOffset} 保持完全一致的 {@code rot = dir.getRotation(UP)} 逆变换）：
	 * <ul>
	 *   <li>下梯：{@code lx == 3, lz == 0, dy = 1..4}（底座 1.0 → 中层过渡平台 3.9375）</li>
	 *   <li>上梯：{@code lx == 2, lz == 0, dy = 3..6}（中层过渡平台 3.9375 → 上层检修平台 6.5625）</li>
	 * </ul>
	 */
	@Override
	public boolean isLadder(IBlockAccess world, int x, int y, int z, EntityLivingBase entity) {
		int[] core = this.findCore(world, x, y, z);
		if(core == null) return false;

		int dy = y - core[1];
		if(dy < 1 || dy > 6) return false;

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

		if(lz != 0) return false;
		return (lx == 3 && dy >= 1 && dy <= 4)
				|| (lx == 2 && dy >= 3 && dy <= 6);
	}

	@Override
	public int[] getDimensions() {
		// {上, 下, 模型+X, 模型-X, 模型-Z, 模型+Z}：核心格在底面中心，向上 15 格、四周各 3 格
		return new int[] {15, 0, 3, 3, 3, 3};
	}

	/**
	 * 放置时把结构整体向玩家这一侧挪 3 格，使 7×7 足迹的最外沿正好贴着
	 * 放置格，玩家站在旁边就处于碰撞体积边缘，不会被卡进机器内部。
	 */
	@Override
	public int getOffset() {
		return 3;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {

		if(meta >= 12) return new TileEntityRiserRig();

		// 6 个接口格：电力 + 流体 + 物品物流代理（实际收发由核心的 TileEntityRiserRig 负责）
		if(hasExtra(meta)) return new TileEntityProxyCombo().inventory().power().fluid();

		return null;
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		return rotatePorts(new int[][] {
			{ 3, 0, -3, ForgeDirection.EAST.ordinal()},
			{ 3, 0,  0, ForgeDirection.EAST.ordinal()},
			{ 3, 0,  3, ForgeDirection.EAST.ordinal()},
			{-3, 0, -3, ForgeDirection.WEST.ordinal()},
			{-3, 0,  0, ForgeDirection.WEST.ordinal()},
			{-3, 0,  3, ForgeDirection.WEST.ordinal()}
		}, dir);
	}

	/**
	 * 以核心格为原点的端口坐标，供核心方块实体注册端口使用。
	 *
	 * <p>{@link #getAllPorts} 返回的是「放置格相对坐标」：{@code rotatePorts} 内部
	 * 已经把 {@code -getOffset()} 的放置偏移算进去了，而核心方块实体手里只有核心坐标，
	 * 所以这里要把这个偏移加回去。</p>
	 */
	public int[][] getPortsAtCore(ForgeDirection dir) {
		int[][] ports = getAllPorts(dir);
		int o = getOffset();
		for(int[] port : ports) {
			port[0] += dir.offsetX * o;
			port[2] += dir.offsetZ * o;
		}
		return ports;
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) {
			return true;
		} else if(!player.isSneaking()) {
			int[] pos = this.findCore(world, x, y, z);
			if(pos == null) return false;
			FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance, MakeNTMGreatAgain.GUI_RISER_RIG, world, pos[0], pos[1], pos[2]);
			return true;
		}
		return true;
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);

		for(int[] port : getAllPorts(dir)) {
			this.makeExtra(world, x + port[0], y + port[1], z + port[2]);
		}
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return com.makentmgreatagain.util.AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityRiserRig.class,
				new com.makentmgreatagain.util.AddonRedstoneHelper.ComparatorReader() {
					@Override public int read(TileEntity core) { return ((TileEntityRiserRig) core).getComparatorValue(); }
				});
	}

	@Override
	@SuppressWarnings("unchecked")
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		this.addStandardInfo(stack, player, list, ext);
	}
}
