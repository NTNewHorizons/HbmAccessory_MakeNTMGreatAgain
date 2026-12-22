package com.makentmgreatagain.world;

import java.util.Locale;
import java.util.Random;

import com.makentmgreatagain.config.ModConfig;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.BiomeGenSnow;
import net.minecraft.world.gen.MapGenBase;

/**
 * 跨区块零级联可燃冰矿床生成器（接入 HBM {@link com.hbm.world.gen.MapGenChainloader}，
 * 同步提供欧罗巴区块提供器复用的确定性雕刻接口）。
 *
 * <ul>
 *   <li><b>主世界</b>：严格仅在<b>冰川 / 冰刺</b>地形（冰刺平原、冰原、冰山、冻洋/冻河及第三方模组冰川/冰刺群系）下方生成，其余群系完全不生成；</li>
 *   <li><b>欧罗巴</b>：仅绑定欧罗巴的<b>浮冰山/冰川（TERRAIN_ICE）</b>与<b>冰岩断层冰锥带（TERRAIN_SINKHOLE）</b>下方生成；</li>
 *   <li>单片矿床水平面积约 <b>9 区块</b>（默认水平半径 {@code 24~29} 格，面积守恒椭圆 + 有机边缘波纹），层高严格位于 <b>Y = 10 ~ 24</b> 格。</li>
 * </ul>
 */
public class MapGenGasHydrate extends MapGenBase {

	private static final int BIOME_NONE = 0;
	private static final int BIOME_GLACIER = 1;
	private static final int BIOME_ICE_SPIKES = 2;

	public MapGenGasHydrate() {
		// 最大水平延伸约 29 * 1.10 * 1.13 ≈ 36 格 < 3 区块（48 格）
		this.range = 3;
	}

	@Override
	protected void func_151538_a(World world, int offsetX, int offsetZ, int chunkX, int chunkZ, Block[] blocks) {
		if(!ModConfig.gasHydrateWorldgenEnabled) return;
		if(world == null || world.provider == null || world.provider.dimensionId != 0) return;
		if(ModBlocks.ore_gas_hydrate == null) return;
		if(world.getWorldChunkManager() == null) return;

		int centerX = (offsetX << 4) + this.rand.nextInt(16);
		int centerZ = (offsetZ << 4) + this.rand.nextInt(16);

		BiomeGenBase biome = world.getWorldChunkManager().getBiomeGenAt(centerX, centerZ);
		int biomeKind = classifyGlacierOrIceSpikeBiome(biome);
		if(biomeKind == BIOME_NONE) return;

		int spacing = (biomeKind == BIOME_ICE_SPIKES)
				? ModConfig.gasHydrateIceSpikeSpacing
				: ModConfig.gasHydrateGlacierSpacing;
		if(spacing <= 0 || this.rand.nextInt(spacing) != 0) return;

		int rMin = Math.max(8, Math.min(34, ModConfig.gasHydrateRadiusMin));
		int rMax = Math.max(rMin, Math.min(34, ModConfig.gasHydrateRadiusMax));
		double baseRadius = rMin + this.rand.nextDouble() * (rMax - rMin);

		int minY = Math.max(1, Math.min(120, ModConfig.gasHydrateMinY));
		int maxY = Math.max(minY, Math.min(125, ModConfig.gasHydrateMaxY));

		carveReservoirCenteredIntoChunk(this.rand, centerX, centerZ, chunkX, chunkZ,
				baseRadius, minY, maxY, blocks, ModBlocks.ore_gas_hydrate, Blocks.stone, null, null, null);
	}

	/**
	 * 供欧罗巴区块提供器 {@code provideChunk} 调用：
	 * 在指定冰川 / 冰岩冰锥地貌锚点 {@code (centerX, centerZ)} 下方确定性雕刻一片约 9 区块、层高 Y=10~24 的可燃冰矿床。
	 *
	 * @param hostRock      主宿主岩（Eeloo 岩石）
	 * @param altRock1      深海沟薄覆岩备选 1（玄武岩，仅在上方仍有实体岩盖、不接触海水时允许替换）
	 * @param altRock2      深海沟薄覆岩备选 2（片麻岩，同上）
	 * @param seaBlock      酸腐核海水方块（用于保护海床表层，防止矿床穿透进海水）
	 */
	public static void carveAnchoredEuropaReservoir(long worldSeed, int centerX, int centerZ,
			int chunkX, int chunkZ, Block[] blocks, Block depositBlock,
			Block hostRock, Block altRock1, Block altRock2, Block seaBlock) {
		if(!ModConfig.gasHydrateWorldgenEnabled) return;
		if(depositBlock == null || hostRock == null || blocks == null) return;

		long seed = worldSeed ^ 0x5A7E4C9B2F1D83L
				^ ((long) centerX * 341873128712L)
				^ ((long) centerZ * 132897987541L);
		Random r = new Random(seed);

		int rMin = Math.max(8, Math.min(34, ModConfig.gasHydrateRadiusMin));
		int rMax = Math.max(rMin, Math.min(34, ModConfig.gasHydrateRadiusMax));
		double baseRadius = rMin + r.nextDouble() * (rMax - rMin);

		int minY = Math.max(1, Math.min(120, ModConfig.gasHydrateMinY));
		int maxY = Math.max(minY, Math.min(125, ModConfig.gasHydrateMaxY));

		carveReservoirCenteredIntoChunk(r, centerX, centerZ, chunkX, chunkZ,
				baseRadius, minY, maxY, blocks, depositBlock, hostRock, altRock1, altRock2, seaBlock);
	}

