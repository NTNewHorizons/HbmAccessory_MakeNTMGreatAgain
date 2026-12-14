package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.hbm.handler.pollution.PollutionHandler.PollutionType;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Corrosive;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.hbm.inventory.fluid.trait.FT_Poison;
import com.hbm.inventory.fluid.trait.FT_Polluting;
import com.hbm.inventory.fluid.trait.FluidTrait;
import com.hbm.inventory.fluid.trait.FluidTrait.FluidReleaseType;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

/**
 * 欧罗巴正压洁净室的房间级 O(1) 混匀人造大气气池（每秒 / 20 ticks 结算一次）：
 * <ul>
 *   <li>基准容积 {@code baseCapacity = volume * 1000F}（1 格空间 = 1000 mB）；</li>
 *   <li>主气体：{@code oxygenMb}、{@code co2Mb}、{@code rawEelooAirMb}（新建密闭室默认 100% 原始毒雾）；</li>
 *   <li>可消散/可洗涤气体：{@code steamMb}（室内自然衰减）、{@code smokeMb}（洗涤机慢速清除）；</li>
 *   <li>顽固杂气：{@code otherGases}（其余所有气态流体，不可被洗涤机消除，只能打通室内外缓慢泄压，
 *       且通过撑大 {@code totalGas} 自动挤压 {@code o2Ratio} 上限）；</li>
 *   <li>支持 NBT 持久化、房间分舱按容积比例拷贝与破口按 5%–15%/s 缓慢泄压（防敲一格墙瞬间清杂气逃课）。</li>
 * </ul>
 */
public final class EuropaRoomAtmosphere {

	public static final int STATUS_SEALED = 0;
	public static final int STATUS_DEPRESSURIZING = 1;
	public static final int STATUS_OVERSIZED = 2;
	public static final int STATUS_UNSEALED = 3;

	/** 正压空气洗涤机稳态目标：25% O2 + 75% CO2（与 TileEntitySelectiveIntake 室内抽 CO2 保持一致）。 */
	public static final float TARGET_O2_FRAC = 0.25F;
	public static final float TARGET_CO2_FRAC = 0.75F;

	/** 单台洗涤机产氧速率（mB/s）：纯电 440 mB/s，通水/通氧增效 640 mB/s（仅清洗并产氧，不清除过量 CO2，需进气机+排液管排向室外）。 */
	public static final float SCRUBBER_RATE_DRY = 440.0F;
	public static final float SCRUBBER_RATE_WET = 640.0F;
	/** 普通烟雾（SMOKE）清除速率（mB/s）：纯电 240 mB/s，通水/通氧增效 400 mB/s（清洗期间产氧效率降至 70%）。 */
	public static final float SMOKE_CLEAN_RATE_DRY = 240.0F;
	public static final float SMOKE_CLEAN_RATE_WET = 400.0F;

	/** 室内顽固杂气条目数上限，防止极端情况无限膨胀 NBT。 */
	private static final int MAX_OTHER_GAS_TYPES = 32;

	private int volume;
	private float baseCapacity;
	private float oxygenMb;
	private float co2Mb;
	private float rawEelooAirMb;
	private float steamMb;
	private float smokeMb;
	private final Map<String, Float> otherGases = new HashMap<String, Float>();

	private int status = STATUS_UNSEALED;
	private int breachCount = 0;

	public EuropaRoomAtmosphere() {
		this(1, 1.0F);
	}

	/**
	 * 初始化房间气池。
	 * @param volume 房间格数（>= 1）
	 * @param initialHaze 初始雾霾度（1.0 = 全是原始 Eeloo 大气，0.0 = 已净化为 25% O2 + 75% CO2）
	 */
	public EuropaRoomAtmosphere(int volume, float initialHaze) {
		this.volume = Math.max(1, volume);
		this.baseCapacity = this.volume * 1000.0F;
		float h = clamp01(initialHaze);
		this.rawEelooAirMb = this.baseCapacity * h;
		float clean = this.baseCapacity * (1.0F - h);
		this.oxygenMb = clean * TARGET_O2_FRAC;
		this.co2Mb = clean * TARGET_CO2_FRAC;
		this.steamMb = 0.0F;
		this.smokeMb = 0.0F;
	}

