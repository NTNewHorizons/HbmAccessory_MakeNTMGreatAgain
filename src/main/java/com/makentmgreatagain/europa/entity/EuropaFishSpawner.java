package com.makentmgreatagain.europa.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.ModBlocks;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 欧罗巴失联原生海洋 & 大气生态生成器（仅在欧罗巴/Eeloo 维度生效）：
 * <ul>
 *   <li>常规每 40 tick 轻量维护：氟膜灯鳉（浅海成群）、硫囊蝠鲼（中深开阔海）、裂渊硝鳗（蓝洞深渊）、
 *       熔壳热液鱼（火山玄武岩周边）、渊底酸蜈（海床中立爬行）、氟羽酸鸥（高空盘旋与降落院子）；</li>
 *   <li>高污染蚀甲酸鸦来袭（每 5 分钟 = 6000 tick 判定一次）：周边高污染时，
 *       <b>33% 概率</b> 在玩家 <b>5 个区块外（80~92 格）</b> 的天空刷新 <b>4~7 只蚀甲酸鸦</b>；</li>
 *   <li>高污染渊底酸蜈暴怒潮（每 5 分钟 = 6000 tick 判定一次）：周边高污染时，
 *       <b>45% 概率</b> 触发一次海底暴怒（最多持续 <b>3 分钟</b>），约 <b>10 只/分钟</b>（每 ~6 秒 1 只）
 *       从玩家四周海底四面八方逐只爬出并攀墙围攻玩家。</li>
 * </ul>
 */
public class EuropaFishSpawner {

	private static final int CHECK_INTERVAL = 40;
	/** 高污染事件判定周期：5 分钟 = 6000 ticks */
	private static final long POLLUTION_RAID_INTERVAL = 6000L;
	/** 酸蜈暴怒潮最长持续时间：3 分钟 = 3600 ticks */
	private static final int CENTIPEDE_FRENZY_MAX_TICKS = 3600;
	/** 酸蜈暴怒潮单只间隔：~10 只/min = 6 秒 (120 ticks) */
	private static final int CENTIPEDE_FRENZY_SPAWN_INTERVAL = 120;
	private static final int MAX_FRENZY_CENTIPEDES_ALIVE = 12;
	private static final double SCAN_RADIUS = 72.0D;

	private static final int MAX_FLUOROFIN = 12;
	private static final int MAX_SULFUR_RAY = 4;
	private static final int MAX_NITROSYL_EEL = 3;
	private static final int MAX_VENT_CHIMERA = 3;
	private static final int MAX_CENTIPEDE = 3;
	private static final int MAX_ACID_PETREL = 3;
	private static final int MAX_POLLUTION_SHRIKES = 30;
	private static final int MAX_BONE_SPIDER = 2;
	private static final int MAX_FLUORITE_GOLEM = 3;
	private static final int MAX_SILICA_WHEEL = 4;
	private static final int MAX_ACID_PITCHER = 3;

	/** 暴风后蚀墙酸鸦远距袭扰持续时间：3 分钟 = 3,600 ticks */
	private static final int POST_STORM_RAID_DURATION_TICKS = 3600;
	/** 暴风后袭扰前奏铺垫：先响起远方鸣叫 6 秒（120 ticks）后再由天际线陆续现身 */
	private static final int POST_STORM_RAID_LEADIN_TICKS = 120;
	/** 线性持续刷新速率下限 / 上限（只/分钟）：从 6 只/min 线性递增至最多 11~14 只/min（单波 3 分钟总计最高约 30 只） */
	private static final double POST_STORM_RAID_MIN_PER_MIN = 6.0D;
	private static final double POST_STORM_RAID_MAX_PER_MIN = 14.0D;
	private static final int MAX_POST_STORM_RAID_SHRIKES = 30;

	private static final class PostStormShrikeRaidState {
		int elapsedTicks;
		int remainingTicks;
		int leadInTicks;
		final double approachAngle;
		final double peakPerMin;
		double spawnAccumulator;
		int distantEchoCooldown;

		PostStormShrikeRaidState(double approachAngle, double peakPerMin) {
			this.elapsedTicks = 0;
			this.remainingTicks = POST_STORM_RAID_DURATION_TICKS;
			this.leadInTicks = POST_STORM_RAID_LEADIN_TICKS;
			this.approachAngle = approachAngle;
			this.peakPerMin = peakPerMin;
			// 前奏结束后平滑冒出第一只远处侦察酸鸦，绝不瞬间砸群
			this.spawnAccumulator = 0.85D;
			this.distantEchoCooldown = 200;
		}
	}

	private static final Map<UUID, PostStormShrikeRaidState> POST_STORM_SHRIKE_RAIDS =
			new HashMap<UUID, PostStormShrikeRaidState>();

	private static final class CentipedeFrenzyState {
		int remainingTicks;
		int nextSpawnCooldown;
		double azimuth;

		CentipedeFrenzyState(int durationTicks, double startAzimuth) {
			this.remainingTicks = durationTicks;
			this.nextSpawnCooldown = 20; // 暴怒开始后约 1~2 秒先涌出第 1 只
			this.azimuth = startAzimuth;
		}
	}

	private static final Map<UUID, CentipedeFrenzyState> CENTIPEDE_FRENZIES = new HashMap<UUID, CentipedeFrenzyState>();

	/** 停服/切换存档时清空所有正在进行的酸鸦袭扰与酸蜈暴怒状态。 */
	public static void clearAllServerState() {
		POST_STORM_SHRIKE_RAIDS.clear();
		CENTIPEDE_FRENZIES.clear();
	}

	/** 玩家下线时清理挂在该玩家 UUID 上的袭扰/暴怒状态，防止重新进服或切档时错误续刷。 */
	@SubscribeEvent
	public void onPlayerLogout(cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent event) {
		if(event != null && event.player != null) {
			UUID uid = event.player.getUniqueID();
			POST_STORM_SHRIKE_RAIDS.remove(uid);
			CENTIPEDE_FRENZIES.remove(uid);
		}
	}

