package com.makentmgreatagain.world;

import java.util.Random;

import com.makentmgreatagain.config.ModConfig;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.MapGenBase;
import net.minecraftforge.common.BiomeDictionary;

/**
 * 跨区块零级联可燃冰矿床生成器（接入 HBM {@link com.hbm.world.gen.MapGenChainloader}，
 * 同步提供欧罗巴区块提供器复用的确定性雕刻接口）。
 *
 * <ul>
 *   <li>单片矿床水平面积约 <b>9 区块</b>（默认水平半径 {@code 24~29} 格，自然椭圆 + 边缘波纹，均值约 2,300 格² ≈ 9.0 区块）；</li>
 *   <li>垂直分布严格位于层高 <b>Y = 10 ~ 24</b> 格，中央厚度饱满、边缘自然收薄，仅替换宿主岩（主世界石头 / 欧罗巴 Eeloo岩石）；</li>
 *   <li>采用 {@code MapGenBase} 邻域区块确定性采样，仅写入当前正在生成的单区块 {@code Block[65536]}，彻底避免连锁区块加载与边界断层。</li>
 * </ul>
 */
public class MapGenGasHydrate extends MapGenBase {

	private static final long EUROPA_SEED_SALT = 0x5A7E4C9B2F1D83L;
	/** 欧罗巴每 N 区块生成一个约 9 区块大小的可燃冰矿床（85 → 约 10.6% 覆盖率）。 */
	public static final int EUROPA_RESERVOIR_SPACING = 85;

	public MapGenGasHydrate() {
		// 最大水平延伸约 29 * 1.10 * 1.13 ≈ 36 格 < 3 区块（48 格）
		this.range = 3;
	}

	@Override
	protected void func_151538_a(World world, int offsetX, int offsetZ, int chunkX, int chunkZ, Block[] blocks) {
		if(!ModConfig.gasHydrateWorldgenEnabled) return;
		if(world == null || world.provider == null || world.provider.dimensionId != 0) return;
		if(ModBlocks.ore_gas_hydrate == null) return;

		BiomeGenBase biome = null;
		if(world.getWorldChunkManager() != null) {
			biome = world.getWorldChunkManager().getBiomeGenAt((offsetX << 4) + 8, (offsetZ << 4) + 8);
		}
		int spacing = isHydrateRichBiome(biome)
				? ModConfig.gasHydrateRichSpacing
				: ModConfig.gasHydrateNormalSpacing;
		if(spacing <= 0 || this.rand.nextInt(spacing) != 0) return;

		int rMin = Math.max(8, Math.min(34, ModConfig.gasHydrateRadiusMin));
		int rMax = Math.max(rMin, Math.min(34, ModConfig.gasHydrateRadiusMax));
		double baseRadius = rMin + this.rand.nextDouble() * (rMax - rMin);

		int minY = Math.max(1, Math.min(120, ModConfig.gasHydrateMinY));
		int maxY = Math.max(minY, Math.min(125, ModConfig.gasHydrateMaxY));

		carveReservoirIntoChunk(this.rand, offsetX, offsetZ, chunkX, chunkZ,
				baseRadius, minY, maxY, blocks, ModBlocks.ore_gas_hydrate, Blocks.stone);
	}

	/**
	 * 供欧罗巴区块提供器 {@code provideChunk} 在生成 {@code Block[65536]} 阶段调用：
	 * 跨区块零级联生成约 9 区块面积、层高 Y=10~24 的 Eeloo 可燃冰矿层。
	 */
	public static void carveChunkEuropa(long worldSeed, int chunkX, int chunkZ,
			Block[] blocks, Block depositBlock, Block hostRock) {
		if(!ModConfig.gasHydrateWorldgenEnabled) return;
		if(depositBlock == null || hostRock == null || blocks == null) return;

		int spacing = EUROPA_RESERVOIR_SPACING;
		int rMin = Math.max(8, Math.min(34, ModConfig.gasHydrateRadiusMin));
		int rMax = Math.max(rMin, Math.min(34, ModConfig.gasHydrateRadiusMax));
		int minY = Math.max(1, Math.min(120, ModConfig.gasHydrateMinY));
		int maxY = Math.max(minY, Math.min(125, ModConfig.gasHydrateMaxY));

		long baseSeed = worldSeed ^ EUROPA_SEED_SALT;
		Random r = new Random(baseSeed);
		long mulX = r.nextLong();
		long mulZ = r.nextLong();

		int scanRange = 3;
		for(int ox = chunkX - scanRange; ox <= chunkX + scanRange; ox++) {
			for(int oz = chunkZ - scanRange; oz <= chunkZ + scanRange; oz++) {
				r.setSeed(((long) ox * mulX) ^ ((long) oz * mulZ) ^ baseSeed);
				if(r.nextInt(spacing) != 0) continue;
				double baseRadius = rMin + r.nextDouble() * (rMax - rMin);
				carveReservoirIntoChunk(r, ox, oz, chunkX, chunkZ,
						baseRadius, minY, maxY, blocks, depositBlock, hostRock);
			}
		}
	}

