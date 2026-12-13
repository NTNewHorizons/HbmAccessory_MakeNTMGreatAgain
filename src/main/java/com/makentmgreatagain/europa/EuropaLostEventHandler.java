package com.makentmgreatagain.europa;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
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
	private static final Map<UUID, Float> LAST_SENT_HAZE = new HashMap<UUID, Float>();
	private static final List<PendingEnvAction> PENDING_ENV = new ArrayList<PendingEnvAction>();
	private static final String TAG_INITIAL_SPAWNED = "mnga_europa_initial_spawned";
	public static final DamageSource DMG_ACID_MIST = new DamageSource("mnga.acid_mist").setDamageBypassesArmor();
	public static final DamageSource DMG_ACID_RAIN = new DamageSource("mnga.acid_rain").setDamageBypassesArmor();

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
		if(living instanceof EntityPlayer && ((EntityPlayer) living).capabilities.isFlying) return;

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
			if(LAST_SENT_HAZE.remove(uid) != null && player instanceof EntityPlayerMP && ModNetwork.NETWORK != null) {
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

		// 同步当前坐标雾霾浓度至客户端（含创造模式，便于实时查看未封闭慢渗与洗涤机缓慢清除效果）
		// 航天版中若玩家身处航天版原生空气泵/密封舱维持的可呼吸室内（按坐标检查房间大气，不受宇航服影响），同样视为无雾霾洁净室内
		float roomHaze = EuropaCleanRoomManager.getAtmosphereHaze(player.worldObj, px, pyEye, pz);
		if(roomHaze > 0.0F && (EuropaSpaceCompat.isBreathableBySpaceModAt(player.worldObj, px, pyEye, pz)
				|| EuropaSpaceCompat.isBreathableBySpaceModAt(player.worldObj, px, MathHelper.floor_double(player.posY + 0.5D), pz))) {
			roomHaze = 0.0F;
		}
		syncHazeToClient(player, roomHaze);

		if(player.capabilities.isCreativeMode) {
			ATMOS_EXPOSURE.remove(uid);
			return;
		}
		boolean deductTick = (player.ticksExisted % 10) == 0;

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

		// ---- 情况 B：身处正压空气洗涤机维持的严密洁净室内（雾霾 < 35% 即安全），或航天版空气泵可呼吸室内 ----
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
		if(!EuropaLostMode.isEuropaWorld(player.worldObj)) return;
		if(player.isPotionActive(Potion.nightVision)) {
			player.removePotionEffect(Potion.nightVision.id);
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

	private static void syncHazeToClient(EntityPlayer player, float haze) {
		if(!(player instanceof EntityPlayerMP) || ModNetwork.NETWORK == null) return;
		UUID uid = player.getUniqueID();
		Float prev = LAST_SENT_HAZE.get(uid);
		if(prev == null || Math.abs(prev.floatValue() - haze) >= 0.02F || (player.ticksExisted % 40) == 0) {
			LAST_SENT_HAZE.put(uid, Float.valueOf(haze));
			int dim = (player.worldObj != null && player.worldObj.provider != null)
					? player.worldObj.provider.dimensionId : player.dimension;
			ModNetwork.NETWORK.sendTo(new EuropaAtmosphereSyncPacket(haze, true, dim), (EntityPlayerMP) player);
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
		if(event == null || event.phase != TickEvent.Phase.END || event.world == null || event.world.isRemote) return;
		World world = event.world;
		if(EuropaLostMode.isEuropaWorld(world)) {
			guardNonEnvironmentPumps(world);
			EuropaStormManager.tickWorld(world);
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
				|| event.entityLiving instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem) return;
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
				|| living instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem) return;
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
		boolean isEuropa = EuropaLostMode.isEuropaSave(player.worldObj);
		if(player instanceof EntityPlayerMP && ModNetwork.NETWORK != null) {
			ModNetwork.NETWORK.sendTo(new com.makentmgreatagain.packet.EuropaModeSyncPacket(isEuropa), (EntityPlayerMP) player);
		}
		if(!isEuropa) {
			if(EuropaLostMode.isEuropaWorld(player.worldObj)) {
				LAST_SENT_HAZE.remove(player.getUniqueID());
				EuropaStormManager.syncToPlayer(player);
			}
			return;
		}
		enforceNormalDifficulty(player.worldObj);

		NBTTagCompound entityData = player.getEntityData();
		NBTTagCompound persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		if(!persisted.getBoolean(TAG_INITIAL_SPAWNED)) {
			persisted.setBoolean(TAG_INITIAL_SPAWNED, true);
			entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
			if(EuropaSpaceCompat.isEelooModeActive() && player instanceof EntityPlayerMP) {
				// 航天版模式：直接送入 Sarnus 卫星 Eeloo (dim=413026) 的孤台-01 二楼起居室
				EuropaSpaceCompat.transferPlayerToEelooCrewQuarters((EntityPlayerMP) player);
			} else if(EuropaLostMode.isEuropaWorld(player.worldObj)) {
				placeInCrewQuarters(player);
			}
		}
		LAST_SENT_HAZE.remove(player.getUniqueID());
		EuropaStormManager.syncToPlayer(player);
	}

	/** 玩家无床位重生时，同样强制落回二楼生活起居室内，绝不刷到室外。 */
	@SubscribeEvent
	public void onPlayerRespawn(PlayerRespawnEvent event) {
		if(event == null || event.player == null || event.player.worldObj == null || event.player.worldObj.isRemote) return;
		EntityPlayer player = event.player;
		if(!EuropaLostMode.isEuropaSave(player.worldObj)) {
			if(EuropaLostMode.isEuropaWorld(player.worldObj)) {
				LAST_SENT_HAZE.remove(player.getUniqueID());
				EuropaStormManager.syncToPlayer(player);
			}
			return;
		}

		if(EuropaSpaceCompat.isEelooModeActive() && player instanceof EntityPlayerMP) {
			int eelooDim = EuropaSpaceCompat.getEelooDimensionId();
			if(!hasValidBedInDimension(player, eelooDim) && !hasValidBedInDimension(player, 0)) {
				EuropaSpaceCompat.transferPlayerToEelooCrewQuarters((EntityPlayerMP) player);
			}
		} else if(EuropaLostMode.isEuropaWorld(player.worldObj)) {
			if(!hasValidBedInDimension(player, 0)) {
				placeInCrewQuarters(player);
			}
		}
		ATMOS_EXPOSURE.remove(player.getUniqueID());
		LAST_SENT_HAZE.remove(player.getUniqueID());
		EuropaStormManager.syncToPlayer(player);
	}

	@SubscribeEvent
	public void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
		if(event != null && event.player != null) {
			UUID uid = event.player.getUniqueID();
			ATMOS_EXPOSURE.remove(uid);
			LAST_SENT_HAZE.remove(uid);
		}
	}

	/** 客户端退出单人存档或断开多人服务器时，立即卸载欧罗巴专属配方，防止污染主菜单与其他普通存档。 */
	@SubscribeEvent
	public void onClientDisconnect(cpw.mods.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
		EuropaSaveRecipeController.setActive(false);
		EuropaLostMode.clearClientSyncedState();
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onPlayerDeath(LivingDeathEvent event) {
		if(event == null || event.entityLiving == null) return;
		if(event.entityLiving instanceof EntityPlayer) {
			ATMOS_EXPOSURE.remove(event.entityLiving.getUniqueID());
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

	/** 世界卸载时清理正压洁净室缓存与玩家大气暴露计时，防止跨存档残留。 */
	@SubscribeEvent
	public void onWorldUnload(WorldEvent.Unload event) {
		if(event != null && event.world != null && !event.world.isRemote) {
			EuropaCleanRoomManager.clearDimension(event.world);
			ATMOS_EXPOSURE.clear();
			LAST_SENT_HAZE.clear();
			PENDING_ENV.clear();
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
			// 欧罗巴室外低氧有毒大气中禁止点燃明火（正压洁净室内允许点火）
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
				if(!event.world.isRemote) {
					event.world.playSoundEffect(ix + 0.5D, iy + 0.5D, iz + 0.5D, "random.click", 0.5F, 0.70F);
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
	 * 维度跳转终极拦截：若欧罗巴失联存档内玩家通过任何非常规手段（如模组传送器、调查仪或指令）
	 * 试图进入下界(-1)或末地(1)，立即送回主世界安全坐标（不影响未来航天版其他外星维度）。
	 */
	@SubscribeEvent
	public void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
		if(event == null || !(event.player instanceof EntityPlayerMP)) return;
		EntityPlayerMP mp = (EntityPlayerMP) event.player;
		LAST_SENT_HAZE.remove(mp.getUniqueID());
		if(mp.worldObj != null && EuropaLostMode.isEuropaWorld(mp.worldObj)) {
			EuropaStormManager.syncToPlayer(mp);
		}
		if(event.toDim != -1 && event.toDim != 1) return;

		MinecraftServer server = MinecraftServer.getServer();
		if(server == null) return;
		WorldServer overworld = server.worldServerForDimension(0);
		if(!EuropaLostMode.isEuropaSave(overworld)) return;

		EntityPlayerMP player = (EntityPlayerMP) event.player;
		player.timeUntilPortal = 100;
		if(EuropaSpaceCompat.isEelooModeActive()) {
			EuropaSpaceCompat.transferPlayerToEelooCrewQuarters(player);
			return;
		}
		ChunkCoordinates bed = player.getBedLocation(0);
		ChunkCoordinates dest = (bed != null) ? bed : overworld.getSpawnPoint();
		double tx = dest.posX + 0.5D;
		double ty = Math.max(dest.posY + 0.5D, EuropaLostMode.SEA_LEVEL + 2.0D);
		double tz = dest.posZ + 0.5D;
		TileEntityMachineTeleporter.teleportPlayerInterdimensionally(player, tx, ty, tz, 0);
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
