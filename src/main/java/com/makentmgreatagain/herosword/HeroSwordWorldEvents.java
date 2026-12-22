package com.makentmgreatagain.herosword;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/**
 * 英雄剑世界与战斗事件中枢：
 * <ul>
 *   <li>10 阶真实核爆 0~10 格淬炼</li>
 *   <li>9~16 阶潜行右键 0.5s 瞬时弹反与阶段防伤被动（9 阶抗爆酸、10/16 阶防火、15/16 阶防摔稳态、16 阶 30% 抗性）</li>
 *   <li>阶段近战机制（2 阶灼烧增伤、3/4 阶三连顺劈与跳劈暴击、7 阶三连淬火必暴穿甲、8 阶破重甲、13~16 阶三连鸣锋双斩）</li>
 * </ul>
 */
public class HeroSwordWorldEvents {

	public static final double NUKE_QUENCH_RADIUS = 10.0D;
	/** 16 阶万剑归宗·英雄剑雨持续时长：7 秒 (140 ticks) */
	public static final long SWORD_RAIN_DURATION_TICKS = 140L;
	/** 万剑归宗自动索敌半径：28 格 */
	public static final double SWORD_RAIN_SEARCH_RADIUS = 28.0D;

	/** 防止技能伤/穿甲真伤重入 LivingHurtEvent 造成二次倍率叠加 */
	private static final ThreadLocal<Integer> SUPPRESS_DEPTH = new ThreadLocal<Integer>();

	private static final class SwordRainSession {
		long expireTick;
		long nextFireTick;
		int nextSlot;
		float swordDamage;
		final int[] orbitEntityIds = new int[12];
	}

	private static final Map<UUID, SwordRainSession> SWORD_RAIN_SESSIONS =
			new ConcurrentHashMap<UUID, SwordRainSession>();

	private static final class IaiDashSession {
		double dirX, dirY, dirZ;
		double speedPerTick;
		int remainingTicks;
		float baseDmg;
		float trueDmg;
		ItemStack swordStack;
		ItemHeroSword swordItem;
		double lastX, lastY, lastZ;
		final Set<Integer> hitIds = new HashSet<Integer>();
	}

	private static final Map<UUID, IaiDashSession> IAI_DASH_SESSIONS =
			new ConcurrentHashMap<UUID, IaiDashSession>();

	/** 开启 14 阶+「对撞居合突刺」真实高速前冲位移（5~9 tick 连续高速突刺 15~35 格，非瞬移，撞墙即止）。 */
	public static void startIaiDash(EntityPlayer player, ItemStack swordStack, ItemHeroSword sword, float charge) {
		if(player == null || player.worldObj == null || player.worldObj.isRemote) return;
		World world = player.worldObj;
		Vec3 look = player.getLookVec();
		double len = Math.max(1.0E-4D, Math.sqrt(look.xCoord * look.xCoord + look.yCoord * look.yCoord + look.zCoord * look.zCoord));
		double dx = look.xCoord / len;
		double dy = look.yCoord / len;
		double dz = look.zCoord / len;

		double maxDist = 15.0D + 20.0D * charge;
		int dashTicks = 5 + Math.round(4.0F * charge); // 15m -> 5t (3.0/t), 35m -> 9t (3.89/t)
		double speed = maxDist / (double) dashTicks;

		// 预判直线光束落点（撞实心方块截断），让玩家沿着这道高能光束疾驰穿出
		double beamEndX = player.posX;
		double beamEndY = player.posY;
		double beamEndZ = player.posZ;
		int maxSteps = (int) Math.ceil(maxDist / 0.4D);
		for(int s = 1; s <= maxSteps; s++) {
			double d = Math.min(maxDist, s * 0.4D);
			double tx = player.posX + dx * d;
			double ty = player.posY + dy * d;
			double tz = player.posZ + dz * d;
			if(ty < 1.0D || ty > 253.0D) break;
			int bx = (int) Math.floor(tx);
			int by = (int) Math.floor(ty);
			int bz = (int) Math.floor(tz);
			int byHead = (int) Math.floor(ty + 1.55D);
			if(world.getBlock(bx, by, bz).getMaterial().blocksMovement()
					|| world.getBlock(bx, byHead, bz).getMaterial().blocksMovement()) {
				break;
			}
			beamEndX = tx;
			beamEndY = ty;
			beamEndZ = tz;
		}

		IaiDashSession ses = new IaiDashSession();
		ses.dirX = dx;
		ses.dirY = dy;
		ses.dirZ = dz;
		ses.speedPerTick = speed;
		ses.remainingTicks = dashTicks;
		ses.baseDmg = sword.computeSkillDamage(1.65F + 0.95F * charge);
		ses.trueDmg = ses.baseDmg * 0.45F;
		ses.swordStack = swordStack != null ? swordStack.copy() : null;
		ses.swordItem = sword;
		ses.lastX = player.posX;
		ses.lastY = player.posY;
		ses.lastZ = player.posZ;
		IAI_DASH_SESSIONS.put(player.getUniqueID(), ses);

		// 首帧立刻施加高速前冲动量 + 短暂抗性防撞伤
		player.motionX = dx * speed;
		player.motionY = dy * speed;
		player.motionZ = dz * speed;
		player.fallDistance = 0.0F;
		player.velocityChanged = true;
		player.addPotionEffect(new PotionEffect(Potion.resistance.id, dashTicks + 20, 1));

		EntityHeroIaiBeam beam = new EntityHeroIaiBeam(
				world,
				player.posX, player.posY + 1.05D, player.posZ,
				beamEndX, beamEndY + 1.05D, beamEndZ,
				sword.stage, charge);
		world.spawnEntityInWorld(beam);

		world.playSoundAtEntity(player, "mob.endermen.portal", 0.75F, 1.55F);
		world.playSoundAtEntity(player, "fireworks.launch", 0.90F, 1.45F);
	}