	@SubscribeEvent
	@SuppressWarnings("unchecked")
	public void onWorldTick(TickEvent.WorldTickEvent event) {
		if(event.phase != TickEvent.Phase.END) return;
		World world = event.world;
		if(world == null || world.isRemote) return;
		long worldTick = world.getTotalWorldTime();
		if((worldTick % CHECK_INTERVAL) != 0L) return;
		if(!EuropaLostMode.isEuropaWorld(world)) return;
		if(ModBlocks.acid_nuclear_seawater == null) return;

		List<EntityPlayer> players = world.playerEntities;
		if(players == null || players.isEmpty()) return;

		boolean checkPollutionRaid = (worldTick > 0L) && ((worldTick % POLLUTION_RAID_INTERVAL) == 0L);
		Random rand = world.rand;
		for(int i = 0; i < players.size(); i++) {
			EntityPlayer player = players.get(i);
			if(player == null || !player.isEntityAlive()) {
				if(player != null) {
					CENTIPEDE_FRENZIES.remove(player.getUniqueID());
					POST_STORM_SHRIKE_RAIDS.remove(player.getUniqueID());
				}
				continue;
			}
			trySpawnAroundPlayer(world, player, rand);
			trySpawnAerialAroundPlayer(world, player, rand);
			trySpawnLandHostilesAroundPlayer(world, player, rand);
			if(checkPollutionRaid) {
				tryPollutionShrikeRaid(world, player, rand);
				tryStartCentipedeFrenzy(world, player, rand);
			}
			tickActiveCentipedeFrenzy(world, player, rand);
			tickActivePostStormShrikeRaid(world, player, rand);
		}
	}

	/**
	 * 由 {@link com.makentmgreatagain.europa.EuropaStormManager} 在暴风结束后 30 分钟内每 5 分钟回调一次：
	 * 每次判定有 <b>18% 概率</b> 触发一次持续 <b>3 分钟</b> 的蚀墙酸鸦远距袭扰（单次暴风最多触发 1 轮，
	 * 且 128 格内同基地多名玩家共享同一波，避免多人叠加刷爆）。
	 *
	 * @return 本次是否已成功触发袭扰（返回 {@code true} 时风暴管理器自动结束本轮 30 分钟窗口，防止连环再刷）
	 */
	@SuppressWarnings("unchecked")
	public static boolean onPostStormShrikeCheck(World world, float stormWindAngle) {
		if(world == null || world.isRemote) return false;
		if(!EuropaLostMode.isEuropaWorld(world)) return false;
		if(world.difficultySetting == net.minecraft.world.EnumDifficulty.PEACEFUL) return false;

		List<EntityPlayer> players = world.playerEntities;
		if(players == null || players.isEmpty()) return false;
		Random rand = world.rand;
		boolean triggeredAny = false;

		for(int i = 0; i < players.size(); i++) {
			EntityPlayer player = players.get(i);
			if(player == null || !player.isEntityAlive() || player.capabilities.isCreativeMode) continue;
			UUID uid = player.getUniqueID();
			if(POST_STORM_SHRIKE_RAIDS.containsKey(uid)) continue;
			// 同基地（128 格内）已有队友正在经历袭扰，避免多人站一起叠加翻倍
			if(hasActivePostStormRaidNear(world, player, 128.0D)) continue;

			// 18% 单次判定概率（6 次合计约 70% 在暴风后遭遇 1 波，不再场场连环轰炸）
			if(rand.nextFloat() >= 0.18F) continue;

			// 沿刚结束的暴风尾流天际线锁定统一来袭方位，让玩家清晰感知鸦群是从极远方循风飘来
			double approachAngle = stormWindAngle + Math.PI + (rand.nextDouble() - 0.5D) * 0.85D;
			// 峰值在 11.0~14.0 只/分钟内波动（起步 6.0 只/分钟，3 分钟单波总计最高约 30 只）
			double peakPerMin = 11.0D + rand.nextDouble() * (POST_STORM_RAID_MAX_PER_MIN - 11.0D);
			POST_STORM_SHRIKE_RAIDS.put(uid, new PostStormShrikeRaidState(approachAngle, peakPerMin));
			triggeredAny = true;

			// 先从 28 格外的来袭方向传来低沉微弱的远方鸦群啼叫，绝不突兀刷脸
			double sx = player.posX + Math.cos(approachAngle) * 28.0D;
			double sy = player.posY + 14.0D;
			double sz = player.posZ + Math.sin(approachAngle) * 28.0D;
			world.playSoundEffect(sx, sy, sz, "mob.bat.hurt", 0.65F, 0.42F);
			world.playSoundEffect(sx, sy + 4.0D, sz, "mob.ghast.moan", 0.35F, 0.58F);
		}
		return triggeredAny;
	}

	@SuppressWarnings("unchecked")
	private static boolean hasActivePostStormRaidNear(World world, EntityPlayer self, double radius) {
		if(POST_STORM_SHRIKE_RAIDS.isEmpty()) return false;
		double rSq = radius * radius;
		List<EntityPlayer> players = world.playerEntities;
		if(players == null) return false;
		for(int i = 0; i < players.size(); i++) {
			EntityPlayer other = players.get(i);
			if(other == null || other == self || !other.isEntityAlive()) continue;
			if(POST_STORM_SHRIKE_RAIDS.containsKey(other.getUniqueID()) && self.getDistanceSqToEntity(other) <= rSq) {
				return true;
			}
		}
		return false;
	}

