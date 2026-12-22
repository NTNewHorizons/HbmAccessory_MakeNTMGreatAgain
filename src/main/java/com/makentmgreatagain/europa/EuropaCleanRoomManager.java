package com.makentmgreatagain.europa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.generic.BlockDoorGeneric;
import com.hbm.blocks.generic.BlockGrate;
import com.hbm.blocks.generic.BlockNTMGlassCT;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.tileentity.TileEntityDoorGeneric;
import com.makentmgreatagain.blocks.BlockAlexandriteGlassPane;
import com.makentmgreatagain.blocks.BlockAlexandritePhaseBrick;
import com.makentmgreatagain.blocks.BlockErbiumGlass;
import com.makentmgreatagain.hook.EuropaPollutionHook;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockGlass;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 「欧罗巴失联」严密气密洁净室空间管理器与 6 向有限泛洪检测器。
 *
 * <p>严格气密原则（无空气幕捷径）：</p>
 * <ul>
 *   <li>完整实心方块、玻璃（含铒玻璃/硼玻璃/铅玻璃/原版玻璃）视为气密屏障；</li>
 *   <li>HBM 电动气密门 ({@link BlockDoorGeneric}) 与原版门/活板门仅在<strong>完全关闭</strong>时气密，打开即放行气体；</li>
 *   <li>钢格栅、栅栏、楼梯、床、农作物、灯具、标牌等非完整方块视为室内透气空间；</li>
 *   <li>单台洗涤机以自身 2×3×2 碰撞体积为中心，向前后左右上下各扩展 <b>48 格</b>（最大 98×99×98，{@link #MAX_SEALED_VOLUME} 格），超出范围或触及世界顶底即判为气密泄漏。</li>
 * </ul>
 */
public final class EuropaCleanRoomManager {

	/** 单台正压空气洗涤机 6 向泛洪的最大搜索边界半径（48 格）。 */
	public static final int RANGE_RADIUS = 48;
	/** 单舱室任意单轴允许的最大跨度（48 格，超限即判为空间过大，强制用隔墙与气闸门分舱）。 */
	public static final int MAX_ROOM_SPAN = 48;
	private static final int MAX_GRID_XZ = 2 + RANGE_RADIUS * 2; // 98
	private static final int MAX_GRID_Y  = 3 + RANGE_RADIUS * 2; // 99
	/** 单台正压空气洗涤机可稳定维持的最大密闭洁净体积（48×48×48 = 110,592 格）。 */
	public static final int MAX_SEALED_VOLUME = MAX_ROOM_SPAN * MAX_ROOM_SPAN * MAX_ROOM_SPAN;

	private static final int GRID_SIZE = MAX_GRID_XZ * MAX_GRID_Y * MAX_GRID_XZ;

	private static final int[][] DIRS = new int[][] {
		{ 1, 0, 0 }, { -1, 0, 0 },
		{ 0, 1, 0 }, { 0, -1, 0 },
		{ 0, 0, 1 }, { 0, 0, -1 }
	};

	/** 紧凑位图化的密闭三维体素集合：满 48×48×48 仅占 ~13.8 KB，O(1) 无装箱查询。 */
	public static final class CleanCellVolume {
		public static final CleanCellVolume EMPTY = new CleanCellVolume(0, 0, 0, 0, 0, 0, new long[0], 0);

		final int minX, minY, minZ;
		final int sizeX, sizeY, sizeZ;
		final long[] bits;
		final int count;

		CleanCellVolume(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, long[] bits, int count) {
			this.minX = minX;
			this.minY = minY;
			this.minZ = minZ;
			this.sizeX = sizeX;
			this.sizeY = sizeY;
			this.sizeZ = sizeZ;
			this.bits = bits;
			this.count = count;
		}

		public int size() {
			return count;
		}

		public boolean isEmpty() {
			return count <= 0;
		}

		public boolean contains(int x, int y, int z) {
			int dx = x - minX;
			if(dx < 0 || dx >= sizeX) return false;
			int dy = y - minY;
			if(dy < 0 || dy >= sizeY) return false;
			int dz = z - minZ;
			if(dz < 0 || dz >= sizeZ) return false;
			int idx = (dy * sizeZ + dz) * sizeX + dx;
			return (bits[idx >>> 6] & (1L << (idx & 63))) != 0L;
		}

		public boolean overlaps(CleanCellVolume other) {
			if(other == null || this.isEmpty() || other.isEmpty()) return false;
			int x0 = Math.max(this.minX, other.minX);
			int x1 = Math.min(this.minX + this.sizeX - 1, other.minX + other.sizeX - 1);
			if(x0 > x1) return false;
			int y0 = Math.max(this.minY, other.minY);
			int y1 = Math.min(this.minY + this.sizeY - 1, other.minY + other.sizeY - 1);
			if(y0 > y1) return false;
			int z0 = Math.max(this.minZ, other.minZ);
			int z1 = Math.min(this.minZ + this.sizeZ - 1, other.minZ + other.sizeZ - 1);
			if(z0 > z1) return false;
			for(int y = y0; y <= y1; y++) {
				for(int z = z0; z <= z1; z++) {
					for(int x = x0; x <= x1; x++) {
						if(this.contains(x, y, z) && other.contains(x, y, z)) return true;
					}
				}
			}
			return false;
		}
	}

	/** 复用无装箱 BFS 缓冲区（按线程隔离，仅清理本次触碰的位图槽，避免大范围扫描产生 GC 抖动）。 */
	private static final class BfsScratch {
		final long[] visitedBits = new long[(GRID_SIZE + 63) >>> 6];
		final int[] queue = new int[MAX_SEALED_VOLUME + 64];
		final int[] parent = new int[MAX_SEALED_VOLUME + 64];
		final short[] colTopBarrierY = new short[MAX_GRID_XZ * MAX_GRID_XZ];
		final int[] touchedCols = new int[MAX_GRID_XZ * MAX_GRID_XZ];

		BfsScratch() {
			java.util.Arrays.fill(colTopBarrierY, Short.MIN_VALUE);
		}
	}

	private static final ThreadLocal<BfsScratch> SCRATCH = new ThreadLocal<BfsScratch>() {
		@Override
		protected BfsScratch initialValue() {
			return new BfsScratch();
		}
	};

	/** 单个洁净室的动态气池记录（cells = 室内气密格集合，atmosphere = 房间级 O(1) 混匀人造大气气池）。 */
	private static final class CleanZone {
		final long coreKey;
		final CleanCellVolume cells;
		EuropaRoomAtmosphere atmosphere;

		CleanZone(long coreKey, CleanCellVolume cells, EuropaRoomAtmosphere atmosphere) {
			this.coreKey = coreKey;
			this.cells = cells;
			this.atmosphere = atmosphere;
		}
	}

	/** 无洗涤机但仍保持严密气密的残留洁净室（拆掉洗涤机、关气闸门分舱或重进存档后继续保留气池，仅在破口时按 5%-15%/s 缓慢泄压）。 */
	private static final class ResidualZone {
		final long key;
		final int seedX, seedY, seedZ;
		CleanCellVolume cells;
		EuropaRoomAtmosphere atmosphere;
		boolean sealed;
		boolean needsInitialScan;
		int tickParity;

		ResidualZone(long key, int seedX, int seedY, int seedZ, CleanCellVolume cells, EuropaRoomAtmosphere atmosphere, boolean needsInitialScan) {
			this.key = key;
			this.seedX = seedX;
			this.seedY = seedY;
			this.seedZ = seedZ;
			this.cells = cells != null ? cells : CleanCellVolume.EMPTY;
			this.atmosphere = atmosphere != null ? atmosphere : new EuropaRoomAtmosphere(Math.max(1, this.cells.size()), 0.0F);
			this.sealed = true;
			this.needsInitialScan = needsInitialScan;
			this.tickParity = 0;
		}
	}

	/** 持久化残留气密洁净室列表（含房间级气池 NBT），避免退出重进存档后已拆洗涤机的密闭舱室重置。 */
	public static final class ResidualZonesSavedData extends WorldSavedData {
		private static final String DATA_NAME = "mnga_europa_sealed_rooms";
		static final class SavedEntry {
			final int x, y, z, hazeMilli;
			final NBTTagCompound gasPoolNbt;
			SavedEntry(int x, int y, int z, int hazeMilli, NBTTagCompound gasPoolNbt) {
				this.x = x; this.y = y; this.z = z;
				this.hazeMilli = hazeMilli;
				this.gasPoolNbt = gasPoolNbt;
			}
		}
		final List<SavedEntry> entries = new ArrayList<SavedEntry>();

		public ResidualZonesSavedData(String name) {
			super(name);
		}

		@Override
		public void readFromNBT(NBTTagCompound nbt) {
			entries.clear();
			NBTTagList list = nbt.getTagList("rooms", Constants.NBT.TAG_COMPOUND);
			for(int i = 0; i < list.tagCount(); i++) {
				NBTTagCompound tag = list.getCompoundTagAt(i);
				NBTTagCompound gasNbt = tag.hasKey("gas", Constants.NBT.TAG_COMPOUND) ? tag.getCompoundTag("gas") : null;
				entries.add(new SavedEntry(
						tag.getInteger("x"),
						tag.getInteger("y"),
						tag.getInteger("z"),
						tag.getInteger("haze"),
						gasNbt));
			}
		}

		@Override
		public void writeToNBT(NBTTagCompound nbt) {
			NBTTagList list = new NBTTagList();
			for(SavedEntry e : entries) {
				NBTTagCompound tag = new NBTTagCompound();
				tag.setInteger("x", e.x);
				tag.setInteger("y", e.y);
				tag.setInteger("z", e.z);
				tag.setInteger("haze", e.hazeMilli);
				if(e.gasPoolNbt != null) {
					tag.setTag("gas", e.gasPoolNbt);
				}
				list.appendTag(tag);
			}
			nbt.setTag("rooms", list);
		}
	}

	/** dimId -> (packedScrubberCorePos -> CleanZone) */
	private static final Map<Integer, Map<Long, CleanZone>> CLEAN_ZONES = new HashMap<Integer, Map<Long, CleanZone>>();
	/** dimId -> (packedSeedPos -> ResidualZone) */
	private static final Map<Integer, Map<Long, ResidualZone>> RESIDUAL_ZONES = new HashMap<Integer, Map<Long, ResidualZone>>();

	private EuropaCleanRoomManager() {}

	public static final class SealResult {
		public static final int FAIL_NONE = 0;
		public static final int FAIL_LEAK = 1;
		public static final int FAIL_OVERSIZED = 2;
		public static final int FAIL_UNLOADED = 3;

		public final boolean sealed;
		public final int failReason;
		public final CleanCellVolume cells;
		public final int leakX;
		public final int leakY;
		public final int leakZ;
		/** 未密闭时的具体漏气方块坐标集合 [x0, y0, z0, x1, y1, z1, ...]（最多 24 个相连缺口方块）。 */
		public final int[] leakBlocks;

		public SealResult(boolean sealed, CleanCellVolume cells, int leakX, int leakY, int leakZ) {
			this(sealed, sealed ? FAIL_NONE : FAIL_LEAK, cells, leakX, leakY, leakZ,
					sealed ? new int[0] : new int[] { leakX, leakY, leakZ });
		}

		public SealResult(boolean sealed, CleanCellVolume cells, int leakX, int leakY, int leakZ, int[] leakBlocks) {
			this(sealed, sealed ? FAIL_NONE : FAIL_LEAK, cells, leakX, leakY, leakZ, leakBlocks);
		}

		public SealResult(boolean sealed, int failReason, CleanCellVolume cells, int leakX, int leakY, int leakZ, int[] leakBlocks) {
			this.sealed = sealed;
			this.failReason = sealed ? FAIL_NONE : failReason;
			this.cells = cells != null ? cells : CleanCellVolume.EMPTY;
			this.leakX = leakX;
			this.leakY = leakY;
			this.leakZ = leakZ;
			if(sealed || this.failReason == FAIL_UNLOADED) {
				this.leakBlocks = new int[0];
			} else if(leakBlocks != null && leakBlocks.length >= 3) {
				this.leakBlocks = leakBlocks;
			} else {
				this.leakBlocks = new int[] { leakX, leakY, leakZ };
			}
		}

		public boolean isOversized() {
			return !sealed && failReason == FAIL_OVERSIZED;
		}

		public boolean isUnloaded() {
			return !sealed && failReason == FAIL_UNLOADED;
		}

		public int getBreachBlockCount() {
			if(sealed || failReason == FAIL_UNLOADED) return 0;
			return Math.max(1, leakBlocks.length / 3);
		}
	}

	/** 将三维整数坐标无碰撞打包为 long (X/Z ±33,554,431, Y 0..4095)。 */
	public static long packPos(int x, int y, int z) {
		long lx = ((long) x) & 0x3FFFFFFL;
		long lz = ((long) z) & 0x3FFFFFFL;
		long ly = ((long) y) & 0xFFFL;
		return (lx << 38) | (lz << 12) | ly;
	}

	public static int unpackX(long packed) {
		return (int) (packed >> 38);
	}

	public static int unpackZ(long packed) {
		return (int) ((packed << 26) >> 38);
	}

	public static int unpackY(long packed) {
		return (int) (packed & 0xFFFL);
	}

	/** 注册或刷新某台正压空气洗涤机所维持的密封空腔及房间气池；同一未超限舱室内的多台洗涤机自动共享同一个权威气池实例。 */
	public static EuropaRoomAtmosphere registerCleanRoom(World world, int coreX, int coreY, int coreZ,
			CleanCellVolume cells, EuropaRoomAtmosphere atmosphere) {
		if(world == null || world.isRemote || world.provider == null) return atmosphere;
		int dim = world.provider.dimensionId;
		long key = packPos(coreX, coreY, coreZ);
		synchronized(CLEAN_ZONES) {
			Map<Long, CleanZone> dimMap = CLEAN_ZONES.get(dim);
			if(cells == null || cells.isEmpty()) {
				if(dimMap != null) dimMap.remove(key);
				return atmosphere;
			}
			if(dimMap == null) {
				dimMap = new HashMap<Long, CleanZone>();
				CLEAN_ZONES.put(dim, dimMap);
			}
			EuropaRoomAtmosphere canonical = atmosphere;
			// 若同一密封舱室内已有其他洗涤机在运转，共享并物理合并为同一个权威房间气池
			for(CleanZone existing : dimMap.values()) {
				if(existing.coreKey != key && existing.cells.overlaps(cells) && existing.atmosphere != null) {
					if(canonical == null) {
						canonical = existing.atmosphere;
					} else if(existing.atmosphere != canonical) {
						canonical.absorbFrom(existing.atmosphere);
						existing.atmosphere = canonical;
					}
				}
			}
			if(canonical == null) {
				return null;
			}
			dimMap.put(key, new CleanZone(key, cells, canonical));
			return canonical;
		}
	}

	/** 兼容旧版雾霾单值接口。 */
	public static void registerCleanRoom(World world, int coreX, int coreY, int coreZ, CleanCellVolume cells, float hazeLevel) {
		if(cells == null || cells.isEmpty()) {
			unregisterCleanRoom(world, coreX, coreY, coreZ);
			return;
		}
		EuropaRoomAtmosphere atm = new EuropaRoomAtmosphere(cells.size(), hazeLevel);
		atm.setStatus(EuropaRoomAtmosphere.STATUS_SEALED, 0);
		registerCleanRoom(world, coreX, coreY, coreZ, cells, atm);
	}

	/** 刷新已注册洗涤机关联的气池引用（避免每 tick 重建 CleanZone；若已被其他洗涤机合并则返回最新权威实例）。 */
	public static EuropaRoomAtmosphere updateRoomAtmosphere(World world, int coreX, int coreY, int coreZ,
			CleanCellVolume fallbackCells, EuropaRoomAtmosphere atmosphere) {
		if(world == null || world.isRemote || world.provider == null || atmosphere == null) return atmosphere;
		int dim = world.provider.dimensionId;
		long key = packPos(coreX, coreY, coreZ);
		synchronized(CLEAN_ZONES) {
			Map<Long, CleanZone> dimMap = CLEAN_ZONES.get(dim);
			CleanZone zone = dimMap != null ? dimMap.get(key) : null;
			if(zone != null) {
				if(zone.atmosphere != null && zone.atmosphere != atmosphere) {
					return zone.atmosphere;
				}
				zone.atmosphere = atmosphere;
				return atmosphere;
			} else if(fallbackCells != null && !fallbackCells.isEmpty()) {
				if(dimMap == null) {
					dimMap = new HashMap<Long, CleanZone>();
					CLEAN_ZONES.put(dim, dimMap);
				}
				dimMap.put(key, new CleanZone(key, fallbackCells, atmosphere));
			}
		}
		return atmosphere;
	}

	/** 注销某台洗涤机（拆毁、卸载或泄压彻底耗尽并充满室外酸雾时调用）。 */
	public static void unregisterCleanRoom(World world, int coreX, int coreY, int coreZ) {
		if(world == null || world.isRemote || world.provider == null) return;
		int dim = world.provider.dimensionId;
		long key = packPos(coreX, coreY, coreZ);
		synchronized(CLEAN_ZONES) {
			Map<Long, CleanZone> dimMap = CLEAN_ZONES.get(dim);
			if(dimMap != null) dimMap.remove(key);
		}
	}

	/** 世界卸载时清理缓存，避免跨存档残留。 */
	public static void clearDimension(World world) {
		if(world == null || world.provider == null) return;
		int dim = world.provider.dimensionId;
		synchronized(CLEAN_ZONES) {
			CLEAN_ZONES.remove(dim);
			RESIDUAL_ZONES.remove(dim);
		}
		EuropaSpaceCompat.clearResidualAtmospheres(dim);
	}

	/** 将已净化的严密室内空间（含其精确气池）转交为无洗涤机残留洁净室。 */
	public static void preserveSealedZone(World world, int seedX, int seedY, int seedZ,
			CleanCellVolume cells, EuropaRoomAtmosphere atmosphere) {
		if(world == null || world.isRemote || world.provider == null) return;
		if(cells == null || cells.isEmpty() || atmosphere == null) return;
		if(atmosphere.getEffectiveHaze() >= 0.95F && !atmosphere.hasSignificantNonRawGases()) return;
		int dim = world.provider.dimensionId;
		long key = packPos(seedX, seedY, seedZ);
		EuropaRoomAtmosphere copy = atmosphere.copyScaledToVolume(cells.size());
		copy.setStatus(EuropaRoomAtmosphere.STATUS_SEALED, 0);

		synchronized(CLEAN_ZONES) {
			Map<Long, ResidualZone> dimMap = RESIDUAL_ZONES.get(dim);
			if(dimMap == null) {
				dimMap = new HashMap<Long, ResidualZone>();
				RESIDUAL_ZONES.put(dim, dimMap);
			}
			dimMap.put(key, new ResidualZone(key, seedX, seedY, seedZ, cells, copy, false));
		}
		if(copy.isCompliantCleanRoom()) {
			EuropaSpaceCompat.registerResidualAtmosphere(world, key, seedX, seedY, seedZ);
		}
		saveResidualZones(world);
	}

	/** 兼容旧版雾霾单值重载（供开局基地生成器等调用）。 */
	public static void preserveSealedZone(World world, int seedX, int seedY, int seedZ, CleanCellVolume cells, float hazeLevel) {
		if(cells == null || cells.isEmpty()) return;
		EuropaRoomAtmosphere atm = new EuropaRoomAtmosphere(cells.size(), hazeLevel);
		atm.setStatus(EuropaRoomAtmosphere.STATUS_SEALED, 0);
		preserveSealedZone(world, seedX, seedY, seedZ, cells, atm);
	}

	/**
	 * 当玩家关闭室内隔断门/气闸内门导致原本连通的洁净空间被切分缩小（{@code oldCells -> newCells}）时，
	 * 检查脱离出来的子空间是否依然严格密封：若依然密封，则按体积等比继承原气池并转交为独立残留舱室。
	 */
	public static void preservePartitionedSubRooms(World world, CleanCellVolume oldCells, CleanCellVolume newCells,
			EuropaRoomAtmosphere sourceAtmosphere) {
		if(world == null || world.isRemote || world.provider == null) return;
		if(oldCells == null || oldCells.isEmpty() || newCells == null || sourceAtmosphere == null) return;
		if(sourceAtmosphere.getEffectiveHaze() >= 0.95F && !sourceAtmosphere.hasSignificantNonRawGases()) return;
		if(newCells.size() >= oldCells.size()) return;

		float sourceHaze = sourceAtmosphere.getEffectiveHaze();
		List<CleanCellVolume> handled = null;
		int maxSubRooms = 4;
		int preserved = 0;

		for(int dy = 0; dy < oldCells.sizeY && preserved < maxSubRooms; dy++) {
			int sy = oldCells.minY + dy;
			for(int dz = 0; dz < oldCells.sizeZ && preserved < maxSubRooms; dz++) {
				int sz = oldCells.minZ + dz;
				for(int dx = 0; dx < oldCells.sizeX && preserved < maxSubRooms; dx++) {
					int sx = oldCells.minX + dx;
					if(!oldCells.contains(sx, sy, sz)) continue;
					if(newCells.contains(sx, sy, sz)) continue;
					if(handled != null) {
						boolean seen = false;
						for(int h = 0; h < handled.size(); h++) {
							if(handled.get(h).contains(sx, sy, sz)) {
								seen = true;
								break;
							}
						}
						if(seen) continue;
					}
					if(!world.blockExists(sx, sy, sz)) continue;
					if(isAirtightBarrier(world, sx, sy, sz)) continue;
					if(getAtmosphereHaze(world, sx, sy, sz) <= sourceHaze + 0.05F) continue;

					SealResult sub = evaluateSealedVolumeFromPoint(world, sx, sy, sz);
					if(sub.sealed && sub.cells != null && !sub.cells.isEmpty()) {
						preserveSealedZone(world, sx, sy, sz, sub.cells, sourceAtmosphere);
						if(handled == null) handled = new ArrayList<CleanCellVolume>(4);
						handled.add(sub.cells);
						preserved++;
					} else {
						preserved++;
					}
				}
			}
		}
	}

	/** 当新放置/运行中的洗涤机接管已有残留洁净室时，物理守恒合并其气池（含全部氧气/CO2/烟尘/蒸汽/杂气）并移除重复残留记录。 */
	public static EuropaRoomAtmosphere absorbResidualZonesInCells(World world, CleanCellVolume scrubberCells, EuropaRoomAtmosphere target) {
		if(world == null || world.isRemote || world.provider == null || scrubberCells == null || scrubberCells.isEmpty()) {
			return target;
		}
		int dim = world.provider.dimensionId;
		List<Long> removedKeys = null;
		synchronized(CLEAN_ZONES) {
			Map<Long, ResidualZone> dimMap = RESIDUAL_ZONES.get(dim);
			if(dimMap != null && !dimMap.isEmpty()) {
				Iterator<Map.Entry<Long, ResidualZone>> it = dimMap.entrySet().iterator();
				while(it.hasNext()) {
					Map.Entry<Long, ResidualZone> entry = it.next();
					ResidualZone rz = entry.getValue();
					boolean overlap = scrubberCells.contains(rz.seedX, rz.seedY, rz.seedZ)
							|| scrubberCells.overlaps(rz.cells);
					if(overlap) {
						if(rz.atmosphere != null) {
							if(target == null) {
								target = rz.atmosphere;
							} else if(rz.atmosphere != target) {
								target.absorbFrom(rz.atmosphere);
							}
						}
						if(removedKeys == null) removedKeys = new ArrayList<Long>(2);
						removedKeys.add(entry.getKey());
						it.remove();
					}
				}
			}
		}
		if(removedKeys != null) {
			for(Long k : removedKeys) {
				EuropaSpaceCompat.unregisterResidualAtmosphere(world, k.longValue());
			}
			saveResidualZones(world);
		}
		return target;
	}

	/** 世界加载时恢复已保存的无洗涤机密闭洁净室及其气池。 */
	public static void loadResidualZones(World world) {
		if(world == null || world.isRemote || world.provider == null || world.perWorldStorage == null) return;
		ResidualZonesSavedData data = (ResidualZonesSavedData) world.perWorldStorage.loadData(
				ResidualZonesSavedData.class, ResidualZonesSavedData.DATA_NAME);
		if(data == null || data.entries.isEmpty()) return;

		int dim = world.provider.dimensionId;
		synchronized(CLEAN_ZONES) {
			Map<Long, ResidualZone> dimMap = RESIDUAL_ZONES.get(dim);
			if(dimMap == null) {
				dimMap = new HashMap<Long, ResidualZone>();
				RESIDUAL_ZONES.put(dim, dimMap);
			}
			for(ResidualZonesSavedData.SavedEntry e : data.entries) {
				long key = packPos(e.x, e.y, e.z);
				if(!dimMap.containsKey(key)) {
					float haze = Math.max(0.0F, Math.min(1.0F, e.hazeMilli / 1000.0F));
					EuropaRoomAtmosphere atm = new EuropaRoomAtmosphere(1, haze);
					if(e.gasPoolNbt != null) {
						atm.readFromNBT(e.gasPoolNbt);
					}
					atm.setStatus(EuropaRoomAtmosphere.STATUS_SEALED, 0);
					dimMap.put(key, new ResidualZone(key, e.x, e.y, e.z, CleanCellVolume.EMPTY, atm, true));
				}
			}
		}
	}

	private static void saveResidualZones(World world) {
		if(world == null || world.isRemote || world.provider == null || world.perWorldStorage == null) return;
		ResidualZonesSavedData data = (ResidualZonesSavedData) world.perWorldStorage.loadData(
				ResidualZonesSavedData.class, ResidualZonesSavedData.DATA_NAME);
		if(data == null) {
			data = new ResidualZonesSavedData(ResidualZonesSavedData.DATA_NAME);
			world.perWorldStorage.setData(ResidualZonesSavedData.DATA_NAME, data);
		}
		data.entries.clear();
		int dim = world.provider.dimensionId;
		synchronized(CLEAN_ZONES) {
			Map<Long, ResidualZone> dimMap = RESIDUAL_ZONES.get(dim);
			if(dimMap != null) {
				for(ResidualZone rz : dimMap.values()) {
					if(rz.atmosphere != null && (rz.atmosphere.getEffectiveHaze() < 0.99F || rz.atmosphere.hasSignificantNonRawGases())) {
						data.entries.add(new ResidualZonesSavedData.SavedEntry(
								rz.seedX, rz.seedY, rz.seedZ,
								Math.round(rz.atmosphere.getEffectiveHaze() * 1000.0F),
								rz.atmosphere.writeToNBT()));
					}
				}
			}
		}
		data.markDirty();
	}

	/**
	 * 每 10 tick (0.5 秒) 复检无洗涤机的残留洁净室，每 20 tick (1 秒) 执行一次气池/泄压结算：
	 * <ul>
	 *   <li>房间仍然严格气密：保持气池不变、自然衰减水蒸气，维持航天版可呼吸大气场；</li>
	 *   <li>门被打开或墙体破损：保留气池并转入泄压换气态（按缺口数 5%–15%/s 排空并同步写室外污染，绝不瞬间清空）。</li>
	 * </ul>
	 */
	public static void tickResidualZones(World world) {
		if(world == null || world.isRemote || world.provider == null) return;
		int dim = world.provider.dimensionId;
		List<ResidualZone> snapshot;
		synchronized(CLEAN_ZONES) {
			Map<Long, ResidualZone> dimMap = RESIDUAL_ZONES.get(dim);
			if(dimMap == null || dimMap.isEmpty()) return;
			snapshot = new ArrayList<ResidualZone>(dimMap.values());
		}

		boolean dirty = false;

		for(int i = 0; i < snapshot.size(); i++) {
			ResidualZone rz = snapshot.get(i);
			if(!world.blockExists(rz.seedX, rz.seedY, rz.seedZ)) continue;

			boolean firstScan = rz.needsInitialScan;
			rz.needsInitialScan = false;
			rz.tickParity++;
			boolean settleSecond = (rz.tickParity % 2 == 0);

			CleanCellVolume prevCells = rz.cells;
			SealResult res = evaluateSealedVolumeFromPoint(world, rz.seedX, rz.seedY, rz.seedZ);
			if(res.isUnloaded()) {
				continue;
			}
			rz.sealed = res.sealed;
			if(res.sealed) {
				rz.cells = res.cells;
				if(firstScan && rz.atmosphere.getVolume() <= 1) {
					rz.atmosphere = new EuropaRoomAtmosphere(res.cells.size(), rz.atmosphere.getEffectiveHaze());
				} else {
					rz.atmosphere.adaptVolume(res.cells.size());
				}
				rz.atmosphere.setStatus(EuropaRoomAtmosphere.STATUS_SEALED, 0);
				if(prevCells != null && !prevCells.isEmpty() && res.cells.size() < prevCells.size()) {
					preservePartitionedSubRooms(world, prevCells, res.cells, rz.atmosphere);
				}
				if(settleSecond) {
					rz.atmosphere.tickPassiveSecond();
				}
				if(rz.atmosphere.isCompliantCleanRoom()) {
					EuropaSpaceCompat.registerResidualAtmosphere(world, rz.key, rz.seedX, rz.seedY, rz.seedZ);
				} else {
					EuropaSpaceCompat.unregisterResidualAtmosphere(world, rz.key);
				}
			} else {
				EuropaSpaceCompat.unregisterResidualAtmosphere(world, rz.key);
				int breaches = res.getBreachBlockCount();
				rz.atmosphere.setStatus(EuropaRoomAtmosphere.STATUS_DEPRESSURIZING, breaches);
				if(settleSecond) {
					float[] ventedPoll = rz.atmosphere.tickDepressurizeSecond(breaches);
					emitVentedPollutionOutdoors(world, res.leakX, res.leakY, res.leakZ, ventedPoll);
					dirty = true;
					if(rz.atmosphere.getRawAirRatio() >= 0.99F && !rz.atmosphere.hasSignificantNonRawGases()) {
						synchronized(CLEAN_ZONES) {
							Map<Long, ResidualZone> dimMap = RESIDUAL_ZONES.get(dim);
							if(dimMap != null) dimMap.remove(rz.key);
						}
					}
				}
			}
		}

		if(dirty) {
			saveResidualZones(world);
		}
	}

	/** 将泄压排出的带污染杂气按比例写入欧罗巴维度室外 PollutionHandler（绕过室内分流拦截）。 */
	public static void emitVentedPollutionOutdoors(World world, int x, int y, int z, float[] sootHeavyPoison) {
		if(world == null || world.isRemote || sootHeavyPoison == null || sootHeavyPoison.length < 3) return;
		if(sootHeavyPoison[0] > 0.001F) {
			EuropaPollutionHook.incrementOutdoorPollutionDirect(world, x, y, z,
					com.hbm.handler.pollution.PollutionHandler.PollutionType.SOOT, sootHeavyPoison[0]);
		}
		if(sootHeavyPoison[1] > 0.001F) {
			EuropaPollutionHook.incrementOutdoorPollutionDirect(world, x, y, z,
					com.hbm.handler.pollution.PollutionHandler.PollutionType.HEAVYMETAL, sootHeavyPoison[1]);
		}
		if(sootHeavyPoison[2] > 0.001F) {
			EuropaPollutionHook.incrementOutdoorPollutionDirect(world, x, y, z,
					com.hbm.handler.pollution.PollutionHandler.PollutionType.POISON, sootHeavyPoison[2]);
		}
	}

	/** 从室内单个透气坐标发起 6 向严格气密泛洪（以该点为中心前后左右上下各 48 格），用于无洗涤机密闭室的气密复检。 */
	public static SealResult evaluateSealedVolumeFromPoint(World world, int seedX, int seedY, int seedZ) {
		if(world == null || world.isRemote) {
			return new SealResult(false, CleanCellVolume.EMPTY, seedX, seedY, seedZ);
		}
		if(!isChunkLoaded(world, seedX, seedZ)) {
			return new SealResult(false, SealResult.FAIL_UNLOADED, CleanCellVolume.EMPTY, seedX, seedY, seedZ, null);
		}
		int sx = seedX, sy = seedY, sz = seedZ;
		if(sy <= 1 || sy >= 253 || isAirtightBarrier(world, sx, sy, sz)) {
			boolean found = false;
			boolean unloaded = false;
			for(int[] d : DIRS) {
				int nx = seedX + d[0], ny = seedY + d[1], nz = seedZ + d[2];
				if(!isChunkLoaded(world, nx, nz)) {
					unloaded = true;
					continue;
				}
				if(ny > 1 && ny < 253 && !isAirtightBarrier(world, nx, ny, nz)) {
					sx = nx; sy = ny; sz = nz;
					found = true;
					break;
				}
			}
			if(!found) {
				if(unloaded) {
					return new SealResult(false, SealResult.FAIL_UNLOADED, CleanCellVolume.EMPTY, seedX, seedY, seedZ, null);
				}
				return new SealResult(false, CleanCellVolume.EMPTY, seedX, seedY, seedZ);
			}
		}
		return runFastBfs(world, sx, sy, sz, new int[][] { { sx, sy, sz } },
				seedX, seedY, seedZ, seedX, seedY, seedZ, false);
	}

	/** O(1) 获取给定坐标所属洁净室（含泄压中房间）的混匀气池对象；位于室外或超限未建压空间时返回 {@code null}。 */
	public static EuropaRoomAtmosphere getRoomAtmosphereAt(World world, int x, int y, int z) {
		if(world == null || world.provider == null) return null;
		int dim = world.provider.dimensionId;
		EuropaRoomAtmosphere best = findRoomAtmosphereDirect(dim, x, y, z);
		if(best != null) return best;

		// 玩家穿行正压风幕气流格时，无痕继承相邻洁净室气池，避免穿过通道瞬间闪现室外酸雾或误报缺氧
		if(y >= 0 && y <= 254 && world.blockExists(x, y, z)) {
			Block b0 = world.getBlock(x, y, z);
			Block b1 = world.getBlock(x, y + 1, z);
			if(b0 instanceof BlockAirCurtainField || b1 instanceof BlockAirCurtainField) {
				for(int d = 0; d < 6; d++) {
					EuropaRoomAtmosphere adj = findRoomAtmosphereDirect(dim,
							x + DIRS[d][0], y + DIRS[d][1], z + DIRS[d][2]);
					if(adj == null) continue;
					if(best == null
							|| (adj.getStatus() == EuropaRoomAtmosphere.STATUS_SEALED
									&& best.getStatus() != EuropaRoomAtmosphere.STATUS_SEALED)
							|| adj.getEffectiveHaze() < best.getEffectiveHaze()) {
						best = adj;
					}
				}
			}
		}
		return best;
	}

	private static EuropaRoomAtmosphere findRoomAtmosphereDirect(int dim, int x, int y, int z) {
		EuropaRoomAtmosphere best = null;
		synchronized(CLEAN_ZONES) {
			Map<Long, CleanZone> dimMap = CLEAN_ZONES.get(dim);
			if(dimMap != null && !dimMap.isEmpty()) {
				for(CleanZone zone : dimMap.values()) {
					if(zone.atmosphere == null) continue;
					if(zone.cells.contains(x, y, z) || zone.cells.contains(x, y + 1, z)) {
						if(best == null
								|| (zone.atmosphere.getStatus() == EuropaRoomAtmosphere.STATUS_SEALED
										&& best.getStatus() != EuropaRoomAtmosphere.STATUS_SEALED)
								|| zone.atmosphere.getEffectiveHaze() < best.getEffectiveHaze()) {
							best = zone.atmosphere;
						}
					}
				}
			}
			Map<Long, ResidualZone> resMap = RESIDUAL_ZONES.get(dim);
			if(resMap != null && !resMap.isEmpty()) {
				for(ResidualZone rz : resMap.values()) {
					if(rz.atmosphere == null) continue;
					if(rz.cells.contains(x, y, z) || rz.cells.contains(x, y + 1, z)) {
						if(best == null
								|| (rz.atmosphere.getStatus() == EuropaRoomAtmosphere.STATUS_SEALED
										&& best.getStatus() != EuropaRoomAtmosphere.STATUS_SEALED)
								|| rz.atmosphere.getEffectiveHaze() < best.getEffectiveHaze()) {
							best = rz.atmosphere;
						}
					}
				}
			}
		}
		return best;
	}

	/**
	 * O(1) 查询给定坐标当前的大气雾霾浓度：
	 * <ul>
	 *   <li>{@code 0.0F}：完全净化后的正压洁净室；</li>
	 *   <li>{@code 0.0F ~ 1.0F}：正在缓慢泄压倒灌，或正被洗涤机净化中的过渡空间；</li>
	 *   <li>{@code 1.0F}：室外或未封闭已完全充满雾霾的区域。</li>
	 * </ul>
	 */
	public static float getAtmosphereHaze(World world, int x, int y, int z) {
		EuropaRoomAtmosphere atm = getRoomAtmosphereAt(world, x, y, z);
		return atm != null ? atm.getEffectiveHaze() : 1.0F;
	}

	/** O(1) 判定给定坐标当前是否处于达标正压洁净室（气密、未超限且原始酸雾占比 < 35%）。 */
	public static boolean isInCompliantCleanRoom(World world, int x, int y, int z) {
		EuropaRoomAtmosphere atm = getRoomAtmosphereAt(world, x, y, z);
		return atm != null && atm.isCompliantCleanRoom();
	}

	/** O(1) 判定给定坐标当前是否处于安全正压洁净空气中（严格要求密闭且原始酸雾低于 35%）。 */
	public static boolean isInCleanRoom(World world, int x, int y, int z) {
		return isInCompliantCleanRoom(world, x, y, z);
	}

	/** 判定某格方块是否构成严格气密屏障。 */
	public static boolean isAirtightBarrier(World world, int x, int y, int z) {
		if(y <= 0 || y >= 255) return false;
		if(world instanceof WorldServer) {
			if(!((WorldServer) world).theChunkProviderServer.chunkExists(x >> 4, z >> 4)) {
				return true;
			}
		}

		Block b = world.getBlock(x, y, z);
		if(b == null || b.isAir(world, x, y, z)) return false;

		// 1) HBM 电动气密门（sliding_seal_door / qe_sliding_door / round_airlock_door 等）：关闭或正在合拢时即视为气密，防止关内门紧接开外门 1 秒动画空窗漏空整座主舱
		if(b instanceof BlockDoorGeneric) {
			BlockDoorGeneric doorBlock = (BlockDoorGeneric) b;
			int[] core = doorBlock.findCore(world, x, y, z);
			if(core != null) {
				TileEntity te = world.getTileEntity(core[0], core[1], core[2]);
				if(te instanceof TileEntityDoorGeneric) {
					byte st = ((TileEntityDoorGeneric) te).state;
					return st == TileEntityDoorGeneric.STATE_CLOSED || st == TileEntityDoorGeneric.STATE_CLOSING;
				}
			}
			return false;
		}

		// 2) 原版门与活板门：关闭时视为阻断，开启时漏气
		if(b instanceof BlockDoor) {
			return !((BlockDoor) b).func_150015_f(world, x, y, z);
		}
		if(b instanceof BlockTrapDoor) {
			return !BlockTrapDoor.func_150118_d(world.getBlockMetadata(x, y, z));
		}

		// 3) 各类密封透明玻璃（本附属铒玻璃/亚历山大变色玻璃及玻璃板、HBM 硼/铅玻璃、原版玻璃与染色玻璃）均严格气密
		if(b instanceof BlockErbiumGlass || b instanceof BlockNTMGlassCT
				|| b instanceof BlockAlexandriteGlassPane
				|| b instanceof BlockGlass || b instanceof BlockStainedGlass) {
			return true;
		}

		// 3b) 光敏相变砖：实心晶脉态严格气密，虚化可穿行态视为开放
		if(b instanceof BlockAlexandritePhaseBrick) {
			return !BlockAlexandritePhaseBrick.isGhostMeta(world.getBlockMetadata(x, y, z));
		}

		// 4) 洗涤机自身占位外壳与正压工业风幕（发生器/气流帘）均构成严格气密屏障
		if(b instanceof BlockPositiveAirScrubber
				|| b instanceof BlockAirCurtainEmitter
				|| b instanceof BlockAirCurtainField
				|| b instanceof com.makentmgreatagain.blocks.BlockZircaloyGrate) {
			return true;
		}

		// 5) 其他非完整多方块/钢格栅/栅栏/液体/树叶一律视为透气空间
		if(b instanceof BlockDummyable || b instanceof BlockGrate || b instanceof BlockFence) {
			return false;
		}

		Material mat = b.getMaterial();
		if(mat == null || mat.isLiquid() || !mat.isSolid() || mat == Material.leaves) {
			return false;
		}

		// 6) 普通完整立方体实心方块（混凝土、砖、钢块、木板、泥土、石头、箱子等）严格气密
		return b.isOpaqueCube() && b.renderAsNormalBlock();
	}

	/**
	 * 计算正压空气洗涤机 2×3×2 碰撞体积占据的方块闭区间：
	 * {@code [bodyMinX, bodyMinY, bodyMinZ, bodyMaxX, bodyMaxY, bodyMaxZ]}。
	 */
	public static int[] computeMachineBodyBounds(int coreX, int coreY, int coreZ, ForgeDirection dir) {
		ForgeDirection safeDir = (dir == ForgeDirection.NORTH || dir == ForgeDirection.SOUTH
				|| dir == ForgeDirection.EAST || dir == ForgeDirection.WEST) ? dir : ForgeDirection.SOUTH;
		int[] rot = MultiblockHandlerXR.rotate(BlockPositiveAirScrubber.DIMENSIONS, safeDir);
		return new int[] {
			coreX - rot[4], coreY - rot[1], coreZ - rot[2],
			coreX + rot[5], coreY + rot[0], coreZ + rot[3]
		};
	}

	/**
	 * 计算正压空气洗涤机以自身 2×3×2 碰撞体积为中心、前后左右上下各扩展 48 格的作用范围闭区间：
	 * {@code [rangeMinX, rangeMinY, rangeMinZ, rangeMaxX, rangeMaxY, rangeMaxZ]}。
	 */
	public static int[] computeScrubberRangeBounds(int coreX, int coreY, int coreZ, ForgeDirection dir) {
		int[] body = computeMachineBodyBounds(coreX, coreY, coreZ, dir);
		return new int[] {
			body[0] - RANGE_RADIUS, body[1] - RANGE_RADIUS, body[2] - RANGE_RADIUS,
			body[3] + RANGE_RADIUS, body[4] + RANGE_RADIUS, body[5] + RANGE_RADIUS
		};
	}

	private static final int CELL_OPEN = 0;
	private static final int CELL_BARRIER = 1;
	private static final int CELL_UNLOADED = 2;

	private static boolean isChunkLoaded(World world, int x, int z) {
		if(world == null) return false;
		int cx = x >> 4;
		int cz = z >> 4;
		if(world instanceof WorldServer) {
			return ((WorldServer) world).theChunkProviderServer.chunkExists(cx, cz);
		}
		return world.blockExists(x, 64, z);
	}

	/**
	 * 从正压空气洗涤机 2×3×2 机体的出风口周围发起 6 向严格气密泛洪搜索（以机体碰撞体积为中心，前后左右上下各 48 格）。
	 */
	public static SealResult evaluateSealedVolume(World world, int coreX, int coreY, int coreZ, ForgeDirection dir) {
		if(world == null || world.isRemote) {
			return new SealResult(false, CleanCellVolume.EMPTY, coreX, coreY, coreZ);
		}

		int[] body = computeMachineBodyBounds(coreX, coreY, coreZ, dir);
		int bodyMinX = body[0], bodyMinY = body[1], bodyMinZ = body[2];
		int bodyMaxX = body[3], bodyMaxY = body[4], bodyMaxZ = body[5];

		List<int[]> seeds = new ArrayList<int[]>(8);
		boolean seedHitUnloaded = false;
		int topY = bodyMaxY + 1;
		if(topY > 1 && topY < 253) {
			for(int fx = bodyMinX; fx <= bodyMaxX; fx++) {
				for(int fz = bodyMinZ; fz <= bodyMaxZ; fz++) {
					if(!isChunkLoaded(world, fx, fz)) {
						seedHitUnloaded = true;
						continue;
					}
					if(!isAirtightBarrier(world, fx, topY, fz)) {
						seeds.add(new int[] { fx, topY, fz });
					}
				}
			}
		}
		if(seeds.isEmpty()) {
			for(int fx = bodyMinX; fx <= bodyMaxX; fx++) {
				for(int fz = bodyMinZ; fz <= bodyMaxZ; fz++) {
					for(int sy = bodyMinY + 1; sy <= bodyMaxY; sy++) {
						if(sy <= 1 || sy >= 253) continue;
						for(int[] d : DIRS) {
							if(d[1] != 0) continue;
							int sx = fx + d[0], sz = fz + d[2];
							if(sx >= bodyMinX && sx <= bodyMaxX && sz >= bodyMinZ && sz <= bodyMaxZ) continue;
							if(!isChunkLoaded(world, sx, sz)) {
								seedHitUnloaded = true;
								continue;
							}
							if(!isAirtightBarrier(world, sx, sy, sz)) {
								seeds.add(new int[] { sx, sy, sz });
							}
						}
					}
				}
			}
		}
		if(seeds.isEmpty()) {
			if(seedHitUnloaded) {
				return new SealResult(false, SealResult.FAIL_UNLOADED, CleanCellVolume.EMPTY, coreX, bodyMaxY + 1, coreZ, null);
			}
			return new SealResult(false, CleanCellVolume.EMPTY, coreX, bodyMaxY + 1, coreZ);
		}
		int[][] seedArr = seeds.toArray(new int[seeds.size()][]);
		return runFastBfs(world, coreX, coreY, coreZ, seedArr,
				bodyMinX, bodyMinY, bodyMinZ, bodyMaxX, bodyMaxY, bodyMaxZ, true);
	}

	private static Chunk getLoadedChunkCached(World world, int x, int z, Chunk[] chunkRef, int[] chunkPos) {
		int cx = x >> 4;
		int cz = z >> 4;
		Chunk ch = chunkRef[0];
		if(ch != null && chunkPos[0] == cx && chunkPos[1] == cz) {
			return ch;
		}
		if(!isChunkLoaded(world, x, z)) {
			return null;
		}
		ch = world.getChunkFromChunkCoords(cx, cz);
		chunkRef[0] = ch;
		chunkPos[0] = cx;
		chunkPos[1] = cz;
		return ch;
	}

	private static Block getBlockSafeCached(World world, int x, int y, int z,
			Chunk[] chunkRef, int[] chunkPos, boolean[] unloadedOut) {
		if(y < 0 || y > 255) return null;
		Chunk ch = getLoadedChunkCached(world, x, z, chunkRef, chunkPos);
		if(ch == null) {
			if(unloadedOut != null) unloadedOut[0] = true;
			return null;
		}
		return ch.getBlock(x & 15, y, z & 15);
	}

	private static boolean isBlockAirtight(World world, Chunk ch, int x, int y, int z, Block b) {
		if(b == null || b.isAir(world, x, y, z)) return false;

		if(b instanceof BlockDoorGeneric) {
			BlockDoorGeneric doorBlock = (BlockDoorGeneric) b;
			int[] core = doorBlock.findCore(world, x, y, z);
			if(core != null) {
				TileEntity te = world.getTileEntity(core[0], core[1], core[2]);
				if(te instanceof TileEntityDoorGeneric) {
					byte st = ((TileEntityDoorGeneric) te).state;
					return st == TileEntityDoorGeneric.STATE_CLOSED || st == TileEntityDoorGeneric.STATE_CLOSING;
				}
			}
			return false;
		}
		if(b instanceof BlockDoor) {
			return !((BlockDoor) b).func_150015_f(world, x, y, z);
		}
		if(b instanceof BlockTrapDoor) {
			int meta = ch != null ? ch.getBlockMetadata(x & 15, y, z & 15) : world.getBlockMetadata(x, y, z);
			return !BlockTrapDoor.func_150118_d(meta);
		}
		if(b instanceof BlockErbiumGlass || b instanceof BlockNTMGlassCT
				|| b instanceof BlockAlexandriteGlassPane
				|| b instanceof BlockGlass || b instanceof BlockStainedGlass) {
			return true;
		}
		if(b instanceof BlockAlexandritePhaseBrick) {
			int meta = ch != null ? ch.getBlockMetadata(x & 15, y, z & 15) : world.getBlockMetadata(x, y, z);
			return !BlockAlexandritePhaseBrick.isGhostMeta(meta);
		}
		if(b instanceof BlockPositiveAirScrubber
				|| b instanceof BlockAirCurtainEmitter
				|| b instanceof BlockAirCurtainField
				|| b instanceof com.makentmgreatagain.blocks.BlockZircaloyGrate) {
			return true;
		}
		if(b instanceof BlockDummyable || b instanceof BlockGrate || b instanceof BlockFence) {
			return false;
		}
		Material mat = b.getMaterial();
		if(mat == null || mat.isLiquid() || !mat.isSolid() || mat == Material.leaves) {
			return false;
		}
		return b.isOpaqueCube() && b.renderAsNormalBlock();
	}

	/** 区块缓存版三态气密屏障检测：显式区分开放空间、气密屏障与未加载区块。 */
	private static int checkCellCached(World world, int x, int y, int z, Chunk[] chunkRef, int[] chunkPos) {
		if(y <= 0 || y >= 255) return CELL_OPEN;
		Chunk ch = getLoadedChunkCached(world, x, z, chunkRef, chunkPos);
		if(ch == null) {
			return CELL_UNLOADED;
		}
		Block b = ch.getBlock(x & 15, y, z & 15);
		return isBlockAirtight(world, ch, x, y, z, b) ? CELL_BARRIER : CELL_OPEN;
	}

	/** 区块缓存版气密屏障检测，大幅降低 48×48×48 大房间泛洪时的区块哈希查询开销。 */
	private static boolean isAirtightBarrierCached(World world, int x, int y, int z,
			Chunk[] chunkRef, int[] chunkPos) {
		return checkCellCached(world, x, y, z, chunkRef, chunkPos) == CELL_BARRIER;
	}

	/** 判断给定坐标上方是否直通真实露天天空（排除玻璃顶温室误判，并在未加载区块时标记 unloadedOut）。 */
	private static boolean hasClearOpenSkyCached(World world, int x, int y, int z,
			Chunk[] chunkRef, int[] chunkPos, boolean[] unloadedOut) {
		if(world == null || y <= 1 || y >= 253) return true;
		Chunk ch = getLoadedChunkCached(world, x, z, chunkRef, chunkPos);
		if(ch == null) {
			if(unloadedOut != null) unloadedOut[0] = true;
			return false;
		}
		int lx = x & 15;
		int lz = z & 15;
		if(!ch.canBlockSeeTheSky(lx, y, lz)) return false;
		int topY = Math.min(254, ch.getTopFilledSegment() + 15);
		for(int yy = y + 1; yy <= topY; yy++) {
			Block above = ch.getBlock(lx, yy, lz);
			if(above != null && isBlockAirtight(world, ch, x, yy, z, above)) {
				return false;
			}
		}
		return true;
	}

	/** 判断方块是否为欧罗巴天然岩层/洞穴/矿脉/地质流体（区分建筑材料与外部自然地形）。 */
	private static boolean isNaturalEuropaBlock(Block b) {
		if(b == null) return false;
		if(b == Blocks.stone || b == Blocks.bedrock || b == Blocks.gravel || b == Blocks.dirt
				|| b == Blocks.obsidian || b == Blocks.lava || b == Blocks.flowing_lava
				|| b == Blocks.ice || b == Blocks.packed_ice || b == Blocks.snow
				|| b == Blocks.water || b == Blocks.flowing_water) {
			return true;
		}
		if(b == ModBlocks.eeloo_rock || b == ModBlocks.corroded_seabed_rock || b == ModBlocks.acid_silt
				|| b == ModBlocks.haloniter_rock || b == ModBlocks.eeloo_porous_rock
				|| b == ModBlocks.ore_gas_hydrate_eeloo || b == ModBlocks.ore_gas_hydrate_eeloo_empty
				|| b == ModBlocks.silicate_stalactite || b == ModBlocks.eeloo_hbm_ore
				|| b == ModBlocks.eeloo_hbm_cluster || b == ModBlocks.eeloo_ore_alexandrite
				|| b == ModBlocks.ore_blue_asbestos || b == ModBlocks.ore_pyrochlore
				|| b == ModBlocks.ore_leadzinc_eeloo || b == ModBlocks.ore_refractory_gold_eeloo
				|| b == ModBlocks.ore_scheelite_eeloo || b == ModBlocks.hydrothermal_vent
				|| b == ModBlocks.acid_nuclear_seawater) {
			return true;
		}
		if(b == com.hbm.blocks.ModBlocks.basalt || b == com.hbm.blocks.ModBlocks.stone_gneiss
				|| b == com.hbm.blocks.ModBlocks.stone_depth || b == com.hbm.blocks.ModBlocks.stone_resource
				|| b == com.hbm.blocks.ModBlocks.sellafield_slaked) {
			return true;
		}
		String uname = b.getUnlocalizedName();
		if(uname != null && (uname.startsWith("tile.ore_") || uname.startsWith("tile.cluster_") || uname.startsWith("tile.ore."))) {
			return true;
		}
		return false;
	}

	private static boolean isNaturalLiquidOrCaveHazard(Block b) {
		if(b == null) return false;
		return b == ModBlocks.acid_nuclear_seawater || b == ModBlocks.silicate_stalactite
				|| b == Blocks.lava || b == Blocks.flowing_lava
				|| b == Blocks.water || b == Blocks.flowing_water;
	}

	/** 零装箱、位图驱动的高速 6 向泛洪：严格限制房间落于机器碰撞体积前后左右上下各 48 格之内。 */
	private static SealResult runFastBfs(World world, int anchorX, int anchorY, int anchorZ,
			int[][] seeds,
			int bodyMinX, int bodyMinY, int bodyMinZ,
			int bodyMaxX, int bodyMaxY, int bodyMaxZ,
			boolean includeBody) {
		BfsScratch sc = SCRATCH.get();
		long[] vis = sc.visitedBits;
		int[] queue = sc.queue;
		int[] parent = sc.parent;
		short[] colTopBarrierY = sc.colTopBarrierY;
		int[] touchedCols = sc.touchedCols;
		int touchedColCount = 0;

		int boundMinX = bodyMinX - RANGE_RADIUS;
		int boundMinY = bodyMinY - RANGE_RADIUS;
		int boundMinZ = bodyMinZ - RANGE_RADIUS;
		int boundMaxX = bodyMaxX + RANGE_RADIUS;
		int boundMaxY = bodyMaxY + RANGE_RADIUS;
		int boundMaxZ = bodyMaxZ + RANGE_RADIUS;
		int gridDimX = boundMaxX - boundMinX + 1;
		int gridDimY = boundMaxY - boundMinY + 1;
		int gridDimZ = boundMaxZ - boundMinZ + 1;

		int minX = seeds[0][0], maxX = seeds[0][0];
		int minY = seeds[0][1], maxY = seeds[0][1];
		int minZ = seeds[0][2], maxZ = seeds[0][2];

		int head = 0;
		int tail = 0;
		Chunk[] chunkRef = new Chunk[1];
		int[] chunkPos = new int[] { Integer.MIN_VALUE, Integer.MIN_VALUE };
		boolean unloadedHit = false;

		try {
			// 快速 6 向直线射线预检：仅用于快速发现明显直通天空或世界顶底的露天大漏口（不以单向步数提前判超限）
			int rayOriginX = seeds[0][0], rayOriginY = seeds[0][1], rayOriginZ = seeds[0][2];
			for(int d = 0; d < 6; d++) {
				int rx = rayOriginX, ry = rayOriginY, rz = rayOriginZ;
				int dx = DIRS[d][0], dy = DIRS[d][1], dz = DIRS[d][2];
				int steps = 0;
				while(true) {
					rx += dx; ry += dy; rz += dz;
					steps++;
					if(ry <= 1 || ry >= 253) {
						return buildBreachFromRay(world, rayOriginX, rayOriginY, rayOriginZ, dx, dy, dz, steps,
								chunkRef, chunkPos, false, unloadedHit);
					}
					int cState = checkCellCached(world, rx, ry, rz, chunkRef, chunkPos);
					if(cState == CELL_BARRIER) {
						break;
					}
					if(cState == CELL_UNLOADED) {
						unloadedHit = true;
						break;
					}
					// 向上射线直达天空（最多到 Y=253）不按 48 格截断，防止高挑玻璃穹顶误判；其余方向越界仅在直通露天天空时快返
					if(dy != 1 && (rx < boundMinX || rx > boundMaxX
							|| ry < boundMinY || ry > boundMaxY
							|| rz < boundMinZ || rz > boundMaxZ)) {
						boolean[] rayUnloaded = new boolean[1];
						if(hasClearOpenSkyCached(world, rx, ry, rz, chunkRef, chunkPos, rayUnloaded)) {
							return buildBreachFromRay(world, rayOriginX, rayOriginY, rayOriginZ, dx, dy, dz, steps,
									chunkRef, chunkPos, false, unloadedHit);
						}
						if(rayUnloaded[0]) {
							unloadedHit = true;
						}
						break;
					}
				}
			}

			for(int i = 0; i < seeds.length; i++) {
				int sx = seeds[i][0], sy = seeds[i][1], sz = seeds[i][2];
				if(sx < boundMinX || sx > boundMaxX || sy < boundMinY || sy > boundMaxY || sz < boundMinZ || sz > boundMaxZ) continue;
				if(!isChunkLoaded(world, sx, sz)) {
					unloadedHit = true;
					continue;
				}
				int rdx = sx - boundMinX;
				int rdy = sy - boundMinY;
				int rdz = sz - boundMinZ;
				int bitIdx = (rdy * gridDimZ + rdz) * gridDimX + rdx;
				long mask = 1L << (bitIdx & 63);
				if((vis[bitIdx >>> 6] & mask) != 0L) continue;
				vis[bitIdx >>> 6] |= mask;
				int seedIdx = tail;
				parent[tail] = -1;
				queue[tail++] = (rdx) | (rdy << 7) | (rdz << 14);
				if(sx < minX) minX = sx;
				if(sx > maxX) maxX = sx;
				if(sy < minY) minY = sy;
				if(sy > maxY) maxY = sy;
				if(sz < minZ) minZ = sz;
				if(sz > maxZ) maxZ = sz;

				int colIdx = rdz * gridDimX + rdx;
				short topB = colTopBarrierY[colIdx];
				if(topB == Short.MIN_VALUE) {
					topB = computeColumnTopAirtightY(world, sx, sz, chunkRef, chunkPos);
					colTopBarrierY[colIdx] = topB;
					touchedCols[touchedColCount++] = colIdx;
				}
				if(topB == -2) {
					unloadedHit = true;
				} else if(sy > topB) {
					return buildBreachAtSkyCell(world, queue, parent, -1, sx, sy, sz,
							boundMinX, boundMinY, boundMinZ, chunkRef, chunkPos);
				}
			}

			while(head < tail) {
				int curIdx = head;
				int packed = queue[head++];
				int cdx = packed & 0x7F;
				int cdy = (packed >>> 7) & 0x7F;
				int cdz = (packed >>> 14) & 0x7F;
				int cx = boundMinX + cdx;
				int cy = boundMinY + cdy;
				int cz = boundMinZ + cdz;

				if(cy <= 1 || cy >= 253) {
					return buildBreachFromBfs(world, queue, parent, curIdx, cx, cy, cz,
							boundMinX, boundMinY, boundMinZ, chunkRef, chunkPos, false, false, unloadedHit);
				}

				for(int d = 0; d < 6; d++) {
					int nx = cx + DIRS[d][0];
					int ny = cy + DIRS[d][1];
					int nz = cz + DIRS[d][2];
					if(ny <= 1 || ny >= 253) {
						return buildBreachFromBfs(world, queue, parent, curIdx, nx, ny, nz,
								boundMinX, boundMinY, boundMinZ, chunkRef, chunkPos, false, false, unloadedHit);
					}

					// 触及 48 格搜索边界：由完整路径分析区分真超限、地下洞穴漏气、露天漏气与未加载边界
					if(nx < boundMinX || nx > boundMaxX
							|| ny < boundMinY || ny > boundMaxY
							|| nz < boundMinZ || nz > boundMaxZ) {
						int bState = checkCellCached(world, nx, ny, nz, chunkRef, chunkPos);
						if(bState == CELL_BARRIER) continue;
						if(bState == CELL_UNLOADED) {
							unloadedHit = true;
							continue;
						}
						return buildBreachFromBfs(world, queue, parent, curIdx, nx, ny, nz,
								boundMinX, boundMinY, boundMinZ, chunkRef, chunkPos, true, false, unloadedHit);
					}

					int ndx = nx - boundMinX;
					int ndy = ny - boundMinY;
					int ndz = nz - boundMinZ;
					int bitIdx = (ndy * gridDimZ + ndz) * gridDimX + ndx;
					long mask = 1L << (bitIdx & 63);
					if((vis[bitIdx >>> 6] & mask) != 0L) continue;
					int nState = checkCellCached(world, nx, ny, nz, chunkRef, chunkPos);
					if(nState == CELL_BARRIER) continue;
					if(nState == CELL_UNLOADED) {
						unloadedHit = true;
						continue;
					}

					// 关键优化与精准定位：一旦触及首个头顶无任何气密遮挡的直通天空格，立即停止泛洪并沿最短路径精确标出破口，
					// 彻底杜绝 BFS 漫出到室外屋顶/外墙后把随机室外拐角或室内无关角落误标为缺口！
					int colIdx = ndz * gridDimX + ndx;
					short topB = colTopBarrierY[colIdx];
					if(topB == Short.MIN_VALUE) {
						topB = computeColumnTopAirtightY(world, nx, nz, chunkRef, chunkPos);
						colTopBarrierY[colIdx] = topB;
						touchedCols[touchedColCount++] = colIdx;
					}
					if(topB == -2) {
						unloadedHit = true;
						continue;
					}
					if(ny > topB) {
						return buildBreachAtSkyCell(world, queue, parent, curIdx, nx, ny, nz,
								boundMinX, boundMinY, boundMinZ, chunkRef, chunkPos);
					}

					vis[bitIdx >>> 6] |= mask;
					if(tail >= MAX_SEALED_VOLUME) {
						return buildBreachFromBfs(world, queue, parent, curIdx, nx, ny, nz,
								boundMinX, boundMinY, boundMinZ, chunkRef, chunkPos, true, true, unloadedHit);
					}
					parent[tail] = curIdx;
					queue[tail++] = (ndx) | (ndy << 7) | (ndz << 14);
					if(nx < minX) minX = nx;
					if(nx > maxX) maxX = nx;
					if(ny < minY) minY = ny;
					if(ny > maxY) maxY = ny;
					if(nz < minZ) minZ = nz;
					if(nz > maxZ) maxZ = nz;
					// 任意单轴跨度超过 48 格（48×48×48 上限）：中止泛洪并交由路径分析精准裁定超限或漏气
					if((maxX - minX + 1) > MAX_ROOM_SPAN
							|| (maxY - minY + 1) > MAX_ROOM_SPAN
							|| (maxZ - minZ + 1) > MAX_ROOM_SPAN) {
						return buildBreachFromBfs(world, queue, parent, curIdx, nx, ny, nz,
								boundMinX, boundMinY, boundMinZ, chunkRef, chunkPos, true, false, unloadedHit);
					}
				}
			}

			if(unloadedHit) {
				return new SealResult(false, SealResult.FAIL_UNLOADED, CleanCellVolume.EMPTY,
						anchorX, anchorY, anchorZ, null);
			}

			// 将洗涤机自身 2×3×2 格一并纳入紧凑位图，防止玩家紧贴机身边缘误判
			int boxMinX = minX, boxMaxX = maxX;
			int boxMinY = minY, boxMaxY = maxY;
			int boxMinZ = minZ, boxMaxZ = maxZ;
			if(includeBody) {
				if(bodyMinX < boxMinX) boxMinX = bodyMinX;
				if(bodyMaxX > boxMaxX) boxMaxX = bodyMaxX;
				if(bodyMinY < boxMinY) boxMinY = bodyMinY;
				if(bodyMaxY > boxMaxY) boxMaxY = bodyMaxY;
				if(bodyMinZ < boxMinZ) boxMinZ = bodyMinZ;
				if(bodyMaxZ > boxMaxZ) boxMaxZ = bodyMaxZ;
			}

			int sizeX = boxMaxX - boxMinX + 1;
			int sizeY = boxMaxY - boxMinY + 1;
			int sizeZ = boxMaxZ - boxMinZ + 1;
			long[] tightBits = new long[((sizeX * sizeY * sizeZ) + 63) >>> 6];
			int totalCount = 0;

			for(int i = 0; i < tail; i++) {
				int p = queue[i];
				int wx = boundMinX + (p & 0x7F);
				int wy = boundMinY + ((p >>> 7) & 0x7F);
				int wz = boundMinZ + ((p >>> 14) & 0x7F);
				int idx = ((wy - boxMinY) * sizeZ + (wz - boxMinZ)) * sizeX + (wx - boxMinX);
				long m = 1L << (idx & 63);
				if((tightBits[idx >>> 6] & m) == 0L) {
					tightBits[idx >>> 6] |= m;
					totalCount++;
				}
			}
			if(includeBody) {
				for(int wx = bodyMinX; wx <= bodyMaxX; wx++) {
					for(int wy = bodyMinY; wy <= bodyMaxY; wy++) {
						for(int wz = bodyMinZ; wz <= bodyMaxZ; wz++) {
							int idx = ((wy - boxMinY) * sizeZ + (wz - boxMinZ)) * sizeX + (wx - boxMinX);
							long m = 1L << (idx & 63);
							if((tightBits[idx >>> 6] & m) == 0L) {
								tightBits[idx >>> 6] |= m;
								totalCount++;
							}
						}
					}
				}
			}

			CleanCellVolume vol = new CleanCellVolume(boxMinX, boxMinY, boxMinZ, sizeX, sizeY, sizeZ, tightBits, totalCount);
			return new SealResult(true, vol, anchorX, anchorY, anchorZ);
		} finally {
			// 仅清零本次 BFS 触碰的位图槽与列高度缓存，耗时与房间格数线性相关
			for(int i = 0; i < tail; i++) {
				int p = queue[i];
				int rdx = p & 0x7F;
				int rdy = (p >>> 7) & 0x7F;
				int rdz = (p >>> 14) & 0x7F;
				int bitIdx = (rdy * gridDimZ + rdz) * gridDimX + rdx;
				vis[bitIdx >>> 6] = 0L;
			}
			for(int i = 0; i < touchedColCount; i++) {
				colTopBarrierY[touchedCols[i]] = Short.MIN_VALUE;
			}
		}
	}

	/** 计算列 (x, z) 中最高气密方块的 Y 坐标（-1 表示整列无气密方块，-2 表示区块未加载）。 */
	private static short computeColumnTopAirtightY(World world, int x, int z, Chunk[] chunkRef, int[] chunkPos) {
		Chunk ch = getLoadedChunkCached(world, x, z, chunkRef, chunkPos);
		if(ch == null) return -2;
		int lx = x & 15;
		int lz = z & 15;
		int topY = Math.min(254, ch.getTopFilledSegment() + 15);
		for(int yy = topY; yy >= 0; yy--) {
			Block b = ch.getBlock(lx, yy, lz);
			if(b != null && isBlockAirtight(world, ch, x, yy, z, b)) {
				return (short) yy;
			}
		}
		return -1;
	}

	/**
	 * 从 BFS 首次触及的直通天空格 {@code (skyX, skyY, skyZ)} 精准定位唯一真实的顶洞或墙/门窗破口：
	 * <ul>
	 *   <li>先沿 {@code (skyX, skyY..top, skyZ)} 垂直向上检查是否存在屋顶缺口（四侧水平紧贴气密顶板，{@code horizAdj >= 2}）；</li>
	 *   <li>否则沿最短 BFS 路径从出口向室内回溯，优先命中紧邻出口处穿墙框体（如 1×1 墙洞 {@code frameAdj=4}、1×2 门洞 {@code frameAdj=3}、破窗 {@code frameAdj=2}）。</li>
	 * </ul>
	 */
	private static SealResult buildBreachAtSkyCell(World world,
			int[] queue, int[] parent, int parentIdx, int skyX, int skyY, int skyZ,
			int boundMinX, int boundMinY, int boundMinZ,
			Chunk[] chunkRef, int[] chunkPos) {
		// 1) 检查正上方是否存在屋顶破洞（BFS 走到顶洞正下方时立即触发直通天空）
		int bestCeilY = -1;
		int bestCeilAdj = 0;
		int maxScanY = Math.min(253, skyY + MAX_ROOM_SPAN);
		for(int ty = skyY; ty <= maxScanY; ty++) {
			if(checkCellCached(world, skyX, ty, skyZ, chunkRef, chunkPos) != CELL_OPEN) break;
			int horizAdj = 0;
			if(checkCellCached(world, skyX + 1, ty, skyZ, chunkRef, chunkPos) == CELL_BARRIER) horizAdj++;
			if(checkCellCached(world, skyX - 1, ty, skyZ, chunkRef, chunkPos) == CELL_BARRIER) horizAdj++;
			if(checkCellCached(world, skyX, ty, skyZ + 1, chunkRef, chunkPos) == CELL_BARRIER) horizAdj++;
			if(checkCellCached(world, skyX, ty, skyZ - 1, chunkRef, chunkPos) == CELL_BARRIER) horizAdj++;
			if(horizAdj >= 2 && horizAdj > bestCeilAdj) {
				bestCeilAdj = horizAdj;
				bestCeilY = ty;
				if(horizAdj == 4) break;
			}
		}

		// 若在 skyY 正上方发现了屋顶洞（ty > skyY 且四周有顶板围合），直接标定该屋顶洞
		if(bestCeilY > skyY && bestCeilAdj >= 2) {
			return expandBreachInPlane(world, skyX, bestCeilY, skyZ, 0, 1, 0, chunkRef, chunkPos);
		}

		// 2) 回溯从洗涤机到首个天空格的最短路径（不含室外漫游段）
		int depth = 1;
		int walk = parentIdx;
		while(walk >= 0 && depth < 1024) {
			depth++;
			walk = parent[walk];
		}
		int[] px = new int[depth];
		int[] py = new int[depth];
		int[] pz = new int[depth];
		px[depth - 1] = skyX;
		py[depth - 1] = skyY;
		pz[depth - 1] = skyZ;
		walk = parentIdx;
		for(int i = depth - 2; i >= 0 && walk >= 0; i--) {
			int p = queue[walk];
			px[i] = boundMinX + (p & 0x7F);
			py[i] = boundMinY + ((p >>> 7) & 0x7F);
			pz[i] = boundMinZ + ((p >>> 14) & 0x7F);
			walk = parent[walk];
		}

		if(depth <= 1) {
			if(bestCeilY == skyY && bestCeilAdj >= 2) {
				return expandBreachInPlane(world, skyX, skyY, skyZ, 0, 1, 0, chunkRef, chunkPos);
			}
			return new SealResult(false, SealResult.FAIL_LEAK, CleanCellVolume.EMPTY,
					skyX, skyY, skyZ, new int[] { skyX, skyY, skyZ });
		}

		int[] frameAdjArr = new int[depth];
		for(int i = 1; i < depth; i++) {
			int sdx = px[i] - px[i - 1];
			int sdy = py[i] - py[i - 1];
			int sdz = pz[i] - pz[i - 1];
			int fa = 0;
			for(int d = 0; d < 6; d++) {
				int ddx = DIRS[d][0], ddy = DIRS[d][1], ddz = DIRS[d][2];
				if(ddx * sdx + ddy * sdy + ddz * sdz != 0) continue;
				if(checkCellCached(world, px[i] + ddx, py[i] + ddy, pz[i] + ddz, chunkRef, chunkPos) == CELL_BARRIER) {
					fa++;
				}
			}
			frameAdjArr[i] = fa;
		}

		// 在临近天空出口的窗口内（最多回看 6 步，覆盖 1~4 格屋檐外挑）优先取最紧的穿墙框体（frameAdj 最高，同值取离出口最近）
		int bestIdx = -1;
		int bestScore = 0;
		int windowStart = Math.max(1, depth - 6);
		for(int i = depth - 1; i >= windowStart; i--) {
			int fa = frameAdjArr[i];
			if(fa < 2) continue;
			boolean isExitDrop = (i == depth - 1) || (frameAdjArr[i + 1] < fa);
			int score = fa * 10 + (isExitDrop ? 5 : 0);
			// 若紧邻出口前 1 步 (depth-2) 明显比出口外侧空气 (depth-1) 更贴墙框，强制优先墙内洞口
			if(i < depth - 1 && fa > frameAdjArr[depth - 1]) {
				score += 4;
			}
			if(score > bestScore) {
				bestScore = score;
				bestIdx = i;
			}
		}

		// 若近端窗口无墙框（例如超宽门廊/连廊），再向后找最近的穿墙收口
		if(bestIdx < 0) {
			for(int i = windowStart - 1; i >= 1; i--) {
				if(frameAdjArr[i] >= 2 && (i + 1 >= depth || frameAdjArr[i + 1] < frameAdjArr[i])) {
					bestIdx = i;
					break;
				}
			}
		}
		if(bestIdx < 0) {
			for(int i = depth - 1; i >= 1; i--) {
				if(frameAdjArr[i] >= 2) {
					bestIdx = i;
					break;
				}
			}
		}

		if(bestIdx < 0) {
			if(bestCeilY >= 0 && bestCeilAdj >= 2) {
				return expandBreachInPlane(world, skyX, bestCeilY, skyZ, 0, 1, 0, chunkRef, chunkPos);
			}
			return new SealResult(false, SealResult.FAIL_LEAK, CleanCellVolume.EMPTY,
					skyX, skyY, skyZ, new int[] { skyX, skyY, skyZ });
		}

		int bx = px[bestIdx], by = py[bestIdx], bz = pz[bestIdx];
		int sdx = bx - px[bestIdx - 1];
		int sdy = by - py[bestIdx - 1];
		int sdz = bz - pz[bestIdx - 1];
		return expandBreachInPlane(world, bx, by, bz, sdx, sdy, sdz, chunkRef, chunkPos);
	}

	/** 从直线射线逃逸路径构造真实缺口结果。 */
	private static SealResult buildBreachFromRay(World world,
			int ox, int oy, int oz, int dx, int dy, int dz, int steps,
			Chunk[] chunkRef, int[] chunkPos, boolean hitBoundary, boolean unloadedHit) {
		int len = steps + 1;
		int[] px = new int[len];
		int[] py = new int[len];
		int[] pz = new int[len];
		for(int i = 0; i < len; i++) {
			px[i] = ox + dx * i;
			py[i] = oy + dy * i;
			pz[i] = oz + dz * i;
		}
		return locateBreachOnPath(world, px, py, pz, len, chunkRef, chunkPos, hitBoundary, false, unloadedHit);
	}

	/** 从 BFS 最短逃逸路径回溯并构造真实缺口或超限结果。 */
	private static SealResult buildBreachFromBfs(World world,
			int[] queue, int[] parent, int lastIdx, int escapeX, int escapeY, int escapeZ,
			int boundMinX, int boundMinY, int boundMinZ,
			Chunk[] chunkRef, int[] chunkPos, boolean hitBoundary, boolean exceededVolume, boolean unloadedHit) {
		int depth = 1; // 包含最后的 escape 点
		int walk = lastIdx;
		while(walk >= 0 && depth < 1024) {
			depth++;
			walk = parent[walk];
		}
		int[] px = new int[depth];
		int[] py = new int[depth];
		int[] pz = new int[depth];
		px[depth - 1] = escapeX;
		py[depth - 1] = escapeY;
		pz[depth - 1] = escapeZ;
		walk = lastIdx;
		for(int i = depth - 2; i >= 0 && walk >= 0; i--) {
			int p = queue[walk];
			px[i] = boundMinX + (p & 0x7F);
			py[i] = boundMinY + ((p >>> 7) & 0x7F);
			pz[i] = boundMinZ + ((p >>> 14) & 0x7F);
			walk = parent[walk];
		}
		return locateBreachOnPath(world, px, py, pz, depth, chunkRef, chunkPos, hitBoundary, exceededVolume, unloadedHit);
	}

	/**
	 * 沿最短逃逸路径识别真实漏气破口、未加载边界或「超限 48 格/110,592 格需分舱」：
	 * <ul>
	 *   <li>若路径或边界触及未加载区块（且未确认直通露天漏口），返回 {@link SealResult#FAIL_UNLOADED}，避免误判超限；</li>
	 *   <li>若因触及 48 格边界或超过 110,592 格上限而终止，且路径未露露天天空时，进一步检测是否已通往外部自然地形/地下开放洞穴：
	 *       通往自然洞穴/外部岩层优先判定 {@link SealResult#FAIL_LEAK} 并标出通口位置，仅对真正的封闭超大建筑空间判定 {@link SealResult#FAIL_OVERSIZED}；</li>
	 *   <li>否则按墙/门/顶破口判定 {@link SealResult#FAIL_LEAK} 并展开相连缺口方块（最多 24 格）供高亮与泄压速率计算。</li>
	 * </ul>
	 */
	private static SealResult locateBreachOnPath(World world,
			int[] px, int[] py, int[] pz, int len,
			Chunk[] chunkRef, int[] chunkPos, boolean hitBoundary, boolean exceededVolume, boolean unloadedHit) {
		if(len <= 0) {
			return new SealResult(false, SealResult.FAIL_LEAK, CleanCellVolume.EMPTY, 0, 64, 0, null);
		}
		boolean[] pathUnloaded = new boolean[] { unloadedHit };
		int[] frameAdjArr = new int[len];
		int[] artAdjArr = new int[len];

		int lastStrongIdx = -1;
		int lastWeakIdx = -1;
		int lastBuiltFrameIdx = -1;
		int lastBuiltWeakIdx = -1;
		int lastBuiltAdjIdx = -1;
		int firstSkyIdx = -1;
		boolean sawArtificialWallOrCeil = false;
		boolean sawNaturalHazard = false;

		boolean prevSeesSky = hasClearOpenSkyCached(world, px[0], py[0], pz[0], chunkRef, chunkPos, pathUnloaded);
		boolean anySeesSky = prevSeesSky;
		int openSkyStreak = 0;
		int effectiveLen = len;

		for(int i = 0; i < len; i++) {
			int x = px[i], y = py[i], z = pz[i];
			int sdx = (i >= 1) ? (x - px[i - 1]) : 0;
			int sdy = (i >= 1) ? (y - py[i - 1]) : 0;
			int sdz = (i >= 1) ? (z - pz[i - 1]) : 0;

			int frameAdj = 0;
			int totalAdj = 0;
			int artAdj = 0;
			for(int d = 0; d < 6; d++) {
				int ddx = DIRS[d][0], ddy = DIRS[d][1], ddz = DIRS[d][2];
				int nx = x + ddx, ny = y + ddy, nz = z + ddz;
				Block nb = getBlockSafeCached(world, nx, ny, nz, chunkRef, chunkPos, pathUnloaded);
				if(nb != null) {
					Chunk nCh = getLoadedChunkCached(world, nx, nz, chunkRef, chunkPos);
					if(isBlockAirtight(world, nCh, nx, ny, nz, nb)) {
						totalAdj++;
						if(i >= 1 && ddx * sdx + ddy * sdy + ddz * sdz == 0) {
							frameAdj++;
						}
						if(!isNaturalEuropaBlock(nb) && !(nb instanceof BlockPositiveAirScrubber)) {
							artAdj++;
							if(ddy >= 0) {
								sawArtificialWallOrCeil = true;
							}
						}
					} else if(isNaturalLiquidOrCaveHazard(nb)) {
						sawNaturalHazard = true;
					}
				}
			}

			frameAdjArr[i] = frameAdj;
			artAdjArr[i] = artAdj;
			if(artAdj > 0) {
				lastBuiltAdjIdx = i;
			}

			if(i >= 1) {
				boolean seesSky = hasClearOpenSkyCached(world, x, y, z, chunkRef, chunkPos, pathUnloaded);
				if(seesSky) {
					anySeesSky = true;
					if(!prevSeesSky && firstSkyIdx < 0) {
						firstSkyIdx = i;
					}
				}
				prevSeesSky = seesSky;

				if(firstSkyIdx < 0 || i <= firstSkyIdx || (sdy > 0 && i <= firstSkyIdx + 2)) {
					if(frameAdj >= 2) {
						lastStrongIdx = i;
						if(artAdj > 0) {
							lastBuiltFrameIdx = i;
						}
					} else if(frameAdj >= 1) {
						lastWeakIdx = i;
						if(artAdj > 0) {
							lastBuiltWeakIdx = i;
						}
					}
				}

				if(firstSkyIdx >= 0 && i >= firstSkyIdx + 2 && (sdy <= 0 || frameAdj < 2)) {
					effectiveLen = i + 1;
					break;
				}
				if(seesSky && totalAdj == 0) {
					openSkyStreak++;
					if(openSkyStreak >= 3) {
						effectiveLen = i + 1;
						break;
					}
				} else {
					openSkyStreak = 0;
				}
			}
		}

		int lastBuiltTransitionIdx = -1;
		int lastStrongTransitionIdx = -1;
		int lastWeakTransitionIdx = -1;
		for(int i = 1; i <= effectiveLen - 3; i++) {
			int fa = frameAdjArr[i];
			boolean dropsAfter = (frameAdjArr[i + 1] <= 1) || (i + 2 < effectiveLen && frameAdjArr[i + 2] <= 1);
			if(fa >= 2 && dropsAfter) {
				lastStrongTransitionIdx = i;
				if(artAdjArr[i] > 0) {
					lastBuiltTransitionIdx = i;
				}
			} else if(fa >= 1 && frameAdjArr[i + 1] == 0) {
				lastWeakTransitionIdx = i;
				if(artAdjArr[i] > 0 && lastBuiltTransitionIdx < 0) {
					lastBuiltTransitionIdx = i;
				}
			}
		}

		int caveBreachIdx = -1;
		if((exceededVolume || hitBoundary) && !anySeesSky) {
			if(pathUnloaded[0]) {
				int ex = px[len - 1], ey = py[len - 1], ez = pz[len - 1];
				return new SealResult(false, SealResult.FAIL_UNLOADED, CleanCellVolume.EMPTY,
						ex, ey, ez, null);
			}

			int ex = px[len - 1], ey = py[len - 1], ez = pz[len - 1];
			int floorEndY = Math.max(0, ey - 32);
			Block floorEndBlock = null;
			for(int yy = ey - 1; yy >= Math.max(0, ey - 32); yy--) {
				Block fb = getBlockSafeCached(world, ex, yy, ez, chunkRef, chunkPos, pathUnloaded);
				if(fb != null && !fb.isAir(world, ex, yy, ez)) {
					floorEndBlock = fb;
					floorEndY = yy;
					break;
				}
			}

			Chunk endChunk = getLoadedChunkCached(world, ex, ez, chunkRef, chunkPos);
			if(endChunk == null) pathUnloaded[0] = true;
			if(pathUnloaded[0]) {
				return new SealResult(false, SealResult.FAIL_UNLOADED, CleanCellVolume.EMPTY,
						ex, ey, ez, null);
			}

			int ceilEndY = 254;
			Block ceilEndBlock = null;
			int topCheck = Math.min(254, endChunk.getTopFilledSegment() + 15);
			for(int yy = ey + 1; yy <= topCheck; yy++) {
				Block cb = endChunk.getBlock(ex & 15, yy, ez & 15);
				if(cb != null && isBlockAirtight(world, endChunk, ex, yy, ez, cb)) {
					ceilEndBlock = cb;
					ceilEndY = yy;
					break;
				}
			}

			if(ceilEndBlock == null) {
				// 逃逸末端头顶实际无任何遮挡（直通天空）
				anySeesSky = true;
				if(firstSkyIdx < 0) firstSkyIdx = len - 1;
			} else {
				boolean endFloorNat = isNaturalEuropaBlock(floorEndBlock);
				boolean endCeilNat = isNaturalEuropaBlock(ceilEndBlock);
				boolean noArtAtEnd = (artAdjArr[len - 1] == 0) && (len < 2 || artAdjArr[len - 2] == 0);
				if(endFloorNat && endCeilNat && noArtAtEnd) {
					int floorStartY = Math.max(0, py[0] - 32);
					for(int yy = py[0] - 1; yy >= Math.max(0, py[0] - 32); yy--) {
						Block sb = getBlockSafeCached(world, px[0], yy, pz[0], chunkRef, chunkPos, pathUnloaded);
						if(sb != null && !sb.isAir(world, px[0], yy, pz[0])) {
							floorStartY = yy;
							break;
						}
					}
					int ceilStartY = 254;
					Chunk startChunk = getLoadedChunkCached(world, px[0], pz[0], chunkRef, chunkPos);
					if(startChunk != null) {
						int startTop = Math.min(254, startChunk.getTopFilledSegment() + 15);
						for(int yy = py[0] + 1; yy <= startTop; yy++) {
							Block scb = startChunk.getBlock(px[0] & 15, yy, pz[0] & 15);
							if(scb != null && isBlockAirtight(world, startChunk, px[0], yy, pz[0], scb)) {
								ceilStartY = yy;
								break;
							}
						}
					}
					boolean heightChanged = Math.abs(floorEndY - floorStartY) >= 2
							|| Math.abs(ceilEndY - ceilStartY) >= 2;
					boolean isCaveLeak = sawArtificialWallOrCeil
							|| lastBuiltTransitionIdx >= 1
							|| (lastBuiltWeakIdx >= 1 && lastBuiltWeakIdx <= len - 3)
							|| lastStrongTransitionIdx >= 1
							|| lastWeakTransitionIdx >= 1
							|| heightChanged
							|| sawNaturalHazard;
					if(isCaveLeak) {
						if(lastBuiltFrameIdx >= 0) caveBreachIdx = lastBuiltFrameIdx;
						else if(lastBuiltTransitionIdx >= 0) caveBreachIdx = lastBuiltTransitionIdx;
						else if(lastBuiltWeakIdx >= 0 && lastBuiltWeakIdx <= len - 3) caveBreachIdx = lastBuiltWeakIdx;
						else if(lastStrongTransitionIdx >= 0) caveBreachIdx = lastStrongTransitionIdx;
						else if(lastWeakTransitionIdx >= 0) caveBreachIdx = lastWeakTransitionIdx;
						else if(lastBuiltAdjIdx >= 0 && lastBuiltAdjIdx <= len - 3) caveBreachIdx = lastBuiltAdjIdx;
						else if(lastStrongIdx >= 0) caveBreachIdx = lastStrongIdx;
						else if(lastWeakIdx >= 0) caveBreachIdx = lastWeakIdx;
						else caveBreachIdx = Math.min(len - 1, 1);
					}
				}

				if(caveBreachIdx < 0) {
					return new SealResult(false, SealResult.FAIL_OVERSIZED, CleanCellVolume.EMPTY,
							ex, ey, ez, new int[] { ex, ey, ez });
				}
			}
		}

		int breachIdx;
		boolean expandInPlane = true;
		if(caveBreachIdx >= 0) {
			breachIdx = caveBreachIdx;
			expandInPlane = breachIdx > 0;
		} else if(lastStrongIdx >= 0) {
			breachIdx = lastStrongIdx;
		} else if(firstSkyIdx >= 0) {
			breachIdx = firstSkyIdx;
		} else if(lastWeakIdx >= 0) {
			breachIdx = lastWeakIdx;
		} else if(!hasClearOpenSkyCached(world, px[len - 1], py[len - 1], pz[len - 1], chunkRef, chunkPos, pathUnloaded)) {
			int ex = px[len - 1], ey = py[len - 1], ez = pz[len - 1];
			if(pathUnloaded[0]) {
				return new SealResult(false, SealResult.FAIL_UNLOADED, CleanCellVolume.EMPTY,
						ex, ey, ez, null);
			}
			return new SealResult(false, SealResult.FAIL_OVERSIZED, CleanCellVolume.EMPTY,
					ex, ey, ez, new int[] { ex, ey, ez });
		} else {
			breachIdx = 0;
			expandInPlane = false;
		}

		int bx = px[breachIdx];
		int by = py[breachIdx];
		int bz = pz[breachIdx];
		if(!expandInPlane || breachIdx <= 0) {
			return new SealResult(false, SealResult.FAIL_LEAK, CleanCellVolume.EMPTY, bx, by, bz, new int[] { bx, by, bz });
		}

		int sdx = bx - px[breachIdx - 1];
		int sdy = by - py[breachIdx - 1];
		int sdz = bz - pz[breachIdx - 1];
		return expandBreachInPlane(world, bx, by, bz, sdx, sdy, sdz, chunkRef, chunkPos);
	}

	/**
	 * 在破口所处平面内扩展相连漏气方块（如 1×2 气密门、2×2 电动门、2×3 破窗、屋顶缺口等），最多高亮 24 格：
	 * 严格要求扩展格同时满足：(1) 自身开放；(2) 穿越方向 {@code ±step} 两侧均为开放空间（真穿墙/穿顶）；
	 * (3) 仅在缺口所在平面 4 邻格内至少紧贴 1 个气密框体（彻底杜绝沿实心屋顶或外墙拉出一条假红带）。
	 */
	private static SealResult expandBreachInPlane(World world,
			int bx, int by, int bz, int sdx, int sdy, int sdz,
			Chunk[] chunkRef, int[] chunkPos) {
		int[][] planeDirs = new int[4][3];
		int pdCount = 0;
		for(int d = 0; d < 6; d++) {
			if(DIRS[d][0] * sdx + DIRS[d][1] * sdy + DIRS[d][2] * sdz == 0) {
				planeDirs[pdCount++] = DIRS[d];
			}
		}

		final int MAX_BREACH_BLOCKS = 24;
		int[] cxArr = new int[MAX_BREACH_BLOCKS];
		int[] cyArr = new int[MAX_BREACH_BLOCKS];
		int[] czArr = new int[MAX_BREACH_BLOCKS];
		Set<Long> seen = new HashSet<Long>(32);
		cxArr[0] = bx; cyArr[0] = by; czArr[0] = bz;
		seen.add(Long.valueOf(packPos(bx, by, bz)));
		int cHead = 0, cTail = 1;

		while(cHead < cTail && cTail < MAX_BREACH_BLOCKS) {
			int ux = cxArr[cHead], uy = cyArr[cHead], uz = czArr[cHead];
			cHead++;
			for(int p = 0; p < pdCount && cTail < MAX_BREACH_BLOCKS; p++) {
				int vx = ux + planeDirs[p][0];
				int vy = uy + planeDirs[p][1];
				int vz = uz + planeDirs[p][2];
				if(vy <= 1 || vy >= 253) continue;
				if(Math.abs(vx - bx) + Math.abs(vy - by) + Math.abs(vz - bz) > 4) continue;
				long pk = packPos(vx, vy, vz);
				if(seen.contains(Long.valueOf(pk))) continue;
				if(checkCellCached(world, vx, vy, vz, chunkRef, chunkPos) != CELL_OPEN) continue;
				// 要求穿越方向两侧均非实心墙体，确保该格确实是穿透墙面/屋顶的洞口而非贴在墙外的空气
				if(checkCellCached(world, vx - sdx, vy - sdy, vz - sdz, chunkRef, chunkPos) != CELL_OPEN) continue;
				if(checkCellCached(world, vx + sdx, vy + sdy, vz + sdz, chunkRef, chunkPos) != CELL_OPEN) continue;
				// 仅在缺口平面 4 邻格中统计框体接触数，防止沿屋顶/墙面平行方向无限蔓延
				int inPlaneAdj = 0;
				for(int q = 0; q < pdCount; q++) {
					if(checkCellCached(world, vx + planeDirs[q][0], vy + planeDirs[q][1], vz + planeDirs[q][2],
							chunkRef, chunkPos) == CELL_BARRIER) {
						inPlaneAdj++;
					}
				}
				if(inPlaneAdj < 1) continue;
				seen.add(Long.valueOf(pk));
				cxArr[cTail] = vx;
				cyArr[cTail] = vy;
				czArr[cTail] = vz;
				cTail++;
			}
		}

		int[] flat = new int[cTail * 3];
		for(int i = 0; i < cTail; i++) {
			flat[i * 3]     = cxArr[i];
			flat[i * 3 + 1] = cyArr[i];
			flat[i * 3 + 2] = czArr[i];
		}
		return new SealResult(false, CleanCellVolume.EMPTY, bx, by, bz, flat);
	}
}
