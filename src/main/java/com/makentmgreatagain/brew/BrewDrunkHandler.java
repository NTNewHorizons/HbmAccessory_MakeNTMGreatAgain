package com.makentmgreatagain.brew;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import com.hbm.extprop.HbmLivingProps;
import com.hbm.handler.radiation.ChunkRadiationManager;
import com.makentmgreatagain.blocks.BlockBrewVat;
import com.makentmgreatagain.init.ModNetwork;
import com.makentmgreatagain.items.ItemIndustrialBottle;
import com.makentmgreatagain.packet.CellarBuffSyncPacket;
import com.makentmgreatagain.tileentity.TileEntityBrewVat;

import api.hbm.energymk2.IBatteryItem;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerRepair;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrewingStand;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerPickupXpEvent;
import net.minecraftforge.event.entity.player.PlayerUseItemEvent;
import net.minecraftforge.event.world.BlockEvent;

/**
 * 酿酒微醺度（BAC）、痛觉麻木缓伤池、以及 12 种 HBM 隐藏地窖特质 + 5 种陈年异变的双端同步事件处理器。
 *
 * <p>客户端通过 {@link CellarBuffSyncPacket} 接收 4 字节激活掩码，确保挖掘速度、吃喝读条、衰变冻结与高空滑翔
 * 在客户端与服务端行为完全一致，避免联机幽灵方块、读条错位或服务端速度包拉回。</p>
 */
public class BrewDrunkHandler {

	private static final String TAG_BAC = "mnga_brew_bac";
	private static final String TAG_STAGGER = "mnga_brew_stagger";
	private static final String TAG_TICK = "mnga_brew_stagger_tick";

	/** 12 种 HBM 隐藏地窖独有机制的到期世界刻 NBT（均可多次饮用叠加时长，仅自然陈化获得） */
	private static final String TAG_SECRET_SEA_UNTIL      = "mnga_cs_sea";      // 0: 海底水窖（深水工程酒）
	private static final String TAG_SECRET_BEDROCK_UNTIL  = "mnga_cs_bedrock";  // 1: 基岩压窖（压窖保命酒）
	private static final String TAG_SECRET_BEDROCK_STACKS = "mnga_cs_bd_stk";   // 最多叠存 2 次免死挡刀
	private static final String TAG_SECRET_END_UNTIL      = "mnga_cs_end";      // 2: 末地暗窖（稳态隔绝酒）
	private static final String TAG_SECRET_GOLD_UNTIL     = "mnga_cs_gold";     // 3: 金库地窖（金窖保养酒）
	private static final String TAG_SECRET_MYC_UNTIL      = "mnga_cs_myc";      // 4: 菌丝地窖（催产菌酿）
	private static final String TAG_SECRET_RAD_UNTIL      = "mnga_cs_rad";      // 5: 冰水核池（核池冷酿）
	private static final String TAG_SECRET_RAD_BASE       = "mnga_cs_rad_base";
	private static final String TAG_SECRET_FURNACE_UNTIL  = "mnga_cs_furnace";  // 6: 高温炉膛窖（工坊催产酒）
	private static final String TAG_SECRET_REDSTONE_UNTIL = "mnga_cs_redstone"; // 7: 机房电窖（机房充能酒）
	private static final String TAG_SECRET_LEAD_UNTIL     = "mnga_cs_lead";     // 8: 铅盾防化窖（清肺排毒酒）
	private static final String TAG_SECRET_WORKSHOP_UNTIL = "mnga_cs_workshop"; // 9: 车间铁窖（拆迁工兵酒）
	private static final String TAG_SECRET_SKY_UNTIL      = "mnga_cs_sky";      // 10: 高空暗阁（高空施工酒）
	private static final String TAG_SECRET_ORDNANCE_UNTIL = "mnga_cs_ordnance"; // 11: 军火爆破窖（防爆工兵酒）

	/** 陈年随机异变到期世界刻 NBT */
	private static final String TAG_MUT_FAST_EAT_UNTIL    = "mnga_cm_fasteat";  // bit 16: 大口快饮
	private static final String TAG_MUT_STAG_HEAL_UNTIL   = "mnga_cm_stagheal"; // bit 17: 化伤为血
	private static final String TAG_LAST_SYNCED_MASK      = "mnga_cs_syncmask";

	public static final int SYNC_BIT_FAST_EAT      = 16;
	public static final int SYNC_BIT_STAGGER_HEAL  = 17;
	public static final int SYNC_BIT_NO_JUMP       = 18;
	public static final int SYNC_BIT_BALEFIRE_AURA = 19;

	private static final String TAG_NO_JUMP_UNTIL       = "mnga_food_nojump";
	private static final String TAG_BALEFIRE_AURA_UNTIL = "mnga_food_bfaura";
	private static final String TAG_FULL_BELLY_UNTIL    = "mnga_food_fullbelly";

	/** 客户端本地缓存的激活掩码（仅用于本地玩家预测，防止双端不同步） */
	private static volatile int clientActiveMask = 0;

	public static void setClientActiveMask(int mask) {
		clientActiveMask = mask;
	}

	/** 供外部查询玩家是否正处于「稳态隔绝酒 / 清肺排毒酒」的背包危害屏蔽保护中（供 CompositeTankHazardGuard 复用）。 */
	public static boolean isHazardShielded(EntityLivingBase entity) {
		if(!(entity instanceof EntityPlayer)) return false;
		EntityPlayer p = (EntityPlayer) entity;
		return isFlagActive(p, BrewData.SECRET_BIT_END_VOID) || isFlagActive(p, BrewData.SECRET_BIT_LEAD_SHIELD);
	}

	/** 供外部查询玩家是否正处于「稳态隔绝酒」的衰变倒计时冻结保护中（双端可用）。 */
	public static boolean isDecayFrozen(EntityPlayer player) {
		return isFlagActive(player, BrewData.SECRET_BIT_END_VOID);
	}

	/** 供投掷酒瓶查询玩家是否带有「防爆工兵酒」投掷初速强化。 */
	public static boolean hasOrdnanceThrowBoost(EntityPlayer player) {
		return isFlagActive(player, BrewData.SECRET_BIT_ORDNANCE);
	}