	/**
	 * 驱动进行中的暴风后蚀墙酸鸦远距袭扰：
	 * <ul>
	 *   <li>持续 3 分钟（3,600 ticks），刷新速率从 <b>4 只/分钟</b> 随时间线性递增至最多 <b>15 只/分钟</b>；</li>
	 *   <li>单只平滑滴灌刷新于 <b>94~116 格（6~7+ 区块外）高空雾墙之外</b> 的同一天际方位，
	 *       令玩家亲眼看见暗色鸦群从浓雾远方逐一盘旋滑翔压近。</li>
	 * </ul>
	 */
	@SuppressWarnings("unchecked")
	private static void tickActivePostStormShrikeRaid(World world, EntityPlayer player, Random rand) {
		UUID uid = player.getUniqueID();
		PostStormShrikeRaidState st = POST_STORM_SHRIKE_RAIDS.get(uid);
		if(st == null) return;

		if(player.capabilities.isCreativeMode
				|| world.difficultySetting == net.minecraft.world.EnumDifficulty.PEACEFUL) {
			POST_STORM_SHRIKE_RAIDS.remove(uid);
			return;
		}

		// 前奏铺垫阶段：仅回荡一次远方微弱啼叫，尚未生成实体
		if(st.leadInTicks > 0) {
			st.leadInTicks -= CHECK_INTERVAL;
			if(st.leadInTicks <= 40 && st.leadInTicks > 0) {
				double sx = player.posX + Math.cos(st.approachAngle) * 32.0D;
				double sy = player.posY + 16.0D;
				double sz = player.posZ + Math.sin(st.approachAngle) * 32.0D;
				world.playSoundEffect(sx, sy, sz, "mob.bat.idle", 0.55F, 0.45F);
			}
			return;
		}

		st.elapsedTicks += CHECK_INTERVAL;
		st.remainingTicks -= CHECK_INTERVAL;
		if(st.remainingTicks <= 0) {
			POST_STORM_SHRIKE_RAIDS.remove(uid);
			return;
		}

		// 袭扰前中期偶发远方风声鸦鸣，强化“大批鸦群正从远方源源不断逼近”的临场感
		st.distantEchoCooldown -= CHECK_INTERVAL;
		if(st.distantEchoCooldown <= 0) {
			st.distantEchoCooldown = 260 + rand.nextInt(180);
			double sx = player.posX + Math.cos(st.approachAngle) * 30.0D;
			double sy = player.posY + 14.0D;
			double sz = player.posZ + Math.sin(st.approachAngle) * 30.0D;
			world.playSoundEffect(sx, sy, sz, "mob.bat.hurt", 0.45F, 0.48F + rand.nextFloat() * 0.08F);
		}

		// 线性刷新速率：progress 0.0 -> 1.0 对应 4 只/min -> peakPerMin (<= 15 只/min)
		double progress = Math.min(1.0D, (double) st.elapsedTicks / (double) POST_STORM_RAID_DURATION_TICKS);
		double ratePerMin = POST_STORM_RAID_MIN_PER_MIN + (st.peakPerMin - POST_STORM_RAID_MIN_PER_MIN) * progress;
		st.spawnAccumulator += ratePerMin * ((double) CHECK_INTERVAL / 1200.0D);
		if(st.spawnAccumulator < 1.0D) return;
		st.spawnAccumulator = Math.min(st.spawnAccumulator - 1.0D, 0.95D);

		// 性能保护：160 格内同时存活上限
		AxisAlignedBB capBox = AxisAlignedBB.getBoundingBox(
				player.posX - 160.0D, 1.0D, player.posZ - 160.0D,
				player.posX + 160.0D, 190.0D, player.posZ + 160.0D);
		List<EntityCorroShrike> existing = world.getEntitiesWithinAABB(EntityCorroShrike.class, capBox);
		if(existing != null && existing.size() >= MAX_POST_STORM_RAID_SHRIKES) return;

		// 优先在 94~116 格（6~7.2 区块外）高空雾墙后生成；低视距服务器自动回退至 76~94 格
		for(int attempt = 0; attempt < 8; attempt++) {
			double spread = (rand.nextDouble() - 0.5D) * 0.72D; // 保持同一来袭天际扇区（±20°）
			double ang = st.approachAngle + spread;
			double dist = (attempt < 5)
					? (94.0D + rand.nextDouble() * 22.0D)
					: (76.0D + rand.nextDouble() * 18.0D);
			int sx = MathHelper.floor_double(player.posX + Math.cos(ang) * dist);
			int sz = MathHelper.floor_double(player.posZ + Math.sin(ang) * dist);
			int baseSky = Math.max(EuropaLostMode.SEA_LEVEL + 26, MathHelper.floor_double(player.posY) + 18);
			int sy = Math.min(176, baseSky + rand.nextInt(14));
			if(!world.blockExists(sx, sy, sz)) continue;
			if(!world.isAirBlock(sx, sy, sz) || !world.isAirBlock(sx, sy + 1, sz)) continue;

			EntityCorroShrike shrike = new EntityCorroShrike(world);
			float yaw = (float) (Math.atan2(player.posZ - sz, player.posX - sx) * (180.0D / Math.PI)) - 90.0F;
			shrike.setLocationAndAngles(sx + 0.5D, sy + 0.5D, sz + 0.5D, yaw, 0.0F);
			shrike.setDistantRaidTarget(player);
			world.spawnEntityInWorld(shrike);
			return;
		}
	}

	/**
	 * 高污染渊底酸蜈暴怒潮触发判定（每 5 分钟判定一次）：
	 * 当周边污染大于高污染阈值时，25% 概率触发一次持续 2~3 分钟（最多 3 分钟）的海底暴怒，
	 * 同基地 128 格内多名玩家共享同一波，避免多人叠加刷爆海床。
	 */
	@SuppressWarnings("unchecked")
	private static boolean hasActiveCentipedeFrenzyNear(World world, EntityPlayer self, double radius) {
		if(CENTIPEDE_FRENZIES.isEmpty()) return false;
		double rSq = radius * radius;
		List<EntityPlayer> players = world.playerEntities;
		if(players == null) return false;
		for(int i = 0; i < players.size(); i++) {
			EntityPlayer other = players.get(i);
			if(other == null || other == self || !other.isEntityAlive()) continue;
			if(CENTIPEDE_FRENZIES.containsKey(other.getUniqueID()) && self.getDistanceSqToEntity(other) <= rSq) {
				return true;
			}
		}
		return false;
	}

	private static void tryStartCentipedeFrenzy(World world, EntityPlayer player, Random rand) {
		if(player.capabilities.isCreativeMode) return;
		UUID uid = player.getUniqueID();
		if(CENTIPEDE_FRENZIES.containsKey(uid)) return;
		if(hasActiveCentipedeFrenzyNear(world, player, 128.0D)) return;

		int px = MathHelper.floor_double(player.posX);
		int py = MathHelper.floor_double(player.posY);
		int pz = MathHelper.floor_double(player.posZ);
		if(!EuropaPollutionHelper.isHighPollution(world, px, py, pz)) return;

		// 25% 触发概率（温和收敛，避免多人同基地频繁堆怪）
		if(rand.nextFloat() >= 0.25F) return;

		// 持续 2 ~ 3 分钟（最多 3 分钟 = 3600 ticks）
		int duration = 2400 + rand.nextInt(CENTIPEDE_FRENZY_MAX_TICKS - 2400 + 1);
		CENTIPEDE_FRENZIES.put(uid, new CentipedeFrenzyState(duration, rand.nextDouble() * Math.PI * 2.0D));
		world.playSoundAtEntity(player, "mob.silverfish.say", 0.9F, 0.45F);
	}

