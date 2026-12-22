package com.makentmgreatagain.europa;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import com.hbm.blocks.BlockEnums.EnumStoneType;
import com.hbm.blocks.generic.BlockDepth;
import com.hbm.blocks.generic.BlockOre;
import com.hbm.config.GeneralConfig;
import com.hbm.config.WorldConfig;
import com.hbm.inventory.FluidStack;
import com.hbm.world.feature.BedrockOre;
import com.makentmgreatagain.config.GlobalConfig;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.world.OreVeinPlacer;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.util.Vec3;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraft.world.gen.feature.WorldGenMinable;

/**
 * 「欧罗巴失联」多地貌酸海世界区块生成器（纯 Java 8，双版本通用）：
 * <ul>
 *   <li><b>4 大特色地貌</b>：
 *     <ol>
 *       <li>酸雾深海与浅海陆架（出生点周边 135 格必为浅海，保障孤台-01 稳居海上）；</li>
 *       <li>硫蚀礁岛（Eeloo岩石/核蚀岩/裸露石灰石崖壁，提供可扩张陆地建厂区与表层石灰石）；</li>
 *       <li>黑玄武岩热液火山脊（玄武岩/片麻岩/黑曜石峰脊与地表热液/岩浆池，富集钨/朱砂/深岩脉）；</li>
 *       <li>极地酸霜浮冰架（厚重浮冰/冰层悬空漂浮在深海海沟之上，可采天然冰源并直潜深渊）。</li>
 *     </ol>
 *   </li>
 *   <li>基础岩层全部替换为 {@link ModBlocks#eeloo_rock}（Eeloo岩石），彻底禁止原版矿石与外部模组矿物；</li>
 *   <li>遵循「无石油、无煤炭、无氟石、无钽铁矿」设定：不生成原油、褐煤、页岩气、氟石与钽铁矿；</li>
 *   <li>生成 HBM 其余工业/核素矿、片麻岩矿、深层岩石/深层矿、地核裂隙、深海结核与热液喷口；</li>
 *   <li>非长流程模式下生成 HBM 基岩矿；长流程模式（含 528 联动）下严格禁止基岩矿生成。</li>
 * </ul>
 */
public class ChunkProviderEuropaLost implements IChunkProvider {

	private static final int TERRAIN_OCEAN    = 0;
	private static final int TERRAIN_ATOLL    = 1;
	private static final int TERRAIN_VOLCANO  = 2;
	private static final int TERRAIN_ICE      = 3;
	private static final int TERRAIN_ARCH     = 4;
	private static final int TERRAIN_SINKHOLE = 5;

	/** 抖动网格尺寸：152 格（9.5 区块）一格、90% 出现率 -> 平均约 10 区块必遇一处礁岛 / 火山脊 / 小型冰川。 */
	private static final double FEATURE_CELL_SIZE = 152.0D;
	private static final double LAND_THRESHOLD    = 0.36D;
	private static final double COAST_THRESHOLD   = 0.14D;

	private static final class FeatureNode {
		final double cx;
		final double cz;
		final double radius;
		final double cosA;
		final double sinA;
		final double invStretchX;
		final double invStretchZ;
		final int terrain;
		final double peakHeight;
		final double breachAngle;
		final double ribPhase;

		FeatureNode(double cx, double cz, double radius, double angle, double stretchX, double stretchZ,
				int terrain, double peakHeight, double breachAngle, double ribPhase) {
			this.cx = cx;
			this.cz = cz;
			this.radius = radius;
			this.cosA = Math.cos(angle);
			this.sinA = Math.sin(angle);
			this.invStretchX = 1.0D / stretchX;
			this.invStretchZ = 1.0D / stretchZ;
			this.terrain = terrain;
			this.peakHeight = peakHeight;
			this.breachAngle = breachAngle;
			this.ribPhase = ribPhase;
		}
	}

	private static boolean spaceBedrockMethodChecked = false;
	private static Method spaceBedrockGenerateAuto = null;

	/** 卤硝岩层位生成版本号：调整密度/范围后递增，触发旧存档已生成区块增量补刷。 */
	public static final byte HALONITER_RETROGEN_VERSION = 2;
	private static final Object HALONITER_STATIC_LOCK = new Object();
	private static long haloniterStaticSeed = Long.MIN_VALUE;
	private static NoiseGeneratorPerlin haloniterStaticNoiseX;
	private static NoiseGeneratorPerlin haloniterStaticNoiseY;
	private static NoiseGeneratorPerlin haloniterStaticNoiseZ;
	private static final double[][] HALONITER_STATIC_CACHE_X = new double[16][56];
	private static final double[][] HALONITER_STATIC_CACHE_Z = new double[16][56];

	private final World worldObj;
	private final long seed;
	private final Random rand;
	private NoiseGeneratorPerlin haloniterNoiseX;
	private NoiseGeneratorPerlin haloniterNoiseY;
	private NoiseGeneratorPerlin haloniterNoiseZ;
	private final double[][] haloniterCacheX = new double[16][56];
	private final double[][] haloniterCacheZ = new double[16][56];

	public ChunkProviderEuropaLost(World world, long seed) {
		this.worldObj = world;
		this.seed = seed;
		this.rand = new Random(seed);
	}

	/** 确定性 2D 值噪声，范围 [0, 1]。 */
	private double valueNoise2D(double x, double z, long salt) {
		return staticValueNoise2D(this.seed, x, z, salt);
	}

	private static double staticValueNoise2D(long worldSeed, double x, double z, long salt) {
		int xi = (int) Math.floor(x);
		int zi = (int) Math.floor(z);
		double xf = x - xi;
		double zf = z - zi;
		double u = xf * xf * (3.0D - 2.0D * xf);
		double v = zf * zf * (3.0D - 2.0D * zf);

		double n00 = staticHash01(worldSeed, xi,     zi,     salt);
		double n10 = staticHash01(worldSeed, xi + 1, zi,     salt);
		double n01 = staticHash01(worldSeed, xi,     zi + 1, salt);
		double n11 = staticHash01(worldSeed, xi + 1, zi + 1, salt);

		double nx0 = n00 + (n10 - n00) * u;
		double nx1 = n01 + (n11 - n01) * u;
		return nx0 + (nx1 - nx0) * v;
	}

	/** 火山地热无雨/无雪热区半径（覆盖整座火山口、玄武岩坡体及炽热外缘）。 */
	public static final double VOLCANO_DRY_INNER_RADIUS = 68.0D;
	public static final double VOLCANO_DRY_OUTER_RADIUS = 86.0D;
	private static final double[] EMPTY_VOLCANO_COORDS = new double[0];
	private static final Map<World, VolcanoHeartSnapshot> VOLCANO_HEART_CACHE =
			new WeakHashMap<World, VolcanoHeartSnapshot>();

	/** 单轮/单 tick 按维度缓存的已加载火山核心水平坐标快照（避免每台机器重复全表扫描 loadedTileEntityList）。 */
	public static final class VolcanoHeartSnapshot {
		public final long worldSeed;
		public final boolean isRemote;
		/** 交错保存 [x0, z0, x1, z1, ...] */
		public final double[] heartXZ;
		final long worldTick;
		final int loadedTeSize;

		public VolcanoHeartSnapshot(long worldSeed, boolean isRemote, double[] heartXZ, long worldTick, int loadedTeSize) {
			this.worldSeed = worldSeed;
			this.isRemote = isRemote;
			this.heartXZ = (heartXZ != null) ? heartXZ : EMPTY_VOLCANO_COORDS;
			this.worldTick = worldTick;
			this.loadedTeSize = loadedTeSize;
		}

		public int getHeartCount() {
			return this.heartXZ.length >> 1;
		}
	}

	/** 静态哈希：供任意位置零开销判定该坐标是否处于某座自然火山的高温无雨/无雪热区内。 */
	private static double staticHash01(long worldSeed, int x, int z, long salt) {
		long h = (x * 341873128712L) ^ (z * 132897987541L) ^ worldSeed ^ salt;
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h = h ^ (h >>> 31);
		return ((h >>> 11) & 0x1FFFFFL) / (double) 0x1FFFFFL;
	}

	/** 按维度收集一次当前已加载的火山核心坐标，并写入同 tick 缓存供本 tick 后续查询复用。 */
	public static VolcanoHeartSnapshot collectVolcanoHearts(World world, List<?> teList) {
		if(world == null) return new VolcanoHeartSnapshot(0L, true, EMPTY_VOLCANO_COORDS, -1L, 0);
		long now = world.getTotalWorldTime();
		int size = (teList != null) ? teList.size() : 0;
		double[] coords = EMPTY_VOLCANO_COORDS;
		if(size > 0) {
			int count = 0;
			for(int i = 0; i < size; i++) {
				Object o = teList.get(i);
				if(o instanceof TileEntityVolcanoHeart && !((TileEntityVolcanoHeart) o).isInvalid()) {
					count++;
				}
			}
			if(count > 0) {
				coords = new double[count * 2];
				int idx = 0;
				for(int i = 0; i < size && idx < coords.length; i++) {
					Object o = teList.get(i);
					if(o instanceof TileEntityVolcanoHeart && !((TileEntityVolcanoHeart) o).isInvalid()) {
						TileEntityVolcanoHeart heart = (TileEntityVolcanoHeart) o;
						coords[idx++] = heart.xCoord + 0.5D;
						coords[idx++] = heart.zCoord + 0.5D;
					}
				}
			}
		}
		VolcanoHeartSnapshot snap = new VolcanoHeartSnapshot(world.getSeed(), world.isRemote, coords, now, size);
		synchronized(VOLCANO_HEART_CACHE) {
			VOLCANO_HEART_CACHE.put(world, snap);
		}
		return snap;
	}

	/** 获取当前世界在当前 tick 的火山核心坐标快照（同一世界同一 tick 最多扫描一次 loadedTileEntityList）。 */
	public static VolcanoHeartSnapshot getVolcanoHeartsForTick(World world) {
		if(world == null) return new VolcanoHeartSnapshot(0L, true, EMPTY_VOLCANO_COORDS, -1L, 0);
		long now = world.getTotalWorldTime();
		List<?> teList = world.loadedTileEntityList;
		int size = (teList != null) ? teList.size() : 0;
		synchronized(VOLCANO_HEART_CACHE) {
			VolcanoHeartSnapshot cached = VOLCANO_HEART_CACHE.get(world);
			if(cached != null && cached.worldTick == now && cached.loadedTeSize == size) {
				return cached;
			}
		}
		return collectVolcanoHearts(world, teList);
	}

	/** 维度卸载时移除该世界的火山核心坐标缓存。 */
	public static void clearVolcanoHeartCache(World world) {
		if(world == null) return;
		synchronized(VOLCANO_HEART_CACHE) {
			VOLCANO_HEART_CACHE.remove(world);
		}
	}

	/** 服务器停止时清空全部火山核心坐标缓存。 */
	public static void clearAllVolcanoHeartCache() {
		synchronized(VOLCANO_HEART_CACHE) {
			VOLCANO_HEART_CACHE.clear();
		}
	}

	/**
	 * 复用已收集的火山核心坐标快照计算酸雨透射系数（同时保留服务端确定性种子判定）：
	 * {@code 0.0F} = 火山高温无雨区，{@code 0..1} = 边缘蒸发过渡带，{@code 1.0F} = 常规酸雨区。
	 */
	public static float getVolcanoRainFactor(VolcanoHeartSnapshot snapshot, double wx, double wz) {
		if(snapshot == null) return 1.0F;
		double minDistSq = Double.MAX_VALUE;
		double outerSq = VOLCANO_DRY_OUTER_RADIUS * VOLCANO_DRY_OUTER_RADIUS;

		double[] coords = snapshot.heartXZ;
		for(int i = 0; i < coords.length; i += 2) {
			double dx = wx - coords[i];
			double dz = wz - coords[i + 1];
			double d2 = dx * dx + dz * dz;
			if(d2 < minDistSq) minDistSq = d2;
		}

		if(!snapshot.isRemote && minDistSq > outerSq) {
			long s = snapshot.worldSeed;
			int gx0 = (int) Math.floor(wx / FEATURE_CELL_SIZE);
			int gz0 = (int) Math.floor(wz / FEATURE_CELL_SIZE);
			for(int dx = -1; dx <= 1; dx++) {
				for(int dz = -1; dz <= 1; dz++) {
					int gx = gx0 + dx;
					int gz = gz0 + dz;
					if(staticHash01(s, gx, gz, 0x2F41BL) >= 0.90D) continue;
					double typeRoll = staticHash01(s, gx, gz, 0x8C3D1L);
					if(typeRoll < 0.28D || typeRoll >= 0.405D) continue;
					double fx = (gx + 0.22D + staticHash01(s, gx, gz, 0x3A17DL) * 0.56D) * FEATURE_CELL_SIZE;
					double fz = (gz + 0.22D + staticHash01(s, gx, gz, 0x5E9B3L) * 0.56D) * FEATURE_CELL_SIZE;
					if(fx * fx + fz * fz < 108.0D * 108.0D) continue;
					double d2 = (wx - fx) * (wx - fx) + (wz - fz) * (wz - fz);
					if(d2 < minDistSq) minDistSq = d2;
				}
			}
		}

		if(minDistSq >= outerSq) return 1.0F;
		double innerSq = VOLCANO_DRY_INNER_RADIUS * VOLCANO_DRY_INNER_RADIUS;
		if(minDistSq <= innerSq) return 0.0F;
		double d = Math.sqrt(minDistSq);
		return (float) ((d - VOLCANO_DRY_INNER_RADIUS) / (VOLCANO_DRY_OUTER_RADIUS - VOLCANO_DRY_INNER_RADIUS));
	}

	/**
	 * 返回坐标 (wx, wz) 处的酸雨透射系数：{@code 0.0F} = 火山高温无雨区（完全不下雨/不积雪），
	 * {@code 0..1} = 火山热区边缘蒸发过渡带，{@code 1.0F} = 常规酸雨区。
	 * 双端通用：按世界同 tick 复用已加载 {@link TileEntityVolcanoHeart} 坐标列表与服务端种子确定性坐标。
	 */
	public static float getVolcanoRainFactor(World world, double wx, double wz) {
		if(world == null) return 1.0F;
		return getVolcanoRainFactor(getVolcanoHeartsForTick(world), wx, wz);
	}

