package com.makentmgreatagain.europa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import com.hbm.handler.HazmatRegistry;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.tileentity.machine.TileEntityMachinePumpBase;
import com.hbm.tileentity.machine.TileEntityMachineTeleporter;
import com.hbm.util.ArmorRegistry;
import com.hbm.util.ArmorRegistry.HazardClass;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModFluids;
import com.makentmgreatagain.init.ModItems;
import com.makentmgreatagain.init.ModNetwork;
import com.makentmgreatagain.packet.EuropaAtmosphereSyncPacket;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.command.CommandDifficulty;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.EnumDifficulty;
import net.minecraftforge.event.CommandEvent;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockLilyPad;
import net.minecraft.block.BlockVine;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.terraingen.SaplingGrowTreeEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

/**
 * 「欧罗巴失联」第 1 期事件处理器：
 * <ul>
 *   <li>铁桶舀取「酸腐核海水」直接销毁铁桶，并对玩家施加 25 秒中毒 III + 5 秒反胃；</li>
 *   <li>彻底封禁「欧罗巴失联」维度内的下界与末地传送门（点火/蔓延/发射器/末影之眼/指令/模组传送全路径拦截）；</li>
 *   <li>新建「欧罗巴失联」世界时锁定出生点于 (0, 66, 0) 并搭建临时 9×9 落脚平台，方便玩家落脚与手建孤台 NBT。</li>
 * </ul>
 */
public class EuropaLostEventHandler {

	private static final Set<World> GUARDED_WORLDS = Collections.newSetFromMap(new WeakHashMap<World, Boolean>());
	private static final Map<UUID, Integer> ATMOS_EXPOSURE = new HashMap<UUID, Integer>();
	private static final Map<UUID, AtmosSyncSnapshot> LAST_SYNC = new HashMap<UUID, AtmosSyncSnapshot>();
	private static final Map<UUID, Long> HYPOXIA_HINT_COOLDOWN = new HashMap<UUID, Long>();
	private static final Map<UUID, Long> TOXIC_HINT_COOLDOWN = new HashMap<UUID, Long>();
	private static final Map<UUID, Long> CORROSIVE_HINT_COOLDOWN = new HashMap<UUID, Long>();
	private static final Map<UUID, Integer> PENDING_RELOG_RETURN = new HashMap<UUID, Integer>();
	/** 航天版欧罗巴存档：记录每个在线玩家最近一次合法位置快照，用于非法跨维后精准回退原位。 */
	private static final Map<UUID, PlayerPosSnapshot> LAST_VALID_POS = new HashMap<UUID, PlayerPosSnapshot>();
	/** 航天版欧罗巴存档：非法非航天跨维延迟回退队列（延迟 1~2 tick，避免与第三方传送器尾包冲突）。 */
	private static final Map<UUID, PendingDimRevert> PENDING_ILLEGAL_DIM_REVERT = new HashMap<UUID, PendingDimRevert>();
	private static final String TAG_HALONITER_VER = "mnga_haloniter_v";

	private static final class PlayerPosSnapshot {
		final int dim;
		final double x, y, z;
		final float yaw, pitch;

		PlayerPosSnapshot(int dim, double x, double y, double z, float yaw, float pitch) {
			this.dim = dim;
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
			this.pitch = pitch;
		}
	}

	private static final class PendingDimRevert {
		int ticksLeft;
		final PlayerPosSnapshot snapshot;

		PendingDimRevert(int ticksLeft, PlayerPosSnapshot snapshot) {
			this.ticksLeft = ticksLeft;
			this.snapshot = snapshot;
		}
	}

	/** 判定当前跨维调用栈是否源自 NTM: Space 原生航天/轨道跳转（火箭、星际传送器、轨道站等位于 com.hbm.dim.*）。 */
	private static boolean isSpacecraftDimensionTransfer() {
		StackTraceElement[] stack = Thread.currentThread().getStackTrace();
		if(stack == null) return false;
		for(int i = 0; i < stack.length; i++) {
			String clsName = stack[i].getClassName();
			if(clsName != null && clsName.contains("com.hbm.dim.")) {
				return true;
			}
		}
		return false;
	}
	private static final int HALONITER_RETROGEN_CHUNKS_PER_TICK = 4;
	private static final Object HALONITER_QUEUE_LOCK = new Object();
	private static final Map<Integer, ArrayDeque<Long>> PENDING_HALONITER_QUEUE = new HashMap<Integer, ArrayDeque<Long>>();
	private static final Map<Integer, Set<Long>> PENDING_HALONITER_SET = new HashMap<Integer, Set<Long>>();

	private static final class AtmosSyncSnapshot {
		final boolean inEuropa;
		final int dim;
		final int hazeMilli;
		final byte roomStatus;
		final int o2Permille;
		final int co2Permille;
		final int otherPermille;
		final int pressureTenths;
		final byte hazardFlags;
		final boolean hasDetector;
		final int volume;
		final int otherTypes;

		AtmosSyncSnapshot(boolean inEuropa, int dim, int hazeMilli, byte roomStatus,
				int o2Permille, int co2Permille, int otherPermille, int pressureTenths,
				byte hazardFlags, boolean hasDetector, int volume, int otherTypes) {
			this.inEuropa = inEuropa;
			this.dim = dim;
			this.hazeMilli = hazeMilli;
			this.roomStatus = roomStatus;
			this.o2Permille = o2Permille;
			this.co2Permille = co2Permille;
			this.otherPermille = otherPermille;
			this.pressureTenths = pressureTenths;
			this.hazardFlags = hazardFlags;
			this.hasDetector = hasDetector;
			this.volume = volume;
			this.otherTypes = otherTypes;
		}

		boolean matches(AtmosSyncSnapshot o) {
			return o != null
					&& inEuropa == o.inEuropa
					&& dim == o.dim
					&& Math.abs(hazeMilli - o.hazeMilli) < 10
					&& roomStatus == o.roomStatus
					&& o2Permille == o.o2Permille
					&& co2Permille == o.co2Permille
					&& otherPermille == o.otherPermille
					&& pressureTenths == o.pressureTenths
					&& hazardFlags == o.hazardFlags
					&& hasDetector == o.hasDetector
					&& volume == o.volume
					&& otherTypes == o.otherTypes;
		}
	}
	private static final List<PendingEnvAction> PENDING_ENV = new ArrayList<PendingEnvAction>();
	private static final String TAG_INITIAL_SPAWNED = "mnga_europa_initial_spawned";
	private static final String TAG_RECIPE_NOTICE_SHOWN = "mnga_recipe_force_upgrade_notice_shown";
	public static final DamageSource DMG_ACID_MIST = new DamageSource("mnga.acid_mist").setDamageBypassesArmor();
	public static final DamageSource DMG_ACID_RAIN = new DamageSource("mnga.acid_rain").setDamageBypassesArmor();
	public static final DamageSource DMG_HYPOXIA = new DamageSource("mnga.hypoxia").setDamageBypassesArmor();
	public static final DamageSource DMG_TOXIC_GAS = new DamageSource("mnga.toxic_gas").setDamageBypassesArmor();

	private static final class PendingEnvAction {
		final int dimId;
		final int x, y, z;
		final long triggerTick;

		PendingEnvAction(int dimId, int x, int y, int z, long triggerTick) {
			this.dimId = dimId;
			this.x = x;
			this.y = y;
			this.z = z;
			this.triggerTick = triggerTick;
		}
	}

	private static void queueOutdoorEnvCheck(World world, int x, int y, int z, int delayTicks) {
		if(world == null || world.isRemote || world.provider == null) return;
		if(PENDING_ENV.size() >= 256) return;
		int dim = world.provider.dimensionId;
		for(int i = 0; i < PENDING_ENV.size(); i++) {
			PendingEnvAction p = PENDING_ENV.get(i);
			if(p.dimId == dim && p.x == x && p.y == y && p.z == z) return;
		}
		PENDING_ENV.add(new PendingEnvAction(dim, x, y, z, world.getTotalWorldTime() + delayTicks));
	}

