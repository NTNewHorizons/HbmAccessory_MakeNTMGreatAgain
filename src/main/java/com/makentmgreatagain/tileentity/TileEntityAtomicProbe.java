package com.makentmgreatagain.tileentity;

import com.hbm.blocks.BlockDummyable;
import com.hbm.interfaces.IControlReceiver;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import com.hbm.module.machine.ModuleMachineBase;
import com.hbm.tileentity.TileEntityProxyBase;
import com.hbm.tileentity.TileEntityProxyCombo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.oredict.OreDictionary;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 投送探头 TileEntity：
 * <ul>
 *   <li>无内部缓存，直接检测并读写宿主容器/机器接口。</li>
 *   <li>支持自定义名称，支持 GUI 连接管理页一键勾选/取消连接。</li>
 *   <li>仅保留距离与贴面角度限制（允许激光穿透方块，无阻隔检测、无音效）。</li>
 *   <li>单次最大发送上限支持自定义（默认 1 组 = 64，最大 4 组 = 256）。</li>
 * </ul>
 */
public class TileEntityAtomicProbe extends TileEntity implements IControlReceiver {

	public static final double DEFAULT_MAX_RANGE = 32.0D;
	public static final int FIRE_DURATION = 8;
	public static final int FILTER_SLOTS = 9;
	public static final int MAX_NBT_FILTERS = 256;
	public static final int MAX_TARGETS = 16;
	public static final int DEFAULT_MAX_SEND = 64;
	public static final int HARD_MAX_SEND = 256; // 最大 4 组

	public static final byte STATE_IDLE = 0;
	public static final byte STATE_ALIGNING = 1;
	public static final byte STATE_FIRING = 2;
	public static final byte STATE_OUT_OF_RANGE = 4;
	public static final byte STATE_BLIND_SPOT = 5;
	public static final byte STATE_TARGET_FULL = 6;
	public static final byte STATE_UNBOUND = 7;

	public static final int[] POLL_PRESETS = { 1, 10, 20, 40, 80 };

	// 自定义名称
	public String probeName = "";

	// 模式与配置
	public boolean isReceiver = false;
	public int pollInterval = 20;
	/** 发送端定量上限：0 = 有货就发；>0 时源容器必须至少凑齐该数量才发货（非过滤定量模式下）。 */
	public int sendThreshold = 0;
	/** 发送端单次最大发送量：默认 64（1 组），最大 256（4 组）。 */
	public int maxSendPerPulse = DEFAULT_MAX_SEND;
	/** 接收端库存上限：0 = 无限制；>0 时目标容器已有同类物品 >= 上限则拒收。 */
	public int stockLimit = 0;
	public boolean whitelist = true;
	public boolean matchMeta = true;
	public boolean matchNbt = false;
	public boolean matchOreDict = false;
	public boolean batchMode = false;
	public boolean roundRobin = false;

	// 9 格快捷幽灵过滤样本 + 内部 NBT 扩展过滤库（搜索批量添加，最多 256 项）
	public final ItemStack[] filters = new ItemStack[FILTER_SLOTS];
	public final List<ItemStack> nbtFilters = new ArrayList<ItemStack>();
	/** 投送目标满且源容器拒绝回填时的持久暂存缓冲（存档持久化，每 tick 自动重试归还/重投，拆除时掉落，杜绝吞货） */
	public final List<ItemStack> recoveryBuffer = new ArrayList<ItemStack>();

	// 绑定的接收端列表（有序：索引越小优先级越高；targetUids 与 targets 1:1 对齐，防打掉原位重放后复活旧连接）
	public long probeUid = 0L;
	public final List<int[]> targets = new ArrayList<int[]>();
	public final List<Long> targetUids = new ArrayList<Long>();
	// 接收端偏好的发送端顺序（有序：索引越小越优先接收）
	public final List<int[]> preferredSenders = new ArrayList<int[]>();
	public int rrIndex = 0;
	private transient boolean checkingPriority = false;

	// 当前锁定的目标接收端 + 中间经过的中继节点路径（同步给客户端用于云台对准与多段激光渲染）
	public boolean hasActiveTarget = false;
	public int activeTargetX, activeTargetY, activeTargetZ;
	public final List<int[]> activeRouteRelays = new ArrayList<int[]>();
	private int activeTargetListIdx = -1;

	// 路径缓存随中继拓扑和探头朝向失效（包含不可达结果）。
	private int cachedNetVersion = -1;
	private ForgeDirection cachedRouteFacing;
	private final java.util.Map<String, DeliveryRelayNetwork.RouteResult> routeCache =
			new java.util.HashMap<String, DeliveryRelayNetwork.RouteResult>();

	// 待发批次
	private ItemStack pendingSample = null;
	private int pendingCount = 0;
	private boolean pendingExact = false;

	// 运行态
	public byte state = STATE_UNBOUND;
	public int fireTicks = 0;
	public int alignTicks = 0;
	public int lockHoldTicks = 0;
	/** 连续传输光束保持计时：>0 时激光持续常亮不断续，无货可发或目标满时立即归零熄灭。 */
	public int beamHoldTicks = 0;
	private int pollTimer = 0;
	private int backoffTicks = 0;
	private transient boolean hostWasEmpty = false;
	private transient boolean autoPopulatedOnce = false;
	/** 标记当前物品过滤是否由自动识别填入：切换发送/接收模式时可自动替换为另一侧物品，不覆盖玩家手动配置。 */
	public boolean filtersAutoPopulated = false;

	// 接收端当前锁定的发送端（多源并发时切入 omniReceiveMode 全向接收模式）
	public boolean hasActiveSender = false;
	public boolean omniReceiveMode = false;
	public int activeSenderX, activeSenderY, activeSenderZ;
	private int activeSenderTimeout = 0;

	// 客户端云台平滑角度
	public float yaw = 0F, prevYaw = 0F;
	public float pitch = 0F, prevPitch = 0F;
	public boolean clientAligned = false;

	public double getMaxRange() {
		return DEFAULT_MAX_RANGE;
	}

	public String getDisplayLabel() {
		if(probeName != null && !probeName.trim().isEmpty()) {
			return probeName.trim();
		}
		return "(" + xCoord + "," + yCoord + "," + zCoord + ")";
	}

	public ForgeDirection getFacing() {
		int meta = this.worldObj != null ? this.getBlockMetadata() : 1;
		return ForgeDirection.getOrientation(meta % 6);
	}

	public ForgeDirection getAttachDir() {
		return getFacing().getOpposite();
	}

	public Vec3 getLensWorldPos() {
		ForgeDirection f = getFacing();
		double pivotHeight = 0.375D;
		return Vec3.createVectorHelper(
				xCoord + 0.5D - f.offsetX * (0.5D - pivotHeight),
				yCoord + 0.5D - f.offsetY * (0.5D - pivotHeight),
				zCoord + 0.5D - f.offsetZ * (0.5D - pivotHeight));
	}

	/** 激光落点：全向接收模式时上移至镜头正上方全向汇聚球中心 (局部 Y=0.78)，避免水平激光穿入侧面外壳。 */
	public Vec3 getBeamEndpointWorldPos() {
		if(isReceiver && omniReceiveMode) {
			ForgeDirection f = getFacing();
			double orbHeight = 0.78D;
			return Vec3.createVectorHelper(
					xCoord + 0.5D + f.offsetX * (orbHeight - 0.5D),
					yCoord + 0.5D + f.offsetY * (orbHeight - 0.5D),
					zCoord + 0.5D + f.offsetZ * (orbHeight - 0.5D));
		}
		return getLensWorldPos();
	}

	@Override
	public void updateEntity() {
		if(worldObj == null) return;

		if(worldObj.isRemote) {
			updateClientGimbal();
			return;
		}

		if(!autoPopulatedOnce) {
			autoPopulatedOnce = true;
			autoPopulateFiltersFromHost();
		}

		if(isReceiver) {
			tickReceiver();
		} else {
			tickSender();
		}
	}

	public void autoPopulateFiltersFromHost() {
		autoPopulateFiltersFromHost(false);
	}

	/**
	 * 零常驻开销的按角色自动填充物品白名单（与流体投送探头一致）：
	 * - {@code replaceIfAuto == false}：仅当 9 格过滤槽与内部过滤库均为空时生效；
	 * - {@code replaceIfAuto == true}（切换发送/接收模式时）：若当前过滤为空或此前为自动填充，则自动清空并重新匹配新角色对应的输入/输出物品；玩家手动改过的过滤不会被覆盖。
	 *
	 * 检测优先级：
	 * 1. 若贴靠宿主（解包多方块代理核心后）持有 HBM {@link ModuleMachineBase} 配方模块且已选定配方：
	 *    - 接收端自动识别配方输入物品（{@code recipe.inputItem}）；
	 *    - 发送端自动识别配方输出物品（{@code recipe.outputItem}）。
	 * 2. 若未从配方模块识别到物品（如箱子、普通容器、无配方模块机器等），回退扫描宿主当前该面可交互槽位中的已有物品种类。
	 */
	public void autoPopulateFiltersFromHost(boolean replaceIfAuto) {
		if(worldObj == null || worldObj.isRemote) return;

		boolean anyFilled = !nbtFilters.isEmpty();
		if(!anyFilled) {
			for(int i = 0; i < FILTER_SLOTS; i++) {
				if(filters[i] != null) {
					anyFilled = true;
					break;
				}
			}
		}
		if(anyFilled && !(replaceIfAuto && filtersAutoPopulated)) return;

		List<ItemStack> detected = new ArrayList<ItemStack>();

		// 1) 优先从多方块/配方机器的 ModuleMachineBase 当前配方中识别输入或输出物品
		TileEntity raw = getRawHostTile();
		TileEntity core = unwrapProxy(raw);
		if(core != null) {
			collectFromMachineModules(core, isReceiver, detected);
		}

		// 2) 若配方模块未提供物品，则回退扫描宿主容器当前该面可存取槽位里的已有物品
		if(detected.isEmpty()) {
			collectFromHostInventory(isReceiver, detected);
		}

		if(replaceIfAuto && filtersAutoPopulated) {
			Arrays.fill(filters, null);
			nbtFilters.clear();
		}
		if(detected.isEmpty()) {
			if(replaceIfAuto && filtersAutoPopulated) {
				filtersAutoPopulated = false;
				markDirty();
				syncState();
			}
			return;
		}

		int limit = Math.min(detected.size(), FILTER_SLOTS + MAX_NBT_FILTERS);
		for(int i = 0; i < limit; i++) {
			ItemStack sample = detected.get(i);
			if(i < FILTER_SLOTS) {
				filters[i] = sample;
			} else {
				nbtFilters.add(sample);
			}
		}
		this.whitelist = true;
		this.filtersAutoPopulated = true;
		markDirty();
		syncState();
	}