	/** 判断坐标是否处于火山高温无雨/无雪区域内（<= 78 格），复用已收集的火山核心快照。 */
	public static boolean isInVolcanoHeatZone(VolcanoHeartSnapshot snapshot, double wx, double wz) {
		return getVolcanoRainFactor(snapshot, wx, wz) < 0.55F;
	}

	/** 判断坐标是否处于火山高温无雨/无雪区域内（<= 78 格）。 */
	public static boolean isInVolcanoHeatZone(World world, double wx, double wz) {
		return getVolcanoRainFactor(world, wx, wz) < 0.55F;
	}

	private double hash01(int x, int z, long salt) {
		long h = (x * 341873128712L) ^ (z * 132897987541L) ^ seed ^ salt;
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h = h ^ (h >>> 31);
		return ((h >>> 11) & 0x1FFFFFL) / (double) 0x1FFFFFL;
	}

	/** 计算出生点海洋保护系数：距原点 <=64 格为 0.0（纯海保护孤台-01），64..104 格平滑过渡至 1.0。 */
	private double spawnLandMask(int wx, int wz) {
		double distSq = (double) wx * (double) wx + (double) wz * (double) wz;
		if(distSq <= 64.0D * 64.0D) return 0.0D;
		if(distSq >= 104.0D * 104.0D) return 1.0D;
		double t = (Math.sqrt(distSq) - 64.0D) / 40.0D;
		return t * t * (3.0D - 2.0D * t);
	}

	/** 为抖动网格单元 (gx, gz) 确定性生成一个海面地貌核心；无地貌或侵入出生海域则返回 null。 */
	private FeatureNode buildCellFeature(int gx, int gz) {
		if(hash01(gx, gz, 0x2F41BL) >= 0.90D) return null;
		double fx = (gx + 0.22D + hash01(gx, gz, 0x3A17DL) * 0.56D) * FEATURE_CELL_SIZE;
		double fz = (gz + 0.22D + hash01(gx, gz, 0x5E9B3L) * 0.56D) * FEATURE_CELL_SIZE;
		// 出生点周边 108 格内不落岛心，确保孤台-01 稳居开阔海域，向外 7~13 区块即见首个地貌
		if(fx * fx + fz * fz < 108.0D * 108.0D) return null;

		double typeRoll = hash01(gx, gz, 0x8C3D1L);
		int terrain;
		double stretchX;
		double stretchZ;
		double radius;
		if(typeRoll < 0.28D) {
			terrain = TERRAIN_ATOLL;
			stretchX = 1.18D;
			stretchZ = 0.86D;
			radius = 48.0D + hash01(gx, gz, 0x4A7E9L) * 24.0D;
		} else if(typeRoll < 0.405D) {
			// 复式层状火山岛：生成权重降至 12.5%（平均约 75~88 区块一座），成为稀缺高价值地标
			terrain = TERRAIN_VOLCANO;
			stretchX = 1.07D;
			stretchZ = 0.94D;
			radius = 72.0D + hash01(gx, gz, 0x4A7E9L) * 14.0D;
		} else if(typeRoll < 0.595D) {
			// 小型冰川/浮冰山
			terrain = TERRAIN_ICE;
			stretchX = 1.15D;
			stretchZ = 0.88D;
			radius = 24.0D + hash01(gx, gz, 0x4A7E9L) * 16.0D;
		} else if(typeRoll < 0.80D) {
			// 酸蚀巨拱石林：跨海空心巨拱门 + 裸露石灰岩崖壁 + 倒挂硅酸盐钟乳柱群
			terrain = TERRAIN_ARCH;
			stretchX = 1.22D;
			stretchZ = 0.84D;
			radius = 54.0D + hash01(gx, gz, 0x4A7E9L) * 14.0D;
		} else {
			// 混沌裂渊蓝洞：翻折破碎冰岩断层环壁 + 直落 Y=12..16 深渊海床的垂直蓝洞天坑
			terrain = TERRAIN_SINKHOLE;
			stretchX = 1.06D;
			stretchZ = 0.94D;
			radius = 56.0D + hash01(gx, gz, 0x4A7E9L) * 12.0D;
		}
		double angle = hash01(gx, gz, 0x71D43L) * Math.PI;
		double peakHeight = 110.0D + hash01(gx, gz, 0xA35D7L) * 10.0D;
		double breachAngle = hash01(gx, gz, 0xD41B9L) * Math.PI * 2.0D - Math.PI;
		double ribPhase = hash01(gx, gz, 0x9C72EL) * Math.PI * 2.0D;
		return new FeatureNode(fx, fz, radius, angle, stretchX, stretchZ, terrain, peakHeight, breachAngle, ribPhase);
	}

	/** 收集指定世界坐标 (wx, wz) 周围 3x3 网格单元内的所有候选地貌核心（单区块只需构建一次，无接缝）。 */
	private FeatureNode[] collectNearbyFeatures(int wx, int wz) {
		int gx0 = (int) Math.floor(wx / FEATURE_CELL_SIZE);
		int gz0 = (int) Math.floor(wz / FEATURE_CELL_SIZE);
		FeatureNode[] buf = new FeatureNode[9];
		int count = 0;
		for(int dx = -1; dx <= 1; dx++) {
			for(int dz = -1; dz <= 1; dz++) {
				FeatureNode node = buildCellFeature(gx0 + dx, gz0 + dz);
				if(node != null) buf[count++] = node;
			}
		}
		if(count == 9) return buf;
		FeatureNode[] out = new FeatureNode[count];
		System.arraycopy(buf, 0, out, 0, count);
		return out;
	}

	/**
	 * 采样坐标 (wx, wz) 的最高地貌隆起值与主导地貌节点（写入 {@code outPair[0]=elev, outPair[1]=terrain}，并返回主导节点）。
	 */
	private FeatureNode evaluateColumnFeature(int wx, int wz, FeatureNode[] nodes, double[] outPair) {
		double mask = spawnLandMask(wx, wz);
		if(mask <= 0.001D || nodes.length == 0) {
			outPair[0] = 0.0D;
			outPair[1] = TERRAIN_OCEAN;
			return null;
		}
		double warp = (valueNoise2D(wx / 28.0D, wz / 28.0D, 0x618A3L) - 0.5D) * 0.44D
				+ (valueNoise2D(wx / 12.0D, wz / 12.0D, 0x91E2FL) - 0.5D) * 0.20D;
		double volWarp = (valueNoise2D(wx / 24.0D, wz / 24.0D, 0x618A3L) - 0.5D) * 0.16D
				+ (valueNoise2D(wx / 10.0D, wz / 10.0D, 0x91E2FL) - 0.5D) * 0.06D;
		double bestElev = 0.0D;
		int bestTerrain = TERRAIN_OCEAN;
		FeatureNode bestNode = null;
		for(int i = 0; i < nodes.length; i++) {
			FeatureNode n = nodes[i];
			double dx = wx - n.cx;
			double dz = wz - n.cz;
			double rx = (dx * n.cosA + dz * n.sinA) * n.invStretchX;
			double rz = (-dx * n.sinA + dz * n.cosA) * n.invStretchZ;
			double distNorm = Math.sqrt(rx * rx + rz * rz) / n.radius;
			double w = (n.terrain == TERRAIN_VOLCANO)
					? volWarp * Math.min(1.0D, distNorm * 1.4D + 0.12D)
					: warp;
			double e = (1.0D - (distNorm + w)) * mask;
			if(e > bestElev) {
				bestElev = e;
				bestTerrain = n.terrain;
				bestNode = n;
			}
		}
		if(bestElev > 1.0D) bestElev = 1.0D;
		outPair[0] = bestElev;
		outPair[1] = bestTerrain;
		return bestNode;
	}

	private static double wrapAngle(double a) {
		while(a > Math.PI) a -= Math.PI * 2.0D;
		while(a < -Math.PI) a += Math.PI * 2.0D;
		return a;
	}

	private int sampleCenterTerrain(int wx, int wz) {
		double[] pair = new double[2];
		evaluateColumnFeature(wx, wz, collectNearbyFeatures(wx, wz), pair);
		return (pair[0] >= LAND_THRESHOLD) ? (int) pair[1] : TERRAIN_OCEAN;
	}

	/** 计算世界坐标 (wx, wz) 的纯海床基准高度：浅海陆架 36~48，深渊海沟 13~26，出生点周边偏浅海。 */
	public int getSeabedHeight(int wx, int wz) {
		return computeSeabedHeight(this.seed, wx, wz);
	}

	/** 纯函数版本海床基准高度，供旧存档区块增量补刷安全复用。 */
	public static int computeSeabedHeight(long worldSeed, int wx, int wz) {
		double macro  = staticValueNoise2D(worldSeed, wx / 140.0D, wz / 140.0D, 0x11A53L);
		double medium = staticValueNoise2D(worldSeed, wx / 42.0D,  wz / 42.0D,  0x59C21L);
		double detail = staticValueNoise2D(worldSeed, wx / 14.0D,  wz / 14.0D,  0x9E377L);

		double raw = macro * 0.68D + medium * 0.24D + detail * 0.08D;
		double h = 13.0D + raw * 35.0D; // 13 .. 48

		// 出生点周边 110 格内温和抬升为浅海陆架 (36~44)，方便玩家初期搭平台与潜水采矿
		double distSq = (double) wx * (double) wx + (double) wz * (double) wz;
		if(distSq < 110.0D * 110.0D) {
			double dist = Math.sqrt(distSq);
			double blend = 1.0D - (dist / 110.0D);
			blend = blend * blend * (3.0D - 2.0D * blend);
			double shelfH = 38.0D + (medium * 5.0D) + (detail * 2.0D);
			h = h + (shelfH - h) * blend;
		}

		int y = (int) Math.round(h);
		if(y < 12) y = 12;
		if(y > 50) y = 50;
		return y;
	}