	/** 按给定目标格数等比复制当前气池（用于关闭气闸门分舱或拆毁洗涤机转交残留室）。 */
	public synchronized EuropaRoomAtmosphere copyScaledToVolume(int newVolume) {
		int v = Math.max(1, newVolume);
		EuropaRoomAtmosphere copy = new EuropaRoomAtmosphere(v, 1.0F);
		float ratio = (this.baseCapacity > 1.0F) ? ((v * 1000.0F) / this.baseCapacity) : 1.0F;
		copy.oxygenMb = this.oxygenMb * ratio;
		copy.co2Mb = this.co2Mb * ratio;
		copy.rawEelooAirMb = this.rawEelooAirMb * ratio;
		copy.steamMb = this.steamMb * ratio;
		copy.smokeMb = this.smokeMb * ratio;
		copy.otherGases.clear();
		for(Map.Entry<String, Float> e : this.otherGases.entrySet()) {
			float amt = e.getValue().floatValue() * ratio;
			if(amt >= 1.0F) {
				copy.otherGases.put(e.getKey(), Float.valueOf(amt));
			}
		}
		copy.status = this.status;
		copy.breachCount = this.breachCount;
		return copy;
	}

	/** 房间体积变化（例如开合室内非外墙隔断门、在室内摆方块）时平滑适配基准容积，不凭空清空顽固杂气。 */
	public synchronized void adaptVolume(int newVolume) {
		int v = Math.max(1, newVolume);
		if(v == this.volume) return;
		float oldCap = this.baseCapacity;
		float newCap = v * 1000.0F;
		this.volume = v;
		this.baseCapacity = newCap;

		if(newCap > oldCap) {
			// 空间变大：新增空间默认填充原始 Eeloo 大气（若只是放置/拆方块微小变化 <= 20 格，则保持现有气体比例不突兀冒雾）
			float added = newCap - oldCap;
			if(v - Math.round(oldCap / 1000.0F) <= 20) {
				float curTotal = getRawTotalGasLocked();
				if(curTotal > 1.0F) {
					float scale = (curTotal + added) / curTotal;
					this.oxygenMb *= scale;
					this.co2Mb *= scale;
					this.rawEelooAirMb *= scale;
				} else {
					this.rawEelooAirMb += added;
				}
			} else {
				this.rawEelooAirMb += added;
			}
		} else if(oldCap > 1.0F) {
			// 空间变小：主空气按比例缩小，顽固杂气同样按体积占比切分（脱离的子舱会由 preservePartitionedSubRooms 拿走另一份）
			float scale = newCap / oldCap;
			this.oxygenMb *= scale;
			this.co2Mb *= scale;
			this.rawEelooAirMb *= scale;
			this.steamMb *= scale;
			this.smokeMb *= scale;
			Iterator<Map.Entry<String, Float>> it = this.otherGases.entrySet().iterator();
			while(it.hasNext()) {
				Map.Entry<String, Float> e = it.next();
				float nv = e.getValue().floatValue() * scale;
				if(nv < 1.0F) {
					it.remove();
				} else {
					e.setValue(Float.valueOf(nv));
				}
			}
		}
	}

	/** 物理守恒合并另一气池（例如拆墙/开气闸连通两个舱室或接管残留室）：按两舱实际绝对气量统一累加并更新容积。 */
	public void absorbFrom(EuropaRoomAtmosphere other) {
		if(other == null || other == this) return;
		int idA = System.identityHashCode(this);
		int idB = System.identityHashCode(other);
		Object first = (idA <= idB) ? this : other;
		Object second = (idA <= idB) ? other : this;
		synchronized(first) {
			synchronized(second) {
				int newVolume = Math.max(1, this.volume + Math.max(1, other.volume));
				float newCap = newVolume * 1000.0F;
				this.volume = newVolume;
				this.baseCapacity = newCap;

				this.oxygenMb = Math.min(newCap * 4.0F, Math.max(0.0F, this.oxygenMb) + Math.max(0.0F, other.oxygenMb));
				this.co2Mb = Math.min(newCap * 4.0F, Math.max(0.0F, this.co2Mb) + Math.max(0.0F, other.co2Mb));
				this.rawEelooAirMb = Math.min(newCap * 4.0F, Math.max(0.0F, this.rawEelooAirMb) + Math.max(0.0F, other.rawEelooAirMb));
				this.steamMb = Math.min(newCap * 2.0F, Math.max(0.0F, this.steamMb) + Math.max(0.0F, other.steamMb));
				this.smokeMb = Math.min(newCap * 4.0F, Math.max(0.0F, this.smokeMb) + Math.max(0.0F, other.smokeMb));

				for(Map.Entry<String, Float> e : other.otherGases.entrySet()) {
					if(e.getValue() != null && e.getValue().floatValue() > 0.0F) {
						addOtherGasLocked(e.getKey(), e.getValue().floatValue());
					}
				}
			}
		}
	}

	public synchronized int getVolume() {
		return volume;
	}

	public synchronized float getBaseCapacity() {
		return baseCapacity;
	}

	public synchronized float getOxygenMb() {
		return oxygenMb;
	}

	public synchronized float getCo2Mb() {
		return co2Mb;
	}

	public synchronized float getRawEelooAirMb() {
		return rawEelooAirMb;
	}

	public synchronized float getSmokeMb() {
		return smokeMb;
	}

