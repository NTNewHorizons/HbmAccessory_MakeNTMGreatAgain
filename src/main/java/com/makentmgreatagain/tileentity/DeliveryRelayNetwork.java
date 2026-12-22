package com.makentmgreatagain.tileentity;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.event.world.ChunkEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 投送中继节点网络（按 World 实例隔离，区分服务端/客户端，版本号驱动缓存，零常驻寻路开销）。
 *
 * <p>节点加载时自动注册，卸载/拆除时自动注销并递增版本号。
 * 任意两个节点间距 ≤ 32 格即自动连通（360° 全向棱镜，无视角死角），
 * 发送端与接收端分别在 ≤ 32 格且满足自身贴面视角时接入网络，支持无限跳数叠加。</p>
 */
public final class DeliveryRelayNetwork {

	public static final double HOP_RANGE = 32.0D;
	public static final double ADV_HOP_RANGE = 128.0D;

	private static final Object LOCK = new Object();
	private static final Map<World, Set<TileEntityDeliveryRelay>> RELAYS = new WeakHashMap<World, Set<TileEntityDeliveryRelay>>();
	private static final Map<World, Integer> VERSIONS = new WeakHashMap<World, Integer>();

	private DeliveryRelayNetwork() { }

	/** 区块加载时登记中继并核验陈旧记录；区块卸载时保留服务端持久化记录以支持穿越未加载中继区传输。 */
	public static final class ChunkListener {
		@SubscribeEvent
		public void onChunkLoad(ChunkEvent.Load event) {
			World w = event.world;
			if(w != null && !w.isRemote) {
				DeliveryRelaySavedData saved = DeliveryRelaySavedData.get(w);
				if(saved != null && saved.reconcileChunk(w, event.getChunk().xPosition, event.getChunk().zPosition)) {
					bumpVersion(w);
				}
			}
			for(Object tile : event.getChunk().chunkTileEntityMap.values()) {
				if(tile instanceof TileEntityDeliveryRelay && !((TileEntityDeliveryRelay) tile).isInvalid()) {
					register((TileEntityDeliveryRelay) tile);
				}
			}
		}

		@SubscribeEvent
		public void onChunkUnload(ChunkEvent.Unload event) {
			if(event.world != null && event.world.isRemote) {
				for(Object tile : event.getChunk().chunkTileEntityMap.values()) {
					if(tile instanceof TileEntityDeliveryRelay) unregister((TileEntityDeliveryRelay) tile);
				}
			}
		}
	}

	public static void register(TileEntityDeliveryRelay relay) {
		World w = relay.getWorldObj();
		if(w == null) return;
		if(!w.isRemote) {
			DeliveryRelaySavedData saved = DeliveryRelaySavedData.get(w);
			if(saved != null && saved.putRelay(relay)) {
				bumpVersion(w);
			}
			return;
		}
		synchronized(LOCK) {
			Set<TileEntityDeliveryRelay> set = RELAYS.get(w);
			if(set == null) {
				set = new HashSet<TileEntityDeliveryRelay>();
				RELAYS.put(w, set);
			}
			if(set.add(relay)) {
				bumpVersionLocked(w);
			}
		}
	}

	public static void unregister(TileEntityDeliveryRelay relay) {
		World w = relay.getWorldObj();
		if(w == null) return;
		if(!w.isRemote) return;
		synchronized(LOCK) {
			Set<TileEntityDeliveryRelay> set = RELAYS.get(w);
			if(set != null && set.remove(relay)) {
				bumpVersionLocked(w);
			}
		}
	}

	/** 节点方块被真正破坏时调用：从维度持久化拓扑中永久移除并触发路由缓存刷新。 */
	public static void removePermanent(World w, int x, int y, int z) {
		if(w == null || w.isRemote) return;
		DeliveryRelaySavedData saved = DeliveryRelaySavedData.get(w);
		if(saved != null && saved.removeRelay(x, y, z)) {
			bumpVersion(w);
		}
	}

	private static void bumpVersion(World w) {
		synchronized(LOCK) {
			bumpVersionLocked(w);
		}
	}

	private static void bumpVersionLocked(World w) {
		Integer v = VERSIONS.get(w);
		VERSIONS.put(w, v == null ? 1 : (v + 1));
	}

	public static int getVersion(World w) {
		if(w == null) return 0;
		synchronized(LOCK) {
			Integer v = VERSIONS.get(w);
			return v == null ? 0 : v;
		}
	}

