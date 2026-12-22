package com.makentmgreatagain.europa;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.hbm.blocks.BlockDummyable;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.network.TileEntityCableBaseNT;
import com.hbm.tileentity.network.TileEntityPipeBaseNT;
import com.hbm.tileentity.network.TileEntityPipelineBase;
import com.hbm.tileentity.turret.TileEntityTurretBaseNT;
import com.makentmgreatagain.init.ModNetwork;
import com.makentmgreatagain.packet.EuropaStormSyncPacket;
import com.makentmgreatagain.tileentity.TileEntityBrewVat;
import com.makentmgreatagain.tileentity.TileEntityDeepSeaNodule;
import com.makentmgreatagain.tileentity.TileEntityDisplayBottle;
import com.makentmgreatagain.tileentity.TileEntityWineCabinet;
import com.makentmgreatagain.tileentity.TileEntityZircaloyBarrel;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrewingStand;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.tileentity.TileEntityDropper;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 欧罗巴失联「周期性氟氯强风 / 酸雾暴」与迎风机器风蚀损毁管理器：
 * <ul>
 *   <li><b>三段周期（存档持久化）</b>：平静期（3.5~5.5 星球日）→ 提前预警期（整整 <b>1 个星球日</b>：航天版读 Eeloo 自转周期，原版 HBM 为 24,000 ticks）→ 强风酸雾暴爆发期（3~4.5 分钟）；</li>
 *   <li><b>每次随机新风向</b>：每轮风暴抽取全新的水平风向角（与上次至少偏移 45°），气压从 101.3 kPa 骤降至 76.0 kPa（预警末期）与 68.5 kPa（风暴峰值）；</li>
 *   <li><b>迎风强风气动力</b>：未在洁净室内且迎风侧无墙体掩护的室外生物/玩家/载具会受到强劲顺风推力；</li>
 *   <li><b>机器按实际碰撞体积风蚀损毁</b>：风暴期间，迎风方向（上风 24 格内）无实心墙体阻挡的机器每 <b>5 秒</b> 损失 1 格体积；累计损失达到机器全部实际碰撞体积格数后，播放解体音效并使机器直接消失（含多方块全部填充块无残留）。</li>
 * </ul>
 */
public final class EuropaStormManager {

	public static final int STATE_CALM = 0;
	public static final int STATE_WARNING = 1;
	public static final int STATE_STORM = 2;

	private static final String DATA_NAME = "mnga_europa_storm";
	/** 机器暴露于迎风面时，每损失 1 格碰撞体积的间隔：1 秒 = 20 ticks */
	private static final int EROSION_INTERVAL_TICKS = 20;
	/** 酸雨期间露天机器受酸蚀损失 1 格碰撞体积的间隔：2 秒 = 40 ticks（风暴的一半效率） */
	private static final int RAIN_EROSION_INTERVAL_TICKS = EROSION_INTERVAL_TICKS * 2;
	/** 迎风防风墙最大有效遮挡距离（格） */
	private static final int WINDBREAK_RANGE = 24;
	/** 每次风暴结束后触发「暴风后蚀墙酸鸦远距袭扰」的有效窗口：30 分钟 = 36,000 ticks */
	public static final int POST_STORM_SHRIKE_WINDOW_TICKS = 36_000;
	/** 暴风后窗口内的袭扰判定间隔：每 5 分钟 = 6,000 ticks */
	public static final int POST_STORM_SHRIKE_CHECK_INTERVAL = 6_000;

	/** 按风暴周期缓存机器的实际碰撞体积与防风墙遮挡结果，避免每秒重复扫描大型多方块 3D 体积造成 TPS 损耗。 */
	private static final class MachineCacheEntry {
		final Block block;
		final int meta;
		final int minX, maxX, minY, maxY, minZ, maxZ;
		final int volumeBlocks;
		long lastShieldCheckTick = -1000L;
		boolean shielded = false;
		long lastRainCheckTick = -1000L;
		boolean rainShielded = false;

		MachineCacheEntry(Block block, int meta, int[] box) {
			this.block = block;
			this.meta = meta;
			this.minX = box[0];
			this.maxX = box[1];
			this.minY = box[2];
			this.maxY = box[3];
			this.minZ = box[4];
			this.maxZ = box[5];
			this.volumeBlocks = Math.max(1, box[6]);
		}
	}

	private static final Map<String, MachineCacheEntry> MACHINE_CACHE = new HashMap<String, MachineCacheEntry>();
	private static float cachedWindAngle = Float.NaN;

	private static boolean spacePeriodChecked = false;
	private static Method mGetRotationalPeriod = null;

	private EuropaStormManager() {}

	public static final class StormData extends WorldSavedData {
		public int state = STATE_CALM;
		public long stateElapsed = 0L;
		public long stateDuration = 0L;
		public float windAngle = 0.0F;
		/** 本轮风暴勘探仪测算误差因子（范围 [0.75, 1.25]，最大误差 <= 25%）。 */
		public float forecastErrorFactor = 1.0F;
		/** 机器累计风蚀损失格数（按坐标键 "x,y,z" 持久化，跨风暴保留直至修复/拆走/彻底损毁）。 */
		public final Map<String, Integer> machineDamage = new HashMap<String, Integer>();
		/** 风暴结束后 30 分钟内蚀墙酸鸦远距袭扰窗口剩余时长（ticks）。 */
		public int postStormShrikeWindowTicks = 0;
		/** 风暴后每 5 分钟一次 45% 判定冷却（ticks）。 */
		public int postStormShrikeCheckCooldown = 0;

		public StormData(String name) {
			super(name);
		}

		public StormData() {
			super(DATA_NAME);
		}

		@Override
		public void readFromNBT(NBTTagCompound nbt) {
			this.state = nbt.getInteger("state");
			this.stateElapsed = nbt.getLong("elapsed");
			this.stateDuration = nbt.getLong("duration");
			this.windAngle = nbt.getFloat("windAngle");
			this.forecastErrorFactor = nbt.hasKey("errFactor") ? nbt.getFloat("errFactor") : 1.0F;
			if(this.forecastErrorFactor < 0.75F || this.forecastErrorFactor > 1.25F) {
				this.forecastErrorFactor = 1.0F;
			}
			this.postStormShrikeWindowTicks = Math.max(0, nbt.getInteger("postStormWin"));
			this.postStormShrikeCheckCooldown = Math.max(0, nbt.getInteger("postStormCd"));
			this.machineDamage.clear();
			NBTTagList list = nbt.getTagList("dmg", 10);
			for(int i = 0; i < list.tagCount(); i++) {
				NBTTagCompound e = list.getCompoundTagAt(i);
				String key = e.getString("k");
				int val = e.getInteger("v");
				if(key != null && !key.isEmpty() && val > 0) {
					this.machineDamage.put(key, Integer.valueOf(val));
				}
			}
		}