	public synchronized float getSteamMb() {
		return steamMb;
	}

	/** 返回室内所有顽固杂气的线程安全快照（流体注册名 -> 当前 mB），供航天版 atm 分压换算读取。 */
	public synchronized Map<String, Float> snapshotOtherGases() {
		if(otherGases.isEmpty()) return Collections.emptyMap();
		return new HashMap<String, Float>(otherGases);
	}

	public synchronized int getStatus() {
		return status;
	}

	public synchronized void setStatus(int status, int breachCount) {
		this.status = status;
		this.breachCount = Math.max(0, breachCount);
	}

	public synchronized int getBreachCount() {
		return breachCount;
	}

	private float sumOtherGasesLocked() {
		if(otherGases.isEmpty()) return 0.0F;
		float s = 0.0F;
		for(Float v : otherGases.values()) {
			if(v != null && v.floatValue() > 0.0F) s += v.floatValue();
		}
		return s;
	}

	private float getRawTotalGasLocked() {
		return oxygenMb + co2Mb + rawEelooAirMb + smokeMb + steamMb + sumOtherGasesLocked();
	}

	public synchronized float getTotalGasMb() {
		return Math.max(baseCapacity, getRawTotalGasLocked());
	}

	public synchronized float getO2Ratio() {
		return clamp01(oxygenMb / getTotalGasMb());
	}

	public synchronized float getCO2Ratio() {
		return clamp01(co2Mb / getTotalGasMb());
	}

	public synchronized float getRawAirRatio() {
		return clamp01(rawEelooAirMb / getTotalGasMb());
	}

	public synchronized float getSmokeRatio() {
		return clamp01(smokeMb / getTotalGasMb());
	}

	public synchronized float getSteamRatio() {
		return clamp01(steamMb / getTotalGasMb());
	}

	/**
	 * 计算房间实时大气压（kPa），与随身大气检测仪及正压空气洗涤机完全共用：
	 * <ul>
	 *   <li>正压密闭舱室：标准 101.3 kPa × (总气量 / 基准容积) + 1.5 kPa 正压偏置（常态 102.8 kPa ≈ 1.01 atm；杂气滞留撑大总气量时气压同步抬升）；</li>
	 *   <li>泄压中舱室：随室外原始大气倒灌比例平滑回落至室外当前气压；</li>
	 *   <li>未建压/超限：与室外当前气压一致。</li>
	 * </ul>
	 */
	public synchronized float computePressureKpa(float outdoorPressureKpa) {
		float fillRatio = getTotalGasMb() / Math.max(1000.0F, baseCapacity);
		float cabinKpa = 101.3F * fillRatio + 1.5F;
		if(status == STATUS_SEALED) {
			return cabinKpa;
		}
		if(status == STATUS_DEPRESSURIZING) {
			float rawFrac = getRawAirRatio();
			return cabinKpa * (1.0F - rawFrac) + outdoorPressureKpa * rawFrac;
		}
		return outdoorPressureKpa;
	}

	public synchronized float getOtherGasRatio() {
		return clamp01(sumOtherGasesLocked() / getTotalGasMb());
	}

	public synchronized boolean hasSignificantNonRawGases() {
		return oxygenMb > 50.0F || co2Mb > 50.0F || smokeMb > 10.0F || sumOtherGasesLocked() > 10.0F;
	}

	/**
	 * 兼容旧版雾霾视觉/洁净室检测的综合雾霾度 [0..1]：
	 * 原始欧罗巴酸雾占比为主，叠加少量室内烟尘视觉压暗。
	 */
	public synchronized float getEffectiveHaze() {
		float total = getTotalGasMb();
		float rawRatio = rawEelooAirMb / total;
		float smokeVis = Math.min(0.45F, (smokeMb / total) * 0.85F);
		return clamp01(rawRatio + smokeVis);
	}

	/** 是否满足「达标正压洁净室」基本条件（用于精密/化工机器准入、隔离室外酸雾与穿墙污染）：必须气密、未超限且原始酸雾占比 < 35%。 */
	public synchronized boolean isCompliantCleanRoom() {
		return status == STATUS_SEALED && getRawAirRatio() < 0.35F;
	}

