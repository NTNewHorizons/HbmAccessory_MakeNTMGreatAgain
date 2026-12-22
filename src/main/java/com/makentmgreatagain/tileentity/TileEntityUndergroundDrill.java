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
import com.makentmgreatagain.recipes.UndergroundDrillRecipes;
import com.makentmgreatagain.recipes.UndergroundDrillRecipes.DrillRecipe;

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
 * 地下开采钻 TileEntity（电力 + 原位注液双驱动多岩层开采）：
 * <ul>
 *   <li>支持开采 6 类地下岩层（详见 {@link UndergroundDrillRecipes}）：可燃冰矿层、铝土矿、孔雀石、赤铁矿、卤硝岩与石墨页岩；</li>
 *   <li>左侧输入储罐 {@code tanks[2]} 接收对应工作流体（蒸汽 / 碱液 / 硫酸 / 硝酸 / 盐酸 / 热蒸汽），右侧双罐 {@code tanks[0]}、{@code tanks[1]} 自动联动输出；</li>
 *   <li>空罐且未用流体识别器锁定时，钻头命中首个可开采岩层将自动切换对应工作流体与输出罐；通液或经流体识别器锁定后，钻头自动穿透非目标岩层直奔目标层；</li>
 *   <li>单台钻机覆盖水平 {@code ±24} 格（{@code 49×49 ≈ 9} 区块）与垂直落点上下 24 格范围，按环形由近及远抽取已加载区块。</li>
 * </ul>
 */
