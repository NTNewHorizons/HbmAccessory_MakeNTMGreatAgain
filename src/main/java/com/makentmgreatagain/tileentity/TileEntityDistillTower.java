package com.makentmgreatagain.tileentity;

import api.hbm.redstoneoverradio.IRORInteractive;
import api.hbm.redstoneoverradio.IRORValueProvider;
import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.ArrayList;
import java.util.List;

import com.hbm.interfaces.IControlReceiver;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.lib.Library;
import com.hbm.tileentity.IBufPacketReceiver;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.util.BufferUtil;
import com.hbm.util.fauxpointtwelve.BlockPos;
import com.makentmgreatagain.blocks.distill.DistillTowerStats;
import com.makentmgreatagain.recipes.DistillTowerRecipes;
import com.makentmgreatagain.recipes.DistillTowerRecipes.ChemicalRecipe;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 模块化精馏塔中心控制器 TE：
 * <ul>
 *   <li>完整多方块成型、参数持久化与多端口 UNINOS 电力/流体接入；</li>
 *   <li>17 格物品栏：电池(0)、进料流体容器(1/2)、进料固体(3)、进料流体识别码(4)、
 *       2 格固体输出(5/6)、5 组出料流体容器(7..16)；</li>
 *   <li>6 组储液槽：tanks[0] 进料流体 + tanks[1..5] 最多 5 路馏分流体输出；</li>
 *   <li>左侧双旋钮（酿酒 WD / 化工 CD 工艺切换、常压 OFF / 真空 ON 开关）与双圆表（真空度 / 温度）。</li>
 * </ul>
 */
