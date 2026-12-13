package com.makentmgreatagain.europa.entity;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hbm.util.TrackerUtil;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaStormManager;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.network.play.server.S13PacketDestroyEntities;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 「酸海鸥」(Acid Gull)：
 * <ul>
 *   <li><b>高随机度生态外观</b>：6 种羽毛配色 × 4 种羽冠/翼展/猛禽形态，部分天生携带攻击性弯钩喙与利爪；</li>
 *   <li><b>潜行接近 + 硫磺驯服</b>：野生海鸥在玩家非潜行靠近 4 格内即受惊飞走；潜行靠近喂食硫磺冒爱心驯服；
 *       单只海鸥仅认 1 位主人，每位玩家最多拥有 <b>2 只</b> 宠物海鸥；</li>
 *   <li><b>跟随 / 5 秒停肩 / 原地停留</b>：移动时伴飞跟随；主人静止 5 秒自动飞停左/右肩头；普通右键切换原地停留/跟随；</li>
 *   <li><b>饥饿 & 亲密度成长</b>：随时间与战斗消耗饥饿度，需喂硫磺补充；Shift+右键查看状态；亲密度（0~100）越高生命（10~30 HP）与防御减伤（0~55%）越高；</li>
 *   <li><b>智能避伤俯冲战斗 AI</b>：带攻击性喙爪的宠物海鸥护主时，高位盘旋在敌人射程外、切死角高速俯冲啄抓并在命中瞬间极速拉升，规避反击；</li>
 *   <li><b>高级海鸥粮食繁殖</b>：用「硫磺+硝石+碗」喂两只海鸥触发繁殖，幼鸟只跟随父母；若两只宠物海鸥繁殖，双方立即解除宠物权限回归自然育雏，但之后仍可重新培养。</li>
 * </ul>
 */
public class EntityAcidPetrel extends EntityEuropaFlier {

	public static final int COLOR_COUNT = 16;
	public static final int MORPH_COUNT = 12;
	public static final int MORPH_NORMAL = 0;
	public static final int MORPH_CRESTED = 1;
	public static final int MORPH_BROADWING = 2;
	public static final int MORPH_RAPTOR = 3;
	public static final int MORPH_FORKTAIL = 4;
	public static final int MORPH_RUFFED = 5;
	public static final int MORPH_HORNED = 6;
	public static final int MORPH_ROYAL = 7;
	public static final int MORPH_PLUME = 8;
	public static final int MORPH_ARMORED = 9;
	public static final int MORPH_RAZORWING = 10;
	public static final int MORPH_TEMPEST = 11;

	public static final int EFFECT_TYPE_COUNT = 9;
	public static final int EFFECT_COUNT = EFFECT_TYPE_COUNT + 1;
	public static final int EFFECT_NONE = 0;
	public static final int EFFECT_POISON = 1;
	public static final int EFFECT_SLOW = 2;
	public static final int EFFECT_CORRODE = 3;
	public static final int EFFECT_BLIND = 4;
	public static final int EFFECT_WITHER = 5;
	public static final int EFFECT_SCORCH = 6;
	public static final int EFFECT_SHOCK = 7;
	public static final int EFFECT_LEECH = 8;
	public static final int EFFECT_REND = 9;
	public static final int EFFECT_ALL_MASK = (1 << EFFECT_TYPE_COUNT) - 1;

	public static final int MAX_PETS_PER_PLAYER = 2;
	private static final String TAG_PLAYER_PETS = "mnga_acid_gull_pets";

	// DataWatcher slots (16 is used by EntityEuropaFlier)
	private static final int DW_COLOR_VARIANT = 17;
	private static final int DW_TRAIT_FLAGS = 18;
	private static final int DW_SHOULDER_SIDE = 19; // 0=无, 1=左肩, 2=右肩
	private static final int DW_AFFINITY = 20;
	private static final int DW_HUNGER = 21;
	private static final int DW_SHOULDER_OWNER = 22; // 停肩时主人 entityId，供客户端精准锁定肩头位置与朝向
	private static final int DW_MORPH_TYPE = 23;     // 0..11：12 种 3D 羽冠/尾翎/翼展/角羽/重甲/凤尾/刃翼/风暴形态
	private static final int DW_ATTACK_EFFECT = 24;  // int 位掩码：支持多特性同时生效（9 种特效，低概率出现 2~3+ 种复合特性）
	private static final int DW_CARRIED_DISPLAY = 25; // 叼取战利品客户端显示编码 (itemId<<16 | meta)

	private static final int FLAG_COMBAT_TALONS = 0x04;
	private static final int FLAG_BABY          = 0x08;
	private static final int FLAG_TAMED         = 0x10;
	private static final int FLAG_STAYING       = 0x20;
	private static final int FLAG_SHOULDER      = 0x40;
	private static final int FLAG_IN_LOVE       = 0x80;

	// AI states
	private static final int STATE_SOARING = 0;
	private static final int STATE_APPROACHING_PERCH = 1;
	private static final int STATE_PERCHED = 2;
	private static final int STATE_FOLLOWING = 3;
	private static final int STATE_APPROACHING_SHOULDER = 4;
	private static final int STATE_SHOULDER_PERCH = 5;
	private static final int STATE_STAY_PERCH = 6;
	private static final int STATE_COMBAT_CIRCLE = 7;
	private static final int STATE_COMBAT_DIVE = 8;
	private static final int STATE_COMBAT_PULLUP = 9;
	private static final int STATE_BREEDING = 10;
	private static final int STATE_WAIT_SAFE_PERCH = 11;
	private static final int STATE_FETCH_LOOT = 12;
	private static final int STATE_DELIVER_LOOT = 13;

	private int aiState = STATE_SOARING;
	private double orbitCenterX;
	private double orbitCenterY;
	private double orbitCenterZ;
	private double orbitRadius = 13.0D;
	private double orbitAngle;
	private double orbitDir = 1.0D;

	private int perchX;
	private int perchY;
	private int perchZ;
	private int stateTimer = 140;
	private int glideCycle;

	// 宠物归属、饥饿、亲密度与繁殖
	private String ownerUUID = "";
	private String ownerName = "";
	private int tameAttempts = 0;
	private int hungerTickCounter = 0;
	private int bondTickCounter = 0;
	private int feedAffinityCooldown = 0;
	private int featherShedTimer = 5400;

	// 主人平静计时（非跑步/非水中即可累计，满 100 ticks = 5 秒飞回肩头；移动行走同样支持回肩）
	private double lastOwnerX = Double.NaN;
	private double lastOwnerY = Double.NaN;
	private double lastOwnerZ = Double.NaN;
	private int ownerStillTicks = 0;

	// 客户端停肩平滑过渡动画状态（彻底消除瞬移与缩放跳变）
	public boolean prevClientShoulderPerched = false;
	public double lastFreeClientX = Double.NaN;
	public double lastFreeClientY = Double.NaN;
	public double lastFreeClientZ = Double.NaN;
	public float lastFreeClientYaw;
	public double mountStartX;
	public double mountStartY;
	public double mountStartZ;
	public float mountStartYaw;
	public float shoulderMountBlend = 0.0F;
	public float prevShoulderMountBlend = 0.0F;
	public int happyAnimTicks = 0;

	// 仅限驯服海鸥的客户端细节小动画状态机（理羽/抖羽/单翼伸懒腰/好奇歪头踏步/鸣叫摆尾/角落打盹）
	public static final int IDLE_ANIM_NONE         = 0;
	public static final int IDLE_ANIM_PREEN_LEFT   = 1;
	public static final int IDLE_ANIM_PREEN_RIGHT  = 2;
	public static final int IDLE_ANIM_FLUFF_SHAKE  = 3;
	public static final int IDLE_ANIM_WING_STRETCH = 4;
	public static final int IDLE_ANIM_CURIOUS_TILT = 5;
	public static final int IDLE_ANIM_CHIRP_NOD    = 6;
	public static final int IDLE_ANIM_DOZE         = 7;

	public int tameIdleAnimType = IDLE_ANIM_NONE;
	public int tameIdleAnimAge = 0;
	public int prevTameIdleAnimAge = 0;
	public int tameIdleAnimDuration = 0;
	public int tameIdleAnimCooldown = 70;
	public int tameStretchSide = 1; // 1=左翼, -1=右翼

	// 战斗 AI 状态
	private EntityLivingBase combatTarget = null;
	private int combatStrikeCooldown = 0;
	private int combatPhaseTimer = 0;
	private int combatEvadeCooldown = 0;
	private int strikeFollowThroughTicks = 0;
	private int retreatCooldown = 0;
	// 严格口哨指令模式（一切行动按口哨执行；仅玩家进入海鸥无法站立/入水区域时临时岸边守候）
	public static final int ORDER_SHOULDER = 0; // 落肩召回：直接回肩停靠
	public static final int ORDER_STAY     = 1; // 原地停留：停留于指定点（空中10s自动落地）
	public static final int ORDER_PATROL   = 2; // 盘旋护主：持续盘旋并自动迎敌/拾取战利品
	public static final int ORDER_ATTACK   = 3; // 定点集火：击杀目标（并顺手送回掉落物）后立即回肩
	public static final int ORDER_LOOT     = 4; // 搜寻捡物：拾取附近掉落物并交付后立即回肩

	private int whistleOrder = ORDER_SHOULDER;
	private int whistleCallTicks = 0;
	private boolean whistleRecallActive = false;
	private int whistleRecallTimeoutTicks = 0;
	private int whistleLootSweepTicks = 0;
	private int targetShoulderSide = 0;
	private int recallGen = 0;
	private boolean parkingForUnload = false;
	private boolean allowLethalDeath = false;

	// 主人下线后的角落停靠与定时换位状态
	private boolean offlineHomeSet = false;
	private double offlineHomeX;
	private double offlineHomeY;
	private double offlineHomeZ;
	private boolean hasOfflinePerch = false;
	private int offlinePerchX;
	private int offlinePerchY;
	private int offlinePerchZ;
	private double offlinePerchCx;
	private double offlinePerchTopY;
	private double offlinePerchCz;
	private float offlinePerchFaceYaw = 0.0F;
	private int offlineRelocateTimer = 0;
	private int offlineSearchCooldown = 0;
	private int offlineFlyStuckTicks = 0;
	private int offlineCollideTicks = 0;
	private int failedOfflinePerchX = Integer.MIN_VALUE;
	private int failedOfflinePerchY = 0;
	private int failedOfflinePerchZ = 0;

	// 战利品拾取与运送（单只海鸥最多携带 2 种物品、每种最多 64 个）
	private final ItemStack[] carriedLoot = new ItemStack[2];
	private final List<double[]> recentKillSpots = new ArrayList<double[]>();
	private EntityItem fetchTargetItem = null;
	private int foodCuriosityCooldown = 0;

	// 个体差异属性（基础血量 12~30、防御、速度、机动性、基础攻击）
	private int baseMaxHealth = 18;
	private int baseDefensePct = 10;
	private int baseSpeedPct = 100;
	private int baseAgilityPct = 100;
	private float baseAttackDmg = 4.5F;

	// 精准降落停栖缓存（避免卡进半砖/台阶/机器/墙体；空中停留 10 秒无动静自动落地）
	private int safePerchX, safePerchY, safePerchZ;
	private double safePerchCx, safePerchTopY, safePerchCz;
	private boolean hasSafePerch = false;
	private int stayPerchX, stayPerchY, stayPerchZ;
	private double stayPerchCx, stayPerchTopY, stayPerchCz;
	private boolean hasStayPerch = false;
	/** 远距离传送后延迟 0.5 秒二次刷新 EntityTracker，避免目标区块加载晚于传送包导致客户端漏显海鸥。 */
	private int postTeleportResyncTicks = 0;
	private boolean stayHoverPending = false;
	private int stayHoverIdleTicks = 0;
	private double wildPerchCx, wildPerchTopY, wildPerchCz;

	// 繁殖与幼鸟父母追踪
	private int inLoveTicks = 0;
	private int breedingCooldown = 0;
	private int growingAge = 0; // > 0 表示幼鸟剩余成长 tick
	private String parentAUUID = "";
	private String parentBUUID = "";
	private EntityAcidPetrel breedMate = null;