public class TileEntityUndergroundDrill extends TileEntityMachineBase
		implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IPersistentNBT, IUpgradeInfoProvider, IFluidCopiable, IRORValueProvider {

	protected static int maxPower = 250_000;
	protected static int consumption = 200;
	protected static int delay = 25;

	/** 0=正常运行(绿滴), 1=触底无矿(红叉), 2=缺电或输出罐满(红滴), 3=缺左侧注入流体(黄E) */
	public int indicator = 0;
	private byte lastComparator = 0;
	public long power;
	public FluidTank[] tanks;
	public UpgradeManagerNT upgradeManager = new UpgradeManagerNT();
	/** 是否经流体识别器手动锁定了左侧注入流体；未锁定且左罐为空时，钻头可自动感应首个命中的岩层。 */
	public boolean fluidLocked = false;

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
	private String scanRecipeId = null;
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

	/** 返回当前左侧注入储罐对应的岩层开采配方；若无效则回退默认（可燃冰）。 */
	public DrillRecipe getActiveRecipe() {
		DrillRecipe rec = UndergroundDrillRecipes.matchByInputFluid(tanks[2].getTankType());
		return rec != null ? rec : UndergroundDrillRecipes.getDefaultRecipe();
	}

	/**
	 * 通过流体识别器设定并锁定左侧注入流体；返回命中的岩层配方，若流体不受支持则返回 {@code null}。
	 */
	public DrillRecipe trySetInputFluid(FluidType type) {
		DrillRecipe rec = UndergroundDrillRecipes.matchByInputFluid(type);
		if(rec == null) return null;
		applyRecipeTanks(rec);
		this.fluidLocked = true;
		resetTargetCache();
		this.markDirty();
		return rec;
	}

	/** 解除流体识别器锁定（恢复空罐自动感应地下岩层模式）。 */
	public void unlockFluidMode() {
		this.fluidLocked = false;
		resetTargetCache();
		this.markDirty();
	}

	private void applyRecipeTanks(DrillRecipe rec) {
		if(rec == null) return;
		if(tanks[2].getTankType() != rec.inputFluid) {
			tanks[2].setTankType(rec.inputFluid);
			tanks[2].setFill(0);
		}
		if(tanks[0].getTankType() != rec.outputFluid0) {
			tanks[0].setTankType(rec.outputFluid0);
			tanks[0].setFill(0);
		}
		if(tanks[1].getTankType() != rec.outputFluid1) {
			tanks[1].setTankType(rec.outputFluid1);
			tanks[1].setFill(0);
		}
	}

	private void resetTargetCache() {
		this.hasActiveTarget = false;
		this.targetQueue.clear();
		this.scanAnchorY = Integer.MIN_VALUE;
		this.scanRecipeId = null;
		this.scanRadius = 0;
	}

	private void ensureTankTypes() {
		DrillRecipe rec = UndergroundDrillRecipes.matchByInputFluid(tanks[2].getTankType());
		if(rec == null) {
			rec = UndergroundDrillRecipes.getDefaultRecipe();
		}
		if(rec != null) {
			applyRecipeTanks(rec);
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
		this.fluidLocked = nbt.getBoolean("fluidLocked");
		for(int i = 0; i < this.tanks.length; i++) {
			this.tanks[i].readFromNBT(nbt, "t" + i);
		}
		ensureTankTypes();
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", power);
		nbt.setBoolean("fluidLocked", fluidLocked);
		for(int i = 0; i < this.tanks.length; i++) {
			this.tanks[i].writeToNBT(nbt, "t" + i);
		}
	}

	@Override
	public void writeNBT(NBTTagCompound nbt) {
		boolean empty = power == 0 && !fluidLocked;
		for(FluidTank tank : tanks) {
			if(tank.getFill() > 0) empty = false;
		}
		if(!empty) {
			nbt.setLong("power", power);
			nbt.setBoolean("fluidLocked", fluidLocked);
			for(int i = 0; i < this.tanks.length; i++) {
				this.tanks[i].writeToNBT(nbt, "t" + i);
			}
		}
	}

	@Override
	public void readNBT(NBTTagCompound nbt) {
		this.power = nbt.getLong("power");
		this.fluidLocked = nbt.getBoolean("fluidLocked");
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

			// 仅当右侧输出 1 属于可燃/燃料流体（如可燃冰混合物、合成气）时才允许加力燃烧升级烧气供能
			DrillRecipe activeRec = getActiveRecipe();
			int toBurn = (abLevel > 0 && activeRec != null && activeRec.canAfterburnOutput1())
					? Math.min(tanks[1].getFill(), abLevel * 10)
					: 0;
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
		buf.writeBoolean(this.fluidLocked);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		this.power = buf.readLong();
		this.indicator = buf.readInt();
		for(FluidTank tank : tanks) tank.deserialize(buf);
		this.speed = buf.readFloat();
		this.afterburnActive = buf.readBoolean();
		this.fluidLocked = buf.readBoolean();
	}

	public boolean canPump(DrillRecipe recipe) {
		if(recipe == null) return false;
		boolean hasFluid = this.tanks[2].getTankType() == recipe.inputFluid
				&& this.tanks[2].getFill() >= recipe.inputAmount;
		if(!hasFluid) {
			this.indicator = 3;
		}
		return hasFluid;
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
		DrillRecipe recipe = getActiveRecipe();
		Block b = worldObj.getBlock(xCoord, y, zCoord);

		boolean matchesCur = recipe != null
				&& (recipe.matchesActive(worldObj, xCoord, y, zCoord) || recipe.matchesDrainedBlock(b));

		// 若当前左罐为空且未用流体识别器锁定，命中其他支持岩层时自动切换流体并等待通液（避免误钻穿目标矿层）
		if(!matchesCur) {
			if(this.tanks[2].getFill() == 0 && !this.fluidLocked) {
				DrillRecipe detected = UndergroundDrillRecipes.matchByActiveBlock(worldObj, xCoord, y, zCoord);
				if(detected != null) {
					applyRecipeTanks(detected);
					resetTargetCache();
					this.indicator = 3;
					return true;
				}
			}
			return false;
		}

		if(!this.canPump(recipe)) return true;

		// 1. 快速路径（O(1)）：未枯竭前继续抽采当前矿格
		if(hasActiveTarget
				&& recipe.id.equals(scanRecipeId)
				&& Math.abs(targetX - xCoord) <= EXTRACT_HALF_EXTENT
				&& Math.abs(targetZ - zCoord) <= EXTRACT_HALF_EXTENT
				&& worldObj.blockExists(targetX, targetY, targetZ)
				&& recipe.matchesActive(worldObj, targetX, targetY, targetZ)) {
			onSuck(targetX, targetY, targetZ, recipe);
			if(!recipe.matchesActive(worldObj, targetX, targetY, targetZ)) {
				hasActiveTarget = false;
			}
			return true;
		}
		hasActiveTarget = false;

		// 2. 锚点高度或岩层配方变化时重置环形扫描游标
		if(scanAnchorY != y || !recipe.id.equals(scanRecipeId)) {
			scanAnchorY = y;
			scanRecipeId = recipe.id;
			scanRadius = 0;
			targetQueue.clear();
		}

		// 3. 按由近及远的 9 区块范围（±24 格）提取下一个活跃矿格
		int[] next = pollValidTarget(recipe);
		if(next == null) {
			refillTargetsFromRings(y, recipe);
			next = pollValidTarget(recipe);
		}
		if(next == null && scanRadius > EXTRACT_HALF_EXTENT) {
			scanRadius = 0;
			refillTargetsFromRings(y, recipe);
			next = pollValidTarget(recipe);
		}

		if(next != null) {
			targetX = next[0];
			targetY = next[1];
			targetZ = next[2];
			onSuck(targetX, targetY, targetZ, recipe);
			hasActiveTarget = recipe.matchesActive(worldObj, targetX, targetY, targetZ);
			return true;
		}

		return false;
	}

	private int[] pollValidTarget(DrillRecipe recipe) {
		while(!targetQueue.isEmpty()) {
			int[] pos = targetQueue.pollFirst();
			if(pos == null) continue;
			if(!worldObj.blockExists(pos[0], pos[1], pos[2])) continue;
			if(recipe.matchesActive(worldObj, pos[0], pos[1], pos[2])) {
				return pos;
			}
		}
		return null;
	}

	/** 沿水平方形环 r = 0..24（49×49 ≈ 9 区块）由内向外扫描已加载区块内的目标岩层。 */
	private void refillTargetsFromRings(int anchorY, DrillRecipe recipe) {
		int minY = Math.max(1, anchorY - EXTRACT_VERTICAL_RADIUS);
		int maxY = Math.min(250, anchorY + EXTRACT_VERTICAL_RADIUS);
		int batchCap = 64;

		while(scanRadius <= EXTRACT_HALF_EXTENT && targetQueue.size() < batchCap) {
			int r = scanRadius;
			if(r == 0) {
				scanColumnIntoQueue(xCoord, zCoord, anchorY, minY, maxY, recipe);
			} else {
				for(int dx = -r; dx <= r; dx++) {
					scanColumnIntoQueue(xCoord + dx, zCoord - r, anchorY, minY, maxY, recipe);
					scanColumnIntoQueue(xCoord + dx, zCoord + r, anchorY, minY, maxY, recipe);
				}
				for(int dz = -r + 1; dz <= r - 1; dz++) {
					scanColumnIntoQueue(xCoord - r, zCoord + dz, anchorY, minY, maxY, recipe);
					scanColumnIntoQueue(xCoord + r, zCoord + dz, anchorY, minY, maxY, recipe);
				}
			}
			scanRadius++;
		}
	}

	private void scanColumnIntoQueue(int wx, int wz, int anchorY, int minY, int maxY, DrillRecipe recipe) {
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
						&& recipe.matchesActive(ebs.getBlockByExtId(lx, anchorY & 15, lz), chunk, lx, anchorY, lz)) {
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
				if(recipe.matchesActive(ebs.getBlockByExtId(lx, y & 15, lz), chunk, lx, y, lz)) {
					targetQueue.addLast(new int[] { wx, y, wz });
				}
			}
		}
	}

	public void onSuck(int x, int y, int z, DrillRecipe recipe) {
		this.tanks[2].setFill(Math.max(0, this.tanks[2].getFill() - recipe.inputAmount));

		int out0 = recipe.rollOutput0(worldObj.rand);
		this.tanks[0].setFill(Math.min(this.tanks[0].getMaxFill(), this.tanks[0].getFill() + out0));

		int out1 = recipe.rollOutput1(worldObj.rand);
		this.tanks[1].setFill(Math.min(this.tanks[1].getMaxFill(), this.tanks[1].getFill() + out1));

		if(worldObj.rand.nextDouble() < recipe.drainChance) {
			Block cur = worldObj.getBlock(x, y, z);
			Block drained = recipe.getDrainedBlockFor(worldObj, cur);
			if(drained != null) {
				worldObj.setBlock(x, y, z, drained, 0, 2);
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
		// 主产物（右侧储罐 1 tanks[1]）占比 0~15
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
		return tanks[2];
	}
}