	/** 开启 16 阶「万剑归宗·英雄剑雨」：召唤 12 把英雄钢剑虚影列阵环绕 7 秒并高频自动攒射。 */
	public static void startSwordRain(EntityPlayer player, float perSwordDamage) {
		if(player == null || player.worldObj == null || player.worldObj.isRemote) return;
		World world = player.worldObj;
		long now = world.getTotalWorldTime();

		SwordRainSession prev = SWORD_RAIN_SESSIONS.remove(player.getUniqueID());
		if(prev != null) {
			for(int i = 0; i < prev.orbitEntityIds.length; i++) {
				Entity e = world.getEntityByID(prev.orbitEntityIds[i]);
				if(e instanceof EntityHeroPhantomSword && ((EntityHeroPhantomSword) e).getMode() == EntityHeroPhantomSword.MODE_ORBIT) {
					e.setDead();
				}
			}
		}

		SwordRainSession session = new SwordRainSession();
		session.expireTick = now + SWORD_RAIN_DURATION_TICKS;
		session.nextFireTick = now + 5L;
		session.nextSlot = 0;
		session.swordDamage = perSwordDamage;

		for(int i = 0; i < 12; i++) {
			EntityHeroPhantomSword sw = new EntityHeroPhantomSword(
					world, player, i, perSwordDamage, (int) SWORD_RAIN_DURATION_TICKS + 12);
			world.spawnEntityInWorld(sw);
			session.orbitEntityIds[i] = sw.getEntityId();
		}
		SWORD_RAIN_SESSIONS.put(player.getUniqueID(), session);

		world.playSoundAtEntity(player, "mob.wither.spawn", 0.55F, 1.85F);
		world.playSoundAtEntity(player, "random.orb", 1.0F, 1.35F);
	}

	/** 停服/切换存档时清空英雄剑技能会话，防止跨档残留。 */
	public static void clearAllServerState() {
		SWORD_RAIN_SESSIONS.clear();
		IAI_DASH_SESSIONS.clear();
	}

