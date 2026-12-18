package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.generic.BlockConcreteColoredExt;
import com.hbm.entity.item.EntityParachuteCrate;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ItemEnums;
import com.hbm.items.ModItems;
import com.hbm.items.weapon.sedna.factory.GunFactory;
import com.hbm.main.MainRegistry;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.storage.MapStorage;

/**
 * 欧罗巴失联「三阶段进度制轨道高空降落伞物资投放管理器」：
 * <ul>
 *   <li><b>第 1 阶段（开局默认，最多 10 批）</b>：仅投放武器、弹药与建筑材料；</li>
 *   <li><b>第 2 阶段（做出 HBM「化工厂」解锁，最多 8 批）</b>：仅投放固体与常规液体燃料；</li>
 *   <li><b>第 3 阶段（做出本附属「大型催化化工厂」解锁，最多 6 批）</b>：仅投放基础化工品（橡胶、聚合物等，严格排除任何塑料类）；</li>
 *   <li><b>顺延补发</b>：若提前进入下一阶段，前序阶段未领完的批次打包为额外降落伞补给箱，随下一阶段投放一次性补齐；</li>
 *   <li><b>投放间隔</b>：开局 5 分钟后投第 1 批，此后每 45 分钟（54,000 ticks）一批；全部 24 批投完后母舰失联永久结束；</li>
 *   <li><b>高空降落伞投送</b>：以可移动的 {@link BlockOrbitalDropBeacon} 为圆心，于 Y = 232..254 高空投放 {@link EntityParachuteCrate}，自动避开信标与已有障碍物。</li>
 * </ul>
 */
public final class EuropaSupplyDropManager {

	private static final String DATA_NAME = "mnga_europa_supply_drop";

	public static final int STAGE1_MAX = 10;
	public static final int STAGE2_MAX = 8;
	public static final int STAGE3_MAX = 6;

	/** 开局首波投放延迟：5 分钟 = 6,000 ticks */
	public static final long INITIAL_DELAY_TICKS = 5L * 60L * 20L;
	/** 正常投放间隔：45 分钟 = 54,000 ticks */
	public static final long DROP_INTERVAL_TICKS = 45L * 60L * 20L;
	/** 着陆前无线电预告提前量：60 秒 = 1,200 ticks */
	public static final long WARN_BEFORE_TICKS = 60L * 20L;
	/** 信标未就绪/被遮挡时的提醒冷却：5 分钟 = 6,000 ticks */
	private static final long REMIND_COOLDOWN_TICKS = 5L * 60L * 20L;

	/** 高空降落伞生成高度区间（高于 Y=66 停机坪约 166~188 格，开伞缓降约 42~48 秒） */
	private static final double DROP_SPAWN_Y_MIN = 232.0D;
	private static final double DROP_SPAWN_Y_RANGE = 22.0D;

	private static final int COL_WHITE = 0;
	private static final int COL_ORANGE = 1;
	private static final int COL_GRAY = 7;
	private static final int COL_LIGHT_GRAY = 8;

	private EuropaSupplyDropManager() {}

	public static final class DropData extends WorldSavedData {
		public int stage = 1;
		public int stage1Sent = 0;
		public int stage2Sent = 0;
		public int stage3Sent = 0;
		public int pendingStage1 = 0;
		public int pendingStage2 = 0;

		public long ticksUntilNextDrop = INITIAL_DELAY_TICKS;
		public boolean warningBroadcasted = false;
		public boolean stageCapNotified = false;
		public boolean finished = false;

		public boolean hasBeacon = false;
		public int beaconX = 9;
		public int beaconY = EuropaStarterBaseBuilder.INSIDE_Y;
		public int beaconZ = 50;

		public long lastBlockedRemindWorldTick = -10000L;

		public DropData(String name) {
			super(name);
		}

		@Override
		public void readFromNBT(NBTTagCompound nbt) {
			this.stage = Math.max(1, Math.min(3, nbt.getInteger("Stage")));
			this.stage1Sent = Math.max(0, Math.min(STAGE1_MAX, nbt.getInteger("S1Sent")));
			this.stage2Sent = Math.max(0, Math.min(STAGE2_MAX, nbt.getInteger("S2Sent")));
			this.stage3Sent = Math.max(0, Math.min(STAGE3_MAX, nbt.getInteger("S3Sent")));
			this.pendingStage1 = Math.max(0, nbt.getInteger("PendS1"));
			this.pendingStage2 = Math.max(0, nbt.getInteger("PendS2"));
			this.ticksUntilNextDrop = nbt.hasKey("TicksNext") ? Math.max(0L, nbt.getLong("TicksNext")) : INITIAL_DELAY_TICKS;
			this.warningBroadcasted = nbt.getBoolean("Warned");
			this.stageCapNotified = nbt.getBoolean("CapNotified");
			this.finished = nbt.getBoolean("Finished");
			this.hasBeacon = nbt.getBoolean("HasBeacon");
			if(this.hasBeacon) {
				this.beaconX = nbt.getInteger("BeaconX");
				this.beaconY = nbt.getInteger("BeaconY");
				this.beaconZ = nbt.getInteger("BeaconZ");
			}
		}

