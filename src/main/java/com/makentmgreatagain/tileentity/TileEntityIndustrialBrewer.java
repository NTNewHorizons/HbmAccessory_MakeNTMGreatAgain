package com.makentmgreatagain.tileentity;

import java.util.List;
import java.util.Random;

import com.hbm.blocks.BlockDummyable;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.ModItems;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.lib.Library;
import com.hbm.main.MainRegistry;
import com.hbm.sound.AudioWrapper;
import com.hbm.tileentity.IBufPacketReceiver;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.makentmgreatagain.alchemy_sword.AlchemySwordGrowth;
import com.makentmgreatagain.alchemy_sword.ItemAlchemySword;
import com.makentmgreatagain.alchemy_sword.SwordInfusionData;
import com.makentmgreatagain.alchemy_sword.SwordInfusionEngine;
import com.makentmgreatagain.blocks.BlockIndustrialBrewer;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.brew.BrewEngine;
import com.makentmgreatagain.brew.BrewRegistry;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.items.ItemIndustrialBottle;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 工业酿造机（Industrial Brewer）核心 TileEntity（三联 4 挡旋钮 + 全自动连续酿造）。
 *
 * <h3>槽位布局（共 9 格，1:1 对齐 gui_industrial_brewer.png）</h3>
 * <ul>
 *   <li>0：电池槽 (8,70)；1：基底流体识别码槽 (41,71)；</li>
 *   <li>2..4：3 个自由配料槽 (63/81/99, 19)；</li>
 *   <li>5：陈酿 / 放射源催陈槽 (81,71，橡木/木板/木炭每次耗 1，放射源不消耗)；</li>
 *   <li>6：空瓶输入槽 (63,53，支持空工业酒瓶或原版玻璃瓶)；</li>
 *   <li>7：成品酒瓶输出槽 (99,71)；8：副产固体输出槽 (134,53)。</li>
 * </ul>
 *
 * <h3>三联 4 挡旋钮</h3>
 * <ul>
 *   <li>旋钮 1 (120,72)：酿造路线（0=低温精酿, 1=高温精馏, 2=药理萃取, 3=核子特调）；</li>
 *   <li>旋钮 2 (137,72)：温控挡位（0=75°C, 1=92°C, 2=112°C, 3=135°C）；</li>
 *   <li>旋钮 3 (154,72)：陈酿/辐照深度（0=即酿, 1=轻陈, 2=标准, 3=深陈）。</li>
 * </ul>
 */