	@Override
	public Chunk provideChunk(int chunkX, int chunkZ) {
		Block[] blocks = new Block[65536];
		byte[] metas = new byte[65536];
		Block eelooRock = ModBlocks.eeloo_rock != null ? ModBlocks.eeloo_rock : Blocks.stone;
		Block acidSea = ModBlocks.acid_nuclear_seawater != null ? ModBlocks.acid_nuclear_seawater : Blocks.water;
		Block acidSilt = ModBlocks.acid_silt != null ? ModBlocks.acid_silt : eelooRock;
		Block corrodedRock = ModBlocks.corroded_seabed_rock != null ? ModBlocks.corroded_seabed_rock : eelooRock;
		Block hbmBasalt = com.hbm.blocks.ModBlocks.basalt != null ? com.hbm.blocks.ModBlocks.basalt : eelooRock;
		Block hbmSellafield = com.hbm.blocks.ModBlocks.sellafield_slaked != null ? com.hbm.blocks.ModBlocks.sellafield_slaked : corrodedRock;
		Block hbmGneiss = com.hbm.blocks.ModBlocks.stone_gneiss != null ? com.hbm.blocks.ModBlocks.stone_gneiss : hbmBasalt;
		Block hbmStoneRes = com.hbm.blocks.ModBlocks.stone_resource;
		Block stalactite = ModBlocks.silicate_stalactite;
		byte limestoneMeta = (byte) EnumStoneType.LIMESTONE.ordinal();

		this.rand.setSeed((long) chunkX * 341873128712L + (long) chunkZ * 132897987541L ^ seed);

		byte[] biomeIds = new byte[256];
		byte deepOceanId = (byte) BiomeGenBase.deepOcean.biomeID;
		byte rockyId = (byte) BiomeGenBase.stoneBeach.biomeID;
		byte volcanoId = (byte) BiomeGenBase.extremeHills.biomeID;
		byte iceId = (byte) BiomeGenBase.frozenOcean.biomeID;

		FeatureNode[] nearbyFeatures = collectNearbyFeatures((chunkX << 4) + 8, (chunkZ << 4) + 8);
		double[] featSample = new double[2];

		for(int lx = 0; lx < 16; lx++) {
			int wx = (chunkX << 4) + lx;
			for(int lz = 0; lz < 16; lz++) {
				int wz = (chunkZ << 4) + lz;
				int baseSeabedY = getSeabedHeight(wx, wz);
				FeatureNode winNode = evaluateColumnFeature(wx, wz, nearbyFeatures, featSample);
				double landElev = featSample[0];
				int dominantFeature = (int) featSample[1];
				int terrain;
				if(winNode != null && (dominantFeature == TERRAIN_ARCH || dominantFeature == TERRAIN_SINKHOLE)
						&& landElev >= COAST_THRESHOLD) {
					terrain = dominantFeature;
				} else {
					terrain = (landElev >= LAND_THRESHOLD) ? dominantFeature : TERRAIN_OCEAN;
				}
				double sedNoise = valueNoise2D(wx / 18.0D, wz / 18.0D, 0x7731FL);
				double patchNoise = valueNoise2D(wx / 9.0D, wz / 9.0D, 0x3B91AL);
				double ridgeNoise = valueNoise2D(wx / 22.0D, wz / 22.0D, 0xC19A5L);
				int colBase = ((lx << 4) | lz) << 8;

				if(terrain == TERRAIN_ATOLL || terrain == TERRAIN_ARCH) {
					biomeIds[(lz << 4) | lx] = rockyId;
				} else if(terrain == TERRAIN_VOLCANO) {
					biomeIds[(lz << 4) | lx] = volcanoId;
				} else if(terrain == TERRAIN_ICE || terrain == TERRAIN_SINKHOLE) {
					biomeIds[(lz << 4) | lx] = iceId;
				} else {
					biomeIds[(lz << 4) | lx] = deepOceanId;
				}

				// ---------- 地貌 1：硫蚀礁岛 (Y = 64..106) ----------
				if(terrain == TERRAIN_ATOLL) {
					double rise = Math.min(1.0D, (landElev - LAND_THRESHOLD) / (1.0D - LAND_THRESHOLD));
					// 显著抬升礁岛崖壁与高台起伏
					double smoothRise = Math.pow(rise, 0.68D);
					int surfY = (int) Math.round(EuropaLostMode.SEA_LEVEL + smoothRise * 32.0D + (ridgeNoise - 0.5D) * 8.0D);
					if(surfY > 106) surfY = 106;
					int maxY = Math.max(surfY, EuropaLostMode.SEA_LEVEL);

					for(int y = 0; y <= maxY; y++) {
						Block b;
						byte m = 0;
						if(y == 0 || (y <= 4 && this.rand.nextInt(y + 1) == 0)) {
							b = Blocks.bedrock;
						} else if(y <= surfY) {
							if(y <= surfY - 5) {
								b = eelooRock;
							} else if(y <= surfY - 2) {
								// 仅在海平面以上突出礁岛浅表层露出石灰石夹层，欧罗巴地下不生成石灰石
								if(hbmStoneRes != null && y > EuropaLostMode.SEA_LEVEL && sedNoise > 0.54D) {
									b = hbmStoneRes;
									m = limestoneMeta;
								} else {
									b = eelooRock;
								}
							} else {
								// 礁岛地表：核蚀海床岩 + 裸露石灰石崖壁 + 低洼酸蚀淤泥
								if(hbmStoneRes != null && y >= EuropaLostMode.SEA_LEVEL + 2 && sedNoise > 0.60D) {
									b = hbmStoneRes;
									m = limestoneMeta;
								} else if(y <= EuropaLostMode.SEA_LEVEL + 1 && patchNoise < 0.45D) {
									b = acidSilt;
								} else if(sedNoise < 0.45D) {
									b = corrodedRock;
								} else {
									b = eelooRock;
								}
							}
						} else {
							// 礁岛低洼潮池灌入酸腐核海水
							b = acidSea;
						}
						blocks[colBase | y] = b;
						metas[colBase | y] = m;
					}
					continue;
				}

				// ---------- 地貌 2：现实复式玄武岩火山 (最大高度 ~120，凹形火山锥 + 放射状棱脊 + 火山口熔岩湖 + 侧坡喷口) ----------
				if(terrain == TERRAIN_VOLCANO && winNode != null) {
					double vdx = wx - winNode.cx;
					double vdz = wz - winNode.cz;
					double vrx = (vdx * winNode.cosA + vdz * winNode.sinA) * winNode.invStretchX;
					double vrz = (-vdx * winNode.sinA + vdz * winNode.cosA) * winNode.invStretchZ;
					double theta = Math.atan2(vrz, vrx);

					// 将 [LAND_THRESHOLD..1.0] 的地貌隆起反算为归一化火山径向坐标 r ∈ [0..1]（0=火山口中心，1=海岸线）
					double r = 1.0D - Math.min(1.0D, (landElev - LAND_THRESHOLD) / (1.0D - LAND_THRESHOLD));
					// 放射状玄武岩熔岩棱脊与冲沟
					double rib = Math.sin(theta * 7.0D + winNode.ribPhase) * 0.50D
							+ Math.sin(theta * 13.0D - winNode.ribPhase * 1.6D) * 0.30D
							+ Math.cos(theta * 3.0D + winNode.ribPhase * 0.5D) * 0.20D;
					// 单侧火山口破口与冷却熔岩沟槽
					double breachDiff = wrapAngle(theta - winNode.breachAngle);
					double breach = Math.exp(-(breachDiff * breachDiff) / (2.0D * 0.28D * 0.28D));

					double rimR = 0.21D;
					double localRimY = winNode.peakHeight - breach * 9.5D + (ridgeNoise - 0.5D) * 4.6D + rib * 2.0D;
					if(localRimY > 120.0D) localRimY = 120.0D;
					double craterFloorBase = 86.0D + (winNode.peakHeight - 110.0D) * 0.35D;
					int lavaLevel = (int) Math.round(craterFloorBase + 5.0D); // 火山口熔岩湖面 Y ≈ 91..94

					int surfY;
					boolean inCrater = (r < rimR);
					boolean inBreachChannel = (!inCrater && breach > 0.68D && r < 0.86D);
					if(inCrater) {
						double c = r / rimR; // 0=中心，1=口缘
						double bowl = Math.pow(c, 2.15D);
						surfY = (int) Math.round(craterFloorBase + bowl * (localRimY - craterFloorBase) + (patchNoise - 0.5D) * 2.2D);
					} else {
						double s = Math.min(1.0D, (r - rimR) / (1.0D - rimR)); // 0=口缘，1=海岸
						// 经典复式层状火山凹形山体曲线：上陡下缓
						double cone = Math.pow(1.0D - s, 1.55D);
						double flankRib = Math.sin(s * Math.PI) * (rib * 3.6D + (ridgeNoise - 0.5D) * 4.2D);
						double channelCut = inBreachChannel ? (breach - 0.68D) * 9.0D : 0.0D;
						surfY = (int) Math.round(EuropaLostMode.SEA_LEVEL + cone * (localRimY - EuropaLostMode.SEA_LEVEL) + flankRib - channelCut);
					}
					if(surfY > 120) surfY = 120;
					if(surfY < EuropaLostMode.SEA_LEVEL) surfY = EuropaLostMode.SEA_LEVEL;

					int topFillY = inCrater ? Math.max(surfY, lavaLevel) : Math.max(surfY, EuropaLostMode.SEA_LEVEL);
					boolean isRimBand = (r >= rimR - 0.045D && r <= rimR + 0.065D);
					boolean isCalderaCenter = (inCrater && surfY >= lavaLevel && surfY <= lavaLevel + 14);
					boolean placeVent = false;
					if(ModBlocks.hydrothermal_vent != null && surfY >= EuropaLostMode.SEA_LEVEL + 6 && surfY < 119
							&& (((wx + wz) & 1) == 0)) {
						// 火山中心（火山口内岸台地与内壁）热液喷口密集分布，口缘与破口侧坡稀疏点缀
						double ventRoll = hash01(wx, wz, 0xF0A91L);
						if(isCalderaCenter && ventRoll < 0.24D) {
							placeVent = true;
						} else if(isRimBand && !inBreachChannel && ventRoll < 0.065D) {
							placeVent = true;
						} else if(!inCrater && r < 0.62D && (breach > 0.35D || rib > 0.50D) && ventRoll < 0.010D) {
							placeVent = true;
						}
					}

					for(int y = 0; y <= topFillY; y++) {
						Block b;
						if(y == 0 || (y <= 4 && this.rand.nextInt(y + 1) == 0)) {
							b = Blocks.bedrock;
						} else if(y <= surfY) {
							if(y <= 34) {
								b = eelooRock;
							} else if(inCrater && r < 0.075D && y > 44 && y <= surfY - 2) {
								// 火山中心岩浆导管的凝固黑曜石/玄武岩柱
								b = (patchNoise < 0.45D) ? Blocks.obsidian : hbmBasalt;
							} else if(y <= surfY - 6) {
								b = (sedNoise < 0.72D) ? eelooRock : hbmGneiss;
							} else if(y == surfY && placeVent && !inBreachChannel) {
								// 热液喷口底座直接扎根在 HBM 玄武岩上，保证贴图与模型无缝融合
								b = hbmBasalt;
							} else if(inCrater && surfY <= lavaLevel + 1 && y >= surfY - 1) {
								b = (patchNoise < 0.55D) ? Blocks.obsidian : hbmBasalt;
							} else if(inBreachChannel && y == surfY) {
								// 破口熔岩溢流槽：冷却黑曜石与局部活跃熔岩流
								b = (breach > 0.84D && patchNoise > 0.62D && surfY >= EuropaLostMode.SEA_LEVEL + 4)
										? Blocks.lava : Blocks.obsidian;
							} else if(surfY <= EuropaLostMode.SEA_LEVEL + 2 && sedNoise > 0.55D) {
								b = corrodedRock;
							} else if(isRimBand && y == surfY && ridgeNoise > 0.72D) {
								b = Blocks.obsidian;
							} else {
								// 火山层状玄武岩与深色片麻岩条带（复式火山多次喷发层理）
								int strata = (y + (int) Math.floor(sedNoise * 5.0D)) % 7;
								if(strata == 0 && !isRimBand) {
									b = hbmGneiss;
								} else {
									b = hbmBasalt;
								}
							}
						} else if(inCrater && y <= lavaLevel) {
							b = Blocks.lava;
						} else {
							b = acidSea;
						}
						blocks[colBase | y] = b;
					}
					if(placeVent && blocks[colBase | surfY] == hbmBasalt && blocks[colBase | (surfY + 1)] == null) {
						blocks[colBase | (surfY + 1)] = ModBlocks.hydrothermal_vent;
					}
					continue;
				}

				// ---------- 地貌 3：极地酸霜浮冰山 (紧凑冰川：底部 Y=56..61，顶部 Y=66..82) ----------
				if(terrain == TERRAIN_ICE) {
					double rise = Math.min(1.0D, (landElev - LAND_THRESHOLD) / (1.0D - LAND_THRESHOLD));
					int seabedY = Math.min(34, baseSeabedY);
					int iceBottomY = EuropaLostMode.SEA_LEVEL - 3 - (int) Math.round(rise * 5.0D); // 56..61
					int iceTopY = EuropaLostMode.SEA_LEVEL + 2 + (int) Math.round(Math.pow(rise, 0.80D) * 12.0D + ridgeNoise * 4.0D); // 66..82
					if(iceTopY > 82) iceTopY = 82;

					for(int y = 0; y <= iceTopY; y++) {
						Block b;
						if(y == 0 || (y <= 4 && this.rand.nextInt(y + 1) == 0)) {
							b = Blocks.bedrock;
						} else if(y <= seabedY - 4) {
							b = eelooRock;
						} else if(y <= seabedY) {
							b = (sedNoise < 0.65D) ? hbmBasalt : hbmGneiss;
						} else if(y < iceBottomY) {
							// 浮冰架下方直接悬空通往深渊酸海
							b = acidSea;
						} else if(y == iceBottomY) {
							b = Blocks.ice;
						} else if(y < iceTopY) {
							b = (patchNoise < 0.78D) ? Blocks.packed_ice : Blocks.ice;
						} else {
							b = (sedNoise < 0.45D) ? Blocks.snow : Blocks.packed_ice;
						}
						blocks[colBase | y] = b;
					}
					continue;
				}

				// ---------- 地貌 4：酸蚀巨拱石林 (跨海巨型空心拱门 + 喀斯特石柱 + 倒挂硅酸盐钟乳柱群) ----------
				if(terrain == TERRAIN_ARCH && winNode != null) {
					double adx = wx - winNode.cx;
					double adz = wz - winNode.cz;
					double arx = (adx * winNode.cosA + adz * winNode.sinA) * winNode.invStretchX;
					double arz = (-adx * winNode.sinA + adz * winNode.cosA) * winNode.invStretchZ;
					double u = arx / winNode.radius;
					double v = arz / winNode.radius;
					double archWarp = (valueNoise2D(wx / 18.0D, wz / 18.0D, 0x62C91L) - 0.5D) * 0.16D;
					double archDetail = (valueNoise2D(wx / 8.0D, wz / 8.0D, 0xE51B7L) - 0.5D) * 5.0D;

					// 主巨拱石肋（沿 u 跨海，v 方向可从拱洞穿行）
					double dRib1 = Math.abs(v + archWarp);
					int rib1Top = -1;
					int rib1Bot = 0;
					if(dRib1 < 0.25D && Math.abs(u) < 0.80D) {
						double uFrac = Math.abs(u) / 0.80D;
						double vFrac = dRib1 / 0.25D;
						double crown = Math.pow(Math.max(0.0D, Math.cos(uFrac * Math.PI * 0.5D)), 0.72D);
						double cross = Math.pow(Math.max(0.0D, 1.0D - vFrac * vFrac), 0.65D);
						rib1Top = (int) Math.round(EuropaLostMode.SEA_LEVEL + (14.0D + 38.0D * crown) * cross + ridgeNoise * 7.5D + archDetail);
						if(rib1Top > 118) rib1Top = 118;
						// 中段掏空成高大通航巨拱门（|u| < 0.46，两侧保留扎根海床的粗壮石墩拱腿）
						if(Math.abs(u) < 0.46D) {
							double spanFrac = Math.abs(u) / 0.46D;
							double tunnelArch = Math.max(0.0D, 1.0D - spanFrac * spanFrac);
							int openTop = (int) Math.round(EuropaLostMode.SEA_LEVEL + 4.0D + 25.0D * tunnelArch - vFrac * 3.0D + (patchNoise - 0.5D) * 3.0D);
							// 确保拱顶至少保留 6~10 格实心岩厚，不会顶穿断裂
							if(openTop > rib1Top - 7) openTop = rib1Top - 7;
							if(openTop > EuropaLostMode.SEA_LEVEL + 2) {
								rib1Bot = openTop;
							}
						}
					}

					// 副交叉拱肋（与主拱呈 ~64° 斜交，构成立体跨海双拱石林奇观）
					double u2 = u * 0.44D + v * 0.90D;
					double v2 = -u * 0.90D + v * 0.44D;
					double dRib2 = Math.abs(v2 - archWarp * 0.8D);
					int rib2Top = -1;
					int rib2Bot = 0;
					if(dRib2 < 0.19D && Math.abs(u2) < 0.68D) {
						double uFrac = Math.abs(u2) / 0.68D;
						double vFrac = dRib2 / 0.19D;
						double crown = Math.pow(Math.max(0.0D, Math.cos(uFrac * Math.PI * 0.5D)), 0.78D);
						double cross = Math.pow(Math.max(0.0D, 1.0D - vFrac * vFrac), 0.70D);
						rib2Top = (int) Math.round(EuropaLostMode.SEA_LEVEL + (10.0D + 27.0D * crown) * cross + ridgeNoise * 5.5D + archDetail * 0.7D);
						if(rib2Top > 106) rib2Top = 106;
						if(Math.abs(u2) < 0.36D) {
							double spanFrac = Math.abs(u2) / 0.36D;
							double tunnelArch = Math.max(0.0D, 1.0D - spanFrac * spanFrac);
							int openTop = (int) Math.round(EuropaLostMode.SEA_LEVEL + 3.0D + 16.0D * tunnelArch - vFrac * 2.5D);
							if(openTop > rib2Top - 6) openTop = rib2Top - 6;
							if(openTop > EuropaLostMode.SEA_LEVEL + 2) {
								rib2Bot = openTop;
							}
						}
					}

					// 合并双拱几何（若有重叠，取较高拱顶；两拱都有实体柱脚时合并落地）
					boolean hasArch = (rib1Top > EuropaLostMode.SEA_LEVEL || rib2Top > EuropaLostMode.SEA_LEVEL);
					int archTop = Math.max(rib1Top, rib2Top);
					int archBot = 0;
					if(rib1Top > EuropaLostMode.SEA_LEVEL && rib2Top > EuropaLostMode.SEA_LEVEL) {
						if(rib1Bot > 0 && rib2Bot > 0) {
							archBot = Math.min(rib1Bot, rib2Bot);
						} else {
							archBot = 0; // 其中一道是落地拱腿，合并为完整巨墩
						}
					} else if(rib1Top > EuropaLostMode.SEA_LEVEL) {
						archBot = rib1Bot;
					} else if(rib2Top > EuropaLostMode.SEA_LEVEL) {
						archBot = rib2Bot;
					}

					// 外围散落的酸蚀喀斯特石柱群（石林感）
					double spireNoise = valueNoise2D(wx / 9.5D, wz / 9.5D, 0xA81D3L);
					int spireTop = -1;
					if(!hasArch && landElev > LAND_THRESHOLD + 0.06D && spireNoise > 0.62D) {
						double sp = (spireNoise - 0.62D) / 0.38D;
						spireTop = (int) Math.round(EuropaLostMode.SEA_LEVEL + 4.0D + sp * 24.0D * landElev + (patchNoise - 0.5D) * 4.0D);
						if(spireTop > 92) spireTop = 92;
					}

					int seabedY = Math.min(44, baseSeabedY + (int) Math.round(landElev * 10.0D));
					int maxColY = Math.max(EuropaLostMode.SEA_LEVEL, Math.max(archTop, spireTop));
					for(int y = 0; y <= maxColY; y++) {
						Block b = null;
						byte m = 0;
						boolean inArchRock = hasArch && y <= archTop && (archBot <= 0 || y >= archBot);
						boolean inSpireRock = (!hasArch && spireTop > EuropaLostMode.SEA_LEVEL && y <= spireTop);
						if(y == 0 || (y <= 4 && this.rand.nextInt(y + 1) == 0)) {
							b = Blocks.bedrock;
						} else if(inArchRock || inSpireRock) {
							int localTop = inArchRock ? archTop : spireTop;
							// 酸蚀巨拱岩层：主体 Eeloo 岩石 + 显眼裸露石灰岩条带 + 片麻岩侵蚀带
							if(y <= 34) {
								b = eelooRock;
							} else if(hbmStoneRes != null && y >= EuropaLostMode.SEA_LEVEL + 2
									&& (((y + (int) (sedNoise * 6.0D)) % 8 <= 2) || (y >= localTop - 2 && sedNoise > 0.45D))) {
								b = hbmStoneRes;
								m = limestoneMeta;
							} else if(y <= EuropaLostMode.SEA_LEVEL + 3 && patchNoise < 0.55D) {
								b = corrodedRock;
							} else if(((y + (int) (ridgeNoise * 5.0D)) % 9 == 0) && y > EuropaLostMode.SEA_LEVEL) {
								b = hbmGneiss;
							} else {
								b = eelooRock;
							}
						} else if(y <= seabedY) {
							b = (y <= seabedY - 3) ? eelooRock : ((sedNoise < 0.50D) ? corrodedRock : acidSilt);
						} else if(y <= EuropaLostMode.SEA_LEVEL) {
							b = acidSea;
						}
						if(b != null) {
							blocks[colBase | y] = b;
							metas[colBase | y] = m;
						}
					}

					// 在悬空巨拱底面自然垂挂成串的「硅酸盐钟乳柱」（顶座 meta=2 / 中柱 meta=1 / 底尖 meta=0）
					if(stalactite != null && hasArch && archBot >= EuropaLostMode.SEA_LEVEL + 5) {
						double stalCluster = valueNoise2D(wx / 6.0D, wz / 6.0D, 0xD39E5L);
						double stalPick = hash01(wx, wz, 0x7B41FL);
						double threshold = 0.24D + stalCluster * 0.24D;
						if(stalPick < threshold && blocks[colBase | archBot] != null) {
							int maxLen = Math.min(5, archBot - (EuropaLostMode.SEA_LEVEL + 3));
							if(maxLen >= 1) {
								int len = 1 + (int) Math.floor(hash01(wx, wz, 0x9F2C3L) * maxLen);
								if(len > maxLen) len = maxLen;
								for(int d = 1; d <= len; d++) {
									int sy = archBot - d;
									if(sy <= EuropaLostMode.SEA_LEVEL + 1 || blocks[colBase | sy] != null) break;
									byte sMeta;
									if(d == len) {
										sMeta = (byte) BlockSilicateStalactite.PART_TIP;
									} else if(d == 1) {
										sMeta = (byte) BlockSilicateStalactite.PART_BASE;
									} else {
										sMeta = (byte) BlockSilicateStalactite.PART_MIDDLE;
									}
									blocks[colBase | sy] = stalactite;
									metas[colBase | sy] = sMeta;
								}
							}
						}
					}
					continue;
				}

				// ---------- 地貌 5：混沌裂渊蓝洞 (翻折断裂冰岩环壁 + 垂直塌陷至 Y=12..16 的超深渊蓝洞，纯地质奇观) ----------
				if(terrain == TERRAIN_SINKHOLE && winNode != null) {
					double sdx = wx - winNode.cx;
					double sdz = wz - winNode.cz;
					double srx = (sdx * winNode.cosA + sdz * winNode.sinA) * winNode.invStretchX;
					double srz = (-sdx * winNode.sinA + sdz * winNode.cosA) * winNode.invStretchZ;
					double rawR = Math.sqrt(srx * srx + srz * srz) / winNode.radius;
					double sinkWarp = (valueNoise2D(wx / 18.0D, wz / 18.0D, 0x41B87L) - 0.5D) * 0.14D;
					double rw = rawR + sinkWarp;
					double theta = Math.atan2(srz, srx);
					// 3 条放射状断层裂谷缺口，使破碎冰岩环壁呈现木卫二「混沌地形」断裂感并可驾船入洞
					double canyonWave = Math.abs(Math.sin(theta * 1.5D + winNode.ribPhase));
					boolean inCanyonBreak = (canyonWave < 0.13D);

					int floorY;
					int rimTopY = -1;
					int overhangBotY = 0;
					boolean iceCap = false;
					if(rw < 0.415D) {
						// 中央垂直深渊蓝洞井：直通 Y=12..16 超深海底
						floorY = 12 + (int) Math.round(patchNoise * 4.0D);
					} else if(rw < 0.455D) {
						// 绝壁正内侧：底部仍是 Y=13..18 深渊，但水面高处偶有悬垂碎冰檐与倒挂冰锥
						floorY = 13 + (int) Math.round(patchNoise * 5.0D);
						if(!inCanyonBreak && ridgeNoise > 0.42D) {
							rimTopY = EuropaLostMode.SEA_LEVEL + 13 + (int) Math.round(ridgeNoise * 8.0D);
							overhangBotY = rimTopY - 2;
							iceCap = true;
						}
					} else if(rw < 0.50D) {
						// 极陡垂直井壁过渡带（3~4 格内从海面悬崖直坠深渊）
						double wallT = (rw - 0.455D) / 0.045D;
						if(inCanyonBreak) {
							floorY = 14 + (int) Math.round(wallT * 36.0D);
						} else {
							floorY = 14 + (int) Math.round(wallT * (EuropaLostMode.SEA_LEVEL - 12));
							rimTopY = (int) Math.round(EuropaLostMode.SEA_LEVEL + 6.0D + wallT * (16.0D + ridgeNoise * 10.0D));
							iceCap = (rimTopY >= EuropaLostMode.SEA_LEVEL + 6);
						}
					} else if(rw < 0.78D) {
						// 翻折破碎冰岩环壁：内陡外缓的断裂冰壳隆起 (Y = 70..92)
						if(inCanyonBreak) {
							floorY = Math.min(54, baseSeabedY + 8);
						} else {
							double rimT = (rw - 0.50D) / 0.28D;
							double tilt = Math.pow(1.0D - rimT, 1.35D);
							// 叠加阶梯断层块体噪声，模拟断裂翻折的冰岩地壳板
							double slabStep = Math.floor(valueNoise2D(wx / 10.0D, wz / 10.0D, 0x8F4E1L) * 4.0D) * 2.5D;
							rimTopY = (int) Math.round(EuropaLostMode.SEA_LEVEL + 3.0D + tilt * (19.0D + slabStep) + (ridgeNoise - 0.5D) * 5.0D);
							if(rimTopY > 94) rimTopY = 94;
							floorY = rimTopY;
							iceCap = (rimTopY >= EuropaLostMode.SEA_LEVEL + 5);
						}
					} else {
						// 外圈散落断裂冰块与水下过渡礁坡
						double outerT = Math.max(0.0D, Math.min(1.0D, (1.0D - rw) / 0.22D));
						floorY = (int) Math.round(baseSeabedY + (EuropaLostMode.SEA_LEVEL - 6 - baseSeabedY) * outerT * 0.65D);
						if(!inCanyonBreak && patchNoise > 0.68D && outerT > 0.25D) {
							rimTopY = EuropaLostMode.SEA_LEVEL + 1 + (int) Math.round(outerT * 5.0D);
							iceCap = true;
						}
					}

					int colTop = Math.max(EuropaLostMode.SEA_LEVEL, Math.max(floorY, rimTopY));
					for(int y = 0; y <= colTop; y++) {
						Block b = null;
						if(y == 0 || (y <= 4 && this.rand.nextInt(y + 1) == 0)) {
							b = Blocks.bedrock;
						} else if(overhangBotY > 0 && y >= overhangBotY && y <= rimTopY) {
							// 蓝洞内缘悬空冰檐
							b = (y == rimTopY && sedNoise < 0.40D) ? Blocks.snow : Blocks.packed_ice;
						} else if(rimTopY > EuropaLostMode.SEA_LEVEL && y <= rimTopY && y >= EuropaLostMode.SEA_LEVEL - 3 && rw >= 0.78D) {
							// 外圈漂浮碎冰块（底部悬水）
							b = (y == rimTopY && sedNoise < 0.45D) ? Blocks.snow : Blocks.packed_ice;
						} else if(y <= floorY || (overhangBotY == 0 && rimTopY > EuropaLostMode.SEA_LEVEL && rw < 0.78D && y <= rimTopY)) {
							int topLim = Math.max(floorY, rimTopY);
							if(y <= 18) {
								// 蓝洞深渊底部与下壁：浅表用玄武岩/片麻岩/核蚀岩，深层回归 Eeloo 岩石（不再整片铺设深层岩石）
								if(y >= floorY - 2 && floorY <= 20) {
									if(y == floorY && sedNoise < 0.30D) {
										b = corrodedRock;
									} else if(sedNoise < 0.68D) {
										b = hbmBasalt;
									} else {
										b = hbmGneiss;
									}
								} else {
									b = eelooRock;
								}
							} else if(y <= 34) {
								b = (((y + (int) (ridgeNoise * 4.0D)) % 6) == 0) ? hbmGneiss : eelooRock;
							} else if(iceCap && y >= topLim - 3) {
								if(y == topLim && sedNoise < 0.35D) {
									b = Blocks.snow;
								} else if(y >= topLim - 2) {
									b = (patchNoise < 0.72D) ? Blocks.packed_ice : Blocks.ice;
								} else {
									b = (sedNoise < 0.55D) ? Blocks.packed_ice : corrodedRock;
								}
							} else if(y >= topLim - 2 && y >= EuropaLostMode.SEA_LEVEL - 1) {
								b = (sedNoise < 0.50D) ? corrodedRock : eelooRock;
							} else {
								b = eelooRock;
							}
						} else if(y <= EuropaLostMode.SEA_LEVEL) {
							b = acidSea;
						}
						if(b != null) {
							blocks[colBase | y] = b;
						}
					}

					// 蓝洞内缘悬冰檐下方垂挂锯齿冰锥（1~4 格）
					if(overhangBotY > EuropaLostMode.SEA_LEVEL + 4) {
						double icicleRoll = hash01(wx, wz, 0x3C8A5L);
						if(icicleRoll < 0.36D) {
							int icLen = 1 + (int) (icicleRoll * 11.0D);
							if(icLen > 4) icLen = 4;
							for(int d = 1; d <= icLen; d++) {
								int iy = overhangBotY - d;
								if(iy > EuropaLostMode.SEA_LEVEL + 2 && blocks[colBase | iy] == null) {
									blocks[colBase | iy] = (d == icLen) ? Blocks.ice : Blocks.packed_ice;
								}
							}
						}
					}
					continue;
				}

				// ---------- 地貌 0：酸雾深海与浅海陆架（含近岸过渡抬升） ----------
				int seabedY = baseSeabedY;
				if(landElev > COAST_THRESHOLD && dominantFeature != TERRAIN_ICE && dominantFeature != TERRAIN_SINKHOLE) {
					// 礁岛与火山岛外围的自然水下大陆坡抬升
					double coastBlend = (landElev - COAST_THRESHOLD) / (LAND_THRESHOLD - COAST_THRESHOLD);
					coastBlend = coastBlend * coastBlend * (3.0D - 2.0D * coastBlend);
					seabedY = (int) Math.round(seabedY + (EuropaLostMode.SEA_LEVEL - 2 - seabedY) * coastBlend);
				}

				for(int y = 0; y <= EuropaLostMode.SEA_LEVEL; y++) {
					Block b;
					if(y == 0) {
						b = Blocks.bedrock;
					} else if(y <= 4 && this.rand.nextInt(y + 1) == 0) {
						b = Blocks.bedrock;
					} else if(y <= seabedY - 4) {
						b = eelooRock;
					} else if(y <= seabedY) {
						if(seabedY <= 22) {
							if(y == seabedY && sedNoise < 0.32D) {
								b = corrodedRock;
							} else if(sedNoise < 0.68D) {
								b = hbmBasalt;
							} else {
								b = hbmGneiss;
							}
						} else if(seabedY <= 31) {
							if(y == seabedY && sedNoise < 0.36D) {
								b = acidSilt;
							} else if(sedNoise < 0.72D) {
								b = corrodedRock;
							} else {
								b = hbmBasalt;
							}
						} else {
							if(y == seabedY) {
								if(sedNoise < 0.52D) {
									b = acidSilt;
								} else if(sedNoise < 0.76D) {
									b = corrodedRock;
								} else if(patchNoise < 0.55D) {
									b = hbmSellafield;
								} else {
									b = hbmBasalt;
								}
							} else if(y == seabedY - 1 && sedNoise < 0.42D) {
								b = acidSilt;
							} else if(sedNoise < 0.75D) {
								b = corrodedRock;
							} else {
								b = hbmBasalt;
							}
						}
					} else {
						b = acidSea;
					}
					blocks[colBase | y] = b;
				}
			}
		}

		// 仅在欧罗巴冰川（浮冰山 TERRAIN_ICE）与冰岩断层冰锥带（TERRAIN_SINKHOLE）下方雕刻约 9 区块、Y=10~24 的 Eeloo 可燃冰矿床
		carveEuropaGlacierGasHydrate(chunkX, chunkZ, nearbyFeatures, blocks, eelooRock, hbmBasalt, hbmGneiss, acidSea);

		Chunk chunk = new Chunk(this.worldObj, blocks, metas, chunkX, chunkZ);
		byte[] biomes = chunk.getBiomeArray();
		System.arraycopy(biomeIds, 0, biomes, 0, Math.min(biomes.length, biomeIds.length));
		chunk.generateSkylightMap();
		return chunk;
	}