		@Override
		public void writeToNBT(NBTTagCompound nbt) {
			nbt.setInteger("Stage", this.stage);
			nbt.setInteger("S1Sent", this.stage1Sent);
			nbt.setInteger("S2Sent", this.stage2Sent);
			nbt.setInteger("S3Sent", this.stage3Sent);
			nbt.setInteger("PendS1", this.pendingStage1);
			nbt.setInteger("PendS2", this.pendingStage2);
			nbt.setLong("TicksNext", this.ticksUntilNextDrop);
			nbt.setBoolean("Warned", this.warningBroadcasted);
			nbt.setBoolean("CapNotified", this.stageCapNotified);
			nbt.setBoolean("Finished", this.finished);
			nbt.setBoolean("HasBeacon", this.hasBeacon);
			if(this.hasBeacon) {
				nbt.setInteger("BeaconX", this.beaconX);
				nbt.setInteger("BeaconY", this.beaconY);
				nbt.setInteger("BeaconZ", this.beaconZ);
			}
		}
	}

	public static DropData get(World world) {
		if(world == null) return null;
		MapStorage storage = world.mapStorage != null ? world.mapStorage : world.perWorldStorage;
		if(storage == null) return null;
		DropData data = (DropData) storage.loadData(DropData.class, DATA_NAME);
		if(data == null) {
			// 兼容旧存档：若主世界共享 mapStorage 尚无记录，尝试从旧维度级 perWorldStorage 迁移一次
			if(world.perWorldStorage != null && world.perWorldStorage != storage) {
				DropData legacy = (DropData) world.perWorldStorage.loadData(DropData.class, DATA_NAME);
				if(legacy != null) {
					data = new DropData(DATA_NAME);
					NBTTagCompound copy = new NBTTagCompound();
					legacy.writeToNBT(copy);
					data.readFromNBT(copy);
					storage.setData(DATA_NAME, data);
					data.markDirty();
					storage.saveAllData();
					return data;
				}
			}
			data = new DropData(DATA_NAME);
			storage.setData(DATA_NAME, data);
			data.markDirty();
		}
		return data;
	}

	public static void setBeacon(World world, int x, int y, int z) {
		DropData data = get(world);
		if(data == null) return;
		data.hasBeacon = true;
		data.beaconX = x;
		data.beaconY = y;
		data.beaconZ = z;
		data.lastBlockedRemindWorldTick = -10000L;
		data.markDirty();
	}

	public static void ensureBeaconBound(World world, int x, int y, int z) {
		DropData data = get(world);
		if(data == null) return;
		if(!data.hasBeacon || data.beaconX != x || data.beaconY != y || data.beaconZ != z) {
			setBeacon(world, x, y, z);
		}
	}

	public static void clearBeaconIfMatch(World world, int x, int y, int z) {
		DropData data = get(world);
		if(data == null) return;
		if(data.hasBeacon && data.beaconX == x && data.beaconY == y && data.beaconZ == z) {
			data.hasBeacon = false;
			data.markDirty();
			broadcast(world, new ChatComponentTranslation("mnga.europa.drop.beacon.removed"));
		}
	}

	/** 服务端世界主刻驱动（仅在欧罗巴失联维度运行）。 */
	public static void tickWorld(World world) {
		if(world == null || world.isRemote || !EuropaLostMode.isEuropaWorld(world)) return;
		DropData data = get(world);
		if(data == null || data.finished) return;

		// 无玩家在线时不推进投放计时（防服务器空挂消耗完所有空投波次）
		if(world.playerEntities == null || world.playerEntities.isEmpty()) return;

		long totalTime = world.getTotalWorldTime();

		// 每 40 tick (2 秒) 扫描一次科技进度（化工厂 -> 阶段 2；大型催化化工厂 -> 阶段 3）
		if((totalTime % 40L) == 0L) {
			checkStageProgression(world, data);
		}

		// 若当前阶段已达上限且无待补发欠批，则暂停等待下一阶段解锁
		if(isCurrentStageCapped(data) && data.pendingStage1 == 0 && data.pendingStage2 == 0) {
			if(!data.stageCapNotified) {
				data.stageCapNotified = true;
				data.markDirty();
				if(data.stage == 1) {
					broadcast(world, new ChatComponentTranslation("mnga.europa.drop.cap.stage1",
							Integer.valueOf(STAGE1_MAX)));
				} else if(data.stage == 2) {
					broadcast(world, new ChatComponentTranslation("mnga.europa.drop.cap.stage2",
							Integer.valueOf(STAGE2_MAX)));
				}
			}
			return;
		}

		if(data.ticksUntilNextDrop > 0L) {
			data.ticksUntilNextDrop--;
			if(!data.warningBroadcasted && data.ticksUntilNextDrop <= WARN_BEFORE_TICKS && data.ticksUntilNextDrop > 0L) {
				data.warningBroadcasted = true;
				data.markDirty();
				if(data.hasBeacon) {
					broadcast(world, new ChatComponentTranslation("mnga.europa.drop.warn",
							Integer.valueOf(data.stage),
							Integer.valueOf(data.beaconX), Integer.valueOf(data.beaconY), Integer.valueOf(data.beaconZ)));
				} else {
					broadcast(world, new ChatComponentTranslation("mnga.europa.drop.warn_no_beacon"));
				}
			}
			if((totalTime % 600L) == 0L) {
				data.markDirty();
			}
			return;
		}

		// 计时归零：尝试投放（仅在信标区块已加载、方块完整且头顶净空时投放，否则安全延后重试）
		boolean launched = tryExecuteDrop(world, data, false);
		if(!launched) {
			data.ticksUntilNextDrop = 200L; // 10 秒后复检
			data.markDirty();
		}
	}

	private static boolean isCurrentStageCapped(DropData data) {
		if(data.stage == 1) return data.stage1Sent >= STAGE1_MAX;
		if(data.stage == 2) return data.stage2Sent >= STAGE2_MAX;
		return data.stage3Sent >= STAGE3_MAX;
	}