	private TileEntity getRawHostTile() {
		if(worldObj == null) return null;
		ForgeDirection attach = getAttachDir();
		int hx = xCoord + attach.offsetX;
		int hy = yCoord + attach.offsetY;
		int hz = zCoord + attach.offsetZ;
		if(!worldObj.blockExists(hx, hy, hz)) return null;
		TileEntity te = worldObj.getTileEntity(hx, hy, hz);
		if(te == null) {
			net.minecraft.block.Block b = worldObj.getBlock(hx, hy, hz);
			if(b instanceof BlockDummyable) {
				int[] corePos = ((BlockDummyable) b).findCore(worldObj, hx, hy, hz);
				if(corePos != null && corePos.length >= 3 && worldObj.blockExists(corePos[0], corePos[1], corePos[2])) {
					te = worldObj.getTileEntity(corePos[0], corePos[1], corePos[2]);
				}
			}
		}
		if(te instanceof TileEntityAtomicProbe) return null;
		return te;
	}

	private static TileEntity unwrapProxy(TileEntity te) {
		if(te instanceof TileEntityProxyCombo) {
			TileEntity core = ((TileEntityProxyCombo) te).getTile();
			if(core != null && !core.isInvalid()) return core;
		} else if(te instanceof TileEntityProxyBase) {
			TileEntity core = ((TileEntityProxyBase) te).getTE();
			if(core != null && !core.isInvalid()) return core;
		}
		return te;
	}

	private static void collectFromMachineModules(TileEntity core, boolean forReceiver, List<ItemStack> out) {
		Class<?> cls = core.getClass();
		while(cls != null && cls != TileEntity.class && cls != Object.class) {
			Field[] fields = cls.getDeclaredFields();
			for(int i = 0; i < fields.length; i++) {
				Field f = fields[i];
				Class<?> ft = f.getType();
				boolean isSingle = ModuleMachineBase.class.isAssignableFrom(ft);
				boolean isArray = ft.isArray() && ModuleMachineBase.class.isAssignableFrom(ft.getComponentType());
				if(!isSingle && !isArray) continue;
				try {
					f.setAccessible(true);
					Object val = f.get(core);
					if(val instanceof ModuleMachineBase) {
						collectFromModule((ModuleMachineBase) val, forReceiver, out);
					} else if(val instanceof ModuleMachineBase[]) {
						ModuleMachineBase[] arr = (ModuleMachineBase[]) val;
						for(int j = 0; j < arr.length; j++) {
							if(arr[j] != null) collectFromModule(arr[j], forReceiver, out);
						}
					}
				} catch(Throwable ignored) {
				}
			}
			cls = cls.getSuperclass();
		}
	}

	private static void collectFromModule(ModuleMachineBase mod, boolean forReceiver, List<ItemStack> out) {
		GenericRecipe recipe = mod.getRecipe();
		if(recipe == null) return;
		if(forReceiver) {
			if(recipe.inputItem == null) return;
			for(int i = 0; i < recipe.inputItem.length; i++) {
				AStack astack = recipe.inputItem[i];
				if(astack == null) continue;
				List<ItemStack> variants = astack.extractForNEI();
				if(variants != null && !variants.isEmpty()) {
					addDetectedSample(out, variants.get(0));
				}
			}
		} else {
			if(recipe.outputItem == null) return;
			for(int i = 0; i < recipe.outputItem.length; i++) {
				GenericRecipes.IOutput output = recipe.outputItem[i];
				if(output == null) continue;
				if(output instanceof GenericRecipes.ChanceOutput) {
					addDetectedSample(out, ((GenericRecipes.ChanceOutput) output).stack);
				} else if(output instanceof GenericRecipes.ChanceOutputMulti) {
					List<GenericRecipes.ChanceOutput> pool = ((GenericRecipes.ChanceOutputMulti) output).pool;
					if(pool != null) {
						for(int j = 0; j < pool.size(); j++) {
							GenericRecipes.ChanceOutput co = pool.get(j);
							if(co != null) addDetectedSample(out, co.stack);
						}
					}
				} else {
					addDetectedSample(out, output.getSingle());
				}
			}
		}
	}

	private void collectFromHostInventory(boolean forReceiver, List<ItemStack> out) {
		IInventory host = getHostInventory();
		if(host == null) return;
		int sideOnHost = getFacing().ordinal();
		collectFromSingleInventory(host, sideOnHost, forReceiver, out);
		IInventory second = getSecondChest(host);
		if(second != null) {
			collectFromSingleInventory(second, sideOnHost, forReceiver, out);
		}
	}

	private static void collectFromSingleInventory(IInventory inv, int sideOnHost, boolean forReceiver, List<ItemStack> out) {
		int[] slots = getSlotsForSide(inv, sideOnHost);
		if(slots == null) return;
		boolean isSided = inv instanceof ISidedInventory;
		for(int i = 0; i < slots.length; i++) {
			int slot = slots[i];
			if(slot < 0 || slot >= inv.getSizeInventory()) continue;
			ItemStack s = inv.getStackInSlot(slot);
			if(s == null || s.stackSize <= 0) continue;
			if(isSided) {
				ISidedInventory sided = (ISidedInventory) inv;
				if(forReceiver) {
					if(!sided.canInsertItem(slot, s, sideOnHost)) continue;
				} else {
					if(!sided.canExtractItem(slot, s, sideOnHost)) continue;
				}
			}
			addDetectedSample(out, s);
			if(out.size() >= FILTER_SLOTS + MAX_NBT_FILTERS) return;
		}
	}

	private static void addDetectedSample(List<ItemStack> out, ItemStack raw) {
		if(raw == null || raw.getItem() == null) return;
		ItemStack copy = raw.copy();
		copy.stackSize = 1;
		if(copy.getItemDamage() == OreDictionary.WILDCARD_VALUE) {
			copy.setItemDamage(0);
		}
		for(int i = 0; i < out.size(); i++) {
			if(sameFilterIdentity(out.get(i), copy)) return;
		}
		out.add(copy);
	}

	private static class ActiveSenderEntry {
		int x, y, z;
		long expireTick;