	@SubscribeEvent
	public void onFillBucket(FillBucketEvent event) {
		if(event == null || event.current == null || event.target == null || event.world == null) return;
		if(event.current.getItem() != Items.bucket) return;
		if(event.target.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;
		if(ModBlocks.acid_nuclear_seawater == null) return;

		int x = event.target.blockX;
		int y = event.target.blockY;
		int z = event.target.blockZ;
		Block hit = event.world.getBlock(x, y, z);
		boolean hitAcid = (hit == ModBlocks.acid_nuclear_seawater);
		if(!hitAcid) {
			int ax = x, ay = y, az = z;
			switch(event.target.sideHit) {
			case 0: ay--; break;
			case 1: ay++; break;
			case 2: az--; break;
			case 3: az++; break;
			case 4: ax--; break;
			case 5: ax++; break;
			default: break;
			}
			if(event.world.getBlock(ax, ay, az) == ModBlocks.acid_nuclear_seawater) {
				hitAcid = true;
				x = ax; y = ay; z = az;
			}
		}
		if(!hitAcid) return;

		// 强酸直接蚀毁铁桶，严禁盛装
		event.setResult(Event.Result.DENY);
		event.setCanceled(true);

		EntityPlayer player = event.entityPlayer;
		if(!event.world.isRemote && player != null) {
			if(!player.capabilities.isCreativeMode) {
				event.current.stackSize--;
				if(event.current.stackSize <= 0) {
					player.destroyCurrentEquippedItem();
				}
				player.inventory.markDirty();
				player.inventoryContainer.detectAndSendChanges();
			}
			// 25 秒中毒 III (amplifier = 2) + 5 秒反胃
			player.addPotionEffect(new PotionEffect(Potion.poison.id, 20 * 25, 2));
			player.addPotionEffect(new PotionEffect(Potion.confusion.id, 20 * 5, 0));
			event.world.playSoundAtEntity(player, "random.fizz", 0.9F, 0.75F + event.world.rand.nextFloat() * 0.25F);
		} else if(event.world.isRemote) {
			for(int i = 0; i < 12; i++) {
				event.world.spawnParticle(i % 2 == 0 ? "smoke" : "mobSpell",
						x + 0.5D + (event.world.rand.nextDouble() - 0.5D) * 0.7D,
						y + 0.95D,
						z + 0.5D + (event.world.rand.nextDouble() - 0.5D) * 0.7D,
						0.45D, 0.55D, 0.12D);
			}
		}
	}

	/**
	 * 酸腐核海水粘稠阻尼：生物或玩家在海水中移动时，将水中推进速度精准压至普通水中的 50%
	 * （两端每 tick 仅施加一次，避免接触多个方块时叠乘卡死；创造飞行不受影响）。
	 */
	@SubscribeEvent
	public void onLivingUpdate(LivingUpdateEvent event) {
		if(event == null || event.entityLiving == null) return;
		EntityLivingBase living = event.entityLiving;
		if(living.worldObj == null || ModBlocks.acid_nuclear_seawater == null) return;
		if(!living.isInWater()) return;
		if(living instanceof com.makentmgreatagain.europa.entity.EntityEuropaFish
				|| living instanceof com.makentmgreatagain.europa.entity.EntitySeabedCentipede) return;
		if(living instanceof EntityPlayer) {
			EntityPlayer player = (EntityPlayer) living;
			if(player.capabilities.isFlying) return;
			if(ItemAcidFlippersMod.hasEquipped(player)) {
				// 佩戴靴子「耐酸脚蹼」：完全抵消酸腐核海水 50% 粘稠减速（恢复至与原版水中一致的速度），
				// 并在水中/酸海中支持按住 Shift 顺畅下潜（与 Space 上浮速度相当）
				if(player.isSneaking() && !player.onGround) {
					player.motionY = Math.max(-0.22D, player.motionY - 0.045D);
				}
				return;
			}
		}

		int bx = MathHelper.floor_double(living.posX);
		int bz = MathHelper.floor_double(living.posZ);
		int byFeet = MathHelper.floor_double(living.boundingBox.minY + 0.15D);
		int byMid = MathHelper.floor_double(living.boundingBox.minY + living.height * 0.5D);
		Block bFeet = living.worldObj.getBlock(bx, byFeet, bz);
		Block bMid = living.worldObj.getBlock(bx, byMid, bz);
		if(bFeet != ModBlocks.acid_nuclear_seawater && bMid != ModBlocks.acid_nuclear_seawater) return;

		// 原版水中每 tick 末乘 0.8，在 onUpdate 起始乘 0.75 可使稳态移速正好为普通水的 50%
		living.motionX *= 0.75D;
		living.motionZ *= 0.75D;
		// 垂直游泳同比例降速至 50%，贴岸登台跳跃(isCollidedHorizontally && motionY > 0.15)不拦截
		if(living.motionY > 0.0D && !(living.isCollidedHorizontally && living.motionY > 0.15D)) {
			living.motionY *= 0.75D;
		} else if(living.motionY < -0.02D) {
			living.motionY *= 0.82D;
		}
	}

	/**
	 * 欧罗巴大气与深海呼吸核心逻辑（每 tick 运行，纯服务端）：
	 * <ul>
	 *   <li><b>潜入海底（酸腐核海水/水下）</b>：必须佩戴有氧 PLSS（每 10t 消耗 2 mB 氧气并维持满氧）；
	 *       无 PLSS 或氧尽时持续加速扣除氧气条直至窒息，不可用防毒面具替代。</li>
	 *   <li><b>身处正压洁净室内</b>：呼吸完全安全，不消耗 PLSS 氧气，大气暴露计时迅速清零。</li>
	 *   <li><b>暴露于欧罗巴有毒大气</b>：
	 *     <ol>
	 *       <li>佩戴有氧 PLSS：无需防毒面具，每 10t 消耗 1 mB 氧气维持安全呼吸；</li>
	 *       <li>未戴有氧 PLSS 但佩戴防毒面具/防化头盔：大气滤毒安全；</li>
	 *       <li>完全无防护：5s (100t) 后持续中毒 I + 缓慢 I；再 10s (300t) 后升级为中毒 II + 缓慢 II；
	 *           再 10s (500t) 后中毒替换为凋零 II + 缓慢 III。</li>
	 *     </ol>
	 *   </li>
	 * </ul>
	 */
	@SubscribeEvent
	public void onEuropaAtmosphereAndSubseaTick(LivingUpdateEvent event) {
		if(event == null || event.entityLiving == null) return;
		if(!(event.entityLiving instanceof EntityPlayer)) {
			tickNonPlayerAtmosphere(event.entityLiving);
			return;
		}
		EntityPlayer player = (EntityPlayer) event.entityLiving;
		if(player.worldObj == null || player.worldObj.isRemote) return;
		UUID uid = player.getUniqueID();

		if(!player.isEntityAlive() || !EuropaLostMode.isEuropaWorld(player.worldObj)) {
			ATMOS_EXPOSURE.remove(uid);
			HYPOXIA_HINT_COOLDOWN.remove(uid);
			TOXIC_HINT_COOLDOWN.remove(uid);
			CORROSIVE_HINT_COOLDOWN.remove(uid);
			if(LAST_SYNC.remove(uid) != null && player instanceof EntityPlayerMP && ModNetwork.NETWORK != null) {
				int dim = player.worldObj.provider != null ? player.worldObj.provider.dimensionId : player.dimension;
				ModNetwork.NETWORK.sendTo(new EuropaAtmosphereSyncPacket(0.0F, false, dim), (EntityPlayerMP) player);
			}
			return;
		}

		// 欧罗巴大气与深海环境禁止夜视效果：任意来源（药水/喷溅/指令/护甲/酒酿）立即清除
		if(player.isPotionActive(Potion.nightVision)) {
			player.removePotionEffect(Potion.nightVision.id);
		}

		int px = MathHelper.floor_double(player.posX);
		int pyEye = MathHelper.floor_double(player.posY + player.getEyeHeight());
		int pz = MathHelper.floor_double(player.posZ);
		Block eyeBlock = player.worldObj.getBlock(px, pyEye, pz);
		boolean submerged = (eyeBlock == ModBlocks.acid_nuclear_seawater || eyeBlock == Blocks.water || eyeBlock == Blocks.flowing_water);

		// 同步当前坐标雾霾浓度与所在舱室气池状态至客户端（含创造模式，便于实时查看 O2/CO2/杂气与泄压状态）
		EuropaRoomAtmosphere roomAtm = EuropaCleanRoomManager.getRoomAtmosphereAt(player.worldObj, px, pyEye, pz);
		float roomHaze = roomAtm != null ? roomAtm.getEffectiveHaze() : 1.0F;
		if(roomHaze > 0.0F && (EuropaSpaceCompat.isBreathableBySpaceModAt(player.worldObj, px, pyEye, pz)
				|| EuropaSpaceCompat.isBreathableBySpaceModAt(player.worldObj, px, MathHelper.floor_double(player.posY + 0.5D), pz))) {
			roomHaze = 0.0F;
		}
		syncAtmosphereToClient(player, roomHaze, roomAtm);

		if(player.capabilities.isCreativeMode) {
			ATMOS_EXPOSURE.remove(uid);
			return;
		}
		boolean deductTick = (player.ticksExisted % 10) == 0;
		boolean secondTick = (player.ticksExisted % 20) == 0;

		// ---- 情况 A：潜入海底（强制要求有氧 PLSS，消耗氧气） ----
		if(submerged) {
			decayExposure(uid, 4);
			boolean plssOk = hasActivePlssAndConsume(player, 2, deductTick);
			if(plssOk) {
				player.setAir(300);
			} else {
				// 无 PLSS 或氧气耗尽：持续加速扣氧气（屏蔽常规潜水附魔/呼吸拖延），耗尽立即窒息
				int nextAir = player.getAir() - 2;
				if(nextAir <= -20) {
					player.setAir(0);
					player.attackEntityFrom(DamageSource.drown, 2.0F);
				} else {
					player.setAir(nextAir);
				}
			}
			return;
		}

		// ---- 情况 B：身处正压空气洗涤机维持的洁净室（或正在缓慢泄压的舱室）----
		if(roomAtm != null && roomAtm.getRawAirRatio() < 0.35F) {
			decayExposure(uid, 4);
			boolean wearingFueledPlss = isWearingFueledPlss(player);
			boolean nativeSpaceBreathable = EuropaSpaceCompat.isBreathableByNativeSpaceMod(player);
			float o2Ratio = roomAtm.getO2Ratio();
			float[] hz = roomAtm.computeHazardGasRatios();
			float toxicRatio = hz[0];
			float corrosiveRatio = hz[1];

			if(wearingFueledPlss) {
				// 穿戴有氧 PLSS 时不消耗房间氧气且免疫缺氧/毒气；若航天版原生制氧尚未覆盖且低氧，或毒气超标，则由 PLSS 自身按室外速率供氧
				if((!nativeSpaceBreathable && o2Ratio < 0.15F) || toxicRatio >= 0.02F) {
					hasActivePlssAndConsume(player, 1, deductTick);
				}
			} else if(!nativeSpaceBreathable && secondTick) {
				// 未戴有氧 PLSS 且航天版原生制氧机未供氧：单人呼吸消耗 80 mB/s O2，产出 80 mB/s CO2
				roomAtm.consumeOxygenProduceCO2(80.0F, false);
				o2Ratio = roomAtm.getO2Ratio();

				if(o2Ratio < 0.05F) {
					// < 5%：严重窒息
					player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 1));
					player.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 45, 1));
					player.attackEntityFrom(DMG_HYPOXIA, 4.0F);
					sendRateLimitedHint(player, HYPOXIA_HINT_COOLDOWN, "mnga.europa.hypoxia.suffocating", EnumChatFormatting.DARK_RED);
				} else if(o2Ratio < 0.10F) {
					// < 10%：持续掉血
					player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 0));
					player.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 45, 0));
					player.attackEntityFrom(DMG_HYPOXIA, 1.5F);
					sendRateLimitedHint(player, HYPOXIA_HINT_COOLDOWN, "mnga.europa.hypoxia.severe", EnumChatFormatting.RED);
				} else if(o2Ratio < 0.15F) {
					// < 15%：呼吸困难
					player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 0));
					player.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 45, 0));
					sendRateLimitedHint(player, HYPOXIA_HINT_COOLDOWN, "mnga.europa.hypoxia.mild", EnumChatFormatting.YELLOW);
				}
			}

			// 室内顽固杂气毒/腐蚀效应（>= 2% 起生效，>= 5% 加重；即使航天版原生制氧机生效也保留检测，防逃课排液管毒气/酸蚀）
			if(secondTick) {
				if(toxicRatio >= 0.02F && !wearingFueledPlss && !hasAcidMistProtection(player)) {
					if(toxicRatio >= 0.05F) {
						player.addPotionEffect(new PotionEffect(Potion.poison.id, 60, 1));
						player.addPotionEffect(new PotionEffect(Potion.confusion.id, 80, 0));
						player.attackEntityFrom(DMG_TOXIC_GAS, 1.0F);
					} else {
						player.addPotionEffect(new PotionEffect(Potion.poison.id, 60, 0));
					}
					sendRateLimitedHint(player, TOXIC_HINT_COOLDOWN, "mnga.europa.gas.toxic_warn", EnumChatFormatting.LIGHT_PURPLE);
				}
				if(corrosiveRatio >= 0.02F && !ItemAcidProofMod.hasFullArmorSet(player)) {
					float dmg = corrosiveRatio >= 0.05F ? 2.0F : 1.0F;
					player.attackEntityFrom(DMG_ACID_MIST, dmg);
					player.worldObj.playSoundAtEntity(player, "random.fizz", 0.45F, 1.2F);
					sendRateLimitedHint(player, CORROSIVE_HINT_COOLDOWN, "mnga.europa.gas.corrosive_warn", EnumChatFormatting.GREEN);
				}
			}
			return;
		}
		if(roomHaze < 0.35F || EuropaSpaceCompat.isBreathableBySpaceMod(player)) {
			decayExposure(uid, 4);
			return;
		}

		// ---- 情况 B2：暴露在欧罗巴绿色酸雨下 —— 除非穿戴全套 4 件护甲或身处火山高温无雨区，否则每秒受到强酸灼伤 ----
		if(player.worldObj.isRaining() && (player.ticksExisted % 20) == 0) {
			int headY = MathHelper.floor_double(player.boundingBox.maxY);
			if(player.worldObj.getPrecipitationHeight(px, pz) <= headY + 1
					&& !ChunkProviderEuropaLost.isInVolcanoHeatZone(player.worldObj, player.posX, player.posZ)
					&& !ItemAcidProofMod.hasFullArmorSet(player)) {
				boolean stormActive = EuropaStormManager.isStormActive(player.worldObj);
				float rainDmg = stormActive ? 2.0F : 1.5F;
				player.attackEntityFrom(DMG_ACID_RAIN, rainDmg);
				player.worldObj.playSoundAtEntity(player, "random.fizz",
						0.45F, 1.15F + player.worldObj.rand.nextFloat() * 0.30F);
			}
		}

		// ---- 情况 C：暴露于欧罗巴有毒大气 ----
		// 1) 佩戴有氧 PLSS -> 无需防毒面具，但暴露在大气中会持续消耗氧气 (1 mB / 10t)
		if(hasActivePlssAndConsume(player, 1, deductTick)) {
			decayExposure(uid, 4);
			return;
		}

		// 2) 无有氧 PLSS 时，允许防毒面具/防化头盔抵御室外大气
		if(hasAcidMistProtection(player)) {
			decayExposure(uid, 4);
			return;
		}

		// 3) 完全无防护接触大气：渐进式恶化计时
		int exp = getExposure(uid) + 1;
		ATMOS_EXPOSURE.put(uid, Integer.valueOf(exp));

		// 每 20 tick 刷新一次对应阶段的持续效果（45 tick 时长保证效果无缝衔接且撤离后 2 秒内消退）
		if((exp == 100 || exp == 300 || exp == 500) || (exp > 100 && (player.ticksExisted % 20) == 0)) {
			if(exp >= 500) {
				// 累计 25s (5s + 10s + 10s) 后：中毒替换为凋零 II + 缓慢 III
				if(player.isPotionActive(Potion.poison)) {
					player.removePotionEffect(Potion.poison.id);
				}
				player.addPotionEffect(new PotionEffect(Potion.wither.id, 45, 1));
				player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 2));
			} else if(exp >= 300) {
				// 累计 15s (5s + 10s) 后：中毒 II + 缓慢 II
				player.addPotionEffect(new PotionEffect(Potion.poison.id, 45, 1));
				player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 1));
			} else if(exp >= 100) {
				// 累计 5s 后：中毒 I + 缓慢 I
				player.addPotionEffect(new PotionEffect(Potion.poison.id, 45, 0));
				player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 0));
			}
		}
	}

	/**
	 * 玩家 Tick 末尾再做一次夜视清除（晚于喝药水的 onItemUseFinish 与护甲 onArmorTick），
	 * 保证在欧罗巴使用夜视药水或其他夜视来源时同 tick 瞬间清除，不留 1 tick 残留。
	 */
	@SubscribeEvent
	public void onEuropaPlayerTickEnd(TickEvent.PlayerTickEvent event) {
		if(event == null || event.phase != TickEvent.Phase.END || event.player == null) return;
		EntityPlayer player = event.player;
		if(player.worldObj == null || player.worldObj.isRemote) return;
		// 全维度通用的光敏相变砖便携光源近距感应（仅当玩家携带便携光源时每 8 tick 扫描附近 7×5×7）
		if((player.ticksExisted & 7) == 0
				&& ModBlocks.alexandrite_phase_brick instanceof com.makentmgreatagain.blocks.BlockAlexandritePhaseBrick
				&& com.makentmgreatagain.blocks.BlockAlexandritePhaseBrick.isPlayerCarryingPortableLight(player)) {
			tickNearbyPhaseBricks(player, (com.makentmgreatagain.blocks.BlockAlexandritePhaseBrick) ModBlocks.alexandrite_phase_brick);
		}
		// 航天版欧罗巴存档（全维度有效，含已搭乘火箭抵达的其他星球/轨道）：刷新最近一次合法位置快照
		if(player instanceof EntityPlayerMP
				&& EuropaSpaceCompat.isEelooModeActive()
				&& EuropaLostMode.isEuropaSave(player.worldObj)
				&& player.isEntityAlive()
				&& !player.isDead
				&& player.dimension != -1 && player.dimension != 1) {
			UUID uid = player.getUniqueID();
			if(!PENDING_ILLEGAL_DIM_REVERT.containsKey(uid) && !PENDING_RELOG_RETURN.containsKey(uid)) {
				LAST_VALID_POS.put(uid, new PlayerPosSnapshot(
						player.dimension, player.posX, player.posY, player.posZ,
						player.rotationYaw, player.rotationPitch));
			}
		}
		if(!EuropaLostMode.isEuropaWorld(player.worldObj)) return;
		if(player.isPotionActive(Potion.nightVision)) {
			player.removePotionEffect(Potion.nightVision.id);
		}
	}

	private static void tickNearbyPhaseBricks(EntityPlayer player, com.makentmgreatagain.blocks.BlockAlexandritePhaseBrick phaseBrick) {
		World world = player.worldObj;
		int cx = MathHelper.floor_double(player.posX);
		int cy = MathHelper.floor_double(player.posY + 0.5D);
		int cz = MathHelper.floor_double(player.posZ);

		int minY = Math.max(1, cy - 1);
		int maxY = Math.min(254, cy + 3);
		int cachedChunkX = Integer.MIN_VALUE;
		int cachedChunkZ = Integer.MIN_VALUE;
		net.minecraft.world.chunk.Chunk cachedChunk = null;

		for(int dx = -3; dx <= 3; dx++) {
			int bx = cx + dx;
			int chX = bx >> 4;
			for(int dz = -3; dz <= 3; dz++) {
				int bz = cz + dz;
				int chZ = bz >> 4;
				if(chX != cachedChunkX || chZ != cachedChunkZ) {
					cachedChunkX = chX;
					cachedChunkZ = chZ;
					cachedChunk = world.getChunkProvider().chunkExists(chX, chZ)
							? world.getChunkFromChunkCoords(chX, chZ) : null;
				}
				if(cachedChunk == null) continue;
				int lx = bx & 15;
				int lz = bz & 15;
				for(int by = minY; by <= maxY; by++) {
					if(cachedChunk.getBlock(lx, by, lz) == phaseBrick) {
						phaseBrick.triggerPortableLight(world, bx, by, bz);
					}
				}
			}
		}
	}

	/**
	 * 检查并消耗玩家佩戴的 PLSS 氧气：
	 * 在航天版 Eeloo 不可呼吸大气下，航天版原生 {@code hbm:item.oxy_plss} 会由 NTM: Space 自身扣氧，
	 * 此处仅校验余氧 > 0 避免双倍扣氧；普通 HBM 下由本附属正常按速率扣氧。
	 */
	private static boolean hasActivePlssAndConsume(EntityPlayer player, int amount, boolean deductTick) {
		ItemStack plss = ItemEuropaPLSS.getInstalledPLSS(player);
		if(plss == null) return false;
		if(EuropaSpaceCompat.isEelooModeActive() && !(plss.getItem() instanceof ItemEuropaPLSS)) {
			return ItemEuropaPLSS.getOxygen(plss) > 0;
		}
		return ItemEuropaPLSS.consumeInstalledOxygen(player, amount, deductTick);
	}

	private static int getExposure(UUID uid) {
		Integer v = ATMOS_EXPOSURE.get(uid);
		return v == null ? 0 : v.intValue();
	}

	private static void decayExposure(UUID uid, int amount) {
		Integer v = ATMOS_EXPOSURE.get(uid);
		if(v == null) return;
		int nv = v.intValue() - amount;
		if(nv <= 0) {
			ATMOS_EXPOSURE.remove(uid);
		} else {
			ATMOS_EXPOSURE.put(uid, Integer.valueOf(nv));
		}
	}

	private static boolean isWearingFueledPlss(EntityPlayer player) {
		ItemStack plss = ItemEuropaPLSS.getInstalledPLSS(player);
		return plss != null && ItemEuropaPLSS.getOxygen(plss) > 0;
	}

	private static void sendRateLimitedHint(EntityPlayer player, Map<UUID, Long> cooldownMap,
			String langKey, EnumChatFormatting color) {
		if(player == null || player.worldObj == null || player.worldObj.isRemote) return;
		long now = player.worldObj.getTotalWorldTime();
		UUID uid = player.getUniqueID();
		Long prev = cooldownMap.get(uid);
		if(prev != null && (now - prev.longValue()) < 120L) return;
		cooldownMap.put(uid, Long.valueOf(now));
		ChatComponentTranslation msg = new ChatComponentTranslation(langKey);
		msg.getChatStyle().setColor(color);
		player.addChatComponentMessage(msg);
	}

	private static void syncAtmosphereToClient(EntityPlayer player, float haze, EuropaRoomAtmosphere roomAtm) {
		if(!(player instanceof EntityPlayerMP) || ModNetwork.NETWORK == null) return;
		UUID uid = player.getUniqueID();
		boolean hasDetector = ItemAtmosphereDetector.hasDetectorInInventory(player);
		int dim = (player.worldObj != null && player.worldObj.provider != null)
				? player.worldObj.provider.dimensionId : player.dimension;

		byte st = -1;
		float o2 = 0.0F, co2 = 0.0F, other = 0.0F;
		byte hzFlags = 0;
		int vol = 0;
		int otherTypes = 0;
		List<Map.Entry<String, Float>> topAll = null;

		if(roomAtm != null) {
			st = (byte) roomAtm.getStatus();
			o2 = roomAtm.getO2Ratio();
			co2 = roomAtm.getCO2Ratio();
			other = roomAtm.getOtherGasRatio();
			vol = roomAtm.getVolume();
			float[] hz = roomAtm.computeHazardGasRatios();
			if(hz[0] >= 0.02F) hzFlags |= 1;
			if(hz[1] >= 0.02F) hzFlags |= 2;
			if(hasDetector) {
				topAll = roomAtm.getTopOtherGases(32);
				otherTypes = topAll.size();
			}
		}
		float pressureKpa = hasDetector
				? ItemAtmosphereDetector.computeCurrentPressureKpa(player.worldObj, roomAtm)
				: 101.3F;

		AtmosSyncSnapshot cur = new AtmosSyncSnapshot(
				true, dim, Math.round(haze * 1000.0F), st,
				Math.round(o2 * 1000.0F), Math.round(co2 * 1000.0F), Math.round(other * 1000.0F),
				Math.round(pressureKpa * 10.0F), hzFlags, hasDetector, vol, otherTypes);

		AtmosSyncSnapshot prev = LAST_SYNC.get(uid);
		boolean heartbeat = (hasDetector || roomAtm != null) ? (player.ticksExisted % 20 == 0) : (player.ticksExisted % 40 == 0);
		if(prev == null || !cur.matches(prev) || heartbeat) {
			LAST_SYNC.put(uid, cur);
			EuropaAtmosphereSyncPacket pkt = new EuropaAtmosphereSyncPacket(
					haze, true, dim, st, o2, co2, other, hzFlags);
			if(hasDetector) {
				pkt.hasDetectorDetail = true;
				pkt.pressureKpa = pressureKpa;
				if(roomAtm != null) {
					pkt.roomVolume = vol;
					pkt.roomRawRatio = roomAtm.getRawAirRatio();
					pkt.roomSmokeRatio = roomAtm.getSmokeRatio();
					pkt.roomSteamRatio = roomAtm.getSteamRatio();
					pkt.totalOtherGasTypes = otherTypes;
					int sendCount = topAll != null ? Math.min(6, topAll.size()) : 0;
					pkt.otherGasNames = new String[sendCount];
					pkt.otherGasRatios = new float[sendCount];
					pkt.otherGasFlags = new byte[sendCount];
					float totalMb = roomAtm.getTotalGasMb();
					for(int i = 0; i < sendCount; i++) {
						Map.Entry<String, Float> e = topAll.get(i);
						pkt.otherGasNames[i] = e.getKey();
						pkt.otherGasRatios[i] = totalMb > 0.0F ? (e.getValue().floatValue() / totalMb) : 0.0F;
						byte gf = 0;
						com.hbm.inventory.fluid.FluidType ft = com.hbm.inventory.fluid.Fluids.fromName(e.getKey());
						if(ft != null) {
							if(EuropaRoomAtmosphere.isToxicGas(ft)) gf |= 1;
							if(EuropaRoomAtmosphere.isCorrosiveGas(ft)) gf |= 2;
							if(EuropaRoomAtmosphere.isFlammableGas(ft)) gf |= 4;
						}
						pkt.otherGasFlags[i] = gf;
					}
				} else {
					pkt.roomVolume = 0;
					pkt.roomRawRatio = 1.0F;
					pkt.roomSmokeRatio = 0.0F;
					pkt.roomSteamRatio = 0.0F;
					pkt.totalOtherGasTypes = 0;
				}
			}
			ModNetwork.NETWORK.sendTo(pkt, (EntityPlayerMP) player);
		}
	}

	/** 精确传送玩家至孤台二楼生活起居室室内中央，彻底避免原版出生模糊半径把人刷到屋顶或室外甲板。 */
	private static void placeInCrewQuarters(EntityPlayer player) {
		if(player == null) return;
		double tx = EuropaStarterBaseBuilder.SPAWN_X + 0.5D;
		double ty = EuropaStarterBaseBuilder.SPAWN_Y + 0.1D;
		double tz = EuropaStarterBaseBuilder.SPAWN_Z + 0.5D;
		player.fallDistance = 0.0F;
		player.motionX = 0.0D;
		player.motionY = 0.0D;
		player.motionZ = 0.0D;
		player.setLocationAndAngles(tx, ty, tz, 180.0F, 0.0F);
		if(player instanceof EntityPlayerMP) {
			EntityPlayerMP mp = (EntityPlayerMP) player;
			WorldServer ws = mp.getServerForPlayer();
			if(ws != null) {
				ws.theChunkProviderServer.loadChunk(MathHelper.floor_double(tx) >> 4, MathHelper.floor_double(tz) >> 4);
				ws.getPlayerManager().updatePlayerPertinentChunks(mp);
			}
			if(mp.playerNetServerHandler != null) {
				// PlayerRespawnEvent 触发时 playerNetServerHandler.playerEntity 仍指向旧实体，必须先重绑再发坐标包
				if(mp.playerNetServerHandler.playerEntity != mp) {
					mp.playerNetServerHandler.playerEntity = mp;
				}
				mp.playerNetServerHandler.setPlayerLocation(tx, ty, tz, 180.0F, 0.0F);
				return;
			}
		}
		player.setPositionAndUpdate(tx, ty, tz);
	}

	private static boolean hasValidBedInDimension(EntityPlayer player, int dim) {
		if(player == null) return false;
		ChunkCoordinates bed = player.getBedLocation(dim);
		if(bed == null) return false;
		MinecraftServer server = MinecraftServer.getServer();
		if(server == null) return true;
		WorldServer ws = server.worldServerForDimension(dim);
		if(ws == null) return false;
		return EntityPlayer.verifyRespawnCoordinates(ws, bed, player.isSpawnForced(dim)) != null;
	}

	/** 强制将「欧罗巴失联」存档的所有已加载维度难度锁定为普通 (NORMAL)。 */
	private static void enforceNormalDifficulty(World world) {
		if(world == null || world.isRemote || !EuropaLostMode.isEuropaSave(world)) return;
		if(world.difficultySetting != EnumDifficulty.NORMAL) {
			world.difficultySetting = EnumDifficulty.NORMAL;
		}
		MinecraftServer server = MinecraftServer.getServer();
		if(server != null && server.worldServers != null) {
			for(WorldServer ws : server.worldServers) {
				if(ws != null && ws.difficultySetting != EnumDifficulty.NORMAL) {
					ws.difficultySetting = EnumDifficulty.NORMAL;
				}
			}
		}
	}

	/** 定期校正服务端世界难度、巡检普通水泵（仅环境地下泵可抽酸腐核海水，其余一工作立即化为掉落物）以及室外植物枯落。 */
	@SubscribeEvent
	public void onWorldTickDifficultyLock(TickEvent.WorldTickEvent event) {
		if(event == null || event.world == null || event.world.isRemote) return;
		World world = event.world;
		if(event.phase == TickEvent.Phase.START) {
			// 在 world.updateEntities() -> EntityPlayer.updateRidden() 之前清除被捕酸笼吞入玩家的潜行标志，
			// 防止按 Shift 直接下马脱困，同时完全走原生骑乘同步而不触发服务端假丢包
			List players = world.playerEntities;
			if(players != null && !players.isEmpty()) {
				for(int i = 0; i < players.size(); i++) {
					Object o = players.get(i);
					if(o instanceof EntityPlayer) {
						EntityPlayer p = (EntityPlayer) o;
						if(p.ridingEntity instanceof com.makentmgreatagain.europa.entity.EntityAcidPitcher
								&& p.isSneaking()) {
							p.setSneaking(false);
						}
					}
				}
			}
			return;
		}
		if(event.phase != TickEvent.Phase.END) return;
		if(EuropaLostMode.isEuropaWorld(world)) {
			processPendingHaloniterRetrogen(world);
			guardNonEnvironmentPumps(world);
			EuropaStormManager.tickWorld(world);
			EuropaSupplyDropManager.tickWorld(world);
			EuropaCentipedeTideManager.tickWorld(world);
			if((world.getTotalWorldTime() % 10L) == 0L) {
				EuropaCleanRoomManager.tickResidualZones(world);
			}
		}
		if((world.getTotalWorldTime() % 20L) != 0L) return;
		enforceNormalDifficulty(world);
		if((world.getTotalWorldTime() % 40L) == 0L) {
			com.makentmgreatagain.europa.entity.EuropaGullRecallData.tickWorldRecalls(world);
		}
		if(EuropaLostMode.isEuropaWorld(world)) {
			processPendingOutdoorEnv(world);
			sweepExposedPlantsNearPlayers(world);
		}
	}

	/**
	 * 欧罗巴/Eeloo 星球抽水泵管控（所有版本通用）：
	 * <ul>
	 *   <li>普通 HBM 蒸汽水泵 / 电动水泵 ({@link TileEntityMachinePumpBase}) 放置后槽位统一显示为「酸腐核海水」；</li>
	 *   <li>只要开始工作（{@code isOn} 或抽入任何流体），立刻清槽并将整台多方块泵拆解为对应方块掉落物；</li>
	 *   <li>本附属「环境地下泵」({@code TileEntityEnvironmentPump}) 不受影响，是唯一可正常抽取酸腐核海水的泵。</li>
	 * </ul>
	 */
	private static void guardNonEnvironmentPumps(World world) {
		if(world.loadedTileEntityList == null || world.loadedTileEntityList.isEmpty()) return;
		FluidType acidSea = (ModFluids.ACID_NUCLEAR_SEAWATER != null && ModFluids.ACID_NUCLEAR_SEAWATER.type != null)
				? ModFluids.ACID_NUCLEAR_SEAWATER.type : Fluids.WATER;

		List<TileEntityMachinePumpBase> toBreak = null;
		int size = world.loadedTileEntityList.size();
		for(int i = 0; i < size; i++) {
			Object obj = world.loadedTileEntityList.get(i);
			if(!(obj instanceof TileEntityMachinePumpBase)) continue;
			TileEntityMachinePumpBase pump = (TileEntityMachinePumpBase) obj;
			if(pump.isInvalid()) continue;

			if(pump.water != null && pump.water.getTankType() != acidSea) {
				pump.water.setTankType(acidSea);
				pump.water.setFill(0);
			}
			if(pump.isOn || (pump.water != null && pump.water.getFill() > 0)) {
				if(pump.water != null) pump.water.setFill(0);
				if(toBreak == null) toBreak = new ArrayList<TileEntityMachinePumpBase>(4);
				toBreak.add(pump);
			}
		}

		if(toBreak != null) {
			for(int i = 0; i < toBreak.size(); i++) {
				TileEntityMachinePumpBase pump = toBreak.get(i);
				int px = pump.xCoord;
				int py = pump.yCoord;
				int pz = pump.zCoord;
				if(!world.blockExists(px, py, pz)) continue;
				if(world.getTileEntity(px, py, pz) != pump) continue;
				world.playSoundEffect(px + 0.5D, py + 0.5D, pz + 0.5D, "random.fizz", 0.9F, 0.72F);
				world.func_147480_a(px, py, pz, true);
			}
		}
	}

	/** 判定该方块是否为无法在欧罗巴强酸大气中存活的活体植物（农作物/树苗/花卉/甘蔗/仙人掌/藤蔓/大麻等）。 */
	public static boolean isEuropaSensitivePlant(Block block) {
		if(block == null || block == Blocks.air || block == Blocks.deadbush) return false;
		return (block instanceof IPlantable)
				|| (block instanceof BlockBush)
				|| (block instanceof BlockVine)
				|| (block instanceof BlockCocoa)
				|| (block instanceof BlockLilyPad);
	}

	/** 植物存活条件：身处正压空气洗涤机洁净室内 (雾霾 < 45%)，或航天版空气泵可呼吸室内。 */
	private static boolean canPlantSurviveAt(World world, int x, int y, int z) {
		if(EuropaCleanRoomManager.getAtmosphereHaze(world, x, y, z) < 0.45F) return true;
		return EuropaSpaceCompat.isBreathableBySpaceModAt(world, x, y, z);
	}

	/** 将暴露于有毒大气的植物立即拔除并转化为对应掉落物（双格植物去重掉落，避免刷物品）。 */
	private static void uprootPlantToDrop(World world, int x, int y, int z, Block block) {
		if(world == null || world.isRemote || block == null) return;
		int meta = world.getBlockMetadata(x, y, z);
		if(block instanceof BlockDoublePlant) {
			int baseY = ((meta & 8) != 0) ? (y - 1) : y;
			Block baseBlock = world.getBlock(x, baseY, z);
			if(baseBlock instanceof BlockDoublePlant) {
				int baseMeta = world.getBlockMetadata(x, baseY, z);
				baseBlock.dropBlockAsItem(world, x, baseY, z, baseMeta, 0);
				world.setBlockToAir(x, baseY + 1, z);
				world.setBlockToAir(x, baseY, z);
			} else {
				world.setBlockToAir(x, y, z);
			}
		} else {
			block.dropBlockAsItem(world, x, y, z, meta, 0);
			world.setBlockToAir(x, y, z);
		}
		world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "random.fizz", 0.30F, 1.4F);
	}

	/** 玩家在欧罗巴室外有毒大气中种植/放置植物、明火火把时，立即处理（室外无氧禁明火、植物无法存活）。 */
	@SubscribeEvent(priority = EventPriority.LOW)
	public void onPlantPlaced(BlockEvent.PlaceEvent event) {
		if(event == null || event.world == null || event.world.isRemote) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		Block placed = event.world.getBlock(event.x, event.y, event.z);
		if(placed == Blocks.fire) {
			if(!canPlantSurviveAt(event.world, event.x, event.y, event.z)) {
				event.world.setBlockToAir(event.x, event.y, event.z);
				event.world.playSoundEffect(event.x + 0.5D, event.y + 0.5D, event.z + 0.5D, "random.fizz", 0.35F, 1.3F);
			}
			return;
		}
		if(placed == Blocks.torch) {
			if(!canPlantSurviveAt(event.world, event.x, event.y, event.z)) {
				// 室外无自由氧，原版火把短暂闪烁 1.5 秒后自动熄灭掉落（正压洁净室内正常燃烧）
				queueOutdoorEnvCheck(event.world, event.x, event.y, event.z, 30);
			}
			return;
		}
		if(!isEuropaSensitivePlant(placed)) return;
		if(canPlantSurviveAt(event.world, event.x, event.y, event.z)) return;
		uprootPlantToDrop(event.world, event.x, event.y, event.z, placed);
	}

	/** 禁止室外有毒大气中的树苗催熟/自然成树，直接拔除为掉落物。 */
	@SubscribeEvent
	public void onSaplingGrow(SaplingGrowTreeEvent event) {
		if(event == null || event.world == null || event.world.isRemote) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		if(canPlantSurviveAt(event.world, event.x, event.y, event.z)) return;
		event.setResult(Event.Result.DENY);
		Block b = event.world.getBlock(event.x, event.y, event.z);
		if(isEuropaSensitivePlant(b)) {
			uprootPlantToDrop(event.world, event.x, event.y, event.z, b);
		}
	}

	/** 彻底禁止欧罗巴/Eeloo 星球自然刷新非原生生物（允许欧罗巴原生水生鱼类、飞行生物、刷怪蛋或洁净室繁殖）。 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onCheckMobSpawn(LivingSpawnEvent.CheckSpawn event) {
		if(event == null || event.world == null) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		if(event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntityEuropaFish
				|| event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntityEuropaFlier
				|| event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntitySeabedCentipede
				|| event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntityBoneSpider
				|| event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem
				|| event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntitySilicaWheel
				|| event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntityAcidPitcher) return;
		event.setResult(Event.Result.DENY);
	}

	/**
	 * 非玩家生物的欧罗巴大气暴露判定：
	 * <ul>
	 *   <li>身处有洗涤机维持的正压洁净室内（或航天版可呼吸室内）完全安全，计时快速清零；</li>
	 *   <li>暴露于室外有毒大气：5s 后中毒 I + 缓慢 I，15s 后中毒 II + 缓慢 II，25s 后凋零 II + 缓慢 III
	 *       （亡灵生物原版免疫中毒，5s 起改施加凋零 I，25s 升级凋零 II）。</li>
	 * </ul>
	 */
	private static void tickNonPlayerAtmosphere(EntityLivingBase living) {
		if(living == null || living.worldObj == null || living.worldObj.isRemote || !living.isEntityAlive()) return;
		if(living instanceof com.makentmgreatagain.europa.entity.EntityEuropaFish
				|| living instanceof com.makentmgreatagain.europa.entity.EntityEuropaFlier
				|| living instanceof com.makentmgreatagain.europa.entity.EntitySeabedCentipede
				|| living instanceof com.makentmgreatagain.europa.entity.EntityBoneSpider
				|| living instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem
				|| living instanceof com.makentmgreatagain.europa.entity.EntitySilicaWheel
				|| living instanceof com.makentmgreatagain.europa.entity.EntityAcidPitcher) return;
		if(!EuropaLostMode.isEuropaWorld(living.worldObj)) return;

		int px = MathHelper.floor_double(living.posX);
		int pyEye = MathHelper.floor_double(living.posY + living.getEyeHeight());
		int pz = MathHelper.floor_double(living.posZ);
		NBTTagCompound ed = living.getEntityData();

		float roomHaze = EuropaCleanRoomManager.getAtmosphereHaze(living.worldObj, px, pyEye, pz);
		if(roomHaze < 0.35F || EuropaSpaceCompat.isBreathableBySpaceModAt(living.worldObj, px, pyEye, pz)) {
			int cur = ed.getInteger("mnga_mob_atmos_exp");
			if(cur > 0) ed.setInteger("mnga_mob_atmos_exp", Math.max(0, cur - 4));
			return;
		}

		// 若生物戴有防化头盔则免受大气毒害
		ItemStack helm = living.getEquipmentInSlot(4);
		if(helm != null) {
			try {
				if(HazmatRegistry.getResistance(helm) > 0.0D) {
					ed.setInteger("mnga_mob_atmos_exp", 0);
					return;
				}
			} catch(Throwable ignored) {}
		}

		int exp = ed.getInteger("mnga_mob_atmos_exp") + 1;
		ed.setInteger("mnga_mob_atmos_exp", exp);

		if((exp == 100 || exp == 300 || exp == 500) || (exp > 100 && (living.ticksExisted % 20) == 0)) {
			if(living.isEntityUndead()) {
				if(exp >= 500) {
					living.addPotionEffect(new PotionEffect(Potion.wither.id, 45, 1));
					living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 2));
				} else if(exp >= 100) {
					living.addPotionEffect(new PotionEffect(Potion.wither.id, 45, 0));
					living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 0));
				}
			} else {
				if(exp >= 500) {
					if(living.isPotionActive(Potion.poison)) {
						living.removePotionEffect(Potion.poison.id);
					}
					living.addPotionEffect(new PotionEffect(Potion.wither.id, 45, 1));
					living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 2));
				} else if(exp >= 300) {
					living.addPotionEffect(new PotionEffect(Potion.poison.id, 45, 1));
					living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 1));
				} else if(exp >= 100) {
					living.addPotionEffect(new PotionEffect(Potion.poison.id, 45, 0));
					living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 45, 0));
				}
			}
		}
	}

	/** 屏蔽原版与所有外部模组通过 ORE_GEN_BUS / TERRAIN_GEN_BUS 在欧罗巴/Eeloo 维度触发的矿物与装饰生成。 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onExternalOreGen(OreGenEvent.GenerateMinable event) {
		if(event == null || event.world == null) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		event.setResult(Event.Result.DENY);
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onExternalDecorate(DecorateBiomeEvent.Decorate event) {
		if(event == null || event.world == null) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		event.setResult(Event.Result.DENY);
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onExternalPopulate(PopulateChunkEvent.Populate event) {
		if(event == null || event.world == null) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		event.setResult(Event.Result.DENY);
	}

	/** 在受强酸侵蚀护甲、以及通用耐酸覆层（橡胶/Desh/Gh336/航天版 CMB）与已安装胸甲上显示耐酸余量/腐蚀度提示。 */
	@SubscribeEvent
	@cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
	public void onArmorCorrosionTooltip(ItemTooltipEvent event) {
		if(event == null || event.itemStack == null || event.toolTip == null) return;
		ItemStack stack = event.itemStack;

		// 1) HBM 通用耐酸覆层（橡胶/Desh/Gh336/航天版 CMB）本体提示
		if(!(stack.getItem() instanceof ItemAcidProofMod) && ItemAcidProofMod.isSupportedAcidCladding(stack)) {
			int max = ItemAcidProofMod.getMaxImmersionSeconds(stack);
			if(max == ItemAcidProofMod.DURATION_INFINITE) {
				event.toolTip.add(EnumChatFormatting.AQUA + net.minecraft.util.StatCollector.translateToLocal(
						"item.acid_proof_coating.time_infinite"));
			} else if(max > 0) {
				int rem = ItemAcidProofMod.getRemainingSeconds(stack);
				EnumChatFormatting col = ItemAcidProofMod.getDurationColor(rem, max);
				event.toolTip.add(col + net.minecraft.util.StatCollector.translateToLocalFormatted(
						"item.acid_proof_coating.time",
						ItemAcidProofMod.formatDuration(rem),
						ItemAcidProofMod.formatDuration(max)));
			}
			event.toolTip.add(EnumChatFormatting.GRAY + net.minecraft.util.StatCollector.translateToLocal(
					"item.acid_proof_coating.desc1"));
		}

		// 2) 已安装于胸甲的 HBM 通用耐酸覆层余量提示
		if(stack.getItem() instanceof net.minecraft.item.ItemArmor
				&& ((net.minecraft.item.ItemArmor) stack.getItem()).armorType == 1) {
			try {
				ItemStack cladding = com.hbm.handler.ArmorModHandler.pryMod(stack, com.hbm.handler.ArmorModHandler.cladding);
				ItemStack kevlar = com.hbm.handler.ArmorModHandler.pryMod(stack, com.hbm.handler.ArmorModHandler.kevlar);
				ItemStack active = ItemAcidProofMod.isInfiniteCladding(cladding) ? cladding
						: (ItemAcidProofMod.isInfiniteCladding(kevlar) ? kevlar
						: (ItemAcidProofMod.isSupportedAcidCladding(cladding) ? cladding : null));
				if(active != null && !(active.getItem() instanceof ItemAcidProofMod)) {
					int max = ItemAcidProofMod.getMaxImmersionSeconds(active);
					if(max == ItemAcidProofMod.DURATION_INFINITE) {
						event.toolTip.add(EnumChatFormatting.AQUA + "  " + net.minecraft.util.StatCollector.translateToLocal(
								"item.acid_proof_coating.time_infinite"));
					} else if(max > 0) {
						int rem = ItemAcidProofMod.getRemainingSeconds(active);
						EnumChatFormatting col = ItemAcidProofMod.getDurationColor(rem, max);
						event.toolTip.add(col + "  " + net.minecraft.util.StatCollector.translateToLocalFormatted(
								"item.acid_proof_coating.time",
								ItemAcidProofMod.formatDuration(rem),
								ItemAcidProofMod.formatDuration(max)));
					}
				}
			} catch(Throwable ignored) {}
		}

		// 3) 动力护甲/无耐久护甲的强酸腐蚀度提示
		NBTTagCompound tag = stack.stackTagCompound;
		if(tag == null || !tag.hasKey(BlockAcidNuclearSeawater.TAG_ARMOR_ACID_CORR)) return;
		int corr = tag.getInteger(BlockAcidNuclearSeawater.TAG_ARMOR_ACID_CORR);
		if(corr > 0) {
			event.toolTip.add(EnumChatFormatting.RED + net.minecraft.util.StatCollector.translateToLocalFormatted(
					"mnga.europa.armor.acid_corr", Integer.valueOf(corr)));
			event.toolTip.add(EnumChatFormatting.GRAY + net.minecraft.util.StatCollector.translateToLocal(
					"mnga.europa.armor.acid_corr_repair_hint"));
		}
	}

	/** 结算延迟触发的室外极寒结冰（淡水 → 冰块）与无氧熄火（普通火把/明火）。 */
	private static void processPendingOutdoorEnv(World world) {
		if(PENDING_ENV.isEmpty() || world == null || world.provider == null) return;
		int dim = world.provider.dimensionId;
		long now = world.getTotalWorldTime();
		for(int i = PENDING_ENV.size() - 1; i >= 0; i--) {
			PendingEnvAction p = PENDING_ENV.get(i);
			if(p.dimId != dim) continue;
			if(now < p.triggerTick) continue;
			PENDING_ENV.remove(i);
			if(!world.blockExists(p.x, p.y, p.z)) continue;
			applyOutdoorBlockEnv(world, p.x, p.y, p.z);
		}
	}

	/** 对暴露于室外（非正压洁净室）的单格方块执行欧罗巴环境规则：禁明火/火把熄灭 + -25°C 淡水结冰。 */
	private static boolean applyOutdoorBlockEnv(World world, int x, int y, int z) {
		Block b = world.getBlock(x, y, z);
		if(b == null || b == Blocks.air) return false;
		if(b == Blocks.fire) {
			if(!canPlantSurviveAt(world, x, y, z)) {
				world.setBlockToAir(x, y, z);
				return true;
			}
			return false;
		}
		if(b == Blocks.torch) {
			if(!canPlantSurviveAt(world, x, y, z)) {
				int meta = world.getBlockMetadata(x, y, z);
				b.dropBlockAsItem(world, x, y, z, meta, 0);
				world.setBlockToAir(x, y, z);
				world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "random.fizz", 0.35F, 1.35F);
				return true;
			}
			return false;
		}
		if(b == Blocks.water || b == Blocks.flowing_water) {
			if(!canPlantSurviveAt(world, x, y, z)) {
				int meta = world.getBlockMetadata(x, y, z);
				if(meta == 0) {
					// -25°C 室外暴露淡水源自动冻成冰块（仅水源结冰，流动水直接消散防止无限刷冰）
					world.setBlock(x, y, z, Blocks.ice, 0, 3);
					world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "dig.glass", 0.45F, 1.35F);
				} else {
					world.setBlockToAir(x, y, z);
				}
				return true;
			}
			return false;
		}
		return false;
	}

	/** 每秒在每位玩家周围轻量抽检暴露在有毒大气中的植物、明火火把与室外淡水。 */
	private static void sweepExposedPlantsNearPlayers(World world) {
		if(world.playerEntities == null || world.playerEntities.isEmpty()) return;
		for(int i = 0; i < world.playerEntities.size(); i++) {
			Object obj = world.playerEntities.get(i);
			if(!(obj instanceof EntityPlayer)) continue;
			EntityPlayer p = (EntityPlayer) obj;
			int px = MathHelper.floor_double(p.posX);
			int py = MathHelper.floor_double(p.posY);
			int pz = MathHelper.floor_double(p.posZ);
			for(int k = 0; k < 64; k++) {
				int sx = px + world.rand.nextInt(33) - 16;
				int sy = MathHelper.clamp_int(py + world.rand.nextInt(15) - 7, 2, 250);
				int sz = pz + world.rand.nextInt(33) - 16;
				if(!world.blockExists(sx, sy, sz)) continue;
				if(applyOutdoorBlockEnv(world, sx, sy, sz)) continue;
				Block b = world.getBlock(sx, sy, sz);
				if(!isEuropaSensitivePlant(b)) continue;
				if(canPlantSurviveAt(world, sx, sy, sz)) continue;
				uprootPlantToDrop(world, sx, sy, sz, b);
			}
		}
	}

	/** 彻底拦截 /difficulty 指令，在「欧罗巴失联」存档内禁止通过任何指令切换难度。 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onDifficultyCommand(CommandEvent event) {
		if(event == null || event.command == null) return;
		boolean isDiffCmd = (event.command instanceof CommandDifficulty)
				|| "difficulty".equalsIgnoreCase(event.command.getCommandName());
		if(!isDiffCmd) return;

		World refWorld = event.sender != null ? event.sender.getEntityWorld() : null;
		if(refWorld == null) {
			MinecraftServer server = MinecraftServer.getServer();
			if(server != null && server.worldServers != null && server.worldServers.length > 0) {
				refWorld = server.worldServers[0];
			}
		}
		if(!EuropaLostMode.isEuropaSave(refWorld)) return;

		event.setCanceled(true);
		enforceNormalDifficulty(refWorld);
		if(event.sender != null) {
			ChatComponentTranslation msg = new ChatComponentTranslation("mnga.europa.difficulty_locked");
			msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
			event.sender.addChatMessage(msg);
		}
	}

	/** 首次进入「欧罗巴失联」世界时强制出生在二楼起居室内，绝不出生在室外，并立即锁定普通难度。 */
	@SubscribeEvent
	public void onPlayerLoggedIn(PlayerLoggedInEvent event) {
		if(event == null || event.player == null || event.player.worldObj == null || event.player.worldObj.isRemote) return;
		EntityPlayer player = event.player;
		// 新建世界首次加入时左下角提醒一次（仅在 options.forceUpgrade=true 时提示）
		if(com.makentmgreatagain.recipes.RecipeLedger.get().isForceUpgrade()) {
			NBTTagCompound joinData = player.getEntityData();
			NBTTagCompound joinPersisted = joinData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
			if(!joinPersisted.getBoolean(TAG_RECIPE_NOTICE_SHOWN)) {
				joinPersisted.setBoolean(TAG_RECIPE_NOTICE_SHOWN, true);
				joinData.setTag(EntityPlayer.PERSISTED_NBT_TAG, joinPersisted);
				player.addChatMessage(new net.minecraft.util.ChatComponentText(
						net.minecraft.util.EnumChatFormatting.YELLOW
						+ "[MNGA]:感谢下载此模组!该模组会在你下一次加载时替换所有HBM配方。如果你不想这么做,请修改config中recipe_ledger.json部分。"));
			}
		}
		boolean isEuropa = EuropaLostMode.isEuropaSave(player.worldObj);
		if(player instanceof EntityPlayerMP && ModNetwork.NETWORK != null) {
			EntityPlayerMP mp = (EntityPlayerMP) player;
			// 专用服务器：强制向客户端下发服务器权威配置/配方规则，并在 HBM 未开 enableServerRecipeSync 时补发服务端自定义配方 JSON
			if(cpw.mods.fml.common.FMLCommonHandler.instance().getSide() == cpw.mods.fml.relauncher.Side.SERVER) {
				if(!com.hbm.config.GeneralConfig.enableServerRecipeSync) {
					syncServerRecipeFilesToClient(mp);
				}
				ModNetwork.NETWORK.sendTo(com.makentmgreatagain.packet.ServerAuthoritySyncPacket.captureFromServer(), mp);
			}
			ModNetwork.NETWORK.sendTo(new com.makentmgreatagain.packet.EuropaModeSyncPacket(isEuropa), mp);
		}
		if(!isEuropa) {
			if(EuropaLostMode.isEuropaWorld(player.worldObj)) {
				LAST_SYNC.remove(player.getUniqueID());
				EuropaStormManager.syncToPlayer(player);
			}
			return;
		}
		enforceNormalDifficulty(player.worldObj);

		NBTTagCompound entityData = player.getEntityData();
		NBTTagCompound persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		PENDING_ILLEGAL_DIM_REVERT.remove(player.getUniqueID());
		if(!persisted.getBoolean(TAG_INITIAL_SPAWNED)) {
			persisted.setBoolean(TAG_INITIAL_SPAWNED, true);
			entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
			if(EuropaSpaceCompat.isEelooModeActive() && player instanceof EntityPlayerMP) {
				// 航天版模式：直接送入 Sarnus 卫星 Eeloo (dim=413026) 的孤台-01 二楼起居室
				if(EuropaSpaceCompat.transferPlayerToEelooCrewQuarters((EntityPlayerMP) player)) {
					LAST_VALID_POS.put(player.getUniqueID(), new PlayerPosSnapshot(
							player.dimension, player.posX, player.posY, player.posZ,
							player.rotationYaw, player.rotationPitch));
				}
			} else if(EuropaLostMode.isEuropaWorld(player.worldObj)) {
				placeInCrewQuarters(player);
			}
		} else if(EuropaSpaceCompat.isEelooModeActive() && player instanceof EntityPlayerMP) {
			int eelooDim = EuropaSpaceCompat.getEelooDimensionId();
			if(player.dimension != eelooDim) {
				// 玩家在外星或轨道空间站退出重进：延迟 2 tick 在 ServerTickEvent 跨维拉回欧罗巴，保障单机与独立服务端同步安全
				PENDING_RELOG_RETURN.put(player.getUniqueID(), Integer.valueOf(2));
			} else {
				PENDING_RELOG_RETURN.remove(player.getUniqueID());
				LAST_VALID_POS.put(player.getUniqueID(), new PlayerPosSnapshot(
						player.dimension, player.posX, player.posY, player.posZ,
						player.rotationYaw, player.rotationPitch));
			}
		}
		LAST_SYNC.remove(player.getUniqueID());
		EuropaStormManager.syncToPlayer(player);
	}

	@SubscribeEvent
	public void onServerTick(TickEvent.ServerTickEvent event) {
		if(event == null || event.phase != TickEvent.Phase.END) return;
		if(PENDING_RELOG_RETURN.isEmpty() && PENDING_ILLEGAL_DIM_REVERT.isEmpty()) return;

		MinecraftServer server = MinecraftServer.getServer();
		if(server == null || server.getConfigurationManager() == null) {
			PENDING_RELOG_RETURN.clear();
			PENDING_ILLEGAL_DIM_REVERT.clear();
			return;
		}

		// 1) 外星/轨道重连延迟拉回欧罗巴
		if(!PENDING_RELOG_RETURN.isEmpty()) {
			List<UUID> ready = null;
			Iterator<Map.Entry<UUID, Integer>> it = PENDING_RELOG_RETURN.entrySet().iterator();
			while(it.hasNext()) {
				Map.Entry<UUID, Integer> entry = it.next();
				int left = entry.getValue().intValue() - 1;
				if(left <= 0) {
					if(ready == null) ready = new ArrayList<UUID>();
					ready.add(entry.getKey());
					it.remove();
				} else {
					entry.setValue(Integer.valueOf(left));
				}
			}
			if(ready != null) {
				int eelooDim = EuropaSpaceCompat.getEelooDimensionId();
				for(int i = 0; i < ready.size(); i++) {
					UUID uid = ready.get(i);
					if(!EuropaSpaceCompat.isEelooModeActive()) continue;
					EntityPlayerMP mp = findOnlinePlayerByUuid(server, uid);
					if(mp == null || mp.worldObj == null || mp.isDead) continue;
					if(!EuropaLostMode.isEuropaSave(mp.worldObj)) continue;
					if(mp.dimension == eelooDim) continue;
					if(EuropaSpaceCompat.transferPlayerToEelooBedOrCrewQuarters(mp)) {
						ATMOS_EXPOSURE.remove(uid);
						LAST_SYNC.remove(uid);
						EuropaStormManager.syncToPlayer(mp);
						LAST_VALID_POS.put(uid, new PlayerPosSnapshot(
								mp.dimension, mp.posX, mp.posY, mp.posZ,
								mp.rotationYaw, mp.rotationPitch));
						ChatComponentTranslation msg = new ChatComponentTranslation("mnga.europa.relog_returned");
						msg.getChatStyle().setColor(EnumChatFormatting.AQUA);
						mp.addChatMessage(msg);
					}
				}
			}
		}

		// 2) 非航天跨维传送延迟精确回退（延迟 1~2 tick，避免与第三方传送器尾包冲突，并防止白嫖当回城卷轴）
		if(!PENDING_ILLEGAL_DIM_REVERT.isEmpty()) {
			List<UUID> revertUids = null;
			List<PendingDimRevert> revertItems = null;
			Iterator<Map.Entry<UUID, PendingDimRevert>> it = PENDING_ILLEGAL_DIM_REVERT.entrySet().iterator();
			while(it.hasNext()) {
				Map.Entry<UUID, PendingDimRevert> entry = it.next();
				PendingDimRevert rev = entry.getValue();
				if(rev == null || --rev.ticksLeft <= 0) {
					if(revertUids == null) {
						revertUids = new ArrayList<UUID>();
						revertItems = new ArrayList<PendingDimRevert>();
					}
					revertUids.add(entry.getKey());
					revertItems.add(rev);
					it.remove();
				}
			}
			if(revertUids != null) {
				for(int i = 0; i < revertUids.size(); i++) {
					UUID uid = revertUids.get(i);
					PendingDimRevert rev = revertItems.get(i);
					if(!EuropaSpaceCompat.isEelooModeActive()) continue;
					EntityPlayerMP mp = findOnlinePlayerByUuid(server, uid);
					if(mp == null || mp.worldObj == null || mp.isDead || !mp.isEntityAlive()) continue;
					if(!EuropaLostMode.isEuropaSave(mp.worldObj)) continue;
					if(mp.capabilities.isCreativeMode) continue;

					mp.timeUntilPortal = 100;
					boolean transferred = false;
					PlayerPosSnapshot snap = (rev != null) ? rev.snapshot : null;
					if(snap != null && snap.dim != -1 && snap.dim != 1) {
						transferred = EuropaSpaceCompat.transferPlayerToDimensionCoords(
								mp, snap.dim, snap.x, snap.y, snap.z, snap.yaw, snap.pitch);
					}
					if(!transferred) {
						transferred = EuropaSpaceCompat.transferPlayerToEelooBedOrCrewQuarters(mp);
					}
					if(transferred) {
						ATMOS_EXPOSURE.remove(uid);
						LAST_SYNC.remove(uid);
						if(mp.worldObj != null && EuropaLostMode.isEuropaWorld(mp.worldObj)) {
							EuropaStormManager.syncToPlayer(mp);
						}
						LAST_VALID_POS.put(uid, new PlayerPosSnapshot(
								mp.dimension, mp.posX, mp.posY, mp.posZ,
								mp.rotationYaw, mp.rotationPitch));
					}
				}
			}
		}
	}

	private static EntityPlayerMP findOnlinePlayerByUuid(MinecraftServer server, UUID uid) {
		if(server == null || uid == null || server.getConfigurationManager() == null) return null;
		List<?> players = server.getConfigurationManager().playerEntityList;
		if(players == null) return null;
		for(int i = 0; i < players.size(); i++) {
			Object o = players.get(i);
			if(o instanceof EntityPlayerMP) {
				EntityPlayerMP mp = (EntityPlayerMP) o;
				if(uid.equals(mp.getUniqueID())) {
					return mp;
				}
			}
		}
		return null;
	}

	/** 无论死亡时身处哪个星球/空间站，均强制传回欧罗巴（优先回欧罗巴有效床位，无床位则落回孤台-01 二楼起居室）。 */
	@SubscribeEvent
	public void onPlayerRespawn(PlayerRespawnEvent event) {
		if(event == null || event.player == null || event.player.worldObj == null || event.player.worldObj.isRemote) return;
		EntityPlayer player = event.player;
		if(!EuropaLostMode.isEuropaSave(player.worldObj)) {
			if(EuropaLostMode.isEuropaWorld(player.worldObj)) {
				LAST_SYNC.remove(player.getUniqueID());
				EuropaStormManager.syncToPlayer(player);
			}
			return;
		}

		if(EuropaSpaceCompat.isEelooModeActive() && player instanceof EntityPlayerMP) {
			int eelooDim = EuropaSpaceCompat.getEelooDimensionId();
			boolean inEeloo = (player.dimension == eelooDim);
			boolean hasEelooBed = hasValidBedInDimension(player, eelooDim);
			if(!inEeloo || !hasEelooBed) {
				EuropaSpaceCompat.transferPlayerToEelooBedOrCrewQuarters((EntityPlayerMP) player);
			}
		} else if(EuropaLostMode.isEuropaWorld(player.worldObj)) {
			if(!hasValidBedInDimension(player, 0)) {
				placeInCrewQuarters(player);
			}
		}
		ATMOS_EXPOSURE.remove(player.getUniqueID());
		LAST_SYNC.remove(player.getUniqueID());
		HYPOXIA_HINT_COOLDOWN.remove(player.getUniqueID());
		TOXIC_HINT_COOLDOWN.remove(player.getUniqueID());
		CORROSIVE_HINT_COOLDOWN.remove(player.getUniqueID());
		PENDING_RELOG_RETURN.remove(player.getUniqueID());
		PENDING_ILLEGAL_DIM_REVERT.remove(player.getUniqueID());
		if(EuropaSpaceCompat.isEelooModeActive() && player instanceof EntityPlayerMP
				&& player.dimension != -1 && player.dimension != 1) {
			LAST_VALID_POS.put(player.getUniqueID(), new PlayerPosSnapshot(
					player.dimension, player.posX, player.posY, player.posZ,
					player.rotationYaw, player.rotationPitch));
		}
		EuropaStormManager.syncToPlayer(player);
	}

	@SubscribeEvent
	public void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
		if(event != null && event.player != null) {
			UUID uid = event.player.getUniqueID();
			ATMOS_EXPOSURE.remove(uid);
			LAST_SYNC.remove(uid);
			HYPOXIA_HINT_COOLDOWN.remove(uid);
			TOXIC_HINT_COOLDOWN.remove(uid);
			CORROSIVE_HINT_COOLDOWN.remove(uid);
			PENDING_RELOG_RETURN.remove(uid);
			LAST_VALID_POS.remove(uid);
			PENDING_ILLEGAL_DIM_REVERT.remove(uid);
		}
	}

	@SubscribeEvent
	public void onWorldUnloadClearRelog(WorldEvent.Unload event) {
		if(event != null && event.world != null && !event.world.isRemote
				&& event.world.provider != null && event.world.provider.dimensionId == 0) {
			PENDING_RELOG_RETURN.clear();
			LAST_VALID_POS.clear();
			PENDING_ILLEGAL_DIM_REVERT.clear();
		}
	}

	/** 专用服务器未开启 HBM 原生 enableServerRecipeSync 时，主动将服务端 config/hbmRecipes/hbm*.json 同步至客户端。 */
	private static void syncServerRecipeFilesToClient(EntityPlayerMP mp) {
		if(mp == null || com.hbm.main.MainRegistry.configDir == null) return;
		java.io.File recDir = new java.io.File(com.hbm.main.MainRegistry.configDir, "hbmRecipes");
		if(!recDir.isDirectory()) return;
		boolean sentAny = false;
		for(com.hbm.inventory.recipes.loader.SerializableRecipe recipe
				: com.hbm.inventory.recipes.loader.SerializableRecipe.recipeHandlers) {
			if(recipe == null) continue;
			String fileName = recipe.getFileName();
			if(fileName == null || fileName.isEmpty()) continue;
			java.io.File recFile = new java.io.File(recDir, fileName);
			if(recFile.exists() && recFile.isFile() && recFile.length() <= 2L * 1024L * 1024L) {
				com.hbm.packet.PacketDispatcher.wrapper.sendTo(
						new com.hbm.packet.toclient.SerializableRecipePacket(recFile), mp);
				sentAny = true;
			}
		}
		if(sentAny) {
			com.hbm.packet.PacketDispatcher.wrapper.sendTo(
					new com.hbm.packet.toclient.SerializableRecipePacket(true), mp);
		}
	}

	/** 客户端退出单人存档或断开多人服务器时，投递到客户端主线程卸载欧罗巴专属配方并还原本地配置，防止 Netty IO 线程竞态与跨档污染。 */
	@SubscribeEvent
	public void onClientDisconnect(cpw.mods.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
		EuropaLostMode.clearClientSyncedState();
		if(com.makentmgreatagain.MakeNTMGreatAgain.proxy != null) {
			com.makentmgreatagain.MakeNTMGreatAgain.proxy.scheduleClientTask(new Runnable() {
				@Override
				public void run() {
					EuropaSaveRecipeController.setActive(false);
					EuropaLostMode.clearClientSyncedState();
					com.makentmgreatagain.hook.RecipeSyncFallbackHook.clearRemoteAuthority();
				}
			});
		}
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onPlayerDeath(LivingDeathEvent event) {
		if(event == null || event.entityLiving == null) return;
		if(event.entityLiving instanceof EntityPlayer) {
			UUID uid = event.entityLiving.getUniqueID();
			ATMOS_EXPOSURE.remove(uid);
			PENDING_ILLEGAL_DIM_REVERT.remove(uid);
		} else if(event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntityAcidPetrel) {
			com.makentmgreatagain.europa.entity.EntityAcidPetrel gull = (com.makentmgreatagain.europa.entity.EntityAcidPetrel) event.entityLiving;
			if(gull.isTamed() && !gull.isLethalDeathAllowed()) {
				event.setCanceled(true);
				gull.recoverFromLethalBypass();
			}
		} else if(event.entityLiving.worldObj != null && !event.entityLiving.worldObj.isRemote) {
			// 通知击杀或正在围攻该敌人的宠物酸海鸥立刻记录掉落点以便自动拾取战利品
			Entity killer = (event.source != null) ? event.source.getEntity() : null;
			if(killer instanceof com.makentmgreatagain.europa.entity.EntityAcidPetrel) {
				((com.makentmgreatagain.europa.entity.EntityAcidPetrel) killer).notifyEnemyKilledAt(
						event.entityLiving.posX, event.entityLiving.posY, event.entityLiving.posZ);
			}
			@SuppressWarnings("unchecked")
			List<com.makentmgreatagain.europa.entity.EntityAcidPetrel> nearGulls = event.entityLiving.worldObj.getEntitiesWithinAABB(
					com.makentmgreatagain.europa.entity.EntityAcidPetrel.class,
					event.entityLiving.boundingBox.expand(18.0D, 14.0D, 18.0D));
			if(nearGulls != null) {
				for(int i = 0; i < nearGulls.size(); i++) {
					com.makentmgreatagain.europa.entity.EntityAcidPetrel g = nearGulls.get(i);
					if(g != killer && g.isTamed() && g.isTrackingTarget(event.entityLiving)) {
						g.notifyEnemyKilledAt(event.entityLiving.posX, event.entityLiving.posY, event.entityLiving.posZ);
					}
				}
			}
		}
	}

	/** 终极原生环境护盾：拦截全部欧罗巴原生生物受到的航天版缺氧/腐蚀大气伤害，以及海中鱼类的非玩家伤害与互伤。 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onEuropaFishAttackGuard(LivingAttackEvent event) {
		if(event == null || event.entityLiving == null) return;
		if(event.source != null && EuropaSpaceCompat.isNativeEuropaBreather(event.entityLiving)) {
			String dt = event.source.damageType;
			if("acid".equals(dt) || "oxyprime".equals(dt) || "asphyxiation".equals(dt)
					|| event.source == DMG_ACID_MIST || event.source == DMG_ACID_RAIN
					|| event.source == BlockAcidNuclearSeawater.DMG_ACID_SEA) {
				event.setCanceled(true);
				return;
			}
		}
		if(!(event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntityEuropaFish)) return;
		com.makentmgreatagain.europa.entity.EntityEuropaFish fish =
				(com.makentmgreatagain.europa.entity.EntityEuropaFish) event.entityLiving;
		if(event.source != null && (event.source.getEntity() instanceof com.makentmgreatagain.europa.entity.EntityEuropaFish
				|| event.source.getSourceOfDamage() instanceof com.makentmgreatagain.europa.entity.EntityEuropaFish)) {
			event.setCanceled(true);
			return;
		}
		if(fish.isInAcidSeawater() && !com.makentmgreatagain.europa.entity.EntityEuropaFish.isAllowedUnderseaDamage(event.source)) {
			event.setCanceled(true);
		}
	}

	/** 重甲酸蜈（VARIANT_ARMORED）弹道减伤兜底：兼容 HBM Sedna MK4 绕过 attackEntityFrom 直走 LivingHurtEvent 的结算路径。 */
	@SubscribeEvent
	public void onCentipedeArmoredHurt(LivingHurtEvent event) {
		if(event == null || event.entityLiving == null || event.source == null || event.ammount <= 0.0F) return;
		if(event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntitySeabedCentipede) {
			com.makentmgreatagain.europa.entity.EntitySeabedCentipede cent =
					(com.makentmgreatagain.europa.entity.EntitySeabedCentipede) event.entityLiving;
			if(!cent.isBallisticReducedInAttack() && cent.isArmoredBallisticReduced(event.source)) {
				event.ammount *= 0.60F;
			}
		}
	}

	/** 酸海鸥宠物护主联动：当主人攻击任意生物/玩家，或被任意敌方攻击时，附近携带攻击性喙爪的宠物海鸥立即出击。 */
	@SubscribeEvent
	@SuppressWarnings("unchecked")
	public void onPetGullAssistCombat(LivingHurtEvent event) {
		if(event == null || event.entityLiving == null || event.source == null) return;
		World world = event.entityLiving.worldObj;
		if(world == null || world.isRemote) return;

		Entity src = event.source.getEntity();
		EntityPlayer owner = null;
		EntityLivingBase foe = null;

		if(src instanceof EntityPlayer && event.entityLiving != src) {
			owner = (EntityPlayer) src;
			foe = event.entityLiving;
		} else if(event.entityLiving instanceof EntityPlayer && src instanceof EntityLivingBase && src != event.entityLiving) {
			owner = (EntityPlayer) event.entityLiving;
			foe = (EntityLivingBase) src;
		}
		if(owner == null || foe == null || foe == owner) return;

		List<com.makentmgreatagain.europa.entity.EntityAcidPetrel> gulls = world.getEntitiesWithinAABB(
				com.makentmgreatagain.europa.entity.EntityAcidPetrel.class,
				owner.boundingBox.expand(24.0D, 16.0D, 24.0D));
		if(gulls == null || gulls.isEmpty()) return;
		for(int i = 0; i < gulls.size(); i++) {
			com.makentmgreatagain.europa.entity.EntityAcidPetrel g = gulls.get(i);
			if(g.isOwner(owner) && g.hasCombatBeakTalons() && g.isPatrolGuardMode() && !g.isBabyGull()) {
				g.setCombatTarget(foe);
			}
		}
	}

	/** 区块卸载时暂存超距跟随的宠物酸海鸥，待主人环境安全时瞬移到身旁飞过来。 */
	@SubscribeEvent
	@SuppressWarnings("unchecked")
	public void onChunkUnloadParkPetGulls(ChunkEvent.Unload event) {
		if(event == null || event.world == null || event.world.isRemote || event.getChunk() == null) return;
		List<?>[] lists = event.getChunk().entityLists;
		if(lists == null) return;
		for(int s = 0; s < lists.length; s++) {
			List<?> sub = lists[s];
			if(sub == null || sub.isEmpty()) continue;
			for(int i = sub.size() - 1; i >= 0; i--) {
				Object o = sub.get(i);
				if(o instanceof com.makentmgreatagain.europa.entity.EntityAcidPetrel) {
					((com.makentmgreatagain.europa.entity.EntityAcidPetrel) o).parkForChunkUnload();
				}
			}
		}
	}

	private static boolean hasAcidMistProtection(EntityPlayer player) {
		try {
			if(ArmorRegistry.hasProtection(player, 3, HazardClass.GAS_LUNG)) return true;
		} catch(Throwable ignored) {}
		ItemStack helmet = player.inventory.armorInventory[3];
		if(helmet != null) {
			try {
				if(HazmatRegistry.getResistance(helmet) > 0.0D) return true;
			} catch(Throwable ignored) {}
		}
		return false;
	}

	/** 服务器停止时执行的全局状态清理（单个维度卸载时绝不清空其他维度的玩家暴露计时与延迟任务）。 */
	public static void clearAllServerState() {
		ATMOS_EXPOSURE.clear();
		LAST_SYNC.clear();
		HYPOXIA_HINT_COOLDOWN.clear();
		TOXIC_HINT_COOLDOWN.clear();
		CORROSIVE_HINT_COOLDOWN.clear();
		PENDING_ENV.clear();
		PENDING_RELOG_RETURN.clear();
		LAST_VALID_POS.clear();
		PENDING_ILLEGAL_DIM_REVERT.clear();
		synchronized(HALONITER_QUEUE_LOCK) {
			PENDING_HALONITER_QUEUE.clear();
			PENDING_HALONITER_SET.clear();
		}
		GUARDED_WORLDS.clear();
		ChunkProviderEuropaLost.clearAllVolcanoHeartCache();
		EuropaStormManager.clearAllServerState();
		com.makentmgreatagain.europa.entity.EuropaFishSpawner.clearAllServerState();
		com.makentmgreatagain.hook.EuropaMachineEnvHook.clearAllServerState();
	}

	/** 仅移除指定维度下的待执行室外环境任务，保留其他维度的任务队列。 */
	static void clearPendingEnvForDimension(int dimId) {
		for(int i = PENDING_ENV.size() - 1; i >= 0; i--) {
			if(PENDING_ENV.get(i).dimId == dimId) {
				PENDING_ENV.remove(i);
			}
		}
	}

	/** 维度卸载时仅清理该维度的洁净室、卤硝岩补刷队列与环境延迟任务；玩家暴露状态在玩家离开环境时清理，全局清理留至停服。 */
	@SubscribeEvent
	public void onWorldUnload(WorldEvent.Unload event) {
		if(event != null && event.world != null && !event.world.isRemote) {
			EuropaCleanRoomManager.clearDimension(event.world);
			int dimId = event.world.provider != null ? event.world.provider.dimensionId : Integer.MIN_VALUE;
			synchronized(HALONITER_QUEUE_LOCK) {
				PENDING_HALONITER_QUEUE.remove(Integer.valueOf(dimId));
				PENDING_HALONITER_SET.remove(Integer.valueOf(dimId));
			}
			clearPendingEnvForDimension(dimId);
			GUARDED_WORLDS.remove(event.world);
			ChunkProviderEuropaLost.clearVolcanoHeartCache(event.world);
			EuropaStormManager.clearDimension(dimId);
			com.makentmgreatagain.tileentity.XenTransceiverNetwork.clearWorld(event.world);
		}
	}

	private static long packChunkKey(int cx, int cz) {
		return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
	}

	/** 旧存档兼容：从磁盘加载已生成的欧罗巴区块时，若未达当前卤硝岩版本号则入队渐进补刷。 */
	@SubscribeEvent
	public void onChunkDataLoadHaloniter(ChunkDataEvent.Load event) {
		if(event == null || event.world == null || event.world.isRemote || event.getChunk() == null) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		Chunk chunk = event.getChunk();
		if(!chunk.isTerrainPopulated) return;
		NBTTagCompound data = event.getData();
		if(data != null && data.getByte(TAG_HALONITER_VER) >= ChunkProviderEuropaLost.HALONITER_RETROGEN_VERSION) {
			return;
		}
		int dimId = event.world.provider != null ? event.world.provider.dimensionId : 0;
		long key = packChunkKey(chunk.xPosition, chunk.zPosition);
		synchronized(HALONITER_QUEUE_LOCK) {
			Integer dimKey = Integer.valueOf(dimId);
			Set<Long> set = PENDING_HALONITER_SET.get(dimKey);
			if(set == null) {
				set = new HashSet<Long>();
				PENDING_HALONITER_SET.put(dimKey, set);
			}
			if(set.add(Long.valueOf(key))) {
				ArrayDeque<Long> q = PENDING_HALONITER_QUEUE.get(dimKey);
				if(q == null) {
					q = new ArrayDeque<Long>();
					PENDING_HALONITER_QUEUE.put(dimKey, q);
				}
				q.addLast(Long.valueOf(key));
			}
		}
	}

	/** 保存欧罗巴区块时写入卤硝岩版本号；仍在等待补刷的区块暂不标记，确保下次加载继续补刷。 */
	@SubscribeEvent
	public void onChunkDataSaveHaloniter(ChunkDataEvent.Save event) {
		if(event == null || event.world == null || event.world.isRemote || event.getChunk() == null) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		Chunk chunk = event.getChunk();
		if(!chunk.isTerrainPopulated || event.getData() == null) return;
		int dimId = event.world.provider != null ? event.world.provider.dimensionId : 0;
		long key = packChunkKey(chunk.xPosition, chunk.zPosition);
		synchronized(HALONITER_QUEUE_LOCK) {
			Set<Long> set = PENDING_HALONITER_SET.get(Integer.valueOf(dimId));
			if(set != null && set.contains(Long.valueOf(key))) {
				return;
			}
		}
		event.getData().setByte(TAG_HALONITER_VER, ChunkProviderEuropaLost.HALONITER_RETROGEN_VERSION);
	}

	/** 每 tick 限流补刷最多 4 个已加载的旧存档区块，避免刚进存档时卡顿，且仅替换天然 Eeloo 岩石。 */
	private static void processPendingHaloniterRetrogen(World world) {
		if(world == null || world.isRemote || world.provider == null) return;
		Integer dimKey = Integer.valueOf(world.provider.dimensionId);
		for(int i = 0; i < HALONITER_RETROGEN_CHUNKS_PER_TICK; i++) {
			Long boxedKey;
			synchronized(HALONITER_QUEUE_LOCK) {
				ArrayDeque<Long> q = PENDING_HALONITER_QUEUE.get(dimKey);
				if(q == null || q.isEmpty()) return;
				boxedKey = q.pollFirst();
			}
			if(boxedKey == null) return;
			long key = boxedKey.longValue();
			int cx = (int) (key >> 32);
			int cz = (int) key;
			if(world.getChunkProvider().chunkExists(cx, cz)) {
				Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
				if(chunk != null && chunk.isTerrainPopulated) {
					int placed = ChunkProviderEuropaLost.retrogenHaloniterStrata(world, cx, cz);
					if(placed > 0) {
						chunk.setChunkModified();
					}
				}
			}
			synchronized(HALONITER_QUEUE_LOCK) {
				Set<Long> set = PENDING_HALONITER_SET.get(dimKey);
				if(set != null) {
					set.remove(boxedKey);
				}
			}
		}
	}

	/**
	 * 兜底清理：若实体在欧罗巴世界内接触到任何非法存在的下界/末地传送门方块，立刻销毁并阻断传送计时。
	 */
	@SubscribeEvent
	public void onLivingPortalGuard(LivingUpdateEvent event) {
		if(event == null || event.entityLiving == null) return;
		EntityLivingBase living = event.entityLiving;
		if(living.worldObj == null || living.worldObj.isRemote) return;
		if(!EuropaLostMode.isEuropaWorld(living.worldObj)) return;

		int bx = MathHelper.floor_double(living.posX);
		int by = MathHelper.floor_double(living.boundingBox.minY + 0.2D);
		int bz = MathHelper.floor_double(living.posZ);
		Block b = living.worldObj.getBlock(bx, by, bz);
		if(b == Blocks.portal || b == Blocks.end_portal) {
			living.worldObj.setBlockToAir(bx, by, bz);
			living.timeUntilPortal = 100;
		}
	}

	/**
	 * 挂载世界级方块变更监听：欧罗巴世界内通过任何方式(打火石、火焰弹、岩浆蔓延、雷击、发射器、
	 * 末影之眼、模组物品或 /setblock)生成的下界/末地传送门方块会在写入瞬间被抹除。
	 */
	@SubscribeEvent
	public void onWorldLoad(WorldEvent.Load event) {
		if(event == null || event.world == null || event.world.isRemote) return;
		if(EuropaLostMode.isEuropaWorld(event.world)) {
			EuropaLostMode.installWorldGeneratorGuard();
		}
		if(event.world.provider != null && event.world.provider.dimensionId == 0) {
			EuropaSaveRecipeController.setActive(EuropaLostMode.isEuropaSave(event.world));
		}
		if(EuropaLostMode.isEuropaSave(event.world)) {
			enforceNormalDifficulty(event.world);
		}
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		EuropaCleanRoomManager.loadResidualZones(event.world);
		if(GUARDED_WORLDS.add(event.world)) {
			event.world.addWorldAccess(new PortalBlockerWorldAccess(event.world));
		}
	}

	/**
	 * 潜行右键点击正压空气洗涤机（手持非方块物品如工具/武器/口哨等时原版会跳过 onBlockActivated）：
	 * 仍触发 5 秒范围标红预览与服务端气密复检；手持方块类物品时放行，保留潜行贴机放置管道/方块的手感。
	 */
	@SubscribeEvent(priority = EventPriority.HIGH)
	public void onAirScrubberSneakInteract(PlayerInteractEvent event) {
		if(event == null || event.world == null || event.entityPlayer == null) return;
		if(event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
		if(!event.entityPlayer.isSneaking()) return;
		ItemStack held = event.entityPlayer.getCurrentEquippedItem();
		if(held == null || held.getItem() == null) return; // 空手交由 Block.onBlockActivated 自然处理
		if(held.getItem() instanceof net.minecraft.item.ItemBlock) return; // 保留潜行贴机放置管道/方块
		Block target = event.world.getBlock(event.x, event.y, event.z);
		if(!(target instanceof BlockPositiveAirScrubber)) return;

		((BlockPositiveAirScrubber) target).triggerRangePreviewAndRecheck(event.world, event.x, event.y, event.z);
		event.useItem = Event.Result.DENY;
		event.useBlock = Event.Result.DENY;
		event.setCanceled(true);
	}

	/**
	 * 玩家在欧罗巴维度右键点击受环境限制的机器（冷却塔 / 室外或未达标洁净室内的精密化工与燃烧设备）时，
	 * 立即给出清晰原因提示（不阻止打开界面取出物品，也不破坏机器本体）。
	 */
	@SubscribeEvent(priority = EventPriority.NORMAL)
	public void onRestrictedMachineInteract(PlayerInteractEvent event) {
		if(event == null || event.world == null || event.world.isRemote || event.entityPlayer == null) return;
		if(event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;
		com.makentmgreatagain.hook.EuropaMachineEnvHook.notifyPlayerOnBlockInteract(
				event.world, event.x, event.y, event.z, event.entityPlayer);
	}

	/**
	 * 阻止玩家在欧罗巴世界内对黑曜石点火或向末地传送门框架镶嵌末影之眼（避免浪费耐久/末影之眼）。
	 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onPortalInteract(PlayerInteractEvent event) {
		if(event == null || event.world == null || event.entityPlayer == null) return;
		if(event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;

		ItemStack held = event.entityPlayer.getCurrentEquippedItem();
		if(held == null || held.getItem() == null) return;
		Item item = held.getItem();
		Block target = event.world.getBlock(event.x, event.y, event.z);

		if(target == Blocks.end_portal_frame && item == Items.ender_eye) {
			event.useItem = Event.Result.DENY;
			event.useBlock = Event.Result.DENY;
			event.setCanceled(true);
			return;
		}
		if(item == Items.flint_and_steel || item == Items.fire_charge) {
			if(target == Blocks.obsidian) {
				event.useItem = Event.Result.DENY;
				event.useBlock = Event.Result.DENY;
				event.setCanceled(true);
				return;
			}
			// 欧罗巴室外低氧有毒大气中禁止点燃明火（正压洁净室内允许点火）：
			// 洁净室数据仅保存在服务端，此处必须仅在服务端做权威判定，避免多人客户端因本地无洁净室缓存而误拦洁净室内点火
			if(!event.world.isRemote) {
				int ix = event.x, iy = event.y, iz = event.z;
				switch(event.face) {
				case 0: iy--; break;
				case 1: iy++; break;
				case 2: iz--; break;
				case 3: iz++; break;
				case 4: ix--; break;
				case 5: ix++; break;
				default: break;
				}
				if(!canPlantSurviveAt(event.world, ix, iy, iz)) {
					event.useItem = Event.Result.DENY;
					event.useBlock = Event.Result.DENY;
					event.setCanceled(true);
					event.world.playSoundEffect(ix + 0.5D, iy + 0.5D, iz + 0.5D, "random.click", 0.5F, 0.70F);
					if(event.entityPlayer.inventoryContainer != null) {
						event.entityPlayer.inventoryContainer.detectAndSendChanges();
					}
				}
			}
		}
	}

	/** 拦截直接放置传送门方块。 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onPortalBlockPlace(BlockEvent.PlaceEvent event) {
		if(event == null || event.world == null || !EuropaLostMode.isEuropaWorld(event.world)) return;
		if(event.block == Blocks.portal || event.block == Blocks.end_portal) {
			event.setCanceled(true);
		}
	}

	/**
	 * 维度跳转管控：
	 * <ul>
	 *   <li><b>航天版欧罗巴失联存档</b>：启用玩家本体跨维白名单，仅放行本附属内部传送、创造模式及 NTM: Space
	 *       原生航天跳转（调用栈含 {@code com.hbm.dim.}）；其余所有第三方/普通传送器（含下界/末地/主世界/外星）
	 *       均加入延迟回退队列，在 {@link #onServerTick} 中精准送回原维度原坐标，不影响物品/流体/能量跨维物流；</li>
	 *   <li><b>基础 HBM 单世界模式</b>：仅拦截非法进入下界(-1)或末地(1)并送回主世界安全坐标。</li>
	 * </ul>
	 */
	@SubscribeEvent
	public void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
		if(event == null || !(event.player instanceof EntityPlayerMP)) return;
		EntityPlayerMP mp = (EntityPlayerMP) event.player;
		UUID uid = mp.getUniqueID();
		LAST_SYNC.remove(uid);
		if(mp.worldObj != null && EuropaLostMode.isEuropaWorld(mp.worldObj)) {
			EuropaStormManager.syncToPlayer(mp);
		} else {
			ATMOS_EXPOSURE.remove(uid);
			HYPOXIA_HINT_COOLDOWN.remove(uid);
			TOXIC_HINT_COOLDOWN.remove(uid);
			CORROSIVE_HINT_COOLDOWN.remove(uid);
		}

		MinecraftServer server = MinecraftServer.getServer();
		if(server == null) return;
		WorldServer overworld = server.worldServerForDimension(0);
		if(!EuropaLostMode.isEuropaSave(overworld)) return;

		if(EuropaSpaceCompat.isEelooModeActive()) {
			boolean allowed = EuropaSpaceCompat.isInternalTransferActive()
					|| mp.capabilities.isCreativeMode
					|| isSpacecraftDimensionTransfer();
			if(allowed) {
				if(event.toDim != -1 && event.toDim != 1
						&& !PENDING_RELOG_RETURN.containsKey(uid)
						&& !PENDING_ILLEGAL_DIM_REVERT.containsKey(uid)) {
					LAST_VALID_POS.put(uid, new PlayerPosSnapshot(
							event.toDim, mp.posX, mp.posY, mp.posZ,
							mp.rotationYaw, mp.rotationPitch));
				}
				return;
			}

			mp.timeUntilPortal = 100;
			PendingDimRevert existing = PENDING_ILLEGAL_DIM_REVERT.get(uid);
			if(existing != null) {
				existing.ticksLeft = 2;
			} else {
				PlayerPosSnapshot snap = LAST_VALID_POS.get(uid);
				if(snap != null && (snap.dim == -1 || snap.dim == 1 || snap.dim == event.toDim)) {
					snap = null;
				}
				PENDING_ILLEGAL_DIM_REVERT.put(uid, new PendingDimRevert(2, snap));
				ChatComponentTranslation msg = new ChatComponentTranslation("mnga.europa.space_transfer_blocked");
				msg.getChatStyle().setColor(EnumChatFormatting.RED).setBold(Boolean.TRUE);
				mp.addChatMessage(msg);
			}
			return;
		}

		if(event.toDim != -1 && event.toDim != 1) return;

		mp.timeUntilPortal = 100;
		ChunkCoordinates bed = mp.getBedLocation(0);
		ChunkCoordinates dest = (bed != null) ? bed : overworld.getSpawnPoint();
		double tx = dest.posX + 0.5D;
		double ty = Math.max(dest.posY + 0.5D, EuropaLostMode.SEA_LEVEL + 2.0D);
		double tz = dest.posZ + 0.5D;
		TileEntityMachineTeleporter.teleportPlayerInterdimensionally(mp, tx, ty, tz, 0);
	}

	private static final class PortalBlockerWorldAccess implements IWorldAccess {
		private final World world;
		private boolean clearing = false;

		PortalBlockerWorldAccess(World world) {
			this.world = world;
		}

		@Override
		public void markBlockForUpdate(int x, int y, int z) {
			if(clearing) return;
			Block b = world.getBlock(x, y, z);
			if(b == Blocks.portal || b == Blocks.end_portal) {
				clearing = true;
				try {
					world.setBlockToAir(x, y, z);
				} finally {
					clearing = false;
				}
			} else if(!world.isRemote && b == Blocks.snow_layer) {
				// 欧罗巴无水酸雨严禁在高海拔或火山表面降下白雪：立即清除天气/火山热区积雪
				if(world.isRaining() || ChunkProviderEuropaLost.isInVolcanoHeatZone(world, x, z)) {
					clearing = true;
					try {
						world.setBlockToAir(x, y, z);
					} finally {
						clearing = false;
					}
				}
			} else if(!world.isRemote && (b == Blocks.water || b == Blocks.flowing_water)) {
				// 室外倒出淡水：3.5 秒后受 -25°C 极寒冻结为冰块
				if(!canPlantSurviveAt(world, x, y, z)) {
					queueOutdoorEnvCheck(world, x, y, z, 70);
				}
			} else if(!world.isRemote && b == Blocks.fire) {
				if(!canPlantSurviveAt(world, x, y, z)) {
					queueOutdoorEnvCheck(world, x, y, z, 10);
				}
			}
		}

		@Override public void markBlockForRenderUpdate(int x, int y, int z) {}
		@Override public void markBlockRangeForRenderUpdate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}
		@Override public void playSound(String soundName, double x, double y, double z, float volume, float pitch) {}
		@Override public void playSoundToNearExcept(EntityPlayer except, String soundName, double x, double y, double z, float volume, float pitch) {}
		@Override public void spawnParticle(String name, double x, double y, double z, double vx, double vy, double vz) {}
		@Override public void onEntityCreate(Entity entity) {}
		@Override public void onEntityDestroy(Entity entity) {}
		@Override public void playRecord(String recordName, int x, int y, int z) {}
		@Override public void broadcastSound(int soundId, int x, int y, int z, int data) {}
		@Override public void playAuxSFX(EntityPlayer player, int sfxType, int x, int y, int z, int data) {}
		@Override public void destroyBlockPartially(int breakerId, int x, int y, int z, int progress) {}
		@Override public void onStaticEntitiesChanged() {}
	}

	@SubscribeEvent
	public void onCreateSpawnPosition(WorldEvent.CreateSpawnPosition event) {
		if(event == null || event.world == null || event.world.isRemote) return;
		// 航天版 Eeloo 模式下，主世界保留为正常 Kerbin 地形与出生点，孤台建在 Eeloo (dim=413026)
		if(EuropaSpaceCompat.isEelooModeActive()) return;
		if(!EuropaLostMode.isEuropaWorld(event.world)) return;

		World world = event.world;
		world.getWorldInfo().setSpawnPosition(
				EuropaStarterBaseBuilder.SPAWN_X,
				EuropaStarterBaseBuilder.SPAWN_Y,
				EuropaStarterBaseBuilder.SPAWN_Z);
		EuropaStarterBaseBuilder.build(world);
		event.setCanceled(true);
	}
}