		@Override
		public void writeToNBT(NBTTagCompound nbt) {
			nbt.setInteger("state", this.state);
			nbt.setLong("elapsed", this.stateElapsed);
			nbt.setLong("duration", this.stateDuration);
			nbt.setFloat("windAngle", this.windAngle);
			nbt.setFloat("errFactor", this.forecastErrorFactor);
			nbt.setInteger("postStormWin", this.postStormShrikeWindowTicks);
			nbt.setInteger("postStormCd", this.postStormShrikeCheckCooldown);
			NBTTagList list = new NBTTagList();
			for(Map.Entry<String, Integer> ent : this.machineDamage.entrySet()) {
				if(ent.getValue() == null || ent.getValue().intValue() <= 0) continue;
				NBTTagCompound e = new NBTTagCompound();
				e.setString("k", ent.getKey());
				e.setInteger("v", ent.getValue().intValue());
				list.appendTag(e);
			}
			nbt.setTag("dmg", list);
		}
	}

	private static float rollForecastError(World world) {
		return 0.75F + world.rand.nextFloat() * 0.50F;
	}

	public static StormData getData(World world) {
		if(world == null || world.perWorldStorage == null) return null;
		StormData data = (StormData) world.perWorldStorage.loadData(StormData.class, DATA_NAME);
		if(data == null) {
			data = new StormData(DATA_NAME);
			long day = getPlanetaryDayTicks(world);
			data.state = STATE_CALM;
			data.stateElapsed = 0L;
			data.stateDuration = computeCalmDuration(world, day);
			data.windAngle = world.rand.nextFloat() * (float) (Math.PI * 2.0D);
			data.forecastErrorFactor = rollForecastError(world);
			world.perWorldStorage.setData(DATA_NAME, data);
			data.markDirty();
		}
		return data;
	}

	private static long computeCalmDuration(World world, long day) {
		if(EuropaSpaceCompat.isEelooModeActive()) {
			// 航天版：风暴间隔为行星日的一半（平静期 0.35 + 预警期 0.15 = 0.50 行星日）
			return Math.max(1_200L, Math.round(day * 0.35D));
		}
		return Math.round(day * (3.5D + world.rand.nextDouble() * 2.0D));
	}

	private static long computeWarningDuration(long day) {
		if(EuropaSpaceCompat.isEelooModeActive()) {
			return Math.max(600L, Math.round(day * 0.15D));
		}
		return day; // 原版 HBM：严格提前 1 个游戏日（24,000 ticks）
	}

	private static long computeStormDuration(World world, boolean fixedForCommand) {
		if(EuropaSpaceCompat.isEelooModeActive()) {
			// 航天版：风暴持续时间增加一半（×1.5 倍：4.5 ~ 6.75 分钟）
			return fixedForCommand ? 6_300L : (5_400L + world.rand.nextInt(2_701));
		}
		return fixedForCommand ? 4_200L : (3_600L + world.rand.nextInt(1_801));
	}

	/**
	 * 获取当前星球一昼夜长度（tick）：
	 * <ul>
	 *   <li>航天版 Eeloo：反射读取 {@code CelestialBody.getRotationalPeriod(world)}；</li>
	 *   <li>原版 HBM：标准游戏内一天 {@code 24,000} ticks。</li>
	 * </ul>
	 */
	public static long getPlanetaryDayTicks(World world) {
		if(world != null && EuropaSpaceCompat.isEelooModeActive()) {
			if(!spacePeriodChecked) {
				spacePeriodChecked = true;
				try {
					Class<?> cBody = Class.forName("com.hbm.dim.CelestialBody");
					mGetRotationalPeriod = cBody.getMethod("getRotationalPeriod", World.class);
				} catch(Throwable ignored) {}
			}
			if(mGetRotationalPeriod != null) {
				try {
					Object res = mGetRotationalPeriod.invoke(null, world);
					if(res instanceof Number) {
						long ticks = Math.round(((Number) res).doubleValue());
						if(ticks >= 6_000L && ticks <= 1_200_000L) {
							return ticks;
						}
					}
				} catch(Throwable ignored) {}
			}
		}
		return 24_000L;
	}

	/** 抽取下一次风暴的全新随机水平风向角（保证与上次方向相差至少 45°）。 */
	public static float pickNextWindAngle(World world, float prevAngle) {
		float delta = (float) (Math.PI * 0.25D + world.rand.nextDouble() * Math.PI * 1.5D);
		float next = (prevAngle + delta) % (float) (Math.PI * 2.0D);
		if(next < 0.0F) next += (float) (Math.PI * 2.0D);
		return next;
	}

	/** 根据风向角返回 8 方位本地化键名（风吹去的方向 / 来风方向：此处按气象习惯显示来风方向，如「东南风」）。 */
	public static String getWindDirectionLangKey(float windAngle) {
		// windVec = (cos(a), sin(a)) 为风吹去方向，来风方向为 (-cos(a), -sin(a))
		double fromX = -Math.cos(windAngle); // +X = 东
		double fromZ = -Math.sin(windAngle); // +Z = 南
		double deg = Math.toDegrees(Math.atan2(fromZ, fromX));
		if(deg < 0.0D) deg += 360.0D;
		int octant = ((int) Math.round(deg / 45.0D)) & 7;
		// 0=E, 1=SE, 2=S, 3=SW, 4=W, 5=NW, 6=N, 7=NE
		switch(octant) {
			case 0: return "mnga.europa.wind.e";
			case 1: return "mnga.europa.wind.se";
			case 2: return "mnga.europa.wind.s";
			case 3: return "mnga.europa.wind.sw";
			case 4: return "mnga.europa.wind.w";
			case 5: return "mnga.europa.wind.nw";
			case 6: return "mnga.europa.wind.n";
			default: return "mnga.europa.wind.ne";
		}
	}