		ActiveSenderEntry(int x, int y, int z, long expireTick) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.expireTick = expireTick;
		}
	}

	/** 接收端最近活跃的来源列表（用于判定单源追踪 vs 多源并发全向接收） */
	private final List<ActiveSenderEntry> recentSenders = new ArrayList<ActiveSenderEntry>();

	private void tickReceiver() {
		flushRecoveryBuffer();
		if(worldObj != null && !recentSenders.isEmpty()) {
			long now = worldObj.getTotalWorldTime();
			java.util.Iterator<ActiveSenderEntry> it = recentSenders.iterator();
			while(it.hasNext()) {
				if(it.next().expireTick < now) {
					it.remove();
				}
			}
			updateReceiverAimMode();
		} else if(hasActiveSender || omniReceiveMode) {
			hasActiveSender = false;
			omniReceiveMode = false;
			syncState();
		}
		if(state != STATE_IDLE) {
			setState(STATE_IDLE);
		}
		if(!preferredSenders.isEmpty() && (worldObj.getTotalWorldTime() % 100L == 0L)) {
			pruneStalePreferredSenders();
		}
	}

	private void pruneStalePreferredSenders() {
		if(worldObj == null || preferredSenders.isEmpty()) return;
		boolean removed = false;
		for(int i = preferredSenders.size() - 1; i >= 0; i--) {
			int[] p = preferredSenders.get(i);
			if(!worldObj.blockExists(p[0], p[1], p[2])) continue;
			TileEntity te = worldObj.getTileEntity(p[0], p[1], p[2]);
			boolean valid = (te instanceof TileEntityAtomicProbe)
					&& !((TileEntityAtomicProbe) te).isReceiver
					&& ((TileEntityAtomicProbe) te).isBoundTo(xCoord, yCoord, zCoord);
			if(!valid) {
				preferredSenders.remove(i);
				removed = true;
			}
		}
		if(removed) {
			markDirty();
			syncState();
		}
	}

	/**
	 * 方案一 + 方案A：
	 * - 仅 1 个活跃来源时，接收端云台精准对准该来源；
	 * - >= 2 个不同来源并发投送时，切回全向接收姿态（垂直朝外并在镜头正上方升起全向汇聚球），避免多对一左右乱窜与侧面穿模。
	 */
	private void updateReceiverAimMode() {
		int activeCount = recentSenders.size();
		if(activeCount == 1) {
			ActiveSenderEntry only = recentSenders.get(0);
			boolean changed = !hasActiveSender || omniReceiveMode
					|| activeSenderX != only.x || activeSenderY != only.y || activeSenderZ != only.z;
			hasActiveSender = true;
			omniReceiveMode = false;
			activeSenderX = only.x;
			activeSenderY = only.y;
			activeSenderZ = only.z;
			if(changed) syncState();
		} else if(activeCount >= 2) {
			boolean changed = hasActiveSender || !omniReceiveMode;
			hasActiveSender = false;
			omniReceiveMode = true;
			if(changed) syncState();
		} else {
			if(hasActiveSender || omniReceiveMode) {
				hasActiveSender = false;
				omniReceiveMode = false;
				syncState();
			}
		}
	}

	private void tickSender() {
		flushRecoveryBuffer();
		if(targets.isEmpty()) {
			clearActivePlan();
			setState(STATE_UNBOUND);
			return;
		}

		if(lockHoldTicks > 0 && state != STATE_ALIGNING && state != STATE_FIRING) {
			lockHoldTicks--;
			if(lockHoldTicks == 0) {
				hasActiveTarget = false;
				beamHoldTicks = 0;
				syncState();
			}
		}
		if(beamHoldTicks > 0 && state != STATE_FIRING) {
			beamHoldTicks--;
			if(beamHoldTicks == 0) {
				syncState();
			}
		}

		// 初次启动或切换目标时：同步云台平滑转向动画，等待对准完成再正式发射搬运
		if(state == STATE_ALIGNING) {
			TileEntityAtomicProbe receiver = getLoadedReceiver(activeTargetX, activeTargetY, activeTargetZ);
			if(receiver == null || pendingSample == null || pendingCount <= 0) {
				clearActivePlan();
				setState(STATE_IDLE);
				return;
			}
			int hold = Math.max(50, pollInterval + 30);
			lockHoldTicks = hold;
			notifyReceiverHop(receiver, activeRouteRelays, hold);
			alignTicks--;
			if(alignTicks <= 0) {
				DeliveryRelayNetwork.RouteResult route = getCachedRoute(receiver);
				if(route == null) {
					clearActivePlan();
					setState(getRouteFailureState(receiver));
					pollTimer = (pollInterval == 1) ? 0 : 20;
					return;
				}
				int room = receiver.computeAcceptRoom(pendingSample, pendingCount);
				if(room <= 0 || (pendingExact && room < pendingCount)) {
					clearActivePlan();
					setState(STATE_TARGET_FULL);
					pollTimer = (pollInterval == 1) ? 0 : pollInterval;
					return;
				}
				this.state = STATE_FIRING;
				executeDirectTransfer(receiver);
				syncState();
			}
			return;
		}

		// 1t 极速档：零退避、零延迟；其他档位空闲时每 4t 错峰极轻量判空，一旦有货立刻唤醒直发
		if(pollInterval > 1 && pollTimer > 0) {
			pollTimer--;
			if(hostWasEmpty && (((worldObj.getTotalWorldTime() + ((xCoord * 31L) ^ (yCoord * 17L) ^ zCoord)) & 3L) == 0L)) {
				if(hostHasAnyItem()) {
					hostWasEmpty = false;
					pollTimer = 0;
					backoffTicks = 0;
				} else {
					return;
				}
			} else {
				return;
			}
		}

		// 清理已被拆除或原位重放（UID 变化）的失效目标
		if(pruneStaleTargets() && targets.isEmpty()) {
			clearActivePlan();
			setState(STATE_UNBOUND);
			return;
		}

		// 源容器为空时跳过所有路由/目标/过滤重扫描，交由上方 4t 错峰快检监听新物品入箱
		if(!hostHasAnyItem()) {
			boolean hadBeam = beamHoldTicks > 0;
			beamHoldTicks = 0;
			hostWasEmpty = true;
			backoffTicks = 0;
			pollTimer = (pollInterval == 1) ? 0 : Math.max(20, pollInterval);
			setState(STATE_IDLE);
			if(hadBeam) syncState();
			return;
		}
		hostWasEmpty = false;

		int count = targets.size();
		if(rrIndex >= count) rrIndex = 0;
		int startIdx = roundRobin ? rrIndex : 0;

		byte failReason = STATE_IDLE;
		boolean foundAnyWork = false;
		boolean hasReachableTarget = false;

		for(int step = 0; step < count; step++) {
			int idx = (startIdx + step) % count;
			int[] pos = targets.get(idx);
			TileEntityAtomicProbe receiver = getLoadedReceiver(pos[0], pos[1], pos[2]);
			if(receiver == null) {
				if(failReason == STATE_IDLE) failReason = STATE_UNBOUND;
				continue;
			}

			DeliveryRelayNetwork.RouteResult route = getCachedRoute(receiver);
			if(route == null) {
				if(failReason == STATE_IDLE) {
					failReason = getRouteFailureState(receiver);
				}
				continue;
			}

			hasReachableTarget = true;
			if(receiver.isSenderBlockedByHigherPriority(this)) continue;
			TransferPlan plan = planTransferTo(receiver);
			if(plan == null) continue;

			boolean sameTargetLocked = (lockHoldTicks > 0 && hasActiveTarget
					&& activeTargetX == pos[0] && activeTargetY == pos[1] && activeTargetZ == pos[2]
					&& isSameRelayList(activeRouteRelays, route.relayCoords));
			boolean routeChanged = !hasActiveTarget
					|| activeTargetX != pos[0] || activeTargetY != pos[1] || activeTargetZ != pos[2]
					|| !isSameRelayList(activeRouteRelays, route.relayCoords);

			hasActiveTarget = true;
			activeTargetX = pos[0];
			activeTargetY = pos[1];
			activeTargetZ = pos[2];
			activeRouteRelays.clear();
			for(int[] rc : route.relayCoords) {
				activeRouteRelays.add(new int[] { rc[0], rc[1], rc[2] });
			}
			activeTargetListIdx = idx;
			pendingSample = plan.sample;
			pendingCount = plan.count;
			pendingExact = plan.exact;

			int hold = Math.max(50, pollInterval + 30);
			lockHoldTicks = hold;
			backoffTicks = 0;
			notifyReceiverHop(receiver, activeRouteRelays, hold);

			if(sameTargetLocked) {
				boolean stateChanged = (this.state != STATE_FIRING);
				this.state = STATE_FIRING;
				executeDirectTransfer(receiver);
				if(stateChanged || routeChanged) {
					syncState();
				}
			} else {
				// 初次启动或换目标：给云台 5t（0.25s）平滑转头时间，与动画同步发货
				alignTicks = 5;
				boolean stateChanged = (this.state != STATE_ALIGNING);
				this.state = STATE_ALIGNING;
				if(stateChanged || routeChanged) {
					syncState();
				}
			}
			foundAnyWork = true;
			break;
		}

		if(!foundAnyWork) {
			boolean hadBeam = beamHoldTicks > 0;
			beamHoldTicks = 0;
			if(pollInterval == 1) {
				// 1t 极速模式不做退避休眠
				backoffTicks = 0;
				pollTimer = 0;
			} else {
				backoffTicks = Math.min(40, backoffTicks + 10);
				pollTimer = pollInterval + backoffTicks;
			}
			// 某个目标不可达不代表整机没有可用路径。
			setState(hasReachableTarget ? STATE_TARGET_FULL : failReason);
			if(hadBeam) syncState();
		}
	}

	private byte getRouteFailureState(TileEntityAtomicProbe receiver) {
		return getDistanceTo(receiver) <= Math.min(getMaxRange(), DeliveryRelayNetwork.HOP_RANGE)
				? STATE_BLIND_SPOT : STATE_OUT_OF_RANGE;
	}

	private DeliveryRelayNetwork.RouteResult getCachedRoute(TileEntityAtomicProbe receiver) {
		int ver = DeliveryRelayNetwork.getVersion(worldObj);
		ForgeDirection facing = getFacing();
		if(ver != cachedNetVersion || facing != cachedRouteFacing) {
			routeCache.clear();
			cachedNetVersion = ver;
			cachedRouteFacing = facing;
		}
		String key = receiver.xCoord + "," + receiver.yCoord + "," + receiver.zCoord + "," + receiver.getFacing().ordinal();
		if(routeCache.containsKey(key)) {
			return routeCache.get(key);
		}
		DeliveryRelayNetwork.RouteResult res = DeliveryRelayNetwork.findRoute(this, receiver);
		routeCache.put(key, res);
		return res;
	}

	private void notifyReceiverHop(TileEntityAtomicProbe receiver, List<int[]> relays, int hold) {
		if(relays != null && !relays.isEmpty()) {
			int[] last = relays.get(relays.size() - 1);
			receiver.notifyActiveSender(last[0], last[1], last[2], hold);
		} else {
			receiver.notifyActiveSender(xCoord, yCoord, zCoord, hold);
		}
	}

	private static boolean isSameRelayList(List<int[]> a, List<int[]> b) {
		if(a.size() != b.size()) return false;
		for(int i = 0; i < a.size(); i++) {
			int[] pa = a.get(i), pb = b.get(i);
			if(pa[0] != pb[0] || pa[1] != pb[1] || pa[2] != pb[2]) return false;
		}
		return true;
	}

	private void clearActivePlan() {
		pendingSample = null;
		pendingCount = 0;
		pendingExact = false;
		activeTargetListIdx = -1;
	}

	/** 将退回失败的余量写入持久恢复缓冲（按精确 Item+meta+NBT 合并，不丢任何标签与数量）。 */
	private void storeInRecoveryBuffer(ItemStack stack) {
		if(stack == null || stack.stackSize <= 0) return;
		ItemStack copy = stack.copy();
		int max = Math.max(1, copy.getMaxStackSize());
		for(int i = 0; i < recoveryBuffer.size() && copy.stackSize > 0; i++) {
			ItemStack exist = recoveryBuffer.get(i);
			if(exist != null && areItemStacksMergeable(exist, copy) && exist.stackSize < max) {
				int add = Math.min(copy.stackSize, max - exist.stackSize);
				exist.stackSize += add;
				copy.stackSize -= add;
			}
		}
		while(copy.stackSize > 0) {
			int put = Math.min(copy.stackSize, max);
			ItemStack chunk = copy.copy();
			chunk.stackSize = put;
			recoveryBuffer.add(chunk);
			copy.stackSize -= put;
		}
	}

	/** 优先把持久恢复缓冲中的滞留物品归还源容器；源容器只出不进/已满时再尝试发往可达且允许接收的绑定目标。 */
	public void flushRecoveryBuffer() {
		if(recoveryBuffer.isEmpty()) return;
		boolean changed = false;
		for(int i = 0; i < recoveryBuffer.size(); ) {
			ItemStack buf = recoveryBuffer.get(i);
			if(buf == null || buf.stackSize <= 0) {
				recoveryBuffer.remove(i);
				changed = true;
				continue;
			}
			int before = buf.stackSize;
			ItemStack rem = insertIntoHost(buf);
			if(rem != null && rem.stackSize > 0 && !isReceiver && !targets.isEmpty() && worldObj != null) {
				for(int t = 0; t < targets.size() && rem != null && rem.stackSize > 0; t++) {
					int[] pos = targets.get(t);
					TileEntityAtomicProbe receiver = getLoadedReceiver(pos[0], pos[1], pos[2]);
					if(receiver == null) continue;
					if(!this.acceptsFilter(rem) || !receiver.acceptsFilter(rem)) continue;
					if(getCachedRoute(receiver) == null) continue;
					int room = receiver.computeAcceptRoom(rem, rem.stackSize);
					if(room <= 0) continue;
					ItemStack toSend = rem.splitStack(Math.min(room, rem.stackSize));
					ItemStack left = receiver.insertIntoHost(toSend);
					if(left != null && left.stackSize > 0) {
						if(rem.stackSize <= 0) {
							rem = left;
						} else {
							rem.stackSize += left.stackSize;
						}
					}
				}
			}
			if(rem == null || rem.stackSize <= 0) {
				recoveryBuffer.remove(i);
				changed = true;
			} else {
				if(rem.stackSize != before) {
					recoveryBuffer.set(i, rem);
					changed = true;
				}
				i++;
			}
		}
		if(changed) {
			markDirty();
		}
	}

	/** 探头方块被拆除时把持久恢复缓冲中的滞留物品全部掉落到地面，杜绝丢货。 */
	public void dropRecoveryBuffer(net.minecraft.world.World world, int x, int y, int z) {
		if(world == null || world.isRemote || recoveryBuffer.isEmpty()) return;
		for(int i = 0; i < recoveryBuffer.size(); i++) {
			ItemStack st = recoveryBuffer.get(i);
			if(st == null || st.stackSize <= 0) continue;
			net.minecraft.entity.item.EntityItem ent = new net.minecraft.entity.item.EntityItem(
					world, x + 0.5D, y + 0.5D, z + 0.5D, st.copy());
			world.spawnEntityInWorld(ent);
		}
		recoveryBuffer.clear();
		markDirty();
	}

	/** 同一 tick 内直接从发送端宿主容器搬运至接收端宿主容器（支持最多 4 组 = 256 个分堆搬运，无音效，绝不吞货）。 */
	private void executeDirectTransfer(TileEntityAtomicProbe receiver) {
		boolean movedAny = false;
		if(pendingSample != null && pendingCount > 0) {
			int avail = countExtractableInHost(pendingSample);
			int room = receiver.computeAcceptRoom(pendingSample, pendingCount);
			int actual = Math.min(pendingCount, Math.min(avail, room));

			boolean ok = actual > 0 && (!pendingExact || actual >= pendingCount);
			if(ok) {
				List<ItemStack> stacks = extractMultiFromHost(pendingSample, actual);
				for(ItemStack s : stacks) {
					if(s == null || s.stackSize <= 0) continue;
					int sentCount = s.stackSize;
					ItemStack leftover = receiver.insertIntoHost(s);
					int remCount = (leftover != null && leftover.stackSize > 0) ? leftover.stackSize : 0;
					if(remCount < sentCount) {
						movedAny = true;
					}
					if(remCount > 0) {
						ItemStack unreturned = insertIntoHost(leftover);
						if(unreturned != null && unreturned.stackSize > 0) {
							storeInRecoveryBuffer(unreturned);
							markDirty();
						}
					}
				}
				if(movedAny && roundRobin && !targets.isEmpty() && activeTargetListIdx >= 0) {
					rrIndex = (activeTargetListIdx + 1) % targets.size();
				}
			}
		}
		beamHoldTicks = movedAny ? Math.max(16, pollInterval + 10) : 0;
		clearActivePlan();
		// 1t 极速档 pollTimer 置 0 实现严格每 1 tick 传输；其他档位保持原性能节拍
		pollTimer = (pollInterval == 1) ? 0 : pollInterval;
		if(!movedAny) {
			setState(STATE_IDLE);
		}
	}

	private TileEntityAtomicProbe getLoadedReceiver(int rx, int ry, int rz) {
		if(!worldObj.blockExists(rx, ry, rz)) return null;
		TileEntity te = worldObj.getTileEntity(rx, ry, rz);
		if(!(te instanceof TileEntityAtomicProbe)) return null;
		TileEntityAtomicProbe probe = (TileEntityAtomicProbe) te;
		return probe.isReceiver ? probe : null;
	}

	// ==================== 传输规划 ====================

	private static class TransferPlan {
		final ItemStack sample;
		final int count;
		final boolean exact;
		TransferPlan(ItemStack sample, int count, boolean exact) {
			this.sample = sample;
			this.count = count;
			this.exact = exact;
		}
	}

	private TransferPlan planTransferTo(TileEntityAtomicProbe receiver) {
		IInventory host = getHostInventory();
		if(host == null) return null;

		int pulseCap = Math.max(1, Math.min(HARD_MAX_SEND, maxSendPerPulse));

		if(batchMode) {
			int sideOnHost = getFacing().ordinal();
			IInventory second = getSecondChest(host);
			for(int i = 0; i < filters.length; i++) {
				ItemStack f = filters[i];
				if(f == null || f.stackSize <= 0) continue;
				int req = Math.min(pulseCap, f.stackSize);
				// 按过滤规则扫描源容器中实际可抽取的具体物品样本（精确按 Item+meta+NBT 统计、预留与抽取）
				TransferPlan batchPlan = planBatchForFilter(host, second, sideOnHost, receiver, f, req);
				if(batchPlan != null) {
					return batchPlan;
				}
			}
			return null;
		}

		int sideOnHost = getFacing().ordinal();
		TransferPlan p = planFromSingle(host, sideOnHost, receiver, pulseCap);
		if(p != null) return p;

		IInventory second = getSecondChest(host);
		if(second != null) {
			return planFromSingle(second, sideOnHost, receiver, pulseCap);
		}
		return null;
	}

	private TransferPlan planBatchForFilter(IInventory first, IInventory second, int sideOnHost,
			TileEntityAtomicProbe receiver, ItemStack filter, int req) {
		List<ItemStack> seen = new ArrayList<ItemStack>();
		TransferPlan p = planBatchFromSingle(first, sideOnHost, receiver, filter, req, seen);
		if(p != null) return p;
		if(second != null) {
			return planBatchFromSingle(second, sideOnHost, receiver, filter, req, seen);
		}
		return null;
	}

	private TransferPlan planBatchFromSingle(IInventory inv, int sideOnHost, TileEntityAtomicProbe receiver,
			ItemStack filter, int req, List<ItemStack> seen) {
		int[] slots = getSlotsForSide(inv, sideOnHost);
		boolean isSided = inv instanceof ISidedInventory;

		for(int slot : slots) {
			ItemStack stack = inv.getStackInSlot(slot);
			if(stack == null || stack.stackSize <= 0) continue;
			if(isSided && !((ISidedInventory) inv).canExtractItem(slot, stack, sideOnHost)) continue;
			if(!matchesFilterEntry(stack, filter)) continue;
			if(!receiver.acceptsFilter(stack)) continue;

			boolean dup = false;
			for(int k = 0; k < seen.size(); k++) {
				if(areItemStacksMergeable(seen.get(k), stack)) {
					dup = true;
					break;
				}
			}
			if(dup) continue;
			ItemStack candidate = stack.copy();
			candidate.stackSize = 1;
			seen.add(candidate);

			int avail = countExtractableInHost(candidate);
			if(avail < req) continue;
			int room = receiver.computeAcceptRoom(candidate, req);
			if(room < req) continue;
			return new TransferPlan(candidate, req, true);
		}
		return null;
	}

	private TransferPlan planFromSingle(IInventory inv, int sideOnHost, TileEntityAtomicProbe receiver, int pulseCap) {
		int[] slots = getSlotsForSide(inv, sideOnHost);
		boolean isSided = inv instanceof ISidedInventory;

		for(int slot : slots) {
			ItemStack stack = inv.getStackInSlot(slot);
			if(stack == null || stack.stackSize <= 0) continue;
			if(isSided && !((ISidedInventory) inv).canExtractItem(slot, stack, sideOnHost)) continue;
			if(!this.acceptsFilter(stack) || !receiver.acceptsFilter(stack)) continue;

			int avail = countExtractableInHost(stack);
			if(sendThreshold > 0) {
				if(avail < sendThreshold) continue;
				int req = Math.min(pulseCap, sendThreshold);
				int room = receiver.computeAcceptRoom(stack, req);
				if(room < req) continue;
				return new TransferPlan(stack.copy(), req, true);
			} else {
				int maxTake = Math.min(pulseCap, avail);
				int room = receiver.computeAcceptRoom(stack, maxTake);
				if(room <= 0) continue;
				return new TransferPlan(stack.copy(), room, false);
			}
		}
		return null;
	}

	// ==================== 宿主容器读写 ====================

	/** 极轻量源容器判空：扫到首个非空槽位即返回，不拷贝 ItemStack、不查过滤与对端。 */
	private boolean hostHasAnyItem() {
		IInventory inv = getHostInventory();
		if(inv == null) return false;
		if(singleInventoryHasAnyItem(inv)) return true;
		IInventory second = getSecondChest(inv);
		return second != null && singleInventoryHasAnyItem(second);
	}

	private static boolean singleInventoryHasAnyItem(IInventory inv) {
		int size = inv.getSizeInventory();
		for(int i = 0; i < size; i++) {
			ItemStack s = inv.getStackInSlot(i);
			if(s != null && s.stackSize > 0) return true;
		}
		return false;
	}

	private IInventory getHostInventory() {
		if(worldObj == null) return null;
		ForgeDirection attach = getAttachDir();
		int hx = xCoord + attach.offsetX;
		int hy = yCoord + attach.offsetY;
		int hz = zCoord + attach.offsetZ;
		if(!worldObj.blockExists(hx, hy, hz)) return null;
		TileEntity te = worldObj.getTileEntity(hx, hy, hz);
		if(te instanceof TileEntityAtomicProbe) return null;
		return (te instanceof IInventory) ? (IInventory) te : null;
	}

	private IInventory getSecondChest(IInventory primary) {
		if(!(primary instanceof TileEntityChest) || worldObj == null) return null;
		TileEntityChest c = (TileEntityChest) primary;
		// 仅在 4 个水平邻格均已加载时才查双箱，避免区块边界处的箱子强拉相邻未加载区块
		if(!worldObj.blockExists(c.xCoord - 1, c.yCoord, c.zCoord)
				|| !worldObj.blockExists(c.xCoord + 1, c.yCoord, c.zCoord)
				|| !worldObj.blockExists(c.xCoord, c.yCoord, c.zCoord - 1)
				|| !worldObj.blockExists(c.xCoord, c.yCoord, c.zCoord + 1)) {
			return null;
		}
		c.checkForAdjacentChests();
		if(c.adjacentChestXNeg != null) return c.adjacentChestXNeg;
		if(c.adjacentChestXPos != null) return c.adjacentChestXPos;
		if(c.adjacentChestZNeg != null) return c.adjacentChestZNeg;
		if(c.adjacentChestZPos != null) return c.adjacentChestZPos;
		return null;
	}

	private static int[] getSlotsForSide(IInventory inv, int sideOnHost) {
		if(inv instanceof ISidedInventory) {
			return ((ISidedInventory) inv).getAccessibleSlotsFromSide(sideOnHost);
		}
		int[] slots = new int[inv.getSizeInventory()];
		for(int i = 0; i < slots.length; i++) slots[i] = i;
		return slots;
	}

	public boolean acceptsFilter(ItemStack stack) {
		if(stack == null) return false;
		boolean hasAny = false;
		boolean matched = false;
		for(int i = 0; i < filters.length; i++) {
			if(filters[i] != null) {
				hasAny = true;
				if(matchesFilterEntry(stack, filters[i])) {
					matched = true;
					break;
				}
			}
		}
		if(!matched && !nbtFilters.isEmpty()) {
			hasAny = true;
			for(int i = 0; i < nbtFilters.size(); i++) {
				ItemStack nf = nbtFilters.get(i);
				if(nf != null && matchesFilterEntry(stack, nf)) {
					matched = true;
					break;
				}
			}
		}
		if(!hasAny) return true;
		return whitelist ? matched : !matched;
	}

	/** 按当前探头的 Meta / NBT / 矿辞 开关判定候选物品是否命中一条过滤样本。 */
	public boolean matchesFilterEntry(ItemStack candidate, ItemStack filter) {
		if(candidate == null || filter == null) return false;
		if(matchOreDict && sharesOreDict(candidate, filter)) {
			return true;
		}
		if(candidate.getItem() != filter.getItem()) return false;
		if(matchMeta && candidate.getItemDamage() != filter.getItemDamage()) return false;
		if(matchNbt && !ItemStack.areItemStackTagsEqual(candidate, filter)) return false;
		return true;
	}

	public static boolean sharesOreDict(ItemStack a, ItemStack b) {
		if(a == null || b == null) return false;
		int[] idsA = OreDictionary.getOreIDs(a);
		if(idsA == null || idsA.length == 0) return false;
		int[] idsB = OreDictionary.getOreIDs(b);
		if(idsB == null || idsB.length == 0) return false;
		for(int i = 0; i < idsA.length; i++) {
			for(int j = 0; j < idsB.length; j++) {
				if(idsA[i] == idsB[j]) return true;
			}
		}
		return false;
	}

	/** 内部过滤库精确去重键（始终按 物品 + Meta + NBT 区分，避免同名不同子类型互相覆盖）。 */
	public static boolean sameFilterIdentity(ItemStack a, ItemStack b) {
		if(a == null || b == null) return false;
		return a.getItem() == b.getItem()
				&& a.getItemDamage() == b.getItemDamage()
				&& ItemStack.areItemStackTagsEqual(a, b);
	}

	public boolean containsNbtFilter(ItemStack sample) {
		if(sample == null) return false;
		for(int i = 0; i < nbtFilters.size(); i++) {
			if(sameFilterIdentity(nbtFilters.get(i), sample)) return true;
		}
		return false;
	}

	public boolean toggleNbtFilter(ItemStack sample) {
		if(sample == null) return false;
		for(int i = 0; i < nbtFilters.size(); i++) {
			if(sameFilterIdentity(nbtFilters.get(i), sample)) {
				nbtFilters.remove(i);
				return true;
			}
		}
		if(nbtFilters.size() >= MAX_NBT_FILTERS) return false;
		ItemStack copy = sample.copy();
		copy.stackSize = 1;
		nbtFilters.add(copy);
		return true;
	}

	public boolean addNbtFilterIfAbsent(ItemStack sample) {
		if(sample == null || containsNbtFilter(sample) || nbtFilters.size() >= MAX_NBT_FILTERS) return false;
		ItemStack copy = sample.copy();
		copy.stackSize = 1;
		nbtFilters.add(copy);
		return true;
	}

	private int countExtractableInHost(ItemStack sample) {
		IInventory inv = getHostInventory();
		if(inv == null) return 0;
		int sideOnHost = getFacing().ordinal();
		int total = countExtractableSingle(inv, sideOnHost, sample);
		IInventory second = getSecondChest(inv);
		if(second != null) total += countExtractableSingle(second, sideOnHost, sample);
		return total;
	}

	private static int countExtractableSingle(IInventory inv, int sideOnHost, ItemStack sample) {
		int[] slots = getSlotsForSide(inv, sideOnHost);
		boolean isSided = inv instanceof ISidedInventory;
		int total = 0;
		for(int slot : slots) {
			ItemStack s = inv.getStackInSlot(slot);
			if(s == null || s.stackSize <= 0) continue;
			if(isSided && !((ISidedInventory) inv).canExtractItem(slot, s, sideOnHost)) continue;
			if(areItemsSameType(s, sample)) total += s.stackSize;
		}
		return total;
	}

	private ItemStack findFirstExtractableMatching(ItemStack sample) {
		IInventory inv = getHostInventory();
		if(inv == null) return null;
		int sideOnHost = getFacing().ordinal();
		ItemStack res = findFirstInSingle(inv, sideOnHost, sample);
		if(res != null) return res;
		IInventory second = getSecondChest(inv);
		return second != null ? findFirstInSingle(second, sideOnHost, sample) : null;
	}

	private static ItemStack findFirstInSingle(IInventory inv, int sideOnHost, ItemStack sample) {
		int[] slots = getSlotsForSide(inv, sideOnHost);
		boolean isSided = inv instanceof ISidedInventory;
		for(int slot : slots) {
			ItemStack s = inv.getStackInSlot(slot);
			if(s == null || s.stackSize <= 0) continue;
			if(isSided && !((ISidedInventory) inv).canExtractItem(slot, s, sideOnHost)) continue;
			if(areItemsSameType(s, sample)) return s.copy();
		}
		return null;
	}

	/** 从宿主容器提取最多 amount 个同类物品（支持 >64 跨多堆提取，最高 4 组）。 */
	private List<ItemStack> extractMultiFromHost(ItemStack sample, int amount) {
		List<ItemStack> out = new ArrayList<ItemStack>();
		IInventory inv = getHostInventory();
		if(inv == null || amount <= 0) return out;
		int sideOnHost = getFacing().ordinal();
		int rem = extractMultiSingle(inv, sideOnHost, sample, amount, out);
		if(rem > 0) {
			IInventory second = getSecondChest(inv);
			if(second != null) extractMultiSingle(second, sideOnHost, sample, rem, out);
		}
		return out;
	}

	private static int extractMultiSingle(IInventory inv, int sideOnHost, ItemStack sample, int need, List<ItemStack> out) {
		if(need <= 0) return 0;
		int[] slots = getSlotsForSide(inv, sideOnHost);
		boolean isSided = inv instanceof ISidedInventory;
		boolean dirty = false;
		for(int slot : slots) {
			if(need <= 0) break;
			ItemStack s = inv.getStackInSlot(slot);
			if(s == null || s.stackSize <= 0) continue;
			if(isSided && !((ISidedInventory) inv).canExtractItem(slot, s, sideOnHost)) continue;
			if(!areItemsSameType(s, sample)) continue;
			int take = Math.min(need, s.stackSize);
			ItemStack part = inv.decrStackSize(slot, take);
			if(part != null && part.stackSize > 0) {
				out.add(part);
				need -= part.stackSize;
				dirty = true;
			}
		}
		if(dirty) inv.markDirty();
		return need;
	}

	public int computeAcceptRoom(ItemStack sample, int requested) {
		if(sample == null || requested <= 0) return 0;
		IInventory host = getHostInventory();
		if(host == null) return 0;

		int cap = requested;
		int effectiveLimit = getEffectiveStockLimit(sample);
		if(effectiveLimit > 0) {
			int existing = countInHost(sample);
			cap = Math.min(cap, Math.max(0, effectiveLimit - existing));
			if(cap <= 0) return 0;
		}

		int sideOnHost = getFacing().ordinal();
		int space = computeInsertSpaceSingle(host, sideOnHost, sample, cap);
		if(space < cap) {
			IInventory second = getSecondChest(host);
			if(second != null) {
				space += computeInsertSpaceSingle(second, sideOnHost, sample, cap - space);
			}
		}
		return Math.min(cap, space);
	}

	/** 接收端上限模式开启时，按过滤槽中匹配样本的堆叠数作为该物品的库存上限（未开启则无上限）。 */
	private int getEffectiveStockLimit(ItemStack sample) {
		if(!isReceiver || !batchMode) return 0;
		for(int i = 0; i < filters.length; i++) {
			ItemStack f = filters[i];
			if(f != null && f.stackSize > 0 && matchesFilterEntry(sample, f)) {
				return f.stackSize;
			}
		}
		return 0;
	}

	private static int computeInsertSpaceSingle(IInventory inv, int sideOnHost, ItemStack sample, int maxNeeded) {
		int[] slots = getSlotsForSide(inv, sideOnHost);
		boolean isSided = inv instanceof ISidedInventory;
		int invLimit = inv.getInventoryStackLimit();
		int space = 0;

		for(int slot : slots) {
			if(space >= maxNeeded) break;
			if(!inv.isItemValidForSlot(slot, sample)) continue;
			if(isSided && !((ISidedInventory) inv).canInsertItem(slot, sample, sideOnHost)) continue;
			ItemStack existing = inv.getStackInSlot(slot);
			if(existing == null) {
				space += Math.min(sample.getMaxStackSize(), invLimit);
			} else if(areItemStacksMergeable(existing, sample)) {
				int max = Math.min(existing.getMaxStackSize(), invLimit);
				if(existing.stackSize < max) space += (max - existing.stackSize);
			}
		}
		return Math.min(maxNeeded, space);
	}

	private int countInHost(ItemStack sample) {
		IInventory inv = getHostInventory();
		if(inv == null) return 0;
		int total = countInSingleInventory(inv, sample);
		IInventory second = getSecondChest(inv);
		if(second != null) total += countInSingleInventory(second, sample);
		return total;
	}

	private static int countInSingleInventory(IInventory inv, ItemStack sample) {
		int count = 0;
		int size = inv.getSizeInventory();
		for(int i = 0; i < size; i++) {
			ItemStack s = inv.getStackInSlot(i);
			if(s != null && areItemsSameType(s, sample)) count += s.stackSize;
		}
		return count;
	}

	public ItemStack insertIntoHost(ItemStack stack) {
		IInventory host = getHostInventory();
		if(host == null || stack == null) return stack;
		int sideOnHost = getFacing().ordinal();
		ItemStack rem = insertIntoSingle(host, sideOnHost, stack.copy());
		if(rem == null || rem.stackSize <= 0) return null;
		IInventory second = getSecondChest(host);
		if(second != null) rem = insertIntoSingle(second, sideOnHost, rem);
		return (rem == null || rem.stackSize <= 0) ? null : rem;
	}

	private static ItemStack insertIntoSingle(IInventory inv, int sideOnHost, ItemStack stack) {
		int[] slots = getSlotsForSide(inv, sideOnHost);
		boolean isSided = inv instanceof ISidedInventory;
		int invLimit = inv.getInventoryStackLimit();
		boolean dirty = false;

		for(int slot : slots) {
			if(stack.stackSize <= 0) break;
			if(!inv.isItemValidForSlot(slot, stack)) continue;
			if(isSided && !((ISidedInventory) inv).canInsertItem(slot, stack, sideOnHost)) continue;
			ItemStack existing = inv.getStackInSlot(slot);
			if(existing != null && areItemStacksMergeable(existing, stack)) {
				int max = Math.min(existing.getMaxStackSize(), invLimit);
				int move = Math.min(stack.stackSize, max - existing.stackSize);
				if(move > 0) {
					existing.stackSize += move;
					stack.stackSize -= move;
					dirty = true;
				}
			}
		}

		for(int slot : slots) {
			if(stack.stackSize <= 0) break;
			if(!inv.isItemValidForSlot(slot, stack)) continue;
			if(isSided && !((ISidedInventory) inv).canInsertItem(slot, stack, sideOnHost)) continue;
			if(inv.getStackInSlot(slot) == null) {
				int max = Math.min(stack.getMaxStackSize(), invLimit);
				int move = Math.min(stack.stackSize, max);
				inv.setInventorySlotContents(slot, stack.splitStack(move));
				dirty = true;
			}
		}

		if(dirty) inv.markDirty();
		return stack.stackSize > 0 ? stack : null;
	}

	private static boolean areItemsSameType(ItemStack a, ItemStack b) {
		return areItemStacksMergeable(a, b);
	}

	private static boolean areItemStacksMergeable(ItemStack a, ItemStack b) {
		if(a == null || b == null) return false;
		return a.getItem() == b.getItem()
				&& a.getItemDamage() == b.getItemDamage()
				&& ItemStack.areItemStackTagsEqual(a, b);
	}

	// ==================== 角度与距离 ====================

	public void notifyActiveSender(int sx, int sy, int sz, int timeout) {
		if(worldObj == null || worldObj.isRemote) return;
		long now = worldObj.getTotalWorldTime();
		long expire = now + Math.max(40, timeout);

		boolean found = false;
		java.util.Iterator<ActiveSenderEntry> it = recentSenders.iterator();
		while(it.hasNext()) {
			ActiveSenderEntry e = it.next();
			if(e.x == sx && e.y == sy && e.z == sz) {
				e.expireTick = expire;
				found = true;
			} else if(e.expireTick < now) {
				it.remove();
			}
		}
		if(!found) {
			recentSenders.add(new ActiveSenderEntry(sx, sy, sz, expire));
		}
		updateReceiverAimMode();
	}

	public double getDistanceTo(TileEntityAtomicProbe other) {
		double dx = other.xCoord - this.xCoord;
		double dy = other.yCoord - this.yCoord;
		double dz = other.zCoord - this.zCoord;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	public boolean isInFieldOfView(TileEntityAtomicProbe other) {
		return isPointInFieldOfView(other.getLensWorldPos());
	}

	public boolean isPointInFieldOfView(Vec3 targetPos) {
		Vec3 a = this.getLensWorldPos();
		Vec3 dir = Vec3.createVectorHelper(targetPos.xCoord - a.xCoord, targetPos.yCoord - a.yCoord, targetPos.zCoord - a.zCoord).normalize();
		ForgeDirection f = getFacing();
		double dot = dir.xCoord * f.offsetX + dir.yCoord * f.offsetY + dir.zCoord * f.offsetZ;
		return dot >= -0.20D;
	}

	// ==================== 客户端云台平滑追踪 ====================

	private void updateClientGimbal() {
		prevYaw = yaw;
		prevPitch = pitch;

		if(lockHoldTicks > 0 && state != STATE_ALIGNING && state != STATE_FIRING) {
			lockHoldTicks--;
		}
		if(beamHoldTicks > 0 && state != STATE_FIRING) {
			beamHoldTicks--;
		}

		float targetYaw = 0F;
		float targetPitch = 0F;
		boolean hasAim = false;
		double tx = 0, ty = 0, tz = 0;

		if(!isReceiver && hasActiveTarget && (state == STATE_ALIGNING || state == STATE_FIRING || lockHoldTicks > 0)) {
			hasAim = true;
			// 有中继路径时对准第一跳节点核心，否则直连对准接收端
			if(!activeRouteRelays.isEmpty()) {
				int[] first = activeRouteRelays.get(0);
				TileEntity te = worldObj.blockExists(first[0], first[1], first[2])
						? worldObj.getTileEntity(first[0], first[1], first[2]) : null;
				if(te instanceof TileEntityDeliveryRelay) {
					Vec3 p = ((TileEntityDeliveryRelay) te).getCoreWorldPos();
					tx = p.xCoord; ty = p.yCoord; tz = p.zCoord;
				} else {
					tx = first[0] + 0.5D; ty = first[1] + 0.5D; tz = first[2] + 0.5D;
				}
			} else {
				TileEntity te = worldObj.blockExists(activeTargetX, activeTargetY, activeTargetZ)
						? worldObj.getTileEntity(activeTargetX, activeTargetY, activeTargetZ) : null;
				if(te instanceof TileEntityAtomicProbe) {
					Vec3 p = ((TileEntityAtomicProbe) te).getBeamEndpointWorldPos();
					tx = p.xCoord; ty = p.yCoord; tz = p.zCoord;
				} else {
					tx = activeTargetX + 0.5D; ty = activeTargetY + 0.5D; tz = activeTargetZ + 0.5D;
				}
			}
		} else if(isReceiver && hasActiveSender) {
			hasAim = true;
			TileEntity te = worldObj.blockExists(activeSenderX, activeSenderY, activeSenderZ)
					? worldObj.getTileEntity(activeSenderX, activeSenderY, activeSenderZ) : null;
			if(te instanceof TileEntityDeliveryRelay) {
				Vec3 p = ((TileEntityDeliveryRelay) te).getCoreWorldPos();
				tx = p.xCoord; ty = p.yCoord; tz = p.zCoord;
			} else if(te instanceof TileEntityAtomicProbe) {
				Vec3 p = ((TileEntityAtomicProbe) te).getLensWorldPos();
				tx = p.xCoord; ty = p.yCoord; tz = p.zCoord;
			} else {
				tx = activeSenderX + 0.5D; ty = activeSenderY + 0.5D; tz = activeSenderZ + 0.5D;
			}
		}

		if(hasAim) {
			Vec3 src = getLensWorldPos();
			double wx = tx - src.xCoord;
			double wy = ty - src.yCoord;
			double wz = tz - src.zCoord;
			double len = Math.sqrt(wx * wx + wy * wy + wz * wz);
			if(len > 1e-4) {
				wx /= len; wy /= len; wz /= len;
				double[] local = worldDirToLocal(wx, wy, wz, getFacing());
				double lx = local[0], ly = local[1], lz = local[2];
				targetYaw = (float) Math.toDegrees(Math.atan2(lx, lz));
				double horiz = Math.sqrt(lx * lx + lz * lz);
				targetPitch = (float) Math.toDegrees(Math.atan2(horiz, Math.max(-0.2D, ly)));
				if(targetPitch > 95F) targetPitch = 95F;
			}
		}

		float dy = wrapDegrees(targetYaw - yaw);
		float dp = targetPitch - pitch;
		// 平滑机械云台伺服：对准/投送期间 32°/t（与 5t 对准延迟匹配），回正 18°/t
		float maxStep = (state == STATE_ALIGNING || state == STATE_FIRING || hasAim) ? 32F : 18F;
		yaw = wrapDegrees(yaw + clamp(dy, -maxStep, maxStep));
		pitch += clamp(dp, -maxStep, maxStep);
		clientAligned = hasAim
				&& Math.abs(wrapDegrees(targetYaw - yaw)) <= 4.0F
				&& Math.abs(targetPitch - pitch) <= 4.0F;
	}

	public static double[] worldDirToLocal(double wx, double wy, double wz, ForgeDirection facing) {
		switch(facing) {
			case UP:    return new double[] {  wx,  wy,  wz };
			case DOWN:  return new double[] {  wx, -wy, -wz };
			case SOUTH: return new double[] {  wx,  wz, -wy };
			case NORTH: return new double[] { -wx, -wz, -wy };
			case EAST:  return new double[] { -wz,  wx, -wy };
			case WEST:  return new double[] {  wz, -wx, -wy };
			default:    return new double[] {  wx,  wy,  wz };
		}
	}

	private static float wrapDegrees(float deg) {
		deg %= 360F;
		if(deg >= 180F) deg -= 360F;
		if(deg < -180F) deg += 360F;
		return deg;
	}

	private static float clamp(float v, float min, float max) {
		return Math.max(min, Math.min(max, v));
	}

	// ==================== 多目标绑定与 GUI 控制 ====================

	public long getProbeUid() {
		if(probeUid == 0L) {
			long v = java.util.UUID.randomUUID().getMostSignificantBits() ^ System.nanoTime();
			probeUid = (v == 0L) ? 1L : v;
			markDirty();
		}
		return probeUid;
	}

	private boolean pruneStaleTargets() {
		if(worldObj == null || targets.isEmpty()) return false;
		boolean removedAny = false;
		for(int i = targets.size() - 1; i >= 0; i--) {
			int[] p = targets.get(i);
			if(!worldObj.blockExists(p[0], p[1], p[2])) continue;
			TileEntity te = worldObj.getTileEntity(p[0], p[1], p[2]);
			long expectedUid = i < targetUids.size() ? targetUids.get(i) : 0L;
			boolean stale = !(te instanceof TileEntityAtomicProbe)
					|| (expectedUid != 0L && ((TileEntityAtomicProbe) te).getProbeUid() != expectedUid);
			if(stale) {
				targets.remove(i);
				if(i < targetUids.size()) targetUids.remove(i);
				if(hasActiveTarget && activeTargetX == p[0] && activeTargetY == p[1] && activeTargetZ == p[2]) {
					hasActiveTarget = false;
					lockHoldTicks = 0;
					clearActivePlan();
				}
				removedAny = true;
			}
		}
		if(removedAny) {
			if(targets.isEmpty() && !isReceiver) setState(STATE_UNBOUND);
			markDirty();
			syncState();
		}
		return removedAny;
	}

	/** 探头方块被破坏时调用：立刻断开当前世界所有已加载发送端指向该坐标的连接。 */
	@SuppressWarnings("unchecked")
	public static void unlinkBrokenProbe(net.minecraft.world.World world, int x, int y, int z) {
		if(world == null || world.isRemote) return;
		List<TileEntity> loaded = new ArrayList<TileEntity>(world.loadedTileEntityList);
		for(TileEntity te : loaded) {
			if(te instanceof TileEntityAtomicProbe) {
				TileEntityAtomicProbe sender = (TileEntityAtomicProbe) te;
				if(sender.isBoundTo(x, y, z)) {
					sender.removeTarget(x, y, z);
				}
			}
		}
	}

	public int getTargetIndex(int tx, int ty, int tz) {
		for(int i = 0; i < targets.size(); i++) {
			int[] p = targets.get(i);
			if(p[0] == tx && p[1] == ty && p[2] == tz) return i;
		}
		return -1;
	}

	public int getPreferredSenderIndex(int sx, int sy, int sz) {
		for(int i = 0; i < preferredSenders.size(); i++) {
			int[] p = preferredSenders.get(i);
			if(p[0] == sx && p[1] == sy && p[2] == sz) return i;
		}
		return -1;
	}

	public void ensurePreferredSender(int sx, int sy, int sz) {
		if(getPreferredSenderIndex(sx, sy, sz) >= 0) return;
		preferredSenders.add(new int[] { sx, sy, sz });
		markDirty();
		syncState();
	}

	public void removePreferredSender(int sx, int sy, int sz) {
		int idx = getPreferredSenderIndex(sx, sy, sz);
		if(idx >= 0) {
			preferredSenders.remove(idx);
			markDirty();
			syncState();
		}
	}

	public boolean moveTarget(int tx, int ty, int tz, int delta) {
		int idx = getTargetIndex(tx, ty, tz);
		if(idx < 0) return false;
		int dst = idx + delta;
		if(dst < 0 || dst >= targets.size()) return false;
		int[] tmpPos = targets.get(idx);
		targets.set(idx, targets.get(dst));
		targets.set(dst, tmpPos);
		while(targetUids.size() < targets.size()) targetUids.add(0L);
		long tmpUid = targetUids.get(idx);
		targetUids.set(idx, targetUids.get(dst));
		targetUids.set(dst, tmpUid);
		markDirty();
		syncState();
		return true;
	}

	public boolean movePreferredSender(int sx, int sy, int sz, int delta) {
		ensurePreferredSender(sx, sy, sz);
		int idx = getPreferredSenderIndex(sx, sy, sz);
		if(idx < 0) return false;
		int dst = idx + delta;
		if(dst < 0 || dst >= preferredSenders.size()) return false;
		int[] tmp = preferredSenders.get(idx);
		preferredSenders.set(idx, preferredSenders.get(dst));
		preferredSenders.set(dst, tmp);
		markDirty();
		syncState();
		return true;
	}

	/**
	 * 接收端优先级调度：若存在排在 {@code sender} 之前（更靠上）的已连接发送端且其当前可达并有货发往本接收端，
	 * 则让当前发送端本 tick 礼让，实现「谁在上面就优先收谁的」；若上位无货/离线，则下位自动补位不卡死。
	 */
	public boolean isSenderBlockedByHigherPriority(TileEntityAtomicProbe sender) {
		if(!isReceiver || sender == null || worldObj == null || checkingPriority) return false;
		int myIdx = getPreferredSenderIndex(sender.xCoord, sender.yCoord, sender.zCoord);
		if(myIdx < 0) {
			ensurePreferredSender(sender.xCoord, sender.yCoord, sender.zCoord);
			myIdx = getPreferredSenderIndex(sender.xCoord, sender.yCoord, sender.zCoord);
		}
		if(myIdx <= 0) return false;
		checkingPriority = true;
		try {
			for(int i = 0; i < myIdx; i++) {
				int[] sp = preferredSenders.get(i);
				if(!worldObj.blockExists(sp[0], sp[1], sp[2])) continue;
				TileEntity te = worldObj.getTileEntity(sp[0], sp[1], sp[2]);
				if(!(te instanceof TileEntityAtomicProbe)) continue;
				TileEntityAtomicProbe higher = (TileEntityAtomicProbe) te;
				if(higher == sender || higher.isReceiver) continue;
				if(!higher.isBoundTo(xCoord, yCoord, zCoord)) continue;
				if(higher.getCachedRoute(this) == null) continue;
				if(higher.planTransferTo(this) != null) {
					return true;
				}
			}
		} finally {
			checkingPriority = false;
		}
		return false;
	}

	public boolean isBoundTo(int tx, int ty, int tz) {
		return getTargetIndex(tx, ty, tz) >= 0;
	}

	public boolean addTarget(int tx, int ty, int tz) {
		if(isBoundTo(tx, ty, tz) || targets.size() >= MAX_TARGETS) return false;
		this.isReceiver = false;
		long uid = 0L;
		if(worldObj != null && worldObj.blockExists(tx, ty, tz)) {
			TileEntity te = worldObj.getTileEntity(tx, ty, tz);
			if(te instanceof TileEntityAtomicProbe) {
				TileEntityAtomicProbe recv = (TileEntityAtomicProbe) te;
				uid = recv.getProbeUid();
				recv.ensurePreferredSender(xCoord, yCoord, zCoord);
			}
		}
		targets.add(new int[] { tx, ty, tz });
		targetUids.add(uid);
		this.pollTimer = 0;
		this.backoffTicks = 0;
		setState(STATE_IDLE);
		markDirty();
		syncState();
		return true;
	}

	public boolean removeTarget(int tx, int ty, int tz) {
		for(int i = 0; i < targets.size(); i++) {
			int[] p = targets.get(i);
			if(p[0] == tx && p[1] == ty && p[2] == tz) {
				targets.remove(i);
				if(i < targetUids.size()) targetUids.remove(i);
				if(worldObj != null && worldObj.blockExists(tx, ty, tz)) {
					TileEntity te = worldObj.getTileEntity(tx, ty, tz);
					if(te instanceof TileEntityAtomicProbe) {
						((TileEntityAtomicProbe) te).removePreferredSender(xCoord, yCoord, zCoord);
					}
				}
				if(hasActiveTarget && activeTargetX == tx && activeTargetY == ty && activeTargetZ == tz) {
					hasActiveTarget = false;
					lockHoldTicks = 0;
					clearActivePlan();
				}
				if(targets.isEmpty() && !isReceiver) setState(STATE_UNBOUND);
				markDirty();
				syncState();
				return true;
			}
		}
		return false;
	}

	public void clearTargets() {
		if(worldObj != null) {
			for(int[] p : targets) {
				if(worldObj.blockExists(p[0], p[1], p[2])) {
					TileEntity te = worldObj.getTileEntity(p[0], p[1], p[2]);
					if(te instanceof TileEntityAtomicProbe) {
						((TileEntityAtomicProbe) te).removePreferredSender(xCoord, yCoord, zCoord);
					}
				}
			}
		}
		targets.clear();
		targetUids.clear();
		hasActiveTarget = false;
		lockHoldTicks = 0;
		rrIndex = 0;
		clearActivePlan();
		if(!isReceiver) setState(STATE_UNBOUND);
		markDirty();
		syncState();
	}

	private void setState(byte newState) {
		if(this.state != newState) {
			this.state = newState;
			syncState();
		}
	}

	public void syncState() {
		if(worldObj != null && !worldObj.isRemote) {
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
		}
	}

	@Override
	public boolean hasPermission(EntityPlayer player) {
		return player.getDistanceSq(xCoord + 0.5D, yCoord + 0.5D, zCoord + 0.5D) <= 64.0D;
	}

	@Override
	public void receiveControl(EntityPlayer player, NBTTagCompound data) {
		if(data.hasKey("setName")) {
			String s = data.getString("setName");
			if(s.length() > 24) s = s.substring(0, 24);
			this.probeName = s.trim();
		}
		if(data.hasKey("toggleMode")) {
			this.isReceiver = !this.isReceiver;
			this.hasActiveSender = false;
			this.hasActiveTarget = false;
			this.lockHoldTicks = 0;
			this.fireTicks = 0;
			clearActivePlan();
			this.state = isReceiver ? STATE_IDLE : (targets.isEmpty() ? STATE_UNBOUND : STATE_IDLE);
			autoPopulateFiltersFromHost(true);
		}
		if(data.hasKey("toggleWhitelist")) {
			this.whitelist = !this.whitelist;
			this.filtersAutoPopulated = false;
		}
		if(data.hasKey("toggleMatchMeta")) {
			this.matchMeta = !this.matchMeta;
		}
		if(data.hasKey("toggleMatchNbt")) {
			this.matchNbt = !this.matchNbt;
		}
		if(data.hasKey("toggleMatchOreDict")) {
			this.matchOreDict = !this.matchOreDict;
		}
		if(data.hasKey("toggleBatchMode")) {
			this.batchMode = !this.batchMode;
		}
		if(data.hasKey("toggleRoundRobin")) {
			this.roundRobin = !this.roundRobin;
		}
		if(data.hasKey("cyclePoll")) {
			int next = POLL_PRESETS[0];
			for(int i = 0; i < POLL_PRESETS.length; i++) {
				if(POLL_PRESETS[i] == pollInterval) {
					next = POLL_PRESETS[(i + 1) % POLL_PRESETS.length];
					break;
				}
			}
			this.pollInterval = next;
			this.pollTimer = Math.min(this.pollTimer, this.pollInterval);
		}
		if(data.hasKey("setLimitValue")) {
			int val = Math.max(0, Math.min(65536, data.getInteger("setLimitValue")));
			if(this.isReceiver) {
				this.stockLimit = val;
			} else {
				this.sendThreshold = val;
			}
		}
		if(data.hasKey("setMaxSend")) {
			this.maxSendPerPulse = Math.max(1, Math.min(HARD_MAX_SEND, data.getInteger("setMaxSend")));
		}
		if(data.hasKey("unbind")) {
			clearTargets();
			return;
		}
		// GUI 连接管理页直接勾选/取消连接某个指定探头（即使目标在未加载区块，也允许发送端直接断开旧绑定）
		if(data.hasKey("toggleLinkX")) {
			int lx = data.getInteger("toggleLinkX");
			int ly = data.getInteger("toggleLinkY");
			int lz = data.getInteger("toggleLinkZ");
			if(!this.isReceiver && this.isBoundTo(lx, ly, lz)) {
				this.removeTarget(lx, ly, lz);
			} else if(worldObj.blockExists(lx, ly, lz)) {
				TileEntity otherTe = worldObj.getTileEntity(lx, ly, lz);
				if(otherTe instanceof TileEntityAtomicProbe && otherTe != this) {
					TileEntityAtomicProbe other = (TileEntityAtomicProbe) otherTe;
					if(!this.isReceiver && other.isReceiver) {
						this.addTarget(lx, ly, lz);
					} else if(this.isReceiver && !other.isReceiver) {
						if(other.isBoundTo(xCoord, yCoord, zCoord)) other.removeTarget(xCoord, yCoord, zCoord);
						else other.addTarget(xCoord, yCoord, zCoord);
					}
				}
			}
		}
		// 调整已连接对端的优先级顺序（发送端调 targets，接收端调 preferredSenders；谁在上面就优先发/收谁）
		if(data.hasKey("moveLinkX")) {
			int mx = data.getInteger("moveLinkX");
			int my = data.getInteger("moveLinkY");
			int mz = data.getInteger("moveLinkZ");
			int dir = data.getInteger("moveDir");
			if(dir != 0) {
				if(!this.isReceiver) {
					this.moveTarget(mx, my, mz, dir < 0 ? -1 : 1);
				} else {
					this.movePreferredSender(mx, my, mz, dir < 0 ? -1 : 1);
				}
			}
		}
		// 内部 NBT 过滤库：单项勾选/取消、批量全选、批量反选、清空
		if(data.hasKey("toggleNbtFilter")) {
			ItemStack sample = ItemStack.loadItemStackFromNBT(data.getCompoundTag("toggleNbtFilter"));
			if(sample != null) {
				toggleNbtFilter(sample);
				filtersAutoPopulated = false;
			}
		}
		if(data.hasKey("batchAddNbtFilters")) {
			NBTTagList list = data.getTagList("batchAddNbtFilters", 10);
			for(int i = 0; i < list.tagCount(); i++) {
				ItemStack sample = ItemStack.loadItemStackFromNBT(list.getCompoundTagAt(i));
				if(sample != null) addNbtFilterIfAbsent(sample);
			}
			filtersAutoPopulated = false;
		}
		if(data.hasKey("batchToggleNbtFilters")) {
			NBTTagList list = data.getTagList("batchToggleNbtFilters", 10);
			for(int i = 0; i < list.tagCount(); i++) {
				ItemStack sample = ItemStack.loadItemStackFromNBT(list.getCompoundTagAt(i));
				if(sample != null) toggleNbtFilter(sample);
			}
			filtersAutoPopulated = false;
		}
		if(data.hasKey("clearAllFilters")) {
			for(int i = 0; i < filters.length; i++) filters[i] = null;
			nbtFilters.clear();
			filtersAutoPopulated = false;
		} else if(data.hasKey("clearNbtFilters")) {
			nbtFilters.clear();
			filtersAutoPopulated = false;
		}
		if(data.hasKey("setFilterSlot")) {
			int idx = data.getInteger("setFilterSlot");
			if(idx >= 0 && idx < filters.length) {
				if(data.hasKey("filterCount")) {
					if(filters[idx] != null) {
						int c = Math.max(1, Math.min(HARD_MAX_SEND, data.getInteger("filterCount")));
						filters[idx].stackSize = c;
					}
				} else if(data.hasKey("filterItem")) {
					ItemStack sample = ItemStack.loadItemStackFromNBT(data.getCompoundTag("filterItem"));
					if(sample != null) {
						sample.stackSize = Math.max(1, Math.min(HARD_MAX_SEND, sample.stackSize));
					}
					filters[idx] = sample;
				} else {
					filters[idx] = null;
				}
				filtersAutoPopulated = false;
			}
		}
		markDirty();
		syncState();
	}

	// ==================== 渲染包围盒 & NBT ====================

	@Override
	public AxisAlignedBB getRenderBoundingBox() {
		if(!isReceiver && hasActiveTarget && (state == STATE_FIRING || beamHoldTicks > 0)) {
			int minX = Math.min(xCoord, activeTargetX);
			int minY = Math.min(yCoord, activeTargetY);
			int minZ = Math.min(zCoord, activeTargetZ);
			int maxX = Math.max(xCoord, activeTargetX);
			int maxY = Math.max(yCoord, activeTargetY);
			int maxZ = Math.max(zCoord, activeTargetZ);
			for(int[] r : activeRouteRelays) {
				if(r[0] < minX) minX = r[0];
				if(r[1] < minY) minY = r[1];
				if(r[2] < minZ) minZ = r[2];
				if(r[0] > maxX) maxX = r[0];
				if(r[1] > maxY) maxY = r[1];
				if(r[2] > maxZ) maxZ = r[2];
			}
			return AxisAlignedBB.getBoundingBox(minX - 1, minY - 1, minZ - 1, maxX + 2, maxY + 2, maxZ + 2);
		}
		return AxisAlignedBB.getBoundingBox(xCoord, yCoord, zCoord, xCoord + 1, yCoord + 1, zCoord + 1);
	}

	@Override
	public boolean shouldRenderInPass(int pass) {
		return pass == 0 || pass == 1;
	}

	@Override
	public double getMaxRenderDistanceSquared() {
		return 160.0D * 160.0D;
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		writeStateNBT(nbt);
		if(!recoveryBuffer.isEmpty()) {
			NBTTagList rbList = new NBTTagList();
			for(int i = 0; i < recoveryBuffer.size(); i++) {
				ItemStack st = recoveryBuffer.get(i);
				if(st != null && st.stackSize > 0) {
					NBTTagCompound tag = new NBTTagCompound();
					st.writeToNBT(tag);
					rbList.appendTag(tag);
				}
			}
			if(rbList.tagCount() > 0) {
				nbt.setTag("recoveryBuffer", rbList);
			}
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		readStateNBT(nbt);
		recoveryBuffer.clear();
		if(nbt.hasKey("recoveryBuffer", 9)) {
			NBTTagList rbList = nbt.getTagList("recoveryBuffer", 10);
			for(int i = 0; i < rbList.tagCount(); i++) {
				ItemStack st = ItemStack.loadItemStackFromNBT(rbList.getCompoundTagAt(i));
				if(st != null && st.stackSize > 0) {
					recoveryBuffer.add(st);
				}
			}
		}
	}

	private void writeStateNBT(NBTTagCompound nbt) {
		if(probeUid != 0L) nbt.setLong("probeUid", probeUid);
		nbt.setString("probeName", probeName == null ? "" : probeName);
		nbt.setBoolean("isReceiver", isReceiver);
		nbt.setInteger("pollInterval", pollInterval);
		nbt.setInteger("sendThreshold", sendThreshold);
		nbt.setInteger("maxSendPerPulse", maxSendPerPulse);
		nbt.setInteger("stockLimit", stockLimit);
		nbt.setBoolean("whitelist", whitelist);
		nbt.setBoolean("filtersAutoPopulated", filtersAutoPopulated);
		nbt.setBoolean("matchMeta", matchMeta);
		nbt.setBoolean("matchNbt", matchNbt);
		nbt.setBoolean("matchOreDict", matchOreDict);
		nbt.setBoolean("batchMode", batchMode);
		nbt.setBoolean("roundRobin", roundRobin);
		nbt.setInteger("rrIndex", rrIndex);

		nbt.setBoolean("hasActiveTarget", hasActiveTarget);
		nbt.setInteger("activeTargetX", activeTargetX);
		nbt.setInteger("activeTargetY", activeTargetY);
		nbt.setInteger("activeTargetZ", activeTargetZ);

		nbt.setByte("state", state);
		nbt.setInteger("fireTicks", fireTicks);
		nbt.setInteger("lockHoldTicks", lockHoldTicks);
		nbt.setInteger("beamHoldTicks", beamHoldTicks);
		nbt.setBoolean("hasActiveSender", hasActiveSender);
		nbt.setBoolean("omniReceiveMode", omniReceiveMode);
		nbt.setInteger("activeSenderX", activeSenderX);
		nbt.setInteger("activeSenderY", activeSenderY);
		nbt.setInteger("activeSenderZ", activeSenderZ);

		NBTTagList tList = new NBTTagList();
		for(int i = 0; i < targets.size(); i++) {
			int[] p = targets.get(i);
			NBTTagCompound tTag = new NBTTagCompound();
			tTag.setInteger("x", p[0]);
			tTag.setInteger("y", p[1]);
			tTag.setInteger("z", p[2]);
			long uid = i < targetUids.size() ? targetUids.get(i) : 0L;
			if(uid != 0L) tTag.setLong("uid", uid);
			tList.appendTag(tTag);
		}
		nbt.setTag("targets", tList);

		NBTTagList rList = new NBTTagList();
		for(int[] r : activeRouteRelays) {
			NBTTagCompound rTag = new NBTTagCompound();
			rTag.setInteger("x", r[0]);
			rTag.setInteger("y", r[1]);
			rTag.setInteger("z", r[2]);
			rList.appendTag(rTag);
		}
		nbt.setTag("activeRelays", rList);

		NBTTagList fList = new NBTTagList();
		for(int i = 0; i < filters.length; i++) {
			if(filters[i] != null) {
				NBTTagCompound fTag = new NBTTagCompound();
				fTag.setByte("slot", (byte) i);
				filters[i].writeToNBT(fTag);
				fList.appendTag(fTag);
			}
		}
		NBTTagList psList = new NBTTagList();
		for(int i = 0; i < preferredSenders.size(); i++) {
			int[] p = preferredSenders.get(i);
			NBTTagCompound pTag = new NBTTagCompound();
			pTag.setInteger("x", p[0]);
			pTag.setInteger("y", p[1]);
			pTag.setInteger("z", p[2]);
			psList.appendTag(pTag);
		}
		nbt.setTag("preferredSenders", psList);

		NBTTagList nfList = new NBTTagList();
		for(int i = 0; i < nbtFilters.size(); i++) {
			ItemStack nf = nbtFilters.get(i);
			if(nf != null) {
				NBTTagCompound nfTag = new NBTTagCompound();
				nf.writeToNBT(nfTag);
				nfList.appendTag(nfTag);
			}
		}
		nbt.setTag("nbtFilters", nfList);

		nbt.setTag("filters", fList);
	}

	private void readStateNBT(NBTTagCompound nbt) {
		probeUid = nbt.getLong("probeUid");
		probeName = nbt.getString("probeName");
		isReceiver = nbt.getBoolean("isReceiver");
		pollInterval = nbt.hasKey("pollInterval") ? Math.max(1, nbt.getInteger("pollInterval")) : 20;
		sendThreshold = Math.max(0, nbt.getInteger("sendThreshold"));
		maxSendPerPulse = nbt.hasKey("maxSendPerPulse")
				? Math.max(1, Math.min(HARD_MAX_SEND, nbt.getInteger("maxSendPerPulse")))
				: DEFAULT_MAX_SEND;
		stockLimit = Math.max(0, nbt.getInteger("stockLimit"));
		whitelist = !nbt.hasKey("whitelist") || nbt.getBoolean("whitelist");
		filtersAutoPopulated = nbt.getBoolean("filtersAutoPopulated");
		matchMeta = !nbt.hasKey("matchMeta") || nbt.getBoolean("matchMeta");
		matchNbt = nbt.getBoolean("matchNbt");
		matchOreDict = nbt.getBoolean("matchOreDict");
		batchMode = nbt.getBoolean("batchMode");
		roundRobin = nbt.getBoolean("roundRobin");
		rrIndex = Math.max(0, nbt.getInteger("rrIndex"));

		hasActiveTarget = nbt.getBoolean("hasActiveTarget");
		activeTargetX = nbt.getInteger("activeTargetX");
		activeTargetY = nbt.getInteger("activeTargetY");
		activeTargetZ = nbt.getInteger("activeTargetZ");

		state = nbt.getByte("state");
		fireTicks = nbt.getInteger("fireTicks");
		lockHoldTicks = nbt.getInteger("lockHoldTicks");
		beamHoldTicks = nbt.getInteger("beamHoldTicks");
		hasActiveSender = nbt.getBoolean("hasActiveSender");
		omniReceiveMode = nbt.getBoolean("omniReceiveMode");
		activeSenderX = nbt.getInteger("activeSenderX");
		activeSenderY = nbt.getInteger("activeSenderY");
		activeSenderZ = nbt.getInteger("activeSenderZ");

		targets.clear();
		targetUids.clear();
		NBTTagList tList = nbt.getTagList("targets", 10);
		for(int i = 0; i < tList.tagCount(); i++) {
			NBTTagCompound tTag = tList.getCompoundTagAt(i);
			targets.add(new int[] { tTag.getInteger("x"), tTag.getInteger("y"), tTag.getInteger("z") });
			targetUids.add(tTag.getLong("uid"));
		}

		activeRouteRelays.clear();
		NBTTagList rList = nbt.getTagList("activeRelays", 10);
		for(int i = 0; i < rList.tagCount(); i++) {
			NBTTagCompound rTag = rList.getCompoundTagAt(i);
			activeRouteRelays.add(new int[] { rTag.getInteger("x"), rTag.getInteger("y"), rTag.getInteger("z") });
		}

		preferredSenders.clear();
		NBTTagList psList = nbt.getTagList("preferredSenders", 10);
		for(int i = 0; i < psList.tagCount(); i++) {
			NBTTagCompound pTag = psList.getCompoundTagAt(i);
			preferredSenders.add(new int[] { pTag.getInteger("x"), pTag.getInteger("y"), pTag.getInteger("z") });
		}

		nbtFilters.clear();
		NBTTagList nfList = nbt.getTagList("nbtFilters", 10);
		for(int i = 0; i < nfList.tagCount() && nbtFilters.size() < MAX_NBT_FILTERS; i++) {
			ItemStack nf = ItemStack.loadItemStackFromNBT(nfList.getCompoundTagAt(i));
			if(nf != null) {
				nf.stackSize = 1;
				nbtFilters.add(nf);
			}
		}

		for(int i = 0; i < filters.length; i++) filters[i] = null;
		NBTTagList fList = nbt.getTagList("filters", 10);
		for(int i = 0; i < fList.tagCount(); i++) {
			NBTTagCompound fTag = fList.getCompoundTagAt(i);
			int slot = fTag.getByte("slot") & 0xFF;
			if(slot < filters.length) {
				filters[slot] = ItemStack.loadItemStackFromNBT(fTag);
			}
		}
	}

	@Override
	public Packet getDescriptionPacket() {
		NBTTagCompound nbt = new NBTTagCompound();
		writeStateNBT(nbt);
		return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, nbt);
	}

	@Override
	public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
		readStateNBT(pkt.func_148857_g());
	}
}
