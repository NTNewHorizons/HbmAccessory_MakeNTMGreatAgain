package com.makentmgreatagain.europa;

import com.makentmgreatagain.europa.ChunkProviderEuropaLost.VolcanoHeartSnapshot;

/**
 * 火山热区快照缓存与确定性种子判定回归测试：
 * <ol>
 *   <li>验证复用快照能正确识别已加载火山核心的热区与边缘过渡带；</li>
 *   <li>验证世界无任何火山核心（空坐标数组）时仍保留服务端确定性种子火山热区判定；</li>
 *   <li>验证客户端快照（isRemote=true）只依赖已加载核心列表而不误用默认 0 种子。</li>
 * </ol>
 */
public final class VolcanoHeatZoneCacheTest {

	private static int passed = 0;

	public static void main(String[] args) {
		testLoadedHeartZones();
		testSeedFallbackPreservedWhenNoHeartsLoaded();
		testClientDoesNotUseSeedFallback();
		System.out.println("ALL " + passed + " TESTS PASSED");
	}

	private static void testLoadedHeartZones() {
		double[] hearts = new double[] { 500.5D, -300.5D };
		VolcanoHeartSnapshot snap = new VolcanoHeartSnapshot(12345L, true, hearts, 40L, 1500);
		check(snap.getHeartCount() == 1, "火山核心数量应为 1");

		// 内圈 <= 68 格：完全无雨 (0.0F)
		float fInner = ChunkProviderEuropaLost.getVolcanoRainFactor(snap, 520.5D, -300.5D);
		check(fInner == 0.0F, "内圈应为 0.0F，实际=" + fInner);
		check(ChunkProviderEuropaLost.isInVolcanoHeatZone(snap, 520.5D, -300.5D), "内圈应判为火山热区");

		// 过渡带中点 (77 格)：(77 - 68) / (86 - 68) = 0.5F < 0.55F
		float fMid = ChunkProviderEuropaLost.getVolcanoRainFactor(snap, 577.5D, -300.5D);
		check(Math.abs(fMid - 0.5F) < 1e-5F, "过渡带中点应为 0.5F，实际=" + fMid);
		check(ChunkProviderEuropaLost.isInVolcanoHeatZone(snap, 577.5D, -300.5D), "77 格应仍在热区内");

		// 外圈之外 (>86 格)：正常酸雨 (1.0F)
		float fOut = ChunkProviderEuropaLost.getVolcanoRainFactor(snap, 700.5D, -300.5D);
		check(fOut == 1.0F, "外圈外应为 1.0F，实际=" + fOut);
		check(!ChunkProviderEuropaLost.isInVolcanoHeatZone(snap, 700.5D, -300.5D), "外圈外不应判为火山热区");
		passed++;
	}

	private static void testSeedFallbackPreservedWhenNoHeartsLoaded() {
		long seed = 987654321L;
		VolcanoHeartSnapshot emptyServerSnap = new VolcanoHeartSnapshot(seed, false, new double[0], 80L, 2000);
		check(emptyServerSnap.getHeartCount() == 0, "空快照核心数应为 0");

		// 在大范围网格内至少能通过确定性种子命中自然火山热区，且出生海域原点 (0,0) 必非火山热区
		check(!ChunkProviderEuropaLost.isInVolcanoHeatZone(emptyServerSnap, 0.5D, 0.5D), "出生海域原点不应是火山热区");

		int hits = 0;
		for(int x = -1500; x <= 1500; x += 60) {
			for(int z = -1500; z <= 1500; z += 60) {
				if(ChunkProviderEuropaLost.isInVolcanoHeatZone(emptyServerSnap, x + 0.5D, z + 0.5D)) {
					hits++;
				}
			}
		}
		check(hits > 0, "服务端空核心快照仍必须保留种子火山热区判定");
		passed++;
	}

	private static void testClientDoesNotUseSeedFallback() {
		VolcanoHeartSnapshot emptyClientSnap = new VolcanoHeartSnapshot(987654321L, true, new double[0], 80L, 500);
		for(int x = -1500; x <= 1500; x += 100) {
			for(int z = -1500; z <= 1500; z += 100) {
				check(!ChunkProviderEuropaLost.isInVolcanoHeatZone(emptyClientSnap, x + 0.5D, z + 0.5D),
						"客户端无已加载核心时不应走服务端种子判定");
			}
		}
		passed++;
	}

	private static void check(boolean cond, String msg) {
		if(!cond) throw new AssertionError(msg);
	}

	private VolcanoHeatZoneCacheTest() {
	}
}
