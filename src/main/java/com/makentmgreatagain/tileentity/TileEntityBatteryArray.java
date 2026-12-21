package com.makentmgreatagain.tileentity;

import java.util.ArrayList;
import java.util.List;

import com.hbm.tileentity.TilePort;
import com.hbm.tileentity.TilePort.PortDef;
import com.hbm.tileentity.machine.storage.TileEntityBatteryBase;
import com.hbm.uninos.NodeNet;
import com.hbm.uninos.UniNodespace;
import com.hbm.util.Compat;
import com.hbm.util.fauxpointtwelve.BlockPos;
import com.hbm.util.fauxpointtwelve.DirPos;
import com.makentmgreatagain.blocks.BatteryCellSpec;
import com.makentmgreatagain.blocks.BatteryPackStats;
import com.makentmgreatagain.blocks.IBatteryCell;
import com.makentmgreatagain.init.ModBlocks;

import api.hbm.energymk2.IBatteryItem;
import api.hbm.energymk2.Nodespace;
import api.hbm.energymk2.PowerNetMK2;
import api.hbm.redstoneoverradio.IRORInteractive;
import api.hbm.redstoneoverradio.IRORValueProvider;
import com.hbm.util.EnumUtil;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 大型电池组中心控制器。
 *
 * <h2>交互完全照电池座</h2>
 * <p>继承 {@link TileEntityBatteryBase}：红石高/低模式、连接优先级、控制包
 * （low/high/priority 三个按钮）、比较器输出、电力节点全部免费获得，
 * 与现版本电池座一模一样。GUI 用附属自绘贴图，槽位/按钮坐标同电池座。</p>
 *
 * <h2>容量与速率来自结构内元件（PWR 式成型）</h2>
 * <p>成型时泛洪收集电池/电容，用 {@link BatteryPackStats} 聚合：
 * 容量=电池之和、基础速率=最低电池、电容大幅提速可堆叠。
 * 槽 0 仍可放电池物品（同电池座），其容量/速率叠加进整组。</p>
 *
 * <h2>电力经端口</h2>
 * <p>成型时记录端口位置，{@code setupPowerPorts} + 收/发电，纯电力接口，
 * 不接流体。端口方块被替换成成型壳后，电力仍由本控制器经端口位置转发。</p>
 */
public class TileEntityBatteryArray extends TileEntityBatteryBase implements IRORValueProvider, IRORInteractive {

	public boolean assembled;
	public long power;
	public long delta;

	private long maxPower;
	private long chargeRate;
	private long dischargeRate;

	/** 成型时记录的端口位置（每个端口各自独立建 PowerNode，彼此电气隔离不直通短接）。 */
	private final List<BlockPos> portPositions = new ArrayList<BlockPos>();
	private PortDef[] cachedPorts;
	private TilePort[] isolatedPowerPorts;

	/** 供燃气轮机等电网监测端穿透读取多端口电池矩阵的各独立子网连接。 */
	public TilePort[] getIsolatedPowerPorts() {
		return isolatedPowerPorts;
	}
	private short localModeCache = mode_buffer;

	private final long[] log = new long[20];

	public TileEntityBatteryArray() {
		super(1);
		// 默认「缓冲」：既接收也输出。基类默认 redLow=0(只输入)/redHigh=2(只输出)，
		// 那样成型后无红石时只能充不能放，实测表现为「接线正常但不工作」。
		this.redLow = mode_buffer;
		this.redHigh = mode_buffer;
	}

	@Override
	public String getName() {
		return "container.mnga_battery_array";
	}

