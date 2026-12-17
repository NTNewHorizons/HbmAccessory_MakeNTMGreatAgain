package com.makentmgreatagain.europa;

import java.util.Random;

import com.hbm.blocks.generic.BlockNTMGlassCT;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModBlocks;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 正压工业风幕气流帘（由 {@link BlockAirCurtainEmitter} 自动投射，零 TileEntity 开销）：
 * <ul>
 *   <li>继承 {@link BlockNTMGlassCT}（renderLayer = 1 半透明混合 + HBM 原生连接纹理 + 自动隐藏相邻内面）；</li>
 *   <li>零碰撞、不可选中、可被放置方块直接替换，玩家/生物/掉落物可自由穿行且不遮挡身后容器交互；</li>
 *   <li>在 {@link EuropaCleanRoomManager} 中构成严格气密分隔面，将相邻超大空间无门隔断为独立洁净室。</li>
 * </ul>
 */
public class BlockAirCurtainField extends BlockNTMGlassCT {

	public BlockAirCurtainField() {
		super(1, MakeNTMGreatAgain.MODID + ":air_curtain_field", Material.glass, false);
		setBlockName("air_curtain_field");
		setBlockUnbreakable();
		setResistance(5.0F);
		setLightOpacity(0);
		setLightLevel(0.15F);
		setStepSound(soundTypeGlass);
		setCreativeTab(null);
	}

	@Override
	public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
		return null;
	}

	@Override
	public boolean canCollideCheck(int meta, boolean fullHit) {
		return false;
	}

	@Override
	public boolean isReplaceable(IBlockAccess world, int x, int y, int z) {
		return true;
	}

	@Override
	public int getMobilityFlag() {
		return 1;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block == this;
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		if(world.isRemote) return;
		if(!hasActiveSourceEmitter(world, x, y, z, world.getBlockMetadata(x, y, z) & 7)) {
			world.setBlockToAir(x, y, z);
		}
	}

	/** 沿反吹方向回溯检查是否仍有对应运行中的风幕发生器支撑（防止非常规破坏留下孤立残留气流）。 */
	private static boolean hasActiveSourceEmitter(World world, int x, int y, int z, int blowDirOrd) {
		ForgeDirection back = ForgeDirection.getOrientation(blowDirOrd).getOpposite();
		for(int d = 1; d <= TileEntityAirCurtainEmitter.MAX_RANGE; d++) {
			int sx = x + back.offsetX * d;
			int sy = y + back.offsetY * d;
			int sz = z + back.offsetZ * d;
			if(sy < 0 || sy > 255) return false;
			if(!world.blockExists(sx, sy, sz)) return true; // 区块未加载时保守保留，不误清
			Block b = world.getBlock(sx, sy, sz);
			if(b == ModBlocks.air_curtain_emitter) {
				int emMeta = world.getBlockMetadata(sx, sy, sz);
				return (emMeta & 7) == blowDirOrd && (emMeta & 8) != 0;
			}
			if(b == ModBlocks.air_curtain_field && (world.getBlockMetadata(sx, sy, sz) & 7) == blowDirOrd) {
				continue;
			}
			return false;
		}
		return false;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		if(rand.nextInt(7) != 0) return;
		ForgeDirection dir = ForgeDirection.getOrientation(world.getBlockMetadata(x, y, z) & 7);
		double px = x + 0.15D + rand.nextDouble() * 0.70D;
		double py = y + 0.15D + rand.nextDouble() * 0.70D;
		double pz = z + 0.15D + rand.nextDouble() * 0.70D;
		// 沿出风方向飘动的极淡青白层流微粒（reddust 参数为 RGB 偏移）
		world.spawnParticle("reddust",
				px + dir.offsetX * 0.15D,
				py + dir.offsetY * 0.15D,
				pz + dir.offsetZ * 0.15D,
				-0.25D, 0.92D, 0.98D);
	}
}
