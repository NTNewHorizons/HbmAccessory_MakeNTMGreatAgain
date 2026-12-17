package com.makentmgreatagain.forgesword;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.hbm.items.ModItems;
import com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge;
import com.hbm.util.ContaminationUtil;
import com.hbm.util.ContaminationUtil.ContaminationType;
import com.hbm.util.ContaminationUtil.HazardType;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.DamageAffinity;
import com.makentmgreatagain.forgesword.ForgeTraitSystem.AlloySynergy;
import com.makentmgreatagain.forgesword.ForgeTraitSystem.BalanceProfile;
import com.makentmgreatagain.forgesword.ForgeTraitSystem.MaterialTrait;
import com.makentmgreatagain.forgesword.ItemCustomForgeSword.ComputedStats;
import com.makentmgreatagain.forgesword.ItemCustomForgeSword.HeatTreatment;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/**
 * 定制锻刀全链路事件处理器（同时注册到 Forge 总线与 FML 总线）：
 * <ul>
 *   <li><b>电弧炉控温加热</b>（WorldTickEvent 监听 {@link TileEntityMachineArcFurnaceLarge}，对数慢速升温，超温销毁为废料）；</li>
 *   <li><b>1.7.10 无副手铁砧锻打</b>（Shift+右键架上/取下剑胚，HBM 粉碎锤敲击推进进度）；</li>
 *   <li><b>世界流体 / 工作台淬火</b>（按温度、流体剧烈度与韧性/稳定度判定淬裂报废）；</li>
 *   <li><b>战斗伤害与部件机制</b>（破甲、元素/真伤/扣血转化、弯刃顺劈、蛇刃流血、武士刀速斩、护手减伤、低稳反噬）。</li>
 * </ul>
 */
public class ForgeSwordEventHandler {

	/** 对数控温参数：20°C -> 1300°C 约 1.7 分钟，20°C -> 2200°C 约 3.1 分钟 */
	private static final double HEAT_K = 1.15D;
	private static final double HEAT_SCALE = 180.0D;
	private static final double HEAT_MIN_RATE = 0.20D;
	/** 允许流体淬火的最低温度 */
	public static final float MIN_QUENCH_TEMP_C = 300.0F;

	private static final ThreadLocal<Integer> SUPPRESS_REENTRY = new ThreadLocal<Integer>();

	private static final class PlayerCombatState {
		boolean wasBlocking;
		long blockStartTick;
		long parryCounterReadyUntil;
		long lastAttackTick;
		int hardenStacks;
		long hardenExpireTick;
		int lastHitTargetId;
		int moderatedCombo;
		int starHitCount;
		long lastSurgeTick = -200L;
		long lastVampTick = -200L;
		long bladeArtCooldownUntil = 0L;
		long katanaCounterUntil = 0L;
		float katanaCounterDmg = 0.0F;
	}

	private static final Map<UUID, PlayerCombatState> COMBAT_STATES =
			new ConcurrentHashMap<UUID, PlayerCombatState>();

	private static PlayerCombatState getCombatState(EntityPlayer player) {
		UUID id = player.getUniqueID();
		PlayerCombatState pcs = COMBAT_STATES.get(id);
		if(pcs == null) {
			pcs = new PlayerCombatState();
			COMBAT_STATES.put(id, pcs);
		}
		return pcs;
	}