	private static int getCurrentStageSent(DropData data) {
		if(data.stage == 1) return data.stage1Sent;
		if(data.stage == 2) return data.stage2Sent;
		return data.stage3Sent;
	}

	private static int getCurrentStageMax(int stage) {
		if(stage == 1) return STAGE1_MAX;
		if(stage == 2) return STAGE2_MAX;
		return STAGE3_MAX;
	}

	/** 扫描在线玩家背包、已加载机器与 HBM 成就，自动推进科技阶段并顺延登记欠批。 */
	private static void checkStageProgression(World world, DropData data) {
		if(data.stage >= 3) return;

		boolean hasChemPlant = (data.stage >= 2);
		boolean hasLargeCatalytic = false;

		Item chemItem1 = ModBlocks.machine_chemical_plant != null ? Item.getItemFromBlock(ModBlocks.machine_chemical_plant) : null;
		Item chemItem2 = ModBlocks.machine_chemical_factory != null ? Item.getItemFromBlock(ModBlocks.machine_chemical_factory) : null;
		Block largeCatBlock = com.makentmgreatagain.init.ModBlocks.machine_large_catalytic_chemical_factory;
		Item largeCatItem = largeCatBlock != null ? Item.getItemFromBlock(largeCatBlock) : null;

		// 1) 检查欧罗巴维度内所有在线玩家背包与成就
		List players = world.playerEntities;
		for(int i = 0; i < players.size(); i++) {
			Object o = players.get(i);
			if(!(o instanceof EntityPlayer)) continue;
			EntityPlayer p = (EntityPlayer) o;

			if(!hasChemPlant && p instanceof EntityPlayerMP && MainRegistry.achChemplant != null) {
				try {
					if(((EntityPlayerMP) p).func_147099_x().hasAchievementUnlocked(MainRegistry.achChemplant)) {
						hasChemPlant = true;
					}
				} catch(Throwable ignored) {}
			}

			ItemStack[] mainInv = p.inventory != null ? p.inventory.mainInventory : null;
			if(mainInv != null) {
				for(int s = 0; s < mainInv.length; s++) {
					ItemStack st = mainInv[s];
					if(st == null || st.getItem() == null) continue;
					Item it = st.getItem();
					if(!hasChemPlant && (it == chemItem1 || it == chemItem2)) {
						hasChemPlant = true;
					}
					if(largeCatItem != null && it == largeCatItem) {
						hasLargeCatalytic = true;
						hasChemPlant = true;
					}
				}
			}
		}

		// 2) 检查世界中已放置并加载的机器 TileEntity
		if((!hasChemPlant || !hasLargeCatalytic) && world.loadedTileEntityList != null) {
			List tes = world.loadedTileEntityList;
			for(int i = 0; i < tes.size(); i++) {
				Object o = tes.get(i);
				if(!(o instanceof TileEntity)) continue;
				String cls = o.getClass().getName();
				if(!hasChemPlant && (cls.endsWith("TileEntityMachineChemicalPlant")
						|| cls.endsWith("TileEntityMachineChemicalFactory")
						|| cls.endsWith("TileEntityMachineChemplant")
						|| cls.endsWith("TileEntityMachineChemfac"))) {
					hasChemPlant = true;
				}
				if(!hasLargeCatalytic && cls.endsWith("TileEntityLargeCatalyticChemicalFactory")) {
					hasLargeCatalytic = true;
					hasChemPlant = true;
				}
			}
		}

		if(hasLargeCatalytic && data.stage < 3) {
			advanceToStage(world, data, 3);
		} else if(hasChemPlant && data.stage < 2) {
			advanceToStage(world, data, 2);
		}
	}

	/** 推进到目标科技阶段（支持直跨两级），将所有未领完的前序批次转入顺延队列。 */
	public static void advanceToStage(World world, DropData data, int targetStage) {
		if(data == null || targetStage <= data.stage || targetStage > 3) return;

		boolean wasPausedAtCap = isCurrentStageCapped(data) && data.pendingStage1 == 0 && data.pendingStage2 == 0;
		int addedPending = 0;

		if(data.stage == 1 && targetStage >= 2) {
			int rem1 = Math.max(0, STAGE1_MAX - data.stage1Sent);
			data.pendingStage1 += rem1;
			data.stage1Sent = STAGE1_MAX;
			addedPending += rem1;
		}
		if(data.stage <= 2 && targetStage >= 3) {
			int rem2 = Math.max(0, STAGE2_MAX - data.stage2Sent);
			data.pendingStage2 += rem2;
			data.stage2Sent = STAGE2_MAX;
			addedPending += rem2;
		}

		data.stage = targetStage;
		data.stageCapNotified = false;
		data.finished = false;

		// 若之前已经领完旧阶段上限而处于等待暂停状态，解锁新阶段后 60 秒即迎来新阶段首波投放
		if(wasPausedAtCap) {
			data.ticksUntilNextDrop = WARN_BEFORE_TICKS + 40L;
			data.warningBroadcasted = false;
		}
		data.markDirty();

		String key = (targetStage == 2) ? "mnga.europa.drop.unlock.stage2" : "mnga.europa.drop.unlock.stage3";
		broadcast(world, new ChatComponentTranslation(key, Integer.valueOf(addedPending)));
	}

