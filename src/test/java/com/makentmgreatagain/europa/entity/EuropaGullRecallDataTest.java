package com.makentmgreatagain.europa.entity;

import java.util.ArrayList;
import java.util.List;

import com.makentmgreatagain.europa.entity.EuropaGullRecallData.RecallHandler;
import com.makentmgreatagain.europa.entity.EuropaGullRecallData.RecallOutcome;
import com.makentmgreatagain.europa.entity.EuropaGullRecallData.StoredGull;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

/**
 * 酸海鸥跨区块召回失败重试回归测试：
 * <ul>
 *   <li>先拒绝生成一次（模拟 {@code world.spawnEntityInWorld} 返回 false）：暂存记录必须保留、成功数=0、不安排同步、触发延迟重试窗口；</li>
 *   <li>在重试退避期内再次触发：跳过重试，不重复尝试；</li>
 *   <li>退避期满后放行生成：删除暂存记录、成功数=1、安排同步 1 次、最终只生成 1 只且携带物品（CarriedLoot）完整无损；</li>
 *   <li>拒绝分支中即使篡改传入副本，也不能破坏暂存记录内原始携带物品。</li>
 * </ul>
 */
public final class EuropaGullRecallDataTest {

	private static int passed = 0;

	public static void main(String[] args) {
		testRejectThenAllowSpawnsOnceWithIntactLoot();
		testFailedAttemptCannotCorruptStoredLoot();
		System.out.println("ALL " + passed + " TESTS PASSED");
	}

	private static NBTTagCompound buildGullWithCarriedLoot(String ownerUid) {
		NBTTagCompound nbt = new NBTTagCompound();
		nbt.setBoolean("Tamed", true);
		nbt.setBoolean("Staying", false);
		nbt.setString("OwnerUUID", ownerUid);
		nbt.setInteger("Affinity", 85);

		NBTTagList lootList = new NBTTagList();

		NBTTagCompound slot0 = new NBTTagCompound();
		slot0.setByte("Slot", (byte) 0);
		slot0.setShort("id", (short) 264); // diamond
		slot0.setByte("Count", (byte) 17);
		slot0.setShort("Damage", (short) 0);
		NBTTagCompound metaTag = new NBTTagCompound();
		metaTag.setString("Origin", "europa_boss_loot");
		slot0.setTag("tag", metaTag);
		lootList.appendTag(slot0);

		NBTTagCompound slot1 = new NBTTagCompound();
		slot1.setByte("Slot", (byte) 1);
		slot1.setShort("id", (short) 266); // gold ingot
		slot1.setByte("Count", (byte) 42);
		slot1.setShort("Damage", (short) 3);
		lootList.appendTag(slot1);

		nbt.setTag("CarriedLoot", lootList);
		return nbt;
	}

	private static void assertCarriedLootIntact(NBTTagCompound gullNbt) {
		check(gullNbt != null && gullNbt.hasKey("CarriedLoot", Constants.NBT.TAG_LIST), "缺少 CarriedLoot 列表");
		NBTTagList list = gullNbt.getTagList("CarriedLoot", Constants.NBT.TAG_COMPOUND);
		check(list.tagCount() == 2, "携带物品槽位数应为 2，实际=" + list.tagCount());

		NBTTagCompound s0 = list.getCompoundTagAt(0);
		check(s0.getByte("Slot") == 0, "槽 0 索引错误");
		check(s0.getShort("id") == 264, "槽 0 物品 ID 损坏");
		check(s0.getByte("Count") == 17, "槽 0 堆叠数量损坏");
		check("europa_boss_loot".equals(s0.getCompoundTag("tag").getString("Origin")), "槽 0 嵌套 NBT 丢失");

		NBTTagCompound s1 = list.getCompoundTagAt(1);
		check(s1.getByte("Slot") == 1, "槽 1 索引错误");
		check(s1.getShort("id") == 266, "槽 1 物品 ID 损坏");
		check(s1.getByte("Count") == 42, "槽 1 堆叠数量损坏");
		check(s1.getShort("Damage") == 3, "槽 1 meta/damage 损坏");
	}