	/** 将以世界坐标 (centerX, centerZ) 为中心的单片可燃冰矿床裁切并写入当前区块 (chunkX, chunkZ) 的方块数组。 */
	private static void carveReservoirCenteredIntoChunk(Random rand, int centerX, int centerZ,
			int chunkX, int chunkZ, double baseRadius, int minY, int maxY,
			Block[] blocks, Block depositBlock, Block hostRock,
			Block altRock1, Block altRock2, Block seaBlock) {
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
					Block cur = blocks[index];
					if(cur != hostRock) {
						boolean canAlt = (cur != null && (cur == altRock1 || cur == altRock2))
								&& by + 1 < 255
								&& blocks[colBase | (by + 1)] != null
								&& blocks[colBase | (by + 1)] != seaBlock
								&& blocks[colBase | (by + 1)] != Blocks.water
								&& blocks[colBase | (by + 1)] != Blocks.flowing_water;
						if(!canAlt) continue;
					}
					double dy = by - cy;
					double vTerm = (dy * dy) * invRY2;
					if(hTerm + vTerm <= 1.0D) {
						blocks[index] = depositBlock;
					}
				}
			}
		}
	}

	/**
	 * 判定主世界群系是否属于「冰川 / 冰刺」地形：
	 * <ul>
	 *   <li>{@link #BIOME_ICE_SPIKES}：原版冰刺平原（ID 140）以及模组冰刺 / 冰川群系；</li>
	 *   <li>{@link #BIOME_GLACIER}：原版冰原 / 冰山（{@link BiomeGenSnow}）、冻洋、冻河及低温冰川类模组群系；</li>
	 *   <li>{@link #BIOME_NONE}：其他所有群系（含普通海洋、冷针叶林、森林、平原、沙漠等），一律不生成。</li>
	 * </ul>
	 */
	public static int classifyGlacierOrIceSpikeBiome(BiomeGenBase biome) {
		if(biome == null) return BIOME_NONE;

		int id = biome.biomeID;
		// 原版 1.7.10 冰刺平原（Ice Plains Spikes = icePlains.biomeID + 128 = 140）
		if(id == BiomeGenBase.icePlains.biomeID + 128) {
			return BIOME_ICE_SPIKES;
		}
		// 原版冰原 / 冰山及其变体（BiomeGenSnow 仅涵盖冰原、冰山、冰刺平原，不含冷针叶林）
		if(biome instanceof BiomeGenSnow
				|| id == BiomeGenBase.icePlains.biomeID
				|| id == BiomeGenBase.iceMountains.biomeID
				|| id == BiomeGenBase.iceMountains.biomeID + 128) {
			return BIOME_GLACIER;
		}
		// 原版冻洋 / 冻河
		if(id == BiomeGenBase.frozenOcean.biomeID || id == BiomeGenBase.frozenRiver.biomeID) {
			return BIOME_GLACIER;
		}

		// 兼容第三方地形模组的冰川 / 冰刺群系（须为低温冰冻群系）
		String rawName = biome.biomeName;
		if(rawName != null && biome.temperature <= 0.15F) {
			String lower = rawName.toLowerCase(Locale.ROOT);
			if(lower.contains("glacier") || lower.contains("glacial")
					|| (lower.contains("ice") && lower.contains("spike"))
					|| rawName.contains("冰刺") || rawName.contains("冰川")) {
				return BIOME_ICE_SPIKES;
			}
			if(lower.contains("ice plains") || lower.contains("ice mountains")
					|| lower.contains("frozen ocean") || lower.contains("frozen_ocean")
					|| lower.contains("iceberg")
					|| rawName.contains("冰原") || rawName.contains("冰山") || rawName.contains("冻洋")) {
				return BIOME_GLACIER;
			}
		}

		return BIOME_NONE;
	}
}
