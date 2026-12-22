package com.makentmgreatagain.tileentity;

import com.hbm.blocks.ModBlocks;
import com.hbm.interfaces.IControlReceiver;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.hbm.inventory.fluid.trait.FluidTrait;
import com.hbm.inventory.fluid.trait.FluidTrait.FluidReleaseType;
import com.hbm.inventory.fluid.trait.FluidTraitSimple.FT_Amat;
import com.hbm.inventory.fluid.trait.FluidTraitSimple.FT_Liquid;
import com.hbm.inventory.fluid.trait.FluidTraitSimple.FT_Viscous;
import com.hbm.main.MainRegistry;
import com.hbm.tileentity.IBufPacketReceiver;
import com.hbm.tileentity.TileEntityLoadedBase;
import com.hbm.tileentity.TilePort.PortDef;

import api.hbm.energymk2.IEnergyReceiverMK2.ConnectionPriority;
import api.hbm.fluidmk2.FluidNetMK2;
import api.hbm.fluidmk2.IFluidProviderMK2;
import api.hbm.fluidmk2.IFluidReceiverMK2;
import api.hbm.fluidmk2.IFluidStandardReceiverMK2;
import api.hbm.fluidmk2.IFluidUserMK2;
import com.hbm.uninos.GenNode;
import com.hbm.uninos.UniNodespace;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 排液管核心，逻辑移植自本体 {@code TileEntityMachineDrain}。
 *
 * <p>罐容量由方块传入：钢制 1,000 mB、钨制 2,000 mB；罐里有东西就每 tick 排掉一半（至少 1 mB），
 * 排出的流体交给 {@link FluidTrait#onRelease} 走原版的溢流处理。
 * 反物质直接炸，粘稠可燃液体有概率在地面留下油污。</p>
 *
 * <p>接口规则与本体一致：{@link #canConnect} 拒绝顶面和底面，四个侧面都能接。
 * 液体特效的发射点改在方块正底部中心（原版是凸出排口的位置）。</p>
 */
public class TileEntityMachineDrain extends TileEntityLoadedBase implements IFluidStandardReceiverMK2, IBufPacketReceiver, IControlReceiver {

	/** 默认罐容量（钢制）；钨制方块会传入 2,000 */
	public static final int CAPACITY = 1_000;

	public FluidTank tank;

	/** 可控流量配置：maxFlow <= 0 表示普通不可调排液管 */
	public int minFlow;
	public int maxFlow;
	public int flowLimit;

	/** 溢流模式：开启后仅在同管网正常容器均达到高水位时，将超出水位的余液排掉（不堵配方、不排正常流体） */
	public static final int[] OVERFLOW_THRESHOLDS = new int[] { 25, 35, 50, 65, 75, 80, 85, 90 };
	public boolean overflowMode = false;
	public int overflowThreshold = 90;

	/** 溢流模式当 tick 可吸收的余液预算（由管网水位计算并缓存，零世界扫描） */
	private long cachedOverflowBudget = 0L;

	public TileEntityMachineDrain() {
		this(CAPACITY, 0, 0);
	}

	public TileEntityMachineDrain(int capacity) {
		this(capacity, 0, 0);
	}

	public TileEntityMachineDrain(int capacity, int minFlow, int maxFlow) {
		this.tank = new FluidTank(Fluids.NONE, capacity);
		this.minFlow = minFlow;
		this.maxFlow = maxFlow;
		this.flowLimit = maxFlow > 0 ? maxFlow : 0;
	}

	public boolean isAdjustable() {
		return this.maxFlow > 0;
	}

	/**
	 * 调整排液上限：1~10 mB/t 按 1 mB 步进，10 以上按 10 mB 步进，到边界循环回绕。
	 */
	public int cycleFlow(boolean decrease) {
		if(!isAdjustable()) return 0;
		int cur = Math.max(this.minFlow, Math.min(this.maxFlow, this.flowLimit));
		int next;
		if(!decrease) {
			if(cur >= this.maxFlow) {
				next = this.minFlow;
			} else if(cur < 10) {
				next = cur + 1;
			} else {
				next = ((cur / 10) + 1) * 10;
			}
		} else {
			if(cur <= this.minFlow) {
				next = this.maxFlow;
			} else if(cur <= 10) {
				next = cur - 1;
			} else {
				next = ((cur - 1) / 10) * 10;
			}
		}
		this.flowLimit = Math.max(this.minFlow, Math.min(this.maxFlow, next));
		this.markChanged();
		return this.flowLimit;
	}

	@Override
	public void updateEntity() {

		if(!worldObj.isRemote) {

			this.setupFluidPorts(getPorts());
			if(this.isAdjustable() && this.overflowMode) {
				if(this.cachedOverflowBudget > 0L || (this.worldObj.getTotalWorldTime() & 3L) == 0L) {
					this.cachedOverflowBudget = computeOverflowBudget();
				}
			} else {
				this.cachedOverflowBudget = 0L;
			}
			this.updatePortFIFO();

			networkPackNT(50);

			if(tank.getFill() > 0) {

				if(tank.getTankType().hasTrait(FT_Amat.class)) {
					worldObj.newExplosion(null, xCoord + 0.5, yCoord + 0.5, zCoord + 0.5, 10F, true, true);
					return;
				}

				int toSpill = this.isAdjustable()
						? Math.min(tank.getFill(), Math.max(this.minFlow, Math.min(this.maxFlow, this.flowLimit)))
						: Math.max(tank.getFill() / 2, 1);
				tank.setFill(tank.getFill() - toSpill);
				FluidTrait.onRelease(worldObj, xCoord, yCoord, zCoord, tank.getTankType(), tank, FluidReleaseType.SPILL, toSpill);
				this.markChanged();

				if(toSpill >= 100 && worldObj.rand.nextInt(20) == 0
						&& tank.getTankType().hasTrait(FT_Liquid.class)
						&& tank.getTankType().hasTrait(FT_Viscous.class)
						&& tank.getTankType().hasTrait(FT_Flammable.class)) {

					// 从方块正底部中心往下方喷，落点带随机散布（原版是从凸出排口往外喷）
					Vec3 start = Vec3.createVectorHelper(xCoord + 0.5, yCoord + 0.5, zCoord + 0.5);
					Vec3 end = start.addVector(worldObj.rand.nextGaussian() * 5, -25, worldObj.rand.nextGaussian() * 5);
					MovingObjectPosition mop = worldObj.func_147447_a(start, end, false, true, false);

					if(mop != null && mop.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && mop.sideHit == 1) {
						Block block = worldObj.getBlock(mop.blockX, mop.blockY + 1, mop.blockZ);
						if(!block.getMaterial().isLiquid()
								&& block.isReplaceable(worldObj, mop.blockX, mop.blockY + 1, mop.blockZ)
								&& ModBlocks.oil_spill.canPlaceBlockAt(worldObj, mop.blockX, mop.blockY + 1, mop.blockZ)) {
							worldObj.setBlock(mop.blockX, mop.blockY + 1, mop.blockZ, ModBlocks.oil_spill);
						}
					}
				}
			}

		} else if(tank.getFill() > 0 && MainRegistry.proxy.me().getDistance(xCoord, yCoord, zCoord) < 100) {

			// 管口正下方被实心方块顶住时液体流不下去，只在管口滴少量粒子
			Block below = worldObj.getBlock(xCoord, yCoord - 1, zCoord);
			boolean blocked = below.isSideSolid(worldObj, xCoord, yCoord - 1, zCoord, ForgeDirection.UP);

			// 下方是完整方块时管口被彻底堵死，一点效果都不产生
			if(blocked && isFullBlock(below, xCoord, yCoord - 1, zCoord)) return;

			if(blocked && worldObj.rand.nextInt(4) != 0) return;

			NBTTagCompound data = new NBTTagCompound();
			if(hasTraitNamed(tank.getTankType(), "gaseous")) {
				data.setString("type", "tower");
				data.setFloat("lift", 0.5F);
				data.setFloat("base", 0.375F);
				data.setFloat("max", 3F);
				data.setInteger("life", 100 + worldObj.rand.nextInt(50));
			} else {
				data.setString("type", "splash");
			}

			data.setInteger("color", tank.getTankType().getColor());
			// 方块正底部中心（x+0.5 / z+0.5 / y），原版的凸出排口偏移已去掉；
			// 被挡住时让液滴在管口范围内随机散开，看起来像从孔里渗出来
			double offX = blocked ? (worldObj.rand.nextDouble() - 0.5D) * 0.4D : 0D;
			double offZ = blocked ? (worldObj.rand.nextDouble() - 0.5D) * 0.4D : 0D;
			data.setDouble("posX", xCoord + 0.5 + offX);
			data.setDouble("posZ", zCoord + 0.5 + offZ);
			data.setDouble("posY", yCoord);

			MainRegistry.proxy.effectNT(data);
		}
	}

	/**
	 * 按注册名判断流体特性（"gaseous" 等）。不直接引用 FT_Gaseous 这类内部类：
	 * 航天版 HBM 删除/合并了部分简单特性类，硬引用会在运行时抛 NoClassDefFoundError；
	 * 特性注册名在各版本间稳定，按名查询两边都能跑。
	 */
	private static boolean hasTraitNamed(FluidType type, String traitName) {
		Class<? extends FluidTrait> clazz = FluidTrait.traitNameMap.get(traitName);
		return clazz != null && type.hasTrait(clazz);
	}

	/** 该位置的方块碰撞箱是否正好占满整格（台阶、栅栏这类不算） */
	private boolean isFullBlock(Block block, int x, int y, int z) {
		AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(this.worldObj, x, y, z);
		return box != null
				&& box.minX <= x && box.maxX >= x + 1
				&& box.minY <= y && box.maxY >= y + 1
				&& box.minZ <= z && box.maxZ >= z + 1;
	}

	protected PortDef[] cachedPorts;

	/**
	 * 单方块，四个水平方向各一个连接点；顶面和底面不接。
	 * {@link #canConnect} 只在管网建立时做最终筛选，这里把四个侧面都登记上。
	 */
	public PortDef[] getPorts() {

		if(cachedPorts == null) {
			cachedPorts = new PortDef[] {
					PortDef.make(xCoord, yCoord, zCoord,
							ForgeDirection.NORTH, ForgeDirection.SOUTH, ForgeDirection.EAST, ForgeDirection.WEST)
			};
		}

		return cachedPorts;
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.tank.readFromNBT(nbt, "t");
		this.minFlow = nbt.getInteger("minFlow");
		this.maxFlow = nbt.getInteger("maxFlow");
		this.flowLimit = nbt.getInteger("flowLimit");
		this.overflowMode = nbt.getBoolean("overflowMode");
		this.overflowThreshold = clampThreshold(nbt.hasKey("overflowThreshold") ? nbt.getInteger("overflowThreshold") : 90);
		if(this.maxFlow > 0) {
			this.flowLimit = Math.max(this.minFlow, Math.min(this.maxFlow, this.flowLimit));
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		this.tank.writeToNBT(nbt, "t");
		nbt.setInteger("minFlow", this.minFlow);
		nbt.setInteger("maxFlow", this.maxFlow);
		nbt.setInteger("flowLimit", this.flowLimit);
		nbt.setBoolean("overflowMode", this.overflowMode);
		nbt.setInteger("overflowThreshold", this.overflowThreshold);
	}

	@Override
	public void serialize(ByteBuf buf) {
		tank.serialize(buf);
		buf.writeInt(this.minFlow);
		buf.writeInt(this.maxFlow);
		buf.writeInt(this.flowLimit);
		buf.writeBoolean(this.overflowMode);
		buf.writeInt(this.overflowThreshold);
	}

	@Override
	public void deserialize(ByteBuf buf) {
		tank.deserialize(buf);
		this.minFlow = buf.readInt();
		this.maxFlow = buf.readInt();
		this.flowLimit = buf.readInt();
		this.overflowMode = buf.readBoolean();
		this.overflowThreshold = clampThreshold(buf.readInt());
	}

	public static int clampThreshold(int pct) {
		if(pct < 25) return 25;
		if(pct > 90) return 90;
		return pct;
	}

	/**
	 * 溢流预算计算（零世界扫描，直接读取所在 FluidNetMK2 的内存节点）：
	 * 1) 若同管网存在任意非排液管接收端，其对应流体罐液位低于设定阈值，返回 0（绝不抢正常流体）；
	 * 2) 否则汇总同管网供液端超出阈值的余液量，并按 flowLimit 限流（保证容器稳在阈值处，不堵配方）。
	 */
	private long computeOverflowBudget() {
		FluidType type = this.tank.getTankType();
		if(type == null || type == Fluids.NONE || this.worldObj == null) return 0L;

		GenNode node = UniNodespace.getNode(this.worldObj, this.xCoord, this.yCoord, this.zCoord, type.getNetworkProvider());
		if(node == null || !(node.net instanceof FluidNetMK2)) return 0L;

		FluidNetMK2 net = (FluidNetMK2) node.net;
		int pressure = this.tank.getPressure();
		int threshold = clampThreshold(this.overflowThreshold);

		// 1) 检查其他非排液管接收端：
		//    - 纯耗液机器（仅在 receiverEntries、不在 providerEntries）：只要还有需求（未满）就不排液，优先供满机器；
		//    - 双向储罐（同时在 receiverEntries 与 providerEntries）：低于设定水位就不排液。
		for(IFluidReceiverMK2 recv : net.receiverEntries) {
			if(recv == null || recv == this) continue;
			if(recv instanceof TileEntityMachineDrain || recv instanceof com.hbm.tileentity.machine.TileEntityMachineDrain) continue;

			boolean isBidirectionalTank = net.providerEntries.contains(recv);
			if(!isBidirectionalTank) {
				if(recv.getDemand(type, pressure) > 0L) return 0L;
			} else if(recv instanceof IFluidUserMK2) {
				FluidTank[] tanks = ((IFluidUserMK2) recv).getAllTanks();
				if(tanks != null) {
					for(FluidTank t : tanks) {
						if(t == null || t.getMaxFill() <= 0) continue;
						if(t.getTankType() == type && t.getPressure() == pressure) {
							long target = (long) t.getMaxFill() * threshold / 100L;
							if(t.getFill() < target) return 0L;
						}
					}
				}
			}
		}

		// 2) 统计同管网供液端超出阈值的余液总量
		long excess = 0L;
		for(IFluidProviderMK2 prov : net.providerEntries) {
			if(prov == null) continue;
			if(prov instanceof IFluidUserMK2) {
				FluidTank[] tanks = ((IFluidUserMK2) prov).getAllTanks();
				if(tanks != null) {
					for(FluidTank t : tanks) {
						if(t == null || t.getMaxFill() <= 0) continue;
						if(t.getTankType() == type && t.getPressure() == pressure) {
							long target = (long) t.getMaxFill() * threshold / 100L;
							if(t.getFill() > target) {
								excess += (t.getFill() - target);
							}
						}
					}
				}
			}
		}

		if(excess <= 0L) return 0L;
		long limit = Math.max(this.minFlow, Math.min(this.maxFlow, this.flowLimit));
		return Math.min(excess, limit);
	}

	@Override public FluidTank[] getAllTanks() { return new FluidTank[] {tank}; }
	@Override public FluidTank[] getReceivingTanks() { return new FluidTank[] {tank}; }
	@Override
	public ConnectionPriority getFluidPriority() {
		if(this.isAdjustable() && this.overflowMode) {
			// 确认存在超水位余液（且所有纯耗液机已满）时临时提至 HIGH，
			// 避免双向储罐在 NORMAL 优先级自发自收把 totalAvailable 全部吃掉导致 ≤50% 挡位失效。
			return this.cachedOverflowBudget > 0L ? ConnectionPriority.HIGH : ConnectionPriority.LOWEST;
		}
		return ConnectionPriority.LOW;
	}

	@Override
	public long getDemand(FluidType type, int pressure) {
		if(this.isAdjustable() && this.overflowMode) {
			if(this.tank.getTankType() != type || this.tank.getPressure() != pressure) return 0L;
			long space = this.tank.getMaxFill() - this.tank.getFill();
			return Math.max(0L, Math.min(space, this.cachedOverflowBudget));
		}
		return IFluidStandardReceiverMK2.super.getDemand(type, pressure);
	}

	@Override
	public boolean hasPermission(EntityPlayer player) {
		return player != null
				&& !this.isInvalid()
				&& this.worldObj != null
				&& player.worldObj == this.worldObj
				&& this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)
				&& this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this
				&& player.getDistanceSq(this.xCoord + 0.5D, this.yCoord + 0.5D, this.zCoord + 0.5D) <= 64.0D;
	}

	@Override
	public void receiveControl(EntityPlayer player, NBTTagCompound data) {
		if(!this.isAdjustable()) return;
		if(data.hasKey("flow")) {
			int f = data.getInteger("flow");
			this.flowLimit = Math.max(this.minFlow, Math.min(this.maxFlow, f));
			this.markChanged();
		}
		if(data.hasKey("pressure")) {
			int pu = Math.max(0, Math.min(5, data.getInteger("pressure")));
			this.tank.withPressure(pu);
			this.markChanged();
		}
		if(data.hasKey("overflowMode")) {
			this.overflowMode = data.getBoolean("overflowMode");
			this.cachedOverflowBudget = 0L;
			this.markChanged();
		}
		if(data.hasKey("overflowThreshold")) {
			this.overflowThreshold = clampThreshold(data.getInteger("overflowThreshold"));
			this.cachedOverflowBudget = 0L;
			this.markChanged();
		}
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		return dir != ForgeDirection.UP && dir != ForgeDirection.DOWN;
	}

	AxisAlignedBB bb = null;

	@Override
	public AxisAlignedBB getRenderBoundingBox() {

		if(bb == null) {
			bb = AxisAlignedBB.getBoundingBox(
					xCoord - 2,
					yCoord - 1,
					zCoord - 2,
					xCoord + 3,
					yCoord + 1,
					zCoord + 3
					);
		}

		return bb;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared() {
		return 65536.0D;
	}
}