	/** 双端统一的激活状态查询：优先走 MC 原生 PotionEffect（自带双端同步、离线暂停与物品栏图标倒计时），无空位时回退至 NBT 同步掩码。 */
	public static boolean isFlagActive(EntityPlayer player, int syncBit) {
		if(player == null || player.worldObj == null) return false;
		BrewPotions.BrewPotion pot = BrewPotions.getBySyncBit(syncBit);
		if(pot != null) {
			return player.isPotionActive(pot);
		}
		if(player.worldObj.isRemote) {
			if(com.makentmgreatagain.MakeNTMGreatAgain.proxy == null
					|| !com.makentmgreatagain.MakeNTMGreatAgain.proxy.isLocalPlayer(player)) {
				return false;
			}
			return (clientActiveMask & (1 << syncBit)) != 0;
		}
		String key = getTimerKeyForBit(syncBit);
		if(key == null) return false;
		return player.getEntityData().getLong(key) > player.worldObj.getTotalWorldTime();
	}

	private static String getTimerKeyForBit(int bit) {
		switch(bit) {
		case BrewData.SECRET_BIT_DEEP_SEA:    return TAG_SECRET_SEA_UNTIL;
		case BrewData.SECRET_BIT_BEDROCK:     return TAG_SECRET_BEDROCK_UNTIL;
		case BrewData.SECRET_BIT_END_VOID:    return TAG_SECRET_END_UNTIL;
		case BrewData.SECRET_BIT_GILDED:      return TAG_SECRET_GOLD_UNTIL;
		case BrewData.SECRET_BIT_MYCELIUM:    return TAG_SECRET_MYC_UNTIL;
		case BrewData.SECRET_BIT_CRYO_RAD:    return TAG_SECRET_RAD_UNTIL;
		case BrewData.SECRET_BIT_FURNACE:     return TAG_SECRET_FURNACE_UNTIL;
		case BrewData.SECRET_BIT_REDSTONE:    return TAG_SECRET_REDSTONE_UNTIL;
		case BrewData.SECRET_BIT_LEAD_SHIELD: return TAG_SECRET_LEAD_UNTIL;
		case BrewData.SECRET_BIT_WORKSHOP:    return TAG_SECRET_WORKSHOP_UNTIL;
		case BrewData.SECRET_BIT_SKY_LOFT:    return TAG_SECRET_SKY_UNTIL;
		case BrewData.SECRET_BIT_ORDNANCE:    return TAG_SECRET_ORDNANCE_UNTIL;
		case SYNC_BIT_FAST_EAT:               return TAG_MUT_FAST_EAT_UNTIL;
		case SYNC_BIT_STAGGER_HEAL:           return TAG_MUT_STAG_HEAL_UNTIL;
		case SYNC_BIT_NO_JUMP:                return TAG_NO_JUMP_UNTIL;
		case SYNC_BIT_BALEFIRE_AURA:          return TAG_BALEFIRE_AURA_UNTIL;
		default:                              return null;
		}
	}

	private static int computeServerActiveMask(EntityPlayer player) {
		if(player == null || player.worldObj == null) return 0;
		long now = player.worldObj.getTotalWorldTime();
		NBTTagCompound ed = player.getEntityData();
		int mask = 0;
		for(int bit = 0; bit < BrewData.SECRET_COUNT; bit++) {
			String key = getTimerKeyForBit(bit);
			if(key != null && ed.getLong(key) > now) mask |= (1 << bit);
		}
		if(ed.getLong(TAG_MUT_FAST_EAT_UNTIL) > now) mask |= (1 << SYNC_BIT_FAST_EAT);
		if(ed.getLong(TAG_MUT_STAG_HEAL_UNTIL) > now) mask |= (1 << SYNC_BIT_STAGGER_HEAL);
		if(ed.getLong(TAG_NO_JUMP_UNTIL) > now) mask |= (1 << SYNC_BIT_NO_JUMP);
		if(ed.getLong(TAG_BALEFIRE_AURA_UNTIL) > now) mask |= (1 << SYNC_BIT_BALEFIRE_AURA);
		return mask;
	}

	/** 野火汉堡：施加绿焰粒子环绕时长（仅视觉粒子，不烧方块）。 */
	public static void applyBalefireAura(EntityPlayer player, long durationTicks) {
		if(player == null || player.worldObj == null || player.worldObj.isRemote) return;
		long now = player.worldObj.getTotalWorldTime();
		player.getEntityData().setLong(TAG_BALEFIRE_AURA_UNTIL, now + Math.max(20L, durationTicks));
		syncMaskToClient(player, true);
	}

	/** 凝聚态中子素压缩饼干：施加无法跳跃时长（不减速）与持久饱腹时长。 */
	public static void applyNeutroniumHardtackEffects(EntityPlayer player, long noJumpTicks, long fullBellyTicks) {
		if(player == null || player.worldObj == null || player.worldObj.isRemote) return;
		long now = player.worldObj.getTotalWorldTime();
		NBTTagCompound ed = player.getEntityData();
		ed.setLong(TAG_NO_JUMP_UNTIL, now + Math.max(20L, noJumpTicks));
		ed.setLong(TAG_FULL_BELLY_UNTIL, now + Math.max(20L, fullBellyTicks));
		syncMaskToClient(player, true);
	}

	private static void syncMaskToClient(EntityPlayer player, boolean force) {
		if(!(player instanceof EntityPlayerMP) || ModNetwork.NETWORK == null) return;
		int cur = computeServerActiveMask(player);
		NBTTagCompound ed = player.getEntityData();
		int prev = ed.hasKey(TAG_LAST_SYNCED_MASK) ? ed.getInteger(TAG_LAST_SYNCED_MASK) : -1;
		if(force || cur != prev) {
			ed.setInteger(TAG_LAST_SYNCED_MASK, cur);
			ModNetwork.NETWORK.sendTo(new CellarBuffSyncPacket(cur), (EntityPlayerMP) player);
		}
	}

	/** 叠加时长辅助：在剩余时长基础上累加（单瓶基础时长随窖藏天数增长，多次饮用可继续延长时间至上限）。 */
	private static int addStackedDuration(NBTTagCompound ed, String key, long now, long addTicks, long maxCapTicks) {
		long curUntil = ed.getLong(key);
		long base = curUntil > now ? curUntil : now;
		long next = Math.min(now + maxCapTicks, base + addTicks);
		ed.setLong(key, next);
		return (int) Math.max(1L, Math.round((next - now) / 1200.0D)); // 返回剩余分钟数
	}

