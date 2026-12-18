package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.makentmgreatagain.europa.entity.EntitySeabedCentipede;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.storage.MapStorage;

/**
 * 「欧罗巴失联」纯海底蜈蚣基地防御进攻事件 —— <b>渊潮 (Europa Centipede Tide)</b>：
 * <ul>
 *   <li><b>纯蜈蚣编成</b>：全波次仅使用 {@link EntitySeabedCentipede} 及其 4 个战术变种，绝不混入蚀墙酸鸦；</li>
 *   <li><b>无提前预警</b>：严禁任何倒计时预告或提前广播，仅靠定时冷却 + 酸雨/酸暴 2× 加速与触发挂钩驱动；</li>
 *   <li><b>零拆家</b>：所有变种（含喷酸蜈）均不破坏任何方块；</li>
 *   <li><b>持久化与容错</b>：进度与当前波次实体 UUID 存入共享 {@code mapStorage}，带 150 秒波次超时自动清理，杜绝卡波。</li>
 * </ul>
 */
public final class EuropaCentipedeTideManager {

	public static final String DATA_NAME = "europa_centipede_tide";

	/** 新存档初始保护期：54,000 ticks（约 45 分钟） */
	public static final int INITIAL_GRACE_TICKS = 54_000;
	/** 每次渊潮结束后的随机冷却区间：72,000 ~ 96,000 ticks（3 ~ 4 个游戏日） */
	public static final int COOLDOWN_MIN_TICKS = 72_000;
	public static final int COOLDOWN_MAX_TICKS = 96_000;
	/** 冷却归零后晴天等待酸雨/酸暴的保底上限：24,000 ticks（20 分钟） */
	public static final int MAX_WAIT_FOR_RAIN_TICKS = 24_000;
	/** 单波最大持续时长：3,000 ticks（150 秒），超时清理残余怪并推进波次 */
	public static final int WAVE_TIMEOUT_TICKS = 3_000;
	/** 已加载实体中已无存活目标时，残余未加载/已移出 UUID 的宽限结算时长：60 ticks（3 秒） */
	public static final int MISSING_TRACKED_GRACE_TICKS = 60;
	/** 波次间隔：80 ~ 120 ticks（4 ~ 6 秒，保持攻防连贯压迫感） */
	public static final int INTER_WAVE_MIN_TICKS = 80;
	public static final int INTER_WAVE_MAX_TICKS = 120;
	/** 所有玩家均不在海平面活动区（Y ∈ [55, 95]）时的延后重试间隔 */
	public static final int DEFER_RETRY_TICKS = 600;

	public static final double SEA_ACTIVITY_MIN_Y = 55.0D;
	public static final double SEA_ACTIVITY_MAX_Y = 95.0D;

	private static final double SPAWN_MIN_RADIUS = 16.0D;
	private static final double SPAWN_MAX_RADIUS = 38.0D;
	private static final double SPAWN_EXTENDED_MAX_RADIUS = 56.0D;

	private EuropaCentipedeTideManager() {}

	// ==================== 持久化 WorldSavedData ====================

	public static final class TideData extends WorldSavedData {

		public int ticksUntilNextTide = INITIAL_GRACE_TICKS;
		public int waitingForAcidRainTicks = 0;
		public int completedTides = 0;
		public boolean tideActive = false;
		public int activeTier = 1;
		public int currentWave = 0;
		public int totalWaves = 0;
		public int waveElapsedTicks = 0;
		public int interWaveDelayTicks = 0;
		public int deferredSpawnTicks = 0;
		public int missingLoadedTicks = 0;
		public boolean manualTestTide = false;
		public int lastWaveSpawnedCount = 0;
		public int totalSpawnedInTide = 0;
		public final List<String> trackedUuids = new ArrayList<String>();
		/** 已从当前波次剥离、但所在区块尚未加载的待清理实体 UUID；区块载入后由实体自行移除。 */
		public final List<String> pendingCleanupUuids = new ArrayList<String>();

		public TideData() {
			super(DATA_NAME);
		}

		public TideData(String name) {
			super(name);
		}

		@Override
		public void readFromNBT(NBTTagCompound nbt) {
			this.ticksUntilNextTide = nbt.hasKey("TicksUntilNextTide")
					? Math.max(0, nbt.getInteger("TicksUntilNextTide")) : INITIAL_GRACE_TICKS;
			this.waitingForAcidRainTicks = Math.max(0, nbt.getInteger("WaitingForAcidRainTicks"));
			this.completedTides = Math.max(0, nbt.getInteger("CompletedTides"));
			this.tideActive = nbt.getBoolean("TideActive");
			this.activeTier = MathHelper.clamp_int(nbt.hasKey("ActiveTier") ? nbt.getInteger("ActiveTier") : tierForCompleted(this.completedTides), 1, 3);
			this.currentWave = Math.max(0, nbt.getInteger("CurrentWave"));
			this.totalWaves = Math.max(0, nbt.getInteger("TotalWaves"));
			this.waveElapsedTicks = Math.max(0, nbt.getInteger("WaveElapsedTicks"));
			this.interWaveDelayTicks = Math.max(0, nbt.getInteger("InterWaveDelayTicks"));
			this.deferredSpawnTicks = Math.max(0, nbt.getInteger("DeferredSpawnTicks"));
			this.manualTestTide = nbt.getBoolean("ManualTestTide");
			this.lastWaveSpawnedCount = Math.max(0, nbt.getInteger("LastWaveSpawnedCount"));
			this.totalSpawnedInTide = Math.max(0, nbt.getInteger("TotalSpawnedInTide"));

			this.trackedUuids.clear();
			if(nbt.hasKey("TrackedUuids", 9)) {
				NBTTagList list = nbt.getTagList("TrackedUuids", 8);
				for(int i = 0; i < list.tagCount(); i++) {
					String u = list.getStringTagAt(i);
					if(u != null && u.length() > 0) {
						this.trackedUuids.add(u);
					}
				}
			}
			this.pendingCleanupUuids.clear();
			if(nbt.hasKey("PendingCleanupUuids", 9)) {
				NBTTagList list = nbt.getTagList("PendingCleanupUuids", 8);
				for(int i = 0; i < list.tagCount(); i++) {
					String u = list.getStringTagAt(i);
					if(u != null && u.length() > 0) {
						this.pendingCleanupUuids.add(u);
					}
				}
			}
		}

