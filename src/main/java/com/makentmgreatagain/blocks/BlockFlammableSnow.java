package com.makentmgreatagain.blocks;

import java.util.Random;

import com.hbm.handler.threading.PacketThreading;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.fluid.trait.FluidTrait.FluidReleaseType;
import com.hbm.packet.toclient.AuxParticlePacketNT;
import com.makentmgreatagain.compat.HBMVersionCompat;
import com.makentmgreatagain.init.ModBlocks;

import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

/**
 * 可燃雪块（由 4× 可燃雪球合成的固态甲烷水合物压块）。
 *
 * <p>放置在世界中时，若周围存在热源（火焰、岩浆、火把、燃烧中的熔炉、热液喷口、高亮度热发光体或下界高温环境），
 * 将在数秒内受热融化消失，并原地释放 {@code 1000 mB}「天然气」（等同于从排液管直接排出 1000 mB 天然气，
 * 完整触发 HBM 污染 / 欧罗巴洁净室气池 / 航天版大气释放结算与气体喷柱粒子）。</p>
 */
public class BlockFlammableSnow extends Block {

	private static final int RELEASE_GAS_MB = 1_000;

	public BlockFlammableSnow() {
		super(Material.craftedSnow);
		this.setStepSound(soundTypeSnow);
		this.setHardness(0.4F);
		this.setResistance(1.0F);
		this.setHarvestLevel("shovel", 0);
		this.setTickRandomly(true);
	}

	@Override
	public void onBlockAdded(World world, int x, int y, int z) {
		if(!world.isRemote && hasNearbyHeatSource(world, x, y, z)) {
			world.scheduleBlockUpdate(x, y, z, this, 40 + world.rand.nextInt(40));
		}
	}

	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
		if(!world.isRemote && hasNearbyHeatSource(world, x, y, z)) {
			world.scheduleBlockUpdate(x, y, z, this, 30 + world.rand.nextInt(30));
		}
	}

	@Override
	public void updateTick(World world, int x, int y, int z, Random rand) {
		if(world.isRemote) return;
		if(hasNearbyHeatSource(world, x, y, z)) {
			meltIntoNaturalGas(world, x, y, z, rand);
		}
	}

	/** 融化为 1000 mB 天然气并按 HBM 排液管等价规则向环境释放。 */
	private static void meltIntoNaturalGas(World world, int x, int y, int z, Random rand) {
		world.setBlockToAir(x, y, z);

		if(Fluids.GAS != null) {
			FluidTank tempTank = new FluidTank(Fluids.GAS, RELEASE_GAS_MB);
			tempTank.setFill(RELEASE_GAS_MB);
			HBMVersionCompat.onFluidRelease(world, x, y, z, Fluids.GAS, tempTank, FluidReleaseType.SPILL, RELEASE_GAS_MB);

			// 复用 HBM 原版排液管排放气体时的上升气柱粒子
			NBTTagCompound data = new NBTTagCompound();
			data.setString("type", "tower");
			data.setFloat("lift", 0.5F);
			data.setFloat("base", 0.375F);
			data.setFloat("max", 3.0F);
			data.setInteger("life", 100 + rand.nextInt(50));
			data.setInteger("color", Fluids.GAS.getColor());
			PacketThreading.createAllAroundThreadedPacket(
					new AuxParticlePacketNT(data, x + 0.5D, y + 0.5D, z + 0.5D),
					new TargetPoint(world.provider.dimensionId, x + 0.5D, y + 0.5D, z + 0.5D, 100.0D));
		}

		world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "random.fizz", 0.55F, 1.35F + rand.nextFloat() * 0.25F);
	}

	/** 判定周围（5×5×5 邻域、方块光照 > 11 或下界维度）是否存在热源。 */
	public static boolean hasNearbyHeatSource(World world, int x, int y, int z) {
		if(world == null) return false;
		if(world.provider != null && world.provider.isHellWorld) return true;
		if(world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 11) return true;

		for(int dx = -2; dx <= 2; dx++) {
			for(int dy = -2; dy <= 2; dy++) {
				for(int dz = -2; dz <= 2; dz++) {
					if(dx == 0 && dy == 0 && dz == 0) continue;
					int nx = x + dx;
					int ny = y + dy;
					int nz = z + dz;
					if(ny < 0 || ny > 255 || !world.blockExists(nx, ny, nz)) continue;
					Block b = world.getBlock(nx, ny, nz);
					if(b == null || b == Blocks.air) continue;
					if(isHeatSourceBlock(world, nx, ny, nz, b)) return true;
				}
			}
		}
		return false;
	}

	private static boolean isHeatSourceBlock(World world, int x, int y, int z, Block b) {
		if(b == Blocks.fire || b == Blocks.lava || b == Blocks.flowing_lava
				|| b == Blocks.torch || b == Blocks.lit_furnace || b == Blocks.lit_pumpkin) {
			return true;
		}
		Material mat = b.getMaterial();
		if(mat == Material.lava || mat == Material.fire) {
			return true;
		}
		if(ModBlocks.hydrothermal_vent != null && b == ModBlocks.hydrothermal_vent) {
			return true;
		}
		return b.getLightValue(world, x, y, z) >= 13;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		if(world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 10 && rand.nextInt(3) == 0) {
			world.spawnParticle("smoke",
					x + 0.15D + rand.nextDouble() * 0.7D,
					y + 1.02D,
					z + 0.15D + rand.nextDouble() * 0.7D,
					0.0D, 0.03D, 0.0D);
		}
	}
}