	@Override
	public void updateEntity() {
		if(!assembled) {
			if(!worldObj.isRemote) {
				// 未成型时不向 UniNodespace 注册电力节点，清理可能残留的节点并同步状态
				if(this.node != null || this.isolatedPowerPorts != null) rebuildNode();
				this.networkPackNT(50);
			}
			return;
		}

		if(worldObj.isRemote) return;

		long prev = power;

		if(priority == null || priority.ordinal() == 0 || priority.ordinal() == 4) {
			priority = ConnectionPriority.LOW;
		}

		// 不调用 super.updateEntity()：基类会把所有端口合并成 1 个直通 PowerNode，
		// 导致即便切为「仅输入」或「关闭」，电流也会从 A 口直通短接到 B 口给其他机器供电。
		// 改为为每个端口各自建立独立的非直通 TilePort/PowerNode，严格按当前模式控制收/放。
		short mode = this.getRelevantMode(false);
		updateIsolatedPowerPorts(mode);

		byte comp = this.getComparatorPower();
		if(comp != this.lastRedstone) {
			for(BlockPos port : this.getPortPos()) {
				TileEntity tile = Compat.getTileStandard(worldObj, port.getX(), port.getY(), port.getZ());
				if(tile != null) tile.markDirty();
			}
			this.markDirty();
		}
		this.lastRedstone = comp;

		long avg = (power + prev) / 2;
		delta = avg - log[0];
		for(int i = 1; i < log.length; i++) log[i - 1] = log[i];
		log[19] = avg;

		prevPowerState = power;

		this.networkPackNT(100);
	}

	private void updateIsolatedPowerPorts(short mode) {
		if(isolatedPowerPorts == null) {
			// 先清除可能遗留自旧版本单节点直通模型的僵尸 PowerNode
			destroyLegacyAndPortNodes();

			BlockPos[] ps = getPortPos();
			java.util.Set<BlockPos> portSet = new java.util.HashSet<BlockPos>(java.util.Arrays.asList(ps));
			isolatedPowerPorts = new TilePort[ps.length];
			for(int i = 0; i < ps.length; i++) {
				BlockPos p = ps[i];
				List<ForgeDirection> dirs = new ArrayList<ForgeDirection>(6);
				for(ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
					BlockPos adj = new BlockPos(p.getX() + d.offsetX, p.getY() + d.offsetY, p.getZ() + d.offsetZ);
					// 排除指向相邻电池端口的内部方向，防止紧挨着摆放的两个端口在 UNINOS 中互相直通短接
					if(!portSet.contains(adj)) {
						dirs.add(d);
					}
				}
				PortDef def = PortDef.make(p.getX(), p.getY(), p.getZ(), dirs.toArray(new ForgeDirection[0]));
				isolatedPowerPorts[i] = new TilePort()
						.setupOwner(this)
						.setupPort(def)
						.setupType(Nodespace.THE_POWER_PROVIDER);
			}
		}

		for(TilePort port : isolatedPowerPorts) {
			port.update(worldObj);
			NodeNet net = port.getNetwork();
			if(!(net instanceof PowerNetMK2)) continue;
			PowerNetMK2 pnet = (PowerNetMK2) net;
			switch(mode) {
			case mode_input:
				pnet.removeProvider(this);
				pnet.addReceiver(this);
				break;
			case mode_output:
				pnet.addProvider(this);
				pnet.removeReceiver(this);
				break;
			case mode_buffer:
				pnet.addProvider(this);
				pnet.addReceiver(this);
				break;
			case mode_none:
			default:
				pnet.removeProvider(this);
				pnet.removeReceiver(this);
				break;
			}
		}
	}

	private void destroyLegacyAndPortNodes() {
		if(worldObj == null || worldObj.isRemote) return;
		if(this.node != null) {
			UniNodespace.destroyNode(worldObj, this.node);
			this.node = null;
		}
		UniNodespace.destroyNode(worldObj, xCoord, yCoord, zCoord, Nodespace.THE_POWER_PROVIDER);
		for(BlockPos p : portPositions) {
			UniNodespace.destroyNode(worldObj, p.getX(), p.getY(), p.getZ(), Nodespace.THE_POWER_PROVIDER);
		}
	}

	@Override
	public void invalidate() {
		rebuildNode();
		super.invalidate();
	}

	@Override
	public void onChunkUnload() {
		rebuildNode();
		super.onChunkUnload();
	}

	/** 成型后由方块调用：记录端口、聚合容量。 */
	public void setup(List<BlockPos> ports, BatteryPackStats stats) {
		portPositions.clear();
		portPositions.addAll(ports);
		cachedPorts = null;
		applyStats(stats);
		assembled = true;
		rebuildNode();
		markDirty();
	}

	public void disassemble() {
		assembled = false;
		portPositions.clear();
		cachedPorts = null;
		maxPower = 0;
		chargeRate = 0;
		dischargeRate = 0;
		power = 0;
		rebuildNode();
		markDirty();
	}