	/**
	 * 驱动进行中的酸蜈海底暴怒潮：
	 * 约 10 只/分钟（每 ~6 秒 1 只），按黄金角四面八方轮转从海底逐只爬出并直扑玩家。
	 */
	@SuppressWarnings("unchecked")
	private static void tickActiveCentipedeFrenzy(World world, EntityPlayer player, Random rand) {
		UUID uid = player.getUniqueID();
		CentipedeFrenzyState st = CENTIPEDE_FRENZIES.get(uid);
		if(st == null) return;

		if(player.capabilities.isCreativeMode) {
			CENTIPEDE_FRENZIES.remove(uid);
			return;
		}

		st.remainingTicks -= CHECK_INTERVAL;
		if(st.remainingTicks <= 0) {
			CENTIPEDE_FRENZIES.remove(uid);
			return;
		}

		st.nextSpawnCooldown -= CHECK_INTERVAL;
		if(st.nextSpawnCooldown > 0) return;

		// 约 10 只/分钟（120 ticks ± 20 ticks 轻微自然抖动，逐只涌出）
		st.nextSpawnCooldown = CENTIPEDE_FRENZY_SPAWN_INTERVAL - 20 + rand.nextInt(41);

		// 保护服务器性能：128 格内同时存活上限（与自然刷没半径一致，避免走出 96 格绕开上限）
		AxisAlignedBB capBox = AxisAlignedBB.getBoundingBox(
				player.posX - 128.0D, 1.0D, player.posZ - 128.0D,
				player.posX + 128.0D, 160.0D, player.posZ + 128.0D);
		List<EntitySeabedCentipede> existing = world.getEntitiesWithinAABB(EntitySeabedCentipede.class, capBox);
		if(existing != null && existing.size() >= MAX_FRENZY_CENTIPEDES_ALIVE) return;

		// 黄金角 (~137.5°) 推进方位角，确保从玩家四面八方的海底均匀逐只爬上
		st.azimuth = (st.azimuth + 2.399963D + (rand.nextDouble() - 0.5D) * 0.45D) % (Math.PI * 2.0D);

		for(int attempt = 0; attempt < 8; attempt++) {
			double ang = st.azimuth + attempt * 0.55D;
			double dist = 22.0D + rand.nextDouble() * 20.0D;
			int sx = MathHelper.floor_double(player.posX + Math.cos(ang) * dist);
			int sz = MathHelper.floor_double(player.posZ + Math.sin(ang) * dist);
			if(!world.blockExists(sx, 32, sz)) continue;

			int floorY = findSeabedY(world, sx, sz);
			if(floorY > 8 && floorY < EuropaLostMode.SEA_LEVEL - 2) {
				EntitySeabedCentipede cent = new EntitySeabedCentipede(world);
				cent.setLocationAndAngles(sx + 0.5D, floorY + 0.1D, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
				if(world.checkNoEntityCollision(cent.boundingBox)) {
					cent.setPollutionFrenzyTarget(player);
					world.spawnEntityInWorld(cent);
					return;
				}
			}
		}
	}

	/**
	 * 高污染蚀甲酸鸦集群来袭（每 5 分钟判定一次）：
	 * 周边污染较高时，33% 概率在玩家 5 个区块外（80~92 格）刷新 4~7 只蚀甲酸鸦直扑玩家。
	 */
	@SuppressWarnings("unchecked")
	private static void tryPollutionShrikeRaid(World world, EntityPlayer player, Random rand) {
		if(player.capabilities.isCreativeMode) return;
		int px = MathHelper.floor_double(player.posX);
		int py = MathHelper.floor_double(player.posY);
		int pz = MathHelper.floor_double(player.posZ);
		if(!EuropaPollutionHelper.isHighPollution(world, px, py, pz)) return;

		// 若当前区域正在进行暴风后酸鸦袭扰，不再叠加污染刷鸦
		if(POST_STORM_SHRIKE_RAIDS.containsKey(player.getUniqueID())
				|| hasActivePostStormRaidNear(world, player, 128.0D)) {
			return;
		}

		// 18% 触发概率（温和收敛，避免多人同基地频繁堆怪）
		if(rand.nextFloat() >= 0.18F) return;

		// 防止极端情况下酸鸦无限叠加卡服（128 格内上限 30 只）
		AxisAlignedBB raidBox = AxisAlignedBB.getBoundingBox(
				player.posX - 128.0D, 1.0D, player.posZ - 128.0D,
				player.posX + 128.0D, 180.0D, player.posZ + 128.0D);
		List<EntityCorroShrike> existing = world.getEntitiesWithinAABB(EntityCorroShrike.class, raidBox);
		int curAlive = existing != null ? existing.size() : 0;
		if(curAlive >= MAX_POLLUTION_SHRIKES) return;

		// 在玩家 5 个区块外（80 ~ 92 格）寻找已加载的高空刷怪点，刷新 14 ~ 30 只蚀墙酸鸦（受 30 只存活上限约束）
		int count = Math.min(14 + rand.nextInt(17), MAX_POLLUTION_SHRIKES - curAlive); // 14..30
		for(int attempt = 0; attempt < 8; attempt++) {
			double angle = rand.nextDouble() * Math.PI * 2.0D;
			double dist = 80.0D + rand.nextDouble() * 12.0D; // 5+ chunks out
			int sx = MathHelper.floor_double(player.posX + Math.cos(angle) * dist);
			int sz = MathHelper.floor_double(player.posZ + Math.sin(angle) * dist);
			int sy = EuropaLostMode.SEA_LEVEL + 16 + rand.nextInt(12);
			if(!world.blockExists(sx, sy, sz)) continue;
			if(!world.isAirBlock(sx, sy, sz) || !world.isAirBlock(sx, sy + 1, sz)) continue;

			for(int k = 0; k < count; k++) {
				EntityCorroShrike shrike = new EntityCorroShrike(world);
				shrike.setLocationAndAngles(
						sx + rand.nextDouble() * 6.0D - 3.0D,
						sy + rand.nextDouble() * 3.0D,
						sz + rand.nextDouble() * 6.0D - 3.0D,
						rand.nextFloat() * 360.0F, 0.0F);
				shrike.setRaidTarget(player);
				world.spawnEntityInWorld(shrike);
			}
			return;
		}
	}

	@SuppressWarnings("unchecked")
	private static void trySpawnAerialAroundPlayer(World world, EntityPlayer player, Random rand) {
		AxisAlignedBB skyBox = AxisAlignedBB.getBoundingBox(
				player.posX - SCAN_RADIUS, EuropaLostMode.SEA_LEVEL - 4.0D, player.posZ - SCAN_RADIUS,
				player.posX + SCAN_RADIUS, 160.0D, player.posZ + SCAN_RADIUS);
		List<EntityAcidPetrel> petrels = world.getEntitiesWithinAABB(EntityAcidPetrel.class, skyBox);
		int cPetrel = petrels != null ? petrels.size() : 0;

		if(cPetrel < MAX_ACID_PETREL && rand.nextInt(10) == 0) {
			double angle = rand.nextDouble() * Math.PI * 2.0D;
			double dist = 24.0D + rand.nextDouble() * 26.0D;
			int sx = MathHelper.floor_double(player.posX + Math.cos(angle) * dist);
			int sz = MathHelper.floor_double(player.posZ + Math.sin(angle) * dist);
			int sy = EuropaLostMode.SEA_LEVEL + 12 + rand.nextInt(14);
			if(world.blockExists(sx, sy, sz) && world.isAirBlock(sx, sy, sz) && world.isAirBlock(sx, sy + 1, sz)) {
				int flock = Math.min(1 + rand.nextInt(2), MAX_ACID_PETREL - cPetrel);
				for(int k = 0; k < flock; k++) {
					EntityAcidPetrel bird = new EntityAcidPetrel(world);
					bird.setLocationAndAngles(
							sx + rand.nextDouble() * 4.0D - 2.0D,
							sy + rand.nextDouble() * 2.0D,
							sz + rand.nextDouble() * 4.0D - 2.0D,
							rand.nextFloat() * 360.0F, 0.0F);
					world.spawnEntityInWorld(bird);
				}
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static void trySpawnAroundPlayer(World world, EntityPlayer player, Random rand) {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				player.posX - SCAN_RADIUS, 1.0D, player.posZ - SCAN_RADIUS,
				player.posX + SCAN_RADIUS, 128.0D, player.posZ + SCAN_RADIUS);
		List<EntityEuropaFish> existing = world.getEntitiesWithinAABB(EntityEuropaFish.class, box);
		List<EntitySeabedCentipede> centipedes = world.getEntitiesWithinAABB(EntitySeabedCentipede.class, box);

		int cFluorofin = 0, cRay = 0, cEel = 0, cChimera = 0;
		int cCentipede = centipedes != null ? centipedes.size() : 0;
		if(existing != null) {
			for(int i = 0; i < existing.size(); i++) {
				EntityEuropaFish f = existing.get(i);
				if(f instanceof EntityFluorofin) cFluorofin++;
				else if(f instanceof EntitySulfurRay) cRay++;
				else if(f instanceof EntityNitrosylEel) cEel++;
				else if(f instanceof EntityVentChimera) cChimera++;
			}
		}

		for(int attempt = 0; attempt < 3; attempt++) {
			double angle = rand.nextDouble() * Math.PI * 2.0D;
			double dist = 20.0D + rand.nextDouble() * 34.0D;
			int sx = MathHelper.floor_double(player.posX + Math.cos(angle) * dist);
			int sz = MathHelper.floor_double(player.posZ + Math.sin(angle) * dist);
			if(!world.blockExists(sx, 32, sz)) continue;

			int roll = rand.nextInt(100);
			if(roll < 38 && cFluorofin < MAX_FLUOROFIN) {
				int sy = 46 + rand.nextInt(Math.max(1, EuropaLostMode.SEA_LEVEL - 48));
				if(world.getBlock(sx, sy, sz) == ModBlocks.acid_nuclear_seawater) {
					int pack = Math.min(3 + rand.nextInt(3), MAX_FLUOROFIN - cFluorofin);
					for(int k = 0; k < pack; k++) {
						int fx = sx + rand.nextInt(5) - 2;
						int fy = MathHelper.clamp_int(sy + rand.nextInt(3) - 1, 46, EuropaLostMode.SEA_LEVEL - 2);
						int fz = sz + rand.nextInt(5) - 2;
						if(world.getBlock(fx, fy, fz) == ModBlocks.acid_nuclear_seawater) {
							EntityFluorofin fish = new EntityFluorofin(world);
							fish.setLocationAndAngles(fx + 0.5D, fy + 0.25D, fz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
							if(world.checkNoEntityCollision(fish.boundingBox)) {
								world.spawnEntityInWorld(fish);
								cFluorofin++;
							}
						}
					}
					return;
				}
			} else if(roll < 60 && cRay < MAX_SULFUR_RAY) {
				int sy = 28 + rand.nextInt(Math.max(1, EuropaLostMode.SEA_LEVEL - 33));
				if(hasOpenSeawater(world, sx, sy, sz, 1, 1)) {
					EntitySulfurRay ray = new EntitySulfurRay(world);
					ray.setLocationAndAngles(sx + 0.5D, sy + 0.25D, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
					if(world.checkNoEntityCollision(ray.boundingBox)) {
						world.spawnEntityInWorld(ray);
						cRay++;
						return;
					}
				}
			} else if(roll < 74 && cEel < MAX_NITROSYL_EEL) {
				int sy = 14 + rand.nextInt(22);
				if(world.getBlock(sx, sy, sz) == ModBlocks.acid_nuclear_seawater
						&& world.getBlock(sx, sy + 18, sz) == ModBlocks.acid_nuclear_seawater
						&& world.getBlock(sx, sy + 9, sz) == ModBlocks.acid_nuclear_seawater) {
					EntityNitrosylEel eel = new EntityNitrosylEel(world);
					eel.setLocationAndAngles(sx + 0.5D, sy + 0.25D, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
					if(world.checkNoEntityCollision(eel.boundingBox)) {
						world.spawnEntityInWorld(eel);
						cEel++;
						return;
					}
				}
			} else if(roll < 86 && cChimera < MAX_VENT_CHIMERA) {
				int sy = 20 + rand.nextInt(Math.max(1, EuropaLostMode.SEA_LEVEL - 23));
				if(world.getBlock(sx, sy, sz) == ModBlocks.acid_nuclear_seawater
						&& isNearVolcanicHabitat(world, sx, sy, sz)) {
					EntityVentChimera fish = new EntityVentChimera(world);
					fish.setLocationAndAngles(sx + 0.5D, sy + 0.25D, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
					if(world.checkNoEntityCollision(fish.boundingBox)) {
						world.spawnEntityInWorld(fish);
						cChimera++;
						return;
					}
				}
			} else if(cCentipede < MAX_CENTIPEDE) {
				// 渊底酸蜈：沿海底扫描找到海床实心表面刷新
				int floorY = findSeabedY(world, sx, sz);
				if(floorY > 8 && floorY < EuropaLostMode.SEA_LEVEL - 6) {
					EntitySeabedCentipede cent = new EntitySeabedCentipede(world);
					cent.setLocationAndAngles(sx + 0.5D, floorY + 0.1D, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
					if(world.checkNoEntityCollision(cent.boundingBox)) {
						world.spawnEntityInWorld(cent);
						cCentipede++;
						return;
					}
				}
			}
		}

		// 深海大型硅基巨兽「硅晶吞蚀球」：非和平模式、128 格内至多 4 只、
		// 严格刷新在玩家 5×5 区块（切比雪夫距离 <= 2 区块）之外的 3~6 区块深层开阔酸腐核海水中
		if(world.difficultySetting != net.minecraft.world.EnumDifficulty.PEACEFUL && rand.nextInt(5) == 0) {
			AxisAlignedBB wheelBox = AxisAlignedBB.getBoundingBox(
					player.posX - 128.0D, 1.0D, player.posZ - 128.0D,
					player.posX + 128.0D, 128.0D, player.posZ + 128.0D);
			List<EntitySilicaWheel> wheels = world.getEntitiesWithinAABB(EntitySilicaWheel.class, wheelBox);
			int wheelCount = wheels != null ? wheels.size() : 0;
			if(wheelCount < MAX_SILICA_WHEEL) {
				int pcx = MathHelper.floor_double(player.posX) >> 4;
				int pcz = MathHelper.floor_double(player.posZ) >> 4;
				for(int attempt = 0; attempt < 3; attempt++) {
					// 在切比雪夫区块距离 [3, 6] 的环带内均匀随机选块（必然位于 5×5 区块之外且 <128 格防刷没）
					int ring = 3 + rand.nextInt(4);
					int offset = rand.nextInt(ring * 2 + 1) - ring;
					int dcx, dcz;
					switch(rand.nextInt(4)) {
						case 0:  dcx = ring;  dcz = offset; break;
						case 1:  dcx = -ring; dcz = offset; break;
						case 2:  dcx = offset; dcz = ring;  break;
						default: dcx = offset; dcz = -ring; break;
					}
					int scx = pcx + dcx;
					int scz = pcz + dcz;
					int sx = (scx << 4) + rand.nextInt(16);
					int sz = (scz << 4) + rand.nextInt(16);
					if(!world.blockExists(sx, 32, sz)) continue;

					// 距触发玩家须 < 116 格（避免一生成就被原版 128 格规则清空），且不得落入任何在线玩家的 5×5 区块内
					double dxP = (sx + 0.5D) - player.posX;
					double dzP = (sz + 0.5D) - player.posZ;
					if(dxP * dxP + dzP * dzP > 116.0D * 116.0D) continue;
					if(isInsideAnyPlayer5x5Chunks(world, scx, scz)) continue;

					int maxY = Math.max(18, EuropaLostMode.SEA_LEVEL - 9);
					int sy = 14 + rand.nextInt(Math.max(1, maxY - 14));
					if(hasOpenSeawater(world, sx, sy, sz, 2, 2)) {
						EntitySilicaWheel wheel = new EntitySilicaWheel(world);
						wheel.setLocationAndAngles(sx + 0.5D, sy + 0.25D, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
						if(world.checkNoEntityCollision(wheel.boundingBox)) {
							world.spawnEntityInWorld(wheel);
							break;
						}
					}
				}
			}
		}
	}

	/**
	 * 欧罗巴陆地常驻原生敌对生物维护：
	 * <ul>
	 *   <li><b>骨棘酸蛛</b>：环礁/岩拱/陆地与干燥洞窟，2.4×2.5 大型掠食者（避开洁净室基地内部）；</li>
	 *   <li><b>石灰石笋（含氟晶石魔拟态）</b>：在已探索的大面积石灰石地表自然补长，保证老存档同样可再生矿笋与石魔。</li>
	 * </ul>
	 */
	@SuppressWarnings("unchecked")
	private static void trySpawnLandHostilesAroundPlayer(World world, EntityPlayer player, Random rand) {
		if(world.difficultySetting == net.minecraft.world.EnumDifficulty.PEACEFUL) return;
		if(rand.nextInt(3) != 0) return;

		// 骨棘酸蛛刷新概率再降低 65%（外层 1/3 + 内层 1/3 × 0.35 ≈ 3.9%/2s，平均 ~51 秒尝试一次）
		if(rand.nextInt(3) == 0 && rand.nextFloat() < 0.35F) {
			AxisAlignedBB spiderBox = AxisAlignedBB.getBoundingBox(
					player.posX - 88.0D, 1.0D, player.posZ - 88.0D,
					player.posX + 88.0D, 160.0D, player.posZ + 88.0D);
			List<EntityBoneSpider> spiders = world.getEntitiesWithinAABB(EntityBoneSpider.class, spiderBox);
			int cSpider = spiders != null ? spiders.size() : 0;

			if(cSpider < MAX_BONE_SPIDER) {
				for(int attempt = 0; attempt < 2; attempt++) {
					double angle = rand.nextDouble() * Math.PI * 2.0D;
					double dist = 28.0D + rand.nextDouble() * 34.0D;
					int sx = MathHelper.floor_double(player.posX + Math.cos(angle) * dist);
					int sz = MathHelper.floor_double(player.posZ + Math.sin(angle) * dist);
					if(!world.blockExists(sx, 64, sz)) continue;

					int sy = findDryLandSurfaceY(world, sx, sz);
					if(sy < EuropaLostMode.SEA_LEVEL) continue;
					if(com.makentmgreatagain.europa.EuropaCleanRoomManager.getAtmosphereHaze(world, sx, sy + 1, sz) < 0.35F) {
						continue;
					}
					if(!hasClearHeadroom(world, sx, sy, sz, 1, 3)) continue;

					EntityBoneSpider sp = new EntityBoneSpider(world);
					sp.setLocationAndAngles(sx + 0.5D, sy + 0.05D, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
					if(world.checkNoEntityCollision(sp.boundingBox)) {
						world.spawnEntityInWorld(sp);
						break;
					}
				}
			}
		}

		// 在大面积裸露石灰石地表低频自然再生正立石灰石笋（真矿物 65% / 石魔拟态 35%）
		if(ModBlocks.limestone_stalagmite != null && com.hbm.blocks.ModBlocks.stone_resource != null
				&& rand.nextInt(8) == 0) {
			tryRegrowLimestoneStalagmite(world, player, rand);
		}

		// 老存档同样可自然长出欧罗巴原生植物（钙化骨苇 / 硅刺黑蕨 / 蚀雾捕酸笼）
		if(rand.nextInt(5) == 0) {
			tryRegrowEuropaNativePlants(world, player, rand);
		}
	}

	@SuppressWarnings("unchecked")
	private static void tryRegrowEuropaNativePlants(World world, EntityPlayer player, Random rand) {
		double angle = rand.nextDouble() * Math.PI * 2.0D;
		double dist = 26.0D + rand.nextDouble() * 36.0D;
		int sx = MathHelper.floor_double(player.posX + Math.cos(angle) * dist);
		int sz = MathHelper.floor_double(player.posZ + Math.sin(angle) * dist);
		if(!world.blockExists(sx, 64, sz)) return;

		int sy = findDryLandSurfaceY(world, sx, sz);
		if(sy < EuropaLostMode.SEA_LEVEL) return;
		if(com.makentmgreatagain.europa.EuropaCleanRoomManager.getAtmosphereHaze(world, sx, sy, sz) < 0.35F) return;

		Block ground = world.getBlock(sx, sy - 1, sz);
		if(ground == null || !world.isAirBlock(sx, sy, sz)) return;

		// 1) 钙化骨苇：即使在已加载过的旧区块上，只要连续裸露石灰石面积 >= 5×5，即可低频凭空生长（黑蕨不会凭空再生）
		if(ModBlocks.calcified_bone_reed != null && com.hbm.blocks.ModBlocks.stone_resource != null
				&& isLargeLimestonePatch5x5(world, sx, sy - 1, sz)
				&& ModBlocks.calcified_bone_reed.canPlaceBlockAt(world, sx, sy, sz)) {
			for(int dx = -4; dx <= 4; dx += 2) {
				for(int dz = -4; dz <= 4; dz += 2) {
					if(world.getBlock(sx + dx, sy, sz + dz) == ModBlocks.calcified_bone_reed) return;
				}
			}
			int h = 1 + rand.nextInt(3);
			for(int k = 0; k < h; k++) {
				if(!world.isAirBlock(sx, sy + k, sz)) break;
				world.setBlock(sx, sy + k, sz, ModBlocks.calcified_bone_reed, 0, 2);
			}
			return;
		}

		// 2) 荒岩与高污染区 -> 蚀雾捕酸笼（110 HP 扎根捕食植物，96 格内至多 3 株，高污染区刷新概率翻倍）
		//    仅在远离初始基地（>64 格）的自然欧罗巴岩面刷新，且严禁在已驯服捕酸笼 64 格范围内刷新野生株
		boolean highPoll = EuropaPollutionHelper.isHighPollution(world, sx, sy, sz);
		if(rand.nextInt(highPoll ? 4 : 9) == 0
				&& (long) sx * (long) sx + (long) sz * (long) sz > 64L * 64L
				&& isNaturalEuropaRock(ground)
				&& hasClearHeadroom(world, sx, sy, sz, 1, 3)) {
			AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
					sx - 96.0D, 1.0D, sz - 96.0D,
					sx + 96.0D, 160.0D, sz + 96.0D);
			List<EntityAcidPitcher> pitchers = world.getEntitiesWithinAABB(EntityAcidPitcher.class, box);
			int wildCount = 0;
			if(pitchers != null) {
				for(int i = 0; i < pitchers.size(); i++) {
					EntityAcidPitcher existing = pitchers.get(i);
					if(existing == null || !existing.isEntityAlive()) continue;
					double dx = existing.posX - (sx + 0.5D);
					double dz = existing.posZ - (sz + 0.5D);
					double horizDistSq = dx * dx + dz * dz;
					if(existing.isTamed()) {
						// 任何驯服捕酸笼 64 格范围内绝不刷新野生株
						if(horizDistSq <= 64.0D * 64.0D) {
							return;
						}
					} else {
						// 野生株之间保持至少 24 格间距，避免扎堆
						if(horizDistSq <= 24.0D * 24.0D) {
							return;
						}
						wildCount++;
					}
				}
			}
			if(wildCount < MAX_ACID_PITCHER) {
				EntityAcidPitcher pitcher = new EntityAcidPitcher(world);
				pitcher.setLocationAndAngles(sx + 0.5D, sy + 0.02D, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
				if(world.checkNoEntityCollision(pitcher.boundingBox)) {
					world.spawnEntityInWorld(pitcher);
				}
			}
		}
	}

	/** 仅允许在自然欧罗巴岩面上刷出野生捕酸笼，禁止在玩家建造的混凝土/钢块地面上生长。 */
	private static boolean isNaturalEuropaRock(Block b) {
		if(b == null) return false;
		if(ModBlocks.eeloo_rock != null && b == ModBlocks.eeloo_rock) return true;
		if(com.hbm.blocks.ModBlocks.basalt != null && b == com.hbm.blocks.ModBlocks.basalt) return true;
		if(com.hbm.blocks.ModBlocks.stone_gneiss != null && b == com.hbm.blocks.ModBlocks.stone_gneiss) return true;
		if(com.hbm.blocks.ModBlocks.stone_resource != null && b == com.hbm.blocks.ModBlocks.stone_resource) return true;
		return false;
	}

	/** 校验以 (cx, groundY, cz) 为中心的 5×5 区域是否全为裸露 HBM 石灰石地表（允许 ±1 格缓坡）。 */
	private static boolean isLargeLimestonePatch5x5(World world, int cx, int groundY, int cz) {
		Block stoneRes = com.hbm.blocks.ModBlocks.stone_resource;
		if(stoneRes == null) return false;
		int limeMeta = com.hbm.blocks.BlockEnums.EnumStoneType.LIMESTONE.ordinal();
		// 中心格快速前置短路，非石灰石零循环开销
		if(world.getBlock(cx, groundY, cz) != stoneRes || world.getBlockMetadata(cx, groundY, cz) != limeMeta) {
			return false;
		}
		for(int dx = -2; dx <= 2; dx++) {
			for(int dz = -2; dz <= 2; dz++) {
				int x = cx + dx;
				int z = cz + dz;
				boolean found = false;
				for(int dy = -1; dy <= 1; dy++) {
					int y = groundY + dy;
					if(y < 2 || y > 250) continue;
					if(world.getBlock(x, y, z) == stoneRes
							&& world.getBlockMetadata(x, y, z) == limeMeta
							&& world.isAirBlock(x, y + 1, z)) {
						found = true;
						break;
					}
				}
				if(!found) return false;
			}
		}
		return true;
	}

	private static void tryRegrowLimestoneStalagmite(World world, EntityPlayer player, Random rand) {
		int limeMeta = com.hbm.blocks.BlockEnums.EnumStoneType.LIMESTONE.ordinal();
		double angle = rand.nextDouble() * Math.PI * 2.0D;
		double dist = 28.0D + rand.nextDouble() * 30.0D;
		int sx = MathHelper.floor_double(player.posX + Math.cos(angle) * dist);
		int sz = MathHelper.floor_double(player.posZ + Math.sin(angle) * dist);
		if(!world.blockExists(sx, 64, sz)) return;

		int sy = findDryLandSurfaceY(world, sx, sz);
		if(sy <= EuropaLostMode.SEA_LEVEL + 1) return;
		int groundY = sy - 1;
		if(world.getBlock(sx, groundY, sz) != com.hbm.blocks.ModBlocks.stone_resource
				|| world.getBlockMetadata(sx, groundY, sz) != limeMeta) {
			return;
		}
		if(com.makentmgreatagain.europa.EuropaCleanRoomManager.getAtmosphereHaze(world, sx, sy, sz) < 0.35F) {
			return;
		}
		if(!world.isAirBlock(sx, sy, sz) || !world.isAirBlock(sx, sy + 1, sz)) return;

		// 大面积石灰石校验（4 邻格至少 3 格是石灰石）
		int limeNeighbors = 0;
		int[][] dirs = new int[][] { {1, 0}, {-1, 0}, {0, 1}, {0, -1} };
		for(int d = 0; d < 4; d++) {
			int nx = sx + dirs[d][0];
			int nz = sz + dirs[d][1];
			for(int dy = -1; dy <= 1; dy++) {
				if(world.getBlock(nx, groundY + dy, nz) == com.hbm.blocks.ModBlocks.stone_resource
						&& world.getBlockMetadata(nx, groundY + dy, nz) == limeMeta) {
					limeNeighbors++;
					break;
				}
			}
		}
		if(limeNeighbors < 3) return;

		// 周围 6 格内已有石笋则不重复挤生
		for(int dx = -6; dx <= 6; dx += 2) {
			for(int dz = -6; dz <= 6; dz += 2) {
				if(world.getBlock(sx + dx, sy, sz + dz) == ModBlocks.limestone_stalagmite) {
					return;
				}
			}
		}

		boolean mimic = rand.nextFloat() < 0.35F;
		com.makentmgreatagain.europa.BlockLimestoneStalagmite.placeStalagmite(world, sx, sy, sz, mimic);
	}

	private static int findDryLandSurfaceY(World world, int x, int z) {
		int top = Math.min(148, world.getHeightValue(x, z));
		for(int y = top; y >= EuropaLostMode.SEA_LEVEL; y--) {
			Block b = world.getBlock(x, y, z);
			if(b == null || b.isAir(world, x, y, z)) continue;
			if(b == ModBlocks.acid_nuclear_seawater || b == Blocks.lava || b == Blocks.flowing_lava || b.getMaterial().isLiquid()) {
				return -1;
			}
			if(b.getMaterial().isSolid() && b.isOpaqueCube()) {
				return y + 1;
			}
			return -1;
		}
		return -1;
	}

	private static boolean hasClearHeadroom(World world, int cx, int baseY, int cz, int hr, int height) {
		for(int dx = -hr; dx <= hr; dx++) {
			for(int dz = -hr; dz <= hr; dz++) {
				for(int dy = 0; dy < height; dy++) {
					Block b = world.getBlock(cx + dx, baseY + dy, cz + dz);
					if(b != null && !b.isAir(world, cx + dx, baseY + dy, cz + dz)) {
						return false;
					}
				}
			}
		}
		return true;
	}

	/** 向下寻找酸腐核海水正下方的海床实心顶面 Y+1。 */
	private static int findSeabedY(World world, int x, int z) {
		for(int y = EuropaLostMode.SEA_LEVEL - 4; y >= 10; y--) {
			Block b = world.getBlock(x, y, z);
			if(b == ModBlocks.acid_nuclear_seawater) continue;
			if(b != null && b.getMaterial().isSolid()) {
				if(world.getBlock(x, y + 1, z) == ModBlocks.acid_nuclear_seawater) {
					return y + 1;
				}
				return -1;
			}
			return -1;
		}
		return -1;
	}

	private static boolean hasOpenSeawater(World world, int cx, int cy, int cz, int hr, int vr) {
		for(int dx = -hr; dx <= hr; dx++) {
			for(int dy = 0; dy <= vr; dy++) {
				for(int dz = -hr; dz <= hr; dz++) {
					if(world.getBlock(cx + dx, cy + dy, cz + dz) != ModBlocks.acid_nuclear_seawater) {
						return false;
					}
				}
			}
		}
		return true;
	}

	private static boolean isInsideAnyPlayer5x5Chunks(World world, int chunkX, int chunkZ) {
		if(world == null || world.playerEntities == null) return false;
		for(int i = 0; i < world.playerEntities.size(); i++) {
			Object o = world.playerEntities.get(i);
			if(!(o instanceof EntityPlayer)) continue;
			EntityPlayer p = (EntityPlayer) o;
			int pcx = MathHelper.floor_double(p.posX) >> 4;
			int pcz = MathHelper.floor_double(p.posZ) >> 4;
			if(Math.abs(chunkX - pcx) <= 2 && Math.abs(chunkZ - pcz) <= 2) {
				return true;
			}
		}
		return false;
	}

	public static boolean isNearVolcanicHabitat(World world, int cx, int cy, int cz) {
		for(int dx = -8; dx <= 8; dx += 4) {
			for(int dy = -6; dy <= 4; dy += 3) {
				int ty = cy + dy;
				if(ty < 4 || ty > 125) continue;
				for(int dz = -8; dz <= 8; dz += 4) {
					Block b = world.getBlock(cx + dx, ty, cz + dz);
					if(b == Blocks.lava || b == Blocks.flowing_lava) return true;
					if(com.hbm.blocks.ModBlocks.basalt != null && b == com.hbm.blocks.ModBlocks.basalt) return true;
					if(ModBlocks.hydrothermal_vent != null && b == ModBlocks.hydrothermal_vent) return true;
					if(ModBlocks.ore_volcanic_sinter != null && b == ModBlocks.ore_volcanic_sinter) return true;
				}
			}
		}
		return false;
	}
}