	@Override
	public Chunk loadChunk(int chunkX, int chunkZ) {
		return provideChunk(chunkX, chunkZ);
	}

	/**
	 * 仅在欧罗巴冰川（{@link #TERRAIN_ICE} 极地酸霜浮冰山）与冰岩冰锥蓝洞环壁（{@link #TERRAIN_SINKHOLE}）
	 * 下方确定性雕刻约 9 区块面积、层高 Y=10~24 的 Eeloo 可燃冰矿床；开阔海域、礁岛、火山与巨拱石林不生成。
	 */
	private void carveEuropaGlacierGasHydrate(int chunkX, int chunkZ, FeatureNode[] nearbyFeatures,
			Block[] blocks, Block eelooRock, Block hbmBasalt, Block hbmGneiss, Block acidSea) {
		if(ModBlocks.ore_gas_hydrate_eeloo == null || nearbyFeatures == null || nearbyFeatures.length == 0) return;
		int chance = com.makentmgreatagain.config.ModConfig.gasHydrateEuropaIceChancePercent;
		if(chance <= 0) return;

		for(int i = 0; i < nearbyFeatures.length; i++) {
			FeatureNode node = nearbyFeatures[i];
			if(node == null) continue;
			if(node.terrain != TERRAIN_ICE && node.terrain != TERRAIN_SINKHOLE) continue;

			int anchorX = (int) Math.round(node.cx);
			int anchorZ = (int) Math.round(node.cz);
			double roll = hash01(anchorX, anchorZ, 0x6D4F2A1L);
			if(roll * 100.0D >= chance) continue;

			int centerX;
			int centerZ;
			if(node.terrain == TERRAIN_ICE) {
				// 浮冰山 / 冰川正下方海床
				centerX = anchorX;
				centerZ = anchorZ;
			} else {
				// 冰岩蓝洞最厚实的冰帽冰锥环壁下方（避开 3 条裂谷缺口，|sin(1.5*theta + ribPhase)| = 1）
				int lobe = (int) (hash01(anchorX, anchorZ, 0x3A81B5L) * 3.0D);
				if(lobe > 2) lobe = 2;
				double bestTheta = (Math.PI * 0.5D - node.ribPhase) / 1.5D + lobe * (Math.PI * 2.0D / 3.0D);
				double localX = Math.cos(bestTheta) * (node.radius * 0.62D) / node.invStretchX;
				double localZ = Math.sin(bestTheta) * (node.radius * 0.62D) / node.invStretchZ;
				centerX = (int) Math.round(node.cx + localX * node.cosA - localZ * node.sinA);
				centerZ = (int) Math.round(node.cz + localX * node.sinA + localZ * node.cosA);
			}

			com.makentmgreatagain.world.MapGenGasHydrate.carveAnchoredEuropaReservoir(
					this.seed, centerX, centerZ, chunkX, chunkZ, blocks,
					ModBlocks.ore_gas_hydrate_eeloo, eelooRock, hbmBasalt, hbmGneiss, acidSea);
		}
	}