	/** 彻底清理所有独立端口节点与可能残留的旧直通节点，确保下次重新按当前端口坐标重建。 */
	private void rebuildNode() {
		if(worldObj == null || worldObj.isRemote) return;
		if(isolatedPowerPorts != null) {
			for(TilePort port : isolatedPowerPorts) {
				if(port == null) continue;
				NodeNet net = port.getNetwork();
				if(net instanceof PowerNetMK2) {
					((PowerNetMK2) net).removeReceiver(this);
					((PowerNetMK2) net).removeProvider(this);
				}
				port.disableIfPresent(worldObj);
			}
			isolatedPowerPorts = null;
		}
		destroyLegacyAndPortNodes();
	}

	private void applyStats(BatteryPackStats s) {
		maxPower = s.capacity;
		chargeRate = s.chargeSpeed;
		dischargeRate = s.dischargeSpeed;
		if(power > maxPower) power = maxPower;
	}

	/** 端口位置 → PortDef（朝外）。 */
	public PortDef[] getPorts() {
		if(cachedPorts == null) {
			List<PortDef> list = new ArrayList<PortDef>();
			for(BlockPos p : portPositions) {
				ForgeDirection dir = outwardDir(p);
				list.add(PortDef.make(p.getX(), p.getY(), p.getZ(), dir));
			}
			cachedPorts = list.toArray(new PortDef[0]);
		}
		return cachedPorts;
	}

	private ForgeDirection outwardDir(BlockPos p) {
		int dx = p.getX() - xCoord, dy = p.getY() - yCoord, dz = p.getZ() - zCoord;
		if(Math.abs(dx) >= Math.abs(dy) && Math.abs(dx) >= Math.abs(dz))
			return dx > 0 ? ForgeDirection.EAST : ForgeDirection.WEST;
		if(Math.abs(dy) >= Math.abs(dz))
			return dy > 0 ? ForgeDirection.UP : ForgeDirection.DOWN;
		return dz > 0 ? ForgeDirection.SOUTH : ForgeDirection.NORTH;
	}

	// ---- 电力接口（结构 + 槽0物品 叠加） ----

	/**
	 * 当前总电量。界面已删掉电池槽，容量完全由结构内元件决定，
	 * 所以不再叠加槽0物品（槽位仅为兼容基类而保留，不暴露到界面）。
	 */
	@Override
	public long getPower() {
		return power;
	}

	/**
	 * 写入<b>目标总电量</b>。
	 *
	 * <p><b>语义必须是「总量」而不是「增量」</b>：电力网充电走
	 * {@code IEnergyReceiverMK2.transferPower} → {@code setPower(当前总量 + 本次充入)}，
	 * 放电走 {@code usePower} → {@code setPower(当前总量 - 本次放出)}。
	 * 早先把入参当成增量、还会去改槽0物品，导致电量被反复抹掉 ——
	 * 表现就是「接线正常但充不进电」。</p>
	 *
	 * <p>界面已删掉电池槽，这里只有结构池一个储能体，钳到 [0, maxPower]。</p>
	 */
	@Override
	public void setPower(long total) {
		if(total < 0) total = 0;
		power = Math.min(total, maxPower);
	}

	@Override
	public long getMaxPower() {
		return maxPower;
	}

	@Override
	public short getRelevantMode(boolean useCache) {
		if(useCache) return this.localModeCache;
		boolean powered = worldObj != null && worldObj.isBlockIndirectlyGettingPowered(xCoord, yCoord, zCoord);
		if(!powered && worldObj != null) {
			for(BlockPos pos : getPortPos()) {
				if(worldObj.isBlockIndirectlyGettingPowered(pos.getX(), pos.getY(), pos.getZ())) {
					powered = true;
					break;
				}
			}
		}
		this.localModeCache = powered ? this.redHigh : this.redLow;
		return this.localModeCache;
	}

	@Override
	public void receiveControl(EntityPlayer player, NBTTagCompound data) {
		super.receiveControl(player, data);
		if(worldObj != null && !worldObj.isRemote) {
			short mode = getRelevantMode(false);
			if(assembled) updateIsolatedPowerPorts(mode);
			markDirty();
			this.networkPackNT(100);
		}
	}

