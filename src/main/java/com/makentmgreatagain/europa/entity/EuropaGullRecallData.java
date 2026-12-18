package com.makentmgreatagain.europa.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.util.Constants;

/**
 * 酸海鸥跨区块离线召回存储（WorldSavedData）：
 * <ul>
 *   <li>当处于「跟随态」的宠物酸海鸥因主人跑远而所在区块被卸载时，完整保存其 NBT 并移除旧区块实体防复制；</li>
 *   <li>每 2 秒检测主人周围环境：只要环境允许海鸥飞来或停靠肩头，便将其瞬移生成于主人附近 4~7 格安全空中并自然飞回主人身边；</li>
 *   <li>同时记录每只海鸥的召回代数 ({@code recallGen})，彻底杜绝旧区块重加载时产生重复实体。</li>
 * </ul>
 */
public class EuropaGullRecallData extends WorldSavedData {

	private static final String DATA_NAME = "mnga_gull_recall";
	/** 生成失败后的延迟重试间隔（tick，默认 2 秒） */
	public static final long RETRY_DELAY_TICKS = 40L;

	public enum RecallOutcome {
		/** 主人离线或环境不适合召回：跳过，不消耗记录也不施加失败冷却 */
		SKIP,
		/** 当前循环无法继续为同一主人找安全落点：中止本次扫描，保留记录 */
		STOP,
		/** 生成实体被拒绝（spawnEntityInWorld 返回 false）：保留记录并延迟重试 */
		FAILED_RETRY,
		/** 生成成功：删除暂存记录、计入成功数并标记存档脏 */
		SPAWNED
	}

	public interface RecallHandler {
		RecallOutcome tryRecall(StoredGull stored, NBTTagCompound entityNbtCopy);
	}

	public static final class StoredGull {
		public final String ownerUUID;
		public final String gullUUID;
		public final int recallGen;
		public final NBTTagCompound entityNbt;
		/** 运行时失败退避时间戳（worldTotalTime 小于该值时暂不重试） */
		public long nextRetryWorldTick = 0L;

		StoredGull(String ownerUUID, String gullUUID, int recallGen, NBTTagCompound entityNbt) {
			this.ownerUUID = ownerUUID;
			this.gullUUID = gullUUID;
			this.recallGen = recallGen;
			this.entityNbt = entityNbt;
		}
	}

	private final List<StoredGull> pending = new ArrayList<StoredGull>();
	private final Map<String, Integer> latestGen = new HashMap<String, Integer>();

	public EuropaGullRecallData(String name) {
		super(name);
	}

	public EuropaGullRecallData() {
		super(DATA_NAME);
	}

	public static EuropaGullRecallData get(World world) {
		if(world == null || world.isRemote || world.perWorldStorage == null) return null;
		EuropaGullRecallData data = (EuropaGullRecallData) world.perWorldStorage.loadData(EuropaGullRecallData.class, DATA_NAME);
		if(data == null) {
			data = new EuropaGullRecallData(DATA_NAME);
			world.perWorldStorage.setData(DATA_NAME, data);
		}
		return data;
	}

	/** 区块卸载时暂存跟随中的宠物海鸥（防超出加载范围永久丢失）；仅在成功写入暂存记录后返回 true。 */
	public boolean parkFollowingGull(EntityAcidPetrel gull) {
		if(gull == null || !gull.isTamed() || gull.isStaying() || gull.isDead || !gull.isEntityAlive()) return false;
		String ownerUid = gull.getOwnerUUID();
		if(ownerUid == null || ownerUid.isEmpty()) return false;
		String gullUid = gull.getUniqueID().toString();

		NBTTagCompound tag = new NBTTagCompound();
		gull.writeToNBT(tag);
		return parkRecord(ownerUid, gullUid, gull.getRecallGen(), tag);
	}

	/** 写入一条待召回海鸥 NBT 记录（推进召回代数、剥离旧坐标/动量、按 UUID 去重并标记脏）。 */
	public boolean parkRecord(String ownerUid, String gullUid, int currentGen, NBTTagCompound rawEntityNbt) {
		if(ownerUid == null || ownerUid.isEmpty() || gullUid == null || gullUid.isEmpty() || rawEntityNbt == null) {
			return false;
		}

		int nextGen = currentGen + 1;
		Integer curLatest = this.latestGen.get(gullUid);
		if(curLatest != null && curLatest.intValue() >= nextGen) {
			nextGen = curLatest.intValue() + 1;
		}
		this.latestGen.put(gullUid, Integer.valueOf(nextGen));

		NBTTagCompound tag = (NBTTagCompound) rawEntityNbt.copy();
		tag.setInteger("RecallGen", nextGen);
		// 清除停肩残态，重新生成后从旁边安全空域飞向主人
		tag.removeTag("Pos");
		tag.removeTag("Motion");

		for(int i = this.pending.size() - 1; i >= 0; i--) {
			if(gullUid.equals(this.pending.get(i).gullUUID)) {
				this.pending.remove(i);
			}
		}
		this.pending.add(new StoredGull(ownerUid, gullUid, nextGen, tag));
		markDirty();
		return true;
	}