	/** 饮用工业酒瓶后累加微醺度（护肝/净化醒酒清露则主动解酒）。 */
	public static void onDrinkBrew(EntityPlayer player, BrewData d) {
		if(player == null || player.worldObj == null || player.worldObj.isRemote || d == null) return;
		NBTTagCompound ed = player.getEntityData();
		float bac = ed.getFloat(TAG_BAC);
		float stagger = ed.getFloat(TAG_STAGGER);

		if(d.antiDizzy && d.abv < 15.0F) {
			ed.setFloat(TAG_BAC, Math.max(0.0F, bac - 55.0F));
			ed.setFloat(TAG_STAGGER, 0.0F);
			return;
		}

		float add = d.abv * 0.45F;
		if(d.antiDizzy || d.specialTrait == BrewData.TRAIT_IRON_STOMACH) {
			add *= 0.45F;
		}
		float next = Math.min(135.0F, bac + add);
		ed.setFloat(TAG_BAC, next);

		if(next >= 125.0F && !d.antiDizzy && d.specialTrait != BrewData.TRAIT_IRON_STOMACH
				&& player.worldObj.rand.nextFloat() < 0.18F) {
			ChunkCoordinates bed = player.getBedLocation(player.dimension);
			if(bed != null) {
				ChunkCoordinates safe = EntityPlayer.verifyRespawnCoordinates(player.worldObj, bed, false);
				if(safe != null) {
					player.setPositionAndUpdate(safe.posX + 0.5D, safe.posY + 0.2D, safe.posZ + 0.5D);
					player.fallDistance = 0.0F;
					ed.setFloat(TAG_BAC, 28.0F);
					ed.setFloat(TAG_STAGGER, Math.min(stagger, 2.0F));
					int line = player.worldObj.rand.nextInt(2);
					player.addChatMessage(new ChatComponentTranslation("mnga.brew.drunk.blackout." + line));
				}
			}
		}
	}

	/** 施加/叠加原生 MC PotionEffect 时长（并在无空闲 Potion ID 时自动回退到 NBT 计时），返回最新剩余分钟数。 */
	private static int applyCellarEffect(EntityPlayer player, int syncBit, int addTicks, int maxCapTicks, boolean stackBedrockCharge) {
		BrewPotions.BrewPotion pot = BrewPotions.getBySyncBit(syncBit);
		if(pot != null) {
			PotionEffect cur = player.getActivePotionEffect(pot);
			int nextDur = Math.min(maxCapTicks, (cur != null ? cur.getDuration() : 0) + addTicks);
			int nextAmp = 0;
			if(stackBedrockCharge) {
				nextAmp = cur != null ? Math.min(1, cur.getAmplifier() + 1) : 0;
			}
			// 1.7.10 addPotionEffect 在同等级缩短或刷新时需先移除再添加，确保客户端倒计时与等级同步更新
			if(cur != null && cur.getAmplifier() != nextAmp) {
				player.removePotionEffect(pot.id);
			}
			player.addPotionEffect(BrewPotions.createEffect(pot, nextDur, nextAmp));
			return Math.max(1, (int) Math.round(nextDur / 1200.0D));
		}
		// 极端兜底：300+ 模组占满全部药水 ID 时回退到 NBT 计时
		long now = player.worldObj.getTotalWorldTime();
		NBTTagCompound ed = player.getEntityData();
		String key = getTimerKeyForBit(syncBit);
		if(key == null) return 1;
		int mins = addStackedDuration(ed, key, now, addTicks, maxCapTicks);
		if(stackBedrockCharge) {
			int stacks = Math.min(2, ed.getInteger(TAG_SECRET_BEDROCK_STACKS) + 1);
			ed.setInteger(TAG_SECRET_BEDROCK_STACKS, stacks);
		}
		return mins;
	}

	private static int getBedrockChargeCount(EntityPlayer player) {
		BrewPotions.BrewPotion pot = BrewPotions.getBySyncBit(BrewData.SECRET_BIT_BEDROCK);
		if(pot != null) {
			PotionEffect cur = player.getActivePotionEffect(pot);
			return cur != null ? (cur.getAmplifier() + 1) : 0;
		}
		return player.getEntityData().getInteger(TAG_SECRET_BEDROCK_STACKS);
	}