	/** 立即执行一次高空降落伞物资投放（含顺延补发批次）。返回是否成功投放。 */
	public static boolean tryExecuteDrop(World world, DropData data, boolean forceCmd) {
		if(world == null || world.isRemote || data == null) return false;
		if(data.finished && !forceCmd) return false;

		long now = world.getTotalWorldTime();

		if(!data.hasBeacon) {
			if(forceCmd || now - data.lastBlockedRemindWorldTick >= REMIND_COOLDOWN_TICKS) {
				data.lastBlockedRemindWorldTick = now;
				broadcast(world, new ChatComponentTranslation("mnga.europa.drop.no_beacon"));
			}
			return false;
		}

		if(!world.blockExists(data.beaconX, data.beaconY, data.beaconZ)) {
			// 信标区块未加载，静默等待玩家靠近加载区块
			return false;
		}

		Block atBeacon = world.getBlock(data.beaconX, data.beaconY, data.beaconZ);
		if(atBeacon != com.makentmgreatagain.init.ModBlocks.orbital_drop_beacon) {
			data.hasBeacon = false;
			data.markDirty();
			broadcast(world, new ChatComponentTranslation("mnga.europa.drop.beacon.missing"));
			return false;
		}

		if(!world.canBlockSeeTheSky(data.beaconX, data.beaconY + 1, data.beaconZ)) {
			if(forceCmd || now - data.lastBlockedRemindWorldTick >= REMIND_COOLDOWN_TICKS) {
				data.lastBlockedRemindWorldTick = now;
				broadcast(world, new ChatComponentTranslation("mnga.europa.drop.beacon.sky_blocked"));
			}
			return false;
		}

		// 若当前阶段已达上限且无欠批，不再凭空白送
		if(isCurrentStageCapped(data) && data.pendingStage1 == 0 && data.pendingStage2 == 0) {
			return false;
		}

		Random rng = new Random(world.getSeed() ^ (now * 0x9E3779B97F4A7C15L) ^ ((long) data.stage << 48));
		List<List<ItemStack>> cratesToSpawn = new ArrayList<List<ItemStack>>();

		boolean sentCurrentStage = false;
		int batchNoDisplay = getCurrentStageSent(data);
		if(!isCurrentStageCapped(data)) {
			sentCurrentStage = true;
			if(data.stage == 1) {
				batchNoDisplay = data.stage1Sent + 1;
				addStage1Crates(cratesToSpawn, rng, data.stage1Sent == 0);
			} else if(data.stage == 2) {
				batchNoDisplay = data.stage2Sent + 1;
				addStage2Crates(cratesToSpawn, rng);
			} else {
				batchNoDisplay = data.stage3Sent + 1;
				addStage3Crates(cratesToSpawn, rng);
			}
		}

		// 将所有未领完的前序阶段欠批打包为额外降落伞箱（每箱最多打包 2 批欠批，防止满屏散箱同时全额补齐）
		int rolloverS1 = data.pendingStage1;
		int rolloverS2 = data.pendingStage2;
		if(rolloverS1 > 0) {
			int rem = rolloverS1;
			while(rem > 0) {
				int pack = Math.min(2, rem);
				List<ItemStack> bundle = new ArrayList<ItemStack>();
				for(int k = 0; k < pack; k++) {
					bundle.addAll(rollStage1WeaponsAndAmmo(rng, false));
					bundle.addAll(rollStage1BuildingMaterials(rng));
				}
				cratesToSpawn.add(bundle);
				rem -= pack;
			}
		}
		if(rolloverS2 > 0) {
			int rem = rolloverS2;
			while(rem > 0) {
				int pack = Math.min(2, rem);
				List<ItemStack> bundle = new ArrayList<ItemStack>();
				for(int k = 0; k < pack; k++) {
					bundle.addAll(rollStage2SolidFuels(rng));
					bundle.addAll(rollStage2LiquidFuels(rng));
				}
				cratesToSpawn.add(bundle);
				rem -= pack;
			}
		}

		List<int[]> spots = findDropSpots(world, data.beaconX, data.beaconY, data.beaconZ, cratesToSpawn.size(), rng);
		if(spots.isEmpty()) {
			if(forceCmd || now - data.lastBlockedRemindWorldTick >= REMIND_COOLDOWN_TICKS) {
				data.lastBlockedRemindWorldTick = now;
				broadcast(world, new ChatComponentTranslation("mnga.europa.drop.pad_full"));
			}
			return false;
		}

		// 若停机坪空位少于箱数，将多余箱物品安全并入已有箱子，绝不丢物资
		int spawnCount = Math.min(cratesToSpawn.size(), spots.size());
		for(int i = spawnCount; i < cratesToSpawn.size(); i++) {
			cratesToSpawn.get(i % spawnCount).addAll(cratesToSpawn.get(i));
		}

		for(int i = 0; i < spawnCount; i++) {
			int[] pos = spots.get(i);
			double spawnY = DROP_SPAWN_Y_MIN + rng.nextDouble() * DROP_SPAWN_Y_RANGE;
			EntityParachuteCrate crate = new EntityParachuteCrate(world);
			crate.setPosition(pos[0] + 0.5D, spawnY, pos[1] + 0.5D);
			crate.motionX = 0.0D;
			crate.motionZ = 0.0D;
			crate.motionY = -0.2D;
			List<ItemStack> loot = cratesToSpawn.get(i);
			for(int j = 0; j < loot.size(); j++) {
				ItemStack st = loot.get(j);
				if(st != null && st.getItem() != null && st.stackSize > 0) {
					crate.items.add(st);
				}
			}
			world.spawnEntityInWorld(crate);
		}

		// 远空投送音效提示
		world.playSoundEffect(data.beaconX + 0.5D, data.beaconY + 2.0D, data.beaconZ + 0.5D,
				"ambient.weather.thunder", 1.8F, 0.75F);

		// 推进计数器
		if(sentCurrentStage) {
			if(data.stage == 1) data.stage1Sent = Math.min(STAGE1_MAX, data.stage1Sent + 1);
			else if(data.stage == 2) data.stage2Sent = Math.min(STAGE2_MAX, data.stage2Sent + 1);
			else data.stage3Sent = Math.min(STAGE3_MAX, data.stage3Sent + 1);
		}
		data.pendingStage1 = 0;
		data.pendingStage2 = 0;

		int totalRollover = rolloverS1 + rolloverS2;
		if(totalRollover > 0) {
			broadcast(world, new ChatComponentTranslation("mnga.europa.drop.launched_rollover",
					Integer.valueOf(data.stage),
					Integer.valueOf(batchNoDisplay),
					Integer.valueOf(getCurrentStageMax(data.stage)),
					Integer.valueOf(totalRollover),
					Integer.valueOf(spawnCount)));
		} else {
			broadcast(world, new ChatComponentTranslation("mnga.europa.drop.launched",
					Integer.valueOf(data.stage),
					Integer.valueOf(batchNoDisplay),
					Integer.valueOf(getCurrentStageMax(data.stage)),
					Integer.valueOf(spawnCount)));
		}

		// 收尾与下一周期安排
		if(data.stage == 3 && data.stage3Sent >= STAGE3_MAX) {
			data.finished = true;
			data.ticksUntilNextDrop = 0L;
			data.warningBroadcasted = false;
			broadcast(world, new ChatComponentTranslation("mnga.europa.drop.final_lost"));
		} else {
			data.ticksUntilNextDrop = DROP_INTERVAL_TICKS;
			data.warningBroadcasted = false;
			data.stageCapNotified = false;
		}
		data.markDirty();
		return true;
	}