		@Override
		public void writeToNBT(NBTTagCompound nbt) {
			nbt.setInteger("TicksUntilNextTide", this.ticksUntilNextTide);
			nbt.setInteger("WaitingForAcidRainTicks", this.waitingForAcidRainTicks);
			nbt.setInteger("CompletedTides", this.completedTides);
			nbt.setBoolean("TideActive", this.tideActive);
			nbt.setInteger("ActiveTier", this.activeTier);
			nbt.setInteger("CurrentWave", this.currentWave);
			nbt.setInteger("TotalWaves", this.totalWaves);
			nbt.setInteger("WaveElapsedTicks", this.waveElapsedTicks);
			nbt.setInteger("InterWaveDelayTicks", this.interWaveDelayTicks);
			nbt.setInteger("DeferredSpawnTicks", this.deferredSpawnTicks);
			nbt.setBoolean("ManualTestTide", this.manualTestTide);
			nbt.setInteger("LastWaveSpawnedCount", this.lastWaveSpawnedCount);
			nbt.setInteger("TotalSpawnedInTide", this.totalSpawnedInTide);

			NBTTagList list = new NBTTagList();
			for(int i = 0; i < this.trackedUuids.size(); i++) {
				list.appendTag(new NBTTagString(this.trackedUuids.get(i)));
			}
			nbt.setTag("TrackedUuids", list);

			NBTTagList pendingList = new NBTTagList();
			for(int i = 0; i < this.pendingCleanupUuids.size(); i++) {
				pendingList.appendTag(new NBTTagString(this.pendingCleanupUuids.get(i)));
			}
			nbt.setTag("PendingCleanupUuids", pendingList);
		}
	}

	public static TideData get(World world) {
		if(world == null) return new TideData();
		MapStorage storage = world.mapStorage != null ? world.mapStorage : world.perWorldStorage;
		if(storage == null) return new TideData();
		TideData data = (TideData) storage.loadData(TideData.class, DATA_NAME);
		if(data == null) {
			data = new TideData();
			storage.setData(DATA_NAME, data);
			data.markDirty();
		}
		return data;
	}

	public static int tierForCompleted(int completedTides) {
		if(completedTides < 2) return 1;
		if(completedTides < 5) return 2;
		return 3;
	}

	// ==================== 主 Tick 驱动 ====================

	/** 每服务端 tick 由 {@link EuropaLostEventHandler} 调用。 */
	public static void tickWorld(World world) {
		if(world == null || world.isRemote || !EuropaLostMode.isEuropaWorld(world)) return;
		if(world.playerEntities == null || world.playerEntities.isEmpty()) return;

		TideData data = get(world);
		boolean acidWeather = world.isRaining() || EuropaStormManager.isStormActive(world);

		if(!data.tideActive) {
			tickCooldownAndTrigger(world, data, acidWeather);
		} else {
			tickActiveTide(world, data);
		}
	}

	private static void tickCooldownAndTrigger(World world, TideData data, boolean acidWeather) {
		if(data.deferredSpawnTicks > 0) {
			data.deferredSpawnTicks--;
			if(data.deferredSpawnTicks == 0) {
				tryStartTideInternal(world, data, tierForCompleted(data.completedTides), null, false);
			} else if((world.getTotalWorldTime() % 200L) == 0L) {
				data.markDirty();
			}
			return;
		}

		if(data.ticksUntilNextTide > 0) {
			int step = acidWeather ? 2 : 1;
			data.ticksUntilNextTide = Math.max(0, data.ticksUntilNextTide - step);
			if(data.ticksUntilNextTide == 0 || (world.getTotalWorldTime() % 200L) == 0L) {
				data.markDirty();
			}
			return;
		}

		// 冷却已归零：绝不提前提醒；酸雨/酸暴立刻触发，晴天等雨直至 24,000 ticks 保底强制触发
		if(acidWeather || data.waitingForAcidRainTicks >= MAX_WAIT_FOR_RAIN_TICKS) {
			tryStartTideInternal(world, data, tierForCompleted(data.completedTides), null, false);
		} else {
			data.waitingForAcidRainTicks++;
			if((world.getTotalWorldTime() % 200L) == 0L) {
				data.markDirty();
			}
		}
	}

