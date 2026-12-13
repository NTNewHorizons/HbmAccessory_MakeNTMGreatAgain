package com.makentmgreatagain.europa;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * 「工业矿灯」纯客户端本地动态局部光管理器（高性能增量版）：
 * <ul>
 *   <li>直接读写 {@link Chunk#setLightValue} 并按 3×3 区块缓存，避免 {@link World#setLightValue} 逐格调用
 *       {@code RenderGlobal.markBlockForRenderUpdate} 造成数千次线性扫描与掉帧；</li>
 *   <li>使用 17 桶 0-allocation 代价最短路（空气代价 2、液体代价 3，最大代价 16），陆地矿洞自然平滑衰减 8 格
 *       （14→13→11→10→8→6→4→2→1→0）、水下约 6 格，完整球体绝不截断、无生硬暗边；</li>
 *   <li>精确使用 {@code player.boundingBox.minY} 计算头部高度，修复 1.7.10 客户端 {@code posY + getEyeHeight()}
 *       高出 1.62 格导致光源卡进 2 格矿道天花板的问题；</li>
 *   <li>移动时做内存差量切换（重叠格平滑过渡不闪黑，仅刷新实际发生亮度变化的最小包围盒一次），
 *       原地不动或转视角零开销，卸下头盔/切维度时精确还原原始光照。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public final class HeadlampLightController {

	private static final int MAX_RADIUS = 8;
	private static final int GRID_DIM = MAX_RADIUS * 2 + 1; // 17
	private static final int GRID_SIZE = GRID_DIM * GRID_DIM * GRID_DIM; // 4913
	private static final int MAX_COST = 16;
	private static final int BUCKET_COUNT = MAX_COST + 1; // 17
	private static final int MAX_NODES = 2048;
	private static final int MAX_TOUCHED = 1200; // radius-8 3D Manhattan ball max = 833 blocks
	private static final int MOVE_THROTTLE_TICKS = 3;
	private static final int RECHECK_INTERVAL_TICKS = 10;

	// 代价 → 方块光照等级查表：平滑衰减至 1→0，边界无任何断崖截断
	// 空气 (cost 2/格): 14, 13, 11, 10, 8, 6, 4, 2, 1 (8 格)
	// 液体 (cost 3/格): 14, 12, 10, 7, 4, 1 (约 6 格)
	private static final byte[] COST_TO_LIGHT = new byte[] {
		14, 13, 13, 12, 11, 10, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1, 1
	};

	private static final int[][] DIRS = new int[][] {
		{ 1, 0, 0 }, { -1, 0, 0 },
		{ 0, 1, 0 }, { 0, -1, 0 },
		{ 0, 0, 1 }, { 0, 0, -1 }
	};

	// VIS_STATE 低 7 位保存 (cost + 1) [1..17]，0 表示未访问；最高位 0x80 表示差量合并阶段已处理
	private static final byte[] VIS_STATE = new byte[GRID_SIZE];
	private static final int[] BUCKET_HEAD = new int[BUCKET_COUNT];
	private static final int[] NODE_NEXT = new int[MAX_NODES];
	private static final short[] NODE_GRID = new short[MAX_NODES];
	private static final byte[] NODE_COST = new byte[MAX_NODES];
	private static final short[] UNIQUE_GRID = new short[MAX_TOUCHED];

	// 3×3 区块缓存，消除单次刷新内数千次 HashMap 查区块开销
	private static final Chunk[] CHUNK_CACHE = new Chunk[9];
	private static int chunkCacheBaseX = Integer.MIN_VALUE;
	private static int chunkCacheBaseZ = Integer.MIN_VALUE;

	// 双缓冲差量表（零分配切换）
	private static World activeWorld = null;
	private static int lastCenterX = Integer.MIN_VALUE;
	private static int lastCenterY = Integer.MIN_VALUE;
	private static int lastCenterZ = Integer.MIN_VALUE;

	private static int prevCount = 0;
	private static int[] prevX = new int[MAX_TOUCHED];
	private static int[] prevY = new int[MAX_TOUCHED];
	private static int[] prevZ = new int[MAX_TOUCHED];
	private static byte[] prevOrig = new byte[MAX_TOUCHED];
	private static byte[] prevWritten = new byte[MAX_TOUCHED];

	private static int nextCount = 0;
	private static int[] nextX = new int[MAX_TOUCHED];
	private static int[] nextY = new int[MAX_TOUCHED];
	private static int[] nextZ = new int[MAX_TOUCHED];
	private static byte[] nextOrig = new byte[MAX_TOUCHED];
	private static byte[] nextWritten = new byte[MAX_TOUCHED];

	private static int throttleTicks = 0;
	private static int recheckTicks = 0;

	private HeadlampLightController() {}

	public static void tick(Minecraft mc) {
		if(mc == null || mc.theWorld == null || mc.thePlayer == null || !mc.thePlayer.isEntityAlive()) {
			clear();
			return;
		}
		World world = mc.theWorld;
		EntityPlayer player = mc.thePlayer;
		if(!ItemMinerHeadlampMod.hasEquipped(player)) {
			clear();
			return;
		}

		// 1.7.10 客户端 player.posY 本身已在眼部高度（yOffset=1.62），直接用 boundingBox.minY 得出真实脚底 Y
		int cx = MathHelper.floor_double(player.posX);
		double feetY = (player.boundingBox != null) ? player.boundingBox.minY : (player.posY - player.yOffset);
		double headY = feetY + (player.isSneaking() ? 1.22D : 1.52D);
		int cy = MathHelper.clamp_int(MathHelper.floor_double(headY), 1, 254);
		int cz = MathHelper.floor_double(player.posZ);

		if(world.blockExists(cx, cy, cz)) {
			Block headBlock = world.getBlock(cx, cy, cz);
			if(headBlock != null && headBlock.isOpaqueCube()) {
				int chestY = MathHelper.clamp_int(MathHelper.floor_double(feetY + 0.80D), 1, 254);
				if(world.blockExists(cx, chestY, cz)) {
					Block chestBlock = world.getBlock(cx, chestY, cz);
					if(chestBlock == null || !chestBlock.isOpaqueCube()) {
						cy = chestY;
					}
				}
			}
		}

		boolean worldChanged = (activeWorld != world);
		boolean posChanged = worldChanged || cx != lastCenterX || cy != lastCenterY || cz != lastCenterZ;
		boolean needsRefresh = posChanged;

		if(!needsRefresh) {
			if(throttleTicks > 0) throttleTicks--;
			// 站立挖矿时每 0.5 秒检查一次中心格是否被原版挖方块的局部光照重算冲掉
			if(++recheckTicks >= RECHECK_INTERVAL_TICKS) {
				recheckTicks = 0;
				if(world.blockExists(cx, cy, cz)) {
					Block centerBlk = world.getBlock(cx, cy, cz);
					if(centerBlk == null || !centerBlk.isOpaqueCube()) {
						Chunk c = world.getChunkFromChunkCoords(cx >> 4, cz >> 4);
						if(c != null && !c.isEmpty()
								&& c.getSavedLightValue(EnumSkyBlock.Block, cx & 15, cy, cz & 15) < (COST_TO_LIGHT[0] & 0xFF)) {
							needsRefresh = true;
						}
					}
				}
			}
		}

		if(!needsRefresh) return;

		// 连续奔跑/游泳时节流到每 3 tick（约 6.6 次/秒），首次起步或切世界立即响应
		if(!worldChanged && prevCount > 0 && throttleTicks > 0) {
			throttleTicks--;
			return;
		}
		throttleTicks = MOVE_THROTTLE_TICKS;
		recheckTicks = 0;

		if(worldChanged) {
			restoreAllPrevious();
		}
		updateLocalLightDelta(world, cx, cy, cz);
	}

	public static void clear() {
		restoreAllPrevious();
		activeWorld = null;
		lastCenterX = Integer.MIN_VALUE;
		lastCenterY = Integer.MIN_VALUE;
		lastCenterZ = Integer.MIN_VALUE;
		throttleTicks = 0;
		recheckTicks = 0;
		clearChunkCache();
	}

	private static void prepareChunkCache(World world, int centerX, int centerZ) {
		int ccx = centerX >> 4;
		int ccz = centerZ >> 4;
		chunkCacheBaseX = ccx - 1;
		chunkCacheBaseZ = ccz - 1;
		for(int dz = 0; dz < 3; dz++) {
			for(int dx = 0; dx < 3; dx++) {
				int gx = chunkCacheBaseX + dx;
				int gz = chunkCacheBaseZ + dz;
				Chunk c = world.getChunkProvider().chunkExists(gx, gz)
						? world.getChunkFromChunkCoords(gx, gz) : null;
				CHUNK_CACHE[dz * 3 + dx] = (c != null && !c.isEmpty()) ? c : null;
			}
		}
	}

	private static void clearChunkCache() {
		for(int i = 0; i < 9; i++) CHUNK_CACHE[i] = null;
		chunkCacheBaseX = Integer.MIN_VALUE;
		chunkCacheBaseZ = Integer.MIN_VALUE;
	}

	private static Chunk getCachedChunk(World world, int x, int z) {
		int cx = x >> 4;
		int cz = z >> 4;
		int rx = cx - chunkCacheBaseX;
		int rz = cz - chunkCacheBaseZ;
		if(rx >= 0 && rx < 3 && rz >= 0 && rz < 3) {
			return CHUNK_CACHE[rz * 3 + rx];
		}
		if(!world.getChunkProvider().chunkExists(cx, cz)) return null;
		Chunk c = world.getChunkFromChunkCoords(cx, cz);
		return (c != null && !c.isEmpty()) ? c : null;
	}

	private static void restoreAllPrevious() {
		if(activeWorld == null || prevCount <= 0) {
			prevCount = 0;
			return;
		}
		World w = activeWorld;
		if(lastCenterX != Integer.MIN_VALUE) {
			prepareChunkCache(w, lastCenterX, lastCenterZ);
		}
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		boolean dirty = false;

		for(int i = 0; i < prevCount; i++) {
			int x = prevX[i];
			int y = prevY[i];
			int z = prevZ[i];
			Chunk c = getCachedChunk(w, x, z);
			if(c == null) continue;
			int lx = x & 15;
			int lz = z & 15;
			int cur = c.getSavedLightValue(EnumSkyBlock.Block, lx, y, lz);
			if(cur == (prevWritten[i] & 0xFF)) {
				c.setLightValue(EnumSkyBlock.Block, lx, y, lz, prevOrig[i] & 0xFF);
				if(x < minX) minX = x;
				if(x > maxX) maxX = x;
				if(y < minY) minY = y;
				if(y > maxY) maxY = y;
				if(z < minZ) minZ = z;
				if(z > maxZ) maxZ = z;
				dirty = true;
			}
		}
		prevCount = 0;
		clearChunkCache();

		if(dirty) {
			w.markBlockRangeForRenderUpdate(minX - 1, Math.max(0, minY - 1), minZ - 1,
					maxX + 1, Math.min(255, maxY + 1), maxZ + 1);
		}
	}

	private static void updateLocalLightDelta(World world, int cx, int cy, int cz) {
		prepareChunkCache(world, cx, cz);
		Chunk centerChunk = getCachedChunk(world, cx, cz);
		if(centerChunk == null) {
			clearChunkCache();
			return;
		}

		activeWorld = world;
		lastCenterX = cx;
		lastCenterY = cy;
		lastCenterZ = cz;

		for(int b = 0; b < BUCKET_COUNT; b++) {
			BUCKET_HEAD[b] = -1;
		}

		int nodeCount = 0;
		int uniqueCount = 0;

		int originGrid = (MAX_RADIUS * GRID_DIM + MAX_RADIUS) * GRID_DIM + MAX_RADIUS;
		VIS_STATE[originGrid] = 1; // cost 0 -> stored as 1
		UNIQUE_GRID[uniqueCount++] = (short) originGrid;
		NODE_GRID[nodeCount] = (short) originGrid;
		NODE_COST[nodeCount] = 0;
		NODE_NEXT[nodeCount] = -1;
		BUCKET_HEAD[0] = nodeCount++;

		try {
			for(int c = 0; c <= MAX_COST; c++) {
				int idx = BUCKET_HEAD[c];
				while(idx != -1) {
					int gIdx = NODE_GRID[idx] & 0xFFFF;
					int cost = NODE_COST[idx] & 0xFF;
					idx = NODE_NEXT[idx];

					int best = (VIS_STATE[gIdx] & 0x7F) - 1;
					if(cost > best) continue;

					int dx = gIdx % GRID_DIM;
					int rem = gIdx / GRID_DIM;
					int dz = rem % GRID_DIM;
					int dy = rem / GRID_DIM;
					int x = cx + dx - MAX_RADIUS;
					int y = cy + dy - MAX_RADIUS;
					int z = cz + dz - MAX_RADIUS;

					for(int d = 0; d < 6; d++) {
						int ndx = dx + DIRS[d][0];
						int ndy = dy + DIRS[d][1];
						int ndz = dz + DIRS[d][2];
						if(ndx < 0 || ndx >= GRID_DIM || ndy < 0 || ndy >= GRID_DIM || ndz < 0 || ndz >= GRID_DIM) continue;
						int ny = y + DIRS[d][1];
						if(ny < 1 || ny > 254) continue;
						int nx = x + DIRS[d][0];
						int nz = z + DIRS[d][2];

						Chunk nc = getCachedChunk(world, nx, nz);
						if(nc == null) continue;

						Block nb = nc.getBlock(nx & 15, ny, nz & 15);
						int stepCost = 2;
						if(nb != null) {
							if(nb.isOpaqueCube()) continue;
							int op = nb.getLightOpacity(world, nx, ny, nz);
							if(op >= 15) continue;
							if(nb.getMaterial() != null && nb.getMaterial().isLiquid()) {
								stepCost = 3;
							} else if(op > 1) {
								stepCost = Math.min(4, op + 1);
							}
						}

						int newCost = cost + stepCost;
						if(newCost > MAX_COST) continue;

						int nGrid = (ndy * GRID_DIM + ndz) * GRID_DIM + ndx;
						int oldStored = VIS_STATE[nGrid] & 0x7F;
						if(oldStored != 0 && newCost >= oldStored - 1) continue;

						if(oldStored == 0) {
							if(uniqueCount >= MAX_TOUCHED) continue;
							UNIQUE_GRID[uniqueCount++] = (short) nGrid;
						}
						if(nodeCount >= MAX_NODES) continue;

						VIS_STATE[nGrid] = (byte) (newCost + 1);
						NODE_GRID[nodeCount] = (short) nGrid;
						NODE_COST[nodeCount] = (byte) newCost;
						NODE_NEXT[nodeCount] = BUCKET_HEAD[newCost];
						BUCKET_HEAD[newCost] = nodeCount++;
					}
				}
			}

			// 差量合并：只对亮度实际变化的格子写入 Chunk NibbleArray，并记录单次最小脏区包围盒
			nextCount = 0;
			int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
			int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
			boolean dirty = false;

			// 1) 遍历旧记录：不再照亮的恢复原值；仍在范围内的保留真实 orig 并平滑更新到新亮度
			for(int i = 0; i < prevCount; i++) {
				int x = prevX[i];
				int y = prevY[i];
				int z = prevZ[i];
				int oldOrig = prevOrig[i] & 0xFF;
				int oldWritten = prevWritten[i] & 0xFF;

				Chunk c = getCachedChunk(world, x, z);
				if(c == null) continue;
				int lx = x & 15;
				int lz = z & 15;
				int cur = c.getSavedLightValue(EnumSkyBlock.Block, lx, y, lz);

				int rdx = x - cx + MAX_RADIUS;
				int rdy = y - cy + MAX_RADIUS;
				int rdz = z - cz + MAX_RADIUS;
				int newLvl = 0;
				int gIdx = -1;
				if(rdx >= 0 && rdx < GRID_DIM && rdy >= 0 && rdy < GRID_DIM && rdz >= 0 && rdz < GRID_DIM) {
					gIdx = (rdy * GRID_DIM + rdz) * GRID_DIM + rdx;
					int stored = VIS_STATE[gIdx] & 0x7F;
					if(stored != 0) {
						newLvl = COST_TO_LIGHT[stored - 1] & 0xFF;
						VIS_STATE[gIdx] = (byte) (stored | 0x80); // 标记为已在旧记录阶段处理
					}
				}

				if(newLvl == 0) {
					if(cur == oldWritten) {
						c.setLightValue(EnumSkyBlock.Block, lx, y, lz, oldOrig);
						if(x < minX) minX = x;
						if(x > maxX) maxX = x;
						if(y < minY) minY = y;
						if(y > maxY) maxY = y;
						if(z < minZ) minZ = z;
						if(z > maxZ) maxZ = z;
						dirty = true;
					}
				} else {
					int trueOrig = (cur == oldWritten) ? oldOrig : cur;
					if(newLvl > trueOrig) {
						if(nextCount < MAX_TOUCHED) {
							nextX[nextCount] = x;
							nextY[nextCount] = y;
							nextZ[nextCount] = z;
							nextOrig[nextCount] = (byte) trueOrig;
							nextWritten[nextCount] = (byte) newLvl;
							nextCount++;
						}
						if(newLvl != cur) {
							c.setLightValue(EnumSkyBlock.Block, lx, y, lz, newLvl);
							if(x < minX) minX = x;
							if(x > maxX) maxX = x;
							if(y < minY) minY = y;
							if(y > maxY) maxY = y;
							if(z < minZ) minZ = z;
							if(z > maxZ) maxZ = z;
							dirty = true;
						}
					} else if(cur == oldWritten && oldOrig != cur) {
						c.setLightValue(EnumSkyBlock.Block, lx, y, lz, oldOrig);
						if(x < minX) minX = x;
						if(x > maxX) maxX = x;
						if(y < minY) minY = y;
						if(y > maxY) maxY = y;
						if(z < minZ) minZ = z;
						if(z > maxZ) maxZ = z;
						dirty = true;
					}
				}
			}

			// 2) 遍历新进入范围的格子
			for(int i = 0; i < uniqueCount; i++) {
				int gIdx = UNIQUE_GRID[i] & 0xFFFF;
				int raw = VIS_STATE[gIdx] & 0xFF;
				if((raw & 0x80) != 0) continue; // 已在上面旧记录差量阶段处理
				int stored = raw & 0x7F;
				if(stored == 0) continue;
				int newLvl = COST_TO_LIGHT[stored - 1] & 0xFF;

				int dx = gIdx % GRID_DIM;
				int rem = gIdx / GRID_DIM;
				int dz = rem % GRID_DIM;
				int dy = rem / GRID_DIM;
				int x = cx + dx - MAX_RADIUS;
				int y = cy + dy - MAX_RADIUS;
				int z = cz + dz - MAX_RADIUS;

				Chunk c = getCachedChunk(world, x, z);
				if(c == null) continue;
				int lx = x & 15;
				int lz = z & 15;
				int orig = c.getSavedLightValue(EnumSkyBlock.Block, lx, y, lz);
				if(newLvl > orig && nextCount < MAX_TOUCHED) {
					nextX[nextCount] = x;
					nextY[nextCount] = y;
					nextZ[nextCount] = z;
					nextOrig[nextCount] = (byte) orig;
					nextWritten[nextCount] = (byte) newLvl;
					nextCount++;

					c.setLightValue(EnumSkyBlock.Block, lx, y, lz, newLvl);
					if(x < minX) minX = x;
					if(x > maxX) maxX = x;
					if(y < minY) minY = y;
					if(y > maxY) maxY = y;
					if(z < minZ) minZ = z;
					if(z > maxZ) maxZ = z;
					dirty = true;
				}
			}

			// 交换双缓冲数组
			int[] tmpI;
			byte[] tmpB;
			tmpI = prevX; prevX = nextX; nextX = tmpI;
			tmpI = prevY; prevY = nextY; nextY = tmpI;
			tmpI = prevZ; prevZ = nextZ; nextZ = tmpI;
			tmpB = prevOrig; prevOrig = nextOrig; nextOrig = tmpB;
			tmpB = prevWritten; prevWritten = nextWritten; nextWritten = tmpB;
			prevCount = nextCount;
			nextCount = 0;

			if(dirty) {
				world.markBlockRangeForRenderUpdate(minX - 1, Math.max(0, minY - 1), minZ - 1,
						maxX + 1, Math.min(255, maxY + 1), maxZ + 1);
			}
		} finally {
			for(int i = 0; i < uniqueCount; i++) {
				VIS_STATE[UNIQUE_GRID[i] & 0xFFFF] = 0;
			}
			clearChunkCache();
		}
	}
}