	@Override
	public long getProviderSpeed() {
		int mode = getRelevantMode(true);
		if(mode == mode_output) return dischargeRate;
		if(mode == mode_buffer) {
			// 缓冲模式下严格对齐原版 MachineBattery 的 1:3 放充比（max/600 : max/200），
			// 避免高放电倍率电容导致 PowerNetMK2 在同优先级缓冲网络里把矩阵抽空给原版电池。
			// 需要吃满电容放电倍率时，切到「仅输出」(mode_output) 即可。
			if(chargeRate > 0) return Math.min(dischargeRate, Math.max(1L, chargeRate / 3L));
			return dischargeRate;
		}
		return 0;
	}

	@Override
	public long getReceiverSpeed() {
		int mode = getRelevantMode(true);
		if(mode != mode_input && mode != mode_buffer) return 0;
		return chargeRate;
	}

	// ---- 端口/连接位置（基类红石判定用） ----

	@Override
	public BlockPos[] getPortPos() {
		if(portPositions.isEmpty()) return new BlockPos[] { new BlockPos(xCoord, yCoord, zCoord) };
		return portPositions.toArray(new BlockPos[0]);
	}

	/**
	 * 端口对外的连接点：<b>六向全开</b>。
	 *
	 * <p>电力网配对（{@code UniNodespace.checkConnection}）要求「连接点坐标相同 + 方向严格互反」。
	 * 线缆的连接点是「线缆坐标 + 朝向」，正好落在端口格上、方向指向端口。
	 * 早先这里用 {@code outwardDir}（按控制器到端口的位移估算面法线）只给一个方向，
	 * 端口在棱/角或控制器不在中心时方向就算错，配对失败 ——
	 * 表现为「线看起来连上了，却既不充电也不放电」。</p>
	 *
	 * <p>改成和线缆一样六向全开，任何一侧接线都能配对成功。</p>
	 */
	@Override
	public DirPos[] getConPos() {
		List<DirPos> list = new ArrayList<DirPos>();
		List<BlockPos> ps = portPositions.isEmpty()
				? java.util.Collections.singletonList(new BlockPos(xCoord, yCoord, zCoord))
				: portPositions;

		for(BlockPos p : ps) {
			for(ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
				list.add(new DirPos(p.getX() + d.offsetX, p.getY() + d.offsetY, p.getZ() + d.offsetZ, d));
			}
		}
		return list.toArray(new DirPos[0]);
	}

	// ---- 序列化 ----

	@Override
	public void serialize(io.netty.buffer.ByteBuf buf) {
		super.serialize(buf);
		buf.writeBoolean(assembled);
		buf.writeLong(power);
		buf.writeLong(maxPower);
		buf.writeLong(chargeRate);
		buf.writeLong(dischargeRate);
		buf.writeLong(delta);
	}