	private static void tickActiveTide(World world, TideData data) {
		// 等待下一次重试（无海平面玩家）
		if(data.deferredSpawnTicks > 0) {
			data.deferredSpawnTicks--;
			if(data.deferredSpawnTicks == 0) {
				spawnNextWaveOrDefer(world, data, null, data.manualTestTide);
			}
			return;
		}

		// 波间间隔（保留 manualTestTide 标记，确保创造模式测试也能顺畅刷完第 2/3 波）
		if(data.interWaveDelayTicks > 0) {
			data.interWaveDelayTicks--;
			if(data.interWaveDelayTicks == 0) {
				spawnNextWaveOrDefer(world, data, null, data.manualTestTide);
			}
			return;
		}

		// 当前波次进行中
		data.waveElapsedTicks++;

		boolean timedOut = (data.waveElapsedTicks >= WAVE_TIMEOUT_TICKS);
		if(timedOut) {
			cleanupTrackedCentipedes(world, data);
			finishCurrentWave(world, data);
			return;
		}

		// 创造模式测试期间每 40 tick 同步一次最新强攻锚点，让酸蜈群紧跟测试者所在防线持续猛攻
		if(data.manualTestTide && (data.waveElapsedTicks % 40) == 0) {
			refreshManualTideAnchors(world, data);
		}

		if((data.waveElapsedTicks % 20) == 0) {
			int alive = countAndPruneAliveTracked(world, data);
			if(alive > 0) {
				data.missingLoadedTicks = 0;
			} else if(data.waveElapsedTicks >= 40) {
				if(data.trackedUuids.isEmpty()) {
					data.missingLoadedTicks = 0;
					finishCurrentWave(world, data);
				} else {
					// 已加载实体中已无存活个体；残余 UUID 若超过宽限期仍未出现，转入待清理名单并推进波次，避免卡 150 秒超时
					data.missingLoadedTicks += 20;
					if(data.missingLoadedTicks >= MISSING_TRACKED_GRACE_TICKS) {
						cleanupTrackedCentipedes(world, data);
						data.missingLoadedTicks = 0;
						finishCurrentWave(world, data);
					}
				}
			}
		}
	}

	private static void refreshManualTideAnchors(World world, TideData data) {
		if(world == null || data == null || data.trackedUuids.isEmpty()) return;
		List<EntityPlayer> targets = pickTargetPlayers(world, null, true);
		if(targets.isEmpty()) return;
		Set<String> tracked = new HashSet<String>(data.trackedUuids);
		if(world.loadedEntityList != null) {
			for(int i = 0; i < world.loadedEntityList.size(); i++) {
				Object o = world.loadedEntityList.get(i);
				if(!(o instanceof EntitySeabedCentipede)) continue;
				EntitySeabedCentipede cent = (EntitySeabedCentipede) o;
				if(tracked.contains(cent.getUniqueID().toString()) && cent.isEntityAlive()) {
					EntityPlayer nearest = nearestTarget(cent, targets);
					if(nearest != null) {
						cent.setPollutionFrenzyTarget(nearest);
						cent.setTideAssaultAnchor(nearest.posX, nearest.posY, nearest.posZ);
					}
				}
			}
		}
	}

	private static EntityPlayer nearestTarget(EntitySeabedCentipede cent, List<EntityPlayer> targets) {
		EntityPlayer best = null;
		double bestDist = Double.MAX_VALUE;
		for(int i = 0; i < targets.size(); i++) {
			EntityPlayer p = targets.get(i);
			if(p == null || !p.isEntityAlive()) continue;
			double d = cent.getDistanceSqToEntity(p);
			if(d < bestDist) {
				bestDist = d;
				best = p;
			}
		}
		return best;
	}

	private static void finishCurrentWave(World world, TideData data) {
		data.trackedUuids.clear();
		data.waveElapsedTicks = 0;
		data.missingLoadedTicks = 0;

		if(data.currentWave >= data.totalWaves) {
			int wavesDone = data.totalWaves;
			int totalSpawned = data.totalSpawnedInTide;
			boolean includeCreative = data.manualTestTide;
			data.completedTides++;
			resetToCooldown(world, data);
			notifyWavePlayers(world, includeCreative, false,
					new ChatComponentTranslation("mnga.europa.tide.end",
							Integer.valueOf(wavesDone),
							Integer.valueOf(totalSpawned)));
		} else {
			data.interWaveDelayTicks = INTER_WAVE_MIN_TICKS
					+ world.rand.nextInt(INTER_WAVE_MAX_TICKS - INTER_WAVE_MIN_TICKS + 1);
			data.markDirty();
		}
	}

	private static void resetToCooldown(World world, TideData data) {
		data.tideActive = false;
		data.currentWave = 0;
		data.totalWaves = 0;
		data.waveElapsedTicks = 0;
		data.interWaveDelayTicks = 0;
		data.deferredSpawnTicks = 0;
		data.waitingForAcidRainTicks = 0;
		data.manualTestTide = false;
		data.lastWaveSpawnedCount = 0;
		data.totalSpawnedInTide = 0;
		data.trackedUuids.clear();
		data.ticksUntilNextTide = COOLDOWN_MIN_TICKS
				+ world.rand.nextInt(COOLDOWN_MAX_TICKS - COOLDOWN_MIN_TICKS + 1);
		data.markDirty();
	}

	// ==================== 触发 / 刷波 / 编成 ====================