public class TileEntityIndustrialBrewer extends TileEntityMachineBase
		implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IBufPacketReceiver {

	public static final int SLOT_BATTERY = 0;
	public static final int SLOT_FLUID_ID = 1;
	public static final int SLOT_ING_1 = 2;
	public static final int SLOT_ING_2 = 3;
	public static final int SLOT_ING_3 = 4;
	public static final int SLOT_CATALYST = 5;
	public static final int SLOT_BOTTLE_IN = 6;
	public static final int SLOT_BOTTLE_OUT = 7;
	public static final int SLOT_BYPRODUCT = 8;
	public static final int TOTAL_SLOTS = 9;

	public static final long MAX_POWER = 500_000L;
	public static final long POWER_PER_TICK = 200L;
	public static final int BASE_TANK_CAP = 8_000;
	public static final int SIDE_TANK_CAP = 4_000;
	/** 每瓶消耗 250 mB 基底流体（1 桶 = 4 瓶） */
	public static final int FLUID_PER_BOTTLE = 250;

	/** 温控旋钮 4 挡对应目标温度（°C）：覆盖 4 条路线最佳温区 */
	public static final double[] TEMP_TIERS = new double[] { 75.0D, 92.0D, 112.0D, 135.0D };

	public long power = 0L;
	/** tanks[0]: 主基底输入槽 (41,19)；tanks[1]: 副产流体输出槽 (152,19，如精馏酒头甲醇) */
	public FluidTank[] tanks;

	/** 三联 4 挡旋钮状态（各自 0..3） */
	public int routeId = BrewData.ROUTE_CRAFT;
	public int tempTier = 0;
	public int agingTier = 1;

	public double currentTempC = 20.0D;
	public boolean heating = false;
	public boolean brewing = false;
	public int progress = 0;
	public int maxProgress = 124;

	public String activeBrewerName = "";
	public int batchCounter = 0;
	/** 最近一瓶酿成的成品数据，用于 12×12 属性滴格实时展示参考 */
	public BrewData lastBrewed = null;

	private double cycleTempSum = 0.0D;
	private double cycleTempMax = 20.0D;
	private int cycleTempSamples = 0;
	/** 当前批次原料/器皿/工艺签名，用于检测中途变动并立即重置进度（保持炉温不动） */
	private String activeBrewSignature = null;

	private PortDef[] cachedPorts;
	private AxisAlignedBB renderBB = null;

	private static final String SOUND_LOOP = "makentmgreatagain:block.industrialBrewerLoop";
	private AudioWrapper audio;
	private float audioVol = 0.0F;

	public TileEntityIndustrialBrewer() {
		super(TOTAL_SLOTS);
		this.tanks = new FluidTank[2];
		this.tanks[0] = new FluidTank(Fluids.WATER, BASE_TANK_CAP);
		FluidType sideDefault = (ModFluids.METHANOL != null && ModFluids.METHANOL.type != null)
				? ModFluids.METHANOL.type : Fluids.NONE;
		this.tanks[1] = new FluidTank(sideDefault, SIDE_TANK_CAP);
	}

	@Override
	public String getName() {
		return "container.industrial_brewer";
	}

	private PortDef[] getPorts() {
		if(cachedPorts == null) {
			ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
			List<int[]> offsets = BlockIndustrialBrewer.getPortOffsets(dir);
			cachedPorts = new PortDef[offsets.size()];
			for(int i = 0; i < offsets.size(); i++) {
				int[] p = offsets.get(i);
				cachedPorts[i] = PortDef.make(xCoord + p[0], yCoord + p[1], zCoord + p[2], ForgeDirection.getOrientation(p[3]));
			}
		}
		return cachedPorts;
	}

	public double getTargetTempC() {
		int idx = Math.max(0, Math.min(TEMP_TIERS.length - 1, tempTier));
		return TEMP_TIERS[idx];
	}

	public void setDial(int dialIndex, int state, String operatorName) {
		int clamped = ((state % 4) + 4) % 4;
		boolean processChanged = false;
		if(dialIndex == 0) {
			if(this.routeId != clamped) processChanged = true;
			this.routeId = clamped;
		} else if(dialIndex == 1) {
			this.tempTier = clamped;
		} else if(dialIndex == 2) {
			if(this.agingTier != clamped) processChanged = true;
			this.agingTier = clamped;
		}
		if(processChanged) {
			resetBrewProgressKeepTemp();
		}
		if(operatorName != null && operatorName.length() > 0) {
			this.activeBrewerName = operatorName;
		}
		markDirty();
	}

	/** 立即重置酿造进度与本批温度采样，但保持当前炉腔温度不变。 */
	private void resetBrewProgressKeepTemp() {
		this.progress = 0;
		this.brewing = false;
		this.cycleTempSum = 0.0D;
		this.cycleTempMax = this.currentTempC;
		this.cycleTempSamples = 0;
	}

	/** 生成当前基底流体 + 3 个配料槽 + 陈酿器皿槽 + 路线/陈酿挡位的快照签名（不含温度，用于变动检测）。 */
	private String computeBrewSignature() {
		StringBuilder sb = new StringBuilder(64);
		FluidType ft = tanks[0].getTankType();
		sb.append(ft != null ? ft.getName() : "NONE").append('|');
		sb.append(routeId).append('|').append(agingTier).append('|');
		appendSlotSig(sb, slots[SLOT_ING_1]).append('|');
		appendSlotSig(sb, slots[SLOT_ING_2]).append('|');
		appendSlotSig(sb, slots[SLOT_ING_3]).append('|');
		appendSlotSig(sb, slots[SLOT_CATALYST]).append('|');
		if(isAlchemySwordInput(slots[SLOT_BOTTLE_IN])) {
			sb.append("SWORD:").append(AlchemySwordGrowth.getStage(slots[SLOT_BOTTLE_IN]));
		} else {
			sb.append("BOTTLE");
		}
		return sb.toString();
	}

	private static StringBuilder appendSlotSig(StringBuilder sb, ItemStack st) {
		if(st == null || st.getItem() == null || st.stackSize <= 0) {
			return sb.append('-');
		}
		sb.append(net.minecraft.item.Item.getIdFromItem(st.getItem())).append(':').append(st.getItemDamage());
		if(ItemIndustrialBottle.isFilled(st) && st.hasTagCompound()) {
			sb.append('#').append(st.getTagCompound().hashCode());
		}
		return sb;
	}

	public void noteOperator(String playerName) {
		if(playerName != null && playerName.length() > 0) {
			this.activeBrewerName = playerName;
		}
	}

	private boolean isEmptyBottleInput(ItemStack st) {
		if(st == null || st.stackSize <= 0) return false;
		return st.getItem() instanceof ItemIndustrialBottle && st.getItemDamage() == ItemIndustrialBottle.META_EMPTY;
	}

	private boolean isAlchemySwordInput(ItemStack st) {
		return st != null && st.stackSize > 0 && st.getItem() instanceof ItemAlchemySword;
	}

	private boolean hasAnyIngredient() {
		return (slots[SLOT_ING_1] != null && slots[SLOT_ING_1].stackSize > 0)
				|| (slots[SLOT_ING_2] != null && slots[SLOT_ING_2].stackSize > 0)
				|| (slots[SLOT_ING_3] != null && slots[SLOT_ING_3].stackSize > 0);
	}

	/** 判断当前是否具备自动酿造或剑淬炼条件（剑淬炼静默按剑自身阶段门控，不在 GUI 中报错）。 */
	public boolean canBrewNow() {
		if(!com.makentmgreatagain.hook.EuropaMachineEnvHook.canOperatePrecisionOrChem(this)) return false;
		if(power < POWER_PER_TICK) return false;
		if(tanks[0].getFill() < FLUID_PER_BOTTLE) return false;
		if(slots[SLOT_BOTTLE_OUT] != null) return false;

		if(isAlchemySwordInput(slots[SLOT_BOTTLE_IN])) {
			FluidType base = tanks[0].getTankType();
			if(base == null || base == Fluids.NONE) return false;
			int swordStage = AlchemySwordGrowth.getStage(slots[SLOT_BOTTLE_IN]);
			if(swordStage < AlchemySwordGrowth.STAGE_FLUID_UNLOCK) return false;
			if(swordStage < AlchemySwordGrowth.STAGE_FULL_UNLOCK) {
				// 5 <= stage < 10：仅当配料槽全空时才启动纯基底流体淬炼，有配料则静默待机
				return !hasAnyIngredient();
			}
			// stage >= 10：允许基底流体 + 0~3 格配料 + 催陈槽 + 三联旋钮完整淬炼
			return true;
		}

		if(!isEmptyBottleInput(slots[SLOT_BOTTLE_IN])) return false;
		// 纯水至少需要放 1 样配料；乙醇/重水/经验液等特色流体支持纯流体精馏或特调
		if(tanks[0].getTankType() == Fluids.WATER && !hasAnyIngredient()) return false;
		return true;
	}

	/** 供 12×12 属性滴格实时预览当前槽位 + 三联旋钮的酒液属性（支持传入随机源做随机模拟，不消耗原料）。 */
	public BrewData computePreview() {
		return computePreview(null);
	}

	public BrewData computePreview(Random rand) {
		ItemStack[] ings = new ItemStack[] { slots[SLOT_ING_1], slots[SLOT_ING_2], slots[SLOT_ING_3] };
		double evalTemp = (brewing && cycleTempSamples > 0) ? (cycleTempSum / cycleTempSamples) : getTargetTempC();
		double evalMax = brewing ? Math.max(cycleTempMax, currentTempC) : getTargetTempC();
		long day = worldObj != null ? (worldObj.getTotalWorldTime() / 24000L + 1L) : 1L;
		return BrewEngine.evaluate(
				tanks[0].getTankType(), ings, slots[SLOT_CATALYST],
				routeId, evalTemp, evalMax, agingTier,
				"", activeBrewerName, batchCounter + 1, day, rand);
	}

	@Override
	public void updateEntity() {
		if(worldObj.isRemote) {
			updateClientAudio();
			spawnClientParticles();
			return;
		}

		// 1. 电池放电充电 + 流体识别码/空罐自动认领邻接管道流体
		this.power = Library.chargeTEFromItems(slots, SLOT_BATTERY, power, MAX_POWER);

		if(slots[SLOT_FLUID_ID] != null && slots[SLOT_FLUID_ID].getItem() instanceof IItemFluidIdentifier) {
			tanks[0].setType(SLOT_FLUID_ID, slots);
		} else if(tanks[0].getFill() == 0 && worldObj.getTotalWorldTime() % 5L == 0L) {
			autoDetectAdjacentInputFluid();
		}

		// 2. 6 个地面齐平接口电力接收与流体收发（UNINOS TilePort）
		this.setupAllPorts(getPorts());
		this.updatePortPIFIFO();

		// 若酿造过程中更换了基底流体、输入原料、陈酿器皿或工艺挡位，立刻重置酿造进度（炉温不动）
		String currentSig = computeBrewSignature();
		if(activeBrewSignature != null && !activeBrewSignature.equals(currentSig)) {
			resetBrewProgressKeepTemp();
		}
		activeBrewSignature = currentSig;

		// 2. 自动预热升温（升温速率放慢一倍：+0.375°C/tick）→ 到达目标温度后再开始酿造
		if(canBrewNow()) {
			power -= POWER_PER_TICK;
			double tgt = getTargetTempC();
			double diff = tgt - currentTempC;
			if(Math.abs(diff) <= 0.375D) {
				currentTempC = tgt;
			} else if(diff > 0.0D) {
				currentTempC += 0.375D;
			} else {
				currentTempC -= 0.625D;
			}

			boolean atTargetTemp = Math.abs(currentTempC - tgt) <= 1.5D;
			int targetDur = BrewEngine.getBrewDurationTicks(routeId, agingTier);
			maxProgress = targetDur;

			if(!atTargetTemp) {
				// 尚未到达目标温度：保持升温/调温状态，暂不推进酿造进度
				heating = true;
				brewing = false;
			} else {
				heating = false;
				if(!brewing) {
					brewing = true;
					if(progress == 0) {
						cycleTempSum = 0.0D;
						cycleTempMax = currentTempC;
						cycleTempSamples = 0;
					}
				}
				cycleTempSum += currentTempC;
				if(currentTempC > cycleTempMax) cycleTempMax = currentTempC;
				cycleTempSamples++;
				progress++;

				if(progress >= maxProgress) {
					completeOneBottle();
				}
			}
		} else {
			heating = false;
			brewing = false;
			if(progress > 0) progress = Math.max(0, progress - 2);
			if(currentTempC > 20.0D) {
				currentTempC = Math.max(20.0D, currentTempC - 0.18D);
			}
		}

		this.networkPackNT(64);
	}

	private void completeOneBottle() {
		if(isAlchemySwordInput(slots[SLOT_BOTTLE_IN])) {
			completeSwordInfusion();
			return;
		}
		ItemStack[] ingSnaps = new ItemStack[3];
		for(int i = 0; i < 3; i++) {
			if(slots[SLOT_ING_1 + i] != null && slots[SLOT_ING_1 + i].stackSize > 0) {
				ingSnaps[i] = slots[SLOT_ING_1 + i].copy();
				ingSnaps[i].stackSize = 1;
			}
		}
		ItemStack catSnap = slots[SLOT_CATALYST] != null ? slots[SLOT_CATALYST].copy() : null;
		double avgTemp = cycleTempSamples > 0 ? (cycleTempSum / cycleTempSamples) : currentTempC;
		long worldDay = worldObj.getTotalWorldTime() / 24000L + 1L;

		BrewData result = BrewEngine.evaluate(
				tanks[0].getTankType(), ingSnaps, catSnap,
				routeId, avgTemp, cycleTempMax, agingTier,
				"", activeBrewerName, batchCounter + 1, worldDay, worldObj.rand);

		ItemStack produced = ItemIndustrialBottle.createFilled(result);
		ItemStack curOut = slots[SLOT_BOTTLE_OUT];
		if(curOut != null) {
			if(!curOut.isItemEqual(produced) || !ItemStack.areItemStackTagsEqual(curOut, produced)
					|| curOut.stackSize + 1 > curOut.getMaxStackSize()) {
				// 输出槽里放着不同风味的酒瓶或已满：暂停在 99% 等待取出，不白吞原料
				progress = maxProgress - 1;
				return;
			}
			curOut.stackSize++;
		} else {
			slots[SLOT_BOTTLE_OUT] = produced;
		}

		// 扣除本瓶原料（250 mB 流体 + 1 空瓶 + 各配料 1 个 + 天然木炭/橡木 1 个；放射源不消耗）
		batchCounter++;
		tanks[0].setFill(Math.max(0, tanks[0].getFill() - FLUID_PER_BOTTLE));
		slots[SLOT_BOTTLE_IN].stackSize--;
		if(slots[SLOT_BOTTLE_IN].stackSize <= 0) slots[SLOT_BOTTLE_IN] = null;

		for(int i = 0; i < 3; i++) {
			ItemStack st = slots[SLOT_ING_1 + i];
			if(st != null && st.stackSize > 0) {
				st.stackSize--;
				if(st.stackSize <= 0) slots[SLOT_ING_1 + i] = null;
			}
		}

		if(slots[SLOT_CATALYST] != null
				&& BrewRegistry.getVesselType(slots[SLOT_CATALYST]) != BrewRegistry.VESSEL_NONE
				&& !BrewRegistry.isVesselReusable(slots[SLOT_CATALYST])) {
			slots[SLOT_CATALYST].stackSize--;
			if(slots[SLOT_CATALYST].stackSize <= 0) slots[SLOT_CATALYST] = null;
		}

		// 按路线分流右侧副产流体与副产固体，串联整个工业产线
		FluidType sideFluid = null;
		int sideAmount = 0;
		ItemStack sideSolid = null;
		switch(routeId) {
		case BrewData.ROUTE_DISTILL:
			if(result.abv >= 70.0F && ModFluids.FUSEL_OIL != null && ModFluids.FUSEL_OIL.type != null) {
				sideFluid = ModFluids.FUSEL_OIL.type;
				sideAmount = 60;
			} else if(ModFluids.METHANOL != null && ModFluids.METHANOL.type != null) {
				sideFluid = ModFluids.METHANOL.type;
				sideAmount = 60;
			}
			if(ModItems.biomass != null) sideSolid = new ItemStack(ModItems.biomass, 1);
			break;
		case BrewData.ROUTE_PHARMA:
			if(ModFluids.FUSEL_OIL != null && ModFluids.FUSEL_OIL.type != null) {
				sideFluid = ModFluids.FUSEL_OIL.type;
				sideAmount = 50;
			}
			if(ModItems.powder_fertilizer != null) sideSolid = new ItemStack(ModItems.powder_fertilizer, 1);
			break;
		case BrewData.ROUTE_NUCLEAR:
			if(result.cherenkovGlow) {
				sideFluid = Fluids.HEAVYWATER;
				sideAmount = 40;
			} else {
				sideFluid = Fluids.COLLOID;
				sideAmount = 50;
			}
			if(ModItems.niter != null) sideSolid = new ItemStack(ModItems.niter, 1);
			break;
		default: // ROUTE_CRAFT 低温精酿
			sideFluid = Fluids.CARBONDIOXIDE;
			sideAmount = 60;
			if(ModItems.biomass != null) sideSolid = new ItemStack(ModItems.biomass, 1);
			break;
		}

		if(sideFluid != null && sideAmount > 0) {
			if(tanks[1].getTankType() != sideFluid && tanks[1].getFill() == 0) {
				tanks[1].setTankType(sideFluid);
			}
			if(tanks[1].getTankType() == sideFluid) {
				tanks[1].setFill(Math.min(tanks[1].getMaxFill(), tanks[1].getFill() + sideAmount));
			}
		}

		boolean hadAnySolid = ingSnaps[0] != null || ingSnaps[1] != null || ingSnaps[2] != null;
		if(hadAnySolid && sideSolid != null) {
			insertByproduct(sideSolid);
		}

		this.lastBrewed = result;
		resetBrewProgressKeepTemp();
		this.activeBrewSignature = computeBrewSignature();
		markDirty();
	}

	/** 完成一次淬炼魔剑工业酿造淬炼：仅覆盖特调属性组，永久保留剑身阶段（stage）与经验（xp）。 */
	private void completeSwordInfusion() {
		ItemStack swordIn = slots[SLOT_BOTTLE_IN];
		if(!isAlchemySwordInput(swordIn)) {
			resetBrewProgressKeepTemp();
			return;
		}
		if(slots[SLOT_BOTTLE_OUT] != null) {
			progress = maxProgress - 1;
			return;
		}

		int swordStage = AlchemySwordGrowth.getStage(swordIn);
		if(swordStage < AlchemySwordGrowth.STAGE_FLUID_UNLOCK
				|| (swordStage < AlchemySwordGrowth.STAGE_FULL_UNLOCK && hasAnyIngredient())) {
			resetBrewProgressKeepTemp();
			return;
		}

		boolean full = swordStage >= AlchemySwordGrowth.STAGE_FULL_UNLOCK;
		ItemStack[] ingSnaps = new ItemStack[3];
		if(full) {
			for(int i = 0; i < 3; i++) {
				if(slots[SLOT_ING_1 + i] != null && slots[SLOT_ING_1 + i].stackSize > 0) {
					ingSnaps[i] = slots[SLOT_ING_1 + i].copy();
					ingSnaps[i].stackSize = 1;
				}
			}
		}
		ItemStack catSnap = (full && slots[SLOT_CATALYST] != null) ? slots[SLOT_CATALYST].copy() : null;

		SwordInfusionData infused = SwordInfusionEngine.evaluate(
				swordStage, tanks[0].getTankType(), ingSnaps, catSnap,
				routeId, tempTier, agingTier);

		ItemStack swordOut = swordIn.copy();
		swordOut.stackSize = 1;
		infused.writeToStack(swordOut);

		slots[SLOT_BOTTLE_OUT] = swordOut;
		slots[SLOT_BOTTLE_IN].stackSize--;
		if(slots[SLOT_BOTTLE_IN].stackSize <= 0) {
			slots[SLOT_BOTTLE_IN] = null;
		}

		batchCounter++;
		tanks[0].setFill(Math.max(0, tanks[0].getFill() - FLUID_PER_BOTTLE));

		if(full) {
			for(int i = 0; i < 3; i++) {
				ItemStack st = slots[SLOT_ING_1 + i];
				if(st != null && st.stackSize > 0) {
					st.stackSize--;
					if(st.stackSize <= 0) slots[SLOT_ING_1 + i] = null;
				}
			}
			if(slots[SLOT_CATALYST] != null
					&& BrewRegistry.getVesselType(slots[SLOT_CATALYST]) != BrewRegistry.VESSEL_NONE
					&& !BrewRegistry.isVesselReusable(slots[SLOT_CATALYST])) {
				slots[SLOT_CATALYST].stackSize--;
				if(slots[SLOT_CATALYST].stackSize <= 0) slots[SLOT_CATALYST] = null;
			}
		}

		resetBrewProgressKeepTemp();
		this.activeBrewSignature = computeBrewSignature();
		markDirty();
	}

	private void autoDetectAdjacentInputFluid() {
		ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
		List<int[]> offsets = BlockIndustrialBrewer.getPortOffsets(dir);
		FluidType sideType = tanks[1].getTankType();
		for(int i = 0; i < offsets.size(); i++) {
			int[] p = offsets.get(i);
			ForgeDirection face = ForgeDirection.getOrientation(p[3]);
			int nx = xCoord + p[0] + face.offsetX;
			int ny = yCoord + p[1] + face.offsetY;
			int nz = zCoord + p[2] + face.offsetZ;
			net.minecraft.tileentity.TileEntity te = worldObj.getTileEntity(nx, ny, nz);
			if(te instanceof com.hbm.tileentity.network.TileEntityPipeBaseNT) {
				FluidType ft = ((com.hbm.tileentity.network.TileEntityPipeBaseNT) te).getType();
				if(ft != null && ft != Fluids.NONE && ft != tanks[0].getTankType()
						&& !(tanks[1].getFill() > 0 && ft == sideType)) {
					tanks[0].setTankType(ft);
					return;
				}
			}
		}
	}

	private void insertByproduct(ItemStack add) {
		if(add == null || add.stackSize <= 0) return;
		ItemStack cur = slots[SLOT_BYPRODUCT];
		if(cur == null) {
			slots[SLOT_BYPRODUCT] = add.copy();
		} else if(cur.isItemEqual(add) && ItemStack.areItemStackTagsEqual(cur, add)
				&& cur.stackSize + add.stackSize <= cur.getMaxStackSize()) {
			cur.stackSize += add.stackSize;
		}
	}

	@SideOnly(Side.CLIENT)
	private void updateClientAudio() {
		boolean active = heating || brewing;
		float targetVol = active ? (brewing ? 0.90F : 0.65F) : 0.0F;
		float targetPitch = brewing ? 1.00F : 0.94F;

		if(audioVol < targetVol) {
			audioVol = Math.min(targetVol, audioVol + 0.08F);
		} else if(audioVol > targetVol) {
			audioVol = Math.max(targetVol, audioVol - 0.08F);
		}

		if(audioVol > 0.01F) {
			if(audio == null) {
				audio = createAudioLoop();
				audio.startSound();
			} else if(!audio.isPlaying()) {
				audio = rebootAudio(audio);
			}
			audio.updateVolume(getVolume(audioVol));
			audio.updatePitch(targetPitch);
			audio.keepAlive();
		} else if(audio != null) {
			audio.stopSound();
			audio = null;
		}
	}

	@Override
	public AudioWrapper createAudioLoop() {
		return MainRegistry.proxy.getLoopedSound(
				SOUND_LOOP, xCoord + 0.5F, yCoord + 1.5F, zCoord + 0.5F,
				Math.max(0.01F, getVolume(audioVol)), 14.0F, 1.0F, 20);
	}

	@Override
	public void onChunkUnload() {
		super.onChunkUnload();
		if(audio != null) {
			audio.stopSound();
			audio = null;
		}
		audioVol = 0.0F;
	}

	@Override
	public void invalidate() {
		super.invalidate();
		if(audio != null) {
			audio.stopSound();
			audio = null;
		}
		audioVol = 0.0F;
	}

	@SideOnly(Side.CLIENT)
	private void spawnClientParticles() {
		if(!brewing || worldObj == null) return;
		if(agingTier > 0 && BrewRegistry.getCatalystRadiation(slots[SLOT_CATALYST]) > 0.05F && worldObj.rand.nextInt(5) == 0) {
			worldObj.spawnParticle("magicCrit",
					xCoord + 0.5D + (worldObj.rand.nextDouble() - 0.5D) * 1.4D,
					yCoord + 2.8D + worldObj.rand.nextDouble() * 1.0D,
					zCoord + 0.5D + (worldObj.rand.nextDouble() - 0.5D) * 1.4D,
					0.0D, 0.04D, 0.0D);
		}
	}

	/* ========================== 网络同步 & NBT ========================== */

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeLong(power);
		tanks[0].serialize(buf);
		tanks[1].serialize(buf);
		buf.writeByte(routeId);
		buf.writeByte(tempTier);
		buf.writeByte(agingTier);
		buf.writeDouble(currentTempC);
		buf.writeBoolean(heating);
		buf.writeBoolean(brewing);
		buf.writeInt(progress);
		buf.writeInt(maxProgress);
		ByteBufUtils.writeUTF8String(buf, activeBrewerName != null ? activeBrewerName : "");
		buf.writeInt(batchCounter);
		buf.writeBoolean(lastBrewed != null);
		if(lastBrewed != null) lastBrewed.serialize(buf);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		power = buf.readLong();
		tanks[0].deserialize(buf);
		tanks[1].deserialize(buf);
		routeId = buf.readByte() & 0xFF;
		tempTier = buf.readByte() & 0xFF;
		agingTier = buf.readByte() & 0xFF;
		currentTempC = buf.readDouble();
		heating = buf.readBoolean();
		brewing = buf.readBoolean();
		progress = buf.readInt();
		maxProgress = Math.max(1, buf.readInt());
		activeBrewerName = ByteBufUtils.readUTF8String(buf);
		batchCounter = buf.readInt();
		lastBrewed = buf.readBoolean() ? BrewData.deserialize(buf) : null;
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", power);
		tanks[0].writeToNBT(nbt, "tank0");
		tanks[1].writeToNBT(nbt, "tank1");
		nbt.setByte("routeId", (byte) routeId);
		nbt.setByte("tempTier", (byte) tempTier);
		nbt.setByte("agingTier", (byte) agingTier);
		nbt.setDouble("currentTempC", currentTempC);
		nbt.setBoolean("brewing", brewing);
		nbt.setInteger("progress", progress);
		nbt.setInteger("maxProgress", maxProgress);
		nbt.setString("activeBrewerName", activeBrewerName != null ? activeBrewerName : "");
		nbt.setInteger("batchCounter", batchCounter);
		nbt.setDouble("cycleTempSum", cycleTempSum);
		nbt.setDouble("cycleTempMax", cycleTempMax);
		nbt.setInteger("cycleTempSamples", cycleTempSamples);
		if(lastBrewed != null) nbt.setTag("lastBrewed", lastBrewed.writeToNBT());
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		power = Math.max(0L, Math.min(MAX_POWER, nbt.getLong("power")));
		tanks[0].readFromNBT(nbt, "tank0");
		tanks[1].readFromNBT(nbt, "tank1");
		routeId = Math.max(0, Math.min(3, nbt.getByte("routeId") & 0xFF));
		tempTier = Math.max(0, Math.min(3, nbt.getByte("tempTier") & 0xFF));
		agingTier = Math.max(0, Math.min(3, nbt.getByte("agingTier") & 0xFF));
		currentTempC = nbt.hasKey("currentTempC") ? Math.max(20.0D, Math.min(200.0D, nbt.getDouble("currentTempC"))) : 20.0D;
		brewing = nbt.getBoolean("brewing");
		progress = Math.max(0, nbt.getInteger("progress"));
		maxProgress = Math.max(1, nbt.getInteger("maxProgress"));
		activeBrewerName = nbt.getString("activeBrewerName");
		batchCounter = Math.max(0, nbt.getInteger("batchCounter"));
		cycleTempSum = nbt.getDouble("cycleTempSum");
		cycleTempMax = nbt.hasKey("cycleTempMax") ? nbt.getDouble("cycleTempMax") : currentTempC;
		cycleTempSamples = Math.max(0, nbt.getInteger("cycleTempSamples"));
		lastBrewed = nbt.hasKey("lastBrewed") ? BrewData.readFromNBT(nbt.getCompoundTag("lastBrewed")) : null;
	}

	/* ========================== 电力 / 流体 / 自动化接口 ========================== */

	@Override public long getPower() { return power; }
	@Override public void setPower(long power) { this.power = Math.max(0L, Math.min(MAX_POWER, power)); }
	@Override public long getMaxPower() { return MAX_POWER; }
	@Override public boolean canConnect(ForgeDirection dir) { return true; }

	@Override public FluidTank[] getAllTanks() { return tanks; }
	@Override public FluidTank[] getReceivingTanks() { return new FluidTank[] { tanks[0] }; }
	@Override public FluidTank[] getSendingTanks() { return new FluidTank[] { tanks[1] }; }

	private boolean canClaimFluid(FluidType type) {
		if(type == null || type == Fluids.NONE) return false;
		if(slots[SLOT_FLUID_ID] != null && slots[SLOT_FLUID_ID].getItem() instanceof IItemFluidIdentifier) return false;
		return tanks[0].getFill() == 0;
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		return type != null && type != Fluids.NONE;
	}

	@Override
	public long getDemand(FluidType type, int pressure) {
		if(type == null || type == Fluids.NONE) return 0L;
		if(tanks[0].getTankType() == type) {
			return Math.max(0L, tanks[0].getMaxFill() - tanks[0].getFill());
		}
		if(canClaimFluid(type)) {
			return tanks[0].getMaxFill();
		}
		return 0L;
	}

	@Override
	public long transferFluid(FluidType type, int pressure, long amount) {
		if(amount <= 0L || type == null || type == Fluids.NONE) return amount;
		if(canClaimFluid(type) && tanks[0].getTankType() != type) {
			tanks[0].setTankType(type);
		}
		if(tanks[0].getTankType() == type) {
			int add = (int) Math.min(amount, Math.max(0, tanks[0].getMaxFill() - tanks[0].getFill()));
			if(add > 0) {
				tanks[0].setFill(tanks[0].getFill() + add);
				amount -= add;
			}
		}
		return amount;
	}

	@Override
	public int[] getAccessibleSlotsFromSide(int side) {
		return new int[] { SLOT_BOTTLE_IN, SLOT_ING_1, SLOT_ING_2, SLOT_ING_3, SLOT_BOTTLE_OUT, SLOT_BYPRODUCT };
	}

	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack) {
		if(stack == null || ItemIndustrialBottle.isBlind(stack)) return false;
		if(slot == SLOT_BOTTLE_OUT || slot == SLOT_BYPRODUCT) return false;
		if(slot == SLOT_FLUID_ID) return stack.getItem() instanceof IItemFluidIdentifier;
		if(slot == SLOT_BOTTLE_IN) return isEmptyBottleInput(stack) || isAlchemySwordInput(stack);
		if(slot == SLOT_CATALYST) return !isAlchemySwordInput(stack);
		if(slot >= SLOT_ING_1 && slot <= SLOT_ING_3) {
			if(isEmptyBottleInput(stack) || isAlchemySwordInput(stack)) return false;
			return BrewRegistry.isAllowedIngredient(stack);
		}
		return true;
	}

	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side) {
		return slot == SLOT_BOTTLE_OUT || slot == SLOT_BYPRODUCT;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public AxisAlignedBB getRenderBoundingBox() {
		if(renderBB == null) {
			renderBB = AxisAlignedBB.getBoundingBox(
					xCoord - 2, yCoord, zCoord - 2,
					xCoord + 3, yCoord + 7, zCoord + 3);
		}
		return renderBB;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}
}
