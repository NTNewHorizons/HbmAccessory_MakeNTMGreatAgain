package com.makentmgreatagain.tileentity;

import api.hbm.redstoneoverradio.IRORValueProvider;
import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.handler.threading.PacketThreading;
import com.hbm.inventory.UpgradeManagerNT;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.machine.ItemMachineUpgrade.UpgradeType;
import com.hbm.lib.Library;
import com.hbm.lib.ModDamageSource;
import com.hbm.main.MainRegistry;
import com.hbm.main.NTMSounds;
import com.hbm.packet.toclient.AuxParticlePacketNT;
import com.hbm.tileentity.IFluidCopiable;
import com.hbm.tileentity.IUpgradeInfoProvider;
import com.hbm.tileentity.TileEntityMachineBase;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.recipes.AcidOreWasherRecipes;
import com.makentmgreatagain.recipes.AcidOreWasherRecipes.WasherOutput;
import com.makentmgreatagain.recipes.AcidOreWasherRecipes.WasherRecipe;

import api.hbm.energymk2.IEnergyReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardTransceiverMK2;
import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 工业酸洗洗矿机 TileEntity：
 * <ul>
 *   <li>完整支持可扩展的 {@link AcidOreWasherRecipes} 配方与任意酸洗流体；</li>
 *   <li>实时同步当前矿岩物品（{@link #syncInputStack}）与输入储罐流体至客户端，驱动抓斗实时矿块渲染、动态酸液着色与粉碎飞溅粒子；</li>
 *   <li>支持速度（Lv.1~3，提速 25%/级）与效能（Lv.1~3，产出概率 +10%/级）升级，6 个独立输出槽防丢物校验。</li>
 * </ul>
 */
public class TileEntityAcidOreWasher extends TileEntityMachineBase
		implements IEnergyReceiverMK2, IFluidStandardTransceiverMK2, IUpgradeInfoProvider, IFluidCopiable, IRORValueProvider {

	private int lastComparator = -1;
	private boolean rsPowered = false;

	public long power;
	public static final long maxPower = 200_000L;
	public long consumption = 400L;

	public float progress;
	public boolean processing;

	/** 客户端动画状态（与 GUI 进度 progress 0.0→1.0 严格 1:1 同步，无论配方耗时或速度升级均完全一致） */
	public WasherAnimation animation = WasherAnimation.LOWERING;
	public float slider;
	public float prevSlider;
	public float bucket;
	public float prevBucket;
	public float blades;
	public float prevBlades;
	public float fan;
	public float prevFan;
	public float prevClientProgress;
	public int delay;

	/** 客户端实时渲染用的当前矿石物品（由服务端同步，任意已注册配方矿石皆可实时渲染）。 */
	public ItemStack syncInputStack;

	public FluidTank[] tanks;
	public UpgradeManagerNT upgradeManager = new UpgradeManagerNT();
	protected PortDef[] cachedPorts;

	public enum WasherAnimation {
		LOWERING, LIFTING, MOVE_SHREDDER, DUMPING, MOVE_BUCKET
	}

	public TileEntityAcidOreWasher() {
		super(11);
		FluidType defaultIn = AcidOreWasherRecipes.getDefaultInputFluid();
		FluidType defaultOut = AcidOreWasherRecipes.getDefaultOutputFluid(defaultIn);
		this.tanks = new FluidTank[2];
		this.tanks[0] = new FluidTank(defaultIn != null ? defaultIn : Fluids.WATER, 16_000);
		this.tanks[1] = new FluidTank(defaultOut != null ? defaultOut : Fluids.NONE, 16_000);
	}

	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);
			ForgeDirection rot = dir.getRotation(ForgeDirection.UP);

			cachedPorts = new PortDef[] {
				PortDef.make(xCoord + dir.offsetX * 3, yCoord, zCoord + dir.offsetZ * 3, dir),
				PortDef.make(xCoord - dir.offsetX * 3, yCoord, zCoord - dir.offsetZ * 3, dir.getOpposite()),
				PortDef.make(xCoord + rot.offsetX, yCoord, zCoord + rot.offsetZ, rot),
				PortDef.make(xCoord - rot.offsetX, yCoord, zCoord - rot.offsetZ, rot.getOpposite()),
				PortDef.make(xCoord + dir.offsetX * 2 + rot.offsetX, yCoord, zCoord + dir.offsetZ * 2 + rot.offsetZ, rot),
				PortDef.make(xCoord + dir.offsetX * 2 - rot.offsetX, yCoord, zCoord + dir.offsetZ * 2 - rot.offsetZ, rot.getOpposite()),
				PortDef.make(xCoord - dir.offsetX * 2 + rot.offsetX, yCoord, zCoord - dir.offsetZ * 2 + rot.offsetZ, rot),
				PortDef.make(xCoord - dir.offsetX * 2 - rot.offsetX, yCoord, zCoord - dir.offsetZ * 2 - rot.offsetZ, rot.getOpposite())
			};
		}
		return cachedPorts;
	}

	@Override
	public String getName() {
		return "container.acid_ore_washer";
	}

	@Override
	@SuppressWarnings("unchecked")
	public void updateEntity() {
		ForgeDirection dir = ForgeDirection.getOrientation(this.getBlockMetadata() - BlockDummyable.offset);

		if(!worldObj.isRemote) {
			PortDef[] ports = getPorts();
			this.setupAllPorts(ports);
			this.updatePortPIFIFO();
			this.rsPowered = AddonRedstoneHelper.isPowered(worldObj, xCoord, yCoord, zCoord, ports);
			this.power = Library.chargeTEFromItems(slots, 0, power, maxPower);

			// 流体 ID 卡动态切换输入酸液，自动联动输出气体/废液槽类型（后续扩展任意流体开箱即用）
			tanks[0].setType(1, slots);
			WasherRecipe active = AcidOreWasherRecipes.match(slots[2], tanks[0].getTankType());
			FluidType targetOutFluid = (active != null && active.fluidOutput != null)
					? active.fluidOutput.type
					: AcidOreWasherRecipes.getDefaultOutputFluid(tanks[0].getTankType());
			if(targetOutFluid != null && targetOutFluid != Fluids.NONE && tanks[1].getFill() == 0) {
				tanks[1].setTankType(targetOutFluid);
			} else if(active != null && active.fluidOutput != null && tanks[1].getTankType() == Fluids.NONE) {
				tanks[1].setTankType(active.fluidOutput.type);
			}

			upgradeManager.checkSlots(this, slots, 9, 10);
			int speed = upgradeManager.getLevel(UpgradeType.SPEED);
			int effect = upgradeManager.getLevel(UpgradeType.EFFECT);

			long basePower = (active != null) ? active.powerPerTick : 400L;
			this.consumption = basePower + (basePower * speed) / 2L + (basePower * effect);

			this.processing = false;

			if(canProcess(active) && !this.rsPowered) {
				this.power -= this.consumption;
				float stepTicks = Math.max(20.0F, active.duration * (1.0F - speed * 0.25F));
				this.progress += 1.0F / stepTicks;
				this.processing = true;
				boolean dirty = false;

				while(this.progress >= 1.0F && canProcess(active)) {
					this.progress -= 1.0F;
					completeCycle(active, effect);
					dirty = true;
					active = AcidOreWasherRecipes.match(slots[2], tanks[0].getTankType());
				}

				if(dirty) this.markDirty();

				// 运行中掉进双刀粉碎槽的实体伤害与效果（对齐原版洗矿机工业安全风格）
				List<Entity> entities = worldObj.getEntitiesWithinAABB(Entity.class,
						AxisAlignedBB.getBoundingBox(xCoord - 0.5, yCoord + 1, zCoord - 0.5, xCoord + 1.5, yCoord + 3, zCoord + 1.5)
								.offset(dir.offsetX, 0, dir.offsetZ));
				for(Entity e : entities) {
					e.attackEntityFrom(ModDamageSource.turbofan, 1000F);
					if(!e.isEntityAlive() && e instanceof EntityLivingBase) {
						NBTTagCompound vdat = new NBTTagCompound();
						vdat.setString("type", "giblets");
						vdat.setInteger("ent", e.getEntityId());
						vdat.setInteger("cDiv", 5);
						PacketThreading.createAllAroundThreadedPacket(
								new AuxParticlePacketNT(vdat, e.posX, e.posY + e.height * 0.5, e.posZ),
								new TargetPoint(e.dimension, e.posX, e.posY + e.height * 0.5, e.posZ, 150));
						worldObj.playSoundEffect(e.posX, e.posY, e.posZ, NTMSounds.VANILLA_GIB, 2.0F, 0.95F + worldObj.rand.nextFloat() * 0.2F);
					}
				}
			} else if(!this.rsPowered) {
				this.progress = 0.0F;
			}

			int cmp = getComparatorValue();
			if(cmp != this.lastComparator) {
				this.lastComparator = cmp;
				AddonRedstoneHelper.notifyPorts(worldObj, xCoord, yCoord, zCoord, this.getBlockType(), ports);
			}

			this.networkPackNT(150);
		} else {
			this.prevSlider = this.slider;
			this.prevBucket = this.bucket;
			this.prevBlades = this.blades;
			this.prevFan = this.fan;

			if(this.processing) {
				float p = Math.max(0.0F, Math.min(1.0F, this.progress));
				float dp = p - this.prevClientProgress;
				if(dp < 0.0F) dp += 1.0F;
				float speedMult = Math.max(1.0F, Math.min(3.5F, dp * 120.0F));
				this.prevClientProgress = p;

				this.blades += 15F * speedMult;
				this.fan += 35F * speedMult;

				if(blades >= 360F) {
					blades -= 360F;
					prevBlades -= 360F;
				}
				if(fan >= 360F) {
					fan -= 360F;
					prevFan -= 360F;
				}

				// 按 GUI 进度 p ∈ [0, 1] 1:1 驱动五段式动作（头尾均为 slider=0, bucket=0，循环无缝衔接）：
				// [0.00, 0.22) 下探酸洗并短暂停留浸泡
				// [0.22, 0.42) 抓起矿岩提升出液面
				// [0.42, 0.62) 门架沿导轨滑移至双刀粉碎槽上方
				// [0.62, 0.82) 倾倒粉碎并持续喷出对应矿岩碎屑粒子
				// [0.82, 1.00] 门架空载平滑回位，恰好在 GUI 满格完成本轮产出
				if(p < 0.22F) {
					this.animation = WasherAnimation.LOWERING;
					this.slider = 0.0F;
					this.bucket = (p < 0.16F) ? smoothstep(p / 0.16F) : 1.0F;
				} else if(p < 0.42F) {
					this.animation = WasherAnimation.LIFTING;
					this.slider = 0.0F;
					this.bucket = (p < 0.38F) ? (1.0F - smoothstep((p - 0.22F) / 0.16F)) : 0.0F;
				} else if(p < 0.62F) {
					this.animation = WasherAnimation.MOVE_SHREDDER;
					this.bucket = 0.0F;
					this.slider = smoothstep((p - 0.42F) / 0.20F);
				} else if(p < 0.82F) {
					this.animation = WasherAnimation.DUMPING;
					this.bucket = 0.0F;
					this.slider = 1.0F;
				} else {
					this.animation = WasherAnimation.MOVE_BUCKET;
					this.bucket = 0.0F;
					this.slider = (p < 0.98F) ? (1.0F - smoothstep((p - 0.82F) / 0.16F)) : 0.0F;
				}

				// 倾倒粉碎阶段（p ∈ [0.64, 0.80)）按当前矿岩方块喷出对应材质碎屑粒子
				if(p >= 0.64F && p < 0.80F
						&& MainRegistry.proxy.me() != null
						&& MainRegistry.proxy.me().getDistance(xCoord + 0.5, yCoord + 4, zCoord + 0.5) <= 50) {
					Block dustBlock = Blocks.stone;
					int dustMeta = 0;
					if(this.syncInputStack != null && this.syncInputStack.getItem() != null) {
						Block b = Block.getBlockFromItem(this.syncInputStack.getItem());
						if(b != null && b != Blocks.air) {
							dustBlock = b;
							dustMeta = this.syncInputStack.getItemDamage();
						}
					}
					NBTTagCompound data = new NBTTagCompound();
					data.setString("type", "vanillaExt");
					data.setString("mode", "blockdust");
					data.setInteger("block", Block.getIdFromBlock(dustBlock));
					data.setInteger("meta", dustMeta);
					data.setDouble("posX", xCoord + 0.5 + dir.offsetX + worldObj.rand.nextGaussian() * 0.25);
					data.setDouble("posY", yCoord + 4.05);
					data.setDouble("posZ", zCoord + 0.5 + dir.offsetZ + worldObj.rand.nextGaussian() * 0.25);
					data.setDouble("mY", -0.22D);
					MainRegistry.proxy.effectNT(data);
				}

				// 酸洗浸泡阶段（p ∈ [0.06, 0.34)）在酸洗釜上方偶发冒出气泡/酸雾粒子
				if(p >= 0.06F && p < 0.34F
						&& worldObj.rand.nextInt(4) == 0
						&& MainRegistry.proxy.me() != null
						&& MainRegistry.proxy.me().getDistance(xCoord + 0.5, yCoord + 3, zCoord + 0.5) <= 40) {
					double px = xCoord + 0.5 - dir.offsetX * 2.0 + (worldObj.rand.nextDouble() - 0.5) * 1.1;
					double py = yCoord + 2.75;
					double pz = zCoord + 0.5 - dir.offsetZ * 2.0 + (worldObj.rand.nextDouble() - 0.5) * 1.1;
					worldObj.spawnParticle("smoke", px, py, pz, 0.0D, 0.04D, 0.0D);
				}
			} else {
				// 停机时平稳回位，避免抓斗或门架悬停在半空中
				this.prevClientProgress = 0.0F;
				if(this.bucket > 0.0F) this.bucket = Math.max(0.0F, this.bucket - 0.06F);
				if(this.slider > 0.0F) this.slider = Math.max(0.0F, this.slider - 0.05F);
				this.animation = WasherAnimation.LOWERING;
			}
		}
	}

	private static float smoothstep(float t) {
		if(t <= 0.0F) return 0.0F;
		if(t >= 1.0F) return 1.0F;
		return t * t * (3.0F - 2.0F * t);
	}

	public boolean canProcess(WasherRecipe recipe) {
		if(recipe == null) return false;
		if(this.power < this.consumption) return false;
		if(this.tanks[0].getFill() < recipe.fluidInput.fill) return false;

		if(recipe.fluidOutput != null && recipe.fluidOutput.type != Fluids.NONE && recipe.fluidOutput.fill > 0) {
			if(this.tanks[1].getTankType() != recipe.fluidOutput.type && this.tanks[1].getFill() > 0) return false;
			if(this.tanks[1].getFill() + recipe.fluidOutput.fill > this.tanks[1].getMaxFill()) return false;
		}

		return canFitMaxOutputs(recipe);
	}

	/** 模拟放满本轮最坏情况的全部最大产出，确保输出槽满时暂停而不是吞掉物品。 */
	private boolean canFitMaxOutputs(WasherRecipe recipe) {
		ItemStack[] sim = new ItemStack[6];
		for(int i = 0; i < 6; i++) {
			sim[i] = (slots[3 + i] != null) ? slots[3 + i].copy() : null;
		}
		for(int o = 0; o < recipe.outputs.size(); o++) {
			WasherOutput out = recipe.outputs.get(o);
			ItemStack need = out.stack.copy();
			need.stackSize = out.maxCount;
			if(!insertSimulated(sim, need)) return false;
		}
		return true;
	}

	private static boolean insertSimulated(ItemStack[] inv, ItemStack stack) {
		int rem = stack.stackSize;
		int max = stack.getMaxStackSize();
		for(int i = 0; i < inv.length && rem > 0; i++) {
			if(inv[i] != null && inv[i].getItem() == stack.getItem()
					&& inv[i].getItemDamage() == stack.getItemDamage()
					&& ItemStack.areItemStackTagsEqual(inv[i], stack)
					&& inv[i].stackSize < max) {
				int add = Math.min(rem, max - inv[i].stackSize);
				inv[i].stackSize += add;
				rem -= add;
			}
		}
		for(int i = 0; i < inv.length && rem > 0; i++) {
			if(inv[i] == null) {
				int add = Math.min(rem, max);
				inv[i] = stack.copy();
				inv[i].stackSize = add;
				rem -= add;
			}
		}
		return rem <= 0;
	}

	private void completeCycle(WasherRecipe recipe, int effectLevel) {
		// 1. 扣除固体与洗涤流体
		this.decrStackSize(2, Math.max(1, recipe.solidInput.stacksize));
		this.tanks[0].setFill(this.tanks[0].getFill() - recipe.fluidInput.fill);

		// 2. 写入副产流体（如氯气）
		if(recipe.fluidOutput != null && recipe.fluidOutput.type != Fluids.NONE && recipe.fluidOutput.fill > 0) {
			if(this.tanks[1].getTankType() != recipe.fluidOutput.type) {
				this.tanks[1].setTankType(recipe.fluidOutput.type);
			}
			this.tanks[1].setFill(Math.min(this.tanks[1].getMaxFill(), this.tanks[1].getFill() + recipe.fluidOutput.fill));
		}

		// 3. 逐项掷概率并落位 6 个独立输出槽（效能升级每级 +10% 概率倍率）
		float chanceMult = 1.0F + effectLevel * 0.10F;
		List<ItemStack> rolled = new ArrayList<ItemStack>(recipe.outputs.size());
		for(int i = 0; i < recipe.outputs.size(); i++) {
			ItemStack drop = recipe.outputs.get(i).roll(this.worldObj.rand, chanceMult);
			if(drop != null && drop.stackSize > 0) {
				rolled.add(drop);
			}
		}
		for(int i = 0; i < rolled.size(); i++) {
			insertOutputSlot(rolled.get(i));
		}
	}

	private void insertOutputSlot(ItemStack stack) {
		int rem = stack.stackSize;
		int max = stack.getMaxStackSize();
		for(int i = 3; i <= 8 && rem > 0; i++) {
			if(slots[i] != null && slots[i].getItem() == stack.getItem()
					&& slots[i].getItemDamage() == stack.getItemDamage()
					&& ItemStack.areItemStackTagsEqual(slots[i], stack)
					&& slots[i].stackSize < max) {
				int add = Math.min(rem, max - slots[i].stackSize);
				slots[i].stackSize += add;
				rem -= add;
			}
		}
		for(int i = 3; i <= 8 && rem > 0; i++) {
			if(slots[i] == null) {
				int add = Math.min(rem, max);
				slots[i] = stack.copy();
				slots[i].stackSize = add;
				rem -= add;
			}
		}
	}

	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack) {
		return slot == 2 && AcidOreWasherRecipes.isValidSolidInput(stack);
	}

	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side) {
		return slot >= 3 && slot <= 8;
	}

	private static final int[] SLOT_ACCESS = new int[] { 2, 3, 4, 5, 6, 7, 8 };

	@Override
	public int[] getAccessibleSlotsFromSide(int side) {
		return SLOT_ACCESS;
	}

	@Override
	public void serialize(ByteBuf buf) {
		super.serialize(buf);
		buf.writeLong(power);
		buf.writeLong(consumption);
		buf.writeFloat(progress);
		buf.writeBoolean(processing);
		tanks[0].serialize(buf);
		tanks[1].serialize(buf);

		// 同步当前输入槽矿石给客户端抓斗实时渲染
		ItemStack cur = slots[2];
		if(cur != null && cur.getItem() != null) {
			buf.writeInt(Item.getIdFromItem(cur.getItem()));
			buf.writeShort(cur.getItemDamage());
		} else {
			buf.writeInt(-1);
		}
	}

	@Override
	public void deserialize(ByteBuf buf) {
		super.deserialize(buf);
		this.power = buf.readLong();
		this.consumption = buf.readLong();
		this.progress = buf.readFloat();
		this.processing = buf.readBoolean();
		tanks[0].deserialize(buf);
		tanks[1].deserialize(buf);

		int itemId = buf.readInt();
		if(itemId != -1) {
			int meta = buf.readShort();
			Item it = Item.getItemById(itemId);
			this.syncInputStack = (it != null) ? new ItemStack(it, 1, meta) : null;
		} else {
			this.syncInputStack = null;
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.power = nbt.getLong("power");
		this.progress = nbt.getFloat("progress");
		tanks[0].readFromNBT(nbt, "acid_in");
		tanks[1].readFromNBT(nbt, "gas_out");
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setLong("power", power);
		nbt.setFloat("progress", progress);
		tanks[0].writeToNBT(nbt, "acid_in");
		tanks[1].writeToNBT(nbt, "gas_out");
	}

	@Override public long getPower() { return power; }
	@Override public void setPower(long power) { this.power = power; }
	@Override public long getMaxPower() { return maxPower; }

	@Override public FluidTank[] getAllTanks() { return tanks; }
	@Override public FluidTank[] getSendingTanks() { return new FluidTank[] { tanks[1] }; }
	@Override public FluidTank[] getReceivingTanks() { return new FluidTank[] { tanks[0] }; }

	private AxisAlignedBB bb = null;

	@Override
	public AxisAlignedBB getRenderBoundingBox() {
		if(bb == null) {
			bb = AxisAlignedBB.getBoundingBox(
					xCoord - 3, yCoord, zCoord - 3,
					xCoord + 4, yCoord + 7, zCoord + 4);
		}
		return bb;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}

	@Override
	public boolean canProvideInfo(UpgradeType type, int level, boolean extendedInfo) {
		return type == UpgradeType.SPEED || type == UpgradeType.EFFECT;
	}

	@Override
	public void provideInfo(UpgradeType type, int level, List<String> info, boolean extendedInfo) {
		info.add(IUpgradeInfoProvider.getStandardLabel(ModBlocks.machine_acid_ore_washer));
		if(type == UpgradeType.SPEED) {
			info.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey(this.KEY_DELAY, "-" + (level * 25) + "%"));
			info.add(EnumChatFormatting.RED + I18nUtil.resolveKey(this.KEY_CONSUMPTION, "+" + (level * 50) + "%"));
		}
		if(type == UpgradeType.EFFECT) {
			info.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey(this.KEY_EFFICIENCY, "+" + (level * 10) + "%"));
			info.add(EnumChatFormatting.RED + I18nUtil.resolveKey(this.KEY_CONSUMPTION, "+" + (level * 100) + "%"));
		}
	}

	@Override
	public HashMap<UpgradeType, Integer> getValidUpgrades() {
		HashMap<UpgradeType, Integer> upgrades = new HashMap<UpgradeType, Integer>();
		upgrades.put(UpgradeType.SPEED, 3);
		upgrades.put(UpgradeType.EFFECT, 3);
		return upgrades;
	}

	public int getComparatorValue() {
		if(this.progress > 0.0F) {
			return AddonRedstoneHelper.calcComparator(this.progress);
		}
		return AddonRedstoneHelper.calcComparator(this.power, maxPower);
	}

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
			PREFIX_VALUE + "active",
			PREFIX_VALUE + "progress",
			PREFIX_VALUE + "power",
			PREFIX_VALUE + "in",
			PREFIX_VALUE + "out",
			PREFIX_VALUE + "redstone"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "active").equals(name)) return this.processing ? "1" : "0";
		if((PREFIX_VALUE + "progress").equals(name)) return Integer.toString((int) Math.round(this.progress * 100.0F));
		if((PREFIX_VALUE + "power").equals(name)) return Long.toString(this.power);
		if((PREFIX_VALUE + "in").equals(name)) return Integer.toString(tanks[0].getFill());
		if((PREFIX_VALUE + "out").equals(name)) return Integer.toString(tanks[1].getFill());
		if((PREFIX_VALUE + "redstone").equals(name)) return this.rsPowered ? "1" : "0";
		return null;
	}
}