	@Override
	public void deserialize(io.netty.buffer.ByteBuf buf) {
		super.deserialize(buf);
		boolean prevAssembled = assembled;
		assembled = buf.readBoolean();
		power = buf.readLong();
		maxPower = buf.readLong();
		chargeRate = buf.readLong();
		dischargeRate = buf.readLong();
		delta = buf.readLong();
		if(prevAssembled != assembled && worldObj != null) {
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		assembled = nbt.getBoolean("assembled");
		power = nbt.getLong("power");
		maxPower = nbt.getLong("maxPower");
		chargeRate = nbt.getLong("chargeRate");
		dischargeRate = nbt.getLong("dischargeRate");
		portPositions.clear();
		NBTTagList list = nbt.getTagList("ports", 10);
		for(int i = 0; i < list.tagCount(); i++) {
			NBTTagCompound t = list.getCompoundTagAt(i);
			portPositions.add(new BlockPos(t.getInteger("x"), t.getInteger("y"), t.getInteger("z")));
		}
		cachedPorts = null;
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		nbt.setBoolean("assembled", assembled);
		nbt.setLong("power", power);
		nbt.setLong("maxPower", maxPower);
		nbt.setLong("chargeRate", chargeRate);
		nbt.setLong("dischargeRate", dischargeRate);
		NBTTagList list = new NBTTagList();
		for(BlockPos p : portPositions) {
			NBTTagCompound t = new NBTTagCompound();
			t.setInteger("x", p.getX());
			t.setInteger("y", p.getY());
			t.setInteger("z", p.getZ());
			list.appendTag(t);
		}
		nbt.setTag("ports", list);
	}

	/** 供 GUI 显示的结构参数。 */
	public long getStructMax() { return maxPower; }
	public long getStructCharge() { return chargeRate; }
	public long getStructDischarge() { return dischargeRate; }

	// ---- HBM 无线红石（ROR）读写：命令名与参数格式完全对齐原版 TileEntityMachineBattery ----

	@Override
	public String[] getFunctionInfo() {
		return new String[] {
				PREFIX_VALUE + "fill",
				PREFIX_VALUE + "fillpercent",
				PREFIX_VALUE + "delta",
				PREFIX_VALUE + "max",
				PREFIX_VALUE + "mode",
				PREFIX_FUNCTION + "setmode" + NAME_SEPARATOR + "mode (0-3)",
				PREFIX_FUNCTION + "setmode" + NAME_SEPARATOR + "mode" + PARAM_SEPARATOR + "fallback (0-3)",
				PREFIX_FUNCTION + "setredmode" + NAME_SEPARATOR + "mode (0-3)",
				PREFIX_FUNCTION + "setredmode" + NAME_SEPARATOR + "mode" + PARAM_SEPARATOR + "fallback (0-3)",
				PREFIX_FUNCTION + "setpriority" + NAME_SEPARATOR + "priority (0-2)"
		};
	}

	@Override
	public String provideRORValue(String name) {
		if((PREFIX_VALUE + "fill").equals(name))        return "" + power;
		if((PREFIX_VALUE + "fillpercent").equals(name)) return "" + (maxPower > 0 ? Math.min(100L, Math.max(0L, (power * 100L) / maxPower)) : 0L);
		if((PREFIX_VALUE + "delta").equals(name))       return "" + delta;
		if((PREFIX_VALUE + "max").equals(name))         return "" + maxPower;
		if((PREFIX_VALUE + "mode").equals(name))        return "" + getRelevantMode(true);
		return null;
	}

	@Override
	public String runRORFunction(String name, String[] params) {
		if((PREFIX_FUNCTION + "setmode").equals(name) && params.length > 0) {
			int mode = IRORInteractive.parseInt(params[0], 0, 3);
			if(mode != this.redLow) {
				this.redLow = (short) mode;
				applyModeChange();
			} else if(params.length > 1) {
				this.redLow = (short) IRORInteractive.parseInt(params[1], 0, 3);
				applyModeChange();
			}
			return null;
		}
		if((PREFIX_FUNCTION + "setredmode").equals(name) && params.length > 0) {
			int mode = IRORInteractive.parseInt(params[0], 0, 3);
			if(mode != this.redHigh) {
				this.redHigh = (short) mode;
				applyModeChange();
			} else if(params.length > 1) {
				this.redHigh = (short) IRORInteractive.parseInt(params[1], 0, 3);
				applyModeChange();
			}
			return null;
		}
		if((PREFIX_FUNCTION + "setpriority").equals(name) && params.length > 0) {
			int p = IRORInteractive.parseInt(params[0], 0, 2) + 1;
			this.priority = EnumUtil.grabEnumSafely(ConnectionPriority.class, p);
			this.markDirty();
			if(worldObj != null && !worldObj.isRemote) this.networkPackNT(100);
			return null;
		}
		return null;
	}

	private void applyModeChange() {
		if(worldObj != null && !worldObj.isRemote) {
			short mode = getRelevantMode(false);
			if(assembled) updateIsolatedPowerPorts(mode);
			this.markDirty();
			this.networkPackNT(100);
		}
	}

	@Override
	public net.minecraft.inventory.Container provideContainer(int ID, net.minecraft.entity.player.EntityPlayer player, net.minecraft.world.World world, int x, int y, int z) {
		return new com.makentmgreatagain.container.ContainerBatteryArray(player.inventory, this);
	}

	@Override
	@cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
	public Object provideGUI(int ID, net.minecraft.entity.player.EntityPlayer player, net.minecraft.world.World world, int x, int y, int z) {
		return new com.makentmgreatagain.gui.GUIBatteryArray(player.inventory, this);
	}
}