	@Override
	public void populate(IChunkProvider provider, int chunkX, int chunkZ) {
		BlockFalling.fallInstantly = true;
		try {
			int baseX = chunkX << 4;
			int baseZ = chunkZ << 4;
			this.rand.setSeed(this.worldObj.getSeed());
			long k = this.rand.nextLong() / 2L * 2L + 1L;
			long l = this.rand.nextLong() / 2L * 2L + 1L;
			this.rand.setSeed((long) chunkX * k + (long) chunkZ * l ^ this.worldObj.getSeed());

			Block eelooRock = ModBlocks.eeloo_rock != null ? ModBlocks.eeloo_rock : Blocks.stone;
			Block stoneDepth = com.hbm.blocks.ModBlocks.stone_depth;
			Block stoneGneiss = com.hbm.blocks.ModBlocks.stone_gneiss;
			boolean spaceEeloo = EuropaSpaceCompat.isEelooModeActive();
			int eelooOreMeta = spaceEeloo ? EuropaSpaceCompat.getEelooBodyOrdinal() : 0;

			int centerX = baseX + 8;
			int centerZ = baseZ + 8;
			int centerTerrain = sampleCenterTerrain(centerX, centerZ);

			// 0. 深层结构优先生成（深层岩石矿藏、基岩矿、地核裂隙）：
			//    必须早于普通地下矿脉执行，避免普通矿物先占据 Y=5..10 的宿主岩导致深层岩壳出现缺口，
			//    同时严格覆盖邻区块溢出的普通矿石，防止长流程/528模式下普通矿穿破深层岩石外壳。
			if(stoneDepth != null) {
				tryDepthDeposit(com.hbm.blocks.ModBlocks.cluster_depth_iron,     scaleChanceDenom(20, 1.25D), 6, 0.6D, eelooRock, stoneDepth, baseX, baseZ);
				tryDepthDeposit(com.hbm.blocks.ModBlocks.cluster_depth_titanium, scaleChanceDenom(28, 1.25D), 6, 0.6D, eelooRock, stoneDepth, baseX, baseZ);
				tryDepthDeposit(com.hbm.blocks.ModBlocks.cluster_depth_tungsten, scaleChanceDenom(centerTerrain == TERRAIN_VOLCANO ? 20 : 28, 1.25D), 6, 0.6D, eelooRock, stoneDepth, baseX, baseZ);
				tryDepthDeposit(com.hbm.blocks.ModBlocks.ore_depth_cinnebar,     scaleChanceDenom(centerTerrain == TERRAIN_VOLCANO ? 12 : 16, 1.15D), 6, 0.8D, eelooRock, stoneDepth, baseX, baseZ);
				tryDepthDeposit(com.hbm.blocks.ModBlocks.ore_depth_zirconium,    scaleChanceDenom(16, 1.15D), 6, 0.8D, eelooRock, stoneDepth, baseX, baseZ);
				tryDepthDeposit(com.hbm.blocks.ModBlocks.ore_depth_borax,        scaleChanceDenom(16, 1.15D), 6, 0.8D, eelooRock, stoneDepth, baseX, baseZ);
			}

			// 0b. 基岩矿（长流程模式 / 528 模式下严格不生成；单区块内与地核裂隙互斥防重叠）
			boolean placedBedrockDeposit = false;
			if(!GlobalConfig.longProcessMode && !GeneralConfig.enable528 && this.rand.nextInt(20) == 0) {
				int bx = baseX + 4 + this.rand.nextInt(8);
				int bz = baseZ + 4 + this.rand.nextInt(8);
				generateBedrockOreSafe(this.worldObj, bx, bz, eelooRock, stoneDepth);
				placedBedrockDeposit = true;
			}

			// 0c. 地核裂隙（y=0 铺 3×3 裂隙 + 7×7 深层岩丘 + 3×3×3 深层岩盖层；火山下更密，全海域稳定可寻）
			if(!placedBedrockDeposit && ModBlocks.core_fissure != null
					&& this.rand.nextInt(centerTerrain == TERRAIN_VOLCANO ? 28 : 56) == 0) {
				int fx = baseX + 4 + this.rand.nextInt(8);
				int fz = baseZ + 4 + this.rand.nextInt(8);
				generateCoreFissureAt(this.worldObj, fx, fz, eelooRock, stoneDepth);
			}

			// 1. 仅生成 HBM 本体矿物（严禁原版矿石、外部模组矿物；严格移除原油、褐煤、页岩气、氟石、钽铁矿、硝石）
			//    欧罗巴专属地下富矿配比：普通矿概率 +15%、矿簇概率 +25%、所有地下矿脉面积/规模 +50%。
			//    航天版直接使用本体多星球 BlockOre/BlockCluster (meta = Body.EELOO)，自动以 Eeloo岩石 为底；
			//    普通 HBM 原版使用本附属的 eeloo_hbm_ore / eeloo_hbm_cluster，同样以 Eeloo岩石 为底。
			// 1a) HBM 基础金属矿簇（生成概率 +25%，矿脉面积 +50%）
			if(spaceEeloo) {
				genHbmOre(com.hbm.blocks.ModBlocks.cluster_iron,      -1, scaleVeins(Math.max(12, WorldConfig.ironClusterSpawn * 2), 1.25D), scaleVeinSize(6), 5, 58, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.cluster_titanium,  -1, scaleVeins(Math.max(4,  WorldConfig.titaniumClusterSpawn), 1.25D), scaleVeinSize(6), 5, 42, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.cluster_aluminium, -1, scaleVeins(Math.max(5,  WorldConfig.aluminiumClusterSpawn), 1.25D), scaleVeinSize(6), 5, 48, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.cluster_copper,    -1, scaleVeins(Math.max(6,  WorldConfig.copperClusterSpawn), 1.25D),   scaleVeinSize(6), 5, 54, eelooRock, baseX, baseZ, eelooOreMeta);
			} else {
				genHbmOre(ModBlocks.eeloo_hbm_cluster, BlockEelooHbmOres.CLUSTER_IRON,      scaleVeins(Math.max(12, WorldConfig.ironClusterSpawn * 2), 1.25D), scaleVeinSize(6), 5, 58, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_cluster, BlockEelooHbmOres.CLUSTER_TITANIUM,  scaleVeins(Math.max(4,  WorldConfig.titaniumClusterSpawn), 1.25D), scaleVeinSize(6), 5, 42, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_cluster, BlockEelooHbmOres.CLUSTER_ALUMINIUM, scaleVeins(Math.max(5,  WorldConfig.aluminiumClusterSpawn), 1.25D), scaleVeinSize(6), 5, 48, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_cluster, BlockEelooHbmOres.CLUSTER_COPPER,    scaleVeins(Math.max(6,  WorldConfig.copperClusterSpawn), 1.25D),   scaleVeinSize(6), 5, 54, eelooRock, baseX, baseZ, 0);
			}

			// 1b) HBM 工业金属、核素与化工矿脉（生成概率 +15%，矿脉面积 +50%；已移除原油/褐煤/氟石/钽铁矿/硝石/钍/石棉）
			if(spaceEeloo) {
				genHbmOre(com.hbm.blocks.ModBlocks.ore_copper,    -1, scaleVeins(Math.max(6, WorldConfig.copperSpawn), 1.15D),    scaleVeinSize(6), 5, 56, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_aluminium, -1, scaleVeins(Math.max(5, WorldConfig.aluminiumSpawn), 1.15D), scaleVeinSize(6), 5, 52, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_lead,      -1, scaleVeins(Math.max(7, WorldConfig.leadSpawn), 1.15D),      scaleVeinSize(8), 5, 44, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_sulfur,    -1, scaleVeins(Math.max(6, WorldConfig.sulfurSpawn), 1.15D),    scaleVeinSize(8), 5, 48, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_titanium,  -1, scaleVeins(Math.max(4, WorldConfig.titaniumSpawn), 1.15D),  scaleVeinSize(6), 5, 38, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_tungsten,  -1, scaleVeins(Math.max(6, WorldConfig.tungstenSpawn) + (centerTerrain == TERRAIN_VOLCANO ? 4 : 0), 1.15D), scaleVeinSize(7), 5, 42, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_uranium,   -1, scaleVeins(Math.max(4, WorldConfig.uraniumSpawn), 1.15D),   scaleVeinSize(5), 5, 30, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_beryllium, -1, scaleVeins(Math.max(3, WorldConfig.berylliumSpawn), 1.15D), scaleVeinSize(4), 5, 34, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_rare,      -1, scaleVeins(Math.max(4, WorldConfig.rareSpawn), 1.15D),      scaleVeinSize(5), 5, 30, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_cinnebar,  -1, scaleVeins(Math.max(3, WorldConfig.cinnebarSpawn) + (centerTerrain == TERRAIN_VOLCANO ? 3 : 0), 1.15D), scaleVeinSize(4), 6, 36, eelooRock, baseX, baseZ, eelooOreMeta);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_cobalt,    -1, scaleVeins(Math.max(3, WorldConfig.cobaltSpawn), 1.15D),    scaleVeinSize(4), 5, 20, eelooRock, baseX, baseZ, eelooOreMeta);
			} else {
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_COPPER,    scaleVeins(Math.max(6, WorldConfig.copperSpawn), 1.15D),    scaleVeinSize(6), 5, 56, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_ALUMINIUM, scaleVeins(Math.max(5, WorldConfig.aluminiumSpawn), 1.15D), scaleVeinSize(6), 5, 52, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_LEAD,      scaleVeins(Math.max(7, WorldConfig.leadSpawn), 1.15D),      scaleVeinSize(8), 5, 44, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_SULFUR,    scaleVeins(Math.max(6, WorldConfig.sulfurSpawn), 1.15D),    scaleVeinSize(8), 5, 48, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_TITANIUM,  scaleVeins(Math.max(4, WorldConfig.titaniumSpawn), 1.15D),  scaleVeinSize(6), 5, 38, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_TUNGSTEN,  scaleVeins(Math.max(6, WorldConfig.tungstenSpawn) + (centerTerrain == TERRAIN_VOLCANO ? 4 : 0), 1.15D), scaleVeinSize(7), 5, 42, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_URANIUM,   scaleVeins(Math.max(4, WorldConfig.uraniumSpawn), 1.15D),   scaleVeinSize(5), 5, 30, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_BERYLLIUM, scaleVeins(Math.max(3, WorldConfig.berylliumSpawn), 1.15D), scaleVeinSize(4), 5, 34, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_RARE,      scaleVeins(Math.max(4, WorldConfig.rareSpawn), 1.15D),      scaleVeinSize(5), 5, 30, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_CINNEBAR,  scaleVeins(Math.max(3, WorldConfig.cinnebarSpawn) + (centerTerrain == TERRAIN_VOLCANO ? 3 : 0), 1.15D), scaleVeinSize(4), 6, 36, eelooRock, baseX, baseZ, 0);
				genHbmOre(ModBlocks.eeloo_hbm_ore, BlockEelooHbmOres.META_COBALT,    scaleVeins(Math.max(3, WorldConfig.cobaltSpawn), 1.15D),    scaleVeinSize(4), 5, 20, eelooRock, baseX, baseZ, 0);
			}

