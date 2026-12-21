package com.makentmgreatagain.tileentity;

import api.hbm.redstoneoverradio.IRORValueProvider;
import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.HashMap;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.inventory.FluidStack;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.machine.ItemMachineUpgrade;
import com.hbm.items.machine.ItemMachineUpgrade.UpgradeType;
import com.hbm.lib.Library;
import com.hbm.tileentity.IBufPacketReceiver;
import com.hbm.tileentity.IUpgradeInfoProvider;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.util.BobMathUtil;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.blocks.BlockIndustrialFermenter;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.recipes.IndustrialFermenterRecipes;
import com.makentmgreatagain.recipes.IndustrialFermenterRecipes.FermenterRecipe;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 工业发酵器（5×3×5 多方块机器）完整逻辑：
 * <ul>
 *   <li>槽位 0：电池放电槽；槽位 1：输入流体识别码槽；槽位 2 / 6：双升级槽（红色速度 SPEED、绿色效率 EFFECT、黑色超速传动 OVERDRIVE）；</li>
 *   <li>槽位 3：固体输入槽；槽位 4..5：2 格固体输出槽；</li>
 *   <li>储液槽 0：输入流体槽（16,000 mB）；储液槽 1：主输出流体槽（16,000 mB，实时同步到 3D 正面视窗）；储液槽 2：副输出流体槽（16,000 mB）；</li>
 *   <li>支持「固体+流体」「纯固体」「纯流体」三类自动匹配配方。</li>
 * </ul>
 */