	private static void testRejectThenAllowSpawnsOnceWithIntactLoot() {
		final String ownerUid = "11111111-2222-3333-4444-555555555555";
		final String gullUid = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";

		EuropaGullRecallData original = new EuropaGullRecallData();
		boolean parked = original.parkRecord(ownerUid, gullUid, 0, buildGullWithCarriedLoot(ownerUid));
		check(parked, "暂存应成功");
		check(original.getPendingCount() == 1, "暂存记录数应为 1");

		// 经过一次 NBT 存档往返，模拟世界保存/重读
		NBTTagCompound saved = new NBTTagCompound();
		original.writeToNBT(saved);
		EuropaGullRecallData data = new EuropaGullRecallData();
		data.readFromNBT(saved);
		check(data.getPendingCount() == 1, "NBT 往返后暂存记录数应为 1");
		check(data.isStaleEntity(gullUid, 0), "旧代数 0 应判为过期防克隆");
		check(!data.isStaleEntity(gullUid, 1), "新代数 1 不应判为过期");

		final List<NBTTagCompound> spawnedGulls = new ArrayList<NBTTagCompound>();
		final int[] attempts = new int[] { 0 };
		final int[] resyncScheduled = new int[] { 0 };
		final boolean[] allowSpawn = new boolean[] { false };

		RecallHandler handler = new RecallHandler() {
			@Override
			public RecallOutcome tryRecall(StoredGull stored, NBTTagCompound entityNbtCopy) {
				attempts[0]++;
				if(!allowSpawn[0]) {
					return RecallOutcome.FAILED_RETRY;
				}
				spawnedGulls.add(entityNbtCopy);
				resyncScheduled[0]++;
				return RecallOutcome.SPAWNED;
			}
		};

		// 第 1 次尝试：拒绝生成 -> 必须保留记录、不安排同步、成功数为 0、设置延迟重试时间
		long t0 = 100L;
		int r1 = data.processPendingRecalls(t0, ownerUid, true, handler);
		check(r1 == 0, "拒绝生成时成功数必须为 0，实际=" + r1);
		check(attempts[0] == 1, "第 1 次应实际尝试生成");
		check(resyncScheduled[0] == 0, "拒绝生成时不得安排同步");
		check(spawnedGulls.isEmpty(), "拒绝生成时不得计入已生成实体");
		check(data.getPendingCount() == 1, "拒绝生成后暂存记录必须保留");
		StoredGull retained = data.getPendingGull(gullUid);
		check(retained != null && retained.nextRetryWorldTick == t0 + EuropaGullRecallData.RETRY_DELAY_TICKS,
				"拒绝生成后应设置延迟重试时间");

		// 第 2 次尝试（退避期内，即使放行开关已开也不应立刻重刷）
		allowSpawn[0] = true;
		int rEarly = data.processPendingRecalls(t0 + EuropaGullRecallData.RETRY_DELAY_TICKS - 1L, ownerUid, true, handler);
		check(rEarly == 0, "退避期内不应提前重试");
		check(attempts[0] == 1, "退避期内不应触发生成回调");
		check(data.getPendingCount() == 1, "退避期内记录应继续保留");

		// 第 3 次尝试（退避期满，放行生成）：仅生成 1 只、安排 1 次同步、清空记录且携带物品完整
		int r2 = data.processPendingRecalls(t0 + EuropaGullRecallData.RETRY_DELAY_TICKS, ownerUid, true, handler);
		check(r2 == 1, "放行后成功数应为 1，实际=" + r2);
		check(attempts[0] == 2, "退避期满后应执行第 2 次尝试");
		check(resyncScheduled[0] == 1, "生成成功后应安排同步 1 次");
		check(data.getPendingCount() == 0, "生成成功后暂存记录应删除");
		check(spawnedGulls.size() == 1, "最终只能生成 1 只海鸥，实际=" + spawnedGulls.size());
		assertCarriedLootIntact(spawnedGulls.get(0));

		// 第 4 次再次调度：不应重复生成第二只
		int r3 = data.processPendingRecalls(t0 + EuropaGullRecallData.RETRY_DELAY_TICKS + 100L, ownerUid, true, handler);
		check(r3 == 0, "已召回后再次调度成功数应为 0");
		check(spawnedGulls.size() == 1, "最终仍只能有 1 只海鸥");
		passed++;
	}

	private static void testFailedAttemptCannotCorruptStoredLoot() {
		final String ownerUid = "66666666-7777-8888-9999-000000000000";
		final String gullUid = "ffffffff-eeee-dddd-cccc-bbbbbbbbbbbb";

		EuropaGullRecallData data = new EuropaGullRecallData();
		check(data.parkRecord(ownerUid, gullUid, 2, buildGullWithCarriedLoot(ownerUid)), "暂存应成功");

		final List<NBTTagCompound> spawnedGulls = new ArrayList<NBTTagCompound>();
		final boolean[] firstCall = new boolean[] { true };

		RecallHandler handler = new RecallHandler() {
			@Override
			public RecallOutcome tryRecall(StoredGull stored, NBTTagCompound entityNbtCopy) {
				if(firstCall[0]) {
					firstCall[0] = false;
					// 模拟失败前破坏/清空传入副本中的携带物品
					entityNbtCopy.removeTag("CarriedLoot");
					return RecallOutcome.FAILED_RETRY;
				}
				spawnedGulls.add(entityNbtCopy);
				return RecallOutcome.SPAWNED;
			}
		};

		check(data.processPendingRecalls(10L, null, true, handler) == 0, "首次应失败");
		check(data.processPendingRecalls(10L + EuropaGullRecallData.RETRY_DELAY_TICKS, null, true, handler) == 1, "延迟后应成功");
		check(spawnedGulls.size() == 1, "最终应只生成 1 只");
		assertCarriedLootIntact(spawnedGulls.get(0));
		passed++;
	}

	private static void check(boolean cond, String msg) {
		if(!cond) throw new AssertionError(msg);
	}

	private EuropaGullRecallDataTest() {
	}
}