	private static List<DeliveryRelaySavedData.RelayRecord> getValidRelayRecords(World w) {
		if(w == null) return Collections.emptyList();
		if(!w.isRemote) {
			DeliveryRelaySavedData saved = DeliveryRelaySavedData.get(w);
			return saved != null ? saved.getAllRecords() : Collections.<DeliveryRelaySavedData.RelayRecord>emptyList();
		}
		List<TileEntityDeliveryRelay> snapshot;
		synchronized(LOCK) {
			Set<TileEntityDeliveryRelay> set = RELAYS.get(w);
			if(set == null || set.isEmpty()) return Collections.emptyList();
			snapshot = new ArrayList<TileEntityDeliveryRelay>(set);
		}
		List<DeliveryRelaySavedData.RelayRecord> out = new ArrayList<DeliveryRelaySavedData.RelayRecord>(snapshot.size());
		List<TileEntityDeliveryRelay> stale = null;
		for(int i = 0; i < snapshot.size(); i++) {
			TileEntityDeliveryRelay r = snapshot.get(i);
			if(r == null || r.isInvalid() || r.getWorldObj() != w || !w.blockExists(r.xCoord, r.yCoord, r.zCoord)) {
				if(stale == null) stale = new ArrayList<TileEntityDeliveryRelay>();
				stale.add(r);
			} else {
				Vec3 core = r.getCoreWorldPos();
				out.add(new DeliveryRelaySavedData.RelayRecord(
						r.xCoord, r.yCoord, r.zCoord, core.xCoord, core.yCoord, core.zCoord, r.getHopRange()));
			}
		}
		if(stale != null) {
			synchronized(LOCK) {
				Set<TileEntityDeliveryRelay> set = RELAYS.get(w);
				if(set != null) {
					boolean removedAny = false;
					for(int i = 0; i < stale.size(); i++) {
						if(set.remove(stale.get(i))) removedAny = true;
					}
					if(removedAny) bumpVersionLocked(w);
				}
			}
		}
		return out;
	}

	/** 寻路结果：中间经过的中继节点坐标列表（0 跳直连时为空列表）与总路径长度。 */
	public static class RouteResult {
		public final List<int[]> relayCoords;
		public final double totalDistance;
		public final int hops; // 1 = 直连, 2 = 经 1 个节点, ...

		public RouteResult(List<int[]> relayCoords, double totalDistance) {
			this.relayCoords = relayCoords;
			this.totalDistance = totalDistance;
			this.hops = relayCoords.size() + 1;
		}
	}