	public int getPendingCount() {
		return this.pending.size();
	}

	public StoredGull getPendingGull(String gullUid) {
		if(gullUid == null || gullUid.isEmpty()) return null;
		for(int i = 0; i < this.pending.size(); i++) {
			StoredGull sg = this.pending.get(i);
			if(gullUid.equals(sg.gullUUID)) return sg;
		}
		return null;
	}

	/** 若旧区块残留的实体代数落后于已召回的新实体，返回 true 以便立刻清理防克隆。 */
	public boolean isStaleEntity(String gullUid, int entityGen) {
		if(gullUid == null || gullUid.isEmpty()) return false;
		Integer latest = this.latestGen.get(gullUid);
		return latest != null && entityGen < latest.intValue();
	}

	public void clearRecordForDead(String gullUid) {
		if(gullUid == null || gullUid.isEmpty()) return;
		boolean changed = false;
		for(int i = this.pending.size() - 1; i >= 0; i--) {
			if(gullUid.equals(this.pending.get(i).gullUUID)) {
				this.pending.remove(i);
				changed = true;
			}
		}
		if(changed) markDirty();
	}

	/**
	 * 核心召回调度：仅当回调返回 {@link RecallOutcome#SPAWNED} 时才移除暂存记录、增加成功计数并标记脏；
	 * 返回 {@link RecallOutcome#FAILED_RETRY} 时保留记录并设置 {@link #RETRY_DELAY_TICKS} 延迟重试。
	 */
	int processPendingRecalls(long nowWorldTick, String ownerFilter, boolean respectRetryDelay, RecallHandler handler) {
		if(handler == null || this.pending.isEmpty()) return 0;
		int spawnedCount = 0;
		Iterator<StoredGull> it = this.pending.iterator();
		while(it.hasNext()) {
			StoredGull sg = it.next();
			if(ownerFilter != null && !ownerFilter.equals(sg.ownerUUID)) continue;
			if(respectRetryDelay && nowWorldTick < sg.nextRetryWorldTick) continue;

			NBTTagCompound nbtCopy = sg.entityNbt != null ? (NBTTagCompound) sg.entityNbt.copy() : new NBTTagCompound();
			RecallOutcome outcome = handler.tryRecall(sg, nbtCopy);
			if(outcome == RecallOutcome.SPAWNED) {
				it.remove();
				spawnedCount++;
			} else if(outcome == RecallOutcome.FAILED_RETRY) {
				sg.nextRetryWorldTick = nowWorldTick + RETRY_DELAY_TICKS;
			} else if(outcome == RecallOutcome.STOP) {
				break;
			}
		}
		if(spawnedCount > 0) {
			markDirty();
		}
		return spawnedCount;
	}

	private static double[] resolveSafeSpawnPos(World world, EntityPlayer owner) {
		double[] spawnPos = EntityAcidPetrel.findSafeArrivalSpotNear(world, owner);
		if(spawnPos != null) return spawnPos;
		int ox = MathHelper.floor_double(owner.posX);
		int oy = MathHelper.floor_double(owner.posY);
		int oz = MathHelper.floor_double(owner.posZ);
		if(EntityAcidPetrel.isPassableAirSpace(world, ox, oy + 1, oz)) {
			return new double[] { owner.posX, owner.posY + 1.35D, owner.posZ };
		}
		return null;
	}

	/** 定期检查：若主人当前所处环境允许海鸥飞过来或停靠肩头，将超距离线海鸥瞬移到主人附近空域再飞过来。 */
	public static void tickWorldRecalls(final World world) {
		if(world == null || world.isRemote || world.playerEntities == null || world.playerEntities.isEmpty()) return;
		EuropaGullRecallData data = get(world);
		if(data == null || data.pending.isEmpty()) return;

		data.processPendingRecalls(world.getTotalWorldTime(), null, true, new RecallHandler() {
			@Override
			public RecallOutcome tryRecall(StoredGull sg, NBTTagCompound entityNbtCopy) {
				EntityPlayer owner = findOnlineOwner(world, sg.ownerUUID);
				if(owner == null || !owner.isEntityAlive()) return RecallOutcome.SKIP;

				// 检测主人周围环境是否允许海鸥飞过来或停靠在肩头（不可在深水中或完全密闭窄洞里强塞）
				if(!EntityAcidPetrel.canGullReachOrPerchOwner(world, owner)) return RecallOutcome.SKIP;

				double[] spawnPos = resolveSafeSpawnPos(world, owner);
				if(spawnPos == null) return RecallOutcome.SKIP;

				EntityAcidPetrel gull = new EntityAcidPetrel(world);
				gull.readFromNBT(entityNbtCopy);
				gull.setRecallGen(sg.recallGen);
				gull.setLocationAndAngles(spawnPos[0], spawnPos[1], spawnPos[2], owner.rotationYaw, 0.0F);
				gull.onRecalledNearOwner(owner);
				if(!world.spawnEntityInWorld(gull)) {
					return RecallOutcome.FAILED_RETRY;
				}
				gull.schedulePostTeleportResync();
				return RecallOutcome.SPAWNED;
			}
		});
	}