	public EntityAcidPetrel(World world) {
		super(world);
		this.setSize(0.62F, 0.55F);
		this.experienceValue = 2;
		if(world != null) {
			this.orbitAngle = world.rand.nextDouble() * Math.PI * 2.0D;
			this.orbitDir = world.rand.nextBoolean() ? 1.0D : -1.0D;
			this.orbitRadius = 11.0D + world.rand.nextDouble() * 9.0D;
			this.featherShedTimer = 4200 + world.rand.nextInt(3000);
			if(!world.isRemote) {
				rollRandomTraits();
			}
		}
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_COLOR_VARIANT, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_TRAIT_FLAGS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_SHOULDER_SIDE, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_AFFINITY, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_HUNGER, Byte.valueOf((byte) 100));
		this.dataWatcher.addObject(DW_SHOULDER_OWNER, Integer.valueOf(0));
		this.dataWatcher.addObject(DW_MORPH_TYPE, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_ATTACK_EFFECT, Integer.valueOf(0));
		this.dataWatcher.addObject(DW_CARRIED_DISPLAY, Integer.valueOf(0));
	}

	private int rollWildColor() {
		int cRoll = this.rand.nextInt(100);
		if(cRoll < 3) return 9;   // 幽白(9) 稀有变异色
		if(cRoll < 6) return 15;  // 星辉(15) 稀有变异色
		int idx = this.rand.nextInt(COLOR_COUNT - 2);
		if(idx >= 9) idx++; // 跳过 9，落在 0..8 与 10..14
		return idx;
	}

	private int rollWildMorph() {
		int morphRoll = this.rand.nextInt(100);
		if(morphRoll < 14) return MORPH_NORMAL;
		if(morphRoll < 25) return MORPH_CRESTED;
		if(morphRoll < 35) return MORPH_BROADWING;
		if(morphRoll < 45) return MORPH_RAPTOR;
		if(morphRoll < 54) return MORPH_FORKTAIL;
		if(morphRoll < 63) return MORPH_RUFFED;
		if(morphRoll < 71) return MORPH_HORNED;
		if(morphRoll < 79) return MORPH_PLUME;
		if(morphRoll < 86) return MORPH_ARMORED;
		if(morphRoll < 92) return MORPH_RAZORWING;
		if(morphRoll < 96) return MORPH_ROYAL;
		return MORPH_TEMPEST;
	}

	private static boolean isAlwaysCombatMorph(int morph) {
		return morph == MORPH_RAPTOR || morph == MORPH_HORNED || morph == MORPH_ROYAL
				|| morph == MORPH_RAZORWING || morph == MORPH_TEMPEST;
	}

	private static boolean isEliteMorph(int morph) {
		return morph == MORPH_ROYAL || morph == MORPH_TEMPEST;
	}

	private void rollRandomTraits() {
		int color = rollWildColor();
		int morph = rollWildMorph();
		boolean combatTalons = isAlwaysCombatMorph(morph) || (this.rand.nextInt(100) < 35);
		setColorVariant(color);
		setMorphType(morph);
		setHasCombatBeakTalons(combatTalons);
		setAttackEffectMask(rollAttackEffectMask(combatTalons, morph));
		rollIndividualStats(morph);
	}

	public static int effectBit(int effectId) {
		if(effectId < 1 || effectId > EFFECT_TYPE_COUNT) return 0;
		return 1 << (effectId - 1);
	}

	/** 从 9 种攻击特性中按权重抽取 1 个尚未拥有的特性 ID（稀有强力特性权重略低）。 */
	private int rollSingleEffectId(int excludeMask) {
		int[] weights = new int[] {
			20, // 1 酸毒
			18, // 2 迟滞
			14, // 3 蚀甲
			10, // 4 蚀目
			8,  // 5 凋零
			13, // 6 灼羽
			12, // 7 震击
			8,  // 8 汲血
			7   // 9 碎骨
		};
		int total = 0;
		for(int id = 1; id <= EFFECT_TYPE_COUNT; id++) {
			if((excludeMask & effectBit(id)) == 0) total += weights[id - 1];
		}
		if(total <= 0) return EFFECT_NONE;
		int r = this.rand.nextInt(total);
		int acc = 0;
		for(int id = 1; id <= EFFECT_TYPE_COUNT; id++) {
			if((excludeMask & effectBit(id)) != 0) continue;
			acc += weights[id - 1];
			if(r < acc) return id;
		}
		return EFFECT_NONE;
	}

	/**
	 * 野生特性位掩码抽取：
	 * <ul>
	 *   <li>战斗型约 76% 获得 1 种主特性（非战斗型 34%）；</li>
	 *   <li>已获主特性后，低概率觉醒第 2 种特性（普通战斗型 14%，王冠/风暴稀有形态 24%，非战斗型 4%）；</li>
	 *   <li>极低概率继续觉醒第 3 种复合特性（战斗型再乘 12%，稀有精英形态再乘 18%）。</li>
	 * </ul>
	 */
	private int rollAttackEffectMask(boolean combat, int morph) {
		int firstChance = combat ? (isEliteMorph(morph) ? 88 : 76) : 34;
		if(this.rand.nextInt(100) >= firstChance) return 0;

		int mask = effectBit(rollSingleEffectId(0));
		if(mask == 0) return 0;

		int secondChance = combat ? (isEliteMorph(morph) ? 24 : 14) : 4;
		if(this.rand.nextInt(100) < secondChance) {
			mask |= effectBit(rollSingleEffectId(mask));
			int thirdChance = combat ? (isEliteMorph(morph) ? 18 : 12) : 0;
			if(thirdChance > 0 && this.rand.nextInt(100) < thirdChance) {
				mask |= effectBit(rollSingleEffectId(mask));
			}
		}
		return mask & EFFECT_ALL_MASK;
	}

	private void rollIndividualStats(int morph) {
		int hp = 12 + this.rand.nextInt(19); // 基础血量 12~30
		if(morph == MORPH_ARMORED) hp = Math.min(30, hp + 4 + this.rand.nextInt(3));
		else if(morph == MORPH_TEMPEST) hp = Math.min(30, hp + 3 + this.rand.nextInt(3));
		else if(morph == MORPH_RAPTOR || morph == MORPH_ROYAL) hp = Math.min(30, hp + 2 + this.rand.nextInt(3));
		else if(morph == MORPH_BROADWING || morph == MORPH_RUFFED) hp = Math.min(30, hp + 1 + this.rand.nextInt(2));
		this.baseMaxHealth = MathHelper.clamp_int(hp, 12, 30);

		int def = 5 + this.rand.nextInt(21); // 基础天然防御 5%~25%
		if(morph == MORPH_ARMORED) def = Math.min(30, def + 6);
		else if(morph == MORPH_ROYAL || morph == MORPH_TEMPEST) def = Math.min(30, def + 4);
		else if(morph == MORPH_RAPTOR || morph == MORPH_RUFFED) def = Math.min(30, def + 3);
		this.baseDefensePct = MathHelper.clamp_int(def, 5, 30);

		int spd = 88 + this.rand.nextInt(29); // 基础飞速 88%~116%
		if(morph == MORPH_PLUME) spd = Math.min(126, spd + 7);
		else if(morph == MORPH_BROADWING || morph == MORPH_FORKTAIL || morph == MORPH_RAZORWING || morph == MORPH_TEMPEST) spd = Math.min(126, spd + 6);
		this.baseSpeedPct = MathHelper.clamp_int(spd, 85, 126);

		int agi = 88 + this.rand.nextInt(31); // 基础机动 88%~118%
		if(morph == MORPH_PLUME) agi = Math.min(128, agi + 7);
		else if(morph == MORPH_CRESTED || morph == MORPH_FORKTAIL || morph == MORPH_TEMPEST) agi = Math.min(128, agi + 6);
		else if(morph == MORPH_HORNED || morph == MORPH_RAZORWING) agi = Math.min(128, agi + 4);
		this.baseAgilityPct = MathHelper.clamp_int(agi, 85, 128);

		float atk = 3.2F + this.rand.nextFloat() * 3.0F;
		if(hasCombatBeakTalons()) atk += 0.7F;
		if(morph == MORPH_RAZORWING) atk += 1.1F;
		else if(morph == MORPH_RAPTOR || morph == MORPH_TEMPEST) atk += 0.9F;
		else if(morph == MORPH_ROYAL) atk += 0.7F;
		else if(morph == MORPH_HORNED || morph == MORPH_ARMORED) atk += 0.5F;
		this.baseAttackDmg = MathHelper.clamp_float(atk, 3.0F, 8.5F);

		refreshAffinityStats();
		this.setHealth(this.getMaxHealth());
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(18.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.42D);
	}

	// ==================== 外观、状态与亲密度属性访问 ====================

	public int getColorVariant() {
		int c = this.dataWatcher.getWatchableObjectByte(DW_COLOR_VARIANT) & 0xFF;
		return c % COLOR_COUNT;
	}

	public void setColorVariant(int color) {
		this.dataWatcher.updateObject(DW_COLOR_VARIANT, Byte.valueOf((byte) (Math.abs(color) % COLOR_COUNT)));
	}

	public int getMorphType() {
		int m = this.dataWatcher.getWatchableObjectByte(DW_MORPH_TYPE) & 0xFF;
		return m % MORPH_COUNT;
	}

	public void setMorphType(int morph) {
		this.dataWatcher.updateObject(DW_MORPH_TYPE, Byte.valueOf((byte) (Math.abs(morph) % MORPH_COUNT)));
	}

	public int getAttackEffectMask() {
		return this.dataWatcher.getWatchableObjectInt(DW_ATTACK_EFFECT) & EFFECT_ALL_MASK;
	}

	public void setAttackEffectMask(int mask) {
		this.dataWatcher.updateObject(DW_ATTACK_EFFECT, Integer.valueOf(mask & EFFECT_ALL_MASK));
	}

	public boolean hasAttackEffect(int effectId) {
		return (getAttackEffectMask() & effectBit(effectId)) != 0;
	}

	public int getAttackEffectCount() {
		return Integer.bitCount(getAttackEffectMask());
	}

	/** 返回首个生效的攻击特性 ID（无特性返回 0），兼容单特性读取。 */
	public int getAttackEffect() {
		int mask = getAttackEffectMask();
		for(int id = 1; id <= EFFECT_TYPE_COUNT; id++) {
			if((mask & effectBit(id)) != 0) return id;
		}
		return EFFECT_NONE;
	}

	public void setAttackEffect(int effect) {
		setAttackEffectMask(effectBit(effect));
	}

	public ItemStack getCarriedDisplayStack() {
		int packed = this.dataWatcher.getWatchableObjectInt(DW_CARRIED_DISPLAY);
		if(packed == 0) return null;
		Item item = Item.getItemById(packed >>> 16);
		if(item == null) return null;
		return new ItemStack(item, 1, packed & 0xFFFF);
	}

	private void syncCarriedDisplay() {
		if(this.worldObj == null || this.worldObj.isRemote) return;
		ItemStack show = null;
		for(int i = 0; i < this.carriedLoot.length; i++) {
			ItemStack s = this.carriedLoot[i];
			if(s != null && s.getItem() != null && s.stackSize > 0) {
				show = s;
				break;
			}
		}
		int packed = 0;
		if(show != null) {
			int id = Item.getIdFromItem(show.getItem());
			if(id > 0) {
				packed = (id << 16) | (show.getItemDamage() & 0xFFFF);
			}
		}
		this.dataWatcher.updateObject(DW_CARRIED_DISPLAY, Integer.valueOf(packed));
	}

	public boolean isTrackingTarget(EntityLivingBase entity) {
		return entity != null && this.combatTarget == entity;
	}

	/** 敌方被本海鸥击杀或助攻击杀时记录掉落物位置，供立即拾取并运回主人。 */
	public void notifyEnemyKilledAt(double x, double y, double z) {
		if(this.worldObj == null || this.worldObj.isRemote || !isTamed() || isBabyGull()) return;
		long expire = this.worldObj.getTotalWorldTime() + 260L; // 13 秒拾取窗口
		if(this.recentKillSpots.size() >= 4) {
			this.recentKillSpots.remove(0);
		}
		this.recentKillSpots.add(new double[] { x, y, z, (double) expire });
	}

	private boolean getTraitFlag(int mask) {
		return (this.dataWatcher.getWatchableObjectByte(DW_TRAIT_FLAGS) & mask) != 0;
	}

	private void setTraitFlag(int mask, boolean val) {
		int cur = this.dataWatcher.getWatchableObjectByte(DW_TRAIT_FLAGS) & 0xFF;
		int next = val ? (cur | mask) : (cur & ~mask);
		if(next != cur) {
			this.dataWatcher.updateObject(DW_TRAIT_FLAGS, Byte.valueOf((byte) next));
		}
	}

	public boolean hasCombatBeakTalons() { return getTraitFlag(FLAG_COMBAT_TALONS); }
	public void setHasCombatBeakTalons(boolean v) { setTraitFlag(FLAG_COMBAT_TALONS, v); }

	public boolean isBabyGull() { return getTraitFlag(FLAG_BABY); }
	public void setBabyGull(boolean v) {
		setTraitFlag(FLAG_BABY, v);
		if(v) {
			this.setSize(0.36F, 0.34F);
		} else {
			this.setSize(0.62F, 0.55F);
		}
	}

	public boolean isTamed() { return getTraitFlag(FLAG_TAMED); }
	public boolean isStaying() { return getTraitFlag(FLAG_STAYING); }
	public boolean isInStayMode() { return isStaying() || this.aiState == STATE_STAY_PERCH; }
	public boolean isPatrolGuardMode() { return isTamed() && !isStaying() && this.whistleOrder == ORDER_PATROL; }
	public boolean isShoulderPerched() { return getTraitFlag(FLAG_SHOULDER); }
	public boolean isInLove() { return getTraitFlag(FLAG_IN_LOVE); }

	public int getShoulderSide() {
		return this.dataWatcher.getWatchableObjectByte(DW_SHOULDER_SIDE) & 0xFF;
	}

	public void setShoulderSide(int side) {
		this.dataWatcher.updateObject(DW_SHOULDER_SIDE, Byte.valueOf((byte) side));
		setTraitFlag(FLAG_SHOULDER, side != 0);
		if(side == 0) {
			this.dataWatcher.updateObject(DW_SHOULDER_OWNER, Integer.valueOf(0));
		}
	}

	public int getShoulderOwnerId() {
		return this.dataWatcher.getWatchableObjectInt(DW_SHOULDER_OWNER);
	}

	public void setShoulderOwnerId(int entityId) {
		this.dataWatcher.updateObject(DW_SHOULDER_OWNER, Integer.valueOf(entityId));
	}

	public int getAffinity() {
		return MathHelper.clamp_int(this.dataWatcher.getWatchableObjectByte(DW_AFFINITY) & 0xFF, 0, 100);
	}

	public void setAffinity(int val) {
		int clamped = MathHelper.clamp_int(val, 0, 100);
		this.dataWatcher.updateObject(DW_AFFINITY, Byte.valueOf((byte) clamped));
		refreshAffinityStats();
	}

	public int getHunger() {
		return MathHelper.clamp_int(this.dataWatcher.getWatchableObjectByte(DW_HUNGER) & 0xFF, 0, 100);
	}

	public void setHunger(int val) {
		int clamped = MathHelper.clamp_int(val, 0, 100);
		this.dataWatcher.updateObject(DW_HUNGER, Byte.valueOf((byte) clamped));
	}

	public String getOwnerUUID() {
		return this.ownerUUID;
	}

	public boolean isOwner(EntityPlayer player) {
		return player != null && isTamed() && this.ownerUUID != null
				&& !this.ownerUUID.isEmpty()
				&& this.ownerUUID.equals(player.getUniqueID().toString());
	}

	/** 防御减伤：个体基础防御 5%~28%，驯服后直接提升 +12% 并随亲密度额外成长（上限 72%）。 */
	public float getDefenseReduction() {
		float base = this.baseDefensePct / 100.0F;
		if(!isTamed()) return Math.min(0.35F, base);
		return Math.min(0.72F, base + 0.12F + (getAffinity() / 100.0F) * 0.35F);
	}

	/** 飞行速度倍率：驯服后显著提升（+28%~+42%），并叠加个体速度天赋。 */
	public double getFlightSpeedMult() {
		double base = this.baseSpeedPct / 100.0D;
		if(!isTamed()) return base;
		return base * (1.28D + (getAffinity() / 100.0D) * 0.14D);
	}

	/** 机动性（转向速度与加减速响应）倍率：驯服后显著更灵活（+35%~+50%）。 */
	public double getAgilityMult() {
		double base = this.baseAgilityPct / 100.0D;
		if(!isTamed()) return base;
		return base * (1.35D + (getAffinity() / 100.0D) * 0.15D);
	}

	public float getCombatDamage() {
		if(!isTamed()) return this.baseAttackDmg;
		return this.baseAttackDmg + 1.5F + (getAffinity() * 0.05F);
	}

	public boolean isLethalDeathAllowed() {
		return this.allowLethalDeath;
	}

	/** 拦截外部代码杀或非主人致死后立即恢复至 1 HP 并撤回主人身边。 */
	public void recoverFromLethalBypass() {
		this.dead = false;
		this.deathTime = 0;
		this.isDead = false;
		super.setHealth(1.0F);
		if(this.worldObj != null && !this.worldObj.isRemote) {
			triggerLowHpReturnToOwner(true);
		}
	}

	private void refreshAffinityStats() {
		double baseHp = MathHelper.clamp_int(this.baseMaxHealth, 12, 30);
		double maxHp = isTamed() ? (baseHp + 6.0D + (getAffinity() / 100.0D) * 14.0D) : baseHp;
		double prevMax = this.getEntityAttribute(SharedMonsterAttributes.maxHealth).getBaseValue();
		if(Math.abs(prevMax - maxHp) > 0.05D) {
			this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(maxHp);
			if(this.getHealth() > (float) maxHp) {
				super.setHealth((float) maxHp);
			} else if(maxHp > prevMax) {
				this.heal((float) (maxHp - prevMax));
			}
		}
	}

	public int getRecallGen() {
		return this.recallGen;
	}

	public void setRecallGen(int gen) {
		this.recallGen = gen;
	}

	public void schedulePostTeleportResync() {
		if(!this.worldObj.isRemote) {
			this.postTeleportResyncTicks = 12;
		}
	}

	private static Field destroyedItemsNetCacheField = null;
	private static boolean destroyedItemsNetCacheLookedUp = false;

	/**
	 * 从所有在线玩家的 {@code EntityPlayerMP.destroyedItemsNetCache} 中移除指定实体 ID。
	 * <p>1.7.10 的 {@code EntityTrackerEntry.tryStartWachingThis} 发完 {@code S0FPacketSpawnMob} 后
	 * 不会自动清理 {@code destroyedItemsNetCache}；如果同一 tick（或传送前后）曾把实体加入销毁队列，
	 * 下一 tick {@code EntityPlayerMP.onUpdate} 会补发延迟的 {@code S13PacketDestroyEntities}，
	 * 把客户端刚刷出的海鸥直接删掉，导致主人和附近好友完全看不见（直到重新登录才会重发）。</p>
	 */
	@SuppressWarnings("rawtypes")
	private static void purgeFromDestroyedNetCache(WorldServer ws, int entityId) {
		if(ws == null || ws.playerEntities == null || ws.playerEntities.isEmpty()) return;
		if(!destroyedItemsNetCacheLookedUp) {
			destroyedItemsNetCacheLookedUp = true;
			try {
				destroyedItemsNetCacheField = ReflectionHelper.findField(
						EntityPlayerMP.class, "destroyedItemsNetCache", "field_71130_g");
				destroyedItemsNetCacheField.setAccessible(true);
			} catch(Throwable ignored) {
				destroyedItemsNetCacheField = null;
			}
		}
		if(destroyedItemsNetCacheField == null) return;
		Integer boxed = Integer.valueOf(entityId);
		for(int i = 0; i < ws.playerEntities.size(); i++) {
			Object o = ws.playerEntities.get(i);
			if(!(o instanceof EntityPlayerMP)) continue;
			try {
				Object listObj = destroyedItemsNetCacheField.get(o);
				if(listObj instanceof List) {
					List cache = (List) listObj;
					while(cache.remove(boxed)) {
						// 清除全部重复延迟销毁条目
					}
				}
			} catch(Throwable ignored) {}
		}
	}

	/** 立即刷新区块归属并按严格 TCP 顺序同步 EntityTracker（先立即 S13 → 清延迟销毁队列 → 再发 S0F），避免任何玩家客户端隐身。 */
	private void refreshEntityTracker() {
		if(this.worldObj == null || this.worldObj.isRemote || this.isDead) return;
		if(!(this.worldObj instanceof WorldServer)) return;
		WorldServer ws = (WorldServer) this.worldObj;
		int ncx = MathHelper.floor_double(this.posX) >> 4;
		int ncy = MathHelper.clamp_int(MathHelper.floor_double(this.posY) >> 4, 0, 15);
		int ncz = MathHelper.floor_double(this.posZ) >> 4;
		if(!this.addedToChunk || this.chunkCoordX != ncx || this.chunkCoordY != ncy || this.chunkCoordZ != ncz) {
			if(this.addedToChunk && ws.theChunkProviderServer.chunkExists(this.chunkCoordX, this.chunkCoordZ)) {
				Chunk oldChunk = ws.getChunkFromChunkCoords(this.chunkCoordX, this.chunkCoordZ);
				if(oldChunk != null) oldChunk.removeEntityAtIndex(this, this.chunkCoordY);
			}
			if(ws.theChunkProviderServer.chunkExists(ncx, ncz)) {
				Chunk newChunk = ws.getChunkFromChunkCoords(ncx, ncz);
				if(newChunk != null) {
					this.addedToChunk = true;
					newChunk.addEntity(this);
				}
			} else {
				this.addedToChunk = false;
			}
		}
		EntityTracker tracker = ws.getEntityTracker();
		if(tracker == null) return;

		EntityTrackerEntry entry = null;
		try {
			entry = TrackerUtil.getTrackerEntry(ws, this.getEntityId());
		} catch(Throwable ignored) {}

		if(entry == null) {
			purgeFromDestroyedNetCache(ws, this.getEntityId());
			tracker.addEntityToTracker(this);
			return;
		}

		// 不调用 removeEntityFromAllTrackingPlayers（它会往 destroyedItemsNetCache 塞延迟销毁包）；
		// 改为当场直发 S13 清旧副本，再彻底清掉所有玩家的延迟销毁缓存，随后更新坐标并立即重发 S0F 生成包。
		S13PacketDestroyEntities destroyPkt = new S13PacketDestroyEntities(new int[] { this.getEntityId() });
		for(Object o : entry.trackingPlayers) {
			if(o instanceof EntityPlayerMP) {
				EntityPlayerMP mp = (EntityPlayerMP) o;
				if(mp.playerNetServerHandler != null) {
					mp.playerNetServerHandler.sendPacket(destroyPkt);
				}
			}
		}
		entry.trackingPlayers.clear();
		purgeFromDestroyedNetCache(ws, this.getEntityId());

		entry.lastScaledXPosition = this.myEntitySize.multiplyBy32AndRound(this.posX);
		entry.lastScaledYPosition = MathHelper.floor_double(this.posY * 32.0D);
		entry.lastScaledZPosition = this.myEntitySize.multiplyBy32AndRound(this.posZ);
		entry.lastYaw = MathHelper.floor_float(this.rotationYaw * 256.0F / 360.0F);
		entry.lastPitch = MathHelper.floor_float(this.rotationPitch * 256.0F / 360.0F);
		entry.lastHeadMotion = MathHelper.floor_float(this.rotationYawHead * 256.0F / 360.0F);
		entry.playerEntitiesUpdated = false;
		entry.sendEventsToPlayers(ws.playerEntities);
		entry.ticks = 0;
	}

	/** 安全传送至目标点并在跨越 >12 格时立刻+延迟刷新 EntityTracker，确保客户端完整重建并可见。 */
	private void teleportToWithTrackerSync(double tx, double ty, double tz, float yaw) {
		double dx = tx - this.posX;
		double dy = ty - this.posY;
		double dz = tz - this.posZ;
		double jumpSq = dx * dx + dy * dy + dz * dz;
		this.setLocationAndAngles(tx, ty, tz, yaw, 0.0F);
		this.prevPosX = tx;
		this.prevPosY = ty;
		this.prevPosZ = tz;
		this.lastTickPosX = tx;
		this.lastTickPosY = ty;
		this.lastTickPosZ = tz;
		this.motionX = 0.0D;
		this.motionY = 0.0D;
		this.motionZ = 0.0D;
		this.fallDistance = 0.0F;
		if(!this.worldObj.isRemote && jumpSq > 144.0D) {
			refreshEntityTracker();
			this.postTeleportResyncTicks = 12;
		}
	}

	public void onRecalledNearOwner(EntityPlayer owner) {
		setShoulderSide(0);
		setShoulderOwnerId(0);
		this.noClip = false;
		this.hasSafePerch = false;
		this.combatTarget = null;
		this.aiState = STATE_FOLLOWING;
		this.whistleRecallTimeoutTicks = 0;
		this.postTeleportResyncTicks = 12;
		setFlightFlag(1, false);
		setFlightFlag(2, false);
		if(owner != null) {
			this.lastOwnerX = owner.posX;
			this.lastOwnerY = owner.posY;
			this.lastOwnerZ = owner.posZ;
			this.ownerStillTicks = 0;
		}
	}

	/** 停靠在玩家肩头时彻底关闭射线碰撞与实体推挤，避免第一人称下吞掉挖掘/交互点击。 */
	@Override
	public boolean canBeCollidedWith() {
		if(isShoulderPerched()) return false;
		return super.canBeCollidedWith();
	}

	@Override
	public boolean canBePushed() {
		if(isShoulderPerched()) return false;
		return super.canBePushed();
	}

	public void setCombatTarget(EntityLivingBase target) {
		if(!isTamed() || !hasCombatBeakTalons() || isBabyGull() || isStaying()) return;
		if(this.retreatCooldown > 0 || this.getHealth() <= this.getMaxHealth() * 0.30F) return;
		if(target == null || !target.isEntityAlive() || target == this) return;
		if(target instanceof EntityPlayer && isOwner((EntityPlayer) target)) return;
		if(target instanceof EntityAcidPetrel && ((EntityAcidPetrel) target).isTamed()
				&& this.ownerUUID.equals(((EntityAcidPetrel) target).ownerUUID)) {
			return;
		}
		this.combatTarget = target;
		this.ownerStillTicks = 0;
		this.hasSafePerch = false;
		this.hasStayPerch = false;
		this.strikeFollowThroughTicks = 0;
		if(isShoulderPerched()) {
			dismountShoulder();
		}
		this.aiState = STATE_COMBAT_CIRCLE;
		this.combatPhaseTimer = 14;
	}

	// ==================== 玩家宠物上限管理（最多 2 只） ====================

	private static NBTTagList getPlayerPetList(EntityPlayer player) {
		NBTTagCompound ed = player.getEntityData();
		NBTTagCompound persisted = ed.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		if(!ed.hasKey(EntityPlayer.PERSISTED_NBT_TAG)) {
			ed.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
		}
		if(!persisted.hasKey(TAG_PLAYER_PETS, Constants.NBT.TAG_LIST)) {
			persisted.setTag(TAG_PLAYER_PETS, new NBTTagList());
		}
		return persisted.getTagList(TAG_PLAYER_PETS, Constants.NBT.TAG_STRING);
	}

	public static int getPlayerPetCount(World world, EntityPlayer player) {
		if(player == null) return 0;
		NBTTagList list = getPlayerPetList(player);
		// 同步清理已加载世界中已死亡或已失去归属的旧记录
		if(world != null && !world.isRemote && list.tagCount() > 0) {
			String ownerId = player.getUniqueID().toString();
			for(int i = list.tagCount() - 1; i >= 0; i--) {
				String petUid = list.getStringTagAt(i);
				Entity found = findEntityByUUID(world, petUid);
				if(found != null) {
					if(!found.isEntityAlive() || !(found instanceof EntityAcidPetrel)
							|| !ownerId.equals(((EntityAcidPetrel) found).ownerUUID)) {
						list.removeTag(i);
					}
				}
			}
		}
		return list.tagCount();
	}

	private static void addPlayerPetRecord(EntityPlayer player, String petUUID) {
		if(player == null || petUUID == null || petUUID.isEmpty()) return;
		NBTTagList list = getPlayerPetList(player);
		for(int i = 0; i < list.tagCount(); i++) {
			if(petUUID.equals(list.getStringTagAt(i))) return;
		}
		list.appendTag(new NBTTagString(petUUID));
	}

	private static void removePlayerPetRecord(EntityPlayer player, String petUUID) {
		if(player == null || petUUID == null || petUUID.isEmpty()) return;
		NBTTagList list = getPlayerPetList(player);
		for(int i = list.tagCount() - 1; i >= 0; i--) {
			if(petUUID.equals(list.getStringTagAt(i))) {
				list.removeTag(i);
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static Entity findEntityByUUID(World world, String uuidStr) {
		if(world == null || uuidStr == null || uuidStr.isEmpty() || world.loadedEntityList == null) return null;
		List<Entity> all = world.loadedEntityList;
		for(int i = 0; i < all.size(); i++) {
			Entity e = all.get(i);
			if(e != null && uuidStr.equals(e.getUniqueID().toString())) {
				return e;
			}
		}
		return null;
	}

	public EntityPlayer getOwnerPlayer() {
		if(!isTamed() || this.ownerUUID == null || this.ownerUUID.isEmpty() || this.worldObj == null) return null;
		try {
			UUID uid = UUID.fromString(this.ownerUUID);
			return this.worldObj.func_152378_a(uid);
		} catch(Throwable ignored) {
			return null;
		}
	}

	public void clearPetOwnership(boolean notifyOwner) {
		EntityPlayer prevOwner = getOwnerPlayer();
		String selfUid = this.getUniqueID().toString();
		if(prevOwner != null) {
			removePlayerPetRecord(prevOwner, selfUid);
			if(notifyOwner && !this.worldObj.isRemote) {
				ChatComponentTranslation msg = new ChatComponentTranslation("mnga.gull.breed_lost_pet");
				msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
				prevOwner.addChatComponentMessage(msg);
			}
		}
		dismountShoulder();
		this.ownerUUID = "";
		this.ownerName = "";
		this.tameAttempts = 0;
		this.combatTarget = null;
		setTraitFlag(FLAG_TAMED, false);
		setTraitFlag(FLAG_STAYING, false);
		setAffinity(0);
		this.aiState = STATE_SOARING;
		this.stateTimer = 140;
	}

	// ==================== 交互：喂硫磺驯服 / 喂食回饥饿 / 高级粮繁殖 / Shift+右键查看 / 原地停留 ====================

	public static boolean isSulfurItem(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		if(com.hbm.items.ModItems.sulfur != null && stack.getItem() == com.hbm.items.ModItems.sulfur) return true;
		int[] ids = OreDictionary.getOreIDs(stack);
		for(int id : ids) {
			String name = OreDictionary.getOreName(id);
			if("dustSulfur".equals(name) || "sulfur".equals(name)) return true;
		}
		return false;
	}

	public static boolean isFishItem(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		Item it = stack.getItem();
		if(it == Items.fish || it == Items.cooked_fished) return true;
		if(ModItems.acid_fish_raw != null && it == ModItems.acid_fish_raw) return true;
		if(ModItems.acid_fish_cooked != null && it == ModItems.acid_fish_cooked) return true;
		return false;
	}

	public static boolean isFavoriteFood(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		if(isSulfurItem(stack) || isFishItem(stack)) return true;
		return ModItems.gull_premium_feed != null && stack.getItem() == ModItems.gull_premium_feed;
	}

	@Override
	protected boolean interact(EntityPlayer player) {
		if(player == null) return false;
		ItemStack held = player.getCurrentEquippedItem();

		// 手持「海鸥口哨」右键时不触发海鸥的停留/跟随切换，直接交由口哨物品执行吹哨逻辑（防误把停留海鸥切回跟随并喊走）
		if(held != null && ModItems.gull_whistle != null && held.getItem() == ModItems.gull_whistle) {
			return false;
		}

		// 1. 高级海鸥粮食：同时对准两只成年海鸥触发繁殖
		if(held != null && ModItems.gull_premium_feed != null && held.getItem() == ModItems.gull_premium_feed) {
			if(this.worldObj.isRemote) return true;
			if(isBabyGull()) {
				sendChat(player, EnumChatFormatting.GRAY, "mnga.gull.baby_cannot_breed");
				return true;
			}
			if(this.breedingCooldown > 0) {
				sendChat(player, EnumChatFormatting.GRAY, "mnga.gull.breed_cooldown");
				return true;
			}
			if(this.inLoveTicks > 0) {
				return true;
			}

			consumeItemReturnBowl(player, held);
			this.inLoveTicks = 600; // 30 秒求偶窗口
			setTraitFlag(FLAG_IN_LOVE, true);
			this.worldObj.setEntityState(this, (byte) 18); // 繁殖爱心粒子
			this.worldObj.playSoundAtEntity(this, "random.eat", 0.65F, 1.35F);

			// 立即寻找附近 14 格内同样处于求偶态的另一只成年海鸥
			EntityAcidPetrel partner = findNearbyLovePartner(14.0D);
			if(partner != null) {
				this.breedMate = partner;
				partner.breedMate = this;
				if(this.isShoulderPerched()) this.dismountShoulder();
				if(partner.isShoulderPerched()) partner.dismountShoulder();
				this.aiState = STATE_BREEDING;
				partner.aiState = STATE_BREEDING;
				this.stateTimer = 260;
				partner.stateTimer = 260;
			} else {
				sendChat(player, EnumChatFormatting.LIGHT_PURPLE, "mnga.gull.love_wait");
			}
			return true;
		}

		// 2. 喂食硫磺或鱼肉（最爱鱼肉：驯服率/亲密度/回血更高，触发欢快扑翅互动）
		boolean feedingFish = isFishItem(held);
		if(isSulfurItem(held) || feedingFish) {
			if(this.worldObj.isRemote) return true;

			if(!isTamed()) {
				if(isBabyGull()) {
					sendChat(player, EnumChatFormatting.GRAY, "mnga.gull.baby_cannot_tame");
					return true;
				}
				if(getPlayerPetCount(this.worldObj, player) >= MAX_PETS_PER_PLAYER) {
					sendChat(player, EnumChatFormatting.YELLOW, "mnga.gull.max_pets", Integer.valueOf(MAX_PETS_PER_PLAYER));
					return true;
				}
				consumeOne(player, held);
				this.tameAttempts++;
				this.worldObj.playSoundAtEntity(this, "random.eat", 0.65F, feedingFish ? 1.55F : 1.40F);

				int chance = feedingFish ? 42 : 27;
				if(this.tameAttempts >= 6 || this.rand.nextInt(100) < chance) {
					// 驯服成功！冒爱心并绑定唯一主人
					this.ownerUUID = player.getUniqueID().toString();
					this.ownerName = player.getCommandSenderName();
					setTraitFlag(FLAG_TAMED, true);
					setTraitFlag(FLAG_STAYING, false);
					setHunger(feedingFish ? 100 : 85);
					setAffinity(feedingFish ? 18 : 10);
					addPlayerPetRecord(player, this.getUniqueID().toString());
					this.whistleOrder = ORDER_SHOULDER;
					this.aiState = STATE_APPROACHING_SHOULDER;
					this.worldObj.setEntityState(this, (byte) 7); // 驯服爱心
					this.worldObj.setEntityState(this, (byte) 19); // 开心扑翅
					this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.55F, 1.80F);
					sendChat(player, EnumChatFormatting.GREEN, "mnga.gull.tamed");
				} else {
					this.worldObj.setEntityState(this, (byte) 6); // 尚未完全信任粒子
				}
				return true;
			}

			// 已驯服：主人喂食可同时培养亲密度；主人离线或不在附近时，允许其他玩家代为喂食恢复饱食与生命
			boolean ownerFeeding = isOwner(player);
			if(!ownerFeeding) {
				EntityPlayer curOwner = getOwnerPlayer();
				boolean ownerAbsent = (curOwner == null || !curOwner.isEntityAlive()
						|| this.getDistanceSqToEntity(curOwner) > 1024.0D);
				if(!ownerAbsent) {
					sendChat(player, EnumChatFormatting.RED, "mnga.gull.not_owner");
					return true;
				}
			}
			consumeOne(player, held);
			int oldHunger = getHunger();
			setHunger(oldHunger + (feedingFish ? 40 : 25));
			this.heal(feedingFish ? 8.0F : 4.0F);
			if(ownerFeeding) {
				if(oldHunger < 80) {
					setAffinity(getAffinity() + (feedingFish ? 10 : 6));
				} else if(this.feedAffinityCooldown <= 0) {
					setAffinity(getAffinity() + (feedingFish ? 4 : 2));
					this.feedAffinityCooldown = 200; // 10 秒防刷冷却
				}
			} else {
				sendChat(player, EnumChatFormatting.GREEN, "mnga.gull.care_fed");
			}
			this.stayHoverIdleTicks = 0;
			this.worldObj.setEntityState(this, (byte) 7);
			this.worldObj.setEntityState(this, (byte) 19);
			this.worldObj.playSoundAtEntity(this, "random.eat", 0.65F, feedingFish ? 1.55F : 1.45F);
			if(feedingFish) {
				this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.45F, 1.90F);
			}
			return true;
		}

		// 3. 普通右键（或潜行+右键）均直接查看海鸥详细信息；不再允许徒手切换停留/跟随，统一由「海鸥口哨」控制！
		if(!this.worldObj.isRemote) {
			sendGullInspection(player);
		}
		return true;
	}

	private void sendGullInspection(EntityPlayer player) {
		ChatComponentTranslation colorComp = new ChatComponentTranslation("mnga.gull.color." + getColorVariant());
		ChatComponentTranslation morphComp = new ChatComponentTranslation("mnga.gull.morph." + getMorphType());
		ChatComponentTranslation talonComp = new ChatComponentTranslation(
				hasCombatBeakTalons() ? "mnga.gull.talon.yes" : "mnga.gull.talon.no");

		sendChat(player, EnumChatFormatting.GOLD, "mnga.gull.info.header", colorComp, morphComp, talonComp);

		if(isBabyGull()) {
			sendChat(player, EnumChatFormatting.LIGHT_PURPLE, "mnga.gull.info.baby");
		} else if(isTamed()) {
			String stateKey;
			EntityPlayer curOwner = getOwnerPlayer();
			if(curOwner == null || !curOwner.isEntityAlive()) stateKey = "mnga.gull.state.offline_wait";
			else if(isShoulderPerched()) stateKey = "mnga.gull.state.shoulder";
			else if(isStaying() || this.whistleOrder == ORDER_STAY) stateKey = "mnga.gull.state.stay";
			else if(this.whistleOrder == ORDER_PATROL) stateKey = "mnga.gull.state.patrol";
			else if(this.whistleOrder == ORDER_ATTACK) stateKey = "mnga.gull.state.attack";
			else if(this.whistleOrder == ORDER_LOOT) stateKey = "mnga.gull.state.loot";
			else stateKey = "mnga.gull.state.shoulder";
			ChatComponentTranslation stComp = new ChatComponentTranslation(stateKey);
			sendChat(player, EnumChatFormatting.AQUA, "mnga.gull.info.owner",
					(this.ownerName != null && !this.ownerName.isEmpty()) ? this.ownerName : "?", stComp);
		} else {
			sendChat(player, EnumChatFormatting.GRAY, "mnga.gull.info.wild");
		}

		int hp = Math.round(this.getHealth());
		int maxHp = Math.round(this.getMaxHealth());
		String atkStr = String.format(java.util.Locale.ROOT, "%.1f", Float.valueOf(getCombatDamage()));
		int defPct = Math.round(getDefenseReduction() * 100.0F);
		int agiPct = (int) Math.round(((getFlightSpeedMult() + getAgilityMult()) * 0.5D) * 100.0D);
		sendChat(player, EnumChatFormatting.GREEN, "mnga.gull.info.stats",
				Integer.valueOf(hp), Integer.valueOf(maxHp), atkStr, Integer.valueOf(defPct), Integer.valueOf(agiPct));

		net.minecraft.util.IChatComponent effComp = buildAttackEffectsComponent();
		int effCount = getAttackEffectCount();
		if(isTamed()) {
			int aff = getAffinity();
			int hun = getHunger();
			EnumChatFormatting hunCol = (hun < 40) ? EnumChatFormatting.RED
					: (effCount >= 3 ? EnumChatFormatting.LIGHT_PURPLE
					: (effCount == 2 ? EnumChatFormatting.GOLD : EnumChatFormatting.YELLOW));
			sendChat(player, hunCol, "mnga.gull.info.bond", effComp, Integer.valueOf(aff), Integer.valueOf(hun));
			if(hun < 40) {
				sendChat(player, EnumChatFormatting.RED, "mnga.gull.info.hungry_tip");
			}
			if(isLowHpResting()) {
				sendChat(player, EnumChatFormatting.RED, "mnga.gull.info.low_hp_tip");
			}
		} else {
			EnumChatFormatting effCol = (effCount >= 3) ? EnumChatFormatting.LIGHT_PURPLE
					: (effCount == 2 ? EnumChatFormatting.GOLD : EnumChatFormatting.YELLOW);
			sendChat(player, effCol, "mnga.gull.info.effect_only", effComp);
		}
	}

	/** 构造服务端/客户端语言一致的多特性文本组件（例如 "酸毒(中毒) + 汲血(吸血)"）。 */
	private net.minecraft.util.IChatComponent buildAttackEffectsComponent() {
		int mask = getAttackEffectMask();
		if(mask == 0) {
			return new ChatComponentTranslation("mnga.gull.effect.0");
		}
		net.minecraft.util.ChatComponentText root = new net.minecraft.util.ChatComponentText("");
		boolean first = true;
		for(int id = 1; id <= EFFECT_TYPE_COUNT; id++) {
			if((mask & effectBit(id)) == 0) continue;
			if(!first) root.appendText(" + ");
			root.appendSibling(new ChatComponentTranslation("mnga.gull.effect." + id));
			first = false;
		}
		return root;
	}

	private static void consumeOne(EntityPlayer player, ItemStack stack) {
		if(player.capabilities.isCreativeMode) return;
		stack.stackSize--;
		if(stack.stackSize <= 0) {
			player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
		}
		player.inventory.markDirty();
	}

	private static void consumeItemReturnBowl(EntityPlayer player, ItemStack stack) {
		if(player.capabilities.isCreativeMode) return;
		stack.stackSize--;
		if(stack.stackSize <= 0) {
			player.inventory.setInventorySlotContents(player.inventory.currentItem, new ItemStack(Items.bowl, 1));
		} else {
			ItemStack bowl = new ItemStack(Items.bowl, 1);
			if(!player.inventory.addItemStackToInventory(bowl)) {
				player.dropPlayerItemWithRandomChoice(bowl, false);
			}
		}
		player.inventory.markDirty();
	}

	private static void sendChat(EntityPlayer player, EnumChatFormatting color, String key, Object... args) {
		ChatComponentTranslation msg = new ChatComponentTranslation(key, args);
		msg.getChatStyle().setColor(color);
		player.addChatComponentMessage(msg);
	}

	@Override
	public void handleHealthUpdate(byte state) {
		if(this.worldObj.isRemote) {
			if(state == 7 || state == 18) {
				String pName = (state == 18) ? "happyVillager" : "heart";
				for(int i = 0; i < 8; i++) {
					this.worldObj.spawnParticle(pName,
							this.posX + (this.rand.nextDouble() - 0.5D) * 0.9D,
							this.posY + 0.45D + this.rand.nextDouble() * 0.5D,
							this.posZ + (this.rand.nextDouble() - 0.5D) * 0.9D,
							0.0D, 0.06D, 0.0D);
				}
				if(state == 18) {
					this.worldObj.spawnParticle("heart", this.posX, this.posY + 0.7D, this.posZ, 0.0D, 0.08D, 0.0D);
				}
				return;
			}
			if(state == 6) {
				for(int i = 0; i < 5; i++) {
					this.worldObj.spawnParticle("smoke",
							this.posX + (this.rand.nextDouble() - 0.5D) * 0.6D,
							this.posY + 0.4D + this.rand.nextDouble() * 0.4D,
							this.posZ + (this.rand.nextDouble() - 0.5D) * 0.6D,
							0.0D, 0.04D, 0.0D);
				}
				return;
			}
			if(state == 19) {
				this.happyAnimTicks = 28;
				this.worldObj.spawnParticle("note",
						this.posX, this.posY + 0.65D, this.posZ,
						0.55D + this.rand.nextDouble() * 0.3D, 0.0D, 0.0D);
				return;
			}
			if(state >= 20 && state <= 28) {
				String p;
				switch(state) {
				case 20: p = "slime"; break;
				case 21: p = "snowshovel"; break;
				case 22: p = "magicCrit"; break;
				case 23: p = "largesmoke"; break;
				case 24: p = "witchMagic"; break;
				case 25: p = "flame"; break;
				case 26: p = "explode"; break;
				case 27: p = "heart"; break;
				default: p = "crit"; break;
				}
				for(int i = 0; i < 7; i++) {
					this.worldObj.spawnParticle(p,
							this.posX + (this.rand.nextDouble() - 0.5D) * 0.8D,
							this.posY + 0.3D + this.rand.nextDouble() * 0.5D,
							this.posZ + (this.rand.nextDouble() - 0.5D) * 0.8D,
							(this.rand.nextDouble() - 0.5D) * 0.12D, 0.04D, (this.rand.nextDouble() - 0.5D) * 0.12D);
				}
				return;
			}
		}
		super.handleHealthUpdate(state);
	}

	// ==================== 受击防御、死亡与掉落 ====================

	@Override
	protected float getFlapSpeed() {
		return getMorphType() == MORPH_BROADWING ? 0.36F : 0.44F;
	}

	@Override
	protected boolean shouldAvoidLiquidSurface() {
		if(isPerched() || isShoulderPerched()) return false;
		// 正在飞向坐在气垫船/船上的主人肩头时，关闭液面强弹升，避免临近船边被不断弹飞无法落肩
		if(this.aiState == STATE_APPROACHING_SHOULDER) {
			EntityPlayer owner = getOwnerPlayer();
			if(owner != null && owner.ridingEntity != null) return false;
		}
		return true;
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		boolean fromOwner = false;
		if(source != null) {
			Entity src = source.getEntity();
			fromOwner = (src instanceof EntityPlayer && isOwner((EntityPlayer) src));
			if(isShoulderPerched() && fromOwner) {
				return false;
			}
			if(!fromOwner && !Float.isNaN(amount) && !Float.isInfinite(amount)) {
				amount *= (1.0F - getDefenseReduction());
			}
		}

		// 驯服的酸海鸥只能被主人本人打死；其他任何生物、玩家或代码杀/绝对伤害最多压到 1 HP，绝不致死，没血立刻回主人身边！
		if(isTamed() && !fromOwner) {
			float curHp = this.getHealth();
			boolean wouldBeLethal = Float.isNaN(amount) || Float.isInfinite(amount) || amount >= curHp - 0.01F;
			if(curHp <= 1.0F) {
				if(!this.worldObj.isRemote) {
					triggerLowHpReturnToOwner(true);
				}
				return false;
			}
			if(wouldBeLethal) {
				float clamped = Math.max(0.0F, curHp - 1.0F);
				boolean hit = super.attackEntityFrom(source, clamped);
				if(!this.worldObj.isRemote) {
					if(this.getHealth() < 1.0F) super.setHealth(1.0F);
					triggerLowHpReturnToOwner(true);
				}
				return hit;
			}
		}

		boolean prevAllow = this.allowLethalDeath;
		if(isTamed() && fromOwner) {
			this.allowLethalDeath = true;
		}
		boolean hit = super.attackEntityFrom(source, amount);
		if(isTamed() && fromOwner && this.getHealth() > 0.0F) {
			this.allowLethalDeath = prevAllow;
		}

		if(hit && !this.worldObj.isRemote) {
			if(isTamed() && !fromOwner && this.getHealth() <= Math.max(2.0F, this.getMaxHealth() * 0.30F)) {
				// 血量过低：立即撤离战斗并自动返回主人肩头/身边
				triggerLowHpReturnToOwner(this.getHealth() <= 1.5F);
				return hit;
			}
			if(isShoulderPerched()) {
				dismountShoulder();
			}
			Entity src = source != null ? source.getEntity() : null;
			if(isTamed() && hasCombatBeakTalons() && !isBabyGull() && src instanceof EntityLivingBase) {
				if(!(src instanceof EntityPlayer && isOwner((EntityPlayer) src))) {
					setCombatTarget((EntityLivingBase) src);
					return hit;
				}
			}
			if(!isTamed() || !isStaying()) {
				takeOffFrightened();
			}
		}
		return hit;
	}

	@Override
	protected void damageEntity(DamageSource source, float amount) {
		if(isTamed() && !this.allowLethalDeath) {
			float curHp = this.getHealth();
			if(Float.isNaN(amount) || Float.isInfinite(amount) || curHp - amount < 1.0F) {
				super.setHealth(1.0F);
				if(this.worldObj != null && !this.worldObj.isRemote) {
					triggerLowHpReturnToOwner(true);
				}
				return;
			}
		}
		super.damageEntity(source, amount);
		if(isTamed() && !this.allowLethalDeath && this.getHealth() < 1.0F) {
			super.setHealth(1.0F);
			if(this.worldObj != null && !this.worldObj.isRemote) {
				triggerLowHpReturnToOwner(true);
			}
		}
	}

	@Override
	public void setHealth(float hp) {
		if(isTamed() && !this.allowLethalDeath && (Float.isNaN(hp) || hp <= 0.0F)) {
			super.setHealth(1.0F);
			if(this.worldObj != null && !this.worldObj.isRemote) {
				triggerLowHpReturnToOwner(true);
			}
			return;
		}
		super.setHealth(hp);
	}

	@Override
	public void setDead() {
		if(this.worldObj != null && !this.worldObj.isRemote && isTamed() && !this.allowLethalDeath && !this.parkingForUnload) {
			EntityPlayer owner = getOwnerPlayer();
			if(owner != null && owner.isEntityAlive()) {
				this.isDead = false;
				this.dead = false;
				this.deathTime = 0;
				if(this.getHealth() < 1.0F) super.setHealth(1.0F);
				triggerLowHpReturnToOwner(true);
				return;
			}
		}
		super.setDead();
	}

	/** 是否处于低血量休整态（血量 ≤ 30% 或低血撤退冷却中且血量 < 50%），需喂食硫磺/生酸鱼回血后才可响应出击/巡逻/捡物指令。 */
	public boolean isLowHpResting() {
		float max = Math.max(1.0F, this.getMaxHealth());
		float hp = this.getHealth();
		return hp <= Math.max(2.0F, max * 0.30F)
				|| (this.retreatCooldown > 0 && hp < max * 0.50F);
	}

	/** 血量过低或触发非主人致死/代码杀时，强制撤出战斗并立刻返回主人身上休整。 */
	public void triggerLowHpReturnToOwner(boolean urgent) {
		boolean freshRetreat = (this.retreatCooldown <= 0);
		this.combatTarget = null;
		this.strikeFollowThroughTicks = 0;
		this.peckAnimTicks = 0;
		setFlightFlag(4, false);
		this.retreatCooldown = urgent ? 260 : 220;
		if(urgent) {
			this.clearActivePotions();
			this.extinguish();
			this.hurtResistantTime = Math.max(this.hurtResistantTime, 40);
		}
		EntityPlayer owner = getOwnerPlayer();
		if(owner == null || !owner.isEntityAlive()) return;
		if(freshRetreat) {
			sendChat(owner, EnumChatFormatting.YELLOW, "mnga.gull.low_hp_retreat");
		}

		if(!isOwnerInLiquid(owner) && !owner.isSprinting()) {
			int side = pickAvailableShoulderSide(owner);
			if(side != 0) {
				double distSq = this.getDistanceSqToEntity(owner);
				if(urgent && distSq > 196.0D) {
					// 距离超过 14 格先瞬移至主人身旁 3~5 格空域，再流畅飞上肩头，不生硬瞬移贴脸
					double[] arrive = findSafeArrivalSpotNear(this.worldObj, owner);
					if(arrive != null) {
						teleportToWithTrackerSync(arrive[0], arrive[1], arrive[2], owner.rotationYaw);
					}
				}
				this.ownerStillTicks = 120;
				this.aiState = STATE_APPROACHING_SHOULDER;
				return;
			}
		}
		if(urgent) {
			double[] arrive = findSafeArrivalSpotNear(this.worldObj, owner);
			if(arrive != null) {
				teleportToWithTrackerSync(arrive[0], arrive[1], arrive[2], owner.rotationYaw);
			} else {
				teleportToWithTrackerSync(owner.posX, owner.posY + 1.5D, owner.posZ, owner.rotationYaw);
			}
			this.motionY = 0.12D;
		}
		this.aiState = STATE_FOLLOWING;
	}

	/** 供「海鸥口哨」调用：立即中断盘旋/停留/战斗并高速滑翔返回主人肩头（包含已设为停留的海鸥）。 */
	public boolean callToShoulderByWhistle(EntityPlayer owner) {
		if(owner == null || !isOwner(owner) || isBabyGull() || isShoulderPerched()) return false;
		if(isOwnerInLiquid(owner) || owner.isSprinting() || owner.isPlayerSleeping()) return false;
		int side = pickAvailableShoulderSide(owner);
		if(side == 0) return false;

		setTraitFlag(FLAG_STAYING, false);
		this.whistleOrder = ORDER_SHOULDER;
		this.hasStayPerch = false;
		this.stayHoverPending = false;
		this.stayHoverIdleTicks = 0;
		this.noClip = false;
		this.combatTarget = null;
		this.whistleLootSweepTicks = 0;
		this.fetchTargetItem = null;
		this.strikeFollowThroughTicks = 0;
		this.peckAnimTicks = 0;
		setFlightFlag(1, false);
		setFlightFlag(4, false);
		this.hasSafePerch = false;
		this.targetShoulderSide = side;
		this.ownerStillTicks = 120;
		this.whistleCallTicks = 160; // 8 秒口哨优先返肩窗口，覆盖 5 秒超时直接落肩兜底
		this.whistleRecallActive = true;
		this.whistleRecallTimeoutTicks = 0;
		this.aiState = STATE_APPROACHING_SHOULDER;

		// 若距离超过 36 格，先闪现至主人身旁 4~7 格通透空域再优雅飞落肩头
		if(this.getDistanceSqToEntity(owner) > 1296.0D) {
			double[] arrive = findSafeArrivalSpotNear(this.worldObj, owner);
			if(arrive != null) {
				teleportToWithTrackerSync(arrive[0], arrive[1], arrive[2], owner.rotationYaw);
			}
		}
		this.worldObj.setEntityState(this, (byte) 19);
		this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.45F, 1.85F);
		return true;
	}

	/** 供口哨「原地停留」模式调用：下肩/中止任务并在指定方块或当前位置停留（自动错开已被同伴占用的落点防叠在一起）。 */
	public boolean commandStayByWhistle(EntityPlayer owner, int targetX, int targetY, int targetZ, boolean hasTargetBlock) {
		if(owner == null || !isOwner(owner) || isBabyGull()) return false;
		double[] explicitPt = null;
		int chosenX = targetX, chosenY = targetY, chosenZ = targetZ;
		if(hasTargetBlock) {
			explicitPt = resolveAvailablePerchPoint(targetX, targetY, targetZ);
			if(explicitPt == null) {
				// 该方块已被另一只海鸥占用时，自动在相邻 1~3 格挑选最近空闲平稳落脚点，并肩停靠绝不穿模叠一起
				double bestSq = Double.MAX_VALUE;
				for(int r = 1; r <= 3 && explicitPt == null; r++) {
					for(int dx = -r; dx <= r; dx++) {
						for(int dz = -r; dz <= r; dz++) {
							if(Math.abs(dx) != r && Math.abs(dz) != r) continue;
							for(int dy = 1; dy >= -2; dy--) {
								double[] cand = resolveAvailablePerchPoint(targetX + dx, targetY + dy, targetZ + dz);
								if(cand != null) {
									double dSq = dx * dx + dz * dz + dy * dy * 0.5D;
									if(dSq < bestSq) {
										bestSq = dSq;
										explicitPt = cand;
										chosenX = targetX + dx;
										chosenY = targetY + dy;
										chosenZ = targetZ + dz;
									}
									break;
								}
							}
						}
					}
				}
			}
		}
		enterStayMode(explicitPt);
		this.retreatCooldown = 0;
		if(explicitPt != null) {
			this.stayPerchX = chosenX;
			this.stayPerchY = chosenY;
			this.stayPerchZ = chosenZ;
		}
		this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.38F, 1.65F);
		return true;
	}

	/** 供口哨「盘旋护主」模式调用：从肩头或停留态升空，并锁定持续盘旋护主（不再自动落肩）；低血量休整态拒绝升空以免闪回肩头。 */
	public boolean commandPatrolByWhistle(EntityPlayer owner) {
		if(owner == null || !isOwner(owner) || isBabyGull()) return false;
		if(isLowHpResting()) return false;
		dismountShoulder();
		setTraitFlag(FLAG_STAYING, false);
		this.whistleOrder = ORDER_PATROL;
		this.hasStayPerch = false;
		this.stayHoverPending = false;
		this.stayHoverIdleTicks = 0;
		this.noClip = false;
		this.whistleCallTicks = 0;
		this.whistleRecallActive = false;
		this.whistleRecallTimeoutTicks = 0;
		this.whistleLootSweepTicks = 0;
		this.retreatCooldown = 0;
		this.ownerStillTicks = 0;
		this.aiState = STATE_FOLLOWING;
		setFlightFlag(1, false);
		this.motionY = Math.max(this.motionY, 0.28D);
		this.worldObj.setEntityState(this, (byte) 19);
		this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.45F, 1.90F);
		return true;
	}

	/** 供口哨「定点集火」模式调用：解除停留与停肩，全力俯冲集火目标，击杀并收完掉落物后立即直飞回肩！ */
	public boolean commandAttackByWhistle(EntityPlayer owner, EntityLivingBase target) {
		if(owner == null || !isOwner(owner) || isBabyGull() || !hasCombatBeakTalons()) return false;
		if(isLowHpResting()) return false;
		if(target == null || !target.isEntityAlive() || target == this || target == owner) return false;
		if(target instanceof EntityAcidPetrel && ((EntityAcidPetrel) target).isOwner(owner)) return false;

		dismountShoulder();
		setTraitFlag(FLAG_STAYING, false);
		this.whistleOrder = ORDER_ATTACK;
		this.hasStayPerch = false;
		this.stayHoverPending = false;
		this.stayHoverIdleTicks = 0;
		this.noClip = false;
		this.whistleCallTicks = 0;
		this.whistleRecallActive = false;
		this.whistleRecallTimeoutTicks = 0;
		this.whistleLootSweepTicks = 0;
		this.retreatCooldown = 0;
		setCombatTarget(target);
		this.worldObj.playSoundAtEntity(this, "mob.chicken.hurt", 0.50F, 1.95F);
		return this.combatTarget == target;
	}

	/** 供口哨「搜寻捡物」模式调用：解除停留与停肩，搜寻 24 格内掉落物并交付后立即回肩。 */
	public boolean commandLootSweepByWhistle(EntityPlayer owner) {
		if(owner == null || !isOwner(owner) || isBabyGull()) return false;
		if(isLowHpResting()) return false;
		dismountShoulder();
		setTraitFlag(FLAG_STAYING, false);
		this.whistleOrder = ORDER_LOOT;
		this.hasStayPerch = false;
		this.stayHoverPending = false;
		this.stayHoverIdleTicks = 0;
		this.noClip = false;
		this.whistleCallTicks = 0;
		this.whistleRecallActive = false;
		this.whistleRecallTimeoutTicks = 0;
		this.retreatCooldown = 0;
		this.combatTarget = null;
		this.ownerStillTicks = 0;
		this.whistleLootSweepTicks = 300; // 15 秒拾物巡航窗口
		this.aiState = STATE_FETCH_LOOT;
		setFlightFlag(1, false);
		this.worldObj.setEntityState(this, (byte) 19);
		this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.45F, 1.82F);
		return true;
	}

	private void enterStayMode(double[] explicitPerch) {
		dismountShoulder();
		setTraitFlag(FLAG_STAYING, true);
		this.whistleOrder = ORDER_STAY;
		this.noClip = false;
		this.combatTarget = null;
		this.fetchTargetItem = null;
		this.whistleCallTicks = 0;
		this.whistleRecallActive = false;
		this.whistleRecallTimeoutTicks = 0;
		this.whistleLootSweepTicks = 0;
		this.ownerStillTicks = 0;
		this.targetShoulderSide = 0;
		this.stayHoverIdleTicks = 0;
		this.aiState = STATE_STAY_PERCH;

		if(explicitPerch != null) {
			this.stayPerchCx = explicitPerch[0];
			this.stayPerchTopY = explicitPerch[1];
			this.stayPerchCz = explicitPerch[2];
			this.hasStayPerch = true;
			this.stayHoverPending = false;
			return;
		}

		// 若海鸥已贴近地面/方块（<= 1.6 格）立即稳落；若悬停在空中，先原地悬停等待 10 秒无动静再自动落向地面
		if(findImmediatePerchUnderSelf(2)) {
			this.hasStayPerch = true;
			this.stayHoverPending = false;
		} else {
			this.hasStayPerch = false;
			this.stayHoverPending = true;
			setFlightFlag(1, false);
		}
	}

	private void mountOwnerShoulder(EntityPlayer owner, int side) {
		float bodyYaw = owner.rotationYaw;
		double[] sp = computeShoulderPos(owner, side, bodyYaw, false);
		this.targetShoulderSide = 0;
		this.whistleCallTicks = 0;
		this.whistleRecallActive = false;
		this.whistleRecallTimeoutTicks = 0;
		setShoulderSide(side);
		setShoulderOwnerId(owner.getEntityId());
		this.aiState = STATE_SHOULDER_PERCH;
		this.noClip = true;
		double jdx = sp[0] - this.posX;
		double jdy = sp[1] - this.posY;
		double jdz = sp[2] - this.posZ;
		if(jdx * jdx + jdy * jdy + jdz * jdz > 144.0D) {
			teleportToWithTrackerSync(sp[0], sp[1], sp[2], bodyYaw);
		} else {
			this.setPosition(sp[0], sp[1], sp[2]);
			this.motionX = 0.0D;
			this.motionY = 0.0D;
			this.motionZ = 0.0D;
		}
		this.rotationYaw = bodyYaw;
		this.prevRotationYaw = bodyYaw;
		this.renderYawOffset = bodyYaw;
		this.prevRenderYawOffset = bodyYaw;
		setFlightFlag(1, true);
		setFlightFlag(2, false);
	}

	@Override
	public void onDeath(DamageSource cause) {
		if(isTamed() && !this.allowLethalDeath) {
			recoverFromLethalBypass();
			return;
		}
		super.onDeath(cause);
		if(!this.worldObj.isRemote) {
			for(int i = 0; i < this.carriedLoot.length; i++) {
				if(this.carriedLoot[i] != null && this.carriedLoot[i].stackSize > 0) {
					this.entityDropItem(this.carriedLoot[i].copy(), 0.2F);
					this.carriedLoot[i] = null;
				}
			}
			syncCarriedDisplay();
		}
		if(!this.worldObj.isRemote && isTamed()) {
			EntityPlayer owner = getOwnerPlayer();
			if(owner != null) {
				removePlayerPetRecord(owner, this.getUniqueID().toString());
			}
			EuropaGullRecallData data = EuropaGullRecallData.get(this.worldObj);
			if(data != null) {
				data.clearRecordForDead(this.getUniqueID().toString());
			}
		}
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		if(isBabyGull()) return;
		if(ModItems.acid_feather != null) {
			int count = 1 + this.rand.nextInt(2 + Math.max(0, lootingModifier));
			this.dropItem(ModItems.acid_feather, count);
		}
	}

	@Override
	protected boolean canDespawn() {
		return !isTamed() && !isBabyGull();
	}

	private void takeOffFrightened() {
		dismountShoulder();
		this.aiState = STATE_SOARING;
		setFlightFlag(1, false);
		setFlightFlag(2, false);
		this.stateTimer = 160 + this.rand.nextInt(140);
		this.motionY = 0.44D;
		double ang = this.rand.nextDouble() * Math.PI * 2.0D;
		this.motionX = Math.cos(ang) * 0.44D;
		this.motionZ = Math.sin(ang) * 0.44D;
		this.orbitCenterX = this.posX;
		this.orbitCenterY = Math.max(this.posY + 10.0D, EuropaLostMode.SEA_LEVEL + 13.0D);
		this.orbitCenterZ = this.posZ;
	}

	private void dismountShoulder() {
		if(isShoulderPerched()) {
			setShoulderSide(0);
			setShoulderOwnerId(0);
			this.noClip = false;
			setFlightFlag(1, false);
			this.motionY = 0.28D;
		}
	}

	@Override
	public void onLivingUpdate() {
		if(!this.worldObj.isRemote && this.ticksExisted == 1 && isTamed()) {
			EuropaGullRecallData data = EuropaGullRecallData.get(this.worldObj);
			if(data != null && data.isStaleEntity(this.getUniqueID().toString(), this.recallGen)) {
				this.allowLethalDeath = true;
				this.setDead();
				return;
			}
		}
		if(!this.worldObj.isRemote && this.postTeleportResyncTicks > 0) {
			this.postTeleportResyncTicks--;
			if(this.postTeleportResyncTicks == 0 && !this.isDead && this.isEntityAlive()) {
				refreshEntityTracker();
			}
		}
		super.onLivingUpdate();
		// 客户端实时将停肩海鸥平滑过渡并贴合至主人肩膀外侧正前方，并驱动灵动头部、开心扑翅与驯服细节小动画
		if(this.worldObj.isRemote) {
			if(this.happyAnimTicks > 0) this.happyAnimTicks--;
			tickTamedClientIdleAnimations();
			this.prevShoulderMountBlend = this.shoulderMountBlend;
			if(isShoulderPerched()) {
				int oid = getShoulderOwnerId();
				if(oid > 0) {
					Entity ent = this.worldObj.getEntityByID(oid);
					if(ent instanceof EntityPlayer) {
						EntityPlayer owner = (EntityPlayer) ent;
						float bodyYaw = owner.renderYawOffset;
						double[] sp = computeShoulderPos(owner, getShoulderSide(), bodyYaw, true);
						if(!this.prevClientShoulderPerched) {
							double sx0 = Double.isNaN(this.lastFreeClientX) ? this.posX : this.lastFreeClientX;
							double sy0 = Double.isNaN(this.lastFreeClientY) ? this.posY : this.lastFreeClientY;
							double sz0 = Double.isNaN(this.lastFreeClientZ) ? this.posZ : this.lastFreeClientZ;
							float yaw0 = Double.isNaN(this.lastFreeClientX) ? this.renderYawOffset : this.lastFreeClientYaw;
							double jumpSq = (sx0 - sp[0]) * (sx0 - sp[0])
									+ (sy0 - sp[1]) * (sy0 - sp[1])
									+ (sz0 - sp[2]) * (sz0 - sp[2]);
							if(jumpSq > 36.0D) {
								// 刚加载区块/超远同步时直接贴合，避免跨图飞来
								this.mountStartX = sp[0];
								this.mountStartY = sp[1];
								this.mountStartZ = sp[2];
								this.mountStartYaw = bodyYaw;
								this.shoulderMountBlend = 1.0F;
								this.prevShoulderMountBlend = 1.0F;
							} else {
								this.mountStartX = sx0;
								this.mountStartY = sy0;
								this.mountStartZ = sz0;
								this.mountStartYaw = yaw0;
								this.shoulderMountBlend = 0.0F;
								this.prevShoulderMountBlend = 0.0F;
							}
							this.prevClientShoulderPerched = true;
						} else {
							double mJumpSq = (this.mountStartX - sp[0]) * (this.mountStartX - sp[0])
									+ (this.mountStartY - sp[1]) * (this.mountStartY - sp[1])
									+ (this.mountStartZ - sp[2]) * (this.mountStartZ - sp[2]);
							if(this.shoulderMountBlend < 1.0F && mJumpSq > 36.0D) {
								this.mountStartX = sp[0];
								this.mountStartY = sp[1];
								this.mountStartZ = sp[2];
								this.mountStartYaw = bodyYaw;
								this.shoulderMountBlend = 1.0F;
								this.prevShoulderMountBlend = 1.0F;
							} else {
								this.shoulderMountBlend = Math.min(1.0F, this.shoulderMountBlend + 0.16F);
							}
						}

						this.noClip = true;
						this.prevPosX = sp[0];
						this.prevPosY = sp[1];
						this.prevPosZ = sp[2];
						this.lastTickPosX = sp[0];
						this.lastTickPosY = sp[1];
						this.lastTickPosZ = sp[2];
						this.setPosition(sp[0], sp[1], sp[2]);
						this.rotationYaw = bodyYaw;
						this.prevRotationYaw = bodyYaw;
						this.renderYawOffset = bodyYaw;
						this.prevRenderYawOffset = bodyYaw;
						// 不直接生硬照搬玩家头偏角（防歪脖穿脸），让 ModelAcidPetrel 驱动自然鸟类左顾右盼与歪头动作
						this.rotationYawHead = bodyYaw;
						this.prevRotationYawHead = bodyYaw;
					}
				}
			} else {
				// 离肩后必须立刻恢复客户端碰撞检测，否则停栖重力会让海鸥直接穿透地板沉进地下！
				this.noClip = false;
				this.prevClientShoulderPerched = false;
				this.lastFreeClientX = this.posX;
				this.lastFreeClientY = this.posY;
				this.lastFreeClientZ = this.posZ;
				this.lastFreeClientYaw = this.renderYawOffset;
				this.shoulderMountBlend = Math.max(0.0F, this.shoulderMountBlend - 0.25F);
			}
		}
	}

	/** 供区块卸载监听器调用：跟随中的宠物海鸥在区块卸载时存入跨区块召回队列，稍后瞬移到主人附近飞来。 */
	public void parkForChunkUnload() {
		if(this.worldObj == null || this.worldObj.isRemote) return;
		if(this.parkingForUnload || !isTamed() || isStaying() || !isEntityAlive() || this.isDead) return;
		EntityPlayer owner = getOwnerPlayer();
		// 仅在主人在线且距离较远（超出活跃跟随区）时打包跨区块召回，避免正常停服存档时误拆实体
		if(owner == null || this.getDistanceSqToEntity(owner) < 900.0D) return;
		EuropaGullRecallData data = EuropaGullRecallData.get(this.worldObj);
		if(data != null) {
			this.parkingForUnload = true;
			data.parkFollowingGull(this);
			this.setDead();
		}
	}

	// ==================== 主飞行与行为状态机 ====================

	@Override
	protected void updateFlightBehavior() {
		if(this.feedAffinityCooldown > 0) this.feedAffinityCooldown--;
		if(this.breedingCooldown > 0) this.breedingCooldown--;
		if(this.combatStrikeCooldown > 0) this.combatStrikeCooldown--;
		if(this.combatEvadeCooldown > 0) this.combatEvadeCooldown--;
		if(this.retreatCooldown > 0) this.retreatCooldown--;
		if(this.whistleCallTicks > 0) this.whistleCallTicks--;
		if(this.whistleLootSweepTicks > 0) this.whistleLootSweepTicks--;
		if(this.foodCuriosityCooldown > 0) this.foodCuriosityCooldown--;

		if(this.inLoveTicks > 0) {
			this.inLoveTicks--;
			if(this.inLoveTicks == 0) {
				setTraitFlag(FLAG_IN_LOVE, false);
				this.breedMate = null;
			}
		}

		// 幼鸟自然成长（20 分钟）
		if(isBabyGull()) {
			if(this.growingAge > 0) {
				this.growingAge--;
				if(this.growingAge == 0) {
					setBabyGull(false);
					this.parentAUUID = "";
					this.parentBUUID = "";
				}
			}
			updateBabyBehavior();
			return;
		}

		// 宠物饥饿与自然亲密成长
		if(isTamed()) {
			tickPetNeeds();
		}

		// 停栖时定期自然掉落耐酸羽毛（无需屠杀）
		if(isPerched() && !isShoulderPerched() && ModItems.acid_feather != null) {
			this.featherShedTimer--;
			if(this.featherShedTimer <= 0) {
				this.featherShedTimer = 4800 + this.rand.nextInt(2400);
				this.dropItem(ModItems.acid_feather, 1);
			}
		}

		// 1. 繁殖求偶配对态（最高优先级，允许两只海鸥飞近孵出小海鸥）
		if(this.aiState == STATE_BREEDING) {
			if(updateBreedingBehavior()) return;
		}

		// 1.5 口哨显式下达「搜寻捡物」指令时优先拾取与交付战利品
		if(isTamed() && !isStaying() && (this.whistleOrder == ORDER_LOOT || this.whistleLootSweepTicks > 0)) {
			if(updateLootFetchAndDelivery()) return;
		}

		// 2. 宠物护主智能避伤战斗 AI（严格遵循口哨指令：仅「盘旋护主」或「定点集火」才作战）
		if(isTamed() && hasCombatBeakTalons() && !isStaying()
				&& (this.whistleOrder == ORDER_PATROL || this.whistleOrder == ORDER_ATTACK || this.combatTarget != null)) {
			if(updateSmartCombatAI()) return;
		}

		// 2.5 击杀敌人后的战利品自动拾取与交付（单只最多携 2 种×64 个；有空进背包，满包则暂持至结束后丢在玩家脚底）
		if(isTamed() && !isStaying()) {
			if(updateLootFetchAndDelivery()) return;
		}

		// 2.6 定点集火 / 搜寻捡物 全部完成后（无目标、无残留掉落物、手里已清空），立刻切回「落肩」直接飞回主人肩头，绝不盘旋等待！
		if(isTamed() && !isStaying() && (this.whistleOrder == ORDER_ATTACK || this.whistleOrder == ORDER_LOOT)) {
			if(this.combatTarget == null && !hasCarriedLoot()) {
				this.whistleOrder = ORDER_SHOULDER;
				this.whistleLootSweepTicks = 0;
			}
		}

		// 3. 宠物跟随 / 5 秒停肩 / 原地停留逻辑
		if(isTamed()) {
			updatePetBehavior();
			return;
		}

		// 4. 野生酸海鸥：4 格内非潜行玩家直接惊飞；潜行可安全靠近喂硫磺
		updateWildBehavior();
	}

	private void tickPetNeeds() {
		EntityPlayer owner = getOwnerPlayer();
		boolean ownerOnline = (owner != null && owner.isEntityAlive());

		// 主人离线时暂停饱食度消耗，防止多人服主人下线过夜导致宠物饿空；在线时正常消耗
		if(ownerOnline) {
			this.hungerTickCounter++;
			int hungerInterval = (this.combatTarget != null) ? 300 : 600;
			if(this.hungerTickCounter >= hungerInterval) {
				this.hungerTickCounter = 0;
				int h = getHunger();
				if(h > 0) setHunger(h - 1);
			}
		}
		if(getHunger() < 40 && (this.ticksExisted % 200) == 0) {
			this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.22F, 1.55F);
		} else if(getHunger() >= 40) {
			// 饱食状态下自然缓回血（主人离线时被其他玩家代喂后同样能稳定回血）
			if((this.ticksExisted % 100) == 0 && this.getHealth() < this.getMaxHealth()) {
				this.heal(1.0F);
			}
			if(ownerOnline && this.getDistanceSqToEntity(owner) < 256.0D) {
				this.bondTickCounter++;
				if(this.bondTickCounter >= 2400) {
					this.bondTickCounter = 0;
					setAffinity(getAffinity() + 1);
				}
			}
		}

		// 停靠在主人肩头且受伤（尤其低血量休整态）时，每 1.5 秒自动从主人背包里啄食 1 个硫磺回血
		if(ownerOnline && isShoulderPerched()
				&& (this.getHealth() < this.getMaxHealth() - 0.5F)
				&& (((this.ticksExisted + this.getEntityId()) % 30) == 0)) {
			tryAutoEatOwnerSulfur(owner);
		}
	}

	/** 停肩休整时自动寻找并消耗主人背包里的 1 个硫磺回血（+4 HP，+25 饱食）。 */
	private boolean tryAutoEatOwnerSulfur(EntityPlayer owner) {
		if(owner == null || owner.inventory == null || owner.inventory.mainInventory == null) return false;
		ItemStack[] inv = owner.inventory.mainInventory;
		for(int i = 0; i < inv.length; i++) {
			ItemStack st = inv[i];
			if(st != null && st.stackSize > 0 && isSulfurItem(st)) {
				if(!owner.capabilities.isCreativeMode) {
					st.stackSize--;
					if(st.stackSize <= 0) {
						inv[i] = null;
					}
					owner.inventory.markDirty();
					if(owner.inventoryContainer != null) {
						owner.inventoryContainer.detectAndSendChanges();
					}
				}
				this.heal(4.0F);
				setHunger(getHunger() + 25);
				if(!isLowHpResting()) {
					this.retreatCooldown = 0;
				}
				this.worldObj.playSoundAtEntity(this, "random.eat", 0.55F, 1.48F);
				this.worldObj.setEntityState(this, (byte) 19);
				return true;
			}
		}
		return false;
	}

	// ---- 幼鸟逻辑：严格只跟随父母 ----

	private void updateBabyBehavior() {
		Entity parent = findEntityByUUID(this.worldObj, this.parentAUUID);
		if(!(parent instanceof EntityAcidPetrel) || !parent.isEntityAlive()) {
			parent = findEntityByUUID(this.worldObj, this.parentBUUID);
		}
		if(!(parent instanceof EntityAcidPetrel) || !parent.isEntityAlive()) {
			// 父母失联时在原地低空盘旋
			updateWildBehavior();
			return;
		}

		EntityAcidPetrel mom = (EntityAcidPetrel) parent;
		double distSq = this.getDistanceSqToEntity(mom);

		if(mom.isPerched() && !mom.isShoulderPerched()) {
			if(distSq < 3.6D && this.onGround) {
				setFlightFlag(1, true);
				setFlightFlag(2, false);
				faceDirection(mom.posX - this.posX, mom.posZ - this.posZ, 12.0F);
				return;
			}
			setFlightFlag(1, false);
			setFlightFlag(2, false);
			double offX = Math.cos(this.getEntityId() * 1.7D) * 1.1D;
			double offZ = Math.sin(this.getEntityId() * 1.7D) * 1.1D;
			steerFlyToward(mom.posX + offX, mom.posY + 0.15D, mom.posZ + offZ, 0.28D, 0.24D);
			return;
		}

		setFlightFlag(1, false);
		setFlightFlag(2, false);
		if(distSq > 625.0D) {
			this.setPosition(mom.posX, mom.posY + 1.0D, mom.posZ);
		} else {
			double ang = (this.ticksExisted * 0.08D) + this.getEntityId();
			double tx = mom.posX + Math.cos(ang) * 2.2D;
			double ty = mom.posY + 0.6D + Math.sin(ang * 1.5D) * 0.5D;
			double tz = mom.posZ + Math.sin(ang) * 2.2D;
			steerFlyToward(tx, ty, tz, 0.42D, 0.22D);
		}
	}

	// ---- 繁殖配对与宠物权限解除逻辑 ----

	@SuppressWarnings("unchecked")
	private EntityAcidPetrel findNearbyLovePartner(double radius) {
		List<EntityAcidPetrel> list = this.worldObj.getEntitiesWithinAABB(
				EntityAcidPetrel.class, this.boundingBox.expand(radius, radius, radius));
		if(list == null) return null;
		EntityAcidPetrel best = null;
		double bestSq = Double.MAX_VALUE;
		for(int i = 0; i < list.size(); i++) {
			EntityAcidPetrel g = list.get(i);
			if(g == this || !g.isEntityAlive() || g.isBabyGull()) continue;
			if(g.inLoveTicks <= 0 || g.breedingCooldown > 0) continue;
			double d = this.getDistanceSqToEntity(g);
			if(d < bestSq) {
				bestSq = d;
				best = g;
			}
		}
		return best;
	}

	private boolean updateBreedingBehavior() {
		if(this.inLoveTicks <= 0 || this.breedMate == null || !this.breedMate.isEntityAlive() || this.breedMate.inLoveTicks <= 0) {
			this.breedMate = null;
			this.aiState = isTamed() ? (isStaying() ? STATE_STAY_PERCH : STATE_FOLLOWING) : STATE_SOARING;
			return false;
		}

		setFlightFlag(1, false);
		setFlightFlag(2, false);
		double mx = (this.posX + this.breedMate.posX) * 0.5D;
		double my = Math.max(EuropaLostMode.SEA_LEVEL + 2.0D, (this.posY + this.breedMate.posY) * 0.5D + 0.4D);
		double mz = (this.posZ + this.breedMate.posZ) * 0.5D;
		steerFlyToward(mx, my, mz, 0.34D, 0.22D);

		if(this.getDistanceSqToEntity(this.breedMate) < 2.8D) {
			// 由 entityId 较小的一方执行孵蛋生成，防双倍生成
			if(this.getEntityId() < this.breedMate.getEntityId()) {
				spawnOffspringWith(this.breedMate);
			}
		}
		return true;
	}

	private void spawnOffspringWith(EntityAcidPetrel mate) {
		EntityAcidPetrel baby = new EntityAcidPetrel(this.worldObj);
		baby.setBabyGull(true);
		baby.growingAge = 24000; // 20 分钟成年
		baby.parentAUUID = this.getUniqueID().toString();
		baby.parentBUUID = mate.getUniqueID().toString();

		// 1. 羽色双亲遗传 + 稀有变异
		int cRoll = this.rand.nextInt(100);
		if(cRoll < 42) baby.setColorVariant(this.getColorVariant());
		else if(cRoll < 84) baby.setColorVariant(mate.getColorVariant());
		else baby.setColorVariant(baby.rollWildColor());

		// 2. 形态双亲遗传 + 变异（双亲含王冠/风暴时略提高精英形态突变率）
		int mRoll = this.rand.nextInt(100);
		if(mRoll < 40) baby.setMorphType(this.getMorphType());
		else if(mRoll < 80) baby.setMorphType(mate.getMorphType());
		else if((isEliteMorph(this.getMorphType()) || isEliteMorph(mate.getMorphType())) && this.rand.nextInt(100) < 25) {
			baby.setMorphType(this.rand.nextBoolean() ? MORPH_ROYAL : MORPH_TEMPEST);
		} else {
			baby.setMorphType(baby.rollWildMorph());
		}

		// 3. 攻击性喙爪双亲遗传
		int babyMorph = baby.getMorphType();
		boolean bothCombat = this.hasCombatBeakTalons() && mate.hasCombatBeakTalons();
		boolean eitherCombat = this.hasCombatBeakTalons() || mate.hasCombatBeakTalons();
		int combatChance = bothCombat ? 90 : (eitherCombat ? 56 : 32);
		baby.setHasCombatBeakTalons(isAlwaysCombatMorph(babyMorph) || this.rand.nextInt(100) < combatChance);

		// 4. 攻击特性双亲概率继承与复合叠加（可同时继承父母双方特性，低概率形成 2~4 重复合特性）
		baby.setAttackEffectMask(inheritAttackEffectMask(
				this.getAttackEffectMask(), mate.getAttackEffectMask(), baby.hasCombatBeakTalons(), babyMorph));

		// 5. 个体基础数值双亲遗传（每项独立随机：继承父 / 继承母 / 偏向高值杂交 / 10% 优胜突破）
		baby.baseMaxHealth = inheritStatInt(this.baseMaxHealth, mate.baseMaxHealth, 12, 30, 2);
		baby.baseDefensePct = inheritStatInt(this.baseDefensePct, mate.baseDefensePct, 5, 30, 2);
		baby.baseSpeedPct = inheritStatInt(this.baseSpeedPct, mate.baseSpeedPct, 85, 126, 3);
		baby.baseAgilityPct = inheritStatInt(this.baseAgilityPct, mate.baseAgilityPct, 85, 128, 3);
		baby.baseAttackDmg = inheritStatFloat(this.baseAttackDmg, mate.baseAttackDmg, 3.0F, 8.5F, 0.45F);
		baby.refreshAffinityStats();
		baby.setHealth(baby.getMaxHealth());

		double bx = (this.posX + mate.posX) * 0.5D;
		double by = (this.posY + mate.posY) * 0.5D + 0.2D;
		double bz = (this.posZ + mate.posZ) * 0.5D;
		baby.setLocationAndAngles(bx, by, bz, this.rand.nextFloat() * 360.0F, 0.0F);
		this.worldObj.spawnEntityInWorld(baby);

		this.worldObj.setEntityState(this, (byte) 18);
		this.worldObj.setEntityState(mate, (byte) 18);
		this.worldObj.playSoundAtEntity(baby, "mob.chicken.say", 0.55F, 2.0F);

		this.inLoveTicks = 0;
		mate.inLoveTicks = 0;
		this.setTraitFlag(FLAG_IN_LOVE, false);
		mate.setTraitFlag(FLAG_IN_LOVE, false);
		this.breedingCooldown = 6000;
		mate.breedingCooldown = 6000;
		this.breedMate = null;
		mate.breedMate = null;

		// 关键规则：若两只都是你的宠物海鸥进行了繁殖，它们会失去宠物权限，回归自然育雏（但仍可用硫磺重新培养）
		if(this.isTamed() && mate.isTamed() && this.ownerUUID.equals(mate.ownerUUID)) {
			this.clearPetOwnership(true);
			mate.clearPetOwnership(false);
		} else {
			this.aiState = this.isTamed() ? (this.isStaying() ? STATE_STAY_PERCH : STATE_FOLLOWING) : STATE_SOARING;
			mate.aiState = mate.isTamed() ? (mate.isStaying() ? STATE_STAY_PERCH : STATE_FOLLOWING) : STATE_SOARING;
		}
	}

	// ---- 智能避伤俯冲战斗 AI（带攻击性喙爪的宠物海鸥） ----

	private boolean updateSmartCombatAI() {
		// 血量过低时自动退出战斗返回主人身上
		if(this.getHealth() <= Math.max(2.0F, this.getMaxHealth() * 0.30F)) {
			triggerLowHpReturnToOwner(this.getHealth() <= 1.5F);
			return false;
		}
		if(this.retreatCooldown > 0 || this.whistleCallTicks > 0) {
			this.combatTarget = null;
			this.strikeFollowThroughTicks = 0;
			setFlightFlag(4, false);
			return false;
		}

		EntityPlayer owner = getOwnerPlayer();
		boolean targetJustCleared = false;
		if(this.combatTarget != null) {
			boolean deadNow = !this.combatTarget.isEntityAlive();
			boolean invalid = deadNow
					|| this.getDistanceSqToEntity(this.combatTarget) > 900.0D
					|| (owner != null && this.combatTarget.getDistanceSqToEntity(owner) > 900.0D);
			if(invalid) {
				if(deadNow) {
					notifyEnemyKilledAt(this.combatTarget.posX, this.combatTarget.posY, this.combatTarget.posZ);
				}
				this.combatTarget = null;
				this.strikeFollowThroughTicks = 0;
				setFlightFlag(4, false);
				targetJustCleared = true;
			}
		}

		// 仅「盘旋护主」模式才自动连续索敌；「定点集火」打完指定目标立即结束战斗（顺手收完掉落物后直接回肩！）
		if(this.combatTarget == null && owner != null && this.whistleOrder == ORDER_PATROL
				&& (targetJustCleared || (this.ticksExisted % 8) == 0)) {
			EntityLivingBase attacker = owner.getAITarget();
			if(attacker != null && attacker.isEntityAlive() && attacker != owner
					&& this.getDistanceSqToEntity(attacker) < 576.0D) {
				setCombatTarget(attacker);
			} else if(!isShoulderPerched()) {
				EntityLivingBase nearbyHostile = findNearbyHostileAroundOwnerOrSelf(owner, 12.0D);
				if(nearbyHostile != null) {
					setCombatTarget(nearbyHostile);
				}
			}
		}

		if(this.combatTarget == null) return false;

		// 战斗期间持续清零平静计时，防止击杀后立刻触发 5 秒自动回肩
		this.ownerStillTicks = 0;

		setFlightFlag(1, false);
		EntityLivingBase foe = this.combatTarget;
		double targetX = foe.posX;
		double targetY = foe.posY + foe.height * 0.68D;
		double targetZ = foe.posZ;
		double dx = this.posX - targetX;
		double dy = this.posY - (foe.posY + foe.height);
		double dz = this.posZ - targetZ;
		double horizDist = Math.sqrt(dx * dx + dz * dz);
		double bodyDy = this.posY - targetY;
		double bodyDistSq = dx * dx + bodyDy * bodyDy + dz * dz;

		// 判断敌人是否正面向海鸥
		Vec3 foeLook = foe.getLookVec();
		double foeLookDot = 0.0D;
		if(foeLook != null && horizDist > 0.01D) {
			foeLookDot = (foeLook.xCoord * dx + foeLook.zCoord * dz) / horizDist;
		}

		// 状态 3：掠击脱离拉升（保留灵巧走位，不再瞬间瞬移般弹飞）
		if(this.aiState == STATE_COMBAT_PULLUP) {
			this.combatPhaseTimer--;
			setFlightFlag(2, false);
			if(this.peckAnimTicks <= 0) setFlightFlag(4, false);
			double outX = (horizDist > 0.1D) ? (dx / horizDist) : Math.cos(this.orbitAngle);
			double outZ = (horizDist > 0.1D) ? (dz / horizDist) : Math.sin(this.orbitAngle);
			double tx = foe.posX + outX * 4.2D;
			double ty = foe.posY + foe.height + 3.4D;
			double tz = foe.posZ + outZ * 4.2D;
			steerFlyToward(tx, ty, tz, 0.56D, 0.30D);
			if(this.combatPhaseTimer <= 0 || dy > 2.8D) {
				this.aiState = STATE_COMBAT_CIRCLE;
				this.combatPhaseTimer = 14 + this.rand.nextInt(10);
			}
			return true;
		}

		// 状态 2：贴身高速俯冲啄抓（真正贴近敌人躯干/头部出爪，并允许敌人/玩家抓住时机反击）
		if(this.aiState == STATE_COMBAT_DIVE) {
			// 命中后的 4 tick 近距离掠过收尾，既让扑击动作清晰贴身，又给敌方合理的反击窗口
			if(this.strikeFollowThroughTicks > 0) {
				this.strikeFollowThroughTicks--;
				setFlightFlag(2, false);
				setFlightFlag(4, true);
				double outX = (horizDist > 0.05D) ? (dx / horizDist) : Math.cos(this.orbitAngle);
				double outZ = (horizDist > 0.05D) ? (dz / horizDist) : Math.sin(this.orbitAngle);
				steerFlyToward(foe.posX + outX * 2.2D - outZ * 1.1D, foe.posY + foe.height + 1.4D, foe.posZ + outZ * 2.2D + outX * 1.1D, 0.48D, 0.28D);
				if(this.strikeFollowThroughTicks <= 0) {
					this.aiState = STATE_COMBAT_PULLUP;
					this.combatPhaseTimer = 15;
				}
				return true;
			}

			setFlightFlag(2, bodyDistSq >= 10.5D);
			// 进入 3.3 格内立即切入猛禽压翼前伸利爪的扑击动作
			setFlightFlag(4, bodyDistSq < 11.0D);

			// 仅在自身血量偏低（<55%）且正撞对方正脸时做聪明急拉闪避
			if(this.combatEvadeCooldown <= 0 && this.getHealth() < this.getMaxHealth() * 0.55F
					&& foeLookDot > 0.85D && bodyDistSq < 4.8D && bodyDistSq > 2.2D && dy < 0.8D) {
				this.combatEvadeCooldown = 26;
				this.motionY = 0.42D;
				this.aiState = STATE_COMBAT_PULLUP;
				this.combatPhaseTimer = 14;
				return true;
			}

			// 直接高速扑向敌人上躯干/头颈位置，确保视觉完全贴近
			steerFlyToward(targetX, targetY, targetZ, 0.64D, 0.34D);
			faceDirection(targetX - this.posX, targetZ - this.posZ, 36.0F);

			// 严格近身接触距离：真正贴到敌人身前（约 1.0~1.2 格）才触发啄抓伤害
			double contactReach = 0.72D + foe.width * 0.55D;
			if(this.combatStrikeCooldown <= 0 && bodyDistSq <= contactReach * contactReach) {
				float dmg = getCombatDamage();
				this.combatStrikeCooldown = 28;
				this.peckAnimTicks = 12;
				setFlightFlag(4, true);
				if(foe.attackEntityFrom(DamageSource.causeMobDamage(this), dmg)) {
					applySpecialAttackEffect(foe);
					if(!foe.isEntityAlive()) {
						notifyEnemyKilledAt(foe.posX, foe.posY, foe.posZ);
					}
					this.worldObj.playSoundAtEntity(this, "mob.chicken.hurt", 0.55F, 1.85F);
					// 允许被海鸥攻击的生物反击海鸥（玩家本身也能在贴身窗口直接挥砍/射击反击）
					if(foe instanceof EntityLiving) {
						EntityLiving mob = (EntityLiving) foe;
						if(mob.getAttackTarget() == null || this.rand.nextInt(100) < 65) {
							mob.setAttackTarget(this);
						}
					}
					if(foe instanceof EntityCreature) {
						((EntityCreature) foe).setTarget(this);
					}
				}
				this.strikeFollowThroughTicks = 4;
				return true;
			}

			this.combatPhaseTimer--;
			if(this.combatPhaseTimer <= 0) {
				setFlightFlag(4, false);
				this.aiState = STATE_COMBAT_PULLUP;
				this.combatPhaseTimer = 14;
			}
			return true;
		}

		// 状态 1：高位敏捷盘旋蓄势，寻找角度切入贴身俯冲
		this.aiState = STATE_COMBAT_CIRCLE;
		setFlightFlag(4, false);
		this.orbitAngle += (0.11D * getAgilityMult()) * this.orbitDir;
		double tx = foe.posX + Math.cos(this.orbitAngle) * 3.6D;
		double ty = foe.posY + foe.height + 3.1D;
		double tz = foe.posZ + Math.sin(this.orbitAngle) * 3.6D;
		setFlightFlag(2, false);
		steerFlyToward(tx, ty, tz, 0.50D, 0.24D);

		if(bodyDistSq < 7.5D && dy < 1.6D) {
			this.motionY = Math.max(this.motionY, 0.30D);
		}

		this.combatPhaseTimer--;
		if(this.combatPhaseTimer <= 0 && this.combatStrikeCooldown <= 0 && dy >= 1.4D) {
			if(foeLookDot < 0.55D || this.combatPhaseTimer < -16) {
				this.aiState = STATE_COMBAT_DIVE;
				this.combatPhaseTimer = 42;
			}
		}
		return true;
	}

	// ---- 宠物跟随、5 秒自动停肩、原地停留 ----

	private void updatePetBehavior() {
		EntityPlayer owner = getOwnerPlayer();

		// A. 原地停留态（右键或口哨锁定）：贴近地面立即稳落；空中悬停停留时若 10 秒(200 tick)无动静则自动寻地降落！
		if(isStaying()) {
			dismountShoulder();
			this.noClip = false;
			this.whistleCallTicks = 0;
			this.ownerStillTicks = 0;
			this.targetShoulderSide = 0;
			this.aiState = STATE_STAY_PERCH;

			if(this.hasStayPerch && (((this.ticksExisted + this.getEntityId()) & 15) == 0)) {
				double[] recheck = resolveAvailablePerchPoint(this.stayPerchX, this.stayPerchY, this.stayPerchZ);
				if(recheck == null) {
					this.hasStayPerch = false;
					this.stayHoverPending = false;
				} else {
					this.stayPerchCx = recheck[0];
					this.stayPerchTopY = recheck[1];
					this.stayPerchCz = recheck[2];
				}
			}

			if(!this.hasStayPerch) {
				if(this.stayHoverPending) {
					this.stayHoverIdleTicks++;
					if(this.stayHoverIdleTicks >= 200) {
						// 空中停留满 10 秒无动静：向下搜索至多 48 格（含周边 6 格干燥地面）并自行滑翔落地
						if(findGroundStayPerchBelow(48, 6)) {
							this.hasStayPerch = true;
							this.stayHoverPending = false;
						} else {
							this.stayHoverIdleTicks = 160; // 若正下方是大片酸海无陆地，每 2 秒复查一次
						}
					}
				} else if(findStayPerchNearSelf()) {
					this.hasStayPerch = true;
				} else {
					this.stayHoverPending = true;
					this.stayHoverIdleTicks = 0;
				}
			}

			if(this.hasStayPerch) {
				double dx = this.stayPerchCx - this.posX;
				double dy = this.stayPerchTopY - this.posY;
				double dz = this.stayPerchCz - this.posZ;
				double hSq = dx * dx + dz * dz;
				if(hSq < 0.14D && Math.abs(dy) < 0.35D) {
					if(!isPerched() || Math.abs(dx) > 0.03D || Math.abs(dy) > 0.03D || Math.abs(dz) > 0.03D) {
						this.setPosition(this.stayPerchCx, this.stayPerchTopY, this.stayPerchCz);
					}
					this.motionX = 0.0D;
					this.motionY = 0.0D;
					this.motionZ = 0.0D;
					this.onGround = true;
					setFlightFlag(1, true);
					setFlightFlag(2, false);
					if(owner != null && this.getDistanceSqToEntity(owner) < 64.0D) {
						faceDirection(owner.posX - this.posX, owner.posZ - this.posZ, 10.0F);
						reactToOwnerHoldingFood(owner);
					}
				} else {
					setFlightFlag(1, false);
					setFlightFlag(2, dy < -1.5D && hSq < 16.0D);
					steerFlyToward(this.stayPerchCx, this.stayPerchTopY + 0.08D, this.stayPerchCz,
							(hSq + dy * dy) < 4.0D ? 0.20D : 0.38D, 0.26D);
				}
			} else {
				// 空中停留 10 秒等待期内轻柔原地悬停
				setFlightFlag(1, false);
				setFlightFlag(2, false);
				this.motionX *= 0.65D;
				this.motionY = Math.sin((this.ticksExisted + this.getEntityId()) * 0.14D) * 0.022D;
				this.motionZ *= 0.65D;
				if(owner != null && this.getDistanceSqToEntity(owner) < 64.0D) {
					faceDirection(owner.posX - this.posX, owner.posZ - this.posZ, 10.0F);
					reactToOwnerHoldingFood(owner);
				}
			}
			return;
		}

		if(owner == null || !owner.isEntityAlive()) {
			dismountShoulder();
			this.whistleRecallActive = false;
			this.whistleRecallTimeoutTicks = 0;
			updateOwnerOfflineBehavior();
			return;
		}
		// 主人在线时重置下线角落待机锚点，平滑衔接回主人身边
		this.offlineHomeSet = false;
		this.hasOfflinePerch = false;
		this.offlineFlyStuckTicks = 0;
		this.offlineCollideTicks = 0;
		this.failedOfflinePerchX = Integer.MIN_VALUE;

		// 追踪主人速度与非跑步时长（乘船/气垫船时允许稳定停肩并同步载具速度，仅下船冲刺/入水/睡觉重置）
		boolean ownerInWater = isOwnerInLiquid(owner);
		boolean ownerRiding = (owner.ridingEntity != null);
		boolean ownerSprinting = owner.isSprinting() && !ownerRiding;
		double ownerVx = 0.0D;
		double ownerVy = 0.0D;
		double ownerVz = 0.0D;
		if(Double.isNaN(this.lastOwnerX)) {
			this.lastOwnerX = owner.posX;
			this.lastOwnerY = owner.posY;
			this.lastOwnerZ = owner.posZ;
			this.ownerStillTicks = 0;
		} else {
			ownerVx = MathHelper.clamp_double(owner.posX - this.lastOwnerX, -1.0D, 1.0D);
			ownerVy = MathHelper.clamp_double(owner.posY - this.lastOwnerY, -0.8D, 0.8D);
			ownerVz = MathHelper.clamp_double(owner.posZ - this.lastOwnerZ, -1.0D, 1.0D);
			if(ownerRiding) {
				ownerVx = MathHelper.clamp_double(owner.ridingEntity.motionX, -1.0D, 1.0D);
				ownerVy = MathHelper.clamp_double(owner.ridingEntity.motionY, -0.8D, 0.8D);
				ownerVz = MathHelper.clamp_double(owner.ridingEntity.motionZ, -1.0D, 1.0D);
			}
			this.lastOwnerX = owner.posX;
			this.lastOwnerY = owner.posY;
			this.lastOwnerZ = owner.posZ;
			if(!ownerInWater && !ownerSprinting && !owner.isPlayerSleeping()) {
				if(this.ownerStillTicks < 200) {
					this.ownerStillTicks++;
				}
			} else {
				this.ownerStillTicks = 0;
			}
		}

		// B. 停靠在主人肩头：玩家走、跳、蹲都不会让海鸥下来；只有进入水中、跑步（冲刺）或睡觉才会下肩！
		if(this.aiState == STATE_SHOULDER_PERCH && isShoulderPerched()) {
			if(ownerInWater || ownerSprinting || owner.isPlayerSleeping() || owner.dimension != this.dimension) {
				dismountShoulder();
				this.aiState = ownerInWater ? STATE_WAIT_SAFE_PERCH : STATE_FOLLOWING;
				this.hasSafePerch = false;
				return;
			}
			float bodyYaw = owner.rotationYaw;
			double[] sp = computeShoulderPos(owner, getShoulderSide(), bodyYaw, false);
			setShoulderOwnerId(owner.getEntityId());
			this.noClip = true;
			double sdx = sp[0] - this.posX;
			double sdy = sp[1] - this.posY;
			double sdz = sp[2] - this.posZ;
			if(sdx * sdx + sdy * sdy + sdz * sdz > 144.0D) {
				// 主人触发传送（跨距 > 12 格）：同步刷新区块归属与 EntityTracker，防止部分停肩海鸥在客户端隐身
				teleportToWithTrackerSync(sp[0], sp[1], sp[2], bodyYaw);
			} else {
				this.setPosition(sp[0], sp[1], sp[2]);
				this.motionX = 0.0D;
				this.motionY = 0.0D;
				this.motionZ = 0.0D;
			}
			this.rotationYaw = bodyYaw;
			this.prevRotationYaw = bodyYaw;
			this.renderYawOffset = bodyYaw;
			this.prevRenderYawOffset = bodyYaw;
			this.rotationYawHead = bodyYaw;
			setFlightFlag(1, true);
			setFlightFlag(2, false);
			reactToOwnerHoldingFood(owner);
			return;
		}

		// B2. 主人进入水中或海鸥无法停留/飞行的狭小环境：海鸥自动寻找附近可停留处（岸边/入口等）乖巧守候
		boolean ownerUnsafeForGull = ownerInWater || !canGullReachOrPerchOwner(this.worldObj, owner);
		if(ownerUnsafeForGull) {
			this.ownerStillTicks = 0;
			this.aiState = STATE_WAIT_SAFE_PERCH;
			if(this.hasSafePerch && (((this.ticksExisted + this.getEntityId()) & 31) == 0)) {
				double[] recheck = resolveValidPerchPoint(this.safePerchX, this.safePerchY, this.safePerchZ);
				if(recheck == null) {
					this.hasSafePerch = false;
				} else {
					this.safePerchCx = recheck[0];
					this.safePerchTopY = recheck[1];
					this.safePerchCz = recheck[2];
				}
			}
			if(!this.hasSafePerch) {
				this.hasSafePerch = findSafeWaitPerchNear(owner);
			}
			if(this.hasSafePerch) {
				double tx = this.safePerchCx;
				double ty = this.safePerchTopY + 0.04D;
				double tz = this.safePerchCz;
				double dSq = this.getDistanceSq(tx, ty, tz);
				if(dSq < 0.45D) {
					this.setPosition(this.safePerchCx, this.safePerchTopY, this.safePerchCz);
					this.motionX = 0.0D;
					this.motionY = 0.0D;
					this.motionZ = 0.0D;
					setFlightFlag(1, true);
					setFlightFlag(2, false);
					faceDirection(owner.posX - this.posX, owner.posZ - this.posZ, 12.0F);
				} else {
					setFlightFlag(1, false);
					setFlightFlag(2, false);
					steerFlyToward(tx, ty, tz, dSq < 9.0D ? 0.22D : 0.44D, 0.24D);
				}
				return;
			}
		} else {
			this.hasSafePerch = false;
		}

		// C. 严格按口哨指令决定落肩或盘旋：
		//   · ORDER_SHOULDER（落肩召回 / 集火完成 / 捡物完成）或低血量撤退：只要主人未入水未冲刺，立刻平滑飞回肩头；
		//   · 无论距离远近（即使仅 3 格被栏杆/门框/机器卡住），只要尝试回肩超过 5 秒（100 ticks）仍未落肩，直接落回主人肩上！
		//   · ORDER_PATROL（盘旋护主）：持续在空中盘旋警戒，绝不自动回肩（仅低血量保命回肩）。
		boolean wantShoulder = (this.whistleCallTicks > 0)
				|| this.whistleRecallActive
				|| (this.whistleOrder == ORDER_SHOULDER && !hasCarriedLoot())
				|| (this.retreatCooldown > 0 && this.getHealth() < this.getMaxHealth() * 0.50F);
		if(wantShoulder && !ownerInWater && !ownerSprinting && !owner.isPlayerSleeping()) {
			int side = (this.aiState == STATE_APPROACHING_SHOULDER && this.targetShoulderSide != 0
					&& isShoulderSideFree(owner, this.targetShoulderSide))
					? this.targetShoulderSide
					: pickAvailableShoulderSide(owner);
			if(side != 0) {
				this.whistleRecallTimeoutTicks++;
				if(this.whistleRecallTimeoutTicks >= 100) {
					// 超过 5 秒仍未能飞回肩头：直接稳落到主人肩上，彻底杜绝近距卡墙/绕不过去
					mountOwnerShoulder(owner, side);
					this.worldObj.setEntityState(this, (byte) 19);
					return;
				}
				this.targetShoulderSide = side;
				this.aiState = STATE_APPROACHING_SHOULDER;
				float bodyYaw = owner.rotationYaw;
				double[] sp = computeShoulderPos(owner, side, bodyYaw, false);
				double dx = sp[0] - this.posX;
				double dy = sp[1] - this.posY;
				double dz = sp[2] - this.posZ;
				double dSq = dx * dx + dy * dy + dz * dz;
				// 步行时需飞抵肩顶极近距离（< 0.32 格），高速乘船/气垫船时适当放宽吸附半径（< 0.62 格，客户端三次缓动平滑贴合）防追不上弹开
				double snapSq = ownerRiding ? 0.38D : 0.10D;
				if(dSq < snapSq) {
					mountOwnerShoulder(owner, side);
					return;
				}
				setFlightFlag(1, false);
				setFlightFlag(2, dSq > 4.0D && this.motionY < 0.02D);

				double dist = Math.sqrt(dSq);
				double arcLift = (dist > 0.45D) ? Math.min(0.42D, (dist - 0.45D) * 0.22D) : 0.0D;
				double adx = dx;
				double ady = dy + arcLift;
				if(ownerRiding && owner.ridingEntity.boundingBox != null
						&& this.posY < owner.ridingEntity.boundingBox.maxY + 0.25D) {
					double hullClear = (owner.ridingEntity.boundingBox.maxY + 0.40D) - this.posY;
					if(hullClear > ady) {
						ady = hullClear;
					}
				}
				double adz = dz;
				double aLen = Math.max(0.001D, Math.sqrt(adx * adx + ady * ady + adz * adz));

				// 叠加主人行走/气垫船速度，确保玩家驾船巡航时海鸥也能轻松追上并顺滑落肩
				double maxClose = (this.retreatCooldown > 0 || this.whistleCallTicks > 0 || ownerRiding)
						? 0.78D
						: (0.48D * Math.min(1.25D, getFlightSpeedMult()));
				double closingSpeed = MathHelper.clamp_double(dist * 0.28D, 0.12D, maxClose);
				double desiredVx = ownerVx + (adx / aLen) * closingSpeed;
				double desiredVy = ownerVy + (ady / aLen) * closingSpeed;
				double desiredVz = ownerVz + (adz / aLen) * closingSpeed;
				double accel = (dist < 1.4D || ownerRiding) ? 0.60D : 0.36D;

				this.motionX += (desiredVx - this.motionX) * accel;
				this.motionY += (desiredVy - this.motionY) * accel;
				this.motionZ += (desiredVz - this.motionZ) * accel;

				if(dist < 0.85D) {
					float yawDelta = MathHelper.wrapAngleTo180_float(bodyYaw - this.rotationYaw);
					this.rotationYaw += MathHelper.clamp_float(yawDelta, -24.0F, 24.0F);
					this.renderYawOffset = this.rotationYaw;
					this.rotationYawHead = this.rotationYaw;
				} else {
					faceDirection(this.motionX, this.motionZ, 26.0F);
				}
				return;
			}
		}

		// D. 优雅伴飞跟随主人（距离过远时检测主人周围环境，若安全则瞬移到旁边 4~7 格再飞过来）
		this.whistleRecallTimeoutTicks = 0;
		dismountShoulder();
		this.aiState = STATE_FOLLOWING;
		setFlightFlag(1, false);

		double distSq = this.getDistanceSqToEntity(owner);
		if(distSq > 900.0D) {
			if(canGullReachOrPerchOwner(this.worldObj, owner)) {
				double[] arrive = findSafeArrivalSpotNear(this.worldObj, owner);
				if(arrive != null) {
					teleportToWithTrackerSync(arrive[0], arrive[1], arrive[2], owner.rotationYaw);
				}
			}
			return;
		}

		this.orbitAngle += 0.055D * this.orbitDir;
		double followR = (distSq > 36.0D) ? 1.8D : 3.4D;
		double tx = owner.posX + Math.cos(this.orbitAngle) * followR;
		double ty = owner.posY + 2.4D + Math.sin(this.orbitAngle * 1.5D) * 0.6D;
		double tz = owner.posZ + Math.sin(this.orbitAngle) * followR;
		double spd = (distSq > 49.0D) ? 0.56D : 0.38D;
		setFlightFlag(2, distSq < 20.0D && this.motionY <= 0.04D);
		steerFlyToward(tx, ty, tz, spd, 0.22D);
	}

	// ---- 战利品自动拾取与交付（每只最多 2 种 × 64 个：有空放背包，满包则暂持并在结束后丢在玩家脚底） ----

	private boolean hasCarriedLoot() {
		for(int i = 0; i < this.carriedLoot.length; i++) {
			if(this.carriedLoot[i] != null && this.carriedLoot[i].stackSize > 0) return true;
		}
		return false;
	}

	private boolean hasCarryCapacity() {
		for(int i = 0; i < this.carriedLoot.length; i++) {
			ItemStack s = this.carriedLoot[i];
			if(s == null || s.stackSize <= 0) return true;
			if(s.stackSize < Math.min(64, s.getMaxStackSize())) return true;
		}
		return false;
	}

	private boolean canFitItemStack(ItemStack incoming) {
		if(incoming == null || incoming.getItem() == null || incoming.stackSize <= 0) return false;
		int maxPerSlot = Math.min(64, incoming.getMaxStackSize());
		for(int i = 0; i < this.carriedLoot.length; i++) {
			ItemStack slot = this.carriedLoot[i];
			if(slot == null || slot.stackSize <= 0) return true;
			if(slot.isItemEqual(incoming) && ItemStack.areItemStackTagsEqual(slot, incoming) && slot.stackSize < maxPerSlot) {
				return true;
			}
		}
		return false;
	}

	private int mergeIntoCarriedLoot(ItemStack incoming) {
		if(incoming == null || incoming.getItem() == null || incoming.stackSize <= 0) return 0;
		int maxPerSlot = Math.min(64, incoming.getMaxStackSize());
		int taken = 0;
		int remain = incoming.stackSize;

		// 1. 先合并到已有同种槽位
		for(int i = 0; i < this.carriedLoot.length && remain > 0; i++) {
			ItemStack slot = this.carriedLoot[i];
			if(slot != null && slot.stackSize > 0 && slot.isItemEqual(incoming) && ItemStack.areItemStackTagsEqual(slot, incoming)) {
				int space = maxPerSlot - slot.stackSize;
				if(space > 0) {
					int add = Math.min(space, remain);
					slot.stackSize += add;
					remain -= add;
					taken += add;
				}
			}
		}
		// 2. 再占用空槽（最多 2 种物品）
		for(int i = 0; i < this.carriedLoot.length && remain > 0; i++) {
			if(this.carriedLoot[i] == null || this.carriedLoot[i].stackSize <= 0) {
				int add = Math.min(maxPerSlot, remain);
				ItemStack copy = incoming.copy();
				copy.stackSize = add;
				this.carriedLoot[i] = copy;
				remain -= add;
				taken += add;
			}
		}
		if(taken > 0) {
			syncCarriedDisplay();
		}
		return taken;
	}

	private boolean canOwnerInventoryAcceptAny(EntityPlayer owner) {
		if(owner == null || owner.inventory == null) return false;
		ItemStack[] main = owner.inventory.mainInventory;
		for(int i = 0; i < this.carriedLoot.length; i++) {
			ItemStack carried = this.carriedLoot[i];
			if(carried == null || carried.stackSize <= 0) continue;
			for(int s = 0; s < main.length; s++) {
				ItemStack inv = main[s];
				if(inv == null) return true;
				if(inv.isItemEqual(carried) && ItemStack.areItemStackTagsEqual(inv, carried)
						&& inv.stackSize < inv.getMaxStackSize()) {
					return true;
				}
			}
		}
		return false;
	}

	private void pruneExpiredKillSpots() {
		if(this.recentKillSpots.isEmpty()) return;
		long now = this.worldObj.getTotalWorldTime();
		for(int i = this.recentKillSpots.size() - 1; i >= 0; i--) {
			if(now > (long) this.recentKillSpots.get(i)[3]) {
				this.recentKillSpots.remove(i);
			}
		}
	}

	@SuppressWarnings("unchecked")
	private EntityItem findFetchableLootItem(EntityPlayer owner) {
		if(owner == null || !hasCarryCapacity()) return null;
		boolean sweepAll = this.whistleLootSweepTicks > 0;
		if(!sweepAll && this.recentKillSpots.isEmpty()) return null;

		AxisAlignedBB searchBox;
		if(sweepAll) {
			searchBox = owner.boundingBox.expand(24.0D, 12.0D, 24.0D);
		} else {
			double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
			double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
			for(int i = 0; i < this.recentKillSpots.size(); i++) {
				double[] sp = this.recentKillSpots.get(i);
				if(sp[0] < minX) minX = sp[0];
				if(sp[1] < minY) minY = sp[1];
				if(sp[2] < minZ) minZ = sp[2];
				if(sp[0] > maxX) maxX = sp[0];
				if(sp[1] > maxY) maxY = sp[1];
				if(sp[2] > maxZ) maxZ = sp[2];
			}
			searchBox = AxisAlignedBB.getBoundingBox(minX - 7.0D, minY - 4.0D, minZ - 7.0D, maxX + 7.0D, maxY + 4.0D, maxZ + 7.0D);
		}

		List<EntityItem> items = this.worldObj.getEntitiesWithinAABB(EntityItem.class, searchBox);
		if(items == null || items.isEmpty()) return null;

		EntityItem best = null;
		double bestSq = Double.MAX_VALUE;
		for(int i = 0; i < items.size(); i++) {
			EntityItem ei = items.get(i);
			if(ei == null || ei.isDead || !ei.isEntityAlive()) continue;
			if(ei.age < 8) continue; // 给玩家极短直接捡起缓冲，同时等待掉落物落地
			ItemStack st = ei.getEntityItem();
			if(st == null || st.getItem() == null || st.stackSize <= 0) continue;
			if(!canFitItemStack(st)) continue;

			// 排除落入液体（酸海/岩浆）中的掉落物
			Block b = this.worldObj.getBlock(MathHelper.floor_double(ei.posX), MathHelper.floor_double(ei.posY), MathHelper.floor_double(ei.posZ));
			if(b != null && b.getMaterial().isLiquid()) continue;

			if(!sweepAll) {
				boolean nearKill = false;
				for(int k = 0; k < this.recentKillSpots.size(); k++) {
					double[] sp = this.recentKillSpots.get(k);
					double ddx = ei.posX - sp[0];
					double ddy = ei.posY - sp[1];
					double ddz = ei.posZ - sp[2];
					if(ddx * ddx + ddy * ddy + ddz * ddz <= 49.0D) {
						nearKill = true;
						break;
					}
				}
				if(!nearKill) continue;
			}

			double dSq = this.getDistanceSqToEntity(ei);
			if(dSq < bestSq) {
				bestSq = dSq;
				best = ei;
			}
		}
		return best;
	}

	private boolean updateLootFetchAndDelivery() {
		EntityPlayer owner = getOwnerPlayer();
		if(owner == null || !owner.isEntityAlive()) return false;
		if(this.retreatCooldown > 0) return false;
		pruneExpiredKillSpots();

		boolean sweepAll = this.whistleLootSweepTicks > 0;
		// 1. 优先搜寻并叼起掉落物（直到槽满 2 种×64 或无更多可捡掉落物）
		if(this.whistleCallTicks <= 0 && (sweepAll || !this.recentKillSpots.isEmpty()) && hasCarryCapacity()) {
			if(this.fetchTargetItem == null || this.fetchTargetItem.isDead
					|| !this.fetchTargetItem.isEntityAlive()
					|| !canFitItemStack(this.fetchTargetItem.getEntityItem())) {
				this.fetchTargetItem = findFetchableLootItem(owner);
			}
			if(this.fetchTargetItem != null) {
				if(isShoulderPerched()) dismountShoulder();
				this.aiState = STATE_FETCH_LOOT;
				this.ownerStillTicks = 0;
				setFlightFlag(1, false);
				setFlightFlag(2, false);

				double tx = this.fetchTargetItem.posX;
				double ty = this.fetchTargetItem.posY + 0.25D;
				double tz = this.fetchTargetItem.posZ;
				double dSq = this.getDistanceSq(tx, ty, tz);
				if(dSq < 2.6D) {
					ItemStack st = this.fetchTargetItem.getEntityItem();
					int absorbed = mergeIntoCarriedLoot(st);
					if(absorbed > 0) {
						st.stackSize -= absorbed;
						if(st.stackSize <= 0) {
							this.fetchTargetItem.setDead();
						} else {
							this.fetchTargetItem.setEntityItemStack(st);
						}
						this.worldObj.playSoundAtEntity(this, "random.pop", 0.45F, 1.45F);
					}
					this.fetchTargetItem = null;
				} else {
					steerFlyToward(tx, ty, tz, 0.58D, 0.32D);
				}
				return true;
			}
		}

		// 2. 携带战利品回送给主人：有空位立刻塞进背包；满包时暂存手中（最多 2 种×64），待所有敌人/掉落物结束后丢在玩家脚底！
		if(hasCarriedLoot()) {
			boolean ownerHasRoom = canOwnerInventoryAcceptAny(owner);
			boolean enemiesLeft = (this.whistleOrder == ORDER_PATROL) && hasCombatBeakTalons() && this.whistleCallTicks <= 0
					&& findNearbyHostileAroundOwnerOrSelf(owner, 12.0D) != null;
			boolean moreLoot = (sweepAll || !this.recentKillSpots.isEmpty()) && hasCarryCapacity()
					&& (findFetchableLootItem(owner) != null);

			// 若玩家背包已满且仍有敌人或还能继续捡，先把战利品暂存在手里
			if(!ownerHasRoom && (enemiesLeft || moreLoot) && this.whistleCallTicks <= 0) {
				return false;
			}

			if(isShoulderPerched()) dismountShoulder();
			this.aiState = STATE_DELIVER_LOOT;
			this.ownerStillTicks = 0;
			setFlightFlag(1, false);
			setFlightFlag(2, false);

			double tx = owner.posX;
			double ty = owner.posY + 1.15D;
			double tz = owner.posZ;
			double dSq = this.getDistanceSq(tx, ty, tz);
			if(dSq < 5.8D) {
				boolean deliveredAny = false;
				// 先尽可能放入玩家背包
				for(int i = 0; i < this.carriedLoot.length; i++) {
					ItemStack st = this.carriedLoot[i];
					if(st == null || st.stackSize <= 0) continue;
					ItemStack toAdd = st.copy();
					if(owner.inventory.addItemStackToInventory(toAdd)) {
						this.carriedLoot[i] = null;
						deliveredAny = true;
					} else if(toAdd.stackSize < st.stackSize) {
						st.stackSize = toAdd.stackSize;
						deliveredAny = true;
					}
				}
				if(deliveredAny) {
					owner.inventory.markDirty();
					if(owner.inventoryContainer != null) {
						owner.inventoryContainer.detectAndSendChanges();
					}
				}

				// 若背包已满仍有余料，且已结束清怪/捡物，直接整齐丢在玩家脚底！
				if(hasCarriedLoot() && (!enemiesLeft || !hasCarryCapacity() || this.whistleCallTicks > 0)) {
					for(int i = 0; i < this.carriedLoot.length; i++) {
						ItemStack st = this.carriedLoot[i];
						if(st == null || st.stackSize <= 0) continue;
						EntityItem drop = new EntityItem(this.worldObj, owner.posX, owner.posY + 0.15D, owner.posZ, st.copy());
						drop.motionX = (this.rand.nextDouble() - 0.5D) * 0.06D;
						drop.motionY = 0.10D;
						drop.motionZ = (this.rand.nextDouble() - 0.5D) * 0.06D;
						drop.delayBeforeCanPickup = 10;
						this.worldObj.spawnEntityInWorld(drop);
						this.carriedLoot[i] = null;
						deliveredAny = true;
					}
				}

				syncCarriedDisplay();
				if(deliveredAny) {
					this.worldObj.playSoundAtEntity(owner, "random.pop", 0.55F, 1.35F);
					this.worldObj.setEntityState(this, (byte) 19);
				}
				this.whistleLootSweepTicks = 0;
				this.aiState = STATE_FOLLOWING;
			} else {
				steerFlyToward(tx, ty, tz, 0.58D, 0.30D);
			}
			return true;
		}

		// 若口哨捡物窗口已扫完附近无掉落物，结束捡物态（随后在主状态机立刻直飞回肩）
		if((sweepAll || this.whistleOrder == ORDER_LOOT) && !hasCarriedLoot()) {
			this.whistleLootSweepTicks = 0;
			this.whistleOrder = ORDER_SHOULDER;
			this.aiState = STATE_APPROACHING_SHOULDER;
		}
		return false;
	}

	private void reactToOwnerHoldingFood(EntityPlayer owner) {
		if(owner == null || this.foodCuriosityCooldown > 0) return;
		if(isFavoriteFood(owner.getCurrentEquippedItem()) && this.getDistanceSqToEntity(owner) < 49.0D) {
			this.foodCuriosityCooldown = 90 + this.rand.nextInt(50);
			this.worldObj.setEntityState(this, (byte) 19);
			this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.28F, 1.85F);
		}
	}

	/** 检查目标停栖坐标是否已被另一只酸海鸥停靠或预约，彻底避免两只海鸥原地停留时叠进同一格。 */
	@SuppressWarnings("unchecked")
	private boolean isPerchSpotOccupiedByOtherGull(double px, double py, double pz) {
		if(this.worldObj == null) return false;
		AxisAlignedBB scan = AxisAlignedBB.getBoundingBox(px - 10.0D, py - 6.0D, pz - 10.0D, px + 10.0D, py + 6.0D, pz + 10.0D);
		List<EntityAcidPetrel> peers = this.worldObj.getEntitiesWithinAABB(EntityAcidPetrel.class, scan);
		if(peers == null) return false;
		for(int i = 0; i < peers.size(); i++) {
			EntityAcidPetrel g = peers.get(i);
			if(g == this || !g.isEntityAlive() || g.isShoulderPerched()) continue;
			// 1. 同伴已预约此停栖点（优先让先预约或 entityId 更小的同伴保留，避免两只互让死循环）
			if(g.hasStayPerch && g.isStaying()) {
				double ddx = g.stayPerchCx - px;
				double ddy = g.stayPerchTopY - py;
				double ddz = g.stayPerchCz - pz;
				if(ddx * ddx + ddz * ddz < 0.90D && Math.abs(ddy) < 1.2D) {
					if(!this.hasStayPerch || g.getEntityId() < this.getEntityId()) {
						return true;
					}
				}
			}
			if(g.hasSafePerch && g.aiState == STATE_WAIT_SAFE_PERCH) {
				double ddx = g.safePerchCx - px;
				double ddy = g.safePerchTopY - py;
				double ddz = g.safePerchCz - pz;
				if(ddx * ddx + ddz * ddz < 0.90D && Math.abs(ddy) < 1.2D) {
					if(g.getEntityId() < this.getEntityId()) {
						return true;
					}
				}
			}
			// 2. 同伴当前已经稳稳站在此处
			if(g.isPerched()) {
				double ddx = g.posX - px;
				double ddy = g.posY - py;
				double ddz = g.posZ - pz;
				if(ddx * ddx + ddz * ddz < 0.90D && Math.abs(ddy) < 1.2D) {
					return true;
				}
			}
		}
		return false;
	}

	private double[] resolveAvailablePerchPoint(int x, int y, int z) {
		double[] pt = resolveValidPerchPoint(x, y, z);
		if(pt == null) return null;
		if(isPerchSpotOccupiedByOtherGull(pt[0], pt[1], pt[2])) return null;
		return pt;
	}

	private boolean findImmediatePerchUnderSelf(int maxDepth) {
		int cx = MathHelper.floor_double(this.posX);
		int cy = MathHelper.floor_double(this.posY);
		int cz = MathHelper.floor_double(this.posZ);
		for(int dy = 0; dy >= -maxDepth; dy--) {
			int y = MathHelper.clamp_int(cy + dy, 2, 250);
			double[] pt = resolveAvailablePerchPoint(cx, y, cz);
			if(pt != null) {
				this.stayPerchX = cx;
				this.stayPerchY = y;
				this.stayPerchZ = cz;
				this.stayPerchCx = pt[0];
				this.stayPerchTopY = pt[1];
				this.stayPerchCz = pt[2];
				return true;
			}
		}
		return false;
	}

	/** 空中停留 10 秒后自动向下搜索最多 maxDepth 格（若脚下是液体或被同伴占用则扩搜周边 horizRadius 格安全地面）并降落。 */
	private boolean findGroundStayPerchBelow(int maxDepth, int horizRadius) {
		int cx = MathHelper.floor_double(this.posX);
		int cy = MathHelper.floor_double(this.posY);
		int cz = MathHelper.floor_double(this.posZ);

		// 优先正下方垂直找空闲地面
		for(int dy = 0; dy >= -maxDepth; dy--) {
			int y = cy + dy;
			if(y < 2) break;
			double[] pt = resolveAvailablePerchPoint(cx, y, cz);
			if(pt != null) {
				this.stayPerchX = cx;
				this.stayPerchY = y;
				this.stayPerchZ = cz;
				this.stayPerchCx = pt[0];
				this.stayPerchTopY = pt[1];
				this.stayPerchCz = pt[2];
				return true;
			}
			Block b = this.worldObj.getBlock(cx, y, cz);
			if(b != null && b.getMaterial().isLiquid()) break;
		}

		// 若正下方是酸海、窄缝或被同伴占满，向四周 horizRadius 格寻找最近空闲干燥地面
		double bestScore = Double.MAX_VALUE;
		int bestX = 0, bestY = 0, bestZ = 0;
		double[] bestPt = null;
		for(int dx = -horizRadius; dx <= horizRadius; dx++) {
			for(int dz = -horizRadius; dz <= horizRadius; dz++) {
				if(dx == 0 && dz == 0) continue;
				int x = cx + dx;
				int z = cz + dz;
				if(!this.worldObj.blockExists(x, Math.max(2, cy), z)) continue;
				for(int dy = 1; dy >= -maxDepth; dy--) {
					int y = cy + dy;
					if(y < 2) break;
					double[] pt = resolveAvailablePerchPoint(x, y, z);
					if(pt != null) {
						double sc = dx * dx + dz * dz + Math.abs(dy) * 0.15D;
						if(sc < bestScore) {
							bestScore = sc;
							bestX = x; bestY = y; bestZ = z;
							bestPt = pt;
						}
						break;
					}
					Block b = this.worldObj.getBlock(x, y, z);
					if(b != null && b.getMaterial().isLiquid()) break;
				}
			}
		}
		if(bestPt != null) {
			this.stayPerchX = bestX;
			this.stayPerchY = bestY;
			this.stayPerchZ = bestZ;
			this.stayPerchCx = bestPt[0];
			this.stayPerchTopY = bestPt[1];
			this.stayPerchCz = bestPt[2];
			return true;
		}
		return false;
	}

	/** 双亲遗传单项整数数值：30% 随父、30% 随母、30% 偏向高值融合、10% 杂交优胜突破。 */
	private int inheritStatInt(int a, int b, int minVal, int maxVal, int jitter) {
		int hi = Math.max(a, b);
		int lo = Math.min(a, b);
		int roll = this.rand.nextInt(100);
		int val;
		if(roll < 30) {
			val = a + this.rand.nextInt(jitter * 2 + 1) - jitter;
		} else if(roll < 60) {
			val = b + this.rand.nextInt(jitter * 2 + 1) - jitter;
		} else if(roll < 90) {
			val = (int) Math.round(hi * 0.60D + lo * 0.40D) + this.rand.nextInt(jitter * 2 + 1) - jitter;
		} else {
			val = hi + 1 + this.rand.nextInt(Math.max(1, jitter));
		}
		return MathHelper.clamp_int(val, minVal, maxVal);
	}

	private float inheritStatFloat(float a, float b, float minVal, float maxVal, float jitter) {
		float hi = Math.max(a, b);
		float lo = Math.min(a, b);
		int roll = this.rand.nextInt(100);
		float val;
		if(roll < 30) {
			val = a + (this.rand.nextFloat() * 2.0F - 1.0F) * jitter;
		} else if(roll < 60) {
			val = b + (this.rand.nextFloat() * 2.0F - 1.0F) * jitter;
		} else if(roll < 90) {
			val = (hi * 0.60F + lo * 0.40F) + (this.rand.nextFloat() * 2.0F - 1.0F) * jitter;
		} else {
			val = hi + 0.25F + this.rand.nextFloat() * jitter;
		}
		return MathHelper.clamp_float(val, minVal, maxVal);
	}

	/**
	 * 双亲攻击特性位掩码遗传：
	 * <ul>
	 *   <li>双亲共有特性：82% 稳定遗传；</li>
	 *   <li>单亲独有特性：优先继承（第 1~2 个特性 48%，第 3 个递减至 30%，第 4 个 12%），可杂交出双亲复合特性；</li>
	 *   <li>若未继承到特性则按野生规则小概率觉醒；已有 1~2 个特性时也有低概率额外突变出新特性（上限 4 个）。</li>
	 * </ul>
	 */
	private int inheritAttackEffectMask(int maskA, int maskB, boolean babyCombat, int babyMorph) {
		int shared = (maskA & maskB) & EFFECT_ALL_MASK;
		int unique = (maskA ^ maskB) & EFFECT_ALL_MASK;
		int result = 0;

		// 1. 双亲共有特性高概率继承
		for(int id = 1; id <= EFFECT_TYPE_COUNT; id++) {
			int bit = effectBit(id);
			if((shared & bit) != 0 && this.rand.nextInt(100) < 82) {
				result |= bit;
			}
		}

		// 2. 单亲独有特性按随机顺序依次尝试继承（数量越多递减概率越严，确保 2~4 重复合特性稀有而有价值）
		int[] uniqueIds = new int[EFFECT_TYPE_COUNT];
		int uniqueLen = 0;
		for(int id = 1; id <= EFFECT_TYPE_COUNT; id++) {
			if((unique & effectBit(id)) != 0) uniqueIds[uniqueLen++] = id;
		}
		for(int i = uniqueLen - 1; i > 0; i--) {
			int j = this.rand.nextInt(i + 1);
			int tmp = uniqueIds[i];
			uniqueIds[i] = uniqueIds[j];
			uniqueIds[j] = tmp;
		}
		for(int i = 0; i < uniqueLen; i++) {
			int curCount = Integer.bitCount(result);
			if(curCount >= 4) break;
			int chance = (curCount < 2) ? 48 : (curCount == 2 ? 30 : 12);
			if(this.rand.nextInt(100) < chance) {
				result |= effectBit(uniqueIds[i]);
			}
		}

		// 3. 自发突变：无特性时按正常概率觉醒，已有 1~2 个特性时极低概率再觉醒 1 个新特性
		int countNow = Integer.bitCount(result);
		if(countNow == 0) {
			result = rollAttackEffectMask(babyCombat, babyMorph);
		} else if(countNow == 1 && this.rand.nextInt(100) < (babyCombat ? 12 : 4)) {
			result |= effectBit(rollSingleEffectId(result));
		} else if(countNow == 2 && babyCombat && this.rand.nextInt(100) < (isEliteMorph(babyMorph) ? 10 : 6)) {
			result |= effectBit(rollSingleEffectId(result));
		}

		// 安全上限：最多 4 种特性
		while(Integer.bitCount(result) > 4) {
			int lowest = result & -result;
			result &= ~lowest;
		}
		return result & EFFECT_ALL_MASK;
	}

	private void applySpecialAttackEffect(EntityLivingBase foe) {
		int mask = getAttackEffectMask();
		if(mask == 0) return;

		byte primaryParticle = 0;
		if((mask & effectBit(EFFECT_POISON)) != 0) {
			foe.addPotionEffect(new PotionEffect(Potion.poison.id, 90, 1));
			primaryParticle = 20;
		}
		if((mask & effectBit(EFFECT_SLOW)) != 0) {
			foe.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 100, 1));
			if(primaryParticle == 0) primaryParticle = 21;
		}
		if((mask & effectBit(EFFECT_CORRODE)) != 0) {
			foe.addPotionEffect(new PotionEffect(Potion.weakness.id, 100, 0));
			foe.hurtResistantTime = 0;
			foe.attackEntityFrom(DamageSource.magic, 1.5F);
			if(primaryParticle == 0) primaryParticle = 22;
		}
		if((mask & effectBit(EFFECT_BLIND)) != 0) {
			foe.addPotionEffect(new PotionEffect(Potion.blindness.id, 60, 0));
			foe.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 0));
			if(primaryParticle == 0) primaryParticle = 23;
		}
		if((mask & effectBit(EFFECT_WITHER)) != 0) {
			foe.addPotionEffect(new PotionEffect(Potion.wither.id, 70, 0));
			primaryParticle = 24;
		}
		if((mask & effectBit(EFFECT_SCORCH)) != 0) {
			foe.setFire(4);
			if(primaryParticle == 0) primaryParticle = 25;
		}
		if((mask & effectBit(EFFECT_SHOCK)) != 0) {
			double kx = foe.posX - this.posX;
			double kz = foe.posZ - this.posZ;
			double kl = Math.sqrt(kx * kx + kz * kz);
			if(kl > 0.05D) {
				foe.motionX += (kx / kl) * 0.45D;
				foe.motionZ += (kz / kl) * 0.45D;
				foe.motionY = Math.max(foe.motionY, 0.24D);
			}
			foe.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 80, 1));
			if(primaryParticle == 0) primaryParticle = 26;
		}
		if((mask & effectBit(EFFECT_LEECH)) != 0) {
			this.heal(1.5F);
			if(primaryParticle == 0) primaryParticle = 27;
		}
		if((mask & effectBit(EFFECT_REND)) != 0) {
			if(this.rand.nextInt(100) < 35) {
				foe.hurtResistantTime = 0;
				foe.attackEntityFrom(DamageSource.causeMobDamage(this).setDamageBypassesArmor(), 3.0F);
				primaryParticle = 28;
			}
		}
		if(primaryParticle != 0) {
			this.worldObj.setEntityState(this, primaryParticle);
		}
	}

	@SuppressWarnings("unchecked")
	private EntityLivingBase findNearbyHostileAroundOwnerOrSelf(EntityPlayer owner, double radius) {
		AxisAlignedBB box = owner.boundingBox.expand(radius, radius, radius)
				.func_111270_a(this.boundingBox.expand(radius, radius, radius));
		List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		if(list == null || list.isEmpty()) return null;
		EntityLivingBase best = null;
		double bestSq = Double.MAX_VALUE;
		double maxSq = radius * radius;
		for(int i = 0; i < list.size(); i++) {
			EntityLivingBase e = list.get(i);
			if(e == null || e == this || e == owner || !e.isEntityAlive()) continue;
			if(e instanceof EntityPlayer) continue;
			if(e instanceof EntityAcidPetrel) continue;
			if(e instanceof EntityFluoriteGolem && ((EntityFluoriteGolem) e).isDormant()) continue;
			boolean isHostile = (e instanceof IMob)
					|| (e instanceof EntityCorroShrike)
					|| (e instanceof EntityNitrosylEel)
					|| (e instanceof EntitySeabedCentipede && ((EntitySeabedCentipede) e).isPollutionEnraged());
			if(!isHostile) continue;
			double dOwner = owner.getDistanceSqToEntity(e);
			double dSelf = this.getDistanceSqToEntity(e);
			if(dOwner > maxSq && dSelf > maxSq) continue;
			double score = Math.min(dOwner, dSelf);
			if(score < bestSq) {
				bestSq = score;
				best = e;
			}
		}
		return best;
	}

	public static boolean isOwnerInLiquid(EntityPlayer owner) {
		if(owner == null || owner.worldObj == null) return false;
		// 乘坐耐酸气垫船或原版船在水面/酸海航行时不算入水，允许宠物海鸥稳稳停在肩头同行
		if(owner.ridingEntity instanceof com.makentmgreatagain.europa.EntityAcidHoverboat
				|| owner.ridingEntity instanceof net.minecraft.entity.item.EntityBoat) {
			return false;
		}
		if(owner.isInWater() || owner.handleLavaMovement()) return true;
		int bx = MathHelper.floor_double(owner.posX);
		int byFeet = MathHelper.floor_double(owner.boundingBox != null ? owner.boundingBox.minY + 0.15D : owner.posY + 0.15D);
		int byHead = MathHelper.floor_double(owner.boundingBox != null ? owner.boundingBox.maxY - 0.15D : owner.posY + 1.5D);
		int bz = MathHelper.floor_double(owner.posZ);
		Block b0 = owner.worldObj.getBlock(bx, byFeet, bz);
		Block b1 = owner.worldObj.getBlock(bx, byHead, bz);
		return (b0 != null && b0.getMaterial().isLiquid()) || (b1 != null && b1.getMaterial().isLiquid());
	}

	/** 判断某格是否为非液体且无实心碰撞箱的可通行空间（兼容火把、灯具、开关门、标牌、电线等非完整方块）。 */
	public static boolean isPassableAirSpace(World world, int x, int y, int z) {
		if(world == null || y < 1 || y > 254 || !world.blockExists(x, y, z)) return false;
		Block b = world.getBlock(x, y, z);
		if(b == null || b.isAir(world, x, y, z)) return true;
		if(b.getMaterial() != null && b.getMaterial().isLiquid()) return false;
		return b.getCollisionBoundingBoxFromPool(world, x, y, z) == null;
	}

	/** 检测玩家周围环境是否允许海鸥飞过来或停靠在肩膀（非水中，且头顶/周围有足够开阔空间，排除逼仄 1×2 狭缝）。 */
	public static boolean canGullReachOrPerchOwner(World world, EntityPlayer owner) {
		if(world == null || owner == null || isOwnerInLiquid(owner)) return false;
		int ox = MathHelper.floor_double(owner.posX);
		int oy = MathHelper.floor_double(owner.posY);
		int oz = MathHelper.floor_double(owner.posZ);
		if(!world.blockExists(ox, oy, oz)) return false;
		if(!isPassableAirSpace(world, ox, oy + 1, oz)) return false;
		// 头顶有 ≥3 格净高（可停肩/盘旋），或头侧至少 2 个方向通透（非逼仄 1×2 单格矿道/气闸）
		if(isPassableAirSpace(world, ox, oy + 2, oz)) return true;
		int adjAir = 0;
		if(isPassableAirSpace(world, ox + 1, oy + 1, oz)) adjAir++;
		if(isPassableAirSpace(world, ox - 1, oy + 1, oz)) adjAir++;
		if(isPassableAirSpace(world, ox, oy + 1, oz + 1)) adjAir++;
		if(isPassableAirSpace(world, ox, oy + 1, oz - 1)) adjAir++;
		return adjAir >= 2;
	}

	/** 在玩家周围 4~7 格寻找无墙体阻隔、安全通透的空气出生点，供超距瞬移后优雅飞向主人。 */
	public static double[] findSafeArrivalSpotNear(World world, EntityPlayer owner) {
		if(world == null || owner == null || !canGullReachOrPerchOwner(world, owner)) return null;
		int ox = MathHelper.floor_double(owner.posX);
		int oy = MathHelper.floor_double(owner.posY);
		int oz = MathHelper.floor_double(owner.posZ);
		for(int attempt = 0; attempt < 18; attempt++) {
			double ang = (attempt / 18.0D) * Math.PI * 2.0D + world.rand.nextDouble() * 0.4D;
			double dist = (attempt < 12) ? (4.0D + world.rand.nextDouble() * 3.0D) : (1.8D + world.rand.nextDouble() * 2.0D);
			int sx = MathHelper.floor_double(owner.posX + Math.cos(ang) * dist);
			int sz = MathHelper.floor_double(owner.posZ + Math.sin(ang) * dist);
			for(int dy = 2; dy >= 0; dy--) {
				int sy = MathHelper.clamp_int(oy + dy, 3, 250);
				if(!world.blockExists(sx, sy, sz)) continue;
				if(world.isAirBlock(sx, sy, sz) && world.isAirBlock(sx, sy + 1, sz)) {
					Block below = world.getBlock(sx, sy - 1, sz);
					if(below == null || !below.getMaterial().isLiquid()) {
						Vec3 from = Vec3.createVectorHelper(owner.posX, owner.posY + 1.5D, owner.posZ);
						Vec3 to = Vec3.createVectorHelper(sx + 0.5D, sy + 0.5D, sz + 0.5D);
						if(world.rayTraceBlocks(from, to, false) == null) {
							return new double[] { sx + 0.5D, sy + 0.2D, sz + 0.5D };
						}
					}
				}
			}
		}
		if(world.isAirBlock(ox, oy + 1, oz)) {
			return new double[] { owner.posX, owner.posY + 1.4D, owner.posZ };
		}
		return null;
	}

	/**
	 * 主人下线（或暂不在线）时的乖巧留守行为：
	 * <ul>
	 *   <li>记住原地作为留守锚点，主动在附近寻找贴墙角落/檐下/高台稳固落脚点停靠；</li>
	 *   <li>停稳后面向开阔空间（背靠墙角）安静歇息；</li>
	 *   <li>每隔 20~45 秒有一定概率起飞换到附近的另一个角落停靠，不再像野鸟一样远飞或惊慌逃逸。</li>
	 * </ul>
	 */
	private void updateOwnerOfflineBehavior() {
		if(!this.offlineHomeSet) {
			this.offlineHomeSet = true;
			this.offlineHomeX = this.posX;
			this.offlineHomeY = this.posY;
			this.offlineHomeZ = this.posZ;
			this.hasOfflinePerch = false;
			this.offlineRelocateTimer = 400 + this.rand.nextInt(500);
			this.offlineSearchCooldown = 0;
			this.offlineFlyStuckTicks = 0;
			this.offlineCollideTicks = 0;
			this.failedOfflinePerchX = Integer.MIN_VALUE;
		}

		if(this.offlineSearchCooldown > 0) this.offlineSearchCooldown--;

		if(this.hasOfflinePerch && (((this.ticksExisted + this.getEntityId()) & 31) == 0)) {
			double[] recheck = resolveValidPerchPoint(this.offlinePerchX, this.offlinePerchY, this.offlinePerchZ);
			if(recheck == null) {
				this.hasOfflinePerch = false;
				this.offlineFlyStuckTicks = 0;
				this.offlineCollideTicks = 0;
			} else {
				this.offlinePerchCx = recheck[0];
				this.offlinePerchTopY = recheck[1];
				this.offlinePerchCz = recheck[2];
			}
		}

		if(!this.hasOfflinePerch && this.offlineSearchCooldown <= 0) {
			if(findOfflineCornerPerch(false) || findDirectGroundOfflinePerch()) {
				this.hasOfflinePerch = true;
				this.offlineFlyStuckTicks = 0;
				this.offlineCollideTicks = 0;
				this.offlineRelocateTimer = 400 + this.rand.nextInt(500);
			} else {
				this.offlineSearchCooldown = 40;
			}
		}

		if(this.hasOfflinePerch) {
			double dx = this.offlinePerchCx - this.posX;
			double dy = this.offlinePerchTopY - this.posY;
			double dz = this.offlinePerchCz - this.posZ;
			double hSq = dx * dx + dz * dz;
			if(hSq < 0.30D && Math.abs(dy) < 0.48D) {
				if(!isPerched() || Math.abs(dx) > 0.03D || Math.abs(dy) > 0.03D || Math.abs(dz) > 0.03D) {
					this.setPosition(this.offlinePerchCx, this.offlinePerchTopY, this.offlinePerchCz);
				}
				this.motionX = 0.0D;
				this.motionY = 0.0D;
				this.motionZ = 0.0D;
				this.onGround = true;
				this.offlineFlyStuckTicks = 0;
				this.offlineCollideTicks = 0;
				setFlightFlag(1, true);
				setFlightFlag(2, false);
				float yawDiff = MathHelper.wrapAngleTo180_float(this.offlinePerchFaceYaw - this.rotationYaw);
				this.rotationYaw += MathHelper.clamp_float(yawDiff, -8.0F, 8.0F);
				this.renderYawOffset = this.rotationYaw;

				this.offlineRelocateTimer--;
				if(this.offlineRelocateTimer <= 0) {
					// 65% 概率换到同空间内另一个可达角落，35% 概率继续赖在当前角落歇息
					if(this.rand.nextInt(100) < 65 && findOfflineCornerPerch(true)) {
						this.hasOfflinePerch = true;
						this.offlineFlyStuckTicks = 0;
						this.offlineCollideTicks = 0;
						this.offlineRelocateTimer = 420 + this.rand.nextInt(520);
						setFlightFlag(1, false);
						this.motionY = 0.14D;
					} else {
						this.offlineRelocateTimer = 340 + this.rand.nextInt(380);
					}
				}
			} else {
				this.offlineFlyStuckTicks++;
				if(this.isCollidedHorizontally || this.isCollidedVertically) {
					this.offlineCollideTicks++;
				} else if(this.offlineCollideTicks > 0) {
					this.offlineCollideTicks--;
				}
				if(this.offlineCollideTicks >= 35 || this.offlineFlyStuckTicks > 140) {
					// 顶撞天花板/墙面超过 ~1.7 秒立即拉黑该不可达落点并就近降落正下方，彻底杜绝室内贴顶乱窜！
					this.failedOfflinePerchX = this.offlinePerchX;
					this.failedOfflinePerchY = this.offlinePerchY;
					this.failedOfflinePerchZ = this.offlinePerchZ;
					this.hasOfflinePerch = false;
					this.offlineFlyStuckTicks = 0;
					this.offlineCollideTicks = 0;
					if(findDirectGroundOfflinePerch()) {
						this.hasOfflinePerch = true;
						this.offlineRelocateTimer = 360 + this.rand.nextInt(360);
					} else {
						this.offlineSearchCooldown = 25;
					}
				} else {
					setFlightFlag(1, false);
					setFlightFlag(2, dy < -1.5D && hSq < 16.0D);
					steerFlyToward(this.offlinePerchCx, this.offlinePerchTopY + 0.08D, this.offlinePerchCz,
							(hSq + dy * dy) < 4.0D ? 0.19D : 0.30D, 0.24D);
				}
			}
		} else {
			// 附近实在没有陆地/角落（如深海上空），保持原地高度轻柔低速悬停，绝不向上顶天花板
			setFlightFlag(1, false);
			setFlightFlag(2, false);
			this.orbitAngle += 0.035D * this.orbitDir;
			double tx = this.offlineHomeX + Math.cos(this.orbitAngle) * 2.5D;
			double tz = this.offlineHomeZ + Math.sin(this.orbitAngle) * 2.5D;
			double ty = this.offlineHomeY;
			steerFlyToward(tx, ty, tz, 0.18D, 0.14D);
		}
	}

	/** 射线校验从当前位置到目标落脚点之间无实心墙体/天花板阻挡，确保室内海鸥绝不选到屋顶或隔壁房间。 */
	private boolean hasClearFlightLine(double sx, double sy, double sz, double tx, double ty, double tz) {
		Vec3 start = Vec3.createVectorHelper(sx, sy, sz);
		Vec3 end = Vec3.createVectorHelper(tx, ty, tz);
		MovingObjectPosition hit = this.worldObj.func_147447_a(start, end, false, true, false);
		return hit == null;
	}

	/** 就近正下方及周边 2 格内寻找可直接垂降的实心落脚点（室内防卡兜底）。 */
	private boolean findDirectGroundOfflinePerch() {
		int cx = MathHelper.floor_double(this.posX);
		int cy = MathHelper.floor_double(this.posY);
		int cz = MathHelper.floor_double(this.posZ);
		for(int r = 0; r <= 2; r++) {
			for(int dx = -r; dx <= r; dx++) {
				for(int dz = -r; dz <= r; dz++) {
					if(Math.abs(dx) != r && Math.abs(dz) != r) continue;
					int x = cx + dx;
					int z = cz + dz;
					if(!this.worldObj.blockExists(x, Math.max(2, cy), z)) continue;
					for(int dy = 0; dy >= -8; dy--) {
						int y = cy + dy;
						if(y < 2) break;
						double[] pt = resolveAvailablePerchPoint(x, y, z);
						if(pt == null) continue;
						if(!hasClearFlightLine(this.posX, this.posY + 0.25D, this.posZ, pt[0], pt[1] + 0.30D, pt[2])) {
							continue;
						}
						this.offlinePerchX = x;
						this.offlinePerchY = y;
						this.offlinePerchZ = z;
						this.offlinePerchCx = pt[0];
						this.offlinePerchTopY = pt[1];
						this.offlinePerchCz = pt[2];
						this.offlinePerchFaceYaw = this.rotationYaw;
						return true;
					}
				}
			}
		}
		return false;
	}

	/** 在留守锚点 9 格范围内搜寻视线直达、无天花板阻隔的角落/靠墙/台面停栖点。 */
	private boolean findOfflineCornerPerch(boolean preferDifferent) {
		int hx = MathHelper.floor_double(this.offlineHomeX);
		int hy = MathHelper.floor_double(this.offlineHomeY);
		int hz = MathHelper.floor_double(this.offlineHomeZ);

		double bestScore = -1.0E9D;
		int bestX = 0, bestY = 0, bestZ = 0;
		double[] bestPt = null;
		float bestFaceYaw = this.rotationYaw;

		for(int dx = -9; dx <= 9; dx++) {
			for(int dz = -9; dz <= 9; dz++) {
				int dist2 = dx * dx + dz * dz;
				if(dist2 > 81) continue;
				int x = hx + dx;
				int z = hz + dz;
				if(!this.worldObj.blockExists(x, Math.max(4, hy), z)) continue;

				// 完整扫描室内地板到台面 (dy=-4..+2)，绝不在首层屋顶处提前 break 而漏掉房间地面！
				for(int dy = -4; dy <= 2; dy++) {
					int y = MathHelper.clamp_int(hy + dy, 4, 248);
					if(x == this.failedOfflinePerchX && y == this.failedOfflinePerchY && z == this.failedOfflinePerchZ) {
						continue;
					}
					if(preferDifferent && this.hasOfflinePerch
							&& x == this.offlinePerchX && y == this.offlinePerchY && z == this.offlinePerchZ) {
						continue;
					}
					double[] pt = resolveAvailablePerchPoint(x, y, z);
					if(pt == null) continue;

					// 必须与当前位置之间直线无实心墙体/天花板阻挡，杜绝试图穿墙/顶天花板去屋顶
					if(!hasClearFlightLine(this.posX, this.posY + 0.30D, this.posZ, pt[0], pt[1] + 0.35D, pt[2])) {
						continue;
					}

					// 统计落脚点上方 (y+1) 四周的实心墙体数：>=2 视为真正内墙角，==1 视为靠墙边沿
					int wallCount = 0;
					double openX = 0.0D;
					double openZ = 0.0D;
					if(isCornerWallBlock(x + 1, y + 1, z)) { wallCount++; openX -= 1.0D; }
					if(isCornerWallBlock(x - 1, y + 1, z)) { wallCount++; openX += 1.0D; }
					if(isCornerWallBlock(x, y + 1, z + 1)) { wallCount++; openZ -= 1.0D; }
					if(isCornerWallBlock(x, y + 1, z - 1)) { wallCount++; openZ += 1.0D; }

					double score = 0.0D;
					if(wallCount >= 2) score += 6.5D;
					else if(wallCount == 1) score += 2.5D;

					if(!this.worldObj.canBlockSeeTheSky(x, y + 1, z)) {
						score += 2.5D; // 室内/屋檐下更有安全感
					}
					if(dy >= -2 && dy <= 1) {
						score += 1.5D; // 偏好同层地板、箱顶与机台，避免高飞贴顶
					}
					score -= Math.sqrt(dist2) * 0.30D;
					if(preferDifferent && this.hasOfflinePerch) {
						double moved = Math.abs(x - this.offlinePerchX) + Math.abs(z - this.offlinePerchZ);
						if(moved >= 2.0D) score += 1.8D;
					}
					score += this.rand.nextDouble() * 1.4D;

					if(score > bestScore) {
						bestScore = score;
						bestX = x; bestY = y; bestZ = z;
						bestPt = pt;
						if(openX * openX + openZ * openZ > 0.01D) {
							bestFaceYaw = (float) (Math.atan2(openZ, openX) * 180.0D / Math.PI) - 90.0F;
						} else {
							bestFaceYaw = this.rand.nextFloat() * 360.0F;
						}
					}
				}
			}
		}

		if(bestPt != null) {
			this.offlinePerchX = bestX;
			this.offlinePerchY = bestY;
			this.offlinePerchZ = bestZ;
			this.offlinePerchCx = bestPt[0];
			this.offlinePerchTopY = bestPt[1];
			this.offlinePerchCz = bestPt[2];
			this.offlinePerchFaceYaw = bestFaceYaw;
			return true;
		}
		return false;
	}

	private boolean isCornerWallBlock(int x, int y, int z) {
		Block b = this.worldObj.getBlock(x, y, z);
		if(b == null || b == Blocks.air) return false;
		Material m = b.getMaterial();
		return m != null && m.isSolid() && !m.isLiquid();
	}

	/** 客户端驱动（仅限驯服海鸥）：停栖/落肩时自然轮播理羽、抖毛、单翼伸懒腰、好奇歪头、鸣叫摆尾与角落打盹。 */
	private void tickTamedClientIdleAnimations() {
		if(!isTamed()) {
			this.tameIdleAnimType = IDLE_ANIM_NONE;
			this.tameIdleAnimAge = 0;
			this.prevTameIdleAnimAge = 0;
			return;
		}
		boolean perchedNow = isPerched() || isShoulderPerched();
		if(!perchedNow || isPeckingVisual() || this.happyAnimTicks > 0) {
			this.tameIdleAnimType = IDLE_ANIM_NONE;
			this.tameIdleAnimAge = 0;
			this.prevTameIdleAnimAge = 0;
			if(this.tameIdleAnimCooldown < 35) this.tameIdleAnimCooldown = 35;
			return;
		}

		if(this.tameIdleAnimType != IDLE_ANIM_NONE) {
			this.prevTameIdleAnimAge = this.tameIdleAnimAge;
			this.tameIdleAnimAge++;
			// 轻柔鸣叫摆尾时偶发 1 颗小音符粒子，增强灵动细节
			if(this.tameIdleAnimType == IDLE_ANIM_CHIRP_NOD && this.tameIdleAnimAge == 6 && this.rand.nextInt(3) == 0) {
				this.worldObj.spawnParticle("note",
						this.posX + (this.rand.nextDouble() - 0.5D) * 0.25D,
						this.posY + 0.55D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 0.25D,
						0.45D + this.rand.nextDouble() * 0.35D, 0.0D, 0.0D);
			}
			if(this.tameIdleAnimAge >= this.tameIdleAnimDuration) {
				this.tameIdleAnimType = IDLE_ANIM_NONE;
				this.tameIdleAnimAge = 0;
				this.prevTameIdleAnimAge = 0;
				this.tameIdleAnimCooldown = 65 + this.rand.nextInt(105); // 3.2~8.5 秒间隔
			}
			return;
		}

		if(this.tameIdleAnimCooldown > 0) {
			this.tameIdleAnimCooldown--;
			return;
		}

		boolean onShoulder = isShoulderPerched();
		int sSide = getShoulderSide();
		int roll = this.rand.nextInt(onShoulder ? 100 : 118);
		if(roll < 24) {
			// 理羽：停肩时只朝外侧翼根理羽，绝不转头穿进玩家脸部
			if(onShoulder) {
				this.tameIdleAnimType = (sSide == 1) ? IDLE_ANIM_PREEN_LEFT : IDLE_ANIM_PREEN_RIGHT;
			} else {
				this.tameIdleAnimType = this.rand.nextBoolean() ? IDLE_ANIM_PREEN_LEFT : IDLE_ANIM_PREEN_RIGHT;
			}
			this.tameIdleAnimDuration = 44 + this.rand.nextInt(16);
		} else if(roll < 44) {
			// 蓬羽抖毛
			this.tameIdleAnimType = IDLE_ANIM_FLUFF_SHAKE;
			this.tameIdleAnimDuration = 26;
		} else if(roll < 64) {
			// 单侧优雅伸懒腰（停肩时只展外侧翼，不打玩家脸）
			this.tameIdleAnimType = IDLE_ANIM_WING_STRETCH;
			this.tameStretchSide = onShoulder ? ((sSide == 1) ? 1 : -1) : (this.rand.nextBoolean() ? 1 : -1);
			this.tameIdleAnimDuration = 42;
		} else if(roll < 84) {
			// 好奇大歪头 + 小踏步
			this.tameIdleAnimType = IDLE_ANIM_CURIOUS_TILT;
			this.tameStretchSide = this.rand.nextBoolean() ? 1 : -1;
			this.tameIdleAnimDuration = 38;
		} else if(roll < 100) {
			// 欢快连点鸣叫摆尾
			this.tameIdleAnimType = IDLE_ANIM_CHIRP_NOD;
			this.tameIdleAnimDuration = 24;
		} else {
			// 地面/角落惬意缩脖打盹
			this.tameIdleAnimType = IDLE_ANIM_DOZE;
			this.tameIdleAnimDuration = 76 + this.rand.nextInt(36);
		}
		this.tameIdleAnimAge = 0;
		this.prevTameIdleAnimAge = 0;
	}

	/** 当主人进入水中/狭窄区时，在海鸥或入口附近寻找距离最近的干燥安全停栖点。 */
	private boolean findSafeWaitPerchNear(EntityPlayer owner) {
		int cx = MathHelper.floor_double(this.posX);
		int cy = MathHelper.floor_double(this.posY);
		int cz = MathHelper.floor_double(this.posZ);
		double bestScore = Double.MAX_VALUE;
		int bestX = 0, bestY = 0, bestZ = 0;
		double[] bestPt = null;

		for(int dx = -10; dx <= 10; dx += 2) {
			for(int dz = -10; dz <= 10; dz += 2) {
				int x = cx + dx;
				int z = cz + dz;
				if(!this.worldObj.blockExists(x, Math.max(4, cy), z)) continue;
				for(int dy = 4; dy >= -4; dy--) {
					int y = MathHelper.clamp_int(cy + dy, 4, 248);
					double[] pt = resolveAvailablePerchPoint(x, y, z);
					if(pt != null) {
						double dOwner = owner.getDistanceSq(pt[0], pt[1], pt[2]);
						double dSelf = this.getDistanceSq(pt[0], pt[1], pt[2]);
						double sc = dOwner * 0.6D + dSelf * 0.4D;
						if(sc < bestScore) {
							bestScore = sc;
							bestX = x; bestY = y; bestZ = z;
							bestPt = pt;
						}
						break;
					}
				}
			}
		}
		if(bestPt != null) {
			this.safePerchX = bestX;
			this.safePerchY = bestY;
			this.safePerchZ = bestZ;
			this.safePerchCx = bestPt[0];
			this.safePerchTopY = bestPt[1];
			this.safePerchCz = bestPt[2];
			return true;
		}
		return false;
	}

	/** 设为原地停留时，先检测正下方 0~6 格，再向外搜索 4 格内最近且绝不穿模的平整实心顶面。 */
	private boolean findStayPerchNearSelf() {
		int cx = MathHelper.floor_double(this.posX);
		int cy = MathHelper.floor_double(this.posY);
		int cz = MathHelper.floor_double(this.posZ);

		// 优先正下方直接落脚（且未被其他海鸥占用）
		for(int dy = 0; dy >= -6; dy--) {
			int y = MathHelper.clamp_int(cy + dy, 2, 250);
			double[] pt = resolveAvailablePerchPoint(cx, y, cz);
			if(pt != null) {
				this.stayPerchX = cx;
				this.stayPerchY = y;
				this.stayPerchZ = cz;
				this.stayPerchCx = pt[0];
				this.stayPerchTopY = pt[1];
				this.stayPerchCz = pt[2];
				return true;
			}
		}

		// 若正下方为栅栏/机器边缘/液体/墙角挤占或已有同伴，就近找最近的空闲无碰撞安全停靠块
		double bestDistSq = Double.MAX_VALUE;
		int bestX = 0, bestY = 0, bestZ = 0;
		double[] bestPt = null;
		for(int dx = -4; dx <= 4; dx++) {
			for(int dz = -4; dz <= 4; dz++) {
				int x = cx + dx;
				int z = cz + dz;
				if(!this.worldObj.blockExists(x, Math.max(2, cy), z)) continue;
				for(int dy = 2; dy >= -5; dy--) {
					int y = MathHelper.clamp_int(cy + dy, 2, 250);
					double[] pt = resolveAvailablePerchPoint(x, y, z);
					if(pt != null) {
						double dSq = this.getDistanceSq(pt[0], pt[1], pt[2]);
						if(dSq < bestDistSq) {
							bestDistSq = dSq;
							bestX = x; bestY = y; bestZ = z;
							bestPt = pt;
						}
						break;
					}
				}
			}
		}
		if(bestPt != null) {
			this.stayPerchX = bestX;
			this.stayPerchY = bestY;
			this.stayPerchZ = bestZ;
			this.stayPerchCx = bestPt[0];
			this.stayPerchTopY = bestPt[1];
			this.stayPerchCz = bestPt[2];
			return true;
		}
		return false;
	}

	@Override
	protected void steerFlyToward(double tx, double ty, double tz, double speed, double accel) {
		boolean precisionLanding = (this.aiState == STATE_APPROACHING_PERCH
				|| this.aiState == STATE_APPROACHING_SHOULDER
				|| this.aiState == STATE_STAY_PERCH
				|| this.aiState == STATE_WAIT_SAFE_PERCH);
		double effSpeed = precisionLanding ? (speed * Math.min(1.18D, getFlightSpeedMult())) : Math.min(1.02D, speed * getFlightSpeedMult());
		double effAccel = precisionLanding ? Math.min(0.42D, accel * Math.min(1.25D, getAgilityMult())) : Math.min(0.58D, accel * getAgilityMult());

		double dx = tx - this.posX;
		double dy = ty - this.posY;
		double dz = tz - this.posZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if(len < 0.001D) return;
		double vx = (dx / len) * effSpeed;
		double vy = (dy / len) * effSpeed;
		double vz = (dz / len) * effSpeed;
		this.motionX += (vx - this.motionX) * effAccel;
		this.motionY += (vy - this.motionY) * effAccel;
		this.motionZ += (vz - this.motionZ) * effAccel;
		float maxTurn = (float) Math.min(42.0D, 18.0D * getAgilityMult());
		faceDirection(this.motionX, this.motionZ, maxTurn);
	}

	public static double[] computeShoulderPos(EntityPlayer owner, int side, float bodyYaw, boolean clientSide) {
		float yawRad = bodyYaw * (float) (Math.PI / 180.0D);
		// side=1 左肩, side=2 右肩；外偏 0.45 格避开玩家头部，蹲下时随肩膀同步下沉
		double sideSign = (side == 1) ? 1.0D : -1.0D;
		double rightX = Math.cos(yawRad);
		double rightZ = Math.sin(yawRad);
		double fwdX = -Math.sin(yawRad);
		double fwdZ = Math.cos(yawRad);

		double feetY = clientSide ? (owner.boundingBox != null ? owner.boundingBox.minY : (owner.posY - owner.yOffset)) : owner.posY;
		double crouchOffset = owner.isSneaking() ? -0.22D : 0.0D;
		double sitOffset = (owner.ridingEntity != null) ? -0.22D : 0.0D;
		double sx = owner.posX + rightX * (0.45D * sideSign) - fwdX * 0.02D;
		double sy = feetY + 1.44D + crouchOffset + sitOffset;
		double sz = owner.posZ + rightZ * (0.45D * sideSign) - fwdZ * 0.02D;
		return new double[] { sx, sy, sz };
	}

	@SuppressWarnings("unchecked")
	private boolean isShoulderSideFree(EntityPlayer owner, int side) {
		List<EntityAcidPetrel> peers = this.worldObj.getEntitiesWithinAABB(
				EntityAcidPetrel.class, owner.boundingBox.expand(64.0D, 48.0D, 64.0D));
		if(peers != null) {
			for(int i = 0; i < peers.size(); i++) {
				EntityAcidPetrel g = peers.get(i);
				if(g == this || !g.isOwner(owner)) continue;
				if(g.getShoulderSide() == side) return false;
				if(g.aiState == STATE_APPROACHING_SHOULDER && g.targetShoulderSide == side) return false;
			}
		}
		return true;
	}

	@SuppressWarnings("unchecked")
	private int pickAvailableShoulderSide(EntityPlayer owner) {
		boolean leftTaken = false;
		boolean rightTaken = false;
		List<EntityAcidPetrel> peers = this.worldObj.getEntitiesWithinAABB(
				EntityAcidPetrel.class, owner.boundingBox.expand(64.0D, 48.0D, 64.0D));
		if(peers != null) {
			for(int i = 0; i < peers.size(); i++) {
				EntityAcidPetrel g = peers.get(i);
				if(g == this || !g.isOwner(owner)) continue;
				if(g.getShoulderSide() == 1 || (g.aiState == STATE_APPROACHING_SHOULDER && g.targetShoulderSide == 1)) leftTaken = true;
				if(g.getShoulderSide() == 2 || (g.aiState == STATE_APPROACHING_SHOULDER && g.targetShoulderSide == 2)) rightTaken = true;
			}
		}
		if(!leftTaken) return 1;
		if(!rightTaken) return 2;
		return 0;
	}

	// ---- 野生酸海鸥：4 格内非潜行靠近惊飞 + 盘旋与院子停栖 ----

	private void updateWildBehavior() {
		if(this.orbitCenterY < 1.0D) {
			this.orbitCenterX = this.posX;
			this.orbitCenterY = Math.max(this.posY + 5.0D, EuropaLostMode.SEA_LEVEL + 13.0D);
			this.orbitCenterZ = this.posZ;
		}

		// 野生酸海鸥任何低空/停栖状态下，非潜行玩家靠近 4 格内立即惊飞！
		if(((this.ticksExisted + this.getEntityId()) & 3) == 0) {
			EntityPlayer near = this.worldObj.getClosestPlayerToEntity(this, 4.0D);
			if(near != null && !near.isSneaking() && !near.capabilities.isCreativeMode) {
				if(this.aiState == STATE_PERCHED || this.aiState == STATE_APPROACHING_PERCH) {
					takeOffFrightened();
					return;
				} else {
					double awayX = this.posX - near.posX;
					double awayZ = this.posZ - near.posZ;
					double d = Math.max(0.1D, Math.sqrt(awayX * awayX + awayZ * awayZ));
					this.motionX = (awayX / d) * 0.45D;
					this.motionY = 0.38D;
					this.motionZ = (awayZ / d) * 0.45D;
				}
			}
		}

		if(this.aiState == STATE_PERCHED) {
			setFlightFlag(1, true);
			setFlightFlag(2, false);

			if(((this.ticksExisted + this.getEntityId()) & 7) == 0) {
				Block under = this.worldObj.getBlock(
						MathHelper.floor_double(this.posX),
						MathHelper.floor_double(this.posY - 0.3D),
						MathHelper.floor_double(this.posZ));
				if(under == null || !under.getMaterial().isSolid() || isWindStormNow()) {
					takeOffFrightened();
					return;
				}
			}

			if((this.ticksExisted % 40) == 0 && this.rand.nextInt(2) == 0) {
				this.rotationYawHead = this.renderYawOffset + (this.rand.nextFloat() - 0.5F) * 70.0F;
			}
			if(this.onGround && (this.ticksExisted % 80) == 0 && this.rand.nextInt(3) == 0) {
				this.motionY = 0.14D;
				this.worldObj.playSoundAtEntity(this, "mob.chicken.say", 0.20F, 1.70F + this.rand.nextFloat() * 0.20F);
			}

			this.stateTimer--;
			if(this.stateTimer <= 0) {
				takeOffFrightened();
			}
			return;
		}

		setFlightFlag(1, false);

		if(this.aiState == STATE_APPROACHING_PERCH) {
			this.stateTimer--;
			if(this.stateTimer <= 0 || (((this.ticksExisted + this.getEntityId()) & 15) == 0 && resolveValidPerchPoint(this.perchX, this.perchY, this.perchZ) == null)) {
				this.aiState = STATE_SOARING;
				this.stateTimer = 120 + this.rand.nextInt(100);
				return;
			}

			double tx = this.wildPerchCx;
			double ty = this.wildPerchTopY + 0.04D;
			double tz = this.wildPerchCz;
			double distSq = this.getDistanceSq(tx, ty, tz);
			if(distSq < 0.45D) {
				this.aiState = STATE_PERCHED;
				this.setPosition(this.wildPerchCx, this.wildPerchTopY, this.wildPerchCz);
				this.motionX = 0.0D;
				this.motionY = 0.0D;
				this.motionZ = 0.0D;
				setFlightFlag(1, true);
				setFlightFlag(2, false);
				this.stateTimer = 220 + this.rand.nextInt(280);
				return;
			}
			boolean braking = distSq < 12.0D;
			setFlightFlag(2, !braking && this.motionY < -0.02D);
			double approachSpeed = braking ? 0.20D : 0.42D;
			steerFlyToward(tx, ty, tz, approachSpeed, braking ? 0.28D : 0.18D);
			return;
		}

		this.glideCycle++;
		boolean gliding = (this.glideCycle % 95) > 30 && this.motionY <= 0.08D;
		setFlightFlag(2, gliding);

		if(((this.ticksExisted + this.getEntityId()) % 60) == 0) {
			EntityPlayer p = this.worldObj.getClosestPlayerToEntity(this, 48.0D);
			if(p != null) {
				this.orbitCenterX += (p.posX - this.orbitCenterX) * 0.40D;
				this.orbitCenterZ += (p.posZ - this.orbitCenterZ) * 0.40D;
				double baseY = Math.max(p.posY + 9.0D, EuropaLostMode.SEA_LEVEL + 11.0D);
				this.orbitCenterY = Math.min(baseY + 9.0D, Math.max(baseY, this.orbitCenterY));
			}
		}

		double speedBonus = (getMorphType() == MORPH_BROADWING) ? 0.04D : 0.0D;
		this.orbitAngle += 0.048D * this.orbitDir;
		double tx = this.orbitCenterX + Math.cos(this.orbitAngle) * this.orbitRadius;
		double tz = this.orbitCenterZ + Math.sin(this.orbitAngle) * this.orbitRadius;
		double ty = this.orbitCenterY + Math.sin(this.orbitAngle * 2.0D) * 2.6D;

		steerFlyToward(tx, ty, tz, (gliding ? 0.40D : 0.46D) + speedBonus, 0.15D);

		if(this.isCollidedHorizontally) {
			this.orbitDir = -this.orbitDir;
			this.motionY += 0.18D;
		}

		this.stateTimer--;
		if(this.stateTimer <= 0 && !isWindStormNow()) {
			if(tryPickPerchSpot()) {
				this.aiState = STATE_APPROACHING_PERCH;
				this.stateTimer = 160;
			} else {
				this.stateTimer = 80 + this.rand.nextInt(80);
			}
		}
	}

	private boolean isWindStormNow() {
		if(this.worldObj == null || !EuropaLostMode.isEuropaWorld(this.worldObj)) return false;
		EuropaStormManager.StormData data = EuropaStormManager.getData(this.worldObj);
		return data != null && data.state == EuropaStormManager.STATE_STORM;
	}

	private boolean tryPickPerchSpot() {
		int cx = MathHelper.floor_double(this.posX);
		int cz = MathHelper.floor_double(this.posZ);
		EntityPlayer near = this.worldObj.getClosestPlayerToEntity(this, 40.0D);
		if(near != null && this.rand.nextInt(4) != 0) {
			cx = MathHelper.floor_double(near.posX);
			cz = MathHelper.floor_double(near.posZ);
		}

		int minY = EuropaLostMode.SEA_LEVEL;
		for(int attempt = 0; attempt < 12; attempt++) {
			int rx = cx + this.rand.nextInt(25) - 12;
			int rz = cz + this.rand.nextInt(25) - 12;
			if(!this.worldObj.blockExists(rx, minY, rz)) continue;
			int topY = this.worldObj.getTopSolidOrLiquidBlock(rx, rz) - 1;
			if(topY < minY || topY > 140) continue;
			double[] pt = resolveValidPerchPoint(rx, topY, rz);
			if(pt != null) {
				this.perchX = rx;
				this.perchY = topY;
				this.perchZ = rz;
				this.wildPerchCx = pt[0];
				this.wildPerchTopY = pt[1];
				this.wildPerchCz = pt[2];
				return true;
			}
		}
		return false;
	}

	/**
	 * 精准校验某方块是否适合海鸥降落停栖：
	 * <ul>
	 *   <li>必须有足够宽大的实心碰撞顶面（排除栅栏 1.5 高碰撞、细管/玻璃板、非实心块）；</li>
	 *   <li>按碰撞箱实际 topY 构造海鸥站立 AABB，校验四周与头顶完全无方块重叠、无液体，彻底杜绝卡进方块。</li>
	 * </ul>
	 */
	@SuppressWarnings("unchecked")
	private double[] resolveValidPerchPoint(int x, int y, int z) {
		if(this.worldObj == null || !this.worldObj.blockExists(x, y, z)) return null;
		Block b = this.worldObj.getBlock(x, y, z);
		if(b == null || b.isAir(this.worldObj, x, y, z)
				|| !b.getMaterial().isSolid()
				|| b.getMaterial().isLiquid()
				|| b.getMaterial().isReplaceable()) {
			return null;
		}

		// 先刷新方块状态边界并通过真实物理碰撞接口 addCollisionBoxesToList 采样，彻底避免半砖/格栅/楼梯/多方块脏边界导致穿模
		b.setBlockBoundsBasedOnState(this.worldObj, x, y, z);
		AxisAlignedBB queryBox = AxisAlignedBB.getBoundingBox(x, y, z, x + 1.0D, y + 1.6D, z + 1.0D);
		List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>();
		b.addCollisionBoxesToList(this.worldObj, x, y, z, queryBox, boxes, this);
		if(boxes.isEmpty()) return null;

		AxisAlignedBB bestBox = null;
		for(int i = 0; i < boxes.size(); i++) {
			AxisAlignedBB box = boxes.get(i);
			if(box == null) continue;
			// 若该方块任意碰撞体高于 y+1.02（如栅栏 1.5），直接拒绝
			if(box.maxY > y + 1.02D) return null;
			if((box.maxX - box.minX) >= 0.48D && (box.maxZ - box.minZ) >= 0.48D && box.maxY >= y + 0.12D) {
				if(bestBox == null || box.maxY > bestBox.maxY) {
					bestBox = box;
				}
			}
		}
		if(bestBox == null) return null;

		double cx = (bestBox.minX + bestBox.maxX) * 0.5D;
		double cz = (bestBox.minZ + bestBox.maxZ) * 0.5D;
		double topY = bestBox.maxY;

		double halfW = Math.max(0.32D, this.width * 0.52D);
		double h = Math.max(0.58D, this.height + 0.12D);
		// 从顶面略上方 0.02 格开始检测上方与四周空间是否完全净空、无阻挡无液体
		AxisAlignedBB standBox = AxisAlignedBB.getBoundingBox(
				cx - halfW, topY + 0.02D, cz - halfW,
				cx + halfW, topY + 0.02D + h, cz + halfW);

		if(this.worldObj.isAnyLiquid(standBox)) return null;
		List<?> cols = this.worldObj.getCollidingBoundingBoxes(this, standBox);
		if(cols != null && !cols.isEmpty()) return null;

		Block above = this.worldObj.getBlock(x, y + 1, z);
		if(above != null && (above.getMaterial().isLiquid() || above.isOpaqueCube())) return null;

		return new double[] { cx, topY, cz };
	}

	private boolean isValidPerchBlock(int x, int y, int z) {
		return resolveValidPerchPoint(x, y, z) != null;
	}

	@Override
	public void moveEntityWithHeading(float strafe, float forward) {
		if(isShoulderPerched()) {
			this.motionX = 0.0D;
			this.motionY = 0.0D;
			this.motionZ = 0.0D;
			return;
		}
		boolean bypassVehicleHull = false;
		if(!this.worldObj.isRemote && isTamed() && this.aiState == STATE_APPROACHING_SHOULDER && this.boundingBox != null) {
			EntityPlayer owner = getOwnerPlayer();
			if(owner != null && owner.ridingEntity != null && owner.ridingEntity.boundingBox != null) {
				AxisAlignedBB nextBox = this.boundingBox.addCoord(this.motionX, this.motionY, this.motionZ);
				if(nextBox.intersectsWith(owner.ridingEntity.boundingBox.expand(0.5D, 0.5D, 0.5D))
						&& !hasSolidBlockInAABB(nextBox)) {
					bypassVehicleHull = true;
				}
			}
		}
		this.noClip = bypassVehicleHull;
		if(isPerched() && this.onGround) {
			this.motionX = 0.0D;
			this.motionY = 0.0D;
			this.motionZ = 0.0D;
			return;
		}
		super.moveEntityWithHeading(strafe, forward);
		if(bypassVehicleHull) {
			this.noClip = false;
		}
	}

	private boolean hasSolidBlockInAABB(AxisAlignedBB box) {
		int minX = MathHelper.floor_double(box.minX);
		int maxX = MathHelper.floor_double(box.maxX);
		int minY = MathHelper.floor_double(box.minY);
		int maxY = MathHelper.floor_double(box.maxY);
		int minZ = MathHelper.floor_double(box.minZ);
		int maxZ = MathHelper.floor_double(box.maxZ);
		for(int x = minX; x <= maxX; x++) {
			for(int y = minY; y <= maxY; y++) {
				for(int z = minZ; z <= maxZ; z++) {
					Block b = this.worldObj.getBlock(x, y, z);
					if(b != null && !b.isAir(this.worldObj, x, y, z)) {
						AxisAlignedBB bb = b.getCollisionBoundingBoxFromPool(this.worldObj, x, y, z);
						if(bb != null && bb.intersectsWith(box)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setInteger("ColorVariant", getColorVariant());
		nbt.setInteger("MorphType", getMorphType());
		nbt.setInteger("AttackEffect", getAttackEffect());
		nbt.setInteger("AttackEffectMask", getAttackEffectMask());
		nbt.setBoolean("CombatTalons", hasCombatBeakTalons());
		nbt.setBoolean("IsBaby", isBabyGull());
		nbt.setInteger("GrowingAge", this.growingAge);
		nbt.setBoolean("Tamed", isTamed());
		nbt.setBoolean("Staying", isStaying());
		nbt.setInteger("WhistleOrder", this.whistleOrder);
		nbt.setString("OwnerUUID", this.ownerUUID != null ? this.ownerUUID : "");
		nbt.setString("OwnerName", this.ownerName != null ? this.ownerName : "");
		nbt.setInteger("Affinity", getAffinity());
		nbt.setInteger("Hunger", getHunger());
		nbt.setInteger("BreedCD", this.breedingCooldown);
		nbt.setString("ParentA", this.parentAUUID != null ? this.parentAUUID : "");
		nbt.setString("ParentB", this.parentBUUID != null ? this.parentBUUID : "");
		nbt.setInteger("RecallGen", this.recallGen);
		nbt.setInteger("BaseMaxHP", this.baseMaxHealth);
		nbt.setInteger("BaseDefPct", this.baseDefensePct);
		nbt.setInteger("BaseSpdPct", this.baseSpeedPct);
		nbt.setInteger("BaseAgiPct", this.baseAgilityPct);
		nbt.setFloat("BaseAtk", this.baseAttackDmg);

		NBTTagList lootList = new NBTTagList();
		for(int i = 0; i < this.carriedLoot.length; i++) {
			if(this.carriedLoot[i] != null && this.carriedLoot[i].stackSize > 0) {
				NBTTagCompound itemTag = new NBTTagCompound();
				itemTag.setByte("Slot", (byte) i);
				this.carriedLoot[i].writeToNBT(itemTag);
				lootList.appendTag(itemTag);
			}
		}
		nbt.setTag("CarriedLoot", lootList);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		if(nbt.hasKey("ColorVariant")) setColorVariant(nbt.getInteger("ColorVariant"));
		if(nbt.hasKey("MorphType")) setMorphType(nbt.getInteger("MorphType"));
		if(nbt.hasKey("CombatTalons")) setHasCombatBeakTalons(nbt.getBoolean("CombatTalons"));
		if(nbt.hasKey("AttackEffectMask")) {
			setAttackEffectMask(nbt.getInteger("AttackEffectMask"));
		} else if(nbt.hasKey("AttackEffect")) {
			setAttackEffect(nbt.getInteger("AttackEffect"));
		} else {
			setAttackEffectMask(rollAttackEffectMask(hasCombatBeakTalons(), getMorphType()));
		}
		if(nbt.hasKey("BaseMaxHP")) {
			this.baseMaxHealth = MathHelper.clamp_int(nbt.getInteger("BaseMaxHP"), 12, 30);
			this.baseDefensePct = MathHelper.clamp_int(nbt.getInteger("BaseDefPct"), 5, 30);
			this.baseSpeedPct = MathHelper.clamp_int(nbt.getInteger("BaseSpdPct"), 85, 126);
			this.baseAgilityPct = MathHelper.clamp_int(nbt.getInteger("BaseAgiPct"), 85, 128);
			this.baseAttackDmg = nbt.hasKey("BaseAtk") ? MathHelper.clamp_float(nbt.getFloat("BaseAtk"), 3.0F, 8.5F) : 4.5F;
		} else {
			rollIndividualStats(getMorphType());
		}
		setBabyGull(nbt.getBoolean("IsBaby"));
		this.growingAge = nbt.getInteger("GrowingAge");
		boolean tamed = nbt.getBoolean("Tamed");
		setTraitFlag(FLAG_TAMED, tamed);
		setTraitFlag(FLAG_STAYING, nbt.getBoolean("Staying"));
		if(nbt.hasKey("WhistleOrder")) {
			this.whistleOrder = nbt.getInteger("WhistleOrder");
		} else {
			this.whistleOrder = isStaying() ? ORDER_STAY
					: (nbt.getBoolean("PatrolGuard") ? ORDER_PATROL : ORDER_SHOULDER);
		}
		this.ownerUUID = nbt.getString("OwnerUUID");
		this.ownerName = nbt.getString("OwnerName");
		setAffinity(nbt.getInteger("Affinity"));
		setHunger(nbt.hasKey("Hunger") ? nbt.getInteger("Hunger") : 100);
		this.breedingCooldown = nbt.getInteger("BreedCD");
		this.parentAUUID = nbt.getString("ParentA");
		this.parentBUUID = nbt.getString("ParentB");
		this.recallGen = nbt.getInteger("RecallGen");
		this.carriedLoot[0] = null;
		this.carriedLoot[1] = null;
		if(nbt.hasKey("CarriedLoot", Constants.NBT.TAG_LIST)) {
			NBTTagList lootList = nbt.getTagList("CarriedLoot", Constants.NBT.TAG_COMPOUND);
			for(int i = 0; i < lootList.tagCount(); i++) {
				NBTTagCompound itemTag = lootList.getCompoundTagAt(i);
				int slot = itemTag.getByte("Slot") & 0xFF;
				if(slot >= 0 && slot < this.carriedLoot.length) {
					this.carriedLoot[slot] = ItemStack.loadItemStackFromNBT(itemTag);
				}
			}
		}
		syncCarriedDisplay();
		this.hasStayPerch = false;
		this.stayHoverPending = false;
		this.stayHoverIdleTicks = 0;
		setShoulderSide(0);
		if(tamed) {
			this.aiState = isStaying() ? STATE_STAY_PERCH : STATE_FOLLOWING;
		}
	}

	@Override
	protected String getLivingSound() {
		return "mob.bat.idle";
	}

	@Override
	protected String getHurtSound() {
		return "mob.chicken.hurt";
	}

	@Override
	protected String getDeathSound() {
		return "mob.chicken.hurt";
	}

	@Override
	protected float getSoundPitch() {
		return isBabyGull() ? (1.85F + this.rand.nextFloat() * 0.20F) : (1.50F + this.rand.nextFloat() * 0.20F);
	}
}
