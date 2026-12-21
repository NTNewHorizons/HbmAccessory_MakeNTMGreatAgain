package com.makentmgreatagain.tileentity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.inventory.UpgradeManagerNT;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.machine.ItemMachineUpgrade;
import com.hbm.items.machine.ItemMachineUpgrade.UpgradeType;
import com.hbm.lib.Library;
import com.hbm.tileentity.IFluidCopiable;
import com.hbm.tileentity.IPersistentNBT;
import com.hbm.tileentity.IUpgradeInfoProvider;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.util.BobMathUtil;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModFluids;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import api.hbm.redstoneoverradio.IRORValueProvider;
import com.makentmgreatagain.util.AddonRedstoneHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 地下开采钻 TileEntity（电力 + 蒸汽双驱动可燃冰矿层热融抽采）：
 * <ul>
 *   <li>左侧输入储罐 {@code tanks[2]}：输入「蒸汽」（{@link Fluids#STEAM}），每次抽采消耗 {@code 500 mB}；</li>
 *   <li>右侧储罐 0 {@code tanks[0]}：输出「水」（{@link Fluids#WATER}，蒸汽冷凝水 + 可燃冰融冰水，每次 {@code 350 mB}）；</li>
 *   <li>右侧储罐 1 {@code tanks[1]}：输出「可燃冰混合物」（{@link ModFluids#METHANE_HYDRATE_MIX}，每次 {@code 500~700 mB}）；</li>
 *   <li>支持开采主世界 {@code ore_gas_hydrate} 与欧罗巴 {@code ore_gas_hydrate_eeloo} 矿囊，采空后转为枯竭矿层并可继续连通抽采邻接矿格。</li>
 * </ul>
 */
public class TileEntityUndergroundDrill extends TileEntityMachineBase
		implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IPersistentNBT, IUpgradeInfoProvider, IFluidCopiable, IRORValueProvider {

	protected static int maxPower = 250_000;
	protected static int consumption = 200;
	protected static int delay = 25;
	protected static int steamRequired = 500;
	protected static int waterPerDeposit = 350;
	protected static int hydratePerDepositMin = 500;
	protected static int hydratePerDepositMax = 700;
	protected static double drainChance = 0.025D;

	/** 0=正常运行(绿滴), 1=触底无矿(红叉), 2=缺电或输出罐满(红滴), 3=缺蒸汽(黄E) */
	public int indicator = 0;
	private byte lastComparator = 0;
	public long power;
	public FluidTank[] tanks;
	public UpgradeManagerNT upgradeManager = new UpgradeManagerNT();

	public int speedLevel;
	public int energyLevel;
	public int overLevel;

	public float rot = 0;
	public float prevRot = 0;
	public float speed = 0;
	public boolean afterburnActive = false;

	/** 单台钻机水平开采半径：±24 格（49×49 ≈ 9 区块），垂直覆盖落点上下 24 格。 */
	protected static final int EXTRACT_HALF_EXTENT = 24;
	protected static final int EXTRACT_VERTICAL_RADIUS = 24;

	protected PortDef[] cachedPorts;
	private boolean hasActiveTarget = false;
	private int targetX, targetY, targetZ;
	private final ArrayDeque<int[]> targetQueue = new ArrayDeque<int[]>();
	private int scanAnchorY = Integer.MIN_VALUE;
	private int scanRadius = 0;
	private AxisAlignedBB bb = null;

	public TileEntityUndergroundDrill() {
		super(8);
		tanks = new FluidTank[3];
		tanks[0] = new FluidTank(Fluids.WATER, 64_000);
		tanks[1] = new FluidTank(hydrateFluid(), 64_000);
		tanks[2] = new FluidTank(Fluids.STEAM, 64_000);
	}

	private static FluidType hydrateFluid() {
		return (ModFluids.METHANE_HYDRATE_MIX != null && ModFluids.METHANE_HYDRATE_MIX.type != null)
				? ModFluids.METHANE_HYDRATE_MIX.type : Fluids.GAS;
	}

	private void ensureTankTypes() {
		if(tanks[0].getTankType() != Fluids.WATER) {
			tanks[0].setTankType(Fluids.WATER);
			tanks[0].setFill(0);
		}
		FluidType hyd = hydrateFluid();
		if(tanks[1].getTankType() != hyd) {
			tanks[1].setTankType(hyd);
			tanks[1].setFill(0);
		}
		if(tanks[2].getTankType() != Fluids.STEAM) {
			tanks[2].setTankType(Fluids.STEAM);
			tanks[2].setFill(0);
		}
	}

	@Override
	public String getName() {
		return "container.underground_drill";
	}

	@Override
	public long getMaxPower() {
		return maxPower;
	}

	public int getPowerReq() {
		return consumption;
	}

	public int getDelay() {
		return delay;
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.power = nbt.getLong("power");
		for(int i = 0; i < this.tanks.length; i++) {
			this.tanks[i].readFromNBT(nbt, "t" + i);
		}
		ensureTankTypes();
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", power);
		for(int i = 0; i < this.tanks.length; i++) {
			this.tanks[i].writeToNBT(nbt, "t" + i);
		}
	}

	@Override
	public void writeNBT(NBTTagCompound nbt) {
		boolean empty = power == 0;
		for(FluidTank tank : tanks) {
			if(tank.getFill() > 0) empty = false;
		}
		if(!empty) {
			nbt.setLong("power", power);
			for(int i = 0; i < this.tanks.length; i++) {
				this.tanks[i].writeToNBT(nbt, "t" + i);
			}
		}
	}

	@Override
	public void readNBT(NBTTagCompound nbt) {
		this.power = nbt.getLong("power");
		for(int i = 0; i < this.tanks.length; i++) {
			this.tanks[i].readFromNBT(nbt, "t" + i);
		}
		ensureTankTypes();
	}

	@Override
	public void updateEntity() {
		if(!worldObj.isRemote) {
			ensureTankTypes();
			this.setupAllPorts(getPorts());
			this.updatePortPIFIFO();

			this.tanks[0].unloadTank(1, 2, slots);
			this.tanks[1].unloadTank(3, 4, slots);

			upgradeManager.checkSlots(this, slots, 5, 6);
			this.speedLevel = upgradeManager.getLevel(UpgradeType.SPEED);
			this.energyLevel = upgradeManager.getLevel(UpgradeType.POWER);
			this.overLevel = upgradeManager.getLevel(UpgradeType.OVERDRIVE) + 1;
			int abLevel = upgradeManager.getLevel(UpgradeType.AFTERBURN);

			int toBurn = Math.min(tanks[1].getFill(), abLevel * 10);
			this.afterburnActive = toBurn > 0;
			if(toBurn > 0) {
				tanks[1].setFill(tanks[1].getFill() - toBurn);
				this.power += toBurn * 5;
				if(this.power > this.getMaxPower()) {
					this.power = this.getMaxPower();
				}
			}

			power = Library.chargeTEFromItems(slots, 0, power, this.getMaxPower());

			if(AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, getPorts())) {
				this.indicator = 2;
				this.afterburnActive = false;
			} else if(this.power >= this.getPowerReqEff()
					&& this.tanks[0].getFill() < this.tanks[0].getMaxFill()
					&& this.tanks[1].getFill() < this.tanks[1].getMaxFill()) {

				if(worldObj.getTotalWorldTime() % getDelayEff() == 0) {
					this.indicator = 0;

					for(int y = yCoord - 1; y >= getDrillDepth(); y--) {
						if(worldObj.getBlock(xCoord, y, zCoord) != com.hbm.blocks.ModBlocks.oil_pipe) {
							if(trySuck(y)) {
								break;
							} else {
								tryDrill(y);
								break;
							}
						}

						if(y == getDrillDepth()) {
							this.indicator = 1;
						}
					}
				}

				if(this.indicator == 0) {
					this.power -= this.getPowerReqEff();
				}
			} else {
				this.indicator = 2;
			}

			byte comp = getComparatorValue();
			if(comp != lastComparator) {
				lastComparator = comp;
				AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, getBlockType(), getPorts());
			}
			this.networkPackNT(25);
		} else {
			this.prevRot = rot;

			if(this.indicator == 0) {
				this.rot += speed;
			}

			if(this.rot >= 360) {
				this.prevRot -= 360;
				this.rot -= 360;
			}

			// 仅在加力燃烧升级实际烧气时由顶部泄压阀冒烟/喷焰（正常工作不冒烟）
			if(this.afterburnActive) {
				spawnExhaustParticles();
			}
		}
	}

	@SideOnly(Side.CLIENT)
	private void spawnExhaustParticles() {
		// 对齐新模型顶部泄压阀 ReceiverValve (-0.25, 4.35, -3.8125)
		double lx = -0.25D;
		double ly = 4.35D;
		double lz = -3.8125D;
		double lvx = 0.0D;
		double lvz = 0.0D;

		double wx, wz, vx, vz;
		switch(this.getBlockMetadata() - BlockDummyable.offset) {
		case 2: // 90°
			wx = lz; wz = -lx;
			vx = lvz; vz = -lvx;
			break;
		case 4: // 180°
			wx = -lx; wz = -lz;
			vx = -lvx; vz = -lvz;
			break;
		case 3: // 270°
			wx = -lz; wz = lx;
			vx = -lvz; vz = lvx;
			break;
		default: // 5 -> 0°
			wx = lx; wz = lz;
			vx = lvx; vz = lvz;
			break;
		}

		double px = xCoord + 0.5D + wx;
		double py = yCoord + ly;
		double pz = zCoord + 0.5D + wz;
		worldObj.spawnParticle("largesmoke", px, py, pz, vx, 0.08D, vz);
		if(worldObj.rand.nextInt(2) == 0) {
			worldObj.spawnParticle("flame", px, py - 0.06D, pz, vx * 0.6D, 0.05D, vz * 0.6D);
		}
	}

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeLong(this.power);
		buf.writeInt(this.indicator);
		for(FluidTank tank : tanks) tank.serialize(buf);
		buf.writeFloat(this.indicator == 0 ? (5F + (2F * this.speedLevel)) + (this.overLevel - 1F) * 10 : 0F);
		buf.writeBoolean(this.afterburnActive);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		this.power = buf.readLong();
		this.indicator = buf.readInt();
		for(FluidTank tank : tanks) tank.deserialize(buf);
		this.speed = buf.readFloat();
		this.afterburnActive = buf.readBoolean();
	}

	public boolean canPump() {
		boolean hasSteam = this.tanks[2].getFill() >= steamRequired;
		if(!hasSteam) {
			this.indicator = 3;
		}
		return hasSteam;
	}

	@Override
	public void setInventorySlotContents(int i, ItemStack stack) {
		super.setInventorySlotContents(i, stack);

		if(stack != null && i >= 5 && i <= 6 && stack.getItem() instanceof ItemMachineUpgrade) {
			worldObj.playSoundEffect(xCoord + 0.5, yCoord + 1.5, zCoord + 0.5, "hbm:item.upgradePlug", 1.0F, 1.0F);
		}
	}

	public int getPowerReqEff() {
		int req = this.getPowerReq();
		return (req + (req / 4 * this.speedLevel) - (req / 4 * this.energyLevel)) * this.overLevel;
	}

	public int getDelayEff() {
		int d = getDelay();
		return Math.max((d - (d / 4 * this.speedLevel) + (d / 10 * this.energyLevel)) / this.overLevel, 1);
	}

	public void tryDrill(int y) {
		Block b = worldObj.getBlock(xCoord, y, zCoord);

		if(b.getExplosionResistance(null) < 1000) {
			onDrill(y);
			worldObj.setBlock(xCoord, y, zCoord, com.hbm.blocks.ModBlocks.oil_pipe);
		} else {
			this.indicator = 1;
		}
	}

	public void onDrill(int y) {
		Block b = worldObj.getBlock(xCoord, y, zCoord);
		ItemStack stack = new ItemStack(b);
		int[] ids = OreDictionary.getOreIDs(stack);
		for(Integer i : ids) {
			String name = OreDictionary.getOreName(i);

			if("oreUranium".equals(name)) {
				for(int j = 2; j < 6; j++) {
					ForgeDirection dir = ForgeDirection.getOrientation(j);
					if(worldObj.getBlock(xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ).isReplaceable(worldObj, xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ)) {
						worldObj.setBlock(xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ, com.hbm.blocks.ModBlocks.gas_radon_dense);
					}
				}
			}

			if("oreAsbestos".equals(name)) {
				for(int j = 2; j < 6; j++) {
					ForgeDirection dir = ForgeDirection.getOrientation(j);
					if(worldObj.getBlock(xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ).isReplaceable(worldObj, xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ)) {
						worldObj.setBlock(xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ, com.hbm.blocks.ModBlocks.gas_asbestos);
					}
				}
			}
		}
	}

	public int getDrillDepth() {
		return 0;
	}

	public boolean trySuck(int y) {
		Block b = worldObj.getBlock(xCoord, y, zCoord);

		if(!canSuckBlock(b)) return false;
		if(!this.canPump()) return true;

		// 1. 快速路径（O(1)）：97.5% 的周期继续抽采当前未枯竭矿格
		if(hasActiveTarget
				&& Math.abs(targetX - xCoord) <= EXTRACT_HALF_EXTENT
				&& Math.abs(targetZ - zCoord) <= EXTRACT_HALF_EXTENT
				&& worldObj.blockExists(targetX, targetY, targetZ)
				&& isActiveDeposit(worldObj.getBlock(targetX, targetY, targetZ))) {
			doSuck(targetX, targetY, targetZ);
			if(!isActiveDeposit(worldObj.getBlock(targetX, targetY, targetZ))) {
				hasActiveTarget = false;
			}
			return true;
		}
		hasActiveTarget = false;

		// 2. 锚点高度变化时重置环形扫描游标
		if(scanAnchorY != y) {
			scanAnchorY = y;
			scanRadius = 0;
			targetQueue.clear();
		}

		// 3. 按由近及远的 9 区块范围（±24 格）提取下一个活跃矿格
		int[] next = pollValidTarget();
		if(next == null) {
			refillTargetsFromRings(y);
			next = pollValidTarget();
		}
		if(next == null && scanRadius > EXTRACT_HALF_EXTENT) {
			scanRadius = 0;
			refillTargetsFromRings(y);
			next = pollValidTarget();
		}

		if(next != null) {
			targetX = next[0];
			targetY = next[1];
			targetZ = next[2];
			doSuck(targetX, targetY, targetZ);
			hasActiveTarget = isActiveDeposit(worldObj.getBlock(targetX, targetY, targetZ));
			return true;
		}

		return false;
	}

	private int[] pollValidTarget() {
		while(!targetQueue.isEmpty()) {
			int[] pos = targetQueue.pollFirst();
			if(pos == null) continue;
			if(!worldObj.blockExists(pos[0], pos[1], pos[2])) continue;
			if(isActiveDeposit(worldObj.getBlock(pos[0], pos[1], pos[2]))) {
				return pos;
			}
		}
		return null;
	}

	/** 沿水平方形环 r = 0..24（49×49 ≈ 9 区块）由内向外扫描已加载区块内的可燃冰矿层。 */
	private void refillTargetsFromRings(int anchorY) {
		int minY = Math.max(1, anchorY - EXTRACT_VERTICAL_RADIUS);
		int maxY = Math.min(250, anchorY + EXTRACT_VERTICAL_RADIUS);
		int batchCap = 64;

		while(scanRadius <= EXTRACT_HALF_EXTENT && targetQueue.size() < batchCap) {
			int r = scanRadius;
			if(r == 0) {
				scanColumnIntoQueue(xCoord, zCoord, anchorY, minY, maxY);
			} else {
				for(int dx = -r; dx <= r; dx++) {
					scanColumnIntoQueue(xCoord + dx, zCoord - r, anchorY, minY, maxY);
					scanColumnIntoQueue(xCoord + dx, zCoord + r, anchorY, minY, maxY);
				}
				for(int dz = -r + 1; dz <= r - 1; dz++) {
					scanColumnIntoQueue(xCoord - r, zCoord + dz, anchorY, minY, maxY);
					scanColumnIntoQueue(xCoord + r, zCoord + dz, anchorY, minY, maxY);
				}
			}
			scanRadius++;
		}
	}

	private void scanColumnIntoQueue(int wx, int wz, int anchorY, int minY, int maxY) {
		int cx = wx >> 4;
		int cz = wz >> 4;
		if(!worldObj.getChunkProvider().chunkExists(cx, cz)) return;
		Chunk chunk = worldObj.getChunkFromChunkCoords(cx, cz);
		if(chunk == null) return;
		ExtendedBlockStorage[] storages = chunk.getBlockStorageArray();
		if(storages == null) return;

		int lx = wx & 15;
		int lz = wz & 15;

		if(anchorY >= minY && anchorY <= maxY) {
			int sec = anchorY >> 4;
			if(sec >= 0 && sec < storages.length) {
				ExtendedBlockStorage ebs = storages[sec];
				if(ebs != null && !ebs.isEmpty()
						&& isActiveDeposit(ebs.getBlockByExtId(lx, anchorY & 15, lz))) {
					targetQueue.addLast(new int[] { wx, anchorY, wz });
				}
			}
		}

		int secMax = Math.min(storages.length - 1, maxY >> 4);
		int secMin = Math.max(0, minY >> 4);
		for(int sec = secMax; sec >= secMin; sec--) {
			ExtendedBlockStorage ebs = storages[sec];
			if(ebs == null || ebs.isEmpty()) continue;
			int yTop = Math.min(maxY, (sec << 4) + 15);
			int yBot = Math.max(minY, sec << 4);
			for(int y = yTop; y >= yBot; y--) {
				if(y == anchorY) continue;
				if(isActiveDeposit(ebs.getBlockByExtId(lx, y & 15, lz))) {
					targetQueue.addLast(new int[] { wx, y, wz });
				}
			}
		}
	}

	private static boolean isActiveDeposit(Block b) {
		return b != null && (b == ModBlocks.ore_gas_hydrate || b == ModBlocks.ore_gas_hydrate_eeloo);
	}

	private static boolean isEmptyDeposit(Block b) {
		return b != null && (b == ModBlocks.ore_gas_hydrate_empty || b == ModBlocks.ore_gas_hydrate_eeloo_empty);
	}

	public boolean canSuckBlock(Block b) {
		return isActiveDeposit(b) || isEmptyDeposit(b);
	}

	public void doSuck(int x, int y, int z) {
		if(isActiveDeposit(worldObj.getBlock(x, y, z))) {
			onSuck(x, y, z);
		}
	}

	public void onSuck(int x, int y, int z) {
		// 消耗左侧蒸汽（热融可燃冰矿层），右侧产出水（冷凝水 + 融冰水）与可燃冰混合物
		this.tanks[2].setFill(Math.max(0, this.tanks[2].getFill() - steamRequired));

		this.tanks[0].setFill(this.tanks[0].getFill() + waterPerDeposit);
		if(this.tanks[0].getFill() > this.tanks[0].getMaxFill()) this.tanks[0].setFill(tanks[0].getMaxFill());

		int hydrateOut = hydratePerDepositMin + worldObj.rand.nextInt(hydratePerDepositMax - hydratePerDepositMin + 1);
		this.tanks[1].setFill(this.tanks[1].getFill() + hydrateOut);
		if(this.tanks[1].getFill() > this.tanks[1].getMaxFill()) this.tanks[1].setFill(tanks[1].getMaxFill());

		if(worldObj.rand.nextDouble() < drainChance) {
			Block cur = worldObj.getBlock(x, y, z);
			Block drained = (cur == ModBlocks.ore_gas_hydrate_eeloo && ModBlocks.ore_gas_hydrate_eeloo_empty != null)
					? ModBlocks.ore_gas_hydrate_eeloo_empty
					: ModBlocks.ore_gas_hydrate_empty;
			if(drained != null) {
				worldObj.setBlock(x, y, z, drained);
			}
		}
	}

	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
			ForgeDirection rot = dir.getRotation(ForgeDirection.DOWN);

			cachedPorts = new PortDef[] {
				PortDef.make(xCoord + rot.offsetX * 1 + dir.offsetX * 1, yCoord, zCoord + rot.offsetZ * 1 + dir.offsetZ * 1, dir),
				PortDef.make(xCoord + rot.offsetX * 1 - dir.offsetX * 1, yCoord, zCoord + rot.offsetZ * 1 - dir.offsetZ * 1, dir.getOpposite()),
				PortDef.make(xCoord + rot.offsetX * 3 + dir.offsetX * 1, yCoord, zCoord + rot.offsetZ * 3 + dir.offsetZ * 1, dir),
				PortDef.make(xCoord + rot.offsetX * 3 - dir.offsetX * 1, yCoord, zCoord + rot.offsetZ * 3 - dir.offsetZ * 1, dir.getOpposite()),
				PortDef.make(xCoord + rot.offsetX * 4, yCoord, zCoord + rot.offsetZ * 4, rot),
			};
		}
		return cachedPorts;
	}

	@Override
	public void setPower(long i) {
		this.power = i;
	}

	@Override
	public long getPower() {
		return this.power;
	}

	@Override
	public AxisAlignedBB getRenderBoundingBox() {
		if(bb == null) {
			bb = AxisAlignedBB.getBoundingBox(
					xCoord - 6,
					yCoord,
					zCoord - 6,
					xCoord + 7,
					yCoord + 7,
					zCoord + 7);
		}
		return bb;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}

	@Override
	public FluidTank[] getSendingTanks() {
		return new FluidTank[] { tanks[0], tanks[1] };
	}

	@Override
	public FluidTank[] getReceivingTanks() {
		return new FluidTank[] { tanks[2] };
	}

	@Override
	public FluidTank[] getAllTanks() {
		return tanks;
	}

	@Override
	public boolean canProvideInfo(UpgradeType type, int level, boolean extendedInfo) {
		return type == UpgradeType.SPEED || type == UpgradeType.POWER || type == UpgradeType.OVERDRIVE || type == UpgradeType.AFTERBURN;
	}

	@Override
	public void provideInfo(UpgradeType type, int level, List<String> info, boolean extendedInfo) {
		info.add(IUpgradeInfoProvider.getStandardLabel(ModBlocks.underground_drill));
		if(type == UpgradeType.SPEED) {
			info.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey(this.KEY_DELAY, "-" + (level * 25) + "%"));
			info.add(EnumChatFormatting.RED + I18nUtil.resolveKey(this.KEY_CONSUMPTION, "+" + (level * 25) + "%"));
		}
		if(type == UpgradeType.POWER) {
			info.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey(this.KEY_CONSUMPTION, "-" + (level * 25) + "%"));
			info.add(EnumChatFormatting.RED + I18nUtil.resolveKey(this.KEY_DELAY, "+" + (level * 10) + "%"));
		}
		if(type == UpgradeType.AFTERBURN) {
			info.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey(this.KEY_BURN, level * 10, level * 50));
		}
		if(type == UpgradeType.OVERDRIVE) {
			info.add((BobMathUtil.getBlink() ? EnumChatFormatting.RED : EnumChatFormatting.DARK_GRAY) + "YES");
		}
	}

	@Override
	public HashMap<UpgradeType, Integer> getValidUpgrades() {
		HashMap<UpgradeType, Integer> upgrades = new HashMap<UpgradeType, Integer>();
		upgrades.put(UpgradeType.SPEED, 3);
		upgrades.put(UpgradeType.POWER, 3);
		upgrades.put(UpgradeType.AFTERBURN, 3);
		upgrades.put(UpgradeType.OVERDRIVE, 3);
		return upgrades;
	}

	public byte getComparatorValue() {
		// 主产物（可燃冰混合物 tanks[1]）占比 0~15
		return AddonRedstoneHelper.calcComparator(tanks[1].getFill(), tanks[1].getMaxFill());
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
				PREFIX_VALUE + "active",
				PREFIX_VALUE + "indicator",
				PREFIX_VALUE + "power",
				PREFIX_VALUE + "hydrate",
				PREFIX_VALUE + "water",
				PREFIX_VALUE + "steam",
				PREFIX_VALUE + "redstone"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "active").equals(name))    return "" + (this.indicator == 0 ? 1 : 0);
		if((PREFIX_VALUE + "indicator").equals(name)) return "" + this.indicator;
		if((PREFIX_VALUE + "power").equals(name))     return "" + this.power;
		if((PREFIX_VALUE + "hydrate").equals(name))   return "" + this.tanks[1].getFill();
		if((PREFIX_VALUE + "water").equals(name))     return "" + this.tanks[0].getFill();
		if((PREFIX_VALUE + "steam").equals(name))     return "" + this.tanks[2].getFill();
		if((PREFIX_VALUE + "redstone").equals(name))  return "" + (AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, getPorts()) ? 1 : 0);
		return null;
	}

	@Override
	public FluidTank getTankToPaste() {
		return null;
	}
}
