package com.makentmgreatagain.gas;

import com.makentmgreatagain.tileentity.TileEntityHotGasDuct;

import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

/**
 * 余热管道稳态同步与后进服客户端初始描述包回归测试：
 * <ol>
 *   <li>验证相邻奇偶坐标管道（5×5×5 步长 5，相邻两节 x+z 奇偶必相反）在稳态去重（仅 worldTime%20==0 放行重复包）下均能触发心跳发送，不再出现奇数格永久漏发；</li>
 *   <li>验证初始区块描述包（{@link TileEntityHotGasDuct#getDescriptionPacket()} → {@link TileEntityHotGasDuct#onDataPacket}）完整还原管道数、源/汇数、开口比例与实时流场显示字段，相邻两节在第二个客户端加入瞬间显示一致。</li>
 * </ol>
 */
public final class HotGasDuctSyncTest {

	private static int passed = 0;

	public static void main(String[] args) {
		testAdjacentOddEvenDuctsBothHit20TickHeartbeat();
		testDescriptionPacketRestoresAllNetworkFields();
		System.out.println("ALL " + passed + " TESTS PASSED");
	}

	/** 模拟 TileEntityLoadedBase.networkPackNT 的稳态去重规则：重复包仅在 worldTime % 20 == 0 放行。 */
	private static int countSteadyStateSends(int x, int z, int ticks) {
		int sent = 0;
		for(long t = 0; t < ticks; t++) {
			if(TileEntityHotGasDuct.shouldSyncNetwork(false, t, x, z)) {
				boolean dedupAllows = (t % 20L == 0L);
				if(dedupAllows) {
					sent++;
				}
			}
		}
		return sent;
	}

	private static void testAdjacentOddEvenDuctsBothHit20TickHeartbeat() {
		// 相邻两节 5×5×5 余热管道：(0,64,0) x+z=0（偶）与 (5,64,0) x+z=5（奇）、(0,64,5) x+z=5（奇）
		int evenSent = countSteadyStateSends(0, 0, 60);
		int oddXSent = countSteadyStateSends(5, 0, 60);
		int oddZSent = countSteadyStateSends(0, 5, 60);

		check(evenSent == 3, "偶数坐标 60 tick 内应放行 3 次稳态心跳，实际=" + evenSent);
		check(oddXSent == 3, "奇数 X 坐标 60 tick 内应放行 3 次稳态心跳，实际=" + oddXSent);
		check(oddZSent == 3, "奇数 Z 坐标 60 tick 内应放行 3 次稳态心跳，实际=" + oddZSent);

		// 非 20 倍数 tick 仍保留奇偶交错节流（t=1 时奇数发、偶数不发；t=2 时偶数发、奇数不发）
		check(!TileEntityHotGasDuct.shouldSyncNetwork(false, 1L, 0, 0), "t=1 偶数坐标不应发");
		check(TileEntityHotGasDuct.shouldSyncNetwork(false, 1L, 5, 0), "t=1 奇数坐标应发");
		check(TileEntityHotGasDuct.shouldSyncNetwork(false, 2L, 0, 0), "t=2 偶数坐标应发");
		check(!TileEntityHotGasDuct.shouldSyncNetwork(false, 2L, 5, 0), "t=2 奇数坐标不应发");
		check(TileEntityHotGasDuct.shouldSyncNetwork(true, 1L, 0, 0), "maskChanged 时必须立即发");
		passed++;
	}

	private static TileEntityHotGasDuct makeServerDuct(int x, int z) {
		TileEntityHotGasDuct d = new TileEntityHotGasDuct();
		d.xCoord = x;
		d.yCoord = 64;
		d.zCoord = z;
		d.connMask = TileEntityHotGasDuct.BIT_E | TileEntityHotGasDuct.BIT_W;
		d.defaultAxis = 1;
		d.gasMassKg = 92.5D;
		d.gasEnergyJ = 3.2E7D;
		d.wallTempC = 315.4D;
		d.nodeFlowKgS = 412.6D;
		d.nodeTempC = 328.2D;
		d.nodeGaugeKPa = 1.425D;
		d.nodeDensity = 0.913D;
		d.openAreaFraction = 0.6667F;
		d.networkStrength = 0.6612F;
		d.networkDuctCount = 12;
		d.networkSourceCount = 2;
		d.networkSinkCount = 3;
		d.portFlowKgS[2] = 412.6D;
		d.portFlowKgS[3] = -412.6D;
		return d;
	}

	private static void testDescriptionPacketRestoresAllNetworkFields() {
		TileEntity.addMapping(TileEntityHotGasDuct.class, "mnga_hot_gas_duct");
		TileEntityHotGasDuct serverEven = makeServerDuct(0, 0);
		TileEntityHotGasDuct serverOdd = makeServerDuct(5, 0);

		S35PacketUpdateTileEntity pktEven = (S35PacketUpdateTileEntity) serverEven.getDescriptionPacket();
		S35PacketUpdateTileEntity pktOdd = (S35PacketUpdateTileEntity) serverOdd.getDescriptionPacket();

		TileEntityHotGasDuct clientEven = new TileEntityHotGasDuct();
		TileEntityHotGasDuct clientOdd = new TileEntityHotGasDuct();
		clientEven.onDataPacket(null, pktEven);
		clientOdd.onDataPacket(null, pktOdd);

		TileEntityHotGasDuct[] clients = new TileEntityHotGasDuct[] { clientEven, clientOdd };
		for(int i = 0; i < clients.length; i++) {
			TileEntityHotGasDuct c = clients[i];
			check(c.connMask == serverEven.connMask, "connMask 不一致");
			check(c.networkDuctCount == 12, "networkDuctCount 丢失，实际=" + c.networkDuctCount);
			check(c.networkSourceCount == 2, "networkSourceCount 丢失，实际=" + c.networkSourceCount);
			check(c.networkSinkCount == 3, "networkSinkCount 丢失，实际=" + c.networkSinkCount);
			check(Math.abs(c.openAreaFraction - 0.6667F) < 1e-4F, "openAreaFraction 丢失，实际=" + c.openAreaFraction);
			check(Math.abs(c.nodeFlowKgS - 412.6D) < 1e-6D, "nodeFlowKgS 丢失，实际=" + c.nodeFlowKgS);
			check(Math.abs(c.networkStrength - 0.6612F) < 1e-4F, "networkStrength 丢失，实际=" + c.networkStrength);
			check(Math.abs(c.nodeTempC - 328.2D) < 1e-6D, "nodeTempC 不一致，实际=" + c.nodeTempC);
			check(Math.abs(c.nodeGaugeKPa - 1.425D) < 1e-6D, "nodeGaugeKPa 不一致，实际=" + c.nodeGaugeKPa);
			check(Math.abs(c.nodeDensity - 0.913D) < 1e-6D, "nodeDensity 不一致，实际=" + c.nodeDensity);
			check(Math.abs(c.portFlowKgS[2] - 412.6D) < 1e-6D, "portFlowKgS[2] 丢失");
		}
		passed++;
	}

	private static void check(boolean cond, String msg) {
		if(!cond) throw new AssertionError(msg);
	}

	private HotGasDuctSyncTest() {
	}
}