	/**
	 * 正压空气洗涤机 1 秒（20 ticks）结算：
	 * <ul>
	 *   <li>室内水蒸气自动衰减；</li>
	 *   <li>普通烟雾 {@code smokeMb} 慢速清洗（240–400 mB/s，占 30% 产氧效率）；</li>
	 *   <li>原始 {@code rawEelooAirMb} 清洗建压为 25% O2 + 75% CO2；</li>
	 *   <li>仅以 440–640 mB/s 补充氧气 {@code oxygenMb}（上限 25% 基准容积），<b>不自动销毁过量 CO2</b>；
	 *       人类呼吸与燃烧设备累积的过量 CO2 需通过室内空气进气机 + 室外排液管抽出，否则气压升高并稀释 O2%。</li>
	 * </ul>
	 */
	public synchronized void tickScrubberSecond(boolean wetBoost) {
		tickPassiveDecayLocked();

		float baseRate = wetBoost ? SCRUBBER_RATE_WET : SCRUBBER_RATE_DRY;

		// 1) 慢速清洗普通 SMOKE（清洗期间产氧效率降至 70%）
		float o2EffMult = 1.0F;
		if(smokeMb > 0.0F) {
			float smokeClean = wetBoost ? SMOKE_CLEAN_RATE_WET : SMOKE_CLEAN_RATE_DRY;
			smokeMb = Math.max(0.0F, smokeMb - smokeClean);
			o2EffMult = 0.70F;
		}

		// 2) 清洗新建房间或泄压重封房间内的原始欧罗巴酸雾（约 10–15 秒完成初始建压）
		if(rawEelooAirMb > 0.0F) {
			float purgeRate = Math.max(baseRate, baseCapacity * (wetBoost ? 0.10F : 0.075F));
			float converted = Math.min(rawEelooAirMb, purgeRate);
			rawEelooAirMb -= converted;
			if(rawEelooAirMb < 1.0F) {
				converted += rawEelooAirMb;
				rawEelooAirMb = 0.0F;
			}
			float targetO2 = baseCapacity * TARGET_O2_FRAC;
			float addO2 = Math.min(converted * TARGET_O2_FRAC, Math.max(0.0F, targetO2 - oxygenMb));
			oxygenMb += addO2;
			co2Mb += (converted - addO2);
		}

		// 3) 仅补充氧气至 25% 基准容积（不自动清除过量 CO2，由进气机 + 排液管抽排到室外）
		float targetO2 = baseCapacity * TARGET_O2_FRAC;
		float effectiveRate = baseRate * o2EffMult;
		if(oxygenMb < targetO2) {
			float add = Math.min(effectiveRate, targetO2 - oxygenMb);
			oxygenMb += add;
		}
	}

	/**
	 * 由室内「空气进气机」抽出二氧化碳时调用：优先抽走超出 75% 基准容积的过量 CO2，
	 * 使室内恢复 102.8 kPa 常态正压与 25% O2 占比（不会把基础缓冲气体抽成真空）。
	 */
	public synchronized float exhaustExcessCO2(float requestedMb) {
		if(requestedMb <= 0.0F) return 0.0F;
		float baselineCo2 = baseCapacity * TARGET_CO2_FRAC;
		float excess = co2Mb - baselineCo2;
		if(excess <= 0.0F) return 0.0F;
		float removed = Math.min(excess, requestedMb);
		co2Mb -= removed;
		if(co2Mb < baselineCo2) co2Mb = baselineCo2;
		return removed;
	}

	/** 判断给定流体是否属于进气机禁止抽取的烟雾或污染气体。 */
	public static boolean isSmokeOrPollutingFluid(FluidType type) {
		if(type == null || type == Fluids.NONE) return false;
		if(type == Fluids.SMOKE || type == Fluids.SMOKE_POISON || type == Fluids.SMOKE_LEADED) {
			return true;
		}
		if(type == Fluids.OXYGEN || type == Fluids.CARBONDIOXIDE) {
			return false;
		}
		return type.hasTrait(FT_Polluting.class);
	}

	/** 判断给定流体是否属于腐蚀度超过 50 的强腐蚀气体（进气机不可抽取）。 */
	public static boolean isHighCorrosiveFluid(FluidType type) {
		if(type == null || type == Fluids.NONE) return false;
		FT_Corrosive corr = type.getTrait(FT_Corrosive.class);
		return corr != null && corr.getRating() > 50;
	}

	/** 判断给定流体是否为原始未净化的欧罗巴大气（EELOO_AIR）。 */
	public static boolean isRawEelooAirFluid(FluidType type) {
		if(type == null || type == Fluids.NONE) return false;
		if(com.makentmgreatagain.init.ModFluids.EELOO_AIR != null
				&& com.makentmgreatagain.init.ModFluids.EELOO_AIR.type != null
				&& com.makentmgreatagain.init.ModFluids.EELOO_AIR.type != Fluids.NONE) {
			return type == com.makentmgreatagain.init.ModFluids.EELOO_AIR.type;
		}
		return "eeloo_air".equalsIgnoreCase(type.getName());
	}