	/**
	 * 从 sender 到 receiver 的最短路径（Dijkstra）：
	 * 1) 若距离 ≤ 32 且双方视角互通，直接返回 0 跳直连；
	 * 2) 否则通过已加载中继节点自动寻路（每跳 ≤ 32 格，总距离无上限）。
	 * 返回 null 表示当前不可达。
	 */
	public static RouteResult findRoute(TileEntityAtomicProbe sender, TileEntityAtomicProbe receiver) {
		if(sender == null || receiver == null || sender.getWorldObj() != receiver.getWorldObj()) return null;
		World w = sender.getWorldObj();
		if(w == null) return null;

		double maxHop = Math.min(sender.getMaxRange(), HOP_RANGE);
		double directDist = sender.getDistanceTo(receiver);
		if(directDist <= maxHop && sender.isInFieldOfView(receiver) && receiver.isInFieldOfView(sender)) {
			return new RouteResult(Collections.<int[]>emptyList(), directDist);
		}

		List<DeliveryRelaySavedData.RelayRecord> relays = getValidRelayRecords(w);
		int n = relays.size();
		if(n == 0) return null;

		Vec3 sPos = sender.getLensWorldPos();
		Vec3 rPos = receiver.getLensWorldPos();
		Vec3[] rCenters = new Vec3[n];
		double[] rRanges = new double[n];
		for(int i = 0; i < n; i++) {
			DeliveryRelaySavedData.RelayRecord r = relays.get(i);
			rCenters[i] = r.getCoreVec();
			rRanges[i] = r.hopRange;
		}

		double[] dist = new double[n];
		int[] prev = new int[n];
		boolean[] visited = new boolean[n];
		for(int i = 0; i < n; i++) {
			dist[i] = Double.POSITIVE_INFINITY;
			prev[i] = -1;
		}

		PriorityQueue<int[]> pq = new PriorityQueue<int[]>(Math.max(4, n), new Comparator<int[]>() {
			@Override
			public int compare(int[] a, int[] b) {
				return Double.compare(dist[a[0]], dist[b[0]]);
			}
		});

		// 入口边：sender -> 满足距离（取探头与该节点中转距离之大者）与发送端视角的中继节点
		for(int i = 0; i < n; i++) {
			double d = sPos.distanceTo(rCenters[i]);
			double limit = Math.max(maxHop, rRanges[i]);
			if(d <= limit && sender.isPointInFieldOfView(rCenters[i])) {
				dist[i] = d;
				pq.add(new int[] { i });
			}
		}

		double bestTotal = Double.POSITIVE_INFINITY;
		int bestEnd = -1;

		while(!pq.isEmpty()) {
			int u = pq.poll()[0];
			if(visited[u]) continue;
			visited[u] = true;
			if(dist[u] >= bestTotal) break;

			// 检查 u -> receiver 出口边
			double toRecv = rCenters[u].distanceTo(rPos);
			double recvLimit = Math.max(maxHop, rRanges[u]);
			if(toRecv <= recvLimit && receiver.isPointInFieldOfView(rCenters[u])) {
				double total = dist[u] + toRecv;
				if(total < bestTotal) {
					bestTotal = total;
					bestEnd = u;
				}
			}

			// 节点 u -> 其他相邻节点 v（距离 ≤ 两节点中转距离之大者：普通 32 格 / 高级 128 格）
			for(int v = 0; v < n; v++) {
				if(visited[v]) continue;
				double edge = rCenters[u].distanceTo(rCenters[v]);
				double hopLimit = Math.max(rRanges[u], rRanges[v]);
				if(edge <= hopLimit) {
					double nd = dist[u] + edge;
					if(nd < dist[v]) {
						dist[v] = nd;
						prev[v] = u;
						pq.add(new int[] { v });
					}
				}
			}
		}

		if(bestEnd < 0) return null;

		List<int[]> path = new ArrayList<int[]>();
		for(int cur = bestEnd; cur >= 0; cur = prev[cur]) {
			DeliveryRelaySavedData.RelayRecord r = relays.get(cur);
			path.add(new int[] { r.x, r.y, r.z });
		}
		Collections.reverse(path);
		return new RouteResult(path, bestTotal);
	}

	/** 供 GUI 连接管理页使用：搜出当前探头直连或经中继网可达的所有对端探头（含超出客户端视距的已绑定目标）。 */
	public static class ReachablePeer {
		public final TileEntityAtomicProbe peer; // 超出客户端视距时可为 null
		public final int x, y, z;
		public final String label;
		public final double distance;
		public final int relayCount; // 0 = 直连，-1 = 无可用路径或超视距未加载
		public final boolean reachable;
		public final boolean remoteUnloaded;

		public ReachablePeer(TileEntityAtomicProbe peer, double distance, int relayCount, boolean reachable) {
			this.peer = peer;
			this.x = peer.xCoord;
			this.y = peer.yCoord;
			this.z = peer.zCoord;
			this.label = peer.getDisplayLabel();
			this.distance = distance;
			this.relayCount = relayCount;
			this.reachable = reachable;
			this.remoteUnloaded = false;
		}

		public ReachablePeer(int x, int y, int z, double distance) {
			this.peer = null;
			this.x = x;
			this.y = y;
			this.z = z;
			this.label = "(" + x + "," + y + "," + z + ")";
			this.distance = distance;
			this.relayCount = -1;
			this.reachable = true;
			this.remoteUnloaded = true;
		}
	}