	/** 在信标周围半径 2..7 格内按环筛选平坦、露天、无障碍且不重复的落点 (x, z)。 */
	private static List<int[]> findDropSpots(World world, int bx, int by, int bz, int needed, Random rng) {
		List<int[]> chosen = new ArrayList<int[]>(needed);
		Set<Long> used = new HashSet<Long>();
		Block acidSea = com.makentmgreatagain.init.ModBlocks.acid_nuclear_seawater;

		for(int radius = 2; radius <= 7 && chosen.size() < needed; radius++) {
			List<int[]> ring = new ArrayList<int[]>();
			for(int dx = -radius; dx <= radius; dx++) {
				for(int dz = -radius; dz <= radius; dz++) {
					if(Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
					ring.add(new int[] { bx + dx, bz + dz });
				}
			}
			Collections.shuffle(ring, rng);

			for(int i = 0; i < ring.size() && chosen.size() < needed; i++) {
				int tx = ring.get(i)[0];
				int tz = ring.get(i)[1];
				if(!world.blockExists(tx, by, tz)) continue;
				long key = (((long) tx) << 32) ^ (tz & 0xFFFFFFFFL);
				if(used.contains(key)) continue;

				int topY = world.getTopSolidOrLiquidBlock(tx, tz) - 1;
				if(topY < by - 4 || topY > by + 2) continue;

				Block floor = world.getBlock(tx, topY, tz);
				if(floor == null || floor.isAir(world, tx, topY, tz)) continue;
				if(floor.getMaterial().isLiquid() || floor == acidSea) continue;
				if(floor == ModBlocks.crate_supply || floor == com.makentmgreatagain.init.ModBlocks.orbital_drop_beacon) continue;
				if(!floor.isOpaqueCube() && floor != ModBlocks.steel_grate) continue;

				Block above = world.getBlock(tx, topY + 1, tz);
				if(above != null && !above.isAir(world, tx, topY + 1, tz)) continue;
				if(world.getTileEntity(tx, topY + 1, tz) != null) continue;
				if(!world.canBlockSeeTheSky(tx, topY + 1, tz)) continue;

				used.add(key);
				chosen.add(new int[] { tx, tz });
			}
		}
		return chosen;
	}

	// =========================================================================
	// 三阶段严格不越级物资池
	// =========================================================================

	/** 第 1 阶段（最多 10 批）：只给武器、弹药与建筑材料（首波拆出独立弹药箱，含 10 组左右弹药且保底 9mm）。 */
	private static void addStage1Crates(List<List<ItemStack>> out, Random rng, boolean firstBatch) {
		if(firstBatch) {
			out.add(rollStage1FirstBatchAmmoCrate(rng));
			out.add(rollStage1WeaponsAndAmmo(rng, true, false));
			out.add(rollStage1BuildingMaterials(rng));
		} else {
			out.add(rollStage1WeaponsAndAmmo(rng, false, true));
			out.add(rollStage1BuildingMaterials(rng));
			if(rng.nextBoolean()) {
				out.add(rollStage1BuildingMaterials(rng));
			}
		}
	}

	/** 第 1 批专属弹药补给箱：约 10 组（含 6 组 9mm 常规/全金属被甲弹 + 4 组多口径步枪/手枪/霰弹）。 */
	private static List<ItemStack> rollStage1FirstBatchAmmoCrate(Random rng) {
		List<ItemStack> list = new ArrayList<ItemStack>(10);
		if(ModItems.ammo_standard != null) {
			// 保底 6 组 9mm（4 组普通 P9_SP + 2 组穿甲/被甲 P9_FMJ，直接兼容哨兵炮塔与冲锋枪）
			for(int i = 0; i < 4; i++) {
				list.add(new ItemStack(ModItems.ammo_standard, 64, GunFactory.EnumAmmo.P9_SP.ordinal()));
			}
			for(int i = 0; i < 2; i++) {
				list.add(new ItemStack(ModItems.ammo_standard, 64, GunFactory.EnumAmmo.P9_FMJ.ordinal()));
			}
			// 其余 4 组常见早期~中前期标准弹药，总计 10 组
			GunFactory.EnumAmmo[] extraPool = new GunFactory.EnumAmmo[] {
				GunFactory.EnumAmmo.M357_SP,
				GunFactory.EnumAmmo.M44_SP,
				GunFactory.EnumAmmo.P45_SP,
				GunFactory.EnumAmmo.R556_SP,
				GunFactory.EnumAmmo.R762_SP,
				GunFactory.EnumAmmo.G12,
				GunFactory.EnumAmmo.G12_SLUG
			};
			for(int i = 0; i < 4; i++) {
				GunFactory.EnumAmmo ammo = extraPool[rng.nextInt(extraPool.length)];
				int amt = (ammo == GunFactory.EnumAmmo.G12 || ammo == GunFactory.EnumAmmo.G12_SLUG) ? 48 : 64;
				list.add(new ItemStack(ModItems.ammo_standard, amt, ammo.ordinal()));
			}
		}
		return list;
	}

	private static List<ItemStack> rollStage1WeaponsAndAmmo(Random rng, boolean includeCrowbar) {
		return rollStage1WeaponsAndAmmo(rng, includeCrowbar, true);
	}

	private static List<ItemStack> rollStage1WeaponsAndAmmo(Random rng, boolean includeCrowbar, boolean includeAmmo) {
		List<ItemStack> list = new ArrayList<ItemStack>();
		if(includeCrowbar && ModItems.crowbar != null) {
			list.add(new ItemStack(ModItems.crowbar, 1));
		}

		// 早期~中前期实弹常规枪械（严禁星辉/粒子/核武器）
		Item[] guns = new Item[] {
			ModItems.gun_light_revolver,
			ModItems.gun_heavy_revolver,
			ModItems.gun_henry,
			ModItems.gun_greasegun,
			ModItems.gun_maresleg,
			ModItems.gun_carbine,
			ModItems.gun_am180,
			ModItems.gun_double_barrel,
			ModItems.gun_uzi,
			ModItems.gun_liberator
		};
		if(includeCrowbar || rng.nextInt(10) < 7) {
			Item picked = pickNonNull(guns, rng);
			if(picked != null) {
				list.add(new ItemStack(picked, 1));
			}
		}

		// 武器维修包
		if(ModItems.gun_kit_1 != null && (includeCrowbar || rng.nextInt(3) != 0)) {
			list.add(new ItemStack(ModItems.gun_kit_1, 1 + rng.nextInt(2)));
		}

		// 常规实弹与哨兵炮塔弹药（后续批次每批保底 2 组 9mm + 3 组混装 = 5 组）
		if(includeAmmo && ModItems.ammo_standard != null) {
			list.add(new ItemStack(ModItems.ammo_standard, 64, GunFactory.EnumAmmo.P9_SP.ordinal()));
			list.add(new ItemStack(ModItems.ammo_standard, 64,
					rng.nextBoolean() ? GunFactory.EnumAmmo.P9_SP.ordinal() : GunFactory.EnumAmmo.P9_FMJ.ordinal()));
			GunFactory.EnumAmmo[] ammoPool = new GunFactory.EnumAmmo[] {
				GunFactory.EnumAmmo.M357_SP,
				GunFactory.EnumAmmo.M44_SP,
				GunFactory.EnumAmmo.P45_SP,
				GunFactory.EnumAmmo.R556_SP,
				GunFactory.EnumAmmo.R762_SP,
				GunFactory.EnumAmmo.G12,
				GunFactory.EnumAmmo.G12_SLUG
			};
			for(int i = 0; i < 3; i++) {
				GunFactory.EnumAmmo ammo = ammoPool[rng.nextInt(ammoPool.length)];
				int amt = (ammo == GunFactory.EnumAmmo.G12 || ammo == GunFactory.EnumAmmo.G12_SLUG)
						? (32 + rng.nextInt(17)) : (48 + rng.nextInt(17));
				list.add(new ItemStack(ModItems.ammo_standard, amt, ammo.ordinal()));
			}
		}
		return list;
	}

	private static List<ItemStack> rollStage1BuildingMaterials(Random rng) {
		List<ItemStack> list = new ArrayList<ItemStack>();
		int extHazard = BlockConcreteColoredExt.EnumConcreteType.HAZARD.ordinal();
		int extStripe = BlockConcreteColoredExt.EnumConcreteType.MACHINE_STRIPE.ordinal();
		int extMachine = BlockConcreteColoredExt.EnumConcreteType.MACHINE.ordinal();
		Block glass = com.makentmgreatagain.init.ModBlocks.glass_erbium != null
				? com.makentmgreatagain.init.ModBlocks.glass_erbium : ModBlocks.glass_boron;

		ItemStack[] pool = new ItemStack[] {
			ModBlocks.concrete_colored != null ? new ItemStack(ModBlocks.concrete_colored, 64, COL_WHITE) : null,
			ModBlocks.concrete_colored != null ? new ItemStack(ModBlocks.concrete_colored, 64, COL_GRAY) : null,
			ModBlocks.concrete_colored != null ? new ItemStack(ModBlocks.concrete_colored, 64, COL_LIGHT_GRAY) : null,
			ModBlocks.concrete_colored != null ? new ItemStack(ModBlocks.concrete_colored, 32, COL_ORANGE) : null,
			ModBlocks.concrete_smooth != null ? new ItemStack(ModBlocks.concrete_smooth, 64, 0) : null,
			ModBlocks.concrete != null ? new ItemStack(ModBlocks.concrete, 64, 0) : null,
			ModBlocks.concrete_colored_ext != null ? new ItemStack(ModBlocks.concrete_colored_ext, 32, extHazard) : null,
			ModBlocks.concrete_colored_ext != null ? new ItemStack(ModBlocks.concrete_colored_ext, 32, extStripe) : null,
			ModBlocks.concrete_colored_ext != null ? new ItemStack(ModBlocks.concrete_colored_ext, 32, extMachine) : null,
			ModBlocks.steel_grate != null ? new ItemStack(ModBlocks.steel_grate, 64, 7) : null,
			ModBlocks.steel_scaffold != null ? new ItemStack(ModBlocks.steel_scaffold, 32, 0) : null,
			ModBlocks.fence_metal != null ? new ItemStack(ModBlocks.fence_metal, 32, 0) : null,
			glass != null ? new ItemStack(glass, 32, 0) : null,
			ModBlocks.spotlight_fluoro != null ? new ItemStack(ModBlocks.spotlight_fluoro, 8, 0) : null,
			ModBlocks.spotlight_incandescent != null ? new ItemStack(ModBlocks.spotlight_incandescent, 8, 0) : null,
			new ItemStack(Blocks.brick_block, 48, 0)
		};

		for(int i = 0; i < 4; i++) {
			ItemStack st = pickNonNullStack(pool, rng);
			if(st != null) list.add(st.copy());
		}
		return list;
	}

	/** 第 2 阶段（做出化工厂解锁，最多 8 批）：纯燃料补给（固体燃料 + 常规液体燃料，2~3 箱）。 */
	private static void addStage2Crates(List<List<ItemStack>> out, Random rng) {
		out.add(rollStage2SolidFuels(rng));
		out.add(rollStage2LiquidFuels(rng));
		if(rng.nextBoolean()) {
			out.add(rollStage2SolidFuels(rng));
		}
	}

	private static List<ItemStack> rollStage2SolidFuels(Random rng) {
		List<ItemStack> list = new ArrayList<ItemStack>();
		ItemStack[] pool = new ItemStack[] {
			new ItemStack(Blocks.coal_block, 16 + rng.nextInt(17)),
			new ItemStack(Items.coal, 48 + rng.nextInt(17), 0),
			new ItemStack(Items.coal, 48 + rng.nextInt(17), 1),
			ModItems.coke != null ? new ItemStack(ModItems.coke, 32 + rng.nextInt(17), ItemEnums.EnumCokeType.COAL.ordinal()) : null,
			ModItems.coke != null ? new ItemStack(ModItems.coke, 32 + rng.nextInt(17), ItemEnums.EnumCokeType.PETROLEUM.ordinal()) : null,
			ModItems.lignite != null ? new ItemStack(ModItems.lignite, 48 + rng.nextInt(17)) : null,
			ModItems.briquette != null ? new ItemStack(ModItems.briquette, 32 + rng.nextInt(17), ItemEnums.EnumBriquetteType.COAL.ordinal()) : null,
			ModItems.briquette != null ? new ItemStack(ModItems.briquette, 32 + rng.nextInt(17), ItemEnums.EnumBriquetteType.WOOD.ordinal()) : null,
			ModItems.solid_fuel != null ? new ItemStack(ModItems.solid_fuel, 16 + rng.nextInt(17)) : null
		};
		for(int i = 0; i < 4; i++) {
			ItemStack st = pickNonNullStack(pool, rng);
			if(st != null) list.add(st.copy());
		}
		return list;
	}

	private static List<ItemStack> rollStage2LiquidFuels(Random rng) {
		List<ItemStack> list = new ArrayList<ItemStack>();
		FluidType[] fuels = new FluidType[] {
			Fluids.HEATINGOIL,
			Fluids.DIESEL,
			Fluids.KEROSENE,
			Fluids.GASOLINE,
			Fluids.COALOIL,
			Fluids.ETHANOL
		};
		Item barrel = ModItems.fluid_barrel_full != null ? ModItems.fluid_barrel_full : ModItems.fluid_tank_full;
		boolean isBarrel = (barrel == ModItems.fluid_barrel_full);
		if(barrel != null) {
			for(int i = 0; i < 3; i++) {
				FluidType ft = fuels[rng.nextInt(fuels.length)];
				if(ft != null && !ft.hasNoContainer()) {
					int amt = isBarrel ? (2 + rng.nextInt(3)) : (8 + rng.nextInt(9));
					list.add(new ItemStack(barrel, amt, ft.getID()));
				}
			}
		}
		// 补充一组煤炭块或固体燃料兜底
		list.add(new ItemStack(Blocks.coal_block, 12 + rng.nextInt(13)));
		return list;
	}

	/** 第 3 阶段（做出大型催化化工厂解锁，最多 6 批）：基础化工品（橡胶、聚合物等，严禁任何塑料类）。 */
	private static void addStage3Crates(List<List<ItemStack>> out, Random rng) {
		out.add(rollStage3Chemicals(rng, true));
		out.add(rollStage3Chemicals(rng, false));
		if(rng.nextBoolean()) {
			out.add(rollStage3Chemicals(rng, false));
		}
	}

	private static List<ItemStack> rollStage3Chemicals(Random rng, boolean guaranteedElastomer) {
		List<ItemStack> list = new ArrayList<ItemStack>();
		// 每批保底包含橡胶与聚合物，严禁 PVC / 电木 / PEEK / 德什 等塑料或更高阶产物
		if(guaranteedElastomer) {
			if(ModItems.ingot_rubber != null) {
				list.add(new ItemStack(ModItems.ingot_rubber, 20 + rng.nextInt(13)));
			}
			if(ModItems.ingot_polymer != null) {
				list.add(new ItemStack(ModItems.ingot_polymer, 20 + rng.nextInt(13)));
			}
		}

		ItemStack[] pool = new ItemStack[] {
			ModItems.ingot_rubber != null ? new ItemStack(ModItems.ingot_rubber, 16 + rng.nextInt(17)) : null,
			ModItems.ingot_polymer != null ? new ItemStack(ModItems.ingot_polymer, 16 + rng.nextInt(17)) : null,
			ModItems.sulfur != null ? new ItemStack(ModItems.sulfur, 32 + rng.nextInt(33)) : null,
			ModItems.niter != null ? new ItemStack(ModItems.niter, 32 + rng.nextInt(33)) : null,
			ModItems.powder_quartz != null ? new ItemStack(ModItems.powder_quartz, 24 + rng.nextInt(25)) : null,
			ModItems.powder_coal != null ? new ItemStack(ModItems.powder_coal, 32 + rng.nextInt(33)) : null,
			ModItems.oil_tar != null ? new ItemStack(ModItems.oil_tar, 24 + rng.nextInt(17), ItemEnums.EnumTarType.CRUDE.ordinal()) : null,
			ModItems.oil_tar != null ? new ItemStack(ModItems.oil_tar, 24 + rng.nextInt(17), ItemEnums.EnumTarType.COAL.ordinal()) : null,
			ModItems.catalyst_clay != null ? new ItemStack(ModItems.catalyst_clay, 16 + rng.nextInt(17)) : null,
			new ItemStack(Items.slime_ball, 24 + rng.nextInt(17))
		};
		int picks = guaranteedElastomer ? 2 : 4;
		for(int i = 0; i < picks; i++) {
			ItemStack st = pickNonNullStack(pool, rng);
			if(st != null) list.add(st.copy());
		}
		return list;
	}

	private static Item pickNonNull(Item[] arr, Random rng) {
		for(int tries = 0; tries < 10; tries++) {
			Item it = arr[rng.nextInt(arr.length)];
			if(it != null) return it;
		}
		for(int i = 0; i < arr.length; i++) {
			if(arr[i] != null) return arr[i];
		}
		return null;
	}

	private static ItemStack pickNonNullStack(ItemStack[] arr, Random rng) {
		for(int tries = 0; tries < 10; tries++) {
			ItemStack st = arr[rng.nextInt(arr.length)];
			if(st != null) return st;
		}
		for(int i = 0; i < arr.length; i++) {
			if(arr[i] != null) return arr[i];
		}
		return null;
	}

	// =========================================================================
	// 状态查询与播报工具
	// =========================================================================

	public static void sendStatusToPlayer(World world, EntityPlayer player) {
		DropData data = get(world);
		if(data == null || player == null) return;

		if(data.finished) {
			player.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.status.finished"));
			return;
		}

		String stageNameKey = "mnga.europa.drop.stage." + data.stage;
		int sent = getCurrentStageSent(data);
		int max = getCurrentStageMax(data.stage);
		int pending = data.pendingStage1 + data.pendingStage2;

		player.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.status.header",
				Integer.valueOf(data.stage),
				new ChatComponentTranslation(stageNameKey),
				Integer.valueOf(sent), Integer.valueOf(max)));