	/** 判断达标正压洁净室内是否允许进气机抽取指定气体并仍有可用储量。 */
	public synchronized boolean canExtractFluid(FluidType target) {
		if(target == null || target == Fluids.NONE) return false;
		if(isHighCorrosiveFluid(target)) return false;
		if(target == Fluids.OXYGEN) return oxygenMb >= 1.0F;
		if(target == Fluids.CARBONDIOXIDE) return co2Mb >= 1.0F;
		if(isSmokeOrPollutingFluid(target) || isRawEelooAirFluid(target)) return false;
		if(target == Fluids.STEAM) return steamMb >= 1.0F;
		Float amt = otherGases.get(target.getName());
		return amt != null && amt.floatValue() >= 1.0F;
	}

	/**
	 * 按 1:1 真实扣除洁净室气池中指定流体的 mB 储量（抽完为止，杂气归零后从表移除）。
	 * @return 实际扣除并抽出的 mB 数量（0 表示不允许或无储量）
	 */
	public synchronized int extractFluidExact(FluidType target, int requestedMb) {
		if(requestedMb <= 0 || !canExtractFluid(target)) return 0;

		if(target == Fluids.OXYGEN) {
			int avail = (int) Math.floor(oxygenMb);
			int taken = Math.min(requestedMb, avail);
			oxygenMb = Math.max(0.0F, oxygenMb - taken);
			if(oxygenMb < 1.0F) oxygenMb = 0.0F;
			return taken;
		}
		if(target == Fluids.CARBONDIOXIDE) {
			int avail = (int) Math.floor(co2Mb);
			int taken = Math.min(requestedMb, avail);
			co2Mb = Math.max(0.0F, co2Mb - taken);
			if(co2Mb < 1.0F) co2Mb = 0.0F;
			return taken;
		}
		if(target == Fluids.STEAM) {
			int avail = (int) Math.floor(steamMb);
			int taken = Math.min(requestedMb, avail);
			steamMb = Math.max(0.0F, steamMb - taken);
			if(steamMb < 1.0F) steamMb = 0.0F;
			return taken;
		}
		String key = target.getName();
		Float curObj = otherGases.get(key);
		if(curObj == null || curObj.floatValue() < 1.0F) {
			otherGases.remove(key);
			return 0;
		}
		int avail = (int) Math.floor(curObj.floatValue());
		int taken = Math.min(requestedMb, avail);
		float rem = curObj.floatValue() - taken;
		if(rem < 1.0F) {
			otherGases.remove(key);
		} else {
			otherGases.put(key, Float.valueOf(rem));
		}
		return taken;
	}

	/** 停电但仍密封时的每秒被动结算（仅自然衰减水蒸气，不转化氧气也不漏气）。 */
	public synchronized void tickPassiveSecond() {
		tickPassiveDecayLocked();
	}

	private void tickPassiveDecayLocked() {
		if(steamMb > 0.0F) {
			float decay = Math.max(250.0F, steamMb * 0.12F);
			steamMb = Math.max(0.0F, steamMb - decay);
		}
	}

	/**
	 * 气密破损后的缓慢泄压换气（每秒结算一次）：
	 * 每秒按 {@code Math.min(0.15F, Math.max(0.05F, 0.02F * breachCount))} 比例将室内 O2、CO2、烟尘、蒸汽与顽固杂气排向室外，
	 * 同时室外原始 {@code rawEelooAirMb} 倒灌补齐容积；返回本次排向室外的污染增量（SOOT / HEAVYMETAL / POISON）供外部写入室外 PollutionHandler。
	 */
	public synchronized float[] tickDepressurizeSecond(int currentBreachCount) {
		tickPassiveDecayLocked();
		this.breachCount = Math.max(1, currentBreachCount);
		float ventFrac = Math.min(0.15F, Math.max(0.05F, 0.02F * this.breachCount));

		float[] ventedPollution = new float[3]; // [SOOT, HEAVYMETAL, POISON]

		oxygenMb *= (1.0F - ventFrac);
		if(oxygenMb < 1.0F) oxygenMb = 0.0F;

		co2Mb *= (1.0F - ventFrac);
		if(co2Mb < 1.0F) co2Mb = 0.0F;

		if(smokeMb > 0.0F) {
			float ventedSmoke = smokeMb * ventFrac;
			smokeMb -= ventedSmoke;
			if(smokeMb < 1.0F) {
				ventedSmoke += smokeMb;
				smokeMb = 0.0F;
			}
			ventedPollution[0] += ventedSmoke / 100.0F;
		}

		if(steamMb > 0.0F) {
			steamMb *= (1.0F - ventFrac);
			if(steamMb < 1.0F) steamMb = 0.0F;
		}

		if(!otherGases.isEmpty()) {
			Iterator<Map.Entry<String, Float>> it = otherGases.entrySet().iterator();
			while(it.hasNext()) {
				Map.Entry<String, Float> e = it.next();
				float cur = e.getValue().floatValue();
				float vented = cur * ventFrac;
				float rem = cur - vented;
				if(rem < 1.0F) {
					vented += rem;
					it.remove();
				} else {
					e.setValue(Float.valueOf(rem));
				}
				accumulateVentedPollution(e.getKey(), vented, ventedPollution);
			}
		}

		// 室外原始毒雾倒灌补齐至基准容积
		float currentTotal = getRawTotalGasLocked();
		float backfill = Math.max(baseCapacity * ventFrac * 0.65F, baseCapacity - currentTotal);
		rawEelooAirMb = Math.min(baseCapacity, rawEelooAirMb + Math.max(0.0F, backfill));

		return ventedPollution;
	}