public class TileEntityIndustrialFermenter extends TileEntityMachineBase
		implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IBufPacketReceiver, IUpgradeInfoProvider, IRORValueProvider {

	private int lastComparator = -1;
	private boolean rsPowered = false;

	public static final int SLOT_BATTERY = 0;
	public static final int SLOT_FLUID_ID = 1;
	public static final int SLOT_UPGRADE_1 = 2;
	public static final int SLOT_SOLID_IN = 3;
	public static final int SLOT_SOLID_OUT1 = 4;
	public static final int SLOT_SOLID_OUT2 = 5;
	public static final int SLOT_UPGRADE_2 = 6;
	public static final int TOTAL_SLOTS = 7;

	public static final long MAX_POWER = 1_000_000L;
	public static final int TANK_CAPACITY = 16_000;

	/** 红色速度芯片（Mk.I / II / III）：速度提升 +33% / +50% / +75% */
	private static final float[] SPEED_BONUS = { 0.0F, 0.33F, 0.50F, 0.75F };
	private static final int[] SPEED_BONUS_PCT = { 0, 33, 50, 75 };
	/** 红色速度芯片（Mk.I / II / III）：耗电增加 +75% / +150% / +300% */
	private static final double[] SPEED_POWER_PENALTY = { 0.0D, 0.75D, 1.50D, 3.00D };
	private static final int[] SPEED_POWER_PCT = { 0, 75, 150, 300 };
	/** 绿色效率芯片（Mk.I / II / III）：流体产出量 +10% / +25% / +35%（固体产物不受影响） */
	private static final float[] EFFECT_FLUID_BONUS = { 0.0F, 0.10F, 0.25F, 0.35F };
	private static final int[] EFFECT_FLUID_PCT = { 0, 10, 25, 35 };

	public long power = 0L;
	public int progress = 0;
	public int maxProgress = 200;
	public long currentPowerRate = 0L;
	public boolean isRunning = false;
	private FermenterRecipe activeRecipe = null;

	/** tanks[0]: 输入流体槽；tanks[1]: 主输出槽（同步到 3D 视窗）；tanks[2]: 副输出槽 */
	public FluidTank[] tanks;

	private PortDef[] cachedPorts;
	private AxisAlignedBB renderBB = null;

	public TileEntityIndustrialFermenter() {
		super(TOTAL_SLOTS);
		this.tanks = new FluidTank[3];
		this.tanks[0] = new FluidTank(Fluids.WATER, TANK_CAPACITY);
		this.tanks[1] = new FluidTank(Fluids.NONE, TANK_CAPACITY);
		this.tanks[2] = new FluidTank(Fluids.NONE, TANK_CAPACITY);
	}

	@Override
	public String getName() {
		return "container.industrial_fermenter";
	}

	public static boolean isValidUpgrade(ItemStack stack) {
		if(stack == null || !(stack.getItem() instanceof ItemMachineUpgrade)) return false;
		UpgradeType type = ((ItemMachineUpgrade) stack.getItem()).type;
		return type == UpgradeType.SPEED || type == UpgradeType.EFFECT || type == UpgradeType.OVERDRIVE;
	}

	private PortDef[] getPorts() {
		if(cachedPorts == null) {
			ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
			List<int[]> offsets = BlockIndustrialFermenter.getPortOffsets(dir);
			cachedPorts = new PortDef[offsets.size()];
			for(int i = 0; i < offsets.size(); i++) {
				int[] p = offsets.get(i);
				cachedPorts[i] = PortDef.make(xCoord + p[0], yCoord + p[1], zCoord + p[2], ForgeDirection.getOrientation(p[3]));
			}
		}
		return cachedPorts;
	}

	@Override
	public void updateEntity() {
		if(worldObj.isRemote) return;

		// 1. 电池放电充电 + 输入流体识别码更新
		this.power = Library.chargeTEFromItems(slots, SLOT_BATTERY, power, MAX_POWER);
		tanks[0].setType(SLOT_FLUID_ID, slots);

		// 2. 6 个地面齐平接口电力接收与流体收发（UNINOS TilePort）
		PortDef[] ports = getPorts();
		this.setupAllPorts(ports);
		this.updatePortPIFIFO();
		this.rsPowered = AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, ports);

		// 3. 计算双升级芯片等级（红色速度 SPEED、绿色效率 EFFECT、黑色超速传动 OVERDRIVE，同类叠加封顶 Mk.III）
		int speedTier = 0;
		int effectTier = 0;
		int overTier = 0;
		for(int upgSlot : new int[] { SLOT_UPGRADE_1, SLOT_UPGRADE_2 }) {
			ItemStack upg = slots[upgSlot];
			if(upg != null && upg.getItem() instanceof ItemMachineUpgrade) {
				ItemMachineUpgrade itemUpg = (ItemMachineUpgrade) upg.getItem();
				if(itemUpg.type == UpgradeType.SPEED) speedTier += itemUpg.tier;
				else if(itemUpg.type == UpgradeType.EFFECT) effectTier += itemUpg.tier;
				else if(itemUpg.type == UpgradeType.OVERDRIVE) overTier += itemUpg.tier;
			}
		}
		speedTier = Math.max(0, Math.min(3, speedTier));
		effectTier = Math.max(0, Math.min(3, effectTier));
		overTier = Math.max(0, Math.min(3, overTier));

		// 4. 匹配当前发酵配方并推进进度（绿色效率芯片仅对含固体输入的配方生效，纯流体配方不增加产出）
		FermenterRecipe recipe = IndustrialFermenterRecipes.match(slots[SLOT_SOLID_IN], tanks[0]);
		// 切换配方时立即打断并清空当前进度
		if(recipe != this.activeRecipe) {
			if(this.progress != 0) {
				this.progress = 0;
				this.markDirty();
			}
			this.activeRecipe = recipe;
		}
		int appliedEffectTier = (recipe != null && recipe.hasSolid()) ? effectTier : 0;
		if(this.rsPowered) {
			this.isRunning = false;
			this.currentPowerRate = 0L;
		} else if(recipe != null && canOutput(recipe, appliedEffectTier)
				&& com.makentmgreatagain.hook.EuropaMachineEnvHook.canOperatePrecisionOrChem(this)) {
			// 黑色超速传动：耗时按 2^等级 缩短、耗电按 4^等级 放大（与大型离心机、大型催化化工厂同一套倍率）
			double speedFactor = (1.0D + SPEED_BONUS[speedTier]) * Math.pow(2.0D, overTier);
			double powerFactor = (1.0D + SPEED_POWER_PENALTY[speedTier]) * Math.pow(4.0D, overTier);
			int effDuration = Math.max(5, (int) Math.round(recipe.duration / speedFactor));
			long effPower = Math.max(1L, Math.round(recipe.powerPerTick * powerFactor));
			this.maxProgress = effDuration;
			this.currentPowerRate = effPower;

			if(this.power >= effPower) {
				this.power -= effPower;
				this.progress++;
				this.isRunning = true;

				if(this.progress >= this.maxProgress) {
					this.progress = 0;
					craft(recipe, appliedEffectTier);
				}
				this.markDirty();
			} else {
				// 断电时打断当前配方进度
				if(this.progress != 0 || this.isRunning) {
					this.progress = 0;
					this.isRunning = false;
					this.markDirty();
				}
			}
		} else {
			if(this.progress != 0 || this.isRunning) {
				this.markDirty();
			}
			this.progress = 0;
			this.activeRecipe = null;
			this.currentPowerRate = 0L;
			this.isRunning = false;
		}

		// 5. 同步给客户端（含 GUI 进度与 3D 视窗输出液色/液位）
		if(worldObj.getTotalWorldTime() % 2 == 0) {
			this.networkPackNT(128);
		}

		int cmp = getComparatorValue();
		if(cmp != this.lastComparator) {
			this.lastComparator = cmp;
			AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, this.getBlockType(), ports);
		}
	}

	private static int getBoostedFluidFill(FluidStack out, int effectTier) {
		if(out == null) return 0;
		return Math.round(out.fill * (1.0F + EFFECT_FLUID_BONUS[effectTier]));
	}

	private boolean canOutput(FermenterRecipe r, int effectTier) {
		if(r.solidOut1 != null && !canFitItem(SLOT_SOLID_OUT1, r.solidOut1)) return false;
		if(r.solidOut2 != null && !canFitItem(SLOT_SOLID_OUT2, r.solidOut2)) return false;
		if(r.fluidOut1 != null && !canFitFluid(tanks[1], r.fluidOut1.type, getBoostedFluidFill(r.fluidOut1, effectTier))) return false;
		if(r.fluidOut2 != null && !canFitFluid(tanks[2], r.fluidOut2.type, getBoostedFluidFill(r.fluidOut2, effectTier))) return false;
		return true;
	}

	private boolean canFitItem(int slotIdx, ItemStack out) {
		ItemStack cur = slots[slotIdx];
		if(cur == null) return true;
		if(!cur.isItemEqual(out) || !ItemStack.areItemStackTagsEqual(cur, out)) return false;
		return cur.stackSize + out.stackSize <= Math.min(getInventoryStackLimit(), cur.getMaxStackSize());
	}

	private boolean canFitFluid(FluidTank tank, FluidType type, int amount) {
		if(tank.getFill() <= 0) return amount <= tank.getMaxFill();
		return tank.getTankType() == type && tank.getFill() + amount <= tank.getMaxFill();
	}

	private void craft(FermenterRecipe r, int effectTier) {
		if(r.hasSolid()) {
			this.decrStackSize(SLOT_SOLID_IN, r.getSolidCount());
		}
		if(r.fluidInput != null) {
			tanks[0].setFill(Math.max(0, tanks[0].getFill() - r.fluidInput.fill));
		}
		// 固体产物不受绿色效率芯片加成
		if(r.solidOut1 != null) insertOutputItem(SLOT_SOLID_OUT1, r.solidOut1);
		if(r.solidOut2 != null) insertOutputItem(SLOT_SOLID_OUT2, r.solidOut2);
		// 流体产物享受绿色效率芯片额外产出（+10% / +25% / +35%）
		if(r.fluidOut1 != null) {
			int fill1 = getBoostedFluidFill(r.fluidOut1, effectTier);
			if(tanks[1].getFill() <= 0) tanks[1].setTankType(r.fluidOut1.type);
			tanks[1].setFill(Math.min(tanks[1].getMaxFill(), tanks[1].getFill() + fill1));
		}
		if(r.fluidOut2 != null) {
			int fill2 = getBoostedFluidFill(r.fluidOut2, effectTier);
			if(tanks[2].getFill() <= 0) tanks[2].setTankType(r.fluidOut2.type);
			tanks[2].setFill(Math.min(tanks[2].getMaxFill(), tanks[2].getFill() + fill2));
		}
	}

	// ==================== IUpgradeInfoProvider 芯片提示 ====================
	@Override
	public boolean canProvideInfo(UpgradeType type, int level, boolean extendedInfo) {
		return type == UpgradeType.SPEED || type == UpgradeType.EFFECT || type == UpgradeType.OVERDRIVE;
	}

	@Override
	public void provideInfo(UpgradeType type, int level, List<String> info, boolean extendedInfo) {
		info.add(IUpgradeInfoProvider.getStandardLabel(ModBlocks.machine_industrial_fermenter));
		int tier = Math.max(1, Math.min(3, level));
		if(type == UpgradeType.SPEED) {
			info.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey(IUpgradeInfoProvider.KEY_SPEED, "+" + SPEED_BONUS_PCT[tier] + "%"));
			info.add(EnumChatFormatting.RED + I18nUtil.resolveKey(IUpgradeInfoProvider.KEY_CONSUMPTION, "+" + SPEED_POWER_PCT[tier] + "%"));
		} else if(type == UpgradeType.EFFECT) {
			info.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey("upgrade.industrial_fermenter.fluid_output", "+" + EFFECT_FLUID_PCT[tier] + "%"));
		} else if(type == UpgradeType.OVERDRIVE) {
			info.add((BobMathUtil.getBlink() ? EnumChatFormatting.RED : EnumChatFormatting.DARK_GRAY) + "YES");
		}
	}

	@Override
	public HashMap<UpgradeType, Integer> getValidUpgrades() {
		HashMap<UpgradeType, Integer> upgrades = new HashMap<UpgradeType, Integer>();
		upgrades.put(UpgradeType.SPEED, 3);
		upgrades.put(UpgradeType.EFFECT, 3);
		upgrades.put(UpgradeType.OVERDRIVE, 3);
		return upgrades;
	}

	private void insertOutputItem(int slotIdx, ItemStack out) {
		if(slots[slotIdx] == null) {
			slots[slotIdx] = out.copy();
		} else {
			slots[slotIdx].stackSize += out.stackSize;
		}
	}

	public int getPowerScaled(int maxPixels) {
		return (int) (this.power * maxPixels / MAX_POWER);
	}

	/** 供渲染器与 GUI 获取主输出液体颜色（RGB），无液体时返回 -1 */
	public int getOutputFluidColor() {
		if(tanks == null || tanks.length < 2 || tanks[1] == null) return -1;
		FluidType type = tanks[1].getTankType();
		if(type == null || type == Fluids.NONE || tanks[1].getFill() <= 0) return -1;
		return type.getColor();
	}

	/** 供渲染器获取主输出液位比例（0.0F .. 1.0F） */
	public float getOutputFillRatio() {
		if(tanks == null || tanks.length < 2 || tanks[1] == null || tanks[1].getMaxFill() <= 0) return 0.0F;
		return Math.max(0.0F, Math.min(1.0F, (float) tanks[1].getFill() / (float) tanks[1].getMaxFill()));
	}

	// ==================== ISidedInventory 自动化支持 ====================
	private static final int[] ACCESSIBLE_SLOTS = new int[] { SLOT_SOLID_IN, SLOT_SOLID_OUT1, SLOT_SOLID_OUT2 };

	@Override
	public int[] getAccessibleSlotsFromSide(int side) {
		return ACCESSIBLE_SLOTS;
	}

	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack) {
		return slot == SLOT_SOLID_IN;
	}

	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side) {
		return slot == SLOT_SOLID_OUT1 || slot == SLOT_SOLID_OUT2;
	}

	// ==================== IEnergyReceiverMK2 ====================
	@Override
	public long getPower() { return this.power; }

	@Override
	public void setPower(long power) { this.power = Math.max(0L, Math.min(MAX_POWER, power)); }

	@Override
	public long getMaxPower() { return MAX_POWER; }

	// ==================== IFluidStandardTransceiverMK2 ====================
	@Override
	public FluidTank[] getAllTanks() { return tanks; }

	@Override
	public FluidTank[] getReceivingTanks() { return new FluidTank[] { tanks[0] }; }

	@Override
	public FluidTank[] getSendingTanks() { return new FluidTank[] { tanks[1], tanks[2] }; }

	// ==================== 同步与存档 ====================
	@Override
	public void serialize(ByteBuf buf) {
		buf.writeLong(this.power);
		buf.writeInt(this.progress);
		buf.writeInt(this.maxProgress);
		buf.writeLong(this.currentPowerRate);
		buf.writeBoolean(this.isRunning);
		for(int i = 0; i < tanks.length; i++) {
			tanks[i].serialize(buf);
		}
	}

	@Override
	public void deserialize(ByteBuf buf) {
		this.power = buf.readLong();
		this.progress = buf.readInt();
		this.maxProgress = buf.readInt();
		this.currentPowerRate = buf.readLong();
		this.isRunning = buf.readBoolean();
		for(int i = 0; i < tanks.length; i++) {
			tanks[i].deserialize(buf);
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.power = nbt.getLong("power");
		this.progress = nbt.getInteger("progress");
		this.maxProgress = Math.max(1, nbt.getInteger("maxProgress"));
		this.isRunning = nbt.getBoolean("isRunning");
		for(int i = 0; i < tanks.length; i++) {
			tanks[i].readFromNBT(nbt, "tank_" + i);
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", this.power);
		nbt.setInteger("progress", this.progress);
		nbt.setInteger("maxProgress", this.maxProgress);
		nbt.setBoolean("isRunning", this.isRunning);
		for(int i = 0; i < tanks.length; i++) {
			tanks[i].writeToNBT(nbt, "tank_" + i);
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public AxisAlignedBB getRenderBoundingBox() {
		if(renderBB == null) {
			renderBB = AxisAlignedBB.getBoundingBox(
					xCoord - 3, yCoord, zCoord - 3,
					xCoord + 4, yCoord + 6, zCoord + 4);
		}
		return renderBB;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}

	public int getComparatorValue() {
		if(this.progress > 0 && this.maxProgress > 0) {
			return AddonRedstoneHelper.calcComparator(this.progress, this.maxProgress);
		}
		return AddonRedstoneHelper.calcComparator(this.power, MAX_POWER);
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
			PREFIX_VALUE + "active",
			PREFIX_VALUE + "progress",
			PREFIX_VALUE + "power",
			PREFIX_VALUE + "redstone"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "active").equals(name)) return this.isRunning ? "1" : "0";
		if((PREFIX_VALUE + "progress").equals(name)) return Integer.toString(this.maxProgress > 0 ? Math.min(100, (int) Math.round(this.progress * 100.0D / this.maxProgress)) : 0);
		if((PREFIX_VALUE + "power").equals(name)) return Long.toString(this.power);
		if((PREFIX_VALUE + "redstone").equals(name)) return this.rsPowered ? "1" : "0";
		return null;
	}
}