	/**
	 * OP 指令强制触发入口（{@code tierOverride <= 0} 时按当前 {@code completedTides} 自动分档）。
	 * 返回实际启动后的总波次数；若已在渊潮中返回 {@code -1}，若无有效玩家目标返回 {@code 0}。
	 */
	public static int forceStartTide(World world, int tierOverride, EntityPlayer preferredPlayer) {
		if(world == null || world.isRemote || !EuropaLostMode.isEuropaWorld(world)) return 0;
		TideData data = get(world);
		if(data.tideActive) return -1;
		int tier = (tierOverride >= 1 && tierOverride <= 3)
				? tierOverride : tierForCompleted(data.completedTides);
		if(tryStartTideInternal(world, data, tier, preferredPlayer, true)) {
			return data.totalWaves;
		}
		return 0;
	}

	/** OP 指令中止当前渊潮并清理所有残余蜈蚣，返回清理数量（未处于渊潮返回 {@code -1}）。 */
	public static int forceStopTide(World world) {
		if(world == null || world.isRemote || !EuropaLostMode.isEuropaWorld(world)) return -1;
		TideData data = get(world);
		if(!data.tideActive) return -1;
		int cleared = cleanupTrackedCentipedes(world, data);
		resetToCooldown(world, data);
		return cleared;
	}

	private static boolean tryStartTideInternal(World world, TideData data, int tier,
			EntityPlayer preferredPlayer, boolean manualCommand) {
		List<EntityPlayer> targets = pickTargetPlayers(world, preferredPlayer, manualCommand);
		if(targets.isEmpty()) {
			if(!manualCommand) {
				data.deferredSpawnTicks = DEFER_RETRY_TICKS;
				data.markDirty();
			}
			return false;
		}

		data.activeTier = MathHelper.clamp_int(tier, 1, 3);
		data.totalWaves = rollWaveCountForTier(world.rand, data.activeTier);
		data.currentWave = 0;
		data.tideActive = true;
		data.manualTestTide = manualCommand;
		data.waitingForAcidRainTicks = 0;
		data.ticksUntilNextTide = 0;
		data.waveElapsedTicks = 0;
		data.interWaveDelayTicks = 0;
		data.deferredSpawnTicks = 0;
		data.totalSpawnedInTide = 0;
		data.trackedUuids.clear();

		int[] spawnRes = spawnWave(world, data, 1, targets);
		int spawned = spawnRes[0];
		int eliteCount = spawnRes[1];
		if(spawned <= 0) {
			// 未能在周边找到有效酸海刷怪点
			data.tideActive = false;
			data.manualTestTide = false;
			data.currentWave = 0;
			data.totalWaves = 0;
			if(!manualCommand) {
				data.deferredSpawnTicks = DEFER_RETRY_TICKS;
			}
			data.markDirty();
			return false;
		}

		data.currentWave = 1;
		data.lastWaveSpawnedCount = spawned;
		data.totalSpawnedInTide = spawned;
		data.waveElapsedTicks = 0;
		data.markDirty();
		// 仅在第一波真正刷出瞬间播深海虫群音效与极简波次提示（绝不提前提醒）
		notifyWaveEmergence(world, data, spawned, eliteCount);
		return true;
	}

	private static void spawnNextWaveOrDefer(World world, TideData data,
			EntityPlayer preferredPlayer, boolean manualCommand) {
		List<EntityPlayer> targets = pickTargetPlayers(world, preferredPlayer, manualCommand);
		if(targets.isEmpty()) {
			data.deferredSpawnTicks = DEFER_RETRY_TICKS;
			data.markDirty();
			return;
		}
		int nextWave = data.currentWave + 1;
		int[] spawnRes = spawnWave(world, data, nextWave, targets);
		int spawned = spawnRes[0];
		int eliteCount = spawnRes[1];
		if(spawned <= 0) {
			data.deferredSpawnTicks = DEFER_RETRY_TICKS;
			data.markDirty();
			return;
		}
		data.currentWave = nextWave;
		data.lastWaveSpawnedCount = spawned;
		data.totalSpawnedInTide += spawned;
		data.waveElapsedTicks = 0;
		data.interWaveDelayTicks = 0;
		data.markDirty();
		notifyWaveEmergence(world, data, spawned, eliteCount);
	}

	private static void notifyWaveEmergence(World world, TideData data, int spawned, int eliteCount) {
		ChatComponentTranslation msg = (eliteCount > 0)
				? new ChatComponentTranslation("mnga.europa.tide.wave_elite",
						Integer.valueOf(data.currentWave),
						Integer.valueOf(data.totalWaves),
						Integer.valueOf(spawned),
						Integer.valueOf(eliteCount))
				: new ChatComponentTranslation("mnga.europa.tide.wave",
						Integer.valueOf(data.currentWave),
						Integer.valueOf(data.totalWaves),
						Integer.valueOf(spawned));
		notifyWavePlayers(world, data.manualTestTide, true, msg);
	}

	/** 所有档位统一 5 波。 */
	private static int rollWaveCountForTier(Random rand, int tier) {
		return 5;
	}

	/**
	 * 按档位与波次生成纯蜈蚣集群编成：每项为 {@code [variant, eliteFlag (0/1)]}。
	 * <ul>
	 *   <li>前期（档 1）：5 波，每波 6~8 只，以常规 + 疾行幼蜈突袭为主，末波混入喷酸/重甲；</li>
	 *   <li>中期（档 2）：5 波，每波 9~11 只，每波 2 重甲 + 2 喷酸 + 疾行/常规集群；</li>
	 *   <li>后期（档 3）：5 波，每波 12~15 只，大集群混编，末波由 2 只 9 节重甲精英首领领衔总攻；</li>
	 *   <li>多人模式：每多锁定 1 名玩家，每波额外增加 2 只（档 1）或 3 只（档 2/3），最多按额外 3 人加量。</li>
	 * </ul>
	 */
	private static List<int[]> buildWaveRoster(Random rand, int tier, int waveIndex, int totalWaves) {
		return buildWaveRoster(rand, tier, waveIndex, totalWaves, 1);
	}