	/** 计算当前阶段强度 [0..1]：预警期从 0 缓慢升至 1，风暴期快速爬升至 1 并在末尾平滑回落。 */
	public static float computeIntensity(StormData data) {
		if(data == null || data.state == STATE_CALM || data.stateDuration <= 0L) return 0.0F;
		float prog = MathHelper.clamp_float((float) data.stateElapsed / (float) data.stateDuration, 0.0F, 1.0F);
		if(data.state == STATE_WARNING) {
			return prog;
		}
		// STORM：前 6% 迅速起风、中段满强度、末 12% 渐息
		if(prog < 0.06F) return prog / 0.06F;
		if(prog > 0.88F) return Math.max(0.0F, (1.0F - prog) / 0.12F);
		return 1.0F;
	}

	/** 计算当前大气压读数（kPa）：平静 ~101.3，预警骤降 101.3 → 76.0，风暴最低 68.5。 */
	public static float computePressureKpa(StormData data, long worldTick) {
		float ripple = (float) Math.sin(worldTick * 0.015D) * 0.25F;
		if(data == null || data.state == STATE_CALM) {
			return 101.3F + ripple;
		}
		float prog = (data.stateDuration > 0L)
				? MathHelper.clamp_float((float) data.stateElapsed / (float) data.stateDuration, 0.0F, 1.0F)
				: 0.0F;
		if(data.state == STATE_WARNING) {
			// 非线性加速骤降：前段微降、临近爆发大幅跌落
			float drop = (float) Math.pow(prog, 1.35D) * 25.3F;
			return 101.3F - drop + ripple;
		}
		// STORM
		float inten = computeIntensity(data);
		return 76.0F - inten * 7.5F + (1.0F - inten) * 20.0F + ripple;
	}

	/** 判断该欧罗巴世界当前是否正处于强风风暴爆发期。 */
	public static boolean isStormActive(World world) {
		if(world == null || world.isRemote || !EuropaLostMode.isEuropaWorld(world)) return false;
		StormData data = getData(world);
		return data != null && data.state == STATE_STORM && computeIntensity(data) > 0.15F;
	}

	/** 服务端每 tick 驱动欧罗巴风暴状态机、实体风压推力、机器迎风风蚀与客户端状态同步。 */
	public static void tickWorld(World world) {
		if(world == null || world.isRemote || !EuropaLostMode.isEuropaWorld(world)) return;
		StormData data = getData(world);
		if(data == null) return;

		if(data.stateDuration <= 0L) {
			long day = getPlanetaryDayTicks(world);
			data.state = STATE_CALM;
			data.stateElapsed = 0L;
			data.stateDuration = computeCalmDuration(world, day);
			data.markDirty();
		} else if(EuropaSpaceCompat.isEelooModeActive()) {
			// 兼容旧航天版存档：若旧平静/预警时长仍为数个行星日，自动收缩至新的半个行星日间隔
			long day = getPlanetaryDayTicks(world);
			if(data.state == STATE_CALM) {
				long cap = Math.max(1_200L, Math.round(day * 0.35D));
				if(data.stateDuration > cap) {
					data.stateDuration = cap;
					data.markDirty();
				}
			} else if(data.state == STATE_WARNING) {
				long cap = Math.max(600L, Math.round(day * 0.15D));
				if(data.stateDuration > cap) {
					data.stateDuration = cap;
					data.markDirty();
				}
			}
		}

		data.stateElapsed++;
		if(data.stateElapsed >= data.stateDuration) {
			advancePhase(world, data);
		}

		// 每 200 tick 定期标脏保存进度
		if((world.getTotalWorldTime() % 200L) == 0L) {
			data.markDirty();
		}

		// 风暴爆发期间：1) 顺风气动力推力；2) 每 1 秒 (20 ticks) 结算无遮挡机器体积风蚀
		if(data.state == STATE_STORM) {
			float intensity = computeIntensity(data);
			if(intensity > 0.15F) {
				applyWindPushToEntities(world, data.windAngle, intensity);
			}
			if((world.getTotalWorldTime() % EROSION_INTERVAL_TICKS) == 0L && intensity > 0.25F) {
				tickExposedMachineErosion(world, data);
			}
		} else if(data.postStormShrikeWindowTicks > 0) {
			// 暴风结束后 30 分钟内：每 5 分钟触发一次 45% 蚀墙酸鸦远距来袭判定
			data.postStormShrikeWindowTicks--;
			if(data.postStormShrikeCheckCooldown > 0) {
				data.postStormShrikeCheckCooldown--;
			}
			if(data.postStormShrikeCheckCooldown <= 0) {
				data.postStormShrikeCheckCooldown = POST_STORM_SHRIKE_CHECK_INTERVAL;
				boolean triggered = com.makentmgreatagain.europa.entity.EuropaFishSpawner.onPostStormShrikeCheck(world, data.windAngle);
				if(triggered) {
					// 每次风暴后最多触发 1 波蚀墙酸鸦袭扰，避免 30 分钟内连环刷出多波
					data.postStormShrikeWindowTicks = 0;
					data.postStormShrikeCheckCooldown = 0;
				}
				data.markDirty();
			}
		}

		// 绿色酸雨期间：每 2 秒 (40 ticks) 结算露天无顶棚遮挡机器的酸雨腐蚀（效率为风暴的一半）
		if(world.isRaining() && (world.getTotalWorldTime() % RAIN_EROSION_INTERVAL_TICKS) == 0L) {
			tickRainExposedMachineErosion(world, data);
		}

		// 每 20 tick (1 秒) 同步风暴/气压/风向状态至欧罗巴维度内所有在线玩家
		if((world.getTotalWorldTime() % 20L) == 0L) {
			syncToWorldPlayers(world, data);
		}
	}