	private static void accumulateVentedPollution(String fluidName, float amountMb, float[] outSootHeavyPoison) {
		if(amountMb <= 0.0F || fluidName == null) return;
		FluidType type = Fluids.fromName(fluidName);
		if(type == null || type == Fluids.NONE) return;
		if(type == Fluids.SMOKE) {
			outSootHeavyPoison[0] += amountMb / 100.0F;
			return;
		}
		if(type == Fluids.SMOKE_LEADED) {
			outSootHeavyPoison[1] += amountMb / 100.0F;
			return;
		}
		if(type == Fluids.SMOKE_POISON) {
			outSootHeavyPoison[2] += amountMb / 100.0F;
			return;
		}
		FT_Polluting poll = type.getTrait(FT_Polluting.class);
		if(poll != null && poll.releaseMap != null && !poll.releaseMap.isEmpty()) {
			float mult = amountMb / 1000.0F;
			for(Map.Entry<PollutionType, Float> pe : poll.releaseMap.entrySet()) {
				if(pe.getKey() == null || pe.getValue() == null) continue;
				float val = pe.getValue().floatValue() * mult;
				if(pe.getKey() == PollutionType.SOOT) outSootHeavyPoison[0] += val;
				else if(pe.getKey() == PollutionType.HEAVYMETAL) outSootHeavyPoison[1] += val;
				else if(pe.getKey() == PollutionType.POISON) outSootHeavyPoison[2] += val;
			}
		} else if(type.hasTrait(FT_Poison.class)) {
			outSootHeavyPoison[2] += amountMb / 500.0F;
		}
	}

	/**
	 * 玩家呼吸或室内燃烧设备消耗氧气并产出等量二氧化碳。
	 * @param requestedO2Mb 请求消耗的氧气量（mB）
	 * @param requireFull 是否要求室内必须有足量氧气才允许消耗（燃烧设备传 true；玩家呼吸传 false）
	 * @return 若满足消耗要求返回 true，否则不扣氧并返回 false
	 */
	public synchronized boolean consumeOxygenProduceCO2(float requestedO2Mb, boolean requireFull) {
		if(requestedO2Mb <= 0.0F) {
			return oxygenMb > 1.0F && getO2Ratio() >= 0.05F;
		}
		if(requireFull && (oxygenMb < requestedO2Mb || getO2Ratio() < 0.05F)) {
			return false;
		}
		float actual = Math.min(oxygenMb, requestedO2Mb);
		oxygenMb -= actual;
		co2Mb += actual;
		return !requireFull || actual >= requestedO2Mb - 0.001F;
	}

	/**
	 * 向室内气池注入排放的流体：
	 * <ul>
	 *   <li>{@code OXYGEN} / {@code CARBONDIOXIDE}：并入对应主气池；</li>
	 *   <li>水蒸气类（{@code STEAM}/{@code HOTSTEAM}/{@code SUPERHOTSTEAM}/{@code ULTRAHOTSTEAM}）：写入 {@code steamMb}；</li>
	 *   <li>普通 {@code SMOKE}：写入 {@code smokeMb}（可由洗涤机慢速清除）；</li>
	 *   <li>其余所有气态流体：写入 {@code otherGases}（顽固杂气，不可被洗涤机消除）。</li>
	 * </ul>
	 */
	public synchronized boolean injectReleasedFluid(FluidType type, float amountMb, FluidReleaseType releaseType) {
		if(type == null || type == Fluids.NONE || amountMb <= 0.0F) return false;

		if(type == Fluids.OXYGEN) {
			oxygenMb = Math.min(baseCapacity * 4.0F, oxygenMb + amountMb);
			return true;
		}
		if(type == Fluids.CARBONDIOXIDE) {
			co2Mb = Math.min(baseCapacity * 4.0F, co2Mb + amountMb);
			return true;
		}
		if(isSteamFluid(type)) {
			steamMb = Math.min(baseCapacity * 2.0F, steamMb + amountMb);
			return true;
		}
		if(type == Fluids.SMOKE) {
			smokeMb = Math.min(baseCapacity * 4.0F, smokeMb + amountMb);
			return true;
		}
		if(isGaseousFluid(type) || type == Fluids.SMOKE_LEADED || type == Fluids.SMOKE_POISON
				|| (releaseType == FluidReleaseType.BURN && type.hasTrait(FT_Polluting.class))) {
			addOtherGasLocked(type.getName(), amountMb);
			return true;
		}
		return false;
	}