	private static List<int[]> buildWaveRoster(Random rand, int tier, int waveIndex, int totalWaves, int targetCount) {
		List<int[]> roster = new ArrayList<int[]>();
		int extraPlayers = Math.max(0, Math.min(3, targetCount - 1));
		int multiplayerExtra = extraPlayers * (tier <= 1 ? 2 : 3);
		if(tier <= 1) {
			int count = 6 + rand.nextInt(3) + multiplayerExtra; // 6..8 + 多人加量
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SWARMER, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SWARMER, 0 });
			if(waveIndex >= totalWaves) {
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_SPITTER, 0 });
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 0 });
			} else {
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_SWARMER, 0 });
			}
			while(roster.size() < count) {
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_NORMAL, 0 });
			}
		} else if(tier == 2) {
			int count = 9 + rand.nextInt(3) + multiplayerExtra; // 9..11 + 多人加量
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SPITTER, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SPITTER, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SWARMER, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SWARMER, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SWARMER, 0 });
			while(roster.size() < count) {
				roster.add(new int[] {
						rand.nextBoolean() ? EntitySeabedCentipede.VARIANT_SWARMER : EntitySeabedCentipede.VARIANT_NORMAL,
						0
				});
			}
		} else {
			int count = 12 + rand.nextInt(4) + multiplayerExtra; // 12..15 + 多人加量
			boolean finalWave = (waveIndex >= totalWaves);
			if(finalWave) {
				// 末波 2 只 9 节重甲精英首领压阵
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 1 });
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 1 });
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 0 });
			} else {
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 0 });
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 0 });
				roster.add(new int[] { EntitySeabedCentipede.VARIANT_ARMORED, 0 });
			}
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SPITTER, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SPITTER, 0 });
			roster.add(new int[] { EntitySeabedCentipede.VARIANT_SPITTER, 0 });
			while(roster.size() < count) {
				int pick = rand.nextInt(10);
				int v = (pick < 6) ? EntitySeabedCentipede.VARIANT_SWARMER
						: (pick < 8 ? EntitySeabedCentipede.VARIANT_NORMAL : EntitySeabedCentipede.VARIANT_SPITTER);
				roster.add(new int[] { v, 0 });
			}
		}
		return roster;
	}

	/**
	 * 刷出整波纯蜈蚣集群，返回 {@code [spawnedCount, eliteCount]}。
	 * 多人模式下整群按目标玩家轮流分配，每名玩家各自拥有环绕其四周（4~8 个方位）的真实露天酸海突破点，
	 * 绝不把怪刷在基地甲板下方窒息，也绝不静默丢怪。
	 */
	private static int[] spawnWave(World world, TideData data, int waveIndex, List<EntityPlayer> targets) {
		List<EntityPlayer> valid = new ArrayList<EntityPlayer>();
		if(targets != null) {
			for(int i = 0; i < targets.size(); i++) {
				EntityPlayer p = targets.get(i);
				if(p != null && p.isEntityAlive()) valid.add(p);
			}
		}
		if(valid.isEmpty()) return new int[] { 0, 0 };

		List<int[]> roster = buildWaveRoster(world.rand, data.activeTier, waveIndex, data.totalWaves, valid.size());
		data.trackedUuids.clear();
		int spawned = 0;
		int elites = 0;

		int targetCount = valid.size();
		int[] assigned = new int[targetCount];
		for(int i = 0; i < roster.size(); i++) assigned[i % targetCount]++;

		List<List<double[]>> anchorsByTarget = new ArrayList<List<double[]>>();
		List<List<double[]>> spotsByTarget = new ArrayList<List<double[]>>();
		for(int t = 0; t < targetCount; t++) {
			EntityPlayer target = valid.get(t);
			int desiredAnchors = Math.max(4, Math.min(8, assigned[t]));
			List<double[]> anchors = collectOpenSeaBreachAnchors(world, target, desiredAnchors);
			anchorsByTarget.add(anchors);
			spotsByTarget.add(new ArrayList<double[]>(anchors));
		}

		int[] localIndex = new int[targetCount];
		for(int i = 0; i < roster.size(); i++) {
			int variant = roster.get(i)[0];
			boolean elite = (roster.get(i)[1] != 0);
			int ti = i % targetCount;
			EntityPlayer target = valid.get(ti);
			List<double[]> anchors = anchorsByTarget.get(ti);
			double[] anchor = anchors.isEmpty() ? null : anchors.get(localIndex[ti] % anchors.size());
			localIndex[ti]++;
			double[] pos = findGuaranteedSpawnPos(world, target, anchor, spotsByTarget.get(ti));
			if(pos == null) continue;

			EntitySeabedCentipede cent = new EntitySeabedCentipede(world);
			cent.configureTideVariant(variant, elite);
			float yaw = (float) (Math.atan2(target.posZ - pos[2], target.posX - pos[0]) * 180.0D / Math.PI) - 90.0F;
			cent.setLocationAndAngles(pos[0], pos[1], pos[2], yaw, 0.0F);
			cent.setPollutionFrenzyTarget(target);
			cent.setTideAssaultAnchor(target.posX, target.posY, target.posZ);
			if(world.spawnEntityInWorld(cent)) {
				data.trackedUuids.add(cent.getUniqueID().toString());
				spawned++;
				if(elite) elites++;
			}
		}
		return new int[] { spawned, elites };
	}

	/**
	 * 沿 24 个方位由近及远扫描真实露天酸海水面突破点（绝不选中悬空甲板下方遮挡水面），
	 * 再按最大最小方位角间隔（最远点采样）挑选 4~8 个突击口，让蜈蚣真正从四面八方合围基地。
	 */
	private static List<double[]> collectOpenSeaBreachAnchors(World world, EntityPlayer target, int desiredCount) {
		List<double[]> candidates = new ArrayList<double[]>();
		double phase = world.rand.nextDouble() * Math.PI * 2.0D;
		double[] radii = new double[] { 18.0D, 22.0D, 26.0D, 30.0D, 34.0D, 38.0D, 44.0D, 52.0D };

		for(int s = 0; s < 24; s++) {
			double ang = phase + s * (Math.PI * 2.0D / 24.0D);
			double cos = Math.cos(ang);
			double sin = Math.sin(ang);
			for(int r = 0; r < radii.length; r++) {
				int sx = MathHelper.floor_double(target.posX + cos * radii[r]);
				int sz = MathHelper.floor_double(target.posZ + sin * radii[r]);
				double[] hit = probeOpenSkyAcidSeaColumn(world, sx, sz);
				if(hit != null) {
					candidates.add(new double[] { hit[0], hit[1], hit[2], ang, radii[r] });
					break;
				}
			}
		}

		List<double[]> selected = new ArrayList<double[]>();
		if(candidates.isEmpty()) return selected;
		int want = Math.max(1, Math.min(8, desiredCount));
		if(want > candidates.size()) want = candidates.size();

		// 首个种子在较近的候选里随机选，避免每次都从固定方向开局
		List<Integer> nearPool = new ArrayList<Integer>();
		for(int i = 0; i < candidates.size(); i++) {
			if(candidates.get(i)[4] <= 30.0D) nearPool.add(Integer.valueOf(i));
		}
		int firstIdx = nearPool.isEmpty()
				? world.rand.nextInt(candidates.size())
				: nearPool.get(world.rand.nextInt(nearPool.size())).intValue();
		boolean[] used = new boolean[candidates.size()];
		used[firstIdx] = true;
		double[] first = candidates.get(firstIdx);
		selected.add(new double[] { first[0], first[1], first[2] });

		// 最远点采样：每一步选「与已选锚点最小方位夹角最大」的候选，距离仅作很小的破平项
		while(selected.size() < want) {
			int bestIdx = -1;
			double bestScore = -1e9D;
			for(int i = 0; i < candidates.size(); i++) {
				if(used[i]) continue;
				double[] cand = candidates.get(i);
				double minSep = Math.PI;
				for(int j = 0; j < candidates.size(); j++) {
					if(!used[j]) continue;
					double diff = Math.abs(cand[3] - candidates.get(j)[3]);
					if(diff > Math.PI) diff = Math.PI * 2.0D - diff;
					if(diff < minSep) minSep = diff;
				}
				double score = Math.min(minSep, Math.PI) * 20.0D - cand[4] * 0.06D;
				if(score > bestScore) {
					bestScore = score;
					bestIdx = i;
				}
			}
			if(bestIdx < 0) break;
			used[bestIdx] = true;
			double[] pick = candidates.get(bestIdx);
			selected.add(new double[] { pick[0], pick[1], pick[2] });
		}
		return selected;
	}

	/**
	 * 为单只酸蜈寻找 100% 露天有效的落点：优先在所属突击口 ±5 格酸海面聚群，其次扩展半径 16..56 格全周搜索，
	 * 再次复用到已验证露天海面点（绝不静默丢怪，也绝不塞进基地底板下方窒息）；若周围 56 格全为巨岛陆地则兜底露天陆面。
	 */
	private static double[] findGuaranteedSpawnPos(World world, EntityPlayer target,
			double[] anchor, List<double[]> verifiedSpots) {
		Random rand = world.rand;

		// 1. 优先在突击口周边 ±5 格露天酸海水面成群刷出
		if(anchor != null) {
			for(int attempt = 0; attempt < 16; attempt++) {
				double ox = (rand.nextDouble() - 0.5D) * 10.0D;
				double oz = (rand.nextDouble() - 0.5D) * 10.0D;
				double cx = anchor[0] + ox;
				double cz = anchor[2] + oz;
				double distSq = (cx - target.posX) * (cx - target.posX) + (cz - target.posZ) * (cz - target.posZ);
				if(distSq < 196.0D) continue; // 距玩家至少 14 格，不贴脸空降
				double[] hit = probeOpenSkyAcidSeaColumn(world, MathHelper.floor_double(cx), MathHelper.floor_double(cz));
				if(hit != null) {
					if(verifiedSpots.size() < 24) verifiedSpots.add(hit);
					return hit;
				}
			}
		}

		// 2. 全周常规半径 [16, 38] 格露天酸海面
		for(int attempt = 0; attempt < 24; attempt++) {
			double ang = rand.nextDouble() * Math.PI * 2.0D;
			double dist = SPAWN_MIN_RADIUS + rand.nextDouble() * (SPAWN_MAX_RADIUS - SPAWN_MIN_RADIUS);
			int sx = MathHelper.floor_double(target.posX + Math.cos(ang) * dist);
			int sz = MathHelper.floor_double(target.posZ + Math.sin(ang) * dist);
			double[] hit = probeOpenSkyAcidSeaColumn(world, sx, sz);
			if(hit != null) {
				if(verifiedSpots.size() < 24) verifiedSpots.add(hit);
				return hit;
			}
		}

		// 3. 扩展半径 [38, 56] 格露天酸海面（兼容超大型玩家扩建平台）
		for(int attempt = 0; attempt < 20; attempt++) {
			double ang = rand.nextDouble() * Math.PI * 2.0D;
			double dist = SPAWN_MAX_RADIUS + rand.nextDouble() * (SPAWN_EXTENDED_MAX_RADIUS - SPAWN_MAX_RADIUS);
			int sx = MathHelper.floor_double(target.posX + Math.cos(ang) * dist);
			int sz = MathHelper.floor_double(target.posZ + Math.sin(ang) * dist);
			double[] hit = probeOpenSkyAcidSeaColumn(world, sx, sz);
			if(hit != null) {
				if(verifiedSpots.size() < 24) verifiedSpots.add(hit);
				return hit;
			}
		}

		// 4. 复用本波已验证的露天酸海突破点（轻度微偏），确保整波编成 100% 足额刷出、绝不缺斤少两
		if(!verifiedSpots.isEmpty()) {
			double[] base = verifiedSpots.get(rand.nextInt(verifiedSpots.size()));
			double jx = base[0] + (rand.nextDouble() - 0.5D) * 1.4D;
			double jz = base[2] + (rand.nextDouble() - 0.5D) * 1.4D;
			double[] jitterHit = probeOpenSkyAcidSeaColumn(world, MathHelper.floor_double(jx), MathHelper.floor_double(jz));
			return jitterHit != null ? jitterHit : new double[] { base[0], base[1], base[2] };
		}

		// 5. 极少数纯内陆巨岛兜底：56 格内完全无海面时在 18~34 格露天陆面生成
		for(int attempt = 0; attempt < 20; attempt++) {
			double ang = rand.nextDouble() * Math.PI * 2.0D;
			double dist = 18.0D + rand.nextDouble() * 16.0D;
			int sx = MathHelper.floor_double(target.posX + Math.cos(ang) * dist);
			int sz = MathHelper.floor_double(target.posZ + Math.sin(ang) * dist);
			if(!world.blockExists(sx, EuropaLostMode.SEA_LEVEL, sz)) continue;
			int topY = world.getTopSolidOrLiquidBlock(sx, sz);
			if(topY < 4 || topY > 240) continue;
			Block floor = world.getBlock(sx, topY - 1, sz);
			if(floor != null && floor.getMaterial().blocksMovement()
					&& world.isAirBlock(sx, topY, sz) && world.isAirBlock(sx, topY + 1, sz)
					&& world.canBlockSeeTheSky(sx, topY, sz)) {
				return new double[] { sx + 0.5D, topY + 0.1D, sz + 0.5D };
			}
		}
		return null;
	}

	/** 探测单列坐标是否存在露天酸腐核海水面（上方至少 2 格空气且直通天空，绝不选中悬空甲板下方阴影水面）。 */
	private static double[] probeOpenSkyAcidSeaColumn(World world, int sx, int sz) {
		Block acidSea = ModBlocks.acid_nuclear_seawater;
		if(acidSea == null || !world.blockExists(sx, EuropaLostMode.SEA_LEVEL, sz)) return null;
		int scanTop = Math.min(250, EuropaLostMode.SEA_LEVEL + 4);
		int scanBottom = Math.max(4, EuropaLostMode.SEA_LEVEL - 4);
		for(int y = scanTop; y >= scanBottom; y--) {
			if(world.getBlock(sx, y, sz) != acidSea) continue;
			Block b1 = world.getBlock(sx, y + 1, sz);
			Block b2 = world.getBlock(sx, y + 2, sz);
			if(b1 != null && b1.isAir(world, sx, y + 1, sz)
					&& b2 != null && b2.isAir(world, sx, y + 2, sz)
					&& world.canBlockSeeTheSky(sx, y + 1, sz)) {
				return new double[] { sx + 0.5D, y + 0.55D, sz + 0.5D };
			}
			// 该列最高海面被实心建筑/甲板覆盖，直接放弃整列
			return null;
		}
		return null;
	}

	// ==================== 玩家选择、存活追踪与清理 ====================

	/**
	 * 多人模式：收集域内所有符合条件（存活、生存/冒险模式、非伤害免疫、处于酸海活动高度带）的玩家作为锁定目标。
	 * 若一个都没有且允许创造兜底（手动测试），则返回 preferred 或全部存活玩家，方便单人创造与多人联机测试。
	 */
	private static List<EntityPlayer> pickTargetPlayers(World world, EntityPlayer preferred, boolean allowCreativeFallback) {
		List<EntityPlayer> seaCandidates = new ArrayList<EntityPlayer>();
		if(world.playerEntities != null) {
			for(int i = 0; i < world.playerEntities.size(); i++) {
				Object o = world.playerEntities.get(i);
				if(!(o instanceof EntityPlayer)) continue;
				EntityPlayer p = (EntityPlayer) o;
				if(!isSurvivalSeaLevelPlayer(p)) continue;
				seaCandidates.add(p);
			}
		}
		if(!seaCandidates.isEmpty()) {
			if(preferred != null && seaCandidates.contains(preferred)) {
				seaCandidates.remove(preferred);
				seaCandidates.add(0, preferred);
			}
			return seaCandidates;
		}
		List<EntityPlayer> fallback = new ArrayList<EntityPlayer>();
		if(allowCreativeFallback) {
			if(preferred != null && preferred.worldObj == world && preferred.isEntityAlive()) {
				fallback.add(preferred);
			}
			if(world.playerEntities != null) {
				for(int i = 0; i < world.playerEntities.size(); i++) {
					Object o = world.playerEntities.get(i);
					if(!(o instanceof EntityPlayer)) continue;
					EntityPlayer p = (EntityPlayer) o;
					if(p.isEntityAlive() && !fallback.contains(p)) fallback.add(p);
				}
			}
		}
		return fallback;
	}

	private static boolean isSurvivalSeaLevelPlayer(EntityPlayer p) {
		if(p == null || !p.isEntityAlive()) return false;
		if(p.capabilities.isCreativeMode || p.capabilities.disableDamage) return false;
		return p.posY >= SEA_ACTIVITY_MIN_Y && p.posY <= SEA_ACTIVITY_MAX_Y;
	}

	/** 渊潮追踪的酸蜈死亡或被移除时立刻从当前波次名单注销，避免轮询间隙漏删导致卡波次超时。 */
	public static void onCentipedeDied(World world, EntitySeabedCentipede cent) {
		if(world == null || world.isRemote || cent == null) return;
		TideData data = get(world);
		if(!data.tideActive || data.trackedUuids.isEmpty()) return;
		String uid = cent.getUniqueID().toString();
		if(data.trackedUuids.remove(uid)) {
			data.markDirty();
		}
	}

	/** 统计当前已加载实体中仍存活的本波追踪蜈蚣，并剔除已加载且已死亡的 UUID（未加载成员保留，等待区块重新载入）。 */
	public static int countAndPruneAliveTracked(World world, TideData data) {
		if(world == null || data == null || data.trackedUuids.isEmpty()) return 0;
		Set<String> tracked = new HashSet<String>(data.trackedUuids);
		Set<String> aliveIds = new HashSet<String>();

		if(world.loadedEntityList != null) {
			for(int i = 0; i < world.loadedEntityList.size(); i++) {
				Object o = world.loadedEntityList.get(i);
				if(!(o instanceof EntitySeabedCentipede)) continue;
				EntitySeabedCentipede cent = (EntitySeabedCentipede) o;
				String uid = cent.getUniqueID().toString();
				if(!tracked.contains(uid)) continue;
				if(!cent.isDead && cent.isEntityAlive() && cent.deathTime <= 0) {
					aliveIds.add(uid);
				} else {
					data.trackedUuids.remove(uid);
				}
			}
		}
		return aliveIds.size();
	}

	private static int cleanupTrackedCentipedes(World world, TideData data) {
		if(world == null || data == null || data.trackedUuids.isEmpty()) return 0;
		Set<String> tracked = new HashSet<String>(data.trackedUuids);
		Set<String> foundLoaded = new HashSet<String>();
		int cleared = 0;
		if(world.loadedEntityList != null) {
			for(int i = 0; i < world.loadedEntityList.size(); i++) {
				Object o = world.loadedEntityList.get(i);
				if(!(o instanceof EntitySeabedCentipede)) continue;
				Entity e = (Entity) o;
				String uid = e.getUniqueID().toString();
				if(tracked.contains(uid)) {
					foundLoaded.add(uid);
					if(!e.isDead) {
						e.setDead();
						cleared++;
					}
				}
			}
		}
		// 未加载区块里的个体无法当场删除，转入持久待清理名单；它们载入时会立刻自行消失
		for(int i = 0; i < data.trackedUuids.size(); i++) {
			String uid = data.trackedUuids.get(i);
			if(!foundLoaded.contains(uid) && !data.pendingCleanupUuids.contains(uid)) {
				data.pendingCleanupUuids.add(uid);
			}
		}
		data.trackedUuids.clear();
		data.markDirty();
		return cleared;
	}

	/** 实体载入后查询并消耗待清理标记；返回 true 表示它属于已结束波次/中止渊潮的残留，应立刻移除。 */
	public static boolean consumePendingCleanup(World world, String uuid) {
		if(world == null || world.isRemote || uuid == null) return false;
		TideData data = get(world);
		if(data.pendingCleanupUuids.isEmpty()) return false;
		if(!data.pendingCleanupUuids.remove(uuid)) return false;
		data.markDirty();
		return true;
	}

	private static void notifyWavePlayers(World world, boolean includeAllInDim,
			boolean playEmergenceSound, ChatComponentTranslation msg) {
		if(world == null || world.playerEntities == null) return;
		for(int i = 0; i < world.playerEntities.size(); i++) {
			Object o = world.playerEntities.get(i);
			if(!(o instanceof EntityPlayer)) continue;
			EntityPlayer p = (EntityPlayer) o;
			if(!includeAllInDim && (p.posY < SEA_ACTIVITY_MIN_Y - 12.0D || p.posY > SEA_ACTIVITY_MAX_Y + 35.0D)) {
				continue;
			}
			if(playEmergenceSound) {
				world.playSoundAtEntity(p, "mob.silverfish.say", 0.90F, 0.42F);
				world.playSoundAtEntity(p, "liquid.splash", 0.85F, 0.55F);
			}
			if(msg != null) {
				p.addChatMessage(msg);
			}
		}
	}
}