	private static void advancePhase(World world, StormData data) {
		long day = getPlanetaryDayTicks(world);
		if(data.state == STATE_CALM) {
			data.state = STATE_WARNING;
			data.stateElapsed = 0L;
			data.stateDuration = computeWarningDuration(day);
			data.windAngle = pickNextWindAngle(world, data.windAngle);
			data.forecastErrorFactor = rollForecastError(world);
			MACHINE_CACHE.clear();
		} else if(data.state == STATE_WARNING) {
			data.state = STATE_STORM;
			data.stateElapsed = 0L;
			data.stateDuration = computeStormDuration(world, false);
			data.postStormShrikeWindowTicks = 0;
			data.postStormShrikeCheckCooldown = 0;
			MACHINE_CACHE.clear();
			// 风暴爆发时有 50% 概率裹挟绿色酸雨形成「强风酸雨暴」（仅在原版主世界欧罗巴直接触发天气，不干扰航天版 Kerbin）
			if(world.getWorldInfo() != null && !EuropaSpaceCompat.isEelooModeActive()
					&& !world.isRaining() && world.rand.nextFloat() < 0.50F) {
				int rainDur = (int) Math.min(Integer.MAX_VALUE, Math.max(1200L, data.stateDuration + 600L));
				world.getWorldInfo().setRaining(true);
				world.getWorldInfo().setRainTime(rainDur);
				world.getWorldInfo().setThundering(false);
			}
		} else {
			data.state = STATE_CALM;
			data.stateElapsed = 0L;
			data.stateDuration = computeCalmDuration(world, day);
			data.forecastErrorFactor = rollForecastError(world);
			// 暴风刚结束：开启 30 分钟后风蚀墙酸鸦远距袭扰窗口（首个判定延后 5 分钟，避免刚停风就突然刷怪）
			data.postStormShrikeWindowTicks = POST_STORM_SHRIKE_WINDOW_TICKS;
			data.postStormShrikeCheckCooldown = POST_STORM_SHRIKE_CHECK_INTERVAL;
			MACHINE_CACHE.clear();
		}
		data.markDirty();
		syncToWorldPlayers(world, data);
	}

	/** 指令/测试强制切换状态。 */
	public static void forcePhase(World world, int targetState, boolean rerollWind) {
		StormData data = getData(world);
		if(data == null) return;
		long day = getPlanetaryDayTicks(world);
		if(rerollWind) {
			data.windAngle = pickNextWindAngle(world, data.windAngle);
		}
		int prevState = data.state;
		data.state = targetState;
		data.stateElapsed = 0L;
		data.forecastErrorFactor = rollForecastError(world);
		MACHINE_CACHE.clear();
		if(targetState == STATE_WARNING) {
			data.stateDuration = computeWarningDuration(day);
		} else if(targetState == STATE_STORM) {
			data.stateDuration = computeStormDuration(world, true);
			data.postStormShrikeWindowTicks = 0;
			data.postStormShrikeCheckCooldown = 0;
		} else {
			data.stateDuration = computeCalmDuration(world, day);
			if(prevState == STATE_STORM) {
				data.postStormShrikeWindowTicks = POST_STORM_SHRIKE_WINDOW_TICKS;
				data.postStormShrikeCheckCooldown = POST_STORM_SHRIKE_CHECK_INTERVAL;
			}
		}
		data.markDirty();
		syncToWorldPlayers(world, data);
	}