	@SubscribeEvent
	public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		if(event != null && event.player != null) {
			UUID uid = event.player.getUniqueID();
			SWORD_RAIN_SESSIONS.remove(uid);
			IAI_DASH_SESSIONS.remove(uid);
		}
	}

	@SubscribeEvent
	public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		if(event != null && event.player != null) {
			UUID uid = event.player.getUniqueID();
			SWORD_RAIN_SESSIONS.remove(uid);
			IAI_DASH_SESSIONS.remove(uid);
		}
	}

	@SubscribeEvent
	public void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if(event.phase != TickEvent.Phase.END || event.player == null || event.player.worldObj == null) return;
		if(event.player.worldObj.isRemote) return;

		EntityPlayer player = event.player;
		tickIaiDash(player);

		SwordRainSession session = SWORD_RAIN_SESSIONS.get(player.getUniqueID());
		if(session == null) return;

		World world = player.worldObj;
		long now = world.getTotalWorldTime();
		if(!player.isEntityAlive()) {
			SWORD_RAIN_SESSIONS.remove(player.getUniqueID());
			return;
		}

		if(now >= session.expireTick) {
			// 7 秒结束：剩余环绕光剑全体齐射收尾
			List<EntityLivingBase> targets = collectRainTargets(world, player);
			Vec3 look = player.getLookVec();
			for(int i = 0; i < session.orbitEntityIds.length; i++) {
				Entity e = world.getEntityByID(session.orbitEntityIds[i]);
				if(e instanceof EntityHeroPhantomSword && ((EntityHeroPhantomSword) e).getMode() == EntityHeroPhantomSword.MODE_ORBIT) {
					EntityLivingBase t = targets.isEmpty() ? null : targets.get(i % targets.size());
					((EntityHeroPhantomSword) e).launchAt(t, look);
				}
			}
			SWORD_RAIN_SESSIONS.remove(player.getUniqueID());
			return;
		}

		if(now >= session.nextFireTick) {
			session.nextFireTick = now + 4L; // 每 0.2 秒攒射 1 把光剑，7 秒共约 35 剑
			List<EntityLivingBase> targets = collectRainTargets(world, player);
			EntityLivingBase target = null;
			if(!targets.isEmpty()) {
				target = targets.get(world.rand.nextInt(targets.size()));
			}
			int slot = session.nextSlot;
			session.nextSlot = (session.nextSlot + 1) % 12;

			Entity e = world.getEntityByID(session.orbitEntityIds[slot]);
			if(e instanceof EntityHeroPhantomSword && ((EntityHeroPhantomSword) e).getMode() == EntityHeroPhantomSword.MODE_ORBIT) {
				((EntityHeroPhantomSword) e).launchAt(target, player.getLookVec());
			} else if(target != null) {
				EntityHeroPhantomSword instant = new EntityHeroPhantomSword(world, player, slot, session.swordDamage, 40);
				world.spawnEntityInWorld(instant);
				instant.launchAt(target, player.getLookVec());
			}

			// 若剩余时间足够，在原槽位立刻补齐新虚影剑维持 12 剑环阵
			long remain = session.expireTick - now;
			if(remain > 10L) {
				EntityHeroPhantomSword refill = new EntityHeroPhantomSword(
						world, player, slot, session.swordDamage, (int) remain + 10);
				world.spawnEntityInWorld(refill);
				session.orbitEntityIds[slot] = refill.getEntityId();
			} else {
				session.orbitEntityIds[slot] = -1;
			}
		}
	}

	private static void tickIaiDash(EntityPlayer player) {
		IaiDashSession ses = IAI_DASH_SESSIONS.get(player.getUniqueID());
		if(ses == null) return;
		World world = player.worldObj;
		if(!player.isEntityAlive()) {
			IAI_DASH_SESSIONS.remove(player.getUniqueID());
			return;
		}

		// 沿本 tick 实际经过与前方短距轨迹连续扫掠斩击，确保高速突刺不漏怪、每怪仅结算一次
		double sX = ses.lastX, sY = ses.lastY + 1.0D, sZ = ses.lastZ;
		double eX = player.posX + ses.dirX * Math.min(1.6D, ses.speedPerTick * 0.5D);
		double eY = player.posY + 1.0D + ses.dirY * Math.min(1.6D, ses.speedPerTick * 0.5D);
		double eZ = player.posZ + ses.dirZ * Math.min(1.6D, ses.speedPerTick * 0.5D);

		double pad = 2.35D;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				Math.min(sX, eX) - pad, Math.min(sY, eY) - pad, Math.min(sZ, eZ) - pad,
				Math.max(sX, eX) + pad, Math.max(sY, eY) + pad, Math.max(sZ, eZ) + pad);
		@SuppressWarnings("unchecked")
		List<EntityLivingBase> list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		for(EntityLivingBase target : list) {
			if(!EntityHeroPhantomSword.isValidTarget(target, player)) continue;
			if(!ses.hitIds.add(Integer.valueOf(target.getEntityId()))) continue;
			ItemHeroSword.dealSourceDamage(target, DamageSource.causePlayerDamage(player), ses.baseDmg);
			ItemHeroSword.dealBypassDamage(target, player, ses.trueDmg, true);
			if(ses.swordItem != null && ses.swordStack != null) {
				ses.swordItem.hitEntity(ses.swordStack, target, player);
			}
			if(world instanceof WorldServer) {
				((WorldServer) world).func_147487_a("magicCrit",
						target.posX, target.posY + target.height * 0.5D, target.posZ, 10, 0.35D, 0.35D, 0.35D, 0.08D);
			}
		}

		ses.lastX = player.posX;
		ses.lastY = player.posY;
		ses.lastZ = player.posZ;
		ses.remainingTicks--;

		// 检查前方 1.1 格是否撞墙，撞墙或耗尽突刺帧数即稳健急停收刀
		int fx = (int) Math.floor(player.posX + ses.dirX * 1.15D);
		int fy = (int) Math.floor(player.posY + ses.dirY * 1.15D);
		int fz = (int) Math.floor(player.posZ + ses.dirZ * 1.15D);
		int fyHead = (int) Math.floor(player.posY + 1.55D + ses.dirY * 1.15D);
		boolean blocked = player.isCollidedHorizontally
				|| world.getBlock(fx, fy, fz).getMaterial().blocksMovement()
				|| world.getBlock(fx, fyHead, fz).getMaterial().blocksMovement();

		player.fallDistance = 0.0F;
		if(blocked || ses.remainingTicks <= 0) {
			player.motionX *= 0.22D;
			player.motionY = Math.max(0.0D, player.motionY * 0.15D);
			player.motionZ *= 0.22D;
			player.velocityChanged = true;
			world.playSoundAtEntity(player, "random.anvil_land", 0.70F, 1.70F);
			IAI_DASH_SESSIONS.remove(player.getUniqueID());
		} else {
			player.motionX = ses.dirX * ses.speedPerTick;
			player.motionY = ses.dirY * ses.speedPerTick;
			player.motionZ = ses.dirZ * ses.speedPerTick;
			player.velocityChanged = true;
		}
	}

	@SuppressWarnings("unchecked")
	private static List<EntityLivingBase> collectRainTargets(World world, EntityPlayer player) {
		double r = SWORD_RAIN_SEARCH_RADIUS;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				player.posX - r, player.posY - 12.0D, player.posZ - r,
				player.posX + r, player.posY + 18.0D, player.posZ + r);
		List<EntityLivingBase> raw = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		List<EntityLivingBase> hostiles = new ArrayList<EntityLivingBase>();
		List<EntityLivingBase> others = new ArrayList<EntityLivingBase>();
		double rSq = r * r;
		for(EntityLivingBase e : raw) {
			if(!EntityHeroPhantomSword.isValidTarget(e, player)) continue;
			if(e.getDistanceSqToEntity(player) > rSq) continue;
			if(e instanceof IMob) hostiles.add(e);
			else others.add(e);
		}
		return !hostiles.isEmpty() ? hostiles : others;
	}

	public static void enterSuppressedDamage() {
		Integer cur = SUPPRESS_DEPTH.get();
		SUPPRESS_DEPTH.set(Integer.valueOf(cur == null ? 1 : cur.intValue() + 1));
	}

	public static void exitSuppressedDamage() {
		Integer cur = SUPPRESS_DEPTH.get();
		if(cur == null || cur.intValue() <= 1) SUPPRESS_DEPTH.remove();
		else SUPPRESS_DEPTH.set(Integer.valueOf(cur.intValue() - 1));
	}

	private static boolean isSuppressed() {
		Integer cur = SUPPRESS_DEPTH.get();
		return cur != null && cur.intValue() > 0;
	}

	public static void onNuclearDetonation(World world, double x, double y, double z) {
		if(world == null || world.isRemote) return;
		if(HeroSwordItems.hero_sword_09_crystallized == null || HeroSwordItems.hero_sword_10_nuke_quenched == null) return;

		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				x - NUKE_QUENCH_RADIUS, y - NUKE_QUENCH_RADIUS, z - NUKE_QUENCH_RADIUS,
				x + NUKE_QUENCH_RADIUS, y + NUKE_QUENCH_RADIUS, z + NUKE_QUENCH_RADIUS);

		@SuppressWarnings("unchecked")
		List<EntityItem> items = world.getEntitiesWithinAABB(EntityItem.class, box);
		double rSq = NUKE_QUENCH_RADIUS * NUKE_QUENCH_RADIUS;

		for(EntityItem ent : items) {
			if(ent == null || ent.isDead) continue;
			double dx = ent.posX - x;
			double dy = ent.posY - y;
			double dz = ent.posZ - z;
			if(dx * dx + dy * dy + dz * dz > rSq) continue;

			ItemStack stack = ent.getEntityItem();
			if(stack == null || stack.getItem() != HeroSwordItems.hero_sword_09_crystallized) continue;

			ItemStack quenched = new ItemStack(HeroSwordItems.hero_sword_10_nuke_quenched, stack.stackSize);
			if(stack.hasTagCompound()) {
				quenched.setTagCompound((NBTTagCompound) stack.getTagCompound().copy());
			}

			ent.setEntityItemStack(quenched);
			ent.lifespan = 72000;
			ent.motionY = Math.max(ent.motionY, 0.45D);
			ent.velocityChanged = true;

			world.playSoundEffect(ent.posX, ent.posY, ent.posZ, "random.anvil_land", 1.2F, 0.75F);
			world.playSoundEffect(ent.posX, ent.posY, ent.posZ, "random.fizz", 1.4F, 0.65F);
		}
	}

	@SubscribeEvent
	public void onLivingFall(LivingFallEvent event) {
		if(event == null || !(event.entityLiving instanceof EntityPlayer)) return;
		EntityPlayer player = (EntityPlayer) event.entityLiving;
		ItemStack held = player.getHeldItem();
		if(held != null && held.getItem() instanceof ItemHeroSword) {
			int st = ((ItemHeroSword) held.getItem()).stage;
			if(st == 15 || st == 16) {
				event.setCanceled(true);
			}
		}
	}

	@SubscribeEvent
	public void onLivingHurt(LivingHurtEvent event) {
		if(event.entityLiving == null || event.entityLiving.worldObj.isRemote) return;
		if(isSuppressed()) return;
		if(event.source == null || event.ammount <= 0.0F) return;

		// ---- A. 玩家持剑受击：9~16 阶弹反 + 各阶防御被动 ----
		if(event.entityLiving instanceof EntityPlayer) {
			EntityPlayer defender = (EntityPlayer) event.entityLiving;
			ItemStack held = defender.getHeldItem();
			if(held != null && held.getItem() instanceof ItemHeroSword) {
				ItemHeroSword sword = (ItemHeroSword) held.getItem();

				// 1. 9~16 阶被动护身弹反（内置 5s 冷却，免手动占用 Shift+右键，自动拦截高伤/实体来袭或致命伤）
				boolean parryEligible = event.source.getEntity() != null
						|| event.ammount >= 4.0F
						|| event.ammount >= defender.getHealth();
				if(sword.stage >= 9
						&& parryEligible
						&& !event.source.isDamageAbsolute()
						&& event.source != DamageSource.outOfWorld
						&& event.source != DamageSource.starve
						&& event.source != DamageSource.fall
						&& HeroSwordGrowth.tryTriggerPassiveParry(held, defender.worldObj)) {
					event.setCanceled(true);
					executePerfectParry(defender, held, sword, event.source);
					return;
				}

				// 2. 10 阶核淬 / 16 阶英雄钢剑：免疫火焰与熔岩灼伤
				if((sword.stage == 10 || sword.stage == 16) && event.source.isFireDamage()) {
					defender.extinguish();
					event.setCanceled(true);
					return;
				}

				// 3. 15 阶凝核 / 16 阶英雄钢剑：免疫摔落
				if((sword.stage == 15 || sword.stage == 16) && event.source == DamageSource.fall) {
					event.setCanceled(true);
					return;
				}

				// 4. 9 阶晶化（15%）/ 16 阶英雄钢剑（30%）：减免爆炸/酸蚀/辐射伤害
				if(HeroSwordGrowth.isHazardDamage(event.source)) {
					if(sword.stage == 16) {
						event.ammount *= 0.70F;
					} else if(sword.stage == 9) {
						event.ammount *= 0.85F;
					}
				}
			}
		}

		// ---- B. 玩家持剑近战攻击：分阶工艺机制 ----
		Entity attacker = event.source.getEntity();
		if(attacker instanceof EntityPlayer && "player".equals(event.source.getDamageType())) {
			EntityPlayer player = (EntityPlayer) attacker;
			ItemStack held = player.getHeldItem();
			if(held != null && held.getItem() instanceof ItemHeroSword) {
				ItemHeroSword sword = (ItemHeroSword) held.getItem();
				EntityLivingBase victim = event.entityLiving;
				World world = player.worldObj;

				switch(sword.stage) {
				case 2:
					// 破碎：灼烧目标 +20%
					if(victim.isBurning()) {
						event.ammount *= 1.20F;
					}
					break;
				case 3:
				case 4:
					// 锻接 / 锻平：三连顺劈 1.45x（4 阶扩容且跳劈暴击额外 +25%）
					if(sword.stage == 4 && player.fallDistance > 0.0F && !player.onGround && !player.isInWater()) {
						event.ammount *= 1.25F;
					}
					if(HeroSwordGrowth.stepThreeHitCombo(held, world)) {
						event.ammount *= 1.45F;
						double cleaveR = (sword.stage == 4) ? 3.6D : 2.6D;
						ItemHeroSword.triggerShockwave(world, victim, player, cleaveR, event.ammount * 0.70F, false, false);
						world.playSoundAtEntity(victim, "random.anvil_land", 0.45F, 1.85F);
					}
					break;
				case 7:
					// 淬火：三连必暴 1.6x + 35% 穿甲真伤
					if(HeroSwordGrowth.stepThreeHitCombo(held, world)) {
						event.ammount *= 1.60F;
						ItemHeroSword.dealBypassDamage(victim, player, event.ammount * 0.35F, false);
						world.playSoundAtEntity(victim, "random.anvil_land", 0.55F, 1.95F);
					}
					break;
				case 8:
					// 钨钴：对重甲/强敌（护甲 >= 6 或最大生命 >= 50）+35%
					if(victim.getTotalArmorValue() >= 6 || victim.getMaxHealth() >= 50.0F) {
						event.ammount *= 1.35F;
					}
					break;
				default:
					// 13~16 阶：三连点亮鸣锋，下记剑波/圣斩化作双斩
					if(sword.stage >= 13 && HeroSwordGrowth.stepThreeHitCombo(held, world)) {
						HeroSwordGrowth.triggerHeroAwakenedState(held, world);
						world.playSoundAtEntity(player, "random.orb", 0.55F, 1.75F);
					}
					break;
				}
			}
		}
	}

	private void executePerfectParry(EntityPlayer defender, ItemStack held, ItemHeroSword sword, DamageSource source) {
		World world = defender.worldObj;
		// 立刻返还全部冷却中主动技能 50% 剩余冷却
		HeroSwordGrowth.halveAllSkillCooldowns(held, world);

		// 13~16 阶弹反直接点亮鸣锋双斩；16 阶额外回血 2 HP
		if(sword.stage >= 13) {
			HeroSwordGrowth.triggerHeroAwakenedState(held, world);
		}
		if(sword.stage == 16) {
			defender.heal(2.0F);
		}

		defender.swingItem();
		world.playSoundAtEntity(defender, "random.anvil_land", 0.85F, 1.90F);
		world.playSoundAtEntity(defender, "random.orb", 0.90F, 1.50F);

		// 震退近战攻击者并反击 75% 剑伤
		Entity attacker = source.getEntity();
		if(attacker instanceof EntityLivingBase && attacker != defender && attacker.isEntityAlive()) {
			EntityLivingBase living = (EntityLivingBase) attacker;
			double dx = living.posX - defender.posX;
			double dz = living.posZ - defender.posZ;
			double dist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
			living.motionX += (dx / dist) * 0.85D;
			living.motionY = Math.max(living.motionY, 0.30D);
			living.motionZ += (dz / dist) * 0.85D;
			living.velocityChanged = true;

			float counterDmg = sword.computeSkillDamage(0.75F);
			ItemHeroSword.dealSourceDamage(living, DamageSource.causePlayerDamage(defender), counterDmg);
		}
	}
}