	/**
	 * 可调节通风口专用无限制气体注入：不限流体类型、不设容积倍数上限，
	 * 只要有流体输入并开启流量就会直接按 1:1 mB 增加对应室内气体数量。
	 */
	public synchronized boolean injectVentGasUnlimited(FluidType type, float amountMb) {
		if(type == null || type == Fluids.NONE || amountMb <= 0.0F) return false;

		if(type == Fluids.OXYGEN) {
			oxygenMb += amountMb;
			return true;
		}
		if(type == Fluids.CARBONDIOXIDE) {
			co2Mb += amountMb;
			return true;
		}
		if(isRawEelooAirFluid(type)) {
			rawEelooAirMb += amountMb;
			return true;
		}
		if(isSteamFluid(type)) {
			steamMb += amountMb;
			return true;
		}
		if(type == Fluids.SMOKE) {
			smokeMb += amountMb;
			return true;
		}

		String key = type.getName();
		if(key == null || key.isEmpty()) return false;
		Float existing = otherGases.get(key);
		otherGases.put(key, Float.valueOf((existing != null ? existing.floatValue() : 0.0F) + amountMb));
		return true;
	}

	/** 室内产生的原版污染（SOOT/HEAVYMETAL/POISON）分流进入气池。 */
	public synchronized void injectIndoorPollution(PollutionType type, float amount) {
		if(type == null || amount <= 0.0F) return;
		float mb = amount * 100.0F;
		if(type == PollutionType.SOOT) {
			smokeMb = Math.min(baseCapacity * 4.0F, smokeMb + mb);
		} else if(type == PollutionType.HEAVYMETAL) {
			addOtherGasLocked(Fluids.SMOKE_LEADED.getName(), mb);
		} else if(type == PollutionType.POISON) {
			addOtherGasLocked(Fluids.SMOKE_POISON.getName(), mb);
		}
	}

	private void addOtherGasLocked(String fluidName, float amountMb) {
		if(fluidName == null || fluidName.isEmpty() || amountMb <= 0.0F) return;
		Float existing = otherGases.get(fluidName);
		if(existing == null && otherGases.size() >= MAX_OTHER_GAS_TYPES) {
			// 合并到数量最多的杂气槽避免 NBT 膨胀
			String largestKey = null;
			float largestVal = -1.0F;
			for(Map.Entry<String, Float> e : otherGases.entrySet()) {
				if(e.getValue().floatValue() > largestVal) {
					largestVal = e.getValue().floatValue();
					largestKey = e.getKey();
				}
			}
			if(largestKey != null) {
				otherGases.put(largestKey, Float.valueOf(Math.min(baseCapacity * 8.0F, largestVal + amountMb)));
			}
			return;
		}
		float next = (existing != null ? existing.floatValue() : 0.0F) + amountMb;
		otherGases.put(fluidName, Float.valueOf(Math.min(baseCapacity * 8.0F, next)));
	}

	/** 计算当前室内带毒与带腐蚀属性的顽固杂气占比 [toxicRatio, corrosiveRatio]。 */
	public synchronized float[] computeHazardGasRatios() {
		if(otherGases.isEmpty()) return new float[] { 0.0F, 0.0F };
		float total = getTotalGasMb();
		float toxicMb = 0.0F;
		float corrosiveMb = 0.0F;
		for(Map.Entry<String, Float> e : otherGases.entrySet()) {
			float amt = e.getValue().floatValue();
			if(amt <= 0.0F) continue;
			FluidType type = Fluids.fromName(e.getKey());
			if(type == null || type == Fluids.NONE) continue;
			if(isToxicGas(type)) toxicMb += amt;
			if(isCorrosiveGas(type)) corrosiveMb += amt;
		}
		return new float[] { clamp01(toxicMb / total), clamp01(corrosiveMb / total) };
	}

	/** 返回占比最高的前 N 种顽固杂气快照（流体名 + 百分比），用于客户端同步与 HUD 展示。 */
	public synchronized List<Map.Entry<String, Float>> getTopOtherGases(int limit) {
		if(otherGases.isEmpty() || limit <= 0) return Collections.emptyList();
		List<Map.Entry<String, Float>> list = new ArrayList<Map.Entry<String, Float>>(otherGases.entrySet());
		Collections.sort(list, new Comparator<Map.Entry<String, Float>>() {
			@Override
			public int compare(Map.Entry<String, Float> a, Map.Entry<String, Float> b) {
				return Float.compare(b.getValue().floatValue(), a.getValue().floatValue());
			}
		});
		if(list.size() > limit) {
			return list.subList(0, limit);
		}
		return list;
	}