	@SuppressWarnings("unchecked")
	public static List<ReachablePeer> findReachablePeers(TileEntityAtomicProbe self) {
		List<ReachablePeer> out = new ArrayList<ReachablePeer>();
		if(self == null || self.getWorldObj() == null) return out;
		World w = self.getWorldObj();
		Set<String> seenCoords = new HashSet<String>();

		List<TileEntity> loaded = new ArrayList<TileEntity>(w.loadedTileEntityList);
		for(TileEntity te : loaded) {
			if(!(te instanceof TileEntityAtomicProbe) || te == self) continue;
			TileEntityAtomicProbe other = (TileEntityAtomicProbe) te;
			if(other.isReceiver == self.isReceiver) continue;

			TileEntityAtomicProbe s = self.isReceiver ? other : self;
			TileEntityAtomicProbe r = self.isReceiver ? self : other;
			RouteResult route = findRoute(s, r);
			if(route != null) {
				out.add(new ReachablePeer(other, route.totalDistance, route.relayCoords.size(), true));
				seenCoords.add(other.xCoord + "," + other.yCoord + "," + other.zCoord);
			} else if(self.getDistanceTo(other) <= self.getMaxRange() || (!self.isReceiver && self.isBoundTo(other.xCoord, other.yCoord, other.zCoord))) {
				out.add(new ReachablePeer(other, self.getDistanceTo(other), -1, false));
				seenCoords.add(other.xCoord + "," + other.yCoord + "," + other.zCoord);
			}
		}

		// 补录超出客户端视距但已绑定的远端目标（方便在 GUI 中查看、调整优先级或断开）
		List<int[]> boundList = self.isReceiver ? self.preferredSenders : self.targets;
		for(int i = 0; i < boundList.size(); i++) {
			int[] p = boundList.get(i);
			String key = p[0] + "," + p[1] + "," + p[2];
			if(seenCoords.contains(key)) continue;
			double dx = p[0] - self.xCoord, dy = p[1] - self.yCoord, dz = p[2] - self.zCoord;
			out.add(new ReachablePeer(p[0], p[1], p[2], Math.sqrt(dx * dx + dy * dy + dz * dz)));
			seenCoords.add(key);
		}

		Collections.sort(out, new Comparator<ReachablePeer>() {
			@Override
			public int compare(ReachablePeer a, ReachablePeer b) {
				return Double.compare(a.distance, b.distance);
			}
		});
		return out;
	}

	// ==================== 流体投送探头专用路由（共享中继网，仅与流体探头互连） ====================

	public static RouteResult findFluidRoute(TileEntityFluidProbe sender, TileEntityFluidProbe receiver) {
		if(sender == null || receiver == null || sender.getWorldObj() != receiver.getWorldObj()) return null;
		World w = sender.getWorldObj();
		if(w == null) return null;

		double maxHop = Math.min(sender.getMaxRange(), HOP_RANGE);
		double directDist = sender.getDistanceTo(receiver);
		if(directDist <= maxHop && sender.isInFieldOfView(receiver) && receiver.isInFieldOfView(sender)) {
			return new RouteResult(Collections.<int[]>emptyList(), directDist);
		}

		List<DeliveryRelaySavedData.RelayRecord> relays = getValidRelayRecords(w);
		int n = relays.size();
		if(n == 0) return null;

		Vec3 sPos = sender.getLensWorldPos();
		Vec3 rPos = receiver.getLensWorldPos();
		Vec3[] rCenters = new Vec3[n];
		double[] rRanges = new double[n];
		for(int i = 0; i < n; i++) {
			DeliveryRelaySavedData.RelayRecord r = relays.get(i);
			rCenters[i] = r.getCoreVec();
			rRanges[i] = r.hopRange;
		}

		final double[] dist = new double[n];
		int[] prev = new int[n];
		boolean[] visited = new boolean[n];
		for(int i = 0; i < n; i++) {
			dist[i] = Double.POSITIVE_INFINITY;
			prev[i] = -1;
		}

		PriorityQueue<int[]> pq = new PriorityQueue<int[]>(Math.max(4, n), new Comparator<int[]>() {
			@Override
			public int compare(int[] a, int[] b) {
				return Double.compare(dist[a[0]], dist[b[0]]);
			}
		});

		for(int i = 0; i < n; i++) {
			double d = sPos.distanceTo(rCenters[i]);
			double limit = Math.max(maxHop, rRanges[i]);
			if(d <= limit && sender.isPointInFieldOfView(rCenters[i])) {
				dist[i] = d;
				pq.add(new int[] { i });
			}
		}

		double bestTotal = Double.POSITIVE_INFINITY;
		int bestEnd = -1;

		while(!pq.isEmpty()) {
			int u = pq.poll()[0];
			if(visited[u]) continue;
			visited[u] = true;
			if(dist[u] >= bestTotal) break;

			double toRecv = rCenters[u].distanceTo(rPos);
			double recvLimit = Math.max(maxHop, rRanges[u]);
			if(toRecv <= recvLimit && receiver.isPointInFieldOfView(rCenters[u])) {
				double total = dist[u] + toRecv;
				if(total < bestTotal) {
					bestTotal = total;
					bestEnd = u;
				}
			}

			for(int v = 0; v < n; v++) {
				if(visited[v]) continue;
				double edge = rCenters[u].distanceTo(rCenters[v]);
				double hopLimit = Math.max(rRanges[u], rRanges[v]);
				if(edge <= hopLimit) {
					double nd = dist[u] + edge;
					if(nd < dist[v]) {
						dist[v] = nd;
						prev[v] = u;
						pq.add(new int[] { v });
					}
				}
			}
		}

		if(bestEnd < 0) return null;

		List<int[]> path = new ArrayList<int[]>();
		for(int cur = bestEnd; cur >= 0; cur = prev[cur]) {
			DeliveryRelaySavedData.RelayRecord r = relays.get(cur);
			path.add(new int[] { r.x, r.y, r.z });
		}
		Collections.reverse(path);
		return new RouteResult(path, bestTotal);
	}