	/** 供「海鸥口哨」即时触发：立即召回该玩家因超区块被暂存的跟随宠物海鸥，并直接唤往肩头。 */
	public static int recallOwnerNow(final World world, final EntityPlayer owner, final boolean toShoulder) {
		if(world == null || world.isRemote || owner == null || !owner.isEntityAlive()) return 0;
		if(!EntityAcidPetrel.canGullReachOrPerchOwner(world, owner)) return 0;
		EuropaGullRecallData data = get(world);
		if(data == null || data.pending.isEmpty()) return 0;

		String ownerUid = owner.getUniqueID().toString();
		return data.processPendingRecalls(world.getTotalWorldTime(), ownerUid, true, new RecallHandler() {
			@Override
			public RecallOutcome tryRecall(StoredGull sg, NBTTagCompound entityNbtCopy) {
				double[] spawnPos = resolveSafeSpawnPos(world, owner);
				if(spawnPos == null) return RecallOutcome.STOP;

				EntityAcidPetrel gull = new EntityAcidPetrel(world);
				gull.readFromNBT(entityNbtCopy);
				gull.setRecallGen(sg.recallGen);
				gull.setLocationAndAngles(spawnPos[0], spawnPos[1], spawnPos[2], owner.rotationYaw, 0.0F);
				gull.onRecalledNearOwner(owner);
				if(!world.spawnEntityInWorld(gull)) {
					return RecallOutcome.FAILED_RETRY;
				}
				gull.schedulePostTeleportResync();
				if(toShoulder) {
					gull.callToShoulderByWhistle(owner);
				}
				return RecallOutcome.SPAWNED;
			}
		});
	}

	private static EntityPlayer findOnlineOwner(World world, String ownerUUID) {
		if(ownerUUID == null || ownerUUID.isEmpty()) return null;
		for(int i = 0; i < world.playerEntities.size(); i++) {
			Object o = world.playerEntities.get(i);
			if(o instanceof EntityPlayer && ownerUUID.equals(((EntityPlayer) o).getUniqueID().toString())) {
				return (EntityPlayer) o;
			}
		}
		return null;
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		this.pending.clear();
		this.latestGen.clear();

		NBTTagList pList = nbt.getTagList("pending", Constants.NBT.TAG_COMPOUND);
		for(int i = 0; i < pList.tagCount(); i++) {
			NBTTagCompound entry = pList.getCompoundTagAt(i);
			String oUid = entry.getString("owner");
			String gUid = entry.getString("gull");
			int gen = entry.getInteger("gen");
			NBTTagCompound entTag = entry.getCompoundTag("nbt");
			if(oUid != null && !oUid.isEmpty() && gUid != null && !gUid.isEmpty()) {
				this.pending.add(new StoredGull(oUid, gUid, gen, entTag));
			}
		}

		NBTTagList gList = nbt.getTagList("gens", Constants.NBT.TAG_COMPOUND);
		for(int i = 0; i < gList.tagCount(); i++) {
			NBTTagCompound entry = gList.getCompoundTagAt(i);
			String gUid = entry.getString("gull");
			int gen = entry.getInteger("gen");
			if(gUid != null && !gUid.isEmpty()) {
				this.latestGen.put(gUid, Integer.valueOf(gen));
			}
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		NBTTagList pList = new NBTTagList();
		for(int i = 0; i < this.pending.size(); i++) {
			StoredGull sg = this.pending.get(i);
			NBTTagCompound entry = new NBTTagCompound();
			entry.setString("owner", sg.ownerUUID);
			entry.setString("gull", sg.gullUUID);
			entry.setInteger("gen", sg.recallGen);
			entry.setTag("nbt", sg.entityNbt);
			pList.appendTag(entry);
		}
		nbt.setTag("pending", pList);

		NBTTagList gList = new NBTTagList();
		for(Map.Entry<String, Integer> e : this.latestGen.entrySet()) {
			NBTTagCompound entry = new NBTTagCompound();
			entry.setString("gull", e.getKey());
			entry.setInteger("gen", e.getValue().intValue());
			gList.appendTag(entry);
		}
		nbt.setTag("gens", gList);
	}
}