public class TileEntityDistillTower extends TileEntityMachineBase
		implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IBufPacketReceiver, IControlReceiver, IRORValueProvider, IRORInteractive {

	private int lastComparator = -1;
	private boolean rsPowered = false;

	public static final int SLOT_BATTERY = 0;
	public static final int SLOT_FLUID_IN_CONTAINER = 1;
	public static final int SLOT_FLUID_IN_EMPTY = 2;
	public static final int SLOT_SOLID_IN = 3;
	public static final int SLOT_FLUID_ID = 4;
	public static final int SLOT_SOLID_OUT1 = 5;
	public static final int SLOT_SOLID_OUT2 = 6;
	public static final int SLOT_OUT1_IN = 7;
	public static final int SLOT_OUT1_OUT = 8;
	public static final int SLOT_OUT2_IN = 9;
	public static final int SLOT_OUT2_OUT = 10;
	public static final int SLOT_OUT3_IN = 11;
	public static final int SLOT_OUT3_OUT = 12;
	public static final int SLOT_OUT4_IN = 13;
	public static final int SLOT_OUT4_OUT = 14;
	public static final int SLOT_OUT5_IN = 15;
	public static final int SLOT_OUT5_OUT = 16;
	public static final int TOTAL_SLOTS = 17;

	public static final long MAX_POWER = 10_000_000L;
	/** 单个储液槽基准容量与按塔体总体积阶梯扩容参数 (每 128 格 +16,000 mB，上限 512,000 mB) */
	public static final int BASE_TANK_CAPACITY = 16_000;
	public static final int VOLUME_PER_TANK_TIER = 128;
	public static final int MAX_TANK_CAPACITY = 512_000;
	/** 1t 连续精馏流率：单台底层加热器基准 10 mB/t，随有效加热能力线性提升，严格封顶 50 mB/t */
	public static final int BASE_INPUT_MB_PER_TICK = 10;
	public static final int MAX_INPUT_MB_PER_TICK = 50;
	public static final float AMBIENT_TEMP = 20.0F;
	public static final float MAX_TEMP = 1600.0F;
	/** 单个塔底加热器耗电 (15k HE/t) 与升温速率 (+1°C/t) */
	public static final long POWER_PER_REBOILER = 15_000L;
	public static final float HEAT_PER_REBOILER = 1.0F;
	/** 单个真空抽气泵耗电 (25k HE/t) 与真空进度增速 (+0.1/t，满值 100.0) */
	public static final long POWER_PER_VACUUM = 25_000L;
	public static final float VACUUM_PER_PUMP = 0.1F;
	/** 无法执行配方时的自然衰减：掉 0.2 真空进度/t、降 2°C/t */
	public static final float VACUUM_DECAY_PER_TICK = 0.2F;
	public static final float TEMP_DECAY_PER_TICK = 2.0F;
	/** 真空配方启动所需的最低真空进度 (50.0 / 100.0) */
	public static final float VACUUM_REQUIRED_LEVEL = 50.0F;

	public boolean assembled = false;
	public DistillTowerStats stats = new DistillTowerStats();
	public final List<BlockPos> portPositions = new ArrayList<BlockPos>();

	public long power = 0L;
	/** tanks[0]: 输入流体槽；tanks[1..5]: 5 路分馏输出槽 */
	public FluidTank[] tanks;

	/** false = 酿酒工艺 (WD，默认)；true = 化工流程 (CD) */
	public boolean chemicalMode = false;
	/** false = 常压模式 (OFF，默认)；true = 真空模式 (ON，需塔内真空泵达到 50% 以上) */
	public boolean vacuumEnabled = false;
	/** 当前实时真空进度 (0.0F .. 100.0F) */
	public float vacuumLevel = 0.0F;
	/** 当前塔内工作温度 (20.0F .. 1600.0F °C) */
	public float temperature = AMBIENT_TEMP;
	/** 当前化工分馏进度与周期上限 */
	public int progress = 0;
	public int maxProgress = 60;
	public boolean working = false;
	/** 当前匹配的 CD 配方语言键与目标温度 (供 GUI 显示状态) */
	public String activeRecipeKey = "";
	public float targetTempC = AMBIENT_TEMP;
	private String lastRecipeId = "";
	/** 当前批次的固体原料是否已在首次产出前预先扣除（持久化到 NBT，防止中断或重载后漏扣/重扣） */
	private boolean solidConsumedForBatch = false;
	private boolean dirtyPending = false;

	private PortDef[] cachedPortDefs;

	public TileEntityDistillTower() {
		super(TOTAL_SLOTS);
		this.tanks = new FluidTank[6];
		this.tanks[0] = new FluidTank(Fluids.WATER, BASE_TANK_CAPACITY);
		for(int i = 1; i < 6; i++) {
			this.tanks[i] = new FluidTank(Fluids.NONE, BASE_TANK_CAPACITY);
		}
	}

	/** 按精馏塔外部总体积 (sizeX × sizeY × sizeZ) 计算单槽流体容量：每 128 格向上取整 +16,000 mB (16,000 .. 512,000 mB) */
	public static int computeTankCapacity(DistillTowerStats s) {
		if(s == null || s.sizeX <= 0 || s.sizeY <= 0 || s.sizeZ <= 0) {
			return BASE_TANK_CAPACITY;
		}
		long totalVolume = (long) s.sizeX * (long) s.sizeY * (long) s.sizeZ;
		long tiers = Math.max(1L, (totalVolume + VOLUME_PER_TANK_TIER - 1L) / VOLUME_PER_TANK_TIER);
		long cap = tiers * BASE_TANK_CAPACITY;
		return (int) Math.min((long) MAX_TANK_CAPACITY, Math.max((long) BASE_TANK_CAPACITY, cap));
	}

	private void applyTankCapacity(int newCap) {
		int cap = Math.max(BASE_TANK_CAPACITY, Math.min(MAX_TANK_CAPACITY, newCap));
		for(int i = 0; i < tanks.length; i++) {
			tanks[i].changeTankSize(cap);
		}
	}

	@Override
	public String getName() {
		return "container.mnga_distill_tower";
	}

	public void setup(List<BlockPos> ports, DistillTowerStats newStats) {
		this.destroyAllPorts();
		this.cachedPortDefs = null;
		this.portPositions.clear();
		if(ports != null) this.portPositions.addAll(ports);
		this.stats = newStats != null ? newStats : new DistillTowerStats();
		this.assembled = true;
		applyTankCapacity(computeTankCapacity(this.stats));
		if(!this.stats.isVacuumReady()) {
			this.vacuumEnabled = false;
		}
		markDirtyAndSync();
	}

	public void disassemble() {
		this.destroyAllPorts();
		this.cachedPortDefs = null;
		if(!this.assembled && this.portPositions.isEmpty()) return;
		this.assembled = false;
		this.vacuumEnabled = false;
		this.vacuumLevel = 0.0F;
		this.temperature = AMBIENT_TEMP;
		this.progress = 0;
		this.working = false;
		this.activeRecipeKey = "";
		this.targetTempC = AMBIENT_TEMP;
		this.lastRecipeId = "";
		this.solidConsumedForBatch = false;
		this.dirtyPending = false;
		this.portPositions.clear();
		this.stats = new DistillTowerStats();
		markDirtyAndSync();
	}

	public void markDirtyAndSync() {
		if(worldObj != null) {
			worldObj.markTileEntityChunkModified(xCoord, yCoord, zCoord, this);
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
			if(!worldObj.isRemote) {
				this.networkPackNT(50);
			}
		}
	}

	private PortDef[] getPortDefs() {
		if(cachedPortDefs == null && !portPositions.isEmpty()) {
			cachedPortDefs = new PortDef[portPositions.size()];
			for(int i = 0; i < portPositions.size(); i++) {
				BlockPos bp = portPositions.get(i);
				cachedPortDefs[i] = PortDef.make(bp.getX(), bp.getY(), bp.getZ(), ForgeDirection.VALID_DIRECTIONS);
			}
		}
		return cachedPortDefs;
	}

	@Override
	public void updateEntity() {
		if(worldObj == null || worldObj.isRemote) return;

		if(!assembled) {
			if(powerPorts != null || fluidInPorts != null || fluidOutPorts != null) {
				this.destroyAllPorts();
			}
			decayState();
			if(worldObj.getTotalWorldTime() % 10 == 0) {
				this.networkPackNT(50);
			}
			return;
		}

		// 1. 电池放电与输入/输出容器装卸
		this.power = Library.chargeTEFromItems(slots, SLOT_BATTERY, power, MAX_POWER);
		this.tanks[0].setType(SLOT_FLUID_ID, slots);
		this.tanks[0].loadTank(SLOT_FLUID_IN_CONTAINER, SLOT_FLUID_IN_EMPTY, slots);
		for(int i = 1; i < 6; i++) {
			int inSlot = SLOT_OUT1_IN + (i - 1) * 2;
			int outSlot = SLOT_OUT1_OUT + (i - 1) * 2;
			this.tanks[i].unloadTank(inSlot, outSlot, slots);
		}

		// 2. 多端口 UNINOS 电力接收与流体收发
		PortDef[] ports = getPortDefs();
		if(ports != null && ports.length > 0) {
			this.setupAllPorts(ports);
			this.updatePortPIFIFO();
		}

		if(stats == null) stats = new DistillTowerStats();
		if(vacuumEnabled && !stats.isVacuumReady()) {
			vacuumEnabled = false;
		}

		this.rsPowered = AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, portPositions);

		// 3. 精馏执行流程（WD 酿酒精馏 / CD 化工分馏统一走 1t 平滑微步引擎）
		if(!this.rsPowered) {
			tickDistillProcess(!chemicalMode);
		} else {
			this.working = false;
			decayState();
		}

		int cmp = getComparatorValue();
		if(cmp != this.lastComparator) {
			this.lastComparator = cmp;
			AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, this.getBlockType(), ports);
		}

		// 4. 节流 markDirty (每 20t 同步一次区块脏标记，避免 1t 连续精馏频繁触发比较器与磁盘标脏)
		if(this.dirtyPending && worldObj.getTotalWorldTime() % 20 == 0) {
			this.dirtyPending = false;
			this.markDirty();
		}

		// 5. 状态同步
		if(worldObj.getTotalWorldTime() % 2 == 0) {
			this.networkPackNT(50);
		}
	}

	/** 实时计算结构总耗电：塔底加热器 15k/t + 真空抽气泵(开启时) 25k/t */
	public long getStructurePowerPerTick() {
		DistillTowerStats s = this.stats != null ? this.stats : new DistillTowerStats();
		long heatPower = POWER_PER_REBOILER * Math.max(0, s.reboilerCount);
		long vacPower = this.vacuumEnabled ? (POWER_PER_VACUUM * Math.max(0, s.vacuumCount)) : 0L;
		return heatPower + vacPower;
	}

	/** 每 tick 连续处理的进料流体量 (基准 10 mB/t，随有效加热能力线性提升，封顶 50 mB/t) */
	public int computeInputMbPerTick() {
		float reb = stats != null ? Math.max(1.0F, stats.reboilerPower) : 1.0F;
		return Math.max(BASE_INPUT_MB_PER_TICK,
				Math.min(MAX_INPUT_MB_PER_TICK, Math.round(BASE_INPUT_MB_PER_TICK * reb)));
	}

	private void tickDistillProcess(boolean brewMode) {
		ChemicalRecipe rec = null;
		// 当前批次已经预先扣除固体原料且尚有剩余进料待处理时，优先延续原配方完成已扣料余量
		if(this.solidConsumedForBatch && this.progress > 0
				&& this.lastRecipeId != null && !this.lastRecipeId.isEmpty()) {
			ChemicalRecipe active = DistillTowerRecipes.findById(this.lastRecipeId, brewMode);
			if(active != null
					&& active.inputFluid.type == tanks[0].getTankType()
					&& active.vacuumRequired == vacuumEnabled
					&& active.meetsStructure(stats)) {
				rec = active;
			}
		}

		if(rec == null) {
			rec = DistillTowerRecipes.findBestMatch(
					tanks[0].getTankType(), slots[SLOT_SOLID_IN], vacuumEnabled, stats, brewMode);
		}

		if(rec == null) {
			this.working = false;
			this.activeRecipeKey = "";
			this.targetTempC = AMBIENT_TEMP;
			this.lastRecipeId = "";
			if(this.progress > 0 || this.solidConsumedForBatch) {
				this.progress = 0;
				this.solidConsumedForBatch = false;
				this.dirtyPending = true;
			}
			decayState();
			return;
		}

		if(!rec.id.equals(this.lastRecipeId)) {
			this.lastRecipeId = rec.id;
			this.progress = 0;
			this.solidConsumedForBatch = false;
			this.dirtyPending = true;
		}

		int batchIn = Math.max(1, rec.inputFluid.fill);
		if(this.progress < 0 || this.progress >= batchIn) {
			this.progress = 0;
			this.solidConsumedForBatch = false;
		}
		if(rec.inputSolid != null && this.progress > 0 && !this.solidConsumedForBatch) {
			this.progress = 0;
		}

		this.activeRecipeKey = rec.titleKey != null ? rec.titleKey : "";
		this.targetTempC = Math.min(MAX_TEMP, Math.max(AMBIENT_TEMP, rec.targetTempC));
		this.maxProgress = batchIn;

		// 将空闲输出罐自动预设为当前匹配配方的各路馏分类型，点亮对应彩色管道
		for(int i = 0; i < 5; i++) {
			FluidTank outTank = tanks[1 + i];
			if(i < rec.outputFluids.length) {
				if(outTank.getFill() == 0 && outTank.getTankType() != rec.outputFluids[i].type) {
					outTank.setTankType(rec.outputFluids[i].type);
				}
			} else if(outTank.getFill() == 0 && outTank.getTankType() != Fluids.NONE) {
				outTank.setTankType(Fluids.NONE);
			}
		}

		float yieldFactor = DistillTowerRecipes.computeYieldFactor(stats);
		long powerCost = getStructurePowerPerTick();
		int rateMb = computeInputMbPerTick();
		int remainInBatch = batchIn - this.progress;

		// 若进料余量不足满速 rateMb，自动降档吃净余量（最低 1 mB），同时单 tick 不跨批次边界
		int actualMb = Math.min(Math.min(rateMb, remainInBatch), tanks[0].getFill());
		int prevProg = this.progress;
		int nextProg = prevProg + actualMb;

		boolean needSolid = rec.inputSolid != null && !this.solidConsumedForBatch;
		boolean hasInputs = actualMb >= 1 && (!needSolid || rec.matchesSolid(slots[SLOT_SOLID_IN]));
		boolean willSettleSolids = nextProg >= batchIn;
		boolean hasSpace = hasInputs && canAcceptMicroOutputs(rec, yieldFactor, prevProg, nextProg, batchIn, willSettleSolids);

		// 无法执行配方（缺料、出料满、供电不足）：按 -0.2 真空进度/t 与 -2°C/t 衰减
		if(!hasInputs || !hasSpace || this.power < powerCost) {
			this.working = false;
			decayState();
			return;
		}

		// 条件满足：按结构内方块扣电，驱动升温与抽真空
		this.power -= powerCost;

		// 塔底加热器：每个 +1°C/t，最高 1600°C；超过配方目标温度时以 -2°C/t 自然回调至目标温度
		float heatGain = HEAT_PER_REBOILER * Math.max(1, stats.reboilerCount);
		if(this.temperature < this.targetTempC) {
			this.temperature = Math.min(this.targetTempC, Math.min(MAX_TEMP, this.temperature + heatGain));
		} else if(this.temperature > this.targetTempC) {
			this.temperature = Math.max(this.targetTempC, this.temperature - TEMP_DECAY_PER_TICK);
		}

		// 真空抽气泵：每个 +0.1 真空进度/t (满值 = 结构真空上限 × 100)；未开启真空模式时以 -0.2/t 泄压
		if(this.vacuumEnabled) {
			float maxVac = Math.min(100.0F, Math.max(0.0F, stats.vacuumStrength * 100.0F));
			float vacGain = VACUUM_PER_PUMP * Math.max(0, stats.vacuumCount);
			if(this.vacuumLevel < maxVac) {
				this.vacuumLevel = Math.min(maxVac, this.vacuumLevel + vacGain);
			} else if(this.vacuumLevel > maxVac) {
				this.vacuumLevel = Math.max(maxVac, this.vacuumLevel - VACUUM_DECAY_PER_TICK);
			}
		} else if(this.vacuumLevel > 0.0F) {
			this.vacuumLevel = Math.max(0.0F, this.vacuumLevel - VACUUM_DECAY_PER_TICK);
		}

		// 温度与真空达标后，每 1t 连续平滑执行流体精馏（累积满整批后结算一次固体与 markDirty）
		boolean tempReady = this.temperature >= this.targetTempC - 0.01F;
		boolean vacuumReady = !rec.vacuumRequired || this.vacuumLevel >= VACUUM_REQUIRED_LEVEL;
		if(tempReady && vacuumReady) {
			this.working = true;
			executeMicroChemicalStep(rec, actualMb, yieldFactor, prevProg, nextProg, batchIn);
		} else {
			this.working = false;
		}
	}

	private void decayState() {
		if(this.vacuumLevel > 0.0F) {
			this.vacuumLevel = Math.max(0.0F, this.vacuumLevel - VACUUM_DECAY_PER_TICK);
		}
		if(this.temperature > AMBIENT_TEMP) {
			this.temperature = Math.max(AMBIENT_TEMP, this.temperature - TEMP_DECAY_PER_TICK);
		} else if(this.temperature < AMBIENT_TEMP) {
			this.temperature = AMBIENT_TEMP;
		}
	}

	/** 累计差分计算本 tick 精确产出量，保证任意小流量 (1..50 mB/t) 下整批总产出 100% 守恒无舍入漂移 */
	private static int computeStepOutput(int recipeOutFill, float yieldFactor, int prevProg, int nextProg, int batchIn) {
		int targetTotal = Math.round(recipeOutFill * yieldFactor);
		if(targetTotal <= 0 || batchIn <= 0) return 0;
		long prevCum = ((long) targetTotal * prevProg) / batchIn;
		long nextCum = ((long) targetTotal * nextProg) / batchIn;
		return (int) Math.max(0L, nextCum - prevCum);
	}

	private boolean canAcceptMicroOutputs(ChemicalRecipe rec, float yieldFactor,
			int prevProg, int nextProg, int batchIn, boolean checkSolids) {
		for(int i = 0; i < rec.outputFluids.length; i++) {
			FluidStack out = rec.outputFluids[i];
			FluidTank tank = tanks[1 + i];
			int add = computeStepOutput(out.fill, yieldFactor, prevProg, nextProg, batchIn);
			if(tank.getFill() > 0 && tank.getTankType() != out.type) return false;
			if(add > 0) {
				if(tank.getFill() + add > tank.getMaxFill()) return false;
			} else if(out.fill > 0 && tank.getFill() >= tank.getMaxFill()) {
				return false;
			}
		}
		if(checkSolids) {
			for(int i = 0; i < rec.outputSolids.length; i++) {
				if(!canFitSolid(SLOT_SOLID_OUT1 + i, rec.outputSolids[i])) return false;
			}
		}
		return true;
	}

	private void executeMicroChemicalStep(ChemicalRecipe rec, int actualMb, float yieldFactor,
			int prevProg, int nextProg, int batchIn) {
		// 在本批次首次产生液相输出前先扣除固体原料，防止中途抽走固体或中断导致漏扣，同时持久化状态避免重扣
		boolean paidSolidNow = false;
		if(rec.inputSolid != null && !this.solidConsumedForBatch) {
			if(!rec.matchesSolid(slots[SLOT_SOLID_IN])) {
				this.working = false;
				return;
			}
			slots[SLOT_SOLID_IN].stackSize -= rec.inputSolid.stackSize;
			if(slots[SLOT_SOLID_IN].stackSize <= 0) {
				slots[SLOT_SOLID_IN] = null;
			}
			this.solidConsumedForBatch = true;
			paidSolidNow = true;
		}

		tanks[0].setFill(Math.max(0, tanks[0].getFill() - actualMb));
		for(int i = 0; i < rec.outputFluids.length; i++) {
			FluidStack out = rec.outputFluids[i];
			FluidTank tank = tanks[1 + i];
			int add = computeStepOutput(out.fill, yieldFactor, prevProg, nextProg, batchIn);
			if(add > 0) {
				if(tank.getTankType() != out.type) {
					tank.setTankType(out.type);
				}
				tank.setFill(Math.min(tank.getMaxFill(), tank.getFill() + add));
			}
		}

		this.progress = nextProg;
		this.dirtyPending = true;

		if(this.progress >= batchIn) {
			this.progress = 0;
			this.solidConsumedForBatch = false;
			for(int i = 0; i < rec.outputSolids.length; i++) {
				insertSolid(SLOT_SOLID_OUT1 + i, rec.outputSolids[i]);
			}
			this.dirtyPending = false;
			this.markDirty();
		} else if(paidSolidNow) {
			this.dirtyPending = false;
			this.markDirty();
		}
	}

	private boolean canFitSolid(int slotIdx, ItemStack toAdd) {
		if(toAdd == null || toAdd.getItem() == null || toAdd.stackSize <= 0) return true;
		ItemStack cur = slots[slotIdx];
		if(cur == null) return true;
		if(cur.getItem() != toAdd.getItem() || cur.getItemDamage() != toAdd.getItemDamage()) return false;
		if(!ItemStack.areItemStackTagsEqual(cur, toAdd)) return false;
		return cur.stackSize + toAdd.stackSize <= cur.getMaxStackSize();
	}

	private void insertSolid(int slotIdx, ItemStack toAdd) {
		if(toAdd == null || toAdd.getItem() == null || toAdd.stackSize <= 0) return;
		ItemStack cur = slots[slotIdx];
		if(cur == null) {
			slots[slotIdx] = toAdd.copy();
		} else {
			cur.stackSize = Math.min(cur.getMaxStackSize(), cur.stackSize + toAdd.stackSize);
		}
	}

	public long getPowerScaled(long scale) {
		return (this.power * scale) / MAX_POWER;
	}

	public double getTemperatureRatio() {
		return Math.max(0.0D, Math.min(1.0D, (this.temperature - AMBIENT_TEMP) / (MAX_TEMP - AMBIENT_TEMP)));
	}

	public double getVacuumRatio() {
		return Math.max(0.0D, Math.min(1.0D, this.vacuumLevel / 100.0D));
	}

	// ==================== IControlReceiver（GUI 左侧双旋钮控制） ====================

	@Override
	public boolean hasPermission(EntityPlayer player) {
		return this.isUseableByPlayer(player);
	}

	@Override
	public void receiveControl(EntityPlayer player, NBTTagCompound data) {
		if(data == null || !this.assembled) return;
		boolean changed = false;
		if(data.hasKey("toggleMode")) {
			this.chemicalMode = !this.chemicalMode;
			changed = true;
		}
		if(data.hasKey("toggleVacuum")) {
			if(this.vacuumEnabled) {
				this.vacuumEnabled = false;
				changed = true;
			} else if(this.stats != null && this.stats.isVacuumReady()) {
				this.vacuumEnabled = true;
				changed = true;
			}
		}
		if(changed) {
			this.markDirty();
			this.networkPackNT(50);
		}
	}

	// ==================== ISidedInventory ====================

	private static final int[] ACCESSIBLE_SLOTS = new int[] { SLOT_SOLID_IN, SLOT_SOLID_OUT1, SLOT_SOLID_OUT2 };
	private static final int[] EMPTY_SLOTS = new int[0];

	@Override
	public int[] getAccessibleSlotsFromSide(int side) {
		return this.assembled ? ACCESSIBLE_SLOTS : EMPTY_SLOTS;
	}

	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack) {
		return this.assembled && slot == SLOT_SOLID_IN;
	}

	@Override
	public boolean canInsertItem(int slot, ItemStack stack, int side) {
		return this.assembled && slot == SLOT_SOLID_IN;
	}

	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side) {
		return this.assembled && (slot == SLOT_SOLID_OUT1 || slot == SLOT_SOLID_OUT2);
	}

	// ==================== IEnergyReceiverMK2 ====================

	@Override
	public long getPower() {
		return this.power;
	}

	@Override
	public void setPower(long power) {
		this.power = Math.max(0L, Math.min(MAX_POWER, power));
	}

	@Override
	public long getMaxPower() {
		return MAX_POWER;
	}

	// ==================== IFluidStandardTransceiverMK2 ====================

	@Override
	public FluidTank[] getAllTanks() {
		return tanks;
	}

	@Override
	public FluidTank[] getReceivingTanks() {
		return new FluidTank[] { tanks[0] };
	}

	@Override
	public FluidTank[] getSendingTanks() {
		return new FluidTank[] { tanks[1], tanks[2], tanks[3], tanks[4], tanks[5] };
	}

	// ==================== 网络同步与区块描述包 ====================

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeBoolean(this.assembled);
		buf.writeLong(this.power);
		buf.writeBoolean(this.chemicalMode);
		buf.writeBoolean(this.vacuumEnabled);
		buf.writeFloat(this.vacuumLevel);
		buf.writeFloat(this.temperature);
		buf.writeInt(this.progress);
		buf.writeInt(this.maxProgress);
		buf.writeBoolean(this.working);
		BufferUtil.writeString(buf, this.activeRecipeKey != null ? this.activeRecipeKey : "");
		buf.writeFloat(this.targetTempC);

		DistillTowerStats s = this.stats != null ? this.stats : new DistillTowerStats();
		buf.writeInt(s.sizeX);
		buf.writeInt(s.sizeY);
		buf.writeInt(s.sizeZ);
		buf.writeInt(s.minY);
		buf.writeInt(s.interiorHeight);
		buf.writeInt(s.portCount);
		buf.writeInt(s.reboilerCount);
		buf.writeFloat(s.effectiveStages);
		buf.writeFloat(s.reboilerPower);
		buf.writeFloat(s.condenserCapacity);
		buf.writeFloat(s.refluxBalance);
		buf.writeFloat(s.copperEfficiency);
		buf.writeFloat(s.radScrubPower);
		buf.writeInt(s.vacuumCount);
		buf.writeFloat(s.vacuumStrength);

		for(int i = 0; i < tanks.length; i++) {
			tanks[i].serialize(buf);
		}
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		boolean prevAsm = this.assembled;
		this.assembled = buf.readBoolean();
		this.power = buf.readLong();
		this.chemicalMode = buf.readBoolean();
		this.vacuumEnabled = buf.readBoolean();
		this.vacuumLevel = buf.readFloat();
		this.temperature = buf.readFloat();
		this.progress = buf.readInt();
		this.maxProgress = Math.max(1, buf.readInt());
		this.working = buf.readBoolean();
		String recKey = BufferUtil.readString(buf);
		this.activeRecipeKey = recKey != null ? recKey : "";
		this.targetTempC = buf.readFloat();

		if(this.stats == null) this.stats = new DistillTowerStats();
		this.stats.sizeX = buf.readInt();
		this.stats.sizeY = buf.readInt();
		this.stats.sizeZ = buf.readInt();
		this.stats.minY = buf.readInt();
		this.stats.interiorHeight = buf.readInt();
		this.stats.portCount = buf.readInt();
		this.stats.reboilerCount = buf.readInt();
		this.stats.effectiveStages = buf.readFloat();
		this.stats.reboilerPower = buf.readFloat();
		this.stats.condenserCapacity = buf.readFloat();
		this.stats.refluxBalance = buf.readFloat();
		this.stats.copperEfficiency = buf.readFloat();
		this.stats.radScrubPower = buf.readFloat();
		this.stats.vacuumCount = buf.readInt();
		this.stats.vacuumStrength = buf.readFloat();

		for(int i = 0; i < tanks.length; i++) {
			tanks[i].deserialize(buf);
		}
		if(prevAsm != this.assembled && worldObj != null) {
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
		}
	}

	@Override
	public Packet getDescriptionPacket() {
		NBTTagCompound nbt = new NBTTagCompound();
		nbt.setBoolean("asm", assembled);
		if(stats != null) {
			NBTTagCompound st = new NBTTagCompound();
			stats.writeToNBT(st);
			nbt.setTag("stats", st);
		}
		return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, nbt);
	}

	@Override
	public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
		NBTTagCompound nbt = pkt.func_148857_g();
		this.assembled = nbt.getBoolean("asm");
		if(nbt.hasKey("stats", Constants.NBT.TAG_COMPOUND)) {
			this.stats = DistillTowerStats.readFromNBT(nbt.getCompoundTag("stats"));
		}
		if(worldObj != null) {
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
		}
	}

	// ==================== NBT 持久化 ====================

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.assembled = nbt.getBoolean("asm");
		if(nbt.hasKey("stats", Constants.NBT.TAG_COMPOUND)) {
			this.stats = DistillTowerStats.readFromNBT(nbt.getCompoundTag("stats"));
		} else {
			this.stats = new DistillTowerStats();
		}
		this.portPositions.clear();
		this.cachedPortDefs = null;
		if(nbt.hasKey("ports", Constants.NBT.TAG_LIST)) {
			NBTTagList list = nbt.getTagList("ports", Constants.NBT.TAG_COMPOUND);
			for(int i = 0; i < list.tagCount(); i++) {
				NBTTagCompound p = list.getCompoundTagAt(i);
				this.portPositions.add(new BlockPos(p.getInteger("x"), p.getInteger("y"), p.getInteger("z")));
			}
		}
		this.power = nbt.getLong("power");
		this.chemicalMode = nbt.getBoolean("chemMode");
		this.vacuumEnabled = nbt.getBoolean("vacOn");
		this.vacuumLevel = nbt.getFloat("vacLvl");
		this.temperature = nbt.hasKey("temp") ? nbt.getFloat("temp") : AMBIENT_TEMP;
		this.progress = nbt.getInteger("prog");
		this.maxProgress = Math.max(1, nbt.getInteger("maxProg"));
		this.lastRecipeId = nbt.hasKey("lastRec") ? nbt.getString("lastRec") : "";
		this.solidConsumedForBatch = nbt.getBoolean("solidPaid");
		for(int i = 0; i < tanks.length; i++) {
			if(nbt.hasKey("tank_" + i)) {
				tanks[i].readFromNBT(nbt, "tank_" + i);
			}
		}
		if(this.assembled) {
			applyTankCapacity(computeTankCapacity(this.stats));
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setBoolean("asm", assembled);
		if(stats != null) {
			NBTTagCompound st = new NBTTagCompound();
			stats.writeToNBT(st);
			nbt.setTag("stats", st);
		}
		NBTTagList list = new NBTTagList();
		for(int i = 0; i < portPositions.size(); i++) {
			BlockPos bp = portPositions.get(i);
			NBTTagCompound p = new NBTTagCompound();
			p.setInteger("x", bp.getX());
			p.setInteger("y", bp.getY());
			p.setInteger("z", bp.getZ());
			list.appendTag(p);
		}
		nbt.setTag("ports", list);
		nbt.setLong("power", power);
		nbt.setBoolean("chemMode", chemicalMode);
		nbt.setBoolean("vacOn", vacuumEnabled);
		nbt.setFloat("vacLvl", vacuumLevel);
		nbt.setFloat("temp", temperature);
		nbt.setInteger("prog", progress);
		nbt.setInteger("maxProg", maxProgress);
		if(this.lastRecipeId != null && !this.lastRecipeId.isEmpty()) {
			nbt.setString("lastRec", this.lastRecipeId);
		}
		nbt.setBoolean("solidPaid", this.solidConsumedForBatch);
		for(int i = 0; i < tanks.length; i++) {
			tanks[i].writeToNBT(nbt, "tank_" + i);
		}
	}

	public int getComparatorValue() {
		if(!this.assembled) return 0;
		return AddonRedstoneHelper.calcComparator(tanks[0].getFill(), tanks[0].getMaxFill());
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
			PREFIX_VALUE + "active",
			PREFIX_VALUE + "assembled",
			PREFIX_VALUE + "temp",
			PREFIX_VALUE + "vacuum",
			PREFIX_VALUE + "power",
			PREFIX_VALUE + "in",
			PREFIX_VALUE + "redstone",
			PREFIX_FUNCTION + "setvacuum",
			PREFIX_FUNCTION + "setmode"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "active").equals(name)) return this.working ? "1" : "0";
		if((PREFIX_VALUE + "assembled").equals(name)) return this.assembled ? "1" : "0";
		if((PREFIX_VALUE + "temp").equals(name)) return Integer.toString(Math.round(this.temperature));
		if((PREFIX_VALUE + "vacuum").equals(name)) return Integer.toString(Math.round(this.vacuumLevel));
		if((PREFIX_VALUE + "power").equals(name)) return Long.toString(this.power);
		if((PREFIX_VALUE + "in").equals(name)) return Integer.toString(tanks[0].getFill());
		if((PREFIX_VALUE + "redstone").equals(name)) return this.rsPowered ? "1" : "0";
		return null;
	}

	@Override
	public String runRORFunction(String name, String[] params) {
		if((PREFIX_FUNCTION + "setvacuum").equals(name) && params != null && params.length > 0) {
			boolean target = IRORInteractive.parseBool(params[0]);
			if(target && (this.stats == null || !this.stats.isVacuumReady())) return "0";
			this.vacuumEnabled = target;
			this.markDirty();
			return this.vacuumEnabled ? "1" : "0";
		}
		if((PREFIX_FUNCTION + "setmode").equals(name) && params != null && params.length > 0) {
			this.chemicalMode = IRORInteractive.parseBool(params[0]);
			this.markDirty();
			return this.chemicalMode ? "1" : "0";
		}
		return null;
	}
}
