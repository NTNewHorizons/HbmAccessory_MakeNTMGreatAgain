package com.makentmgreatagain.tileentity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ModBlocks;
import com.hbm.inventory.UpgradeManagerNT;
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
import com.hbm.util.Tuple.Triplet;
import com.hbm.util.i18n.I18nUtil;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 地下开采钻 TileEntity（完整独立复刻 HBM 原版 TileEntityOilDrillBase + TileEntityMachinePumpjack）。
 * 后续修改开采目标、流体产出、井管类型等只需直接改本类即可，不影响 HBM 原版磕头机。
 */
public class TileEntityUndergroundDrill extends TileEntityMachineBase
		implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IPersistentNBT, IUpgradeInfoProvider, IFluidCopiable {

	protected static int maxPower = 250_000;
	protected static int consumption = 200;
	protected static int delay = 25;
	protected static int oilPerDeposit = 750;
	protected static int gasPerDepositMin = 50;
	protected static int gasPerDepositMax = 250;
	protected static double drainChance = 0.025D;

	public int indicator = 0;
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

	protected PortDef[] cachedPorts;
	protected HashSet<Triplet<Integer, Integer, Integer>> trace = new HashSet<Triplet<Integer, Integer, Integer>>();
	private AxisAlignedBB bb = null;

	public TileEntityUndergroundDrill() {
		super(8);
		tanks = new FluidTank[2];
		tanks[0] = new FluidTank(Fluids.OIL, 64_000);
		tanks[1] = new FluidTank(Fluids.GAS, 64_000);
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
	}

	@Override
	public void updateEntity() {
		if(!worldObj.isRemote) {
			this.setupAllPorts(getPorts());
			this.updatePortPIFIFO();

			this.tanks[0].unloadTank(1, 2, slots);
			this.tanks[1].unloadTank(3, 4, slots);

			upgradeManager.checkSlots(this, slots, 5, 7);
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

			if(this.power >= this.getPowerReqEff()
					&& this.tanks[0].getFill() < this.tanks[0].getMaxFill()
					&& this.tanks[1].getFill() < this.tanks[1].getMaxFill()) {

				this.power -= this.getPowerReqEff();

				if(worldObj.getTotalWorldTime() % getDelayEff() == 0) {
					this.indicator = 0;

					for(int y = yCoord - 1; y >= getDrillDepth(); y--) {
						if(worldObj.getBlock(xCoord, y, zCoord) != ModBlocks.oil_pipe) {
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
			} else {
				this.indicator = 2;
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

			// 仅在加力燃烧升级实际烧气时由后置排气管冒烟/喷焰（正常工作不冒烟）
			if(this.afterburnActive) {
				spawnExhaustParticles();
			}
		}
	}

	@SideOnly(Side.CLIENT)
	private void spawnExhaustParticles() {
		double lx = -1.04D;
		double ly = 3.82D;
		double lz = -5.34D;
		double lvx = 0.0D;
		double lvz = -0.045D;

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
		return true;
	}

	@Override
	public void setInventorySlotContents(int i, ItemStack stack) {
		super.setInventorySlotContents(i, stack);

		if(stack != null && i >= 5 && i <= 7 && stack.getItem() instanceof ItemMachineUpgrade) {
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
			worldObj.setBlock(xCoord, y, zCoord, ModBlocks.oil_pipe);
		} else {
			this.indicator = 2;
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
						worldObj.setBlock(xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ, ModBlocks.gas_radon_dense);
					}
				}
			}

			if("oreAsbestos".equals(name)) {
				for(int j = 2; j < 6; j++) {
					ForgeDirection dir = ForgeDirection.getOrientation(j);
					if(worldObj.getBlock(xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ).isReplaceable(worldObj, xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ)) {
						worldObj.setBlock(xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ, ModBlocks.gas_asbestos);
					}
				}
			}
		}
	}

	public int getDrillDepth() {
		return 5;
	}

	public boolean trySuck(int y) {
		Block b = worldObj.getBlock(xCoord, y, zCoord);

		if(!canSuckBlock(b)) return false;
		if(!this.canPump()) return true;

		trace.clear();
		return suckRec(xCoord, y, zCoord, 0);
	}

	public boolean canSuckBlock(Block b) {
		return b == ModBlocks.ore_oil || b == ModBlocks.ore_oil_empty;
	}

	public boolean suckRec(int x, int y, int z, int layer) {
		Triplet<Integer, Integer, Integer> pos = new Triplet<Integer, Integer, Integer>(x, y, z);

		if(trace.contains(pos)) return false;
		trace.add(pos);

		if(layer > 64) return false;

		Block b = worldObj.getBlock(x, y, z);

		if(b == ModBlocks.ore_oil || b == ModBlocks.ore_bedrock_oil) {
			doSuck(x, y, z);
			return true;
		}

		if(b == ModBlocks.ore_oil_empty) {
			ForgeDirection[] dirs = BobMathUtil.getShuffledDirs();
			for(ForgeDirection dir : dirs) {
				if(suckRec(x + dir.offsetX, y + dir.offsetY, z + dir.offsetZ, layer + 1)) {
					return true;
				}
			}
		}

		return false;
	}

	public void doSuck(int x, int y, int z) {
		if(worldObj.getBlock(x, y, z) == ModBlocks.ore_oil) {
			onSuck(x, y, z);
		}
	}

	public void onSuck(int x, int y, int z) {
		this.tanks[0].setFill(this.tanks[0].getFill() + oilPerDeposit);
		if(this.tanks[0].getFill() > this.tanks[0].getMaxFill()) this.tanks[0].setFill(tanks[0].getMaxFill());

		this.tanks[1].setFill(this.tanks[1].getFill() + (gasPerDepositMin + worldObj.rand.nextInt(gasPerDepositMax - gasPerDepositMin + 1)));
		if(this.tanks[1].getFill() > this.tanks[1].getMaxFill()) this.tanks[1].setFill(tanks[1].getMaxFill());

		if(worldObj.rand.nextDouble() < drainChance) {
			worldObj.setBlock(x, y, z, ModBlocks.ore_oil_empty);
		}
	}

	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
			ForgeDirection rot = dir.getRotation(ForgeDirection.DOWN);

			cachedPorts = new PortDef[] {
				PortDef.make(xCoord + rot.offsetX * 2 + dir.offsetX * 1, yCoord, zCoord + rot.offsetZ * 2 + dir.offsetZ * 1, dir),
				PortDef.make(xCoord + rot.offsetX * 2 - dir.offsetX * 1, yCoord, zCoord + rot.offsetZ * 2 - dir.offsetZ * 1, dir.getOpposite()),
				PortDef.make(xCoord + rot.offsetX * 4 + dir.offsetX * 1, yCoord, zCoord + rot.offsetZ * 4 + dir.offsetZ * 1, dir),
				PortDef.make(xCoord + rot.offsetX * 4 - dir.offsetX * 1, yCoord, zCoord + rot.offsetZ * 4 - dir.offsetZ * 1, dir.getOpposite()),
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
					xCoord - 7,
					yCoord,
					zCoord - 7,
					xCoord + 8,
					yCoord + 6,
					zCoord + 8);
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
		return tanks;
	}

	@Override
	public FluidTank[] getReceivingTanks() {
		return new FluidTank[0];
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
		info.add(IUpgradeInfoProvider.getStandardLabel(com.makentmgreatagain.init.ModBlocks.underground_drill));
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

	@Override
	public FluidTank getTankToPaste() {
		return null;
	}
}