			// 1b+) 玄武岩火山山体内部 (Y=36..114) 的 Eeloo岩石富矿带：铜矿石、铁矿簇、钨矿石、钛矿石、硫矿石
			if(centerTerrain == TERRAIN_VOLCANO) {
				if(spaceEeloo) {
					genHbmOre(com.hbm.blocks.ModBlocks.cluster_iron, -1, scaleVeins(10, 1.25D), scaleVeinSize(6), 36, 114, eelooRock, baseX, baseZ, eelooOreMeta);
					genHbmOre(com.hbm.blocks.ModBlocks.ore_copper,   -1, scaleVeins(8,  1.15D), scaleVeinSize(6), 36, 114, eelooRock, baseX, baseZ, eelooOreMeta);
					genHbmOre(com.hbm.blocks.ModBlocks.ore_tungsten, -1, scaleVeins(8,  1.15D), scaleVeinSize(7), 36, 114, eelooRock, baseX, baseZ, eelooOreMeta);
					genHbmOre(com.hbm.blocks.ModBlocks.ore_titanium, -1, scaleVeins(6,  1.15D), scaleVeinSize(6), 36, 114, eelooRock, baseX, baseZ, eelooOreMeta);
					genHbmOre(com.hbm.blocks.ModBlocks.ore_sulfur,   -1, scaleVeins(8,  1.15D), scaleVeinSize(8), 36, 114, eelooRock, baseX, baseZ, eelooOreMeta);
				} else {
					genHbmOre(ModBlocks.eeloo_hbm_cluster, BlockEelooHbmOres.CLUSTER_IRON, scaleVeins(10, 1.25D), scaleVeinSize(6), 36, 114, eelooRock, baseX, baseZ, 0);
					genHbmOre(ModBlocks.eeloo_hbm_ore,     BlockEelooHbmOres.META_COPPER,  scaleVeins(8,  1.15D), scaleVeinSize(6), 36, 114, eelooRock, baseX, baseZ, 0);
					genHbmOre(ModBlocks.eeloo_hbm_ore,     BlockEelooHbmOres.META_TUNGSTEN,scaleVeins(8,  1.15D), scaleVeinSize(7), 36, 114, eelooRock, baseX, baseZ, 0);
					genHbmOre(ModBlocks.eeloo_hbm_ore,     BlockEelooHbmOres.META_TITANIUM,scaleVeins(6,  1.15D), scaleVeinSize(6), 36, 114, eelooRock, baseX, baseZ, 0);
					genHbmOre(ModBlocks.eeloo_hbm_ore,     BlockEelooHbmOres.META_SULFUR,  scaleVeins(8,  1.15D), scaleVeinSize(8), 36, 114, eelooRock, baseX, baseZ, 0);
				}
			}

			// 1b++) 火山中心岩浆喉口与初始凝固矿壳：当本区块落入某座复式火山正中心时安装火山核心 TileEntity，
			//       仅当邻域存在火山地貌时才扫描热液喷口，避免在纯海域区块白扫 14,848 格
			FeatureNode[] nearbyFeatures = collectNearbyFeatures(centerX, centerZ);
			boolean nearVolcano = (centerTerrain == TERRAIN_VOLCANO);
			if(!nearVolcano) {
				for(int i = 0; i < nearbyFeatures.length; i++) {
					FeatureNode fn = nearbyFeatures[i];
					if(fn != null && fn.terrain == TERRAIN_VOLCANO) {
						double dx = centerX - fn.cx;
						double dz = centerZ - fn.cz;
						double lim = fn.radius + 24.0D;
						if(dx * dx + dz * dz <= lim * lim) {
							nearVolcano = true;
							break;
						}
					}
				}
			}
			if(nearVolcano) {
				installVolcanoCenterHeart(chunkX, chunkZ, baseX, baseZ, nearbyFeatures);
				activateChunkHydrothermalVents(chunkX, chunkZ, baseX, baseZ);
			}

			// 石灰石：欧罗巴地下彻底不生成，仅在海平面以上突出的硫蚀礁岛地表地形生成
			if(centerTerrain == TERRAIN_ATOLL) {
				int surfaceLimeVeins = Math.max(4, WorldConfig.limestoneSpawn / 3);
				genHbmOre(com.hbm.blocks.ModBlocks.stone_resource, EnumStoneType.LIMESTONE.ordinal(),
						surfaceLimeVeins, 14, EuropaLostMode.SEA_LEVEL + 1, 104, eelooRock, baseX, baseZ, eelooOreMeta);
			}
			// 大面积石灰石地表：仅在可能含石灰石的礁岛/拱门地貌尝试生成石灰石笋，彻底消除海域白跑与跨区块级联生成
			if(centerTerrain == TERRAIN_ATOLL || centerTerrain == TERRAIN_ARCH) {
				populateLimestoneStalagmites(baseX, baseZ);
			}
			// 欧罗巴特有原生植物（钙化骨苇 / 硅刺黑蕨 / 蚀雾捕酸笼）
			if(centerTerrain == TERRAIN_ATOLL || centerTerrain == TERRAIN_ARCH || centerTerrain == TERRAIN_VOLCANO || nearVolcano) {
				populateEuropaNativePlants(baseX, baseZ, centerTerrain, nearVolcano);
			}

			// 亚历山大变石矿：按欧罗巴朱砂矿脉数量的约 1/3 生成（普通区块 1 脉/区块，火山区块 2 脉/区块，矿脉规模对齐朱砂）
			Block alexOre = ModBlocks.eeloo_ore_alexandrite != null ? ModBlocks.eeloo_ore_alexandrite : com.hbm.blocks.ModBlocks.ore_alexandrite;
			if(alexOre != null && WorldConfig.alexandriteSpawn > 0) {
				int cinnebarVeins = scaleVeins(Math.max(3, WorldConfig.cinnebarSpawn) + (centerTerrain == TERRAIN_VOLCANO ? 3 : 0), 1.15D);
				int alexVeins = Math.max(1, Math.round(cinnebarVeins / 3.0F));
				genHbmOre(alexOre, 0, alexVeins, scaleVeinSize(4), 5, 24, eelooRock, baseX, baseZ, 0);
			}