		if(pending > 0) {
			player.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.status.pending",
					Integer.valueOf(pending)));
		}

		if(isCurrentStageCapped(data) && pending == 0) {
			String unlockKey = (data.stage == 1) ? "mnga.europa.drop.status.wait_stage2" : "mnga.europa.drop.status.wait_stage3";
			player.addChatMessage(new ChatComponentTranslation(unlockKey));
		} else {
			long sec = Math.max(0L, data.ticksUntilNextDrop / 20L);
			long min = sec / 60L;
			long remSec = sec % 60L;
			String timeStr = String.format("%02d:%02d", Long.valueOf(min), Long.valueOf(remSec));
			player.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.status.timer", timeStr));
		}

		if(data.hasBeacon) {
			boolean skyOk = world.blockExists(data.beaconX, data.beaconY, data.beaconZ)
					&& world.canBlockSeeTheSky(data.beaconX, data.beaconY + 1, data.beaconZ);
			player.addChatMessage(new ChatComponentTranslation(
					skyOk ? "mnga.europa.drop.status.beacon_ok" : "mnga.europa.drop.status.beacon_blocked",
					Integer.valueOf(data.beaconX), Integer.valueOf(data.beaconY), Integer.valueOf(data.beaconZ)));
		} else {
			player.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.status.no_beacon"));
		}
	}

	public static void reset(World world) {
		DropData data = get(world);
		if(data == null) return;
		data.stage = 1;
		data.stage1Sent = 0;
		data.stage2Sent = 0;
		data.stage3Sent = 0;
		data.pendingStage1 = 0;
		data.pendingStage2 = 0;
		data.ticksUntilNextDrop = INITIAL_DELAY_TICKS;
		data.warningBroadcasted = false;
		data.stageCapNotified = false;
		data.finished = false;
		data.markDirty();
	}

	private static void broadcast(World world, ChatComponentTranslation msg) {
		if(world == null || world.playerEntities == null) return;
		for(int i = 0; i < world.playerEntities.size(); i++) {
			Object o = world.playerEntities.get(i);
			if(o instanceof EntityPlayer) {
				((EntityPlayer) o).addChatMessage(msg);
			}
		}
	}
}