	public static class ReachableFluidPeer {
		public final TileEntityFluidProbe peer; // 超出客户端视距时可为 null
		public final int x, y, z;
		public final String label;
		public final double distance;
		public final int relayCount;
		public final boolean reachable;
		public final boolean remoteUnloaded;

		public ReachableFluidPeer(TileEntityFluidProbe peer, double distance, int relayCount, boolean reachable) {
			this.peer = peer;
			this.x = peer.xCoord;
			this.y = peer.yCoord;
			this.z = peer.zCoord;
			this.label = peer.getDisplayLabel();
			this.distance = distance;
			this.relayCount = relayCount;
			this.reachable = reachable;
			this.remoteUnloaded = false;
		}

		public ReachableFluidPeer(int x, int y, int z, double distance) {
			this.peer = null;
			this.x = x;
			this.y = y;
			this.z = z;
			this.label = "(" + x + "," + y + "," + z + ")";
			this.distance = distance;
			this.relayCount = -1;
			this.reachable = true;
			this.remoteUnloaded = true;
		}
	}

	@SuppressWarnings("unchecked")
	public static List<ReachableFluidPeer> findReachableFluidPeers(TileEntityFluidProbe self) {
		List<ReachableFluidPeer> out = new ArrayList<ReachableFluidPeer>();
		if(self == null || self.getWorldObj() == null) return out;
		World w = self.getWorldObj();
		Set<String> seenCoords = new HashSet<String>();

		List<TileEntity> loaded = new ArrayList<TileEntity>(w.loadedTileEntityList);
		for(TileEntity te : loaded) {
			if(!(te instanceof TileEntityFluidProbe) || te == self) continue;
			TileEntityFluidProbe other = (TileEntityFluidProbe) te;
			if(other.isReceiver == self.isReceiver) continue;

			TileEntityFluidProbe s = self.isReceiver ? other : self;
			TileEntityFluidProbe r = self.isReceiver ? self : other;
			RouteResult route = findFluidRoute(s, r);
			if(route != null) {
				out.add(new ReachableFluidPeer(other, route.totalDistance, route.relayCoords.size(), true));
				seenCoords.add(other.xCoord + "," + other.yCoord + "," + other.zCoord);
			} else if(self.getDistanceTo(other) <= self.getMaxRange() || (!self.isReceiver && self.isBoundTo(other.xCoord, other.yCoord, other.zCoord))) {
				out.add(new ReachableFluidPeer(other, self.getDistanceTo(other), -1, false));
				seenCoords.add(other.xCoord + "," + other.yCoord + "," + other.zCoord);
			}
		}

		List<int[]> boundList = self.isReceiver ? self.preferredSenders : self.targets;
		for(int i = 0; i < boundList.size(); i++) {
			int[] p = boundList.get(i);
			String key = p[0] + "," + p[1] + "," + p[2];
			if(seenCoords.contains(key)) continue;
			double dx = p[0] - self.xCoord, dy = p[1] - self.yCoord, dz = p[2] - self.zCoord;
			out.add(new ReachableFluidPeer(p[0], p[1], p[2], Math.sqrt(dx * dx + dy * dy + dz * dz)));
			seenCoords.add(key);
		}

		Collections.sort(out, new Comparator<ReachableFluidPeer>() {
			@Override
			public int compare(ReachableFluidPeer a, ReachableFluidPeer b) {
				return Double.compare(a.distance, b.distance);
			}
		});
		return out;
	}
}