	/** 将以 (offsetX, offsetZ) 为起源的单个大型可燃冰矿床裁切并写入当前区块 (chunkX, chunkZ) 的方块数组。 */
	private static void carveReservoirIntoChunk(Random rand, int offsetX, int offsetZ,
			int chunkX, int chunkZ, double baseRadius, int minY, int maxY,
			Block[] blocks, Block depositBlock, Block hostRock) {
		int centerX = (offsetX << 4) + rand.nextInt(16);
		int centerZ = (offsetZ << 4) + rand.nextInt(16);

		// 面积守恒椭圆变形（stretch ∈ [0.90, 1.10]）+ 有机边缘波纹
		double stretch = 0.90D + rand.nextDouble() * 0.20D;
		double rx = baseRadius * stretch;
		double rz = baseRadius / stretch;
		double angle = rand.nextDouble() * Math.PI * 2.0D;
		double cosA = Math.cos(angle);
		double sinA = Math.sin(angle);
		double phase1 = rand.nextDouble() * Math.PI * 2.0D;
		double phase2 = rand.nextDouble() * Math.PI * 2.0D;

		int chunkMinX = chunkX << 4;
		int chunkMinZ = chunkZ << 4;
		double maxReach = Math.max(rx, rz) * 1.16D + 1.0D;
		if(chunkMinX + 15 < centerX - maxReach || chunkMinX > centerX + maxReach) return;
		if(chunkMinZ + 15 < centerZ - maxReach || chunkMinZ > centerZ + maxReach) return;

		double cy = (minY + maxY) * 0.5D;
		double rY = Math.max(1.5D, (maxY - minY) * 0.5D + 0.5D);
		double invRY2 = 1.0D / (rY * rY);

		for(int bx = 0; bx < 16; bx++) {
			int wx = chunkMinX + bx;
			double dx = wx - centerX;
			for(int bz = 0; bz < 16; bz++) {
				int wz = chunkMinZ + bz;
				double dz = wz - centerZ;

				double ux = (dx * cosA + dz * sinA) / rx;
				double uz = (-dx * sinA + dz * cosA) / rz;
				double dist2 = ux * ux + uz * uz;
				if(dist2 > 1.32D) continue;

				double theta = Math.atan2(uz, ux);
				double edgeScale = 1.0D + 0.08D * Math.sin(3.0D * theta + phase1)
						+ 0.045D * Math.cos(5.0D * theta + phase2);
				double hNorm2 = dist2 / (edgeScale * edgeScale);
				if(hNorm2 >= 1.0D) continue;

				// 扁平沉积层剖面：中央饱满占据 Y=minY..maxY，边缘自然收薄
				double hTerm = hNorm2 * hNorm2 * 0.35D + hNorm2 * 0.65D;
				int colBase = ((bx << 4) | bz) << 8;

				for(int by = minY; by <= maxY; by++) {
					int index = colBase | by;
					if(blocks[index] != hostRock) continue;
					double dy = by - cy;
					double vTerm = (dy * dy) * invRY2;
					if(hTerm + vTerm <= 1.0D) {
						blocks[index] = depositBlock;
					}
				}
			}
		}
	}

	private static boolean isHydrateRichBiome(BiomeGenBase biome) {
		if(biome == null) return false;
		return BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.COLD)
				|| BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SNOWY)
				|| BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.OCEAN)
				|| (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.WATER)
						&& !BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SWAMP));
	}
}