			// 1c) HBM 片麻岩深沟与火山脊伴生矿（仅在含片麻岩的火山/蓝洞/深沟海底区块生成，跳过浅海 64 次空扫）
			if(stoneGneiss != null && (nearVolcano || centerTerrain == TERRAIN_SINKHOLE || getSeabedHeight(centerX, centerZ) <= 25)) {
				int maxGneissY = (centerTerrain == TERRAIN_VOLCANO) ? 104 : 26;
				genHbmOre(com.hbm.blocks.ModBlocks.ore_gneiss_iron,     0, scaleVeins(18, 1.15D), scaleVeinSize(6), 12, maxGneissY, stoneGneiss, baseX, baseZ, 0);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_gneiss_gold,     0, scaleVeins(8,  1.15D), scaleVeinSize(6), 12, maxGneissY, stoneGneiss, baseX, baseZ, 0);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_gneiss_uranium,  0, scaleVeins(8,  1.15D), scaleVeinSize(6), 12, maxGneissY, stoneGneiss, baseX, baseZ, 0);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_gneiss_copper,   0, scaleVeins(10, 1.15D), scaleVeinSize(6), 12, maxGneissY, stoneGneiss, baseX, baseZ, 0);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_gneiss_lithium,  0, scaleVeins(6,  1.15D), scaleVeinSize(6), 12, maxGneissY, stoneGneiss, baseX, baseZ, 0);
				genHbmOre(com.hbm.blocks.ModBlocks.ore_gneiss_rare,     0, scaleVeins(5,  1.15D), scaleVeinSize(6), 12, maxGneissY, stoneGneiss, baseX, baseZ, 0);
			}

			// 2. 本附属专属矿物（嵌入 Eeloo 岩石，统一使用 Eeloo岩石 底色变体；生成概率 +15%，矿脉面积 +50%）
			Block leadZincEeloo = ModBlocks.ore_leadzinc_eeloo != null ? ModBlocks.ore_leadzinc_eeloo : ModBlocks.ore_leadzinc;
			if(leadZincEeloo != null && this.rand.nextInt(100) < 81) {
				genHbmOre(leadZincEeloo, 0, 1 + this.rand.nextInt(2), scaleVeinSize(9), 8, 46, eelooRock, baseX, baseZ, 0);
			}
			Block refGoldEeloo = ModBlocks.ore_refractory_gold_eeloo != null ? ModBlocks.ore_refractory_gold_eeloo : ModBlocks.ore_refractory_gold;
			if(refGoldEeloo != null && this.rand.nextInt(100) < 63) {
				genHbmOre(refGoldEeloo, 0, 1, scaleVeinSize(7), 8, 42, eelooRock, baseX, baseZ, 0);
			}
			Block scheeliteEeloo = ModBlocks.ore_scheelite_eeloo != null ? ModBlocks.ore_scheelite_eeloo : ModBlocks.ore_scheelite;
			if(scheeliteEeloo != null && this.rand.nextInt(centerTerrain == TERRAIN_VOLCANO ? 6 : 10) == 0) {
				int sx = baseX + 5 + this.rand.nextInt(6);
				int sy = 10 + this.rand.nextInt(16);
				int sz = baseZ + 5 + this.rand.nextInt(6);
				OreVeinPlacer.placeFilled(this.worldObj, this.rand, sx, sy, sz, 5, scheeliteEeloo, 6, 30, eelooRock);
			}
			// 2b) 仅在欧罗巴生成的全新矿物：蓝石棉矿（石棉粉 + 青金石粉）与烧绿石（萤石粉 + 纯钽铁矿）
			if(ModBlocks.ore_blue_asbestos != null) {
				int blueVeins = scaleVeins(3, 1.15D) + (centerTerrain == TERRAIN_VOLCANO ? 2 : 0);
				genHbmOre(ModBlocks.ore_blue_asbestos, 0, blueVeins, scaleVeinSize(6), 18, 60, eelooRock, baseX, baseZ, 0);
			}
			if(ModBlocks.ore_pyrochlore != null) {
				int pyroVeins = scaleVeins(2, 1.15D) + ((centerTerrain == TERRAIN_VOLCANO || centerTerrain == TERRAIN_ATOLL) ? 1 : 0);
				genHbmOre(ModBlocks.ore_pyrochlore, 0, pyroVeins, scaleVeinSize(5), 6, 38, eelooRock, baseX, baseZ, 0);
			}
			// 2c) 卤硝岩（参照 OreLayer3D 3D Perlin 噪声生成大片层状蒸发岩矿床，仅替换 Eeloo 岩石）
			populateHaloniterStrata(baseX, baseZ, eelooRock);
			// 注：Eeloo 可燃冰矿床（~9 区块、Y=10~24）已前置至 provideChunk 跨区块零级联雕刻

			// 3. 深海结核簇（海域、浮冰架下方或混沌裂渊蓝洞底部 Y <= 34 的海床表层）
			if((centerTerrain == TERRAIN_OCEAN || centerTerrain == TERRAIN_ICE || centerTerrain == TERRAIN_SINKHOLE)
					&& ModBlocks.deep_sea_nodule != null && this.rand.nextInt(3) == 0) {
				int nx = baseX + 4 + this.rand.nextInt(8);
				int nz = baseZ + 4 + this.rand.nextInt(8);
				int sy = getSeabedHeight(nx, nz);
				if(sy <= 34) {
					int count = 2 + this.rand.nextInt(4);
					for(int i = 0; i < count; i++) {
						int px = nx + this.rand.nextInt(5) - 2;
						int pz = nz + this.rand.nextInt(5) - 2;
						int py = getSeabedHeight(px, pz);
						Block cur = worldObj.getBlock(px, py, pz);
						if(cur != Blocks.bedrock && cur != Blocks.air && cur != ModBlocks.acid_nuclear_seawater) {
							worldObj.setBlock(px, py, pz, ModBlocks.deep_sea_nodule, 0, 2);
						}
					}
				}
			}

			// 4. HBM 原版「奇怪的石头」(ModBlocks.stone_keyhole，供红钥匙开启红房间)：
			//    对齐 HbmWorldGen 频率（每区块 1/4 概率，Y=12..35），兼容欧罗巴地下岩层并严格留在当前区块内防级联生成
			if(com.hbm.blocks.ModBlocks.stone_keyhole != null && this.rand.nextInt(4) == 0) {
				int kx = baseX + 2 + this.rand.nextInt(12);
				int kz = baseZ + 2 + this.rand.nextInt(12);
				int maxKy = Math.min(35, Math.max(12, getSeabedHeight(kx, kz) - 2));
				int ky = 12 + this.rand.nextInt(Math.max(1, maxKy - 12 + 1));
				Block host = this.worldObj.getBlock(kx, ky, kz);
				if(host == eelooRock || host == Blocks.stone
						|| (stoneGneiss != null && host == stoneGneiss)
						|| (com.hbm.blocks.ModBlocks.basalt != null && host == com.hbm.blocks.ModBlocks.basalt)) {
					this.worldObj.setBlock(kx, ky, kz, com.hbm.blocks.ModBlocks.stone_keyhole, 0, 2);
				}
			}
		} finally {
			BlockFalling.fallInstantly = false;
		}
	}

	/** 在欧罗巴大面积暴露的 HBM 石灰石地表上生成正立石灰石笋（含真矿物石笋与拟态氟晶石魔）。 */
	private void populateLimestoneStalagmites(int baseX, int baseZ) {
		if(ModBlocks.limestone_stalagmite == null || com.hbm.blocks.ModBlocks.stone_resource == null) return;
		int limeMeta = EnumStoneType.LIMESTONE.ordinal();
		int maxInChunk = 2 + this.rand.nextInt(4); // 2..5 根/石灰石区块
		int placed = 0;

		for(int attempt = 0; attempt < 26 && placed < maxInChunk; attempt++) {
			// 严格留出 3 格内边距，确保 ±2 邻格检查与放置完全落在本区块 [baseX+1..baseX+14] 内，杜绝级联区块生成
			int wx = baseX + 3 + this.rand.nextInt(10);
			int wz = baseZ + 3 + this.rand.nextInt(10);
			int topY = Math.min(140, this.worldObj.getHeightValue(wx, wz));
			int groundY = -1;
			for(int y = topY; y >= EuropaLostMode.SEA_LEVEL + 1; y--) {
				Block b = this.worldObj.getBlock(wx, y, wz);
				if(b == null || b.isAir(this.worldObj, wx, y, wz)) continue;
				if(b == com.hbm.blocks.ModBlocks.stone_resource && this.worldObj.getBlockMetadata(wx, y, wz) == limeMeta) {
					groundY = y;
				}
				break;
			}
			if(groundY < EuropaLostMode.SEA_LEVEL + 1) continue;

			// 必须坐落于「大面积石灰石」之上：周围 4 邻格至少 3 格同样是石灰石（高度允许 ±1 缓坡）
			int limeNeighbors = 0;
			int[][] dirs = new int[][] { {1, 0}, {-1, 0}, {0, 1}, {0, -1} };
			for(int d = 0; d < 4; d++) {
				int nx = wx + dirs[d][0];
				int nz = wz + dirs[d][1];
				for(int dy = -1; dy <= 1; dy++) {
					if(this.worldObj.getBlock(nx, groundY + dy, nz) == com.hbm.blocks.ModBlocks.stone_resource
							&& this.worldObj.getBlockMetadata(nx, groundY + dy, nz) == limeMeta) {
						limeNeighbors++;
						break;
					}
				}
			}
			if(limeNeighbors < 3) continue;

			// 顶上 2 格净空，且周围 2 格内不挤在一起
			if(!this.worldObj.isAirBlock(wx, groundY + 1, wz) || !this.worldObj.isAirBlock(wx, groundY + 2, wz)) continue;
			boolean crowded = false;
			for(int dx = -2; dx <= 2 && !crowded; dx++) {
				for(int dz = -2; dz <= 2 && !crowded; dz++) {
					if(dx == 0 && dz == 0) continue;
					if(this.worldObj.getBlock(wx + dx, groundY + 1, wz + dz) == ModBlocks.limestone_stalagmite) {
						crowded = true;
					}
				}
			}
			if(crowded) continue;

			// ~35% 概率为氟晶石魔拟态，~65% 概率为真·钙粉+萤石矿笋
			boolean mimic = this.rand.nextFloat() < 0.35F;
			BlockLimestoneStalagmite.placeStalagmite(this.worldObj, wx, groundY + 1, wz, mimic);
			placed++;
		}
	}

	/**
	 * 在欧罗巴新生成区块布置 3 种特有原生植物（严格内缩 3 格防级联生成）：
	 * <ul>
	 *   <li><b>钙化骨苇</b>：酸海沿岸与礁岛低滩（SEA_LEVEL .. SEA_LEVEL + 9），1~3 格高成簇生长；</li>
	 *   <li><b>硅刺黑蕨</b>：火山玄武岩地表与热区岩坡；</li>
	 *   <li><b>蚀雾捕酸笼</b>：荒岩洼地稀疏分布（远离初始出生基地 64 格以上）。</li>
	 * </ul>
	 */
	private void populateEuropaNativePlants(int baseX, int baseZ, int centerTerrain, boolean nearVolcano) {
		// 1) 钙化骨苇（酸海沿岸 / 石灰岩滩）
		if(ModBlocks.calcified_bone_reed != null && (centerTerrain == TERRAIN_ATOLL || centerTerrain == TERRAIN_ARCH)) {
			int reedPlaced = 0;
			int reedCap = 2 + this.rand.nextInt(4);
			for(int attempt = 0; attempt < 18 && reedPlaced < reedCap; attempt++) {
				int wx = baseX + 3 + this.rand.nextInt(10);
				int wz = baseZ + 3 + this.rand.nextInt(10);
				int topY = Math.min(EuropaLostMode.SEA_LEVEL + 10, this.worldObj.getHeightValue(wx, wz));
				int groundY = -1;
				for(int y = topY; y >= EuropaLostMode.SEA_LEVEL; y--) {
					Block b = this.worldObj.getBlock(wx, y, wz);
					if(b == null || b.isAir(this.worldObj, wx, y, wz)) continue;
					if(com.makentmgreatagain.europa.BlockCalcifiedBoneReed.isValidSubstrate(b)) {
						groundY = y;
					}
					break;
				}
				if(groundY < EuropaLostMode.SEA_LEVEL || groundY > EuropaLostMode.SEA_LEVEL + 8) continue;
				if(!this.worldObj.isAirBlock(wx, groundY + 1, wz)) continue;
				if(!ModBlocks.calcified_bone_reed.canPlaceBlockAt(this.worldObj, wx, groundY + 1, wz)) continue;

				int h = 1 + this.rand.nextInt(3);
				for(int k = 0; k < h; k++) {
					if(!this.worldObj.isAirBlock(wx, groundY + 1 + k, wz)) break;
					this.worldObj.setBlock(wx, groundY + 1 + k, wz, ModBlocks.calcified_bone_reed, 0, 2);
				}
				reedPlaced++;
			}
		}

		// 2) 硅刺黑蕨（火山玄武岩带）
		if(ModBlocks.silica_thorn_fern != null && (centerTerrain == TERRAIN_VOLCANO || nearVolcano)) {
			int fernPlaced = 0;
			int fernCap = 2 + this.rand.nextInt(4);
			for(int attempt = 0; attempt < 20 && fernPlaced < fernCap; attempt++) {
				int wx = baseX + 3 + this.rand.nextInt(10);
				int wz = baseZ + 3 + this.rand.nextInt(10);
				int topY = Math.min(138, this.worldObj.getHeightValue(wx, wz));
				int groundY = -1;
				for(int y = topY; y >= EuropaLostMode.SEA_LEVEL + 1; y--) {
					Block b = this.worldObj.getBlock(wx, y, wz);
					if(b == null || b.isAir(this.worldObj, wx, y, wz)) continue;
					if(com.hbm.blocks.ModBlocks.basalt != null && b == com.hbm.blocks.ModBlocks.basalt) {
						groundY = y;
					}
					break;
				}
				if(groundY < EuropaLostMode.SEA_LEVEL + 1) continue;
				if(!this.worldObj.isAirBlock(wx, groundY + 1, wz)) continue;
				this.worldObj.setBlock(wx, groundY + 1, wz, ModBlocks.silica_thorn_fern, 0, 2);
				fernPlaced++;
			}
		}

		// 3) 蚀雾捕酸笼（110 HP 扎根肉食植物：稀疏分布于荒岩陆地，远离初始基地 64 格外，和平模式不刷）
		if(this.worldObj.difficultySetting != net.minecraft.world.EnumDifficulty.PEACEFUL
				&& (centerTerrain == TERRAIN_ATOLL || centerTerrain == TERRAIN_ARCH) && this.rand.nextInt(9) == 0) {
			int wx = baseX + 4 + this.rand.nextInt(8);
			int wz = baseZ + 4 + this.rand.nextInt(8);
			if((long) wx * (long) wx + (long) wz * (long) wz > 64L * 64L) {
				int topY = Math.min(132, this.worldObj.getHeightValue(wx, wz));
				int groundY = -1;
				for(int y = topY; y >= EuropaLostMode.SEA_LEVEL + 1; y--) {
					Block b = this.worldObj.getBlock(wx, y, wz);
					if(b == null || b.isAir(this.worldObj, wx, y, wz)) continue;
					if(b.getMaterial().isSolid() && b.isOpaqueCube()) {
						groundY = y;
					}
					break;
				}
				if(groundY >= EuropaLostMode.SEA_LEVEL + 1
						&& this.worldObj.isAirBlock(wx, groundY + 1, wz)
						&& this.worldObj.isAirBlock(wx, groundY + 2, wz)
						&& this.worldObj.isAirBlock(wx, groundY + 3, wz)) {
					com.makentmgreatagain.europa.entity.EntityAcidPitcher pitcher =
							new com.makentmgreatagain.europa.entity.EntityAcidPitcher(this.worldObj);
					pitcher.setLocationAndAngles(wx + 0.5D, groundY + 1.0D, wz + 0.5D,
							this.rand.nextFloat() * 360.0F, 0.0F);
					this.worldObj.spawnEntityInWorld(pitcher);
				}
			}
		}
	}

	private void genHbmOre(Block ore, int metaMode, int veins, int size, int minY, int maxY,
			Block target, int baseX, int baseZ, int eelooOreMeta) {
		if(ore == null || target == null || veins <= 0 || size <= 0) return;
		int meta;
		if(metaMode >= 0) {
			meta = metaMode;
		} else {
			meta = (eelooOreMeta > 0 && (ore instanceof BlockOre)) ? eelooOreMeta : 0;
		}
		WorldGenMinable gen = new WorldGenMinable(ore, meta, size, target);
		int span = Math.max(1, maxY - minY);
		for(int i = 0; i < veins; i++) {
			int x = baseX + this.rand.nextInt(16);
			int y = minY + this.rand.nextInt(span);
			int z = baseZ + this.rand.nextInt(16);
			gen.generate(this.worldObj, this.rand, x, y, z);
		}
	}

	/** 若当前区块包含某座复式火山的正中心，在火山口湖底放置不可破坏的岩浆喉口核心并预凝一圈火山凝晶矿。 */
	private void installVolcanoCenterHeart(int chunkX, int chunkZ, int baseX, int baseZ, FeatureNode[] nearby) {
		if(ModBlocks.volcano_magma_vent == null || nearby == null) return;
		for(int i = 0; i < nearby.length; i++) {
			FeatureNode n = nearby[i];
			if(n == null || n.terrain != TERRAIN_VOLCANO) continue;
			int vcx = (int) Math.round(n.cx);
			int vcz = (int) Math.round(n.cz);
			if((vcx >> 4) != chunkX || (vcz >> 4) != chunkZ) continue;

			double craterFloorBase = 86.0D + (n.peakHeight - 110.0D) * 0.35D;
			int lavaLevel = (int) Math.round(craterFloorBase + 5.0D);
			int heartY = Math.max(66, (int) Math.round(craterFloorBase) - 1);

			// 喉口正下方与四周托底，确保喉口稳坐于玄武岩之上
			Block hbmBasalt = com.hbm.blocks.ModBlocks.basalt != null ? com.hbm.blocks.ModBlocks.basalt : Blocks.obsidian;
			this.worldObj.setBlock(vcx, heartY - 1, vcz, hbmBasalt, 0, 2);
			this.worldObj.setBlock(vcx, heartY, vcz, ModBlocks.volcano_magma_vent, 0, 2);
			net.minecraft.tileentity.TileEntity te = this.worldObj.getTileEntity(vcx, heartY, vcz);
			if(te instanceof TileEntityVolcanoHeart) {
				((TileEntityVolcanoHeart) te).setLavaLevel(lavaLevel);
			}
			// 保证喉口正上方通道畅通为源岩浆
			for(int y = heartY + 1; y <= lavaLevel; y++) {
				this.worldObj.setBlock(vcx, y, vcz, Blocks.lava, 0, 2);
			}

			// 在当前区块范围内的火山口熔岩湖边缘预凝少量火山凝晶矿，初到火山口即可看见熔岩结壳效果
			if(ModBlocks.ore_volcanic_sinter != null) {
				int minX = Math.max(baseX, vcx - 5);
				int maxX = Math.min(baseX + 15, vcx + 5);
				int minZ = Math.max(baseZ, vcz - 5);
				int maxZ = Math.min(baseZ + 15, vcz + 5);
				int seeded = 0;
				for(int x = minX; x <= maxX && seeded < 10; x++) {
					for(int z = minZ; z <= maxZ && seeded < 10; z++) {
						int dx = x - vcx;
						int dz = z - vcz;
						int d2 = dx * dx + dz * dz;
						if(d2 < 6 || d2 > 28) continue;
						Block cur = this.worldObj.getBlock(x, lavaLevel, z);
						if(cur == Blocks.lava && this.rand.nextInt(4) == 0) {
							this.worldObj.setBlock(x, lavaLevel, z, ModBlocks.ore_volcanic_sinter, 0, 2);
							seeded++;
						}
					}
				}
			}
		}
	}

	/** 为 provideChunk 批量放置的火山热液喷口创建并挂载 TileEntityHydrothermalVent，确保每 8 秒喷发即刻生效。 */
	private void activateChunkHydrothermalVents(int chunkX, int chunkZ, int baseX, int baseZ) {
		if(ModBlocks.hydrothermal_vent == null) return;
		Chunk chunk = this.worldObj.getChunkFromChunkCoords(chunkX, chunkZ);
		if(chunk == null) return;
		for(int lx = 0; lx < 16; lx++) {
			for(int lz = 0; lz < 16; lz++) {
				for(int y = EuropaLostMode.SEA_LEVEL + 4; y <= 121; y++) {
					if(chunk.getBlock(lx, y, lz) == ModBlocks.hydrothermal_vent) {
						int wx = baseX + lx;
						int wz = baseZ + lz;
						if(this.worldObj.getTileEntity(wx, y, wz) == null) {
							this.worldObj.setTileEntity(wx, y, wz, new TileEntityHydrothermalVent());
						}
					}
				}
			}
		}
	}

	private static int scaleVeins(int base, double factor) {
		return Math.max(1, (int) Math.round(base * factor));
	}

	private static int scaleVeinSize(int base) {
		return Math.max(1, (int) Math.round(base * 1.5D));
	}

	private static int scaleChanceDenom(int denom, double probFactor) {
		if(denom <= 1) return 1;
		return Math.max(1, (int) Math.round(denom / probFactor));
	}

	private void tryDepthDeposit(Block coreOre, int chance, int radius, double fill,
			Block eelooRock, Block stoneDepth, int baseX, int baseZ) {
		if(coreOre == null || stoneDepth == null || chance <= 0) return;
		if(this.rand.nextInt(chance) != 0) return;
		int margin = Math.min(7, Math.max(1, radius));
		int span = Math.max(1, 16 - margin * 2);
		int x = baseX + margin + this.rand.nextInt(span);
		int y = 1 + this.rand.nextInt(4);
		int z = baseZ + margin + this.rand.nextInt(span);
		generateDepthDepositStrict(this.worldObj, x, y, z, radius, fill, coreOre, this.rand, eelooRock, stoneDepth);
	}

	/**
	 * 严密深层矿藏生成器：与 HBM {@code DepthDeposit.generate} 几何一致，但允许覆盖邻区块溢出的
	 * 欧罗巴普通矿脉/矿簇，确保深层岩石外壳完整封闭，绝不被普通矿石打穿。
	 */
	private static void generateDepthDepositStrict(World world, int x, int y, int z, int size, double fill,
			Block coreOre, Random rand, Block eelooRock, Block stoneDepth) {
		for(int i = x - size; i <= x + size; i++) {
			for(int j = y - size; j <= y + size; j++) {
				for(int k = z - size; k <= z + size; k++) {
					if(j < 1 || j > 126) continue;
					double len = Vec3.createVectorHelper(x - i, y - j, z - k).lengthVector();
					Block target = world.getBlock(i, j, k);
					if(isReplaceableByDepthStructure(world, i, j, k, target, eelooRock, stoneDepth)) {
						if(len + rand.nextInt(2) < size * fill) {
							world.setBlock(i, j, k, coreOre, 0, 2);
						} else if(len + rand.nextInt(2) <= size) {
							world.setBlock(i, j, k, stoneDepth, 0, 2);
						}
					}
				}
			}
		}
	}

	/** 在当前区块 [baseX..baseX+15, baseZ..baseZ+15] 生成卤硝岩 3D 层状矿床（零级联加载区块）。 */
	private void populateHaloniterStrata(int baseX, int baseZ, Block eelooRock) {
		if(ModBlocks.haloniter_rock == null) return;
		if(this.haloniterNoiseX == null) {
			this.haloniterNoiseX = new NoiseGeneratorPerlin(new Random(this.seed + 7101L), 4);
			this.haloniterNoiseY = new NoiseGeneratorPerlin(new Random(this.seed + 7102L), 4);
			this.haloniterNoiseZ = new NoiseGeneratorPerlin(new Random(this.seed + 7103L), 4);
		}
		fillHaloniterStrata(this.worldObj, this.seed, baseX, baseZ, eelooRock,
				this.haloniterNoiseX, this.haloniterNoiseY, this.haloniterNoiseZ,
				this.haloniterCacheX, this.haloniterCacheZ);
	}

	/**
	 * 旧存档兼容补刷入口：对已生成区块安全补刷卤硝岩 3D 矿床。
	 * 仅替换天然 {@code eeloo_rock} 或 {@code Blocks.stone}，绝不覆盖已有矿脉、深层岩壳、水体或玩家建筑。
	 *
	 * @return 实际替换的方块数
	 */
	public static int retrogenHaloniterStrata(World world, int chunkX, int chunkZ) {
		if(world == null || world.isRemote || ModBlocks.haloniter_rock == null) return 0;
		Block eelooRock = ModBlocks.eeloo_rock != null ? ModBlocks.eeloo_rock : Blocks.stone;
		long worldSeed = world.getSeed();
		synchronized(HALONITER_STATIC_LOCK) {
			if(haloniterStaticNoiseX == null || haloniterStaticSeed != worldSeed) {
				haloniterStaticNoiseX = new NoiseGeneratorPerlin(new Random(worldSeed + 7101L), 4);
				haloniterStaticNoiseY = new NoiseGeneratorPerlin(new Random(worldSeed + 7102L), 4);
				haloniterStaticNoiseZ = new NoiseGeneratorPerlin(new Random(worldSeed + 7103L), 4);
				haloniterStaticSeed = worldSeed;
			}
			return fillHaloniterStrata(world, worldSeed, chunkX << 4, chunkZ << 4, eelooRock,
					haloniterStaticNoiseX, haloniterStaticNoiseY, haloniterStaticNoiseZ,
					HALONITER_STATIC_CACHE_X, HALONITER_STATIC_CACHE_Z);
		}
	}

	private static int fillHaloniterStrata(World world, long worldSeed, int baseX, int baseZ, Block eelooRock,
			NoiseGeneratorPerlin noiseX, NoiseGeneratorPerlin noiseY, NoiseGeneratorPerlin noiseZ,
			double[][] cacheX, double[][] cacheZ) {
		// 刷新面积翻倍：水平步长 0.04 -> 0.028（单片水平面积 ~2x），阈值 250 -> 185，深海区域下探至 Y=12
		final double scaleH = 0.028D;
		final double scaleV = 0.20D;
		final double threshold = 185.0D;
		final int minY = 12;

		for(int o = 0; o < 16; o++) {
			for(int y = 54; y >= minY; y--) {
				cacheX[o][y] = noiseX.func_151601_a(y * scaleV, (baseZ + o) * scaleH);
				cacheZ[o][y] = noiseZ.func_151601_a((baseX + o) * scaleH, y * scaleV);
			}
		}

		int placed = 0;
		for(int ox = 0; ox < 16; ox++) {
			int x = baseX + ox;
			for(int oz = 0; oz < 16; oz++) {
				int z = baseZ + oz;
				int maxY = Math.min(54, computeSeabedHeight(worldSeed, x, z) - 2);
				if(maxY < minY) continue;
				double ny = noiseY.func_151601_a(x * scaleH, z * scaleH);
				for(int y = maxY; y >= minY; y--) {
					double nx = cacheX[oz][y];
					double nz = cacheZ[ox][y];
					if(nx * ny * nz > threshold) {
						Block target = world.getBlock(x, y, z);
						if(target == eelooRock || target == Blocks.stone) {
							world.setBlock(x, y, z, ModBlocks.haloniter_rock, 0, 2);
							placed++;
						}
					}
				}
			}
		}
		return placed;
	}

	private static boolean isProtectedDepthOrSpecial(Block b, Block stoneDepth) {
		if(b == null || b == Blocks.air) return true;
		if(b == stoneDepth || b instanceof BlockDepth) return true;
		if(b == ModBlocks.core_fissure || b == ModBlocks.acid_nuclear_seawater
				|| b == ModBlocks.volcano_magma_vent || b == ModBlocks.hydrothermal_vent) {
			return true;
		}
		if(b == com.hbm.blocks.ModBlocks.ore_bedrock || b == com.hbm.blocks.ModBlocks.ore_bedrock_oil) {
			return true;
		}
		return false;
	}

	private static boolean isEuropaRegularOre(Block b) {
		if(b == null) return false;
		if(b == ModBlocks.eeloo_hbm_ore
				|| b == ModBlocks.eeloo_hbm_cluster
				|| b == ModBlocks.eeloo_ore_alexandrite
				|| b == ModBlocks.ore_leadzinc_eeloo
				|| b == ModBlocks.ore_leadzinc
				|| b == ModBlocks.ore_refractory_gold_eeloo
				|| b == ModBlocks.ore_refractory_gold
				|| b == ModBlocks.ore_scheelite_eeloo
				|| b == ModBlocks.ore_scheelite
				|| b == ModBlocks.ore_blue_asbestos
				|| b == ModBlocks.ore_pyrochlore
				|| b == ModBlocks.haloniter_rock
				|| b == ModBlocks.ore_gas_hydrate_eeloo
				|| b == ModBlocks.ore_gas_hydrate_eeloo_empty
				|| b == ModBlocks.ore_gas_hydrate
				|| b == ModBlocks.ore_gas_hydrate_empty) {
			return true;
		}
		if(b instanceof BlockOre) return true;
		if(b == com.hbm.blocks.ModBlocks.cluster_iron
				|| b == com.hbm.blocks.ModBlocks.cluster_titanium
				|| b == com.hbm.blocks.ModBlocks.cluster_aluminium
				|| b == com.hbm.blocks.ModBlocks.cluster_copper
				|| b == com.hbm.blocks.ModBlocks.ore_alexandrite
				|| b == com.hbm.blocks.ModBlocks.ore_gneiss_iron
				|| b == com.hbm.blocks.ModBlocks.ore_gneiss_gold
				|| b == com.hbm.blocks.ModBlocks.ore_gneiss_uranium
				|| b == com.hbm.blocks.ModBlocks.ore_gneiss_copper
				|| b == com.hbm.blocks.ModBlocks.ore_gneiss_lithium
				|| b == com.hbm.blocks.ModBlocks.ore_gneiss_rare) {
			return true;
		}
		return false;
	}

	private static boolean isReplaceableByDepthStructure(World world, int x, int y, int z,
			Block target, Block eelooRock, Block stoneDepth) {
		if(isProtectedDepthOrSpecial(target, stoneDepth)) return false;
		if(target == eelooRock || target == Blocks.stone || target == Blocks.bedrock) return true;
		if(target.isReplaceableOreGen(world, x, y, z, eelooRock)
				|| target.isReplaceableOreGen(world, x, y, z, Blocks.bedrock)) {
			return true;
		}
		return isEuropaRegularOre(target);
	}

	private static void generateCoreFissureAt(World world, int x, int z, Block eelooRock, Block stoneDepth) {
		for(int ix = x - 1; ix <= x + 1; ix++) {
			for(int iz = z - 1; iz <= z + 1; iz++) {
				if(world.getBlock(ix, 0, iz).isReplaceableOreGen(world, ix, 0, iz, Blocks.bedrock)) {
					world.setBlock(ix, 0, iz, ModBlocks.core_fissure, 0, 2);
				}
			}
		}
		if(stoneDepth == null) return;
		for(int ix = x - 3; ix <= x + 3; ix++) {
			for(int iz = z - 3; iz <= z + 3; iz++) {
				for(int iy = 1; iy < 7; iy++) {
					Block b = world.getBlock(ix, iy, iz);
					if(iy >= 3 && b != Blocks.bedrock) continue;
					if(isReplaceableByDepthStructure(world, ix, iy, iz, b, eelooRock, stoneDepth)) {
						world.setBlock(ix, iy, iz, stoneDepth, 0, 2);
					}
				}
			}
		}
		for(int ix = x - 1; ix <= x + 1; ix++) {
			for(int iz = z - 1; iz <= z + 1; iz++) {
				for(int iy = 1; iy <= 3; iy++) {
					world.setBlock(ix, iy, iz, stoneDepth, 0, 2);
				}
			}
		}
	}

	private static void generateBedrockOreSafe(World world, int x, int z, Block eelooRock, Block stoneDepth) {
		if(!spaceBedrockMethodChecked) {
			spaceBedrockMethodChecked = true;
			try {
				spaceBedrockGenerateAuto = BedrockOre.class.getMethod(
						"generateAuto", World.class, int.class, int.class, Block.class, FluidStack.class);
			} catch(Throwable ignored) {
				spaceBedrockGenerateAuto = null;
			}
		}
		try {
			if(spaceBedrockGenerateAuto != null) {
				spaceBedrockGenerateAuto.invoke(null, world, Integer.valueOf(x), Integer.valueOf(z), eelooRock, null);
				return;
			}
		} catch(Throwable t) {
			com.makentmgreatagain.MakeNTMGreatAgain.LOG.warn("[EuropaLost] Space BedrockOre.generateAuto failed at ("
					+ x + ", " + z + "): " + t.getMessage());
		}
		BedrockOre.generateAuto(world, x, z);
		if(stoneDepth != null) {
			for(int ix = x - 3; ix <= x + 3; ix++) {
				for(int iz = z - 3; iz <= z + 3; iz++) {
					for(int iy = 1; iy < 7; iy++) {
						Block b = world.getBlock(ix, iy, iz);
						if(iy >= 3 && b != Blocks.bedrock) continue;
						if(isReplaceableByDepthStructure(world, ix, iy, iz, b, eelooRock, stoneDepth)) {
							world.setBlock(ix, iy, iz, stoneDepth, 0, 2);
						}
					}
				}
			}
		}
	}

	@Override
	public boolean chunkExists(int chunkX, int chunkZ) {
		return true;
	}

	@Override
	public boolean saveChunks(boolean flag, IProgressUpdate progress) {
		return true;
	}

	@Override
	public boolean unloadQueuedChunks() {
		return false;
	}

	@Override
	public boolean canSave() {
		return true;
	}

	@Override
	public String makeString() {
		return "EuropaLostAcidOcean";
	}

	@Override
	@SuppressWarnings("rawtypes")
	public List getPossibleCreatures(EnumCreatureType type, int x, int y, int z) {
		// 欧罗巴/Eeloo 毒气酸海星球彻底禁止任何自然生物生成
		return Collections.emptyList();
	}

	@Override
	public ChunkPosition func_147416_a(World world, String structureName, int x, int y, int z) {
		return null;
	}

	@Override
	public int getLoadedChunkCount() {
		return 0;
	}

	@Override
	public void recreateStructures(int chunkX, int chunkZ) {
	}

	@Override
	public void saveExtraData() {
	}
}