	// ---- 跨版本安全 FluidTrait 分类工具（兼容原版 FluidTraitSimple$FT_Gaseous 与航天版独立 FT_Gaseous） ----

	public static boolean isSteamFluid(FluidType type) {
		return type == Fluids.STEAM || type == Fluids.HOTSTEAM
				|| type == Fluids.SUPERHOTSTEAM || type == Fluids.ULTRAHOTSTEAM
				|| type == Fluids.SPENTSTEAM;
	}

	public static boolean isGaseousFluid(FluidType type) {
		if(type == null || type == Fluids.NONE) return false;
		return hasTraitNamed(type, "gaseous") || hasTraitNamed(type, "gaseous_art");
	}

	public static boolean isToxicGas(FluidType type) {
		if(type == null || type == Fluids.NONE) return false;
		if(type == Fluids.SMOKE_POISON || type == Fluids.SMOKE_LEADED || type == Fluids.CHLORINE
				|| type == Fluids.PHOSGENE || type == Fluids.MUSTARDGAS
				|| "CARBONMONOXIDE".equals(type.getName())) {
			return true;
		}
		if(type.hasTrait(FT_Poison.class)) return true;
		FT_Polluting poll = type.getTrait(FT_Polluting.class);
		if(poll != null && poll.releaseMap != null) {
			Float p = poll.releaseMap.get(PollutionType.POISON);
			Float hm = poll.releaseMap.get(PollutionType.HEAVYMETAL);
			if((p != null && p.floatValue() > 0.0F) || (hm != null && hm.floatValue() > 0.0F)) return true;
		}
		return false;
	}

	public static boolean isCorrosiveGas(FluidType type) {
		if(type == null || type == Fluids.NONE) return false;
		return type.hasTrait(FT_Corrosive.class);
	}

	public static boolean isFlammableGas(FluidType type) {
		if(type == null || type == Fluids.NONE) return false;
		return type.hasTrait(FT_Flammable.class);
	}

	public static boolean hasTraitNamed(FluidType type, String traitName) {
		if(type == null || traitName == null) return false;
		try {
			Class<? extends FluidTrait> cls = FluidTrait.traitNameMap.get(traitName);
			if(cls != null && type.hasTrait(cls)) return true;
		} catch(Throwable ignored) {}
		return false;
	}

	// ---- NBT 序列化（100% 兼容旧存档） ----

	public synchronized NBTTagCompound writeToNBT() {
		NBTTagCompound tag = new NBTTagCompound();
		tag.setInteger("vol", volume);
		tag.setFloat("o2", oxygenMb);
		tag.setFloat("co2", co2Mb);
		tag.setFloat("raw", rawEelooAirMb);
		tag.setFloat("steam", steamMb);
		tag.setFloat("smoke", smokeMb);
		tag.setInteger("st", status);
		tag.setInteger("bc", breachCount);
		if(!otherGases.isEmpty()) {
			NBTTagList list = new NBTTagList();
			for(Map.Entry<String, Float> e : otherGases.entrySet()) {
				if(e.getValue() == null || e.getValue().floatValue() < 1.0F) continue;
				NBTTagCompound g = new NBTTagCompound();
				g.setString("k", e.getKey());
				g.setFloat("v", e.getValue().floatValue());
				list.appendTag(g);
			}
			tag.setTag("other", list);
		}
		return tag;
	}

	public synchronized void readFromNBT(NBTTagCompound tag) {
		if(tag == null) return;
		this.volume = Math.max(1, tag.getInteger("vol"));
		this.baseCapacity = this.volume * 1000.0F;
		this.oxygenMb = Math.max(0.0F, tag.getFloat("o2"));
		this.co2Mb = Math.max(0.0F, tag.getFloat("co2"));
		this.rawEelooAirMb = Math.max(0.0F, tag.getFloat("raw"));
		this.steamMb = Math.max(0.0F, tag.getFloat("steam"));
		this.smokeMb = Math.max(0.0F, tag.getFloat("smoke"));
		this.status = tag.getInteger("st");
		this.breachCount = Math.max(0, tag.getInteger("bc"));
		this.otherGases.clear();
		if(tag.hasKey("other", Constants.NBT.TAG_LIST)) {
			NBTTagList list = tag.getTagList("other", Constants.NBT.TAG_COMPOUND);
			for(int i = 0; i < list.tagCount(); i++) {
				NBTTagCompound g = list.getCompoundTagAt(i);
				String k = g.getString("k");
				float v = g.getFloat("v");
				if(k != null && !k.isEmpty() && v >= 1.0F) {
					this.otherGases.put(k, Float.valueOf(v));
				}
			}
		}
	}

	private static float clamp01(float v) {
		if(Float.isNaN(v) || v < 0.0F) return 0.0F;
		return v > 1.0F ? 1.0F : v;
	}
}