	/** 激活酒瓶携带的全部 HBM 隐藏地窖特质与陈年异变（以 MC 原生 PotionEffect 展示与叠加时长，离线自动暂停）。 */
	@SuppressWarnings("unchecked")
	public static void activateCellarBonuses(EntityPlayer player, BrewData d) {
		if(player == null || player.worldObj == null || player.worldObj.isRemote || d == null) return;
		World world = player.worldObj;
		NBTTagCompound ed = player.getEntityData();

		// 窖藏天数额外延长单瓶时长（每多陈 2 天 +1 分钟，最多额外 +4 分钟）
		int ageBonusTicks = Math.min(4, Math.max(0, d.cellarDays / 2)) * 20 * 60;
		final int MIN = 20 * 60;

		if(d.cellarSecretMask != 0) {
			if(d.hasCellarSecret(BrewData.SECRET_BIT_DEEP_SEA)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_DEEP_SEA, 5 * MIN + ageBonusTicks, 25 * MIN, false);
				player.setAir(300);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.deep_sea", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_BEDROCK)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_BEDROCK, 6 * MIN + ageBonusTicks, 30 * MIN, true);
				int stacks = getBedrockChargeCount(player);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.bedrock", Integer.valueOf(stacks), Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_END_VOID)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_END_VOID, 5 * MIN + ageBonusTicks, 25 * MIN, false);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.end_void", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_GILDED)) {
				int repaired = 0;
				if(repairGearPiece(player.getCurrentEquippedItem(), 0.25F)) repaired++;
				for(int i = 0; i < player.inventory.armorInventory.length; i++) {
					if(repairGearPiece(player.inventory.armorInventory[i], 0.25F)) repaired++;
				}
				if(repaired > 0) {
					player.inventory.markDirty();
					player.inventoryContainer.detectAndSendChanges();
					world.playSoundAtEntity(player, "random.anvil_use", 0.55F, 1.35F);
				}
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_GILDED, 5 * MIN + ageBonusTicks, 25 * MIN, false);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.gilded_vault", Integer.valueOf(repaired), Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_MYCELIUM)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_MYCELIUM, 5 * MIN + ageBonusTicks, 25 * MIN, false);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.mycelium", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_CRYO_RAD)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_CRYO_RAD, 4 * MIN + ageBonusTicks, 20 * MIN, false);
				try {
					ed.setFloat(TAG_SECRET_RAD_BASE, HbmLivingProps.getRadiation(player));
					HbmLivingProps.setRadBuf(player, 0.0F);
				} catch(Throwable ignored) {}
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.cryo_cherenkov", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_FURNACE)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_FURNACE, 4 * MIN + ageBonusTicks, 20 * MIN, false);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.furnace", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_REDSTONE)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_REDSTONE, 5 * MIN + ageBonusTicks, 25 * MIN, false);
				world.playSoundAtEntity(player, "random.fizz", 0.7F, 1.7F);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.redstone", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_LEAD_SHIELD)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_LEAD_SHIELD, 6 * MIN + ageBonusTicks, 30 * MIN, false);
				try {
					HbmLivingProps.setAsbestos(player, 0);
					HbmLivingProps.setBlackLung(player, 0);
					HbmLivingProps.setRadBuf(player, 0.0F);
					HbmLivingProps.getCont(player).clear();
					float curDrx = HbmLivingProps.getDigamma(player);
					if(curDrx > 0.0F) {
						HbmLivingProps.setDigamma(player, Math.max(0.0F, curDrx - 1.5F));
					}
				} catch(Throwable ignored) {}
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.lead_shield", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_WORKSHOP)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_WORKSHOP, 5 * MIN + ageBonusTicks, 25 * MIN, false);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.workshop", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_SKY_LOFT)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_SKY_LOFT, 5 * MIN + ageBonusTicks, 25 * MIN, false);
				player.fallDistance = 0.0F;
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.sky_loft", Integer.valueOf(mins)));
			}
			if(d.hasCellarSecret(BrewData.SECRET_BIT_ORDNANCE)) {
				int mins = applyCellarEffect(player, BrewData.SECRET_BIT_ORDNANCE, 5 * MIN + ageBonusTicks, 25 * MIN, false);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.ordnance", Integer.valueOf(mins)));
			}
		}

		// 随机陈年异变激活（同样以原生 PotionEffect 叠加时长）
		if(d.hasCellarMut(BrewData.MUT_FLAG_EXTEND_BUFFS)) {
			Collection<PotionEffect> active = new ArrayList<PotionEffect>(player.getActivePotionEffects());
			int extended = 0;
			for(PotionEffect pe : active) {
				int pid = pe.getPotionID();
				if(pid >= 0 && pid < Potion.potionTypes.length && Potion.potionTypes[pid] != null
						&& !com.hbm.potion.HbmPotion.getIsBadEffect(Potion.potionTypes[pid]) && !Potion.potionTypes[pid].isInstant()) {
					int nextDur = Math.min(20 * 1800, pe.getDuration() + 20 * 60);
					PotionEffect refreshed = new PotionEffect(pid, nextDur, pe.getAmplifier());
					player.addPotionEffect(refreshed);
					extended++;
				}
			}
			if(extended > 0) {
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.mut.extend_buffs", Integer.valueOf(extended)));
			}
		}
		if(d.hasCellarMut(BrewData.MUT_FLAG_FAST_EAT)) {
			int mins = applyCellarEffect(player, SYNC_BIT_FAST_EAT, 5 * MIN + ageBonusTicks, 25 * MIN, false);
			player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.mut.fast_eat", Integer.valueOf(mins)));
		}
		if(d.hasCellarMut(BrewData.MUT_FLAG_STAGGER_HEAL)) {
			int mins = applyCellarEffect(player, SYNC_BIT_STAGGER_HEAL, 5 * MIN + ageBonusTicks, 25 * MIN, false);
			player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.mut.stagger_heal", Integer.valueOf(mins)));
		}

		syncMaskToClient(player, false);
	}

	private static boolean repairGearPiece(ItemStack st, float ratio) {
		if(st == null || st.getItem() == null || !st.isItemStackDamageable()) return false;
		if(st.getItem() instanceof ItemIndustrialBottle) return false;
		int dmg = st.getItemDamage();
		int max = st.getMaxDamage();
		if(dmg <= 0 || max <= 0) return false;
		int restore = Math.max(1, Math.round(max * ratio));
		st.setItemDamage(Math.max(0, dmg - restore));
		return true;
	}

	/** 登录 / 切维度 / 重生时立刻把最新暗窖状态掩码同步给客户端，杜绝残留脏状态。 */
	@SubscribeEvent
	public void onPlayerLoggedIn(cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent event) {
		syncMaskToClient(event.player, true);
	}

	@SubscribeEvent
	public void onPlayerChangedDimension(cpw.mods.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent event) {
		syncMaskToClient(event.player, true);
	}

	@SubscribeEvent
	public void onPlayerRespawn(cpw.mods.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent event) {
		syncMaskToClient(event.player, true);
	}

	/** 大口快饮（双端同步执行）：吃食物/喝药水/喝酒耗时减半，消除客户端与服务端动画错位。 */
	@SubscribeEvent
	public void onUseItemStart(PlayerUseItemEvent.Start event) {
		if(event.entityPlayer == null || event.entityPlayer.worldObj == null) return;
		if(event.item == null || event.item.getItem() == null) return;
		if(!isFlagActive(event.entityPlayer, SYNC_BIT_FAST_EAT)) return;
		EnumAction act = event.item.getItemUseAction();
		if((act == EnumAction.eat || act == EnumAction.drink) && event.duration > 10 && event.duration < 200) {
			event.duration = Math.max(8, event.duration / 2);
		}
	}

	@SubscribeEvent
	public void onMilkDrink(PlayerUseItemEvent.Finish event) {
		if(event.entityPlayer == null || event.entityPlayer.worldObj.isRemote) return;
		if(event.item != null && event.item.getItem() == Items.milk_bucket) {
			EntityPlayer player = event.entityPlayer;
			NBTTagCompound ed = player.getEntityData();
			ed.setFloat(TAG_BAC, 0.0F);
			ed.setFloat(TAG_STAGGER, 0.0F);
			ed.setInteger(TAG_SECRET_BEDROCK_STACKS, 0);
			for(int bit = 0; bit < BrewData.SECRET_COUNT; bit++) {
				String key = getTimerKeyForBit(bit);
				if(key != null) ed.setLong(key, 0L);
				BrewPotions.BrewPotion p = BrewPotions.getBySyncBit(bit);
				if(p != null && player.isPotionActive(p)) {
					player.removePotionEffect(p.id);
				}
			}
			ed.setLong(TAG_MUT_FAST_EAT_UNTIL, 0L);
			ed.setLong(TAG_MUT_STAG_HEAL_UNTIL, 0L);
			ed.setLong(TAG_NO_JUMP_UNTIL, 0L);
			ed.setLong(TAG_BALEFIRE_AURA_UNTIL, 0L);
			ed.setLong(TAG_FULL_BELLY_UNTIL, 0L);
			if(BrewPotions.FAST_EAT != null && player.isPotionActive(BrewPotions.FAST_EAT)) {
				player.removePotionEffect(BrewPotions.FAST_EAT.id);
			}
			if(BrewPotions.STAGGER_HEAL != null && player.isPotionActive(BrewPotions.STAGGER_HEAL)) {
				player.removePotionEffect(BrewPotions.STAGGER_HEAL.id);
			}
			syncMaskToClient(player, true);
		}
	}

	/**
	 * 双端完全一致的挖掘速度加成（消除客户端破坏进度与服务端不同步导致的幽灵方块）：
	 * - 深水工程酒：消除水下 5× 与水中浮空 5× 减速惩罚；
	 * - 高空施工酒：消除空中浮空 5× 减速惩罚；
	 * - 拆迁工兵酒：挖掘石材/金属/工业方块速度 ×2.2。
	 */
	@SubscribeEvent
	public void onBreakSpeed(PlayerEvent.BreakSpeed event) {
		EntityPlayer player = event.entityPlayer;
		if(player == null || player.worldObj == null) return;

		float mult = 1.0F;
		boolean inWater = player.isInsideOfMaterial(Material.water) || player.isInWater();
		if(inWater && isFlagActive(player, BrewData.SECRET_BIT_DEEP_SEA)) {
			mult *= 5.0F;
			if(!player.onGround) mult *= 5.0F;
		} else if(!inWater && !player.onGround && isFlagActive(player, BrewData.SECRET_BIT_SKY_LOFT)) {
			mult *= 5.0F;
		}
		if(isFlagActive(player, BrewData.SECRET_BIT_WORKSHOP) && event.block != null) {
			Material m = event.block.getMaterial();
			if(m == Material.rock || m == Material.iron || m == Material.anvil
					|| m == Material.piston || m == Material.clay || m == Material.glass) {
				mult *= 2.2F;
			}
		}
		if(mult > 1.01F) {
			event.newSpeed = Math.max(event.newSpeed, event.originalSpeed * mult);
		}
	}

	/** 锁定酒桶：非主人无法破坏，提示该酒桶已有主人。 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onLockedBrewVatBreak(BlockEvent.BreakEvent event) {
		if(event.world == null || event.world.isRemote || !(event.block instanceof BlockBrewVat)) return;
		EntityPlayer player = event.getPlayer();
		if(player == null) return;
		TileEntity te = event.world.getTileEntity(event.x, event.y, event.z);
		if(!(te instanceof TileEntityBrewVat)) return;
		TileEntityBrewVat vat = (TileEntityBrewVat) te;
		if(vat.locked && vat.hasOwner() && !vat.isOwner(player)) {
			event.setCanceled(true);
			vat.notifyOwned(player);
		}
	}

	/** 拆迁工兵酒：挖掘方块时有 50% 概率返还 1 点工具耐久（相当于工具耐久翻倍）。 */
	@SubscribeEvent
	public void onBlockBreak(BlockEvent.BreakEvent event) {
		EntityPlayer player = event.getPlayer();
		if(player == null || player.worldObj == null || player.worldObj.isRemote || player.capabilities.isCreativeMode) return;
		if(!isFlagActive(player, BrewData.SECRET_BIT_WORKSHOP)) return;
		ItemStack held = player.getCurrentEquippedItem();
		if(held != null && held.isItemStackDamageable() && held.getItemDamage() > 0 && player.worldObj.rand.nextBoolean()) {
			held.setItemDamage(held.getItemDamage() - 1);
		}
	}

	/** 金库地窖（金窖保养酒）：拾取经验球翻倍。 */
	@SubscribeEvent
	public void onPickupXp(PlayerPickupXpEvent event) {
		EntityPlayer player = event.entityPlayer;
		if(player == null || player.worldObj == null || player.worldObj.isRemote) return;
		if(event.orb != null && event.orb.xpValue > 0 && isFlagActive(player, BrewData.SECRET_BIT_GILDED)) {
			player.addExperience(event.orb.xpValue);
		}
	}

	/** 高空施工酒免摔伤。 */
	@SubscribeEvent
	public void onLivingAttack(LivingAttackEvent event) {
		if(!(event.entityLiving instanceof EntityPlayer) || event.entityLiving.worldObj.isRemote) return;
		EntityPlayer player = (EntityPlayer) event.entityLiving;
		if(event.source == DamageSource.fall && isFlagActive(player, BrewData.SECRET_BIT_SKY_LOFT)) {
			player.fallDistance = 0.0F;
			event.setCanceled(true);
		}
	}

	@SubscribeEvent(priority = EventPriority.LOW)
	public void onLivingHurt(LivingHurtEvent event) {
		if(event.entityLiving == null || event.entityLiving.worldObj.isRemote) return;
		EntityLivingBase target = event.entityLiving;

		// 1) 玩家近战微醺增伤
		if(event.source != null && event.source.getEntity() instanceof EntityPlayer && !event.source.isProjectile()) {
			EntityPlayer attacker = (EntityPlayer) event.source.getEntity();
			float bac = attacker.getEntityData().getFloat(TAG_BAC);
			if(bac >= 60.0F) {
				event.ammount *= 1.20F;
			} else if(bac >= 25.0F) {
				event.ammount *= 1.12F;
			}
		}

		// 2) 玩家作为受击者：高空施工免摔 / 防爆工兵爆炸减伤 75% / 酣畅缓伤池 / 基岩压窖免死挡刀
		if(target instanceof EntityPlayer && event.source != null) {
			EntityPlayer victim = (EntityPlayer) target;
			if(event.source == DamageSource.fall && isFlagActive(victim, BrewData.SECRET_BIT_SKY_LOFT)) {
				victim.fallDistance = 0.0F;
				event.ammount = 0.0F;
				event.setCanceled(true);
				return;
			}

			// 军火爆破窖（防爆工兵酒）：自身受到的所有爆炸伤害减免 75%
			if(event.source.isExplosion() && isFlagActive(victim, BrewData.SECRET_BIT_ORDNANCE)) {
				event.ammount *= 0.25F;
			}

			if(event.source != DamageSource.outOfWorld && event.source != DamageSource.starve
					&& !event.source.isUnblockable() && event.ammount >= 4.0F) {
				NBTTagCompound ed = victim.getEntityData();
				float bac = ed.getFloat(TAG_BAC);
				if(bac >= 60.0F && bac <= 105.0F) {
					float deferred = Math.min(12.0F, event.ammount * 0.30F);
					event.ammount -= deferred;
					ed.setFloat(TAG_STAGGER, Math.min(20.0F, ed.getFloat(TAG_STAGGER) + deferred));
				}
			}

			boolean isArsenicBrew = event.source != null && "mnga.arsenic_brew".equals(event.source.damageType);
			if(!isArsenicBrew && event.source != DamageSource.outOfWorld && event.ammount >= victim.getHealth()
					&& tryConsumeBedrockSave(victim)) {
				event.ammount = 0.0F;
				event.setCanceled(true);
			}
		}
	}

	/** 兜底拦截绕过 LivingHurtEvent 的致死事件（基岩压窖保命酒）。 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onLivingDeath(LivingDeathEvent event) {
		if(!(event.entityLiving instanceof EntityPlayer) || event.entityLiving.worldObj.isRemote) return;
		if(event.source == DamageSource.outOfWorld
				|| (event.source != null && "mnga.arsenic_brew".equals(event.source.damageType))) return;
		EntityPlayer player = (EntityPlayer) event.entityLiving;
		if(tryConsumeBedrockSave(player)) {
			event.setCanceled(true);
		}
	}

	@SuppressWarnings("unchecked")
	private static boolean tryConsumeBedrockSave(EntityPlayer player) {
		if(!isFlagActive(player, BrewData.SECRET_BIT_BEDROCK)) return false;
		int left;
		BrewPotions.BrewPotion pot = BrewPotions.getBySyncBit(BrewData.SECRET_BIT_BEDROCK);
		if(pot != null) {
			PotionEffect cur = player.getActivePotionEffect(pot);
			if(cur == null) return false;
			int remDur = cur.getDuration();
			int amp = cur.getAmplifier();
			player.removePotionEffect(pot.id);
			if(amp > 0) {
				player.addPotionEffect(BrewPotions.createEffect(pot, remDur, amp - 1));
				left = amp;
			} else {
				left = 0;
			}
		} else {
			NBTTagCompound ed = player.getEntityData();
			left = Math.max(0, ed.getInteger(TAG_SECRET_BEDROCK_STACKS) - 1);
			ed.setInteger(TAG_SECRET_BEDROCK_STACKS, left);
			if(left <= 0) {
				ed.setLong(TAG_SECRET_BEDROCK_UNTIL, 0L);
				syncMaskToClient(player, false);
			}
		}
		player.setHealth(Math.min(player.getMaxHealth(), 6.0F));
		player.extinguish();
		player.fallDistance = 0.0F;
		player.hurtResistantTime = 40;
		World world = player.worldObj;
		AxisAlignedBB box = player.boundingBox.expand(5.0D, 3.0D, 5.0D);
		List<EntityLivingBase> nearby = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		for(EntityLivingBase mob : nearby) {
			if(mob == player) continue;
			double dx = mob.posX - player.posX;
			double dz = mob.posZ - player.posZ;
			double len = Math.max(0.2D, Math.sqrt(dx * dx + dz * dz));
			mob.addVelocity((dx / len) * 1.1D, 0.45D, (dz / len) * 1.1D);
		}
		world.playSoundAtEntity(player, "random.anvil_land", 1.0F, 0.75F);
		world.playSoundAtEntity(player, "random.explode", 0.7F, 1.3F);
		player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.secret.bedrock_triggered", Integer.valueOf(left)));
		return true;
	}

	/** 强制禁止在铁砧中对任何工业酒瓶进行改名或合成。 */
	@SubscribeEvent
	public void onAnvilUpdate(AnvilUpdateEvent event) {
		if(event == null) return;
		if((event.left != null && event.left.getItem() instanceof ItemIndustrialBottle)
				|| (event.right != null && event.right.getItem() instanceof ItemIndustrialBottle)) {
			event.output = null;
			event.setCanceled(true);
		}
	}

	/** 满酒瓶贴标配方只改酒标不倒空酒液，双端在工作台扣料前抑制空瓶返还，避免多得空瓶或客户端幽灵物品。 */
	@SubscribeEvent
	public void onItemCrafted(cpw.mods.fml.common.gameevent.PlayerEvent.ItemCraftedEvent event) {
		if(event == null || event.crafting == null || event.craftMatrix == null) return;
		RecipeBlindBottle.suppressContainerReturnOnCraft(event.crafting, event.craftMatrix);
	}

	@SubscribeEvent
	public void onLivingJump(LivingEvent.LivingJumpEvent event) {
		if(!(event.entityLiving instanceof EntityPlayer)) return;
		EntityPlayer player = (EntityPlayer) event.entityLiving;
		if(isFlagActive(player, SYNC_BIT_NO_JUMP) && !player.capabilities.isFlying && !player.isInWater() && !player.handleLavaMovement()) {
			player.motionY = 0.0D;
		}
	}

	@SuppressWarnings("unchecked")
	@SubscribeEvent
	public void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if(event.phase != TickEvent.Phase.END) return;
		EntityPlayer player = event.player;
		if(player == null || player.worldObj == null) return;

		// 1) 双端清空含酒瓶时的铁砧输出槽，禁止任何改名
		if(player.openContainer instanceof ContainerRepair) {
			ContainerRepair anvil = (ContainerRepair) player.openContainer;
			ItemStack left = anvil.getSlot(0).getStack();
			ItemStack right = anvil.getSlot(1).getStack();
			if((left != null && left.getItem() instanceof ItemIndustrialBottle)
					|| (right != null && right.getItem() instanceof ItemIndustrialBottle)) {
				if(anvil.getSlot(2).getStack() != null) {
					anvil.getSlot(2).putStack(null);
				}
				anvil.maximumCost = 0;
			}
		}

		// 2) 高空施工酒：在客户端执行平滑低重力缓降与潜行滑翔（零服务端速度包拉回），服务端同步清零摔落高度
		if(isFlagActive(player, BrewData.SECRET_BIT_SKY_LOFT) && !player.onGround && !player.isInWater() && !player.capabilities.isFlying) {
			player.fallDistance = 0.0F;
			if(player.worldObj.isRemote && player.motionY < -0.15D) {
				player.motionY = player.isSneaking() ? -0.08D : -0.16D;
				if(player.isSneaking()) {
					Vec3 look = player.getLookVec();
					player.motionX = look.xCoord * 0.28D;
					player.motionZ = look.zCoord * 0.28D;
				}
			}
		}

		// 3) 稳态隔绝酒（双端执行）：反抵消背包中 HBM ItemUnstable 的倒计时（使其停住不爆炸，且客户端 Decay% 也同步定格）
		if(isFlagActive(player, BrewData.SECRET_BIT_END_VOID)) {
			freezeHbmUnstableTimers(player);
		}

		// 3B) 凝聚态中子素压缩饼干：15 秒无法跳跃（完全不减速）
		if(isFlagActive(player, SYNC_BIT_NO_JUMP) && !player.capabilities.isFlying && !player.isInWater() && !player.handleLavaMovement()) {
			if(player.motionY > 0.0D) {
				player.motionY = 0.0D;
			}
		}

		// 3C) 野火汉堡：10 秒绿焰粒子环绕（仅粒子，绝不引燃或烧焦方块）
		if(isFlagActive(player, SYNC_BIT_BALEFIRE_AURA)) {
			if(player.worldObj.isRemote && player.ticksExisted % 2 == 0) {
				double px = player.posX + (player.worldObj.rand.nextDouble() - 0.5D) * 0.8D;
				double py = player.posY + player.worldObj.rand.nextDouble() * 0.6D;
				double pz = player.posZ + (player.worldObj.rand.nextDouble() - 0.5D) * 0.8D;
				player.worldObj.spawnParticle("happyVillager", px, py, pz, 0.0D, 0.04D, 0.0D);
				if(player.ticksExisted % 4 == 0) {
					player.worldObj.spawnParticle("flame", px, py + 0.1D, pz, 0.0D, 0.02D, 0.0D);
				}
			} else if(!player.worldObj.isRemote && player.ticksExisted % 6 == 0 && player.worldObj instanceof WorldServer) {
				((WorldServer) player.worldObj).func_147487_a("happyVillager",
						player.posX, player.posY + 0.45D, player.posZ, 3, 0.35D, 0.3D, 0.35D, 0.02D);
			}
		}

		if(player.worldObj.isRemote) return;
		World world = player.worldObj;
		NBTTagCompound ed = player.getEntityData();

		// 持久饱腹（中子素压缩饼干 10 分钟不掉饥饿）
		if(player.ticksExisted % 40 == 0 && ed.getLong(TAG_FULL_BELLY_UNTIL) > world.getTotalWorldTime()) {
			if(player.getFoodStats().getFoodLevel() < 20 || player.getFoodStats().getSaturationLevel() < 12.0F) {
				player.getFoodStats().addStats(1, 0.6F);
			}
		}

		// 每秒惰性同步一次掩码（仅当有状态自然到期时才发 4 字节包，零带宽浪费）
		if(player.ticksExisted % 20 == 0) {
			syncMaskToClient(player, false);
		}

		float bac = ed.getFloat(TAG_BAC);
		float stagger = ed.getFloat(TAG_STAGGER);

		if(bac > 0.0F) {
			bac = Math.max(0.0F, bac - 0.02F);
			ed.setFloat(TAG_BAC, bac);
			if(bac > 105.0F && player.ticksExisted % 100 == 0) {
				player.addPotionEffect(new PotionEffect(Potion.confusion.id, 90, 0));
			}
		}

		if(stagger > 0.05F) {
			int t = ed.getInteger(TAG_TICK) + 1;
			if(t >= 20) {
				t = 0;
				float bleed = Math.min(stagger, 1.0F);
				stagger = Math.max(0.0F, stagger - bleed);
				ed.setFloat(TAG_STAGGER, stagger);
				if(!player.isDead) {
					if(isFlagActive(player, SYNC_BIT_STAGGER_HEAL)) {
						player.heal(bleed * 0.5F);
					} else if(player.getHealth() > 1.0F) {
						player.setHealth(Math.max(1.0F, player.getHealth() - bleed));
					}
				}
			}
			ed.setInteger(TAG_TICK, t);
		}

		// ---- 12 种 HBM 隐藏地窖周期机制（全部在服务端权威执行）----

		// (A) 深水工程酒：水中锁氧 + 每秒微回血
		if(isFlagActive(player, BrewData.SECRET_BIT_DEEP_SEA)
				&& (player.isInWater() || player.isInsideOfMaterial(Material.water))) {
			if(player.getAir() < 300) player.setAir(300);
			if(player.ticksExisted % 20 == 0 && player.getHealth() < player.getMaxHealth()) {
				player.heal(0.5F);
			}
		}

		// (B) 机房充能酒：每秒给背包与全身装备里的全部 IBatteryItem 无线补 HE 电
		if(player.ticksExisted % 20 == 0 && isFlagActive(player, BrewData.SECRET_BIT_REDSTONE)) {
			rechargePlayerBatteries(player);
		}

		// (C) 工坊催产酒：每 2 tick 为周围 5×5×5 内安全加工机/熔炉追加 1 次 tick（约 1.5×~2× 运转加速，严格排除反应堆/核弹防炸堆）
		if(player.ticksExisted % 2 == 0 && isFlagActive(player, BrewData.SECRET_BIT_FURNACE)) {
			boostNearbySafeMachines(world, player);
		}

		// (D) 金窖保养酒：每 5 tick 自动吸附周围 12 格掉落物与经验球（拆迁大型厂房神器）
		if(player.ticksExisted % 5 == 0 && isFlagActive(player, BrewData.SECRET_BIT_GILDED) && !player.isSneaking()) {
			AxisAlignedBB box = player.boundingBox.expand(12.0D, 6.0D, 12.0D);
			List<EntityItem> items = world.getEntitiesWithinAABB(EntityItem.class, box);
			for(EntityItem item : items) {
				if(!item.isDead && item.delayBeforeCanPickup <= 0) {
					item.setPosition(player.posX, player.posY + 0.25D, player.posZ);
				}
			}
			List<EntityXPOrb> orbs = world.getEntitiesWithinAABB(EntityXPOrb.class, box);
			for(EntityXPOrb orb : orbs) {
				if(!orb.isDead) {
					orb.setPosition(player.posX, player.posY + 0.25D, player.posZ);
				}
			}
		}

		// (E) 催产菌酿：每秒催熟脚下周围 5×5 农作物/树苗/HBM 植物
		if(player.ticksExisted % 20 == 0 && isFlagActive(player, BrewData.SECRET_BIT_MYCELIUM)) {
			int px = MathHelper.floor_double(player.posX);
			int py = MathHelper.floor_double(player.posY);
			int pz = MathHelper.floor_double(player.posZ);
			for(int tries = 0; tries < 6; tries++) {
				int gx = px + world.rand.nextInt(5) - 2;
				int gy = py + world.rand.nextInt(3) - 1;
				int gz = pz + world.rand.nextInt(5) - 2;
				Block b = world.getBlock(gx, gy, gz);
				if(b instanceof IGrowable) {
					IGrowable g = (IGrowable) b;
					if(g.func_149851_a(world, gx, gy, gz, false)) {
						g.func_149853_b(world, world.rand, gx, gy, gz);
					}
				} else if(b != null && b.getTickRandomly() && b.getMaterial() == Material.plants) {
					b.updateTick(world, gx, gy, gz, world.rand);
				}
			}
		}

		// (F) 清肺排毒酒：持续期间每秒压制新增石棉肺与黑肺积累
		if(player.ticksExisted % 20 == 0 && isFlagActive(player, BrewData.SECRET_BIT_LEAD_SHIELD)) {
			try {
				if(HbmLivingProps.getAsbestos(player) > 0) HbmLivingProps.setAsbestos(player, 0);
				if(HbmLivingProps.getBlackLung(player) > 0) HbmLivingProps.setBlackLung(player, 0);
			} catch(Throwable ignored) {}
		}

		// (G) 核池冷酿：每秒反吸环境辐射与新增体内辐射转化为回血/吸收护盾，同时顺带洗掉脚下区块辐射！
		if(player.ticksExisted % 20 == 0 && isFlagActive(player, BrewData.SECRET_BIT_CRYO_RAD)) {
			try {
				float curRad = HbmLivingProps.getRadiation(player);
				float baseRad = ed.getFloat(TAG_SECRET_RAD_BASE);
				float gained = Math.max(0.0F, curRad - baseRad);
				if(gained > 0.01F) {
					HbmLivingProps.setRadiation(player, baseRad);
				} else if(curRad < baseRad) {
					ed.setFloat(TAG_SECRET_RAD_BASE, curRad);
				}
				int px = MathHelper.floor_double(player.posX);
				int py = MathHelper.floor_double(player.posY);
				int pz = MathHelper.floor_double(player.posZ);
				float envRad = ChunkRadiationManager.proxy.getRadiation(world, px, py, pz);
				if(envRad > 0.1F) {
					float scrub = Math.min(envRad, Math.max(2.0F, envRad * 0.18F));
					ChunkRadiationManager.proxy.decrementRad(world, px, py, pz, scrub);
				}
				float absorbed = gained + Math.min(20.0F, envRad * 0.4F);
				if(absorbed >= 0.4F) {
					float healAmt = Math.min(2.0F, 0.4F + absorbed * 0.12F);
					if(player.getHealth() < player.getMaxHealth()) {
						player.heal(healAmt);
					} else {
						float curAbs = player.getAbsorptionAmount();
						if(curAbs < 12.0F) {
							player.setAbsorptionAmount(Math.min(12.0F, curAbs + Math.min(2.0F, healAmt)));
						}
					}
				}
			} catch(Throwable ignored) {}
		}
	}

	private static void freezeHbmUnstableTimers(EntityPlayer player) {
		ItemStack[] inv = player.inventory.mainInventory;
		for(int i = 0; i < inv.length; i++) {
			ItemStack st = inv[i];
			if(st == null || st.getItem() == null || !st.hasTagCompound()) continue;
			if(isClassNamed(st.getItem(), "ItemUnstable") && st.getItemDamage() == 0) {
				int t = st.stackTagCompound.getInteger("timer");
				if(t > 0) st.stackTagCompound.setInteger("timer", t - 1);
			}
		}
	}

	private static boolean isClassNamed(Object obj, String simpleName) {
		Class<?> c = obj.getClass();
		while(c != null && c != Object.class) {
			if(simpleName.equals(c.getSimpleName())) return true;
			c = c.getSuperclass();
		}
		return false;
	}

	private static void rechargePlayerBatteries(EntityPlayer player) {
		boolean changed = false;
		for(int i = 0; i < player.inventory.mainInventory.length; i++) {
			if(chargeSingleBattery(player.inventory.mainInventory[i])) changed = true;
		}
		for(int i = 0; i < player.inventory.armorInventory.length; i++) {
			if(chargeSingleBattery(player.inventory.armorInventory[i])) changed = true;
		}
		if(changed) {
			player.inventory.markDirty();
		}
	}

	private static boolean chargeSingleBattery(ItemStack st) {
		if(st == null || st.getItem() == null || !(st.getItem() instanceof IBatteryItem)) return false;
		try {
			IBatteryItem bat = (IBatteryItem) st.getItem();
			long max = bat.getMaxCharge(st);
			long cur = bat.getCharge(st);
			if(max <= 0L || cur >= max) return false;
			long add = Math.min(max - cur, Math.max(25_000L, max / 200L));
			bat.chargeBattery(st, add);
			return true;
		} catch(Throwable ignored) {
			return false;
		}
	}

	private static void boostNearbySafeMachines(World world, EntityPlayer player) {
		int px = MathHelper.floor_double(player.posX);
		int py = MathHelper.floor_double(player.posY);
		int pz = MathHelper.floor_double(player.posZ);
		int boosted = 0;
		for(int dx = -2; dx <= 2; dx++) {
			for(int dy = -2; dy <= 2; dy++) {
				for(int dz = -2; dz <= 2; dz++) {
					if(boosted >= 12) return;
					TileEntity te = world.getTileEntity(px + dx, py + dy, pz + dz);
					if(te == null || te.isInvalid() || !te.canUpdate()) continue;
					if(isSafeAcceleratableMachine(te)) {
						try {
							te.updateEntity();
							boosted++;
						} catch(Throwable ignored) {}
					}
				}
			}
		}
	}

	/** 严格白名单 + 危险黑名单：只加速常规加工机、酿造机、种植站与熔炉，绝不加速反应堆/核弹/炮塔/线缆。 */
	private static boolean isSafeAcceleratableMachine(TileEntity te) {
		if(te instanceof TileEntityFurnace || te instanceof TileEntityBrewingStand) return true;
		String name = te.getClass().getSimpleName().toLowerCase(Locale.ROOT);
		// 严格排除高危或无意义实体
		if(name.contains("reactor") || name.contains("rbmk") || name.contains("zirnox")
				|| name.contains("pwr") || name.contains("watz") || name.contains("fusion")
				|| name.contains("icf") || name.contains("dfc") || name.contains("nuke")
				|| name.contains("bomb") || name.contains("mine") || name.contains("turret")
				|| name.contains("cable") || name.contains("pipe") || name.contains("duct")
				|| name.contains("proxy") || name.contains("dummy") || name.contains("port")
				|| name.contains("battery") || name.contains("displaybottle") || name.contains("boiler")
				|| name.contains("turbine")) {
			return false;
		}
		return name.contains("brewer") || name.contains("fermenter") || name.contains("cultivation")
				|| name.contains("assembler") || name.contains("chemplant") || name.contains("chemicalfactory")
				|| name.contains("furnace") || name.contains("shredder") || name.contains("press")
				|| name.contains("centrifuge") || name.contains("refinery") || name.contains("cracker")
				|| name.contains("coker") || name.contains("reformer") || name.contains("electroly")
				|| name.contains("soldering") || name.contains("crucible") || name.contains("foundry")
				|| name.contains("mixer") || name.contains("crystallizer") || name.contains("sawmill")
				|| name.contains("dehydrator") || name.contains("fraction") || name.contains("arcwelder")
				|| name.contains("autocrafter");
	}
}