	public static void syncToPlayer(EntityPlayer player) {
		if(!(player instanceof EntityPlayerMP) || player.worldObj == null || ModNetwork.NETWORK == null) return;
		if(!EuropaLostMode.isEuropaWorld(player.worldObj)) {
			ModNetwork.NETWORK.sendTo(new EuropaStormSyncPacket(STATE_CALM, 0.0F, 0.0F, 101.3F, 0), (EntityPlayerMP) player);
			return;
		}
		StormData data = getData(player.worldObj);
		if(data == null) return;
		int rem = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, data.stateDuration - data.stateElapsed));
		ModNetwork.NETWORK.sendTo(
				new EuropaStormSyncPacket(data.state, data.windAngle, computeIntensity(data),
						computePressureKpa(data, player.worldObj.getTotalWorldTime()), rem),
				(EntityPlayerMP) player);
	}

	private static void syncToWorldPlayers(World world, StormData data) {
		if(world == null || world.playerEntities == null || ModNetwork.NETWORK == null) return;
		int rem = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, data.stateDuration - data.stateElapsed));
		float inten = computeIntensity(data);
		float press = computePressureKpa(data, world.getTotalWorldTime());
		for(int i = 0; i < world.playerEntities.size(); i++) {
			Object o = world.playerEntities.get(i);
			if(o instanceof EntityPlayerMP) {
				ModNetwork.NETWORK.sendTo(
						new EuropaStormSyncPacket(data.state, data.windAngle, inten, press, rem),
						(EntityPlayerMP) o);
			}
		}
	}

	// =========================================================================
	// 1. 强风气动力推力（暴露在迎风侧的室外实体受强风吹偏/顺风加速）
	// =========================================================================

	private static void applyWindPushToEntities(World world, float windAngle, float intensity) {
		if(world.loadedEntityList == null || world.loadedEntityList.isEmpty()) return;
		double wx = Math.cos(windAngle);
		double wz = Math.sin(windAngle);
		// 周期阵风起伏（0.65 .. 1.35），更有真实火星狂风一阵阵袭来的压迫感
		double gust = 1.0D + 0.35D * Math.sin(world.getTotalWorldTime() * 0.07D);
		double basePush = 0.042D * intensity * gust;

		int n = world.loadedEntityList.size();
		for(int i = 0; i < n; i++) {
			Object obj = world.loadedEntityList.get(i);
			if(!(obj instanceof Entity)) continue;
			Entity ent = (Entity) obj;
			if(ent.isDead || ent.isInWater()) continue;

			boolean isHoverboat = (ent instanceof EntityAcidHoverboat);
			if(!(ent instanceof EntityLivingBase) && !isHoverboat) continue;
			if(ent instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem
					&& ((com.makentmgreatagain.europa.entity.EntityFluoriteGolem) ent).isDormant()) continue;

			if(ent instanceof com.makentmgreatagain.europa.entity.EntityAcidPitcher) continue;
			if(ent instanceof EntityPlayer) {
				EntityPlayer p = (EntityPlayer) ent;
				if(p.capabilities.isCreativeMode && p.capabilities.isFlying) continue;
				if(p.ridingEntity instanceof EntityAcidHoverboat
						|| p.ridingEntity instanceof com.makentmgreatagain.europa.entity.EntityAcidPitcher) continue;
			}

			int ex = MathHelper.floor_double(ent.posX);
			int ey = MathHelper.floor_double(ent.posY + Math.max(0.6D, ent.height * 0.65D));
			int ez = MathHelper.floor_double(ent.posZ);
			if(ey < 2 || ey > 253) continue;

			// 头顶有顶棚遮挡或身处海床地下（y < SEA_LEVEL 且不露天）→ 免受风推
			if(world.blockExists(ex, ey, ez)) {
				if(world.getPrecipitationHeight(ex, ez) > ey + 1) continue;
				if(ey < EuropaLostMode.SEA_LEVEL && !world.canBlockSeeTheSky(ex, ey + 1, ez)) continue;
			}

			// 洁净室内或迎风方向 16 格内有方块/墙体/机器遮挡 → 免受风推
			if(EuropaCleanRoomManager.getAtmosphereHaze(world, ex, ey, ez) < 0.35F) continue;
			if(isPointShieldedUpwind(world, ent.posX, ent.posY + ent.height * 0.45D, ent.posZ, wx, wz, 16)) {
				continue;
			}

			double mult = isHoverboat ? 0.52D : (ent.isSneaking() ? 0.55D : 1.0D);
			if(ent instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem
					|| ent instanceof com.makentmgreatagain.europa.entity.EntityBoneSpider
					|| ent instanceof com.makentmgreatagain.europa.entity.EntitySilicaWheel
					|| ent instanceof com.makentmgreatagain.europa.entity.EntitySeabedCentipede) {
				mult *= 0.20D;
			}
			if(ent instanceof EntityPlayer && ((EntityPlayer) ent).capabilities.isCreativeMode) {
				mult *= 0.25D;
			}
			double pushX = wx * basePush * mult;
			double pushZ = wz * basePush * mult;
			ent.motionX += pushX;
			ent.motionZ += pushZ;
			// 限制被风吹出的最大顺风速度，避免穿墙或弹飞过头
			double horiz = Math.sqrt(ent.motionX * ent.motionX + ent.motionZ * ent.motionZ);
			double cap = isHoverboat ? 0.72D : 0.42D;
			if(horiz > cap) {
				double s = cap / horiz;
				ent.motionX *= s;
				ent.motionZ *= s;
			}
			if(ent instanceof EntityPlayerMP || isHoverboat) {
				ent.velocityChanged = true;
			}
		}
	}

	// =========================================================================
	// 2. 迎风无墙遮挡机器：按实际碰撞体积格数，每 1 秒损失 1 格，损毁完立即带音效消失（带结构与遮挡缓存保性能）
	// =========================================================================

	private static void tickExposedMachineErosion(World world, StormData data) {
		if(world.loadedTileEntityList == null || world.loadedTileEntityList.isEmpty()) return;
		double wx = Math.cos(data.windAngle);
		double wz = Math.sin(data.windAngle);
		if(Float.isNaN(cachedWindAngle) || Math.abs(cachedWindAngle - data.windAngle) > 0.001F) {
			MACHINE_CACHE.clear();
			cachedWindAngle = data.windAngle;
		}
		long now = world.getTotalWorldTime();
		int dim = world.provider != null ? world.provider.dimensionId : 0;

		List<TileEntity> snapshot = new ArrayList<TileEntity>(world.loadedTileEntityList);
		boolean dirty = false;

		for(int i = 0; i < snapshot.size(); i++) {
			TileEntity te = snapshot.get(i);
			if(te == null || te.isInvalid()) continue;
			int cx = te.xCoord, cy = te.yCoord, cz = te.zCoord;
			if(!world.blockExists(cx, cy, cz)) continue;
			Block blk = world.getBlock(cx, cy, cz);
			if(!isStormVulnerableMachine(world, te, blk, cx, cy, cz)) continue;
			// 所有防御炮塔、原版与附属排液管及多用途大气采集机在暴风中免疫风蚀损毁（但露天酸雨仍会正常腐蚀）
			if(isTurretMachine(te, blk)) continue;
			if(isDrainPipeMachine(te, blk)) continue;
			if(te instanceof com.makentmgreatagain.tileentity.TileEntitySelectiveIntake) continue;

			// 正压洁净室内完全受墙体与气压保护
			if(EuropaCleanRoomManager.getAtmosphereHaze(world, cx, cy, cz) < 0.35F) continue;

			String cacheKey = dim + ":" + cx + "," + cy + "," + cz;
			int meta = world.getBlockMetadata(cx, cy, cz);
			MachineCacheEntry entry = MACHINE_CACHE.get(cacheKey);
			if(entry == null || entry.block != blk || entry.meta != meta) {
				entry = new MachineCacheEntry(blk, meta, computeMachineCollisionFootprint(world, blk, cx, cy, cz));
				MACHINE_CACHE.put(cacheKey, entry);
			}

			// 防风墙遮挡每 40 tick (2 秒) 按节点错峰复检一次，大幅降低射线查询开销
			if(now - entry.lastShieldCheckTick >= 40L) {
				entry.shielded = isMachineShieldedByWall(world, blk,
						entry.minX, entry.maxX, entry.minY, entry.maxY, entry.minZ, entry.maxZ, wx, wz);
				entry.lastShieldCheckTick = now + ((cx ^ cz) & 1) * 20L;
			}
			if(entry.shielded) continue;

			// 补齐头顶遮挡检测（getPrecipitationHeight）与海床地下拦截，确保海床下方/洞穴内机器不受风蚀
			if(now - entry.lastRainCheckTick >= 40L) {
				entry.rainShielded = isMachineShieldedFromRain(world,
						entry.minX, entry.maxX, entry.maxY, entry.minZ, entry.maxZ);
				entry.lastRainCheckTick = now + ((cx ^ cz) & 1) * 20L;
			}
			if(entry.rainShielded) continue;
			if(entry.maxY < EuropaLostMode.SEA_LEVEL) {
				int midX = (entry.minX + entry.maxX) >> 1;
				int midZ = (entry.minZ + entry.maxZ) >> 1;
				if(!world.canBlockSeeTheSky(midX, entry.maxY + 1, midZ)) continue;
			}

			String dmgKey = cx + "," + cy + "," + cz;
			Integer prev = data.machineDamage.get(dmgKey);
			int next = (prev == null ? 0 : prev.intValue()) + 1;
			dirty = true;

			if(next >= entry.volumeBlocks) {
				data.machineDamage.remove(dmgKey);
				MACHINE_CACHE.remove(cacheKey);
				destroyMachineByWind(world, blk, cx, cy, cz,
						entry.minX, entry.maxX, entry.minY, entry.maxY, entry.minZ, entry.maxZ);
			} else {
				data.machineDamage.put(dmgKey, Integer.valueOf(next));
				// 每 3 秒播放一次轻微金属受风震颤声，既提醒玩家又不刷屏音轨
				if((next % 3) == 1) {
					double midX = (entry.minX + entry.maxX) * 0.5D + 0.5D;
					double midY = (entry.minY + entry.maxY) * 0.5D + 0.5D;
					double midZ = (entry.minZ + entry.maxZ) * 0.5D + 0.5D;
					world.playSoundEffect(midX, midY, midZ, "mob.irongolem.hit", 0.48F, 0.72F + world.rand.nextFloat() * 0.22F);
				}
			}
		}

		// 每 5 秒做一次轻量清理（移除已被拆走的机器残留记录）
		if((now % 100L) == 0L && !data.machineDamage.isEmpty()) {
			Iterator<Map.Entry<String, Integer>> it = data.machineDamage.entrySet().iterator();
			while(it.hasNext()) {
				String[] parts = it.next().getKey().split(",");
				if(parts.length != 3) {
					it.remove();
					dirty = true;
					continue;
				}
				try {
					int x = Integer.parseInt(parts[0]);
					int y = Integer.parseInt(parts[1]);
					int z = Integer.parseInt(parts[2]);
					if(world.blockExists(x, y, z) && world.getTileEntity(x, y, z) == null) {
						it.remove();
						dirty = true;
					}
				} catch(NumberFormatException ex) {
					it.remove();
					dirty = true;
				}
			}
		}
		if(dirty) {
			data.markDirty();
		}
	}

	/**
	 * 绿色酸雨露天机器腐蚀（效率为强风酸雾暴的一半：每 2 秒累计损失 1 格碰撞体积）。
	 * <ul>
	 *   <li>只要机器正上方有任意挡雨方块（石顶、金属顶、玻璃顶、台阶等）或处于正压洁净室内，即完全免疫酸雨腐蚀；</li>
	 *   <li>共享 {@link StormData#machineDamage} 与 {@link #MACHINE_CACHE}，损毁至满体积后同样无残留解体。</li>
	 * </ul>
	 */
	private static void tickRainExposedMachineErosion(World world, StormData data) {
		if(world.loadedTileEntityList == null || world.loadedTileEntityList.isEmpty()) return;
		long now = world.getTotalWorldTime();
		int dim = world.provider != null ? world.provider.dimensionId : 0;

		List<TileEntity> snapshot = new ArrayList<TileEntity>(world.loadedTileEntityList);
		// 每轮按维度仅收集一次火山核心坐标，后续所有露天机器复用同一份列表（仍保留服务端种子判定）
		ChunkProviderEuropaLost.VolcanoHeartSnapshot volcanoHearts =
				ChunkProviderEuropaLost.collectVolcanoHearts(world, snapshot);
		boolean dirty = false;

		for(int i = 0; i < snapshot.size(); i++) {
			TileEntity te = snapshot.get(i);
			if(te == null || te.isInvalid()) continue;
			int cx = te.xCoord, cy = te.yCoord, cz = te.zCoord;
			if(!world.blockExists(cx, cy, cz)) continue;
			Block blk = world.getBlock(cx, cy, cz);
			if(!isStormVulnerableMachine(world, te, blk, cx, cy, cz)) continue;

			// 正压洁净室内完全免受酸雨腐蚀
			if(EuropaCleanRoomManager.getAtmosphereHaze(world, cx, cy, cz) < 0.35F) continue;

			String cacheKey = dim + ":" + cx + "," + cy + "," + cz;
			int meta = world.getBlockMetadata(cx, cy, cz);
			MachineCacheEntry entry = MACHINE_CACHE.get(cacheKey);
			if(entry == null || entry.block != blk || entry.meta != meta) {
				entry = new MachineCacheEntry(blk, meta, computeMachineCollisionFootprint(world, blk, cx, cy, cz));
				MACHINE_CACHE.put(cacheKey, entry);
			}

			// 先判顶棚遮挡（使用区块缓存的 getPrecipitationHeight，O(1) 开销），有顶棚的机器直接跳过热区判定
			if(now - entry.lastRainCheckTick >= 40L) {
				entry.rainShielded = isMachineShieldedFromRain(world,
						entry.minX, entry.maxX, entry.maxY, entry.minZ, entry.maxZ);
				entry.lastRainCheckTick = now;
			}
			if(entry.rainShielded) continue;

			// 仅对真正露天的机器复用本轮火山核心快照与确定性种子判定火山高温无雨区
			if(ChunkProviderEuropaLost.isInVolcanoHeatZone(volcanoHearts, cx + 0.5D, cz + 0.5D)) continue;

			String dmgKey = cx + "," + cy + "," + cz;
			Integer prev = data.machineDamage.get(dmgKey);
			int next = (prev == null ? 0 : prev.intValue()) + 1;
			dirty = true;

			if(next >= entry.volumeBlocks) {
				data.machineDamage.remove(dmgKey);
				MACHINE_CACHE.remove(cacheKey);
				destroyMachineByWind(world, blk, cx, cy, cz,
						entry.minX, entry.maxX, entry.minY, entry.maxY, entry.minZ, entry.maxZ);
			} else {
				data.machineDamage.put(dmgKey, Integer.valueOf(next));
				if((next % 3) == 1) {
					double midX = (entry.minX + entry.maxX) * 0.5D + 0.5D;
					double midY = entry.maxY + 0.5D;
					double midZ = (entry.minZ + entry.maxZ) * 0.5D + 0.5D;
					world.playSoundEffect(midX, midY, midZ, "random.fizz", 0.36F, 0.85F + world.rand.nextFloat() * 0.25F);
				}
			}
		}
		if(dirty) {
			data.markDirty();
		}
	}

	/** 判定机器顶面是否被任意挡雨顶棚（含玻璃/台阶/实心方块）完全遮蔽。 */
	private static boolean isMachineShieldedFromRain(World world, int minX, int maxX, int maxY, int minZ, int maxZ) {
		int midX = (minX + maxX) >> 1;
		int midZ = (minZ + maxZ) >> 1;
		if(world.getPrecipitationHeight(midX, midZ) <= maxY + 1) {
			return false;
		}
		if(maxX > minX || maxZ > minZ) {
			if(world.getPrecipitationHeight(minX, minZ) <= maxY + 1) return false;
			if(world.getPrecipitationHeight(maxX, minZ) <= maxY + 1) return false;
			if(world.getPrecipitationHeight(minX, maxZ) <= maxY + 1) return false;
			if(world.getPrecipitationHeight(maxX, maxZ) <= maxY + 1) return false;
		}
		return true;
	}

	/** 判定该 TileEntity/方块是否属于 HBM 防御炮塔（原版与航天版通用 13 种炮塔均继承 TileEntityTurretBaseNT 或位于 turret 包）。 */
	private static boolean isTurretMachine(TileEntity te, Block blk) {
		if(te instanceof TileEntityTurretBaseNT) return true;
		if(te != null && te.getClass().getName().startsWith("com.hbm.tileentity.turret.")) return true;
		if(blk != null && blk.getClass().getName().startsWith("com.hbm.blocks.turret.")) return true;
		return false;
	}

	/** 判定该 TileEntity/方块是否属于 HBM 原版排液管或本附属 4 种排液管（暴风中免疫风蚀，但露天酸雨仍正常腐蚀）。 */
	private static boolean isDrainPipeMachine(TileEntity te, Block blk) {
		if(te instanceof com.hbm.tileentity.machine.TileEntityMachineDrain) return true;
		if(te instanceof com.makentmgreatagain.tileentity.TileEntityMachineDrain) return true;
		if(blk == com.hbm.blocks.ModBlocks.machine_drain) return true;
		if(blk instanceof com.makentmgreatagain.blocks.BlockMachineDrain) return true;
		return false;
	}

	/** 判定该 TileEntity 是否属于暴露室外会被强风吹毁的机器（多方块仅在核心格计一次，排除自然地标/电缆管道/纯家具）。 */
	private static boolean isStormVulnerableMachine(World world, TileEntity te, Block blk, int x, int y, int z) {
		if(blk == null || blk.isAir(world, x, y, z)) return false;
		// 排除欧罗巴自然地标与不可破坏生态块
		if(te instanceof TileEntityVolcanoHeart
				|| te instanceof TileEntityHydrothermalVent
				|| te instanceof TileEntityDeepSeaNodule) {
			return false;
		}
		// 排除家具/酒桶/展示柜、风幕发生器与电缆管道网络节点
		if(te instanceof TileEntityCableBaseNT
				|| te instanceof TileEntityPipeBaseNT
				|| te instanceof TileEntityPipelineBase
				|| te instanceof TileEntityWineCabinet
				|| te instanceof TileEntityDisplayBottle
				|| te instanceof TileEntityBrewVat
				|| te instanceof TileEntityAirCurtainEmitter
				|| te instanceof TileEntityAcidRainCollector
				|| te instanceof TileEntityZircaloyBarrel) {
			return false;
		}
		String cls = te.getClass().getName();
		if(cls.contains("TileEntityProxy") || cls.contains("TileEntityDoor") || cls.contains("TileEntitySign")
				|| cls.contains("TileEntityCrate") || cls.contains("TileEntityVault") || cls.contains("TileEntityRiserPipe")
				|| cls.contains("TileEntityHotGasDuct") || cls.contains("TileEntityPipeAnchor")) {
			return false;
		}

		// 多方块机器（BlockDummyable）只在核心格 (meta >= 12) 统计整机体积，跳过填充格
		if(blk instanceof BlockDummyable) {
			return world.getBlockMetadata(x, y, z) >= BlockDummyable.offset;
		}

		// 单格机器（HBM 机器、本附属机器、正压洗涤机与原版功能方块）
		if(te instanceof TileEntityMachineBase
				|| te instanceof TileEntityPositiveAirScrubber
				|| te instanceof TileEntityFurnace
				|| te instanceof TileEntityBrewingStand
				|| te instanceof TileEntityDispenser
				|| te instanceof TileEntityDropper
				|| te instanceof TileEntityHopper) {
			return true;
		}
		if(te instanceof TileEntityLoadedBase) {
			return cls.startsWith("com.hbm.tileentity.machine.")
					|| cls.startsWith("com.makentmgreatagain.tileentity.");
		}
		return cls.startsWith("com.makentmgreatagain.tileentity.");
	}

	/**
	 * 计算机器的实际碰撞体积包围盒与真实占用碰撞格数：
	 * 返回 {@code [minX, maxX, minY, maxY, minZ, maxZ, volumeBlocks]}。
	 */
	private static int[] computeMachineCollisionFootprint(World world, Block blk, int cx, int cy, int cz) {
		if(blk instanceof BlockDummyable) {
			BlockDummyable db = (BlockDummyable) blk;
			int meta = world.getBlockMetadata(cx, cy, cz);
			int[] dim = db.getDimensions();
			if(dim != null && dim.length == 6 && meta >= BlockDummyable.offset) {
				ForgeDirection dir = ForgeDirection.getOrientation(meta - BlockDummyable.offset);
				int[] rot = MultiblockHandlerXR.rotate(dim, dir);
				if(rot != null && rot.length == 6) {
					int minX = cx - rot[4];
					int maxX = cx + rot[5];
					int minY = Math.max(1, cy - rot[1]);
					int maxY = Math.min(254, cy + rot[0]);
					int minZ = cz - rot[2];
					int maxZ = cz + rot[3];
					int occupied = 0;
					for(int x = minX; x <= maxX; x++) {
						for(int y = minY; y <= maxY; y++) {
							for(int z = minZ; z <= maxZ; z++) {
								if(world.blockExists(x, y, z) && world.getBlock(x, y, z) == db) {
									occupied++;
								}
							}
						}
					}
					if(occupied <= 0) {
						occupied = Math.max(1, (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1));
					}
					return new int[] { minX, maxX, minY, maxY, minZ, maxZ, occupied };
				}
			}
		}
		return new int[] { cx, cx, cy, cy, cz, cz, 1 };
	}

	/** 检查机器迎风面是否被非自身的实心墙体完全遮挡（沿风来方向采样迎风面 1~3 个高度与端点）。 */
	private static boolean isMachineShieldedByWall(World world, Block selfBlock,
			int minX, int maxX, int minY, int maxY, int minZ, int maxZ,
			double windX, double windZ) {
		double midX = (minX + maxX) * 0.5D + 0.5D;
		double midZ = (minZ + maxZ) * 0.5D + 0.5D;
		double midY = (minY + maxY) * 0.5D + 0.5D;

		// 采样迎风面：底、中、顶三层（单格机器去重只查中心点），任一暴露点未被墙体遮挡即视为无墙阻挡
		double[] sampleYs = (maxY > minY)
				? new double[] { minY + 0.5D, midY, maxY + 0.5D }
				: new double[] { midY };

		for(int i = 0; i < sampleYs.length; i++) {
			if(!isPointShieldedUpwind(world, midX, sampleYs[i], midZ, windX, windZ, WINDBREAK_RANGE,
					selfBlock, minX, maxX, minY, maxY, minZ, maxZ)) {
				return false;
			}
		}
		// 宽大机器额外检查左右两端中层，防止半截小柱子挡住整台巨型机器
		if((maxX - minX) >= 3 || (maxZ - minZ) >= 3) {
			double perpX = -windZ;
			double perpZ = windX;
			double span = Math.max(maxX - minX, maxZ - minZ) * 0.4D;
			if(!isPointShieldedUpwind(world, midX + perpX * span, midY, midZ + perpZ * span,
					windX, windZ, WINDBREAK_RANGE, selfBlock, minX, maxX, minY, maxY, minZ, maxZ)) {
				return false;
			}
			if(!isPointShieldedUpwind(world, midX - perpX * span, midY, midZ - perpZ * span,
					windX, windZ, WINDBREAK_RANGE, selfBlock, minX, maxX, minY, maxY, minZ, maxZ)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * 判定方块是否可阻挡强风气流（含实心墙体、玻璃隔断与所有 HBM/附属多方块及单格机器，排除火把/杂草/细管线）。
	 */
	public static boolean isWindBlockingBlock(World world, int x, int y, int z, Block b) {
		if(b == null || b.isAir(world, x, y, z)) return false;
		if(b.isOpaqueCube() || b instanceof BlockDummyable) return true;
		if(b.getMaterial() != null && b.getMaterial().blocksMovement() && b.getMaterial().isSolid()) {
			// 玻璃块（如铒玻璃、防爆玻璃）、机器单方块、整块墙体均可有效挡风；排除薄栅栏/告示牌/压力板
			double dx = b.getBlockBoundsMaxX() - b.getBlockBoundsMinX();
			double dy = b.getBlockBoundsMaxY() - b.getBlockBoundsMinY();
			double dz = b.getBlockBoundsMaxZ() - b.getBlockBoundsMinZ();
			if(dy >= 0.75D && dx >= 0.50D && dz >= 0.50D) {
				return true;
			}
		}
		return false;
	}

	/** 通用上风遮挡探测（供客户端风沙粒子剔除与服务端实体风推共用）。 */
	public static boolean isPointShieldedUpwind(World world, double sx, double sy, double sz,
			double windX, double windZ, int range) {
		return isPointShieldedUpwind(world, sx, sy, sz, windX, windZ, range, null, -1, -1, -1, -1, -1, -1);
	}

	/** 沿上风方向 (-windX, -windZ) 做 1 格步进射线探测，遇到非本机挡风方块/墙体/机器即视为有阻挡。 */
	private static boolean isPointShieldedUpwind(World world, double sx, double sy, double sz,
			double windX, double windZ, int range,
			Block selfBlock, int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
		int by = MathHelper.floor_double(sy);
		if(by < 1 || by > 254) return false;
		for(int step = 1; step <= range; step++) {
			int bx = MathHelper.floor_double(sx - windX * step);
			int bz = MathHelper.floor_double(sz - windZ * step);
			if(selfBlock != null && bx >= minX && bx <= maxX && by >= minY && by <= maxY && bz >= minZ && bz <= maxZ) {
				continue;
			}
			if(!world.blockExists(bx, by, bz)) return false;
			Block b = world.getBlock(bx, by, bz);
			if(b == null || b.isAir(world, bx, by, bz)) continue;
			if(selfBlock != null && b == selfBlock) continue;
			if(isWindBlockingBlock(world, bx, by, bz, b)) {
				return true;
			}
		}
		return false;
	}

	/** 机器被强风彻底吹毁：播放解体音效，完整清空机器核心与全部多方块填充格使其彻底消失（不掉落机器）。 */
	private static void destroyMachineByWind(World world, Block blk, int cx, int cy, int cz,
			int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
		double midX = (minX + maxX) * 0.5D + 0.5D;
		double midY = (minY + maxY) * 0.5D + 0.5D;
		double midZ = (minZ + maxZ) * 0.5D + 0.5D;

		// 强力金属解体坍塌音效
		world.playSoundEffect(midX, midY, midZ, "hbm:block.debris", 2.4F, 0.78F);
		world.playSoundEffect(midX, midY, midZ, "mob.irongolem.death", 1.8F, 0.65F);
		world.playSoundEffect(midX, midY, midZ, "random.explode", 1.4F, 0.75F);

		// 清空内部库存，避免 breakBlock 往外喷散物品
		clearInventoryQuietly(world.getTileEntity(cx, cy, cz));

		if(blk instanceof BlockDummyable) {
			boolean prevSafe = BlockDummyable.safeRem;
			BlockDummyable.safeRem = true;
			try {
				for(int x = minX; x <= maxX; x++) {
					for(int y = minY; y <= maxY; y++) {
						for(int z = minZ; z <= maxZ; z++) {
							if(!world.blockExists(x, y, z)) continue;
							if(world.getBlock(x, y, z) == blk) {
								clearInventoryQuietly(world.getTileEntity(x, y, z));
								world.removeTileEntity(x, y, z);
								world.setBlockToAir(x, y, z);
							}
						}
					}
				}
			} finally {
				BlockDummyable.safeRem = prevSafe;
			}
		} else {
			world.removeTileEntity(cx, cy, cz);
			world.setBlockToAir(cx, cy, cz);
		}
	}

	/** 维度卸载时清理该维度的机器遮蔽缓存条目。 */
	public static void clearDimension(int dimId) {
		if(MACHINE_CACHE.isEmpty()) return;
		String prefix = dimId + ":";
		java.util.Iterator<String> it = MACHINE_CACHE.keySet().iterator();
		while(it.hasNext()) {
			String k = it.next();
			if(k != null && k.startsWith(prefix)) {
				it.remove();
			}
		}
	}

	/** 停服/切换存档时清空所有风蚀遮蔽缓存与瞬时风向缓存，防止跨存档残留冻结计时。 */
	public static void clearAllServerState() {
		MACHINE_CACHE.clear();
		cachedWindAngle = Float.NaN;
	}

	private static void clearInventoryQuietly(TileEntity te) {
		if(te instanceof IInventory) {
			IInventory inv = (IInventory) te;
			int sz = inv.getSizeInventory();
			for(int i = 0; i < sz; i++) {
				try {
					inv.setInventorySlotContents(i, null);
				} catch(Throwable ignored) {}
			}
		}
	}
}