	@SubscribeEvent
	public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		if(event != null && event.player != null) {
			COMBAT_STATES.remove(event.player.getUniqueID());
		}
	}

	/** 群体效果目标校验：遵守服务器 PvP 开关/队伍友伤，并避免误伤己方或友好驯服宠物。 */
	private static boolean canAreaAffect(EntityPlayer attacker, EntityLivingBase candidate) {
		if(candidate == null || candidate == attacker || !candidate.isEntityAlive()) return false;
		if(candidate instanceof EntityPlayer) {
			if(!attacker.canAttackPlayer((EntityPlayer) candidate)) return false;
		}
		if(candidate instanceof EntityTameable) {
			EntityTameable pet = (EntityTameable) candidate;
			if(pet.isTamed()) {
				EntityLivingBase owner = pet.getOwner();
				if(owner == attacker) return false;
				if(owner instanceof EntityPlayer && !attacker.canAttackPlayer((EntityPlayer) owner)) {
					return false;
				}
			}
		}
		return true;
	}

	@SubscribeEvent
	public void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if(event.phase != TickEvent.Phase.END || event.player == null || event.player.worldObj == null) return;
		if(event.player.worldObj.isRemote) return;
		EntityPlayer player = event.player;
		long now = player.worldObj.getTotalWorldTime();
		PlayerCombatState pcs = getCombatState(player);
		boolean blocking = player.isBlocking();
		if(blocking && !pcs.wasBlocking) {
			pcs.blockStartTick = now;
		}
		pcs.wasBlocking = blocking;

		// 武士刀瞬身居合架势若自然结束未受击，返还 40% 剩余冷却
		if(pcs.katanaCounterUntil > 0L && now > pcs.katanaCounterUntil) {
			pcs.katanaCounterUntil = 0L;
			long rem = pcs.bladeArtCooldownUntil - now;
			if(rem > 0L) {
				pcs.bladeArtCooldownUntil = now + (rem * 60L) / 100L;
			}
		}
	}

	/** 5 种剑刃专属潜行+右键轻量战技（短 CD 战斗手势，与普通右键格挡/护手弹反互不冲突）。 */
	public static void tryTriggerBladeArt(EntityPlayer player, World world, ItemStack stack) {
		if(player == null || world == null || world.isRemote || stack == null) return;
		ComputedStats st = ItemCustomForgeSword.computeStats(stack);
		if(st.state == ItemCustomForgeSword.STATE_RAW_BLANK) return;

		long now = world.getTotalWorldTime();
		PlayerCombatState pcs = getCombatState(player);
		if(now < pcs.bladeArtCooldownUntil) {
			float remSec = (pcs.bladeArtCooldownUntil - now) / 20.0F;
			sendNotice(player, EnumChatFormatting.YELLOW, "mnga.forgesword.msg.art_cd",
					String.format(java.util.Locale.ROOT, "%.1f", Float.valueOf(remSec)));
			return;
		}

		Vec3 look = player.getLookVec();
		double hx = look.xCoord;
		double hz = look.zCoord;
		double hLen = Math.max(0.001D, Math.sqrt(hx * hx + hz * hz));
		hx /= hLen;
		hz /= hLen;
		float baseDmg = Math.max(6.0F, st.attackDamage);

		if(!player.capabilities.isCreativeMode) {
			stack.damageItem(2, player);
		}
		player.swingItem();

		enterSuppress();
		try {
			switch(st.blade) {
			case BLADE_VANILLA: {
				// 疾步突刺：向前小突进 + 3.6 格直线穿甲突刺 (3.5s CD)
				pcs.bladeArtCooldownUntil = now + 70L;
				player.addVelocity(hx * 0.92D, player.onGround ? 0.18D : 0.08D, hz * 0.92D);
				player.velocityChanged = true;
				world.playSoundAtEntity(player, "random.bow", 0.9F, 1.35F);
				for(int step = 1; step <= 3; step++) {
					double px = player.posX + hx * (step * 1.1D);
					double py = player.posY + 1.0D;
					double pz = player.posZ + hz * (step * 1.1D);
					spawnParticles(world, "crit", px, py, pz, 6, 0.25D, 0.25D);
					AxisAlignedBB box = AxisAlignedBB.getBoundingBox(px - 0.9D, py - 1.0D, pz - 0.9D, px + 0.9D, py + 1.1D, pz + 0.9D);
					@SuppressWarnings("unchecked")
					List<EntityLivingBase> hits = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
					for(int i = 0; i < hits.size(); i++) {
						EntityLivingBase e = hits.get(i);
						if(!canAreaAffect(player, e)) continue;
						dealArtDamage(player, e, baseDmg * 1.15F, 0.50F, false);
						e.addVelocity(hx * 0.45D, 0.16D, hz * 0.45D);
						e.velocityChanged = true;
					}
				}
				break;
			}
			case BLADE_LONG_WC: {
				// 重劈破甲：前方 4.5 格高破甲重斩 + 虚弱与易伤 (4.5s CD)
				pcs.bladeArtCooldownUntil = now + 90L;
				world.playSoundAtEntity(player, "mob.irongolem.throw", 0.95F, 0.78F);
				double cx = player.posX + hx * 2.4D;
				double cy = player.posY + 1.0D;
				double cz = player.posZ + hz * 2.4D;
				spawnParticles(world, "largesmoke", cx, cy, cz, 12, 0.9D, 0.3D);
				spawnParticles(world, "crit", cx, cy, cz, 14, 0.8D, 0.4D);
				AxisAlignedBB box = AxisAlignedBB.getBoundingBox(cx - 2.3D, cy - 1.2D, cz - 2.3D, cx + 2.3D, cy + 1.6D, cz + 2.3D);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> hits = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
				for(int i = 0; i < hits.size(); i++) {
					EntityLivingBase e = hits.get(i);
					if(!canAreaAffect(player, e)) continue;
					double dx = e.posX - player.posX;
					double dz = e.posZ - player.posZ;
					double dist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
					if((dx * hx + dz * hz) / dist < 0.25D) continue;
					dealArtDamage(player, e, baseDmg * 1.45F, 0.65F, false);
					e.addPotionEffect(new PotionEffect(Potion.weakness.id, 80, 1));
					e.getEntityData().setLong("mnga_long_vuln_until", now + 100L);
				}
				break;
			}
			case BLADE_CURVED: {
				// 旋风横扫：360° 3.8 格环身顺劈 + 按命中人数叠加迅捷 (4.0s CD)
				pcs.bladeArtCooldownUntil = now + 80L;
				world.playSoundAtEntity(player, "mob.enderdragon.wings", 0.75F, 1.55F);
				for(int k = 0; k < 12; k++) {
					double ang = k * (Math.PI * 2.0D / 12.0D);
					spawnParticles(world, "magicCrit",
							player.posX + Math.cos(ang) * 2.8D, player.posY + 1.0D, player.posZ + Math.sin(ang) * 2.8D,
							2, 0.15D, 0.15D);
				}
				AxisAlignedBB box = player.boundingBox.expand(3.8D, 1.4D, 3.8D);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> hits = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
				int count = 0;
				for(int i = 0; i < hits.size(); i++) {
					EntityLivingBase e = hits.get(i);
					if(!canAreaAffect(player, e)) continue;
					dealArtDamage(player, e, baseDmg * 1.05F, 0.35F, false);
					double dx = e.posX - player.posX;
					double dz = e.posZ - player.posZ;
					double len = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
					e.addVelocity((dx / len) * 0.55D, 0.18D, (dz / len) * 0.55D);
					e.velocityChanged = true;
					count++;
				}
				if(count > 0) {
					int dur = Math.min(80, 30 * count);
					player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, dur, count >= 3 ? 1 : 0));
				}
				break;
			}
			case BLADE_KRIS: {
				// 蛇牙撕裂：前方 3.8 格血色连斩，直接叠 +2 层撕裂（满 3 层立爆绝对真伤）+ 凋零 II (4.0s CD)
				pcs.bladeArtCooldownUntil = now + 80L;
				world.playSoundAtEntity(player, "random.fizz", 0.85F, 1.45F);
				double cx = player.posX + hx * 2.0D;
				double cy = player.posY + 1.0D;
				double cz = player.posZ + hz * 2.0D;
				spawnParticles(world, "reddust", cx, cy, cz, 18, 0.9D, 0.45D);
				AxisAlignedBB box = AxisAlignedBB.getBoundingBox(cx - 2.0D, cy - 1.1D, cz - 2.0D, cx + 2.0D, cy + 1.4D, cz + 2.0D);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> hits = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
				for(int i = 0; i < hits.size(); i++) {
					EntityLivingBase e = hits.get(i);
					if(!canAreaAffect(player, e)) continue;
					dealArtDamage(player, e, baseDmg * 0.85F, 0.45F, false);
					e.addPotionEffect(new PotionEffect(Potion.wither.id, 60, 1));
					NBTTagCompound tnbt = e.getEntityData();
					int tear = tnbt.getInteger("mnga_kris_tear") + 2;
					if(tear >= 3) {
						tnbt.setInteger("mnga_kris_tear", 0);
						dealArtDamage(player, e, Math.max(3.0F, baseDmg * 0.60F), 1.0F, true);
						spawnParticles(world, "reddust", e.posX, e.posY + 1.0D, e.posZ, 14, 0.35D, 0.35D);
						world.playSoundAtEntity(e, "random.break", 0.8F, 1.35F);
					} else {
						tnbt.setInteger("mnga_kris_tear", tear);
					}
				}
				break;
			}
			case BLADE_KATANA:
			default: {
				// 瞬身居合：进入 1.2 秒 (24t) 居合反击架势（受近战减伤 80% 并立刻 1.8x 穿甲反斩；未受击返还 40% CD）
				pcs.bladeArtCooldownUntil = now + 90L;
				pcs.katanaCounterUntil = now + 24L;
				pcs.katanaCounterDmg = baseDmg;
				player.addVelocity(-hx * 0.42D, player.onGround ? 0.12D : 0.04D, -hz * 0.42D);
				player.velocityChanged = true;
				world.playSoundAtEntity(player, "random.anvil_land", 0.55F, 1.85F);
				spawnParticles(world, "magicCrit", player.posX, player.posY + 1.0D, player.posZ, 12, 0.35D, 0.35D);
				break;
			}
			}
		} finally {
			exitSuppress();
		}
	}

	private static void dealArtDamage(EntityPlayer attacker, EntityLivingBase target,
			float totalDmg, float bypassRatio, boolean absolute) {
		if(target == null || !target.isEntityAlive()) return;
		if(absolute) {
			target.hurtResistantTime = 0;
			target.attackEntityFrom(
					DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor().setDamageIsAbsolute(),
					totalDmg);
			return;
		}
		float pierce = totalDmg * Math.max(0.0F, Math.min(1.0F, bypassRatio));
		float phys = Math.max(0.0F, totalDmg - pierce);
		if(phys > 0.25F) {
			target.hurtResistantTime = 0;
			target.attackEntityFrom(DamageSource.causePlayerDamage(attacker), phys);
		}
		if(pierce > 0.25F && target.isEntityAlive()) {
			target.hurtResistantTime = 0;
			target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor(), pierce);
		}
	}

	private static void enterSuppress() {
		Integer cur = SUPPRESS_REENTRY.get();
		SUPPRESS_REENTRY.set(Integer.valueOf(cur == null ? 1 : cur.intValue() + 1));
	}

	private static void exitSuppress() {
		Integer cur = SUPPRESS_REENTRY.get();
		if(cur == null || cur.intValue() <= 1) SUPPRESS_REENTRY.remove();
		else SUPPRESS_REENTRY.set(Integer.valueOf(cur.intValue() - 1));
	}

	private static boolean isSuppressed() {
		Integer cur = SUPPRESS_REENTRY.get();
		return cur != null && cur.intValue() > 0;
	}

	// =========================================================================
	// 1. 电弧炉慢速对数控温加热与超温报废 (FML Bus: WorldTickEvent)
	// =========================================================================

	@SubscribeEvent
	public void onWorldTick(TickEvent.WorldTickEvent event) {
		if(event.phase != TickEvent.Phase.END) return;
		World world = event.world;
		if(world == null || world.isRemote) return;

		@SuppressWarnings("rawtypes")
		List teList = world.loadedTileEntityList;
		if(teList == null || teList.isEmpty()) return;

		for(int idx = 0; idx < teList.size(); idx++) {
			Object obj = teList.get(idx);
			if(!(obj instanceof TileEntityMachineArcFurnaceLarge)) continue;
			tickArcFurnace((TileEntityMachineArcFurnaceLarge) obj, world);
		}
	}

	private static void tickArcFurnace(TileEntityMachineArcFurnaceLarge te, World world) {
		if(te.slots == null || te.slots.length < 30) return;

		// A. 队列槽 slots[25..29] 自动送入熔炼格 slots[5..24]（仅在炉盖打开 lid > 0.0F 时上料）
		if(te.lid > 0.0F) {
			boolean moved = false;
			for(int q = 25; q < 30; q++) {
				ItemStack qs = te.slots[q];
				if(!ItemCustomForgeSword.isHeatable(qs)) continue;
				for(int s = 5; s < 25; s++) {
					if(te.slots[s] == null) {
						te.slots[s] = qs;
						te.slots[q] = null;
						moved = true;
						break;
					}
				}
			}
			if(moved) te.markDirty();
		}

		// 检查熔炼槽 slots[5..24] 中是否有待加热剑胚以及是否有常规电弧炉配方物品
		boolean hasHeatableSword = false;
		boolean hasNormalRecipe = false;
		for(int i = 5; i < 25; i++) {
			ItemStack st = te.slots[i];
			if(st == null) continue;
			if(ItemCustomForgeSword.isHeatable(st)) {
				hasHeatableSword = true;
			} else if(com.hbm.inventory.recipes.ArcFurnaceRecipes.getOutput(st, te.liquidMode) != null) {
				hasNormalRecipe = true;
			}
		}
		if(!hasHeatableSword) return;
		if(!te.isProgressing) return;

		// B. 纯加热剑胚且无常规配方时，防止每周期 progress 满后自动开盖停机，保持炉盖闭合与电弧声连贯
		boolean immediateDirty = false;
		boolean heatedAny = false;
		if(!hasNormalRecipe && te.progress > 0.5F) {
			te.progress = 0.0F;
			immediateDirty = true;
		}

		// C. 按对数减速 + 保底速率缓慢升温，受电弧炉 1~3 级红色速度升级加成（与本体一致：1x / 3x / 5x / 7x）；超温即销毁为废料
		//    每 5 tick 结算一次温度写入（×5 步长），减少玩家打开电弧炉 GUI 时的 S2FPacketSetSlot 槽位发包量 80%
		if((world.getTotalWorldTime() % 5L) == 0L) {
			int speedLvl = Math.max(0, Math.min(3, te.upgrade));
			double speedMult = 1.0D + speedLvl * 2.0D;
			for(int i = 5; i < 25; i++) {
				ItemStack st = te.slots[i];
				if(!ItemCustomForgeSword.isHeatable(st)) continue;

				float tempC = ItemCustomForgeSword.getCurrentTempC(st, world);
				float maxTempC = ItemCustomForgeSword.getMaxTempC(st);
				double deltaT = Math.max(HEAT_MIN_RATE,
						HEAT_K / Math.log(Math.E + Math.max(0.0D, tempC - 20.0D) / HEAT_SCALE)) * speedMult * 5.0D;
				float nextTemp = (float) (tempC + deltaT);

				if(nextTemp > maxTempC) {
					// 超温熔毁报废 -> HBM 废料
					te.slots[i] = new ItemStack(ModItems.scrap, 1);
					world.playSoundEffect(te.xCoord + 0.5D, te.yCoord + 1.5D, te.zCoord + 0.5D, "random.fizz", 1.1F, 0.7F);
					immediateDirty = true;
				} else {
					ItemCustomForgeSword.setCurrentTempC(st, nextTemp, world);
					heatedAny = true;
				}
			}
		}
		// 常规升温每 20 tick 标脏一次以减少比较器邻接更新，熔毁/状态变更则立即标脏
		if(immediateDirty || (heatedAny && (world.getTotalWorldTime() % 20L) == 0L)) {
			te.markDirty();
		}
	}

	/** 工作台容器淬火 / 二次热处理落地掷骰（同时兼容左键拾取与 Shift-Click 快捷合成，防绕过淬裂与客户端脱节）。 */
	@SubscribeEvent
	public void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
		if(event == null || event.player == null || event.player.worldObj == null || event.player.worldObj.isRemote) return;
		ItemStack crafted = event.crafting;
		if(crafted == null || !(crafted.getItem() instanceof ItemCustomForgeSword)) return;
		if(!crafted.hasTagCompound()) return;

		EntityPlayer player = event.player;
		World world = player.worldObj;

		if(crafted.getTagCompound().hasKey("PendingHeatTreat")) {
			String htId = crafted.getTagCompound().getString("PendingHeatTreat");
			crafted.getTagCompound().removeTag("PendingHeatTreat");
			// Shift-Click 会先将副本放入背包再触发 ItemCraftedEvent，须一并清除背包中残留的 PendingHeatTreat
			for(int i = 0; i < player.inventory.mainInventory.length; i++) {
				ItemStack invSt = player.inventory.mainInventory[i];
				if(invSt != null && invSt.getItem() instanceof ItemCustomForgeSword
						&& invSt.hasTagCompound() && invSt.getTagCompound().hasKey("PendingHeatTreat")) {
					invSt.getTagCompound().removeTag("PendingHeatTreat");
				}
			}
			HeatTreatment ht = HeatTreatment.byId(htId);
			returnEmptyContainerFromMatrix(event);
			world.playSoundAtEntity(player, "random.fizz", 0.9F, 1.15F);
			sendNotice(player, EnumChatFormatting.AQUA, "mnga.forgesword.msg.heattreat_success",
					new ChatComponentTranslation(ht.getNameKey()));
			syncPlayerContainers(player);
			return;
		}

		if(!crafted.getTagCompound().hasKey("PendingQuench")) return;

		String qId = crafted.getTagCompound().getString("PendingQuench");
		float savedTemp = crafted.getTagCompound().getFloat("PendingQuenchTemp");
		long savedTick = crafted.getTagCompound().getLong("PendingQuenchTick");
		crafted.getTagCompound().removeTag("PendingQuench");
		crafted.getTagCompound().removeTag("PendingQuenchTemp");
		crafted.getTagCompound().removeTag("PendingQuenchTick");

		QuenchFluidType quench = QuenchFluidType.byId(qId);
		if(quench == QuenchFluidType.NONE) {
			cleanPendingQuenchInInventory(player, false);
			syncPlayerContainers(player);
			return;
		}

		float entryTemp = ItemCustomForgeSword.computeCooledTempC(savedTemp, savedTick, world);
		float crackChance = ItemCustomForgeSword.computeEffectiveCrackChance(crafted, quench, entryTemp);
		returnEmptyContainerFromMatrix(event);
		world.playSoundAtEntity(player, "random.fizz", 1.1F, 0.9F);

		boolean cracked = world.rand.nextFloat() < crackChance;
		if(cracked) {
			// 淬裂报废：同时替换 event.crafting（普通拾取）以及 Shift-Click 已拷入背包的对应副本
			crafted.func_150996_a(ModItems.scrap);
			crafted.setItemDamage(0);
			crafted.setTagCompound(null);
			cleanPendingQuenchInInventory(player, true);
			world.playSoundAtEntity(player, "random.break", 1.0F, 0.75F);
			sendNotice(player, EnumChatFormatting.RED, "mnga.forgesword.msg.quench_cracked");
		} else {
			cleanPendingQuenchInInventory(player, false);
			sendNotice(player, EnumChatFormatting.AQUA, "mnga.forgesword.msg.quench_success",
					new ChatComponentTranslation(quench.getNameKey()));
		}
		syncPlayerContainers(player);
	}

	private static void cleanPendingQuenchInInventory(EntityPlayer player, boolean turnToScrap) {
		for(int i = 0; i < player.inventory.mainInventory.length; i++) {
			ItemStack invSt = player.inventory.mainInventory[i];
			if(invSt != null && invSt.getItem() instanceof ItemCustomForgeSword
					&& invSt.hasTagCompound() && invSt.getTagCompound().hasKey("PendingQuench")) {
				if(turnToScrap) {
					player.inventory.mainInventory[i] = new ItemStack(ModItems.scrap, 1);
				} else {
					invSt.getTagCompound().removeTag("PendingQuench");
					invSt.getTagCompound().removeTag("PendingQuenchTemp");
					invSt.getTagCompound().removeTag("PendingQuenchTick");
				}
			}
		}
	}

	private static void syncPlayerContainers(EntityPlayer player) {
		if(player == null) return;
		if(player.openContainer != null) {
			player.openContainer.detectAndSendChanges();
		}
		if(player.inventoryContainer != null) {
			player.inventoryContainer.detectAndSendChanges();
		}
	}

	private static void returnEmptyContainerFromMatrix(PlayerEvent.ItemCraftedEvent event) {
		if(event.craftMatrix == null) return;
		for(int i = 0; i < event.craftMatrix.getSizeInventory(); i++) {
			ItemStack ing = event.craftMatrix.getStackInSlot(i);
			if(ing == null || ing.getItem() instanceof ItemCustomForgeSword) continue;
			if(QuenchFluidType.fromFluidContainer(ing) != null && !ing.getItem().hasContainerItem(ing)) {
				ItemStack empty = QuenchFluidType.getEmptyContainerAfterQuench(ing);
				if(empty != null) {
					if(!event.player.inventory.addItemStackToInventory(empty)) {
						event.player.dropPlayerItemWithRandomChoice(empty, false);
					}
				}
				break;
			}
		}
	}

	public static void sendNotice(EntityPlayer player, EnumChatFormatting color, String key, Object... args) {
		if(player == null) return;
		ChatComponentTranslation msg = new ChatComponentTranslation(key, args);
		msg.getChatStyle().setColor(color);
		player.addChatMessage(msg);
	}

	// =========================================================================
	// 3. 定制剑战斗机制结算 (Forge Bus: LivingHurtEvent)
	// =========================================================================

	@SubscribeEvent
	public void onLivingDeath(LivingDeathEvent event) {
		if(event == null || event.entityLiving == null || event.entityLiving.worldObj.isRemote) return;
		if(event.source == null || !(event.source.getEntity() instanceof EntityPlayer)) return;
		EntityPlayer killer = (EntityPlayer) event.source.getEntity();
		ItemStack held = killer.getHeldItem();
		if(held == null || !(held.getItem() instanceof ItemCustomForgeSword)) return;
		ComputedStats st = ItemCustomForgeSword.computeStats(held);
		if(st.state == ItemCustomForgeSword.STATE_RAW_BLANK) return;

		if(st.traits.contains(MaterialTrait.AUSTRALIUM_SURGE)) {
			long now = killer.worldObj.getTotalWorldTime();
			PlayerCombatState pcs = getCombatState(killer);
			if(now - pcs.lastSurgeTick >= 80L) {
				pcs.lastSurgeTick = now;
				killer.heal(2.0F);
				killer.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 100, 0));
				killer.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 100, 0));
				spawnParticles(killer.worldObj, "magicCrit", killer.posX, killer.posY + 1.0D, killer.posZ, 10, 0.4D, 0.4D);
				killer.worldObj.playSoundAtEntity(killer, "random.orb", 0.6F, 1.35F);
			}
		}
	}

	@SubscribeEvent
	public void onLivingHurt(LivingHurtEvent event) {
		if(event == null || event.entityLiving == null || event.entityLiving.worldObj.isRemote) return;
		if(isSuppressed()) return;
		if(event.source == null || event.ammount <= 0.0F) return;

		// A. 持剑防守：摔落减免、护手机制（直护手/精准弹反/S弯反震/翼形防弹）、屏蔽协同、冷作硬化、辐射反伤
		if(event.entityLiving instanceof EntityPlayer) {
			EntityPlayer def = (EntityPlayer) event.entityLiving;
			ItemStack held = def.getHeldItem();
			if(held != null && held.getItem() instanceof ItemCustomForgeSword) {
				ComputedStats dst = ItemCustomForgeSword.computeStats(held);
				if(dst.state != ItemCustomForgeSword.STATE_RAW_BLANK) {
					if(event.source == DamageSource.fall && dst.traits.contains(MaterialTrait.CRASHPROOF_SLAM)) {
						event.ammount *= 0.25F;
					}
					if(!event.source.isDamageAbsolute() && event.source != DamageSource.outOfWorld) {
						long now = def.worldObj.getTotalWorldTime();
						PlayerCombatState dpcs = getCombatState(def);

						// 武士刀瞬身居合反击架势触发（减伤 80% + 立即 1.8x 穿甲反斩攻击者）
						if(dpcs.katanaCounterUntil >= now && !event.source.isProjectile()
								&& event.source.getEntity() instanceof EntityLivingBase) {
							dpcs.katanaCounterUntil = 0L;
							event.ammount *= 0.20F;
							EntityLivingBase attackerMob = (EntityLivingBase) event.source.getEntity();
							enterSuppress();
							try {
								float counterDmg = Math.max(8.0F, dpcs.katanaCounterDmg * 1.80F);
								dealArtDamage(def, attackerMob, counterDmg, 0.65F, false);
								spawnParticles(def.worldObj, "crit", attackerMob.posX, attackerMob.posY + 1.0D, attackerMob.posZ, 18, 0.45D, 0.45D);
								spawnParticles(def.worldObj, "magicCrit", def.posX, def.posY + 1.0D, def.posZ, 12, 0.35D, 0.35D);
								def.worldObj.playSoundAtEntity(def, "random.anvil_land", 1.0F, 1.65F);
								def.worldObj.playSoundAtEntity(def, "random.bow", 0.9F, 1.55F);
							} finally {
								exitSuppress();
							}
						}

						float dr = 0.0F;
						if(dst.guard == SwordPartType.GUARD_WING_UP && event.source.isProjectile()) {
							dr = def.isBlocking() ? 0.60F : 0.25F;
						} else if(dst.guard == SwordPartType.GUARD_UP) {
							long parryWin = (dst.balance == BalanceProfile.BACK_HEAVY) ? 12L : 8L;
							if(def.isBlocking() && (now - dpcs.blockStartTick) <= parryWin) {
								dr = 0.75F;
								dpcs.parryCounterReadyUntil = now + 100L;
								def.worldObj.playSoundAtEntity(def, "random.anvil_land", 0.9F, 1.65F);
								spawnParticles(def.worldObj, "crit", def.posX, def.posY + 1.1D, def.posZ, 12, 0.35D, 0.35D);
							} else {
								dr = def.isBlocking() ? 0.14F : 0.07F;
							}
						} else if(dst.guard == SwordPartType.GUARD_STRAIGHT) {
							dr = def.isBlocking() ? 0.28F : 0.10F;
						} else if(dst.guard == SwordPartType.GUARD_S_CURVE) {
							dr = def.isBlocking() ? 0.24F : 0.12F;
							if(def.isBlocking()) {
								AxisAlignedBB kbBox = def.boundingBox.expand(3.0D, 1.5D, 3.0D);
								@SuppressWarnings("unchecked")
								List<EntityLivingBase> near = def.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, kbBox);
								for(int i = 0; i < near.size(); i++) {
									EntityLivingBase e = near.get(i);
									if(!canAreaAffect(def, e)) continue;
									double dx = e.posX - def.posX;
									double dz = e.posZ - def.posZ;
									double len = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
									e.addVelocity((dx / len) * 0.55D, 0.18D, (dz / len) * 0.55D);
									e.velocityChanged = true;
									e.addPotionEffect(new PotionEffect(Potion.weakness.id, 40, 0));
								}
							}
						} else if(dst.guardDefenseDR > 0.0F) {
							dr = def.isBlocking() ? Math.min(0.45F, dst.guardDefenseDR * 2.0F) : dst.guardDefenseDR;
						}
						if(dst.synergies.contains(AlloySynergy.SHIELDED_STABILITY)) {
							dr = Math.min(0.85F, dr + 0.10F);
						}
						if(dst.traits.contains(MaterialTrait.OSMIRIDIUM_HARDEN) && dpcs.hardenStacks > 0 && now <= dpcs.hardenExpireTick) {
							dr = Math.min(0.85F, dr + 0.04F * dpcs.hardenStacks);
						}
						if(dr > 0.0F) {
							event.ammount *= (1.0F - dr);
						}

						if(dst.traits.contains(MaterialTrait.RAD_REFLECT_SHIELD)
								&& !event.source.isProjectile()
								&& event.source.getEntity() instanceof EntityLivingBase) {
							EntityLivingBase srcMob = (EntityLivingBase) event.source.getEntity();
							enterSuppress();
							try {
								srcMob.attackEntityFrom(DamageSource.causeThornsDamage(def), Math.max(0.5F, event.ammount * 0.20F));
								ContaminationUtil.contaminate(srcMob, HazardType.RADIATION, ContaminationType.CREATIVE, 8.0F);
								spawnParticles(def.worldObj, "reddust", srcMob.posX, srcMob.posY + 1.0D, srcMob.posZ, 8, 0.3D, 0.3D);
							} finally {
								exitSuppress();
							}
						}
					}
				}
			}
		}

		// B. 玩家持定制剑进攻
		Entity attackerEnt = event.source.getEntity();
		if(!(attackerEnt instanceof EntityPlayer)) return;
		if(event.source.isProjectile()) return;
		EntityPlayer attacker = (EntityPlayer) attackerEnt;
		ItemStack held = attacker.getHeldItem();
		if(held == null || !(held.getItem() instanceof ItemCustomForgeSword)) return;

		ComputedStats st = ItemCustomForgeSword.computeStats(held);
		if(st.state == ItemCustomForgeSword.STATE_RAW_BLANK) {
			event.ammount = Math.min(event.ammount, 2.0F);
			return;
		}

		EntityLivingBase target = event.entityLiving;
		World world = target.worldObj;
		long now = world.getTotalWorldTime();
		PlayerCombatState pcs = getCombatState(attacker);
		float dmg = event.ammount;

		// 1) 居合斩（武士刀停手 >= 70 tick，后重 60 tick）与精准弹反反击（×1.65）
		if(st.blade == SwordPartType.BLADE_KATANA) {
			long iaiDelay = (st.balance == BalanceProfile.BACK_HEAVY) ? 60L : 70L;
			if(pcs.lastAttackTick > 0L && (now - pcs.lastAttackTick) >= iaiDelay) {
				dmg *= 1.35F;
				spawnParticles(world, "crit", target.posX, target.posY + target.height * 0.6D, target.posZ, 12, 0.35D, 0.35D);
				world.playSoundAtEntity(attacker, "random.bow", 0.9F, 1.45F);
			}
		}
		if(now <= pcs.parryCounterReadyUntil) {
			pcs.parryCounterReadyUntil = 0L;
			dmg *= 1.65F;
			spawnParticles(world, "crit", target.posX, target.posY + target.height * 0.6D, target.posZ, 16, 0.45D, 0.45D);
			world.playSoundAtEntity(attacker, "random.anvil_land", 0.85F, 1.45F);
		}

		// 2) 跳劈暴击（无护手/深冷处理/前重重心/弯尾/武士刀）
		boolean isFallingCrit = !attacker.onGround && attacker.fallDistance > 0.0F;
		if(isFallingCrit) {
			float critMult = 1.0F + st.critDamageBonus;
			if(st.balance == BalanceProfile.FRONT_HEAVY) critMult += 0.12F;
			if(st.pommel == SwordPartType.POMMEL_CURVED_TAIL || st.blade == SwordPartType.BLADE_KATANA) critMult += 0.12F;
			dmg *= critMult;
		}

		// 3) 叠层增益与目标易伤乘区
		if(st.traits.contains(MaterialTrait.OSMIRIDIUM_HARDEN)) {
			pcs.hardenStacks = Math.min(5, pcs.hardenStacks + 1);
			pcs.hardenExpireTick = now + 120L;
			dmg *= (1.0F + 0.04F * pcs.hardenStacks);
		}
		boolean triggerCriticalPulse = false;
		if(st.synergies.contains(AlloySynergy.MODERATED_CORE)) {
			if(pcs.lastHitTargetId == target.getEntityId()) {
				pcs.moderatedCombo = Math.min(5, pcs.moderatedCombo + 1);
			} else {
				pcs.lastHitTargetId = target.getEntityId();
				pcs.moderatedCombo = 1;
			}
			dmg *= (1.0F + 0.08F * Math.max(0, pcs.moderatedCombo - 1));
			if(pcs.moderatedCombo >= 5) {
				pcs.moderatedCombo = 0;
				triggerCriticalPulse = true;
			}
		}
		if(st.synergies.contains(AlloySynergy.HYPER_DENSE_EDGE) && target.getMaxHealth() >= 60.0F) {
			dmg *= 1.20F;
		}

		NBTTagCompound targetNbt = target.getEntityData();
		float vulnBonus = 0.0F;
		long acidUntil = targetNbt.getLong("mnga_acid_until");
		long qAcidUntil = targetNbt.getLong("mnga_qacid_until");
		long longVulnUntil = targetNbt.getLong("mnga_long_vuln_until");
		if(acidUntil > now && (acidUntil - now) <= 200L) vulnBonus += 0.18F;
		if(qAcidUntil > now && (qAcidUntil - now) <= 200L) vulnBonus += 0.15F;
		if(longVulnUntil > now && (longVulnUntil - now) <= 200L) vulnBonus += 0.10F;
		if(vulnBonus > 0.0F) {
			dmg *= (1.0F + vulnBonus);
		}

		// 4) 攻速影响：记录本次命中应缩减的无敌帧（在 finally 仅修改本次 hurtResistantTime，绝不永久篡改 maxHurtResistantTime）
		int shavedIFrame = -1;
		if(st.attackSpeedBonus > 0.05F) {
			int shave = Math.min(7, Math.round(st.attackSpeedBonus * 12.0F));
			shavedIFrame = Math.max(11, 20 - shave);
		}

		// 5) 破坏危害安全转化（绝对真伤）+ 破甲穿刺转化
		float convTrueDmg = (st.convertedTrueDmgRatio > 0.01F)
				? (dmg * Math.min(0.35F, st.convertedTrueDmgRatio)) : 0.0F;
		float remAfterTrue = Math.max(0.0F, dmg - convTrueDmg);
		float pierceDmg = remAfterTrue * Math.min(0.82F, st.armorPierce * 0.72F);
		event.ammount = Math.max(1.0F, remAfterTrue - pierceDmg);

		enterSuppress();
		try {
			if(pierceDmg > 0.4F) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor(), pierceDmg);
			}
			if(convTrueDmg > 0.4F) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(
						DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor().setDamageIsAbsolute(),
						convTrueDmg);
			}

			// 6) 元素属性、继承危害与细分淬火效果
			applyAffinityEffect(attacker, target, st, dmg, pcs);
			applyInheritedHazardHit(target, st);

			if(st.state == ItemCustomForgeSword.STATE_QUENCHED) {
				if(st.quench == QuenchFluidType.CRYO) {
					target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 2));
					spawnParticles(world, "snowshovel", target.posX, target.posY + 1.0D, target.posZ, 8, 0.3D, 0.3D);
				} else if(st.quench == QuenchFluidType.LIQUID_METAL) {
					target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 1));
					target.addPotionEffect(new PotionEffect(Potion.poison.id, 60, 0));
					spawnParticles(world, "slime", target.posX, target.posY + 1.0D, target.posZ, 8, 0.3D, 0.3D);
				} else if(st.quench == QuenchFluidType.ACID) {
					targetNbt.setLong("mnga_qacid_until", now + 80L);
					spawnParticles(world, "slime", target.posX, target.posY + 1.0D, target.posZ, 8, 0.3D, 0.3D);
				}
			}

			// 7) 剑刃专属机制
			if(st.blade == SwordPartType.BLADE_VANILLA && world.rand.nextFloat() < 0.18F) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.causePlayerDamage(attacker), dmg * 0.25F);
				spawnParticles(world, "crit", target.posX, target.posY + 1.0D, target.posZ, 8, 0.25D, 0.25D);
			}

			if(st.blade == SwordPartType.BLADE_LONG_WC) {
				targetNbt.setLong("mnga_long_vuln_until", now + 60L);
				Vec3 look = attacker.getLookVec();
				double dx = target.posX - attacker.posX;
				double dz = target.posZ - attacker.posZ;
				double len = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
				target.addVelocity((dx / len) * 0.45D, 0.12D, (dz / len) * 0.45D);
				target.velocityChanged = true;
				// +1.35 格射线延展补打
				AxisAlignedBB extBox = target.boundingBox.offset(look.xCoord * 1.35D, look.yCoord * 1.35D, look.zCoord * 1.35D).expand(0.6D, 0.6D, 0.6D);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> ext = world.getEntitiesWithinAABB(EntityLivingBase.class, extBox);
				for(int i = 0; i < ext.size(); i++) {
					EntityLivingBase e = ext.get(i);
					if(e == target || !canAreaAffect(attacker, e)) continue;
					e.attackEntityFrom(DamageSource.causePlayerDamage(attacker), dmg * 0.40F);
					e.getEntityData().setLong("mnga_long_vuln_until", now + 60L);
					break;
				}
			}

			if(st.blade == SwordPartType.BLADE_CURVED || st.grip == SwordPartType.GRIP_LONG) {
				double radius = (st.blade == SwordPartType.BLADE_CURVED && st.grip == SwordPartType.GRIP_LONG) ? 3.4D : 2.5D;
				float cleaveDmg = dmg * (st.blade == SwordPartType.BLADE_CURVED ? 0.55F : 0.35F);
				AxisAlignedBB box = target.boundingBox.expand(radius, 1.2D, radius);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> near = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
				int hitCount = 1;
				for(int i = 0; i < near.size(); i++) {
					EntityLivingBase e = near.get(i);
					if(e == target || !canAreaAffect(attacker, e)) continue;
					e.attackEntityFrom(DamageSource.causePlayerDamage(attacker), cleaveDmg);
					hitCount++;
				}
				if(st.blade == SwordPartType.BLADE_CURVED && hitCount >= 2) {
					attacker.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 40, 0));
				}
			}

			if(st.blade == SwordPartType.BLADE_KRIS) {
				target.addPotionEffect(new PotionEffect(Potion.wither.id, 40, 0));
				int tear = targetNbt.getInteger("mnga_kris_tear") + 1;
				if(tear >= 3) {
					targetNbt.setInteger("mnga_kris_tear", 0);
					target.hurtResistantTime = 0;
					target.attackEntityFrom(
							DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor().setDamageIsAbsolute(),
							Math.max(2.0F, dmg * 0.45F));
					spawnParticles(world, "reddust", target.posX, target.posY + 1.0D, target.posZ, 12, 0.35D, 0.35D);
					world.playSoundAtEntity(target, "random.break", 0.7F, 1.35F);
				} else {
					targetNbt.setInteger("mnga_kris_tear", tear);
				}
			}

			// 8) 13 条材料专属词条命中结算
			if(st.traits.contains(MaterialTrait.TUNGSTEN_HEAVY) && target.getTotalArmorValue() >= 8) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor(), dmg * 0.22F);
				spawnParticles(world, "largesmoke", target.posX, target.posY + 0.8D, target.posZ, 8, 0.3D, 0.3D);
			}

			if(st.traits.contains(MaterialTrait.NEUTRON_EXECUTE)
					&& target.isEntityAlive()
					&& target.getHealth() < target.getMaxHealth() * 0.25F) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(
						DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor().setDamageIsAbsolute(),
						Math.max(2.0F, dmg * 0.35F));
				spawnParticles(world, "magicCrit", target.posX, target.posY + 1.0D, target.posZ, 12, 0.35D, 0.35D);
			}

			if(st.traits.contains(MaterialTrait.ACID_CORRODE)) {
				targetNbt.setLong("mnga_acid_until", now + 100L);
				spawnParticles(world, "slime", target.posX, target.posY + 1.0D, target.posZ, 6, 0.25D, 0.25D);
			}

			if(st.traits.contains(MaterialTrait.PHOSPHOR_EMBER)) {
				AxisAlignedBB fBox = target.boundingBox.expand(2.5D, 1.5D, 2.5D);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> fNear = world.getEntitiesWithinAABB(EntityLivingBase.class, fBox);
				for(int i = 0; i < fNear.size(); i++) {
					EntityLivingBase e = fNear.get(i);
					if(!canAreaAffect(attacker, e)) continue;
					e.setFire(4);
					e.attackEntityFrom(DamageSource.inFire, dmg * 0.12F);
				}
				spawnParticles(world, "flame", target.posX, target.posY + 0.8D, target.posZ, 10, 0.45D, 0.3D);
			}

			if(st.traits.contains(MaterialTrait.CRASHPROOF_SLAM) && attacker.fallDistance >= 2.5F) {
				AxisAlignedBB sBox = target.boundingBox.expand(3.5D, 1.5D, 3.5D);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> sNear = world.getEntitiesWithinAABB(EntityLivingBase.class, sBox);
				for(int i = 0; i < sNear.size(); i++) {
					EntityLivingBase e = sNear.get(i);
					if(e == target || !canAreaAffect(attacker, e)) continue;
					e.attackEntityFrom(DamageSource.causePlayerDamage(attacker), dmg * 0.45F);
				}
				spawnParticles(world, "largesmoke", target.posX, target.posY + 0.3D, target.posZ, 16, 0.8D, 0.2D);
				world.playSoundAtEntity(target, "random.explode", 0.7F, 1.35F);
			}

			if(st.traits.contains(MaterialTrait.MAGNETIC_PULL)) {
				AxisAlignedBB mBox = target.boundingBox.expand(4.5D, 2.0D, 4.5D);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> mobs = world.getEntitiesWithinAABB(EntityLivingBase.class, mBox);
				for(int i = 0; i < mobs.size(); i++) {
					EntityLivingBase e = mobs.get(i);
					if(!(e instanceof IMob) || e == target || !e.isEntityAlive()) continue;
					e.addVelocity((target.posX - e.posX) * 0.18D, 0.08D, (target.posZ - e.posZ) * 0.18D);
				}
				AxisAlignedBB iBox = attacker.boundingBox.expand(6.0D, 3.0D, 6.0D);
				@SuppressWarnings("unchecked")
				List<EntityItem> items = world.getEntitiesWithinAABB(EntityItem.class, iBox);
				for(int i = 0; i < items.size(); i++) {
					EntityItem it = items.get(i);
					if(it == null || it.isDead) continue;
					it.setPosition(attacker.posX, attacker.posY + 0.5D, attacker.posZ);
				}
			}

			if(st.traits.contains(MaterialTrait.METEOR_VAMP) && (now - pcs.lastVampTick) >= 30L) {
				pcs.lastVampTick = now;
				attacker.heal(Math.min(4.0F, dmg * 0.06F));
			}

			if(st.traits.contains(MaterialTrait.STARMETAL_NOVA)) {
				pcs.starHitCount++;
				if((pcs.starHitCount % 4) == 0) {
					boolean od = st.synergies.contains(AlloySynergy.OVERDRIVE_CONDUIT);
					double rad = od ? 5.5D : 4.0D;
					int maxArc = od ? 4 : 3;
					AxisAlignedBB aBox = target.boundingBox.expand(rad, 2.0D, rad);
					@SuppressWarnings("unchecked")
					List<EntityLivingBase> aNear = world.getEntitiesWithinAABB(EntityLivingBase.class, aBox);
					int cnt = 0;
					for(int i = 0; i < aNear.size() && cnt < maxArc; i++) {
						EntityLivingBase e = aNear.get(i);
						if(e == target || !canAreaAffect(attacker, e)) continue;
						e.attackEntityFrom(DamageSource.magic, dmg * 0.40F);
						cnt++;
					}
					spawnParticles(world, "magicCrit", target.posX, target.posY + 1.0D, target.posZ, 14, 0.6D, 0.4D);
					world.playSoundAtEntity(target, "fireworks.launch", 0.65F, 1.7F);
				}
			}

			if(st.traits.contains(MaterialTrait.XEN_PHASE) && isFallingCrit && world.rand.nextFloat() < 0.35F) {
				Vec3 tLook = target.getLookVec();
				double bx = target.posX - tLook.xCoord * 1.4D;
				double by = target.posY;
				double bz = target.posZ - tLook.zCoord * 1.4D;
				int ix = (int) Math.floor(bx);
				int iy = (int) Math.floor(by);
				int iz = (int) Math.floor(bz);
				if(iy >= 1 && iy < 254
						&& !world.getBlock(ix, iy, iz).getMaterial().blocksMovement()
						&& !world.getBlock(ix, iy + 1, iz).getMaterial().blocksMovement()) {
					attacker.setPositionAndUpdate(bx, by, bz);
					target.hurtResistantTime = 0;
					target.attackEntityFrom(DamageSource.causePlayerDamage(attacker), dmg * 0.25F);
					spawnParticles(world, "portal", bx, by + 1.0D, bz, 12, 0.4D, 0.5D);
					world.playSoundAtEntity(attacker, "mob.endermen.portal", 0.7F, 1.3F);
				}
			}

			// 8b) 合金相变协同进阶效果（硬质合金重甲破防 / 慢化增殖第 5 击临界脉冲 / 失稳过载高危反噬）
			if(st.synergies.contains(AlloySynergy.CEMENTED_CARBIDE) && target.getTotalArmorValue() >= 10) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor(), dmg * 0.12F);
				spawnParticles(world, "crit", target.posX, target.posY + 1.0D, target.posZ, 8, 0.3D, 0.3D);
			}
			if(triggerCriticalPulse) {
				AxisAlignedBB pBox = target.boundingBox.expand(3.5D, 1.8D, 3.5D);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> pNear = world.getEntitiesWithinAABB(EntityLivingBase.class, pBox);
				for(int i = 0; i < pNear.size(); i++) {
					EntityLivingBase e = pNear.get(i);
					if(!canAreaAffect(attacker, e)) continue;
					e.hurtResistantTime = 0;
					e.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor(), dmg * 0.45F);
					ContaminationUtil.contaminate(e, HazardType.RADIATION, ContaminationType.CREATIVE, 25.0F);
				}
				spawnParticles(world, "happyVillager", target.posX, target.posY + 1.0D, target.posZ, 18, 0.9D, 0.45D);
				spawnParticles(world, "magicCrit", target.posX, target.posY + 1.0D, target.posZ, 14, 0.8D, 0.45D);
				world.playSoundAtEntity(target, "random.orb", 0.85F, 1.85F);
			}
			if(st.synergies.contains(AlloySynergy.UNSTABLE_OVERCLOCK)
					&& !attacker.capabilities.isCreativeMode
					&& world.rand.nextFloat() < 0.18F) {
				attacker.attackEntityFrom(DamageSource.magic, 1.5F);
				spawnParticles(world, "portal", attacker.posX, attacker.posY + 1.0D, attacker.posZ, 10, 0.35D, 0.35D);
				world.playSoundAtEntity(attacker, "random.fizz", 0.55F, 1.55F);
			}

			// 9) 低稳定度高危合金反噬（Shielded Stability 协同 ×0.2，重水淬火减半辐射反噬）
			if(st.stability < 0.72F && !attacker.capabilities.isCreativeMode) {
				float chance = Math.min(0.45F, (0.72F - st.stability) * 0.75F);
				if(st.synergies.contains(AlloySynergy.SHIELDED_STABILITY)) {
					chance *= 0.20F;
				}
				if(world.rand.nextFloat() < chance) {
					if(st.affinity == DamageAffinity.RADIATION) {
						float selfRad = (st.quench == QuenchFluidType.HEAVY_WATER) ? 0.9F : 1.8F;
						ContaminationUtil.contaminate(attacker, HazardType.RADIATION, ContaminationType.CREATIVE, selfRad);
					} else if(st.affinity == DamageAffinity.FIRE) {
						attacker.setFire(2);
					} else {
						attacker.attackEntityFrom(DamageSource.magic, 1.5F);
					}
				}
			}
		} finally {
			if(shavedIFrame > 0 && target.isEntityAlive() && target.hurtResistantTime > shavedIFrame) {
				target.hurtResistantTime = shavedIFrame;
			}
			pcs.lastAttackTick = now;
			exitSuppress();
		}
	}

	private static void spawnParticles(World world, String name, double x, double y, double z,
			int count, double spreadXZ, double spreadY) {
		if(!(world instanceof WorldServer)) return;
		((WorldServer) world).func_147487_a(name, x, y, z, count, spreadXZ, spreadY, spreadXZ, 0.04D);
	}

	/** 将继承自原料的 HBM 危害（放射性、迪伽马、高温、致盲）等同转化为命中敌人的攻击属性（不给玩家施加随身 Debuff）。 */
	private static void applyInheritedHazardHit(EntityLivingBase target, ComputedStats st) {
		if(target == null || !target.isEntityAlive()) return;
		// 1) 放射性：直接按材料等效 RAD 施加给目标（低当量核素如 U-235 亦保留保底对数曲线）
		if(st.hazRad > 0.05F) {
			float radDose = Math.min(2500.0F, Math.max(st.hazRad, (float) (5.0D + 12.0D * Math.log10(1.0D + st.hazRad))));
			ContaminationUtil.contaminate(target, HazardType.RADIATION, ContaminationType.CREATIVE, radDose);
		}
		// 2) 迪伽马辐射：直接转化为对敌 DRX 侵蚀
		if(st.hazDigamma > 0.001F) {
			float digDose = Math.min(4.0F, Math.max(0.05F, st.hazDigamma * 1.2F));
			ContaminationUtil.contaminate(target, HazardType.DIGAMMA, ContaminationType.CREATIVE, digDose);
		}
		// 3) 自燃 / 高温：转化为对敌引燃与额外灼烧伤害
		if(st.hazHot > 0.1F) {
			int burnSec = Math.min(15, Math.max(2, Math.round(st.hazHot * 1.2F)));
			target.setFire(burnSec);
			float fireBonus = Math.min(24.0F, st.hazHot * 1.2F);
			if(fireBonus >= 0.5F) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.inFire, fireBonus);
			}
		}
		// 4) 致盲：转化为对敌致盲控制
		if(st.hazBlinding > 0.1F) {
			int blindTicks = Math.min(140, Math.max(40, Math.round(st.hazBlinding * 20.0F)));
			target.addPotionEffect(new PotionEffect(Potion.blindness.id, blindTicks, 0));
		}
	}

	private static void applyAffinityEffect(EntityPlayer attacker, EntityLivingBase target,
			ComputedStats st, float baseDmg, PlayerCombatState pcs) {
		if(st.affinity == DamageAffinity.PHYSICAL || st.affinityPower <= 0.05F) return;
		float p = st.affinityPower;
		boolean heavyWater = (st.state == ItemCustomForgeSword.STATE_QUENCHED && st.quench == QuenchFluidType.HEAVY_WATER);

		switch(st.affinity) {
		case ACID:
			target.addPotionEffect(new PotionEffect(Potion.weakness.id, 80, p > 0.6F ? 1 : 0));
			target.addPotionEffect(new PotionEffect(Potion.poison.id, 70, p > 0.65F ? 1 : 0));
			break;
		case RADIATION:
			float radMult = heavyWater ? 1.60F : 1.00F;
			if(st.hazRad <= 0.05F) {
				ContaminationUtil.contaminate(target, HazardType.RADIATION, ContaminationType.CREATIVE, (8.0F + 28.0F * p) * radMult);
			} else if(heavyWater) {
				ContaminationUtil.contaminate(target, HazardType.RADIATION, ContaminationType.CREATIVE, 10.0F * p);
			}
			break;
		case FIRE:
			target.setFire(3 + Math.round(5.0F * p));
			if(st.quench == QuenchFluidType.BALEFIRE) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.inFire, baseDmg * 0.18F);
			}
			break;
		case ARC:
			boolean od = st.synergies.contains(AlloySynergy.OVERDRIVE_CONDUIT);
			double arcRad = od ? 5.0D : 3.5D;
			int maxArc = od ? 4 : 2;
			AxisAlignedBB box = target.boundingBox.expand(arcRad, 2.0D, arcRad);
			@SuppressWarnings("unchecked")
			List<EntityLivingBase> near = target.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
			int chained = 0;
			for(int i = 0; i < near.size() && chained < maxArc; i++) {
				EntityLivingBase e = near.get(i);
				if(e == target || !canAreaAffect(attacker, e)) continue;
				e.attackEntityFrom(DamageSource.magic, baseDmg * (0.28F * p));
				chained++;
			}
			spawnParticles(target.worldObj, "magicCrit", target.posX, target.posY + 1.0D, target.posZ, 8, 0.45D, 0.35D);
			target.worldObj.playSoundAtEntity(target, "random.orb", 0.45F, 1.85F);
			break;
		case TRUE_DMG:
			float trueDmg = Math.max(1.5F, baseDmg * (0.28F * p));
			target.hurtResistantTime = 0;
			target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor().setDamageIsAbsolute(), trueDmg);
			break;
		case HP_CUT:
			float cut = Math.min(40.0F, Math.max(1.0F, target.getMaxHealth() * (0.035F * p)));
			if(target.getHealth() > cut + 0.5F) {
				target.setHealth(target.getHealth() - cut);
			} else {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor().setDamageIsAbsolute(), cut + 2.0F);
			}
			break;
		default:
			break;
		}
	}
}
