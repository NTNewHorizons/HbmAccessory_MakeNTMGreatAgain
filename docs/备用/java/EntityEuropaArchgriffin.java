package com.makentmgreatagain.europa.entity;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.INpc;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.passive.IAnimals;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 欧罗巴终极巨物 Boss —— 「渊蚀大狮鹫」(Europa Archgriffin)：
 * <ul>
 *   <li><b>真前推气动飞行物理</b>：空中速度始终沿机头朝向推进，具备真实转弯半径、压坡倾角、拉起爬升与热气流滑翔/重拍切换，绝不侧滑、倒飞或原地僵滞；</li>
 *   <li><b>零抖动客户端滤波同步</b>：客户端不运行物理双位移（{@code moveEntityWithHeading} 仅服务端执行），经低通速度/航向滤波驱动 60FPS 平滑渲染；</li>
 *   <li><b>三阶段 10,000 HP 严密锁血防逃课</b>：10,000→6,000→3,000→0；转阶段 10s 盘旋与三阶段百区块迁飞未落地前完全免疫一切伤害与清除代码；</li>
 *   <li><b>生态猎食逻辑</b>：优先锁定可攻击玩家，周围无可攻击玩家时主动猎杀一切友善生物；全程无聊天提示。</li>
 * </ul>
 */
public class EntityEuropaArchgriffin extends EntityMob implements IBossDisplayData, IEntityMultiPart {

	public static final double MAX_HEALTH      = 10000.0D;
	public static final float PHASE1_FLOOR     = 6000.0F;
	public static final float PHASE2_FLOOR     = 3000.0F;
	public static final float RANGED_LAND_GOAL = 500.0F;
	public static final double CHASE_FAIL_DIST = 192.0D; // 12 区块

	// ===== 状态机 =====
	public static final byte STATE_DESCEND          = 0;
	public static final byte STATE_SOAR_HUNT        = 1;
	public static final byte STATE_DIVE_LOCK        = 2;
	public static final byte STATE_DIVE_STOOP       = 3;
	public static final byte STATE_GRAB_SWOOP       = 4;
	public static final byte STATE_GRAB_CARRY       = 5;
	public static final byte STATE_LANDING_FLARE    = 6;
	public static final byte STATE_GROUND_DEFEND    = 7;
	public static final byte STATE_WING_STRIKE      = 8;
	public static final byte STATE_TAKEOFF_BLAST    = 9;
	public static final byte STATE_PHASE_TRANSITION = 10;
	public static final byte STATE_FIRE_STRAFE      = 11;
	public static final byte STATE_PHASE3_MIGRATE   = 12;
	public static final byte STATE_PHASE3_LANDING   = 13;

	// ===== DataWatcher 键 =====
	private static final int DW_STATE          = 16;
	private static final int DW_STATE_TICKS    = 17;
	private static final int DW_PHASE          = 18;
	private static final int DW_WING_SIDE      = 19;
	private static final int DW_FLAGS          = 20;
	private static final int DW_GRABBED_ENT_ID = 21;

	private static final int FLAG_PHASE3_LANDED = 1;
	private static final int FLAG_GLIDING       = 2;
	private static final int FLAG_GROUND_POUNCE = 4;

	private static Field floatingTickCountField;
	private static boolean floatingFieldLookedUp = false;

	// ===== 5 部位受击框 =====
	public final EntityDragonPart partHead;
	public final EntityDragonPart partBody;
	public final EntityDragonPart partWingLeft;
	public final EntityDragonPart partWingRight;
	public final EntityDragonPart partTail;
	private final EntityDragonPart[] parts;

	// ===== 权威血量与防逃课锁 =====
	private float authHealth = (float) MAX_HEALTH;
	private boolean allowInternalHealthWrite = false;
	private boolean allowInternalDeath = false;
	private boolean handlingPartDamage = false;
	private boolean readingFromNBT = false;

	// ===== 阶段与战斗节拍 =====
	private int bossPhase = 1;
	private int pendingNextPhase = 1;
	private boolean phase3Landed = false;
	private int stateTimer = 0;
	private int airTimeTicks = 0;
	private int pullUpTicks = 0;
	private int groundStuckTicks = 0;
	private int glideCycleTicks = 0;
	private int airSpecialCooldown = 220;
	private boolean nextAirSpecialIsGrab = false;
	private int crowSummonCooldown = 160;
	private int fireStrafeCooldown = 240;
	private int wingAttackCooldown = 26;
	private int groundPounceCooldown = 90;
	private int groundAttackRounds = 0;
	private boolean groundAdvancing = false;
	private float rangedDamageAccum = 0.0F;
	private boolean didCurrentAttackHit = false;

	// ===== 前推气动飞行状态 =====
	private double airSpeed = 0.56D;
	private int orbitDir = 1;
	private double patrolHomeX, patrolHomeZ;
	private boolean hasPatrolHome = false;
	private double diveTargetX, diveTargetY, diveTargetZ;
	private double landTargetX, landTargetY, landTargetZ;

	private UUID grabbedVictimId = null;
	private double grabStartX, grabStartZ;
	private double grabDropX, grabDropY, grabDropZ;
	private double grabTargetHorizDist = 48.0D;

	private double strafeEntryX, strafeEntryZ;
	private double strafeDirX, strafeDirZ;
	private double strafeBaseY;
	private boolean strafeRunStarted = false;
	private final List<FirePatch> activeFirePatches = new ArrayList<FirePatch>();

	private double migrateDirX = 1.0D, migrateDirZ = 0.0D;
	private double migrateTraveled = 0.0D;
	private double migrateTargetDist = 1600.0D;
	private double lastMigrateX, lastMigrateZ;

	// ===== 客户端零抖动滤波与 60FPS 骨骼通道 =====
	private boolean clientFilterInit = false;
	private double clientSmoothVx, clientSmoothVy, clientSmoothVz;
	private float clientSmoothYaw, prevClientSmoothYaw;

	public float wingPhase = 0.0F,        prevWingPhase = 0.0F;
	public float airBlend = 1.0F,         prevAirBlend = 1.0F;
	public float glideBlend = 0.0F,       prevGlideBlend = 0.0F;
	public float diveBlend = 0.0F,        prevDiveBlend = 0.0F;
	public float shieldBlend = 0.0F,      prevShieldBlend = 0.0F;
	public float grabBlend = 0.0F,        prevGrabBlend = 0.0F;
	public float fireBlend = 0.0F,        prevFireBlend = 0.0F;
	public float takeoffProg = 0.0F,      prevTakeoffProg = 0.0F;
	public float landingFlareBlend = 0.0F, prevLandingFlareBlend = 0.0F;
	public float bankRoll = 0.0F,         prevBankRoll = 0.0F;
	public float bodyPitch = 0.0F,        prevBodyPitch = 0.0F;
	public float jawOpen = 0.0F,          prevJawOpen = 0.0F;
	public float crestFlare = 0.0F,       prevCrestFlare = 0.0F;
	public float wingStrikeProg = 0.0F,   prevWingStrikeProg = 0.0F;
	public float walkPhase = 0.0F,        prevWalkPhase = 0.0F;
	public float walkAmp = 0.0F,          prevWalkAmp = 0.0F;

	private static final int CLIENT_FLAME_BUF = 44;
	private final double[] clientFlameX = new double[CLIENT_FLAME_BUF];
	private final double[] clientFlameY = new double[CLIENT_FLAME_BUF];
	private final double[] clientFlameZ = new double[CLIENT_FLAME_BUF];
	private final int[] clientFlameAge = new int[CLIENT_FLAME_BUF];
	private int clientFlameCursor = 0;

	private static class FirePatch {
		final double x, y, z;
		int ticksLeft;
		FirePatch(double x, double y, double z, int ticksLeft) {
			this.x = x; this.y = y; this.z = z; this.ticksLeft = ticksLeft;
		}
	}

	public EntityEuropaArchgriffin(World world) {
		super(world);
		this.partHead      = new EntityDragonPart(this, "head", 2.3F, 2.3F);
		this.partBody      = new EntityDragonPart(this, "body", 3.8F, 3.6F);
		this.partWingLeft  = new EntityDragonPart(this, "wing_left", 4.8F, 2.2F);
		this.partWingRight = new EntityDragonPart(this, "wing_right", 4.8F, 2.2F);
		this.partTail      = new EntityDragonPart(this, "tail", 2.4F, 1.9F);
		this.parts = new EntityDragonPart[] {
			this.partHead, this.partBody, this.partWingLeft, this.partWingRight, this.partTail
		};

		this.setSize(3.6F, 4.4F);
		this.stepHeight = 2.0F;
		this.isImmuneToFire = true;
		this.ignoreFrustumCheck = true;
		this.noClip = false;
		this.experienceValue = 1200;
		this.orbitDir = world != null && world.rand.nextBoolean() ? 1 : -1;
		setAuthHealthInternal((float) MAX_HEALTH);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_STATE, Byte.valueOf(STATE_DESCEND));
		this.dataWatcher.addObject(DW_STATE_TICKS, Integer.valueOf(0));
		this.dataWatcher.addObject(DW_PHASE, Byte.valueOf((byte) 1));
		this.dataWatcher.addObject(DW_WING_SIDE, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_FLAGS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_GRABBED_ENT_ID, Integer.valueOf(-1));
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(MAX_HEALTH);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.46D);
		this.getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(60.0D);
		this.getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(128.0D);
		this.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(1.0D);
	}

	// =========================================================================
	// 公共友善生物猎食判定（狮鹫与蚀甲酸鸦共用）
	// =========================================================================

	public static boolean isFriendlyPrey(EntityLivingBase e) {
		if(e == null || !e.isEntityAlive()) return false;
		if(e instanceof EntityPlayer) return false;
		if(e instanceof EntityEuropaArchgriffin || e instanceof EntityCorroShrike) return false;
		if(e instanceof IMob) return false;
		if(e instanceof EntityWaterMob && e.isInWater()) {
			int bx = MathHelper.floor_double(e.posX);
			int by = MathHelper.floor_double(e.posY + 1.5D);
			int bz = MathHelper.floor_double(e.posZ);
			if(e.worldObj != null && e.worldObj.getBlock(bx, by, bz).getMaterial().isLiquid()) {
				return false;
			}
		}
		if(e instanceof EntityAcidPetrel) return true;
		return (e instanceof IAnimals) || (e instanceof INpc);
	}

	// =========================================================================
	// 状态读写
	// =========================================================================

	public byte getBossState() {
		return this.dataWatcher.getWatchableObjectByte(DW_STATE);
	}

	public void setBossState(byte state) {
		this.dataWatcher.updateObject(DW_STATE, Byte.valueOf(state));
		this.stateTimer = 0;
		this.didCurrentAttackHit = false;
		this.dataWatcher.updateObject(DW_STATE_TICKS, Integer.valueOf(0));
	}

	public int getStateTicks() {
		return this.dataWatcher.getWatchableObjectInt(DW_STATE_TICKS);
	}

	public int getBossPhase() {
		return this.dataWatcher.getWatchableObjectByte(DW_PHASE);
	}

	public boolean isPhase2() {
		return getBossPhase() >= 2;
	}

	public boolean isPhase3() {
		return getBossPhase() >= 3;
	}

	private void setBossFlag(int mask, boolean val) {
		byte cur = this.dataWatcher.getWatchableObjectByte(DW_FLAGS);
		byte next = val ? (byte) (cur | mask) : (byte) (cur & ~mask);
		if(next != cur) {
			this.dataWatcher.updateObject(DW_FLAGS, Byte.valueOf(next));
		}
	}

	private boolean getBossFlag(int mask) {
		return (this.dataWatcher.getWatchableObjectByte(DW_FLAGS) & mask) != 0;
	}

	public boolean isPhase3Landed() {
		return getBossFlag(FLAG_PHASE3_LANDED);
	}

	public boolean isGlidingVisual() {
		return getBossFlag(FLAG_GLIDING);
	}

	public boolean isGroundPouncing() {
		return getBossFlag(FLAG_GROUND_POUNCE);
	}

	public byte getWingSide() {
		return this.dataWatcher.getWatchableObjectByte(DW_WING_SIDE);
	}

	public int getGrabbedEntityId() {
		return this.dataWatcher.getWatchableObjectInt(DW_GRABBED_ENT_ID);
	}

	public boolean isAirborneState() {
		byte st = getBossState();
		return st == STATE_DESCEND
				|| st == STATE_SOAR_HUNT
				|| st == STATE_DIVE_LOCK
				|| st == STATE_DIVE_STOOP
				|| st == STATE_GRAB_SWOOP
				|| st == STATE_GRAB_CARRY
				|| st == STATE_LANDING_FLARE
				|| st == STATE_PHASE_TRANSITION
				|| st == STATE_FIRE_STRAFE
				|| st == STATE_PHASE3_MIGRATE
				|| st == STATE_PHASE3_LANDING;
	}

	public boolean isGroundDefensiveState() {
		byte st = getBossState();
		return st == STATE_GROUND_DEFEND || st == STATE_WING_STRIKE || st == STATE_TAKEOFF_BLAST;
	}

	public boolean isPhaseInvulnerable() {
		byte st = getBossState();
		if(st == STATE_PHASE_TRANSITION || st == STATE_PHASE3_MIGRATE || st == STATE_PHASE3_LANDING) {
			return true;
		}
		return getBossPhase() >= 3 && !isPhase3Landed();
	}

	private float getCurrentPhaseFloor() {
		if(this.bossPhase <= 1) return PHASE1_FLOOR;
		if(this.bossPhase == 2) return PHASE2_FLOOR;
		return this.phase3Landed ? 0.0F : PHASE2_FLOOR;
	}

	private float getPhaseDamageMult() {
		return this.bossPhase >= 2 ? 2.0F : 1.0F;
	}

	// =========================================================================
	// 严密锁血与防逃课
	// =========================================================================

	private void setAuthHealthInternal(float hp) {
		this.authHealth = MathHelper.clamp_float(hp, 0.0F, (float) MAX_HEALTH);
		this.allowInternalHealthWrite = true;
		try {
			super.setHealth(this.authHealth);
		} finally {
			this.allowInternalHealthWrite = false;
		}
	}

	@Override
	public void setHealth(float hp) {
		if(this.worldObj == null || this.worldObj.isRemote || this.readingFromNBT) {
			super.setHealth(hp);
			return;
		}
		if(this.allowInternalHealthWrite) {
			this.authHealth = MathHelper.clamp_float(hp, 0.0F, (float) MAX_HEALTH);
			super.setHealth(this.authHealth);
			return;
		}
		if(Float.isNaN(hp) || Float.isInfinite(hp) || isPhaseInvulnerable()) {
			setAuthHealthInternal(this.authHealth);
			return;
		}
		if(hp >= this.authHealth) {
			setAuthHealthInternal(Math.min((float) MAX_HEALTH, hp));
			return;
		}
		setAuthHealthInternal(Math.max(getCurrentPhaseFloor(), hp));
		checkPhaseThresholdAfterDamage();
	}

	@Override
	public void setDead() {
		if(this.worldObj == null || this.worldObj.isRemote || this.allowInternalDeath) {
			super.setDead();
		}
	}

	@Override
	protected void kill() {
		if(this.allowInternalDeath) {
			super.kill();
		}
	}

	@Override
	public boolean isEntityInvulnerable() {
		return isPhaseInvulnerable() || super.isEntityInvulnerable();
	}

	@Override
	public void onDeath(DamageSource source) {
		if(!this.worldObj.isRemote) {
			if(this.bossPhase < 3 || !this.phase3Landed || this.authHealth > 0.0F) {
				this.isDead = false;
				this.deathTime = 0;
				setAuthHealthInternal(Math.max(1.0F, Math.max(this.authHealth, getCurrentPhaseFloor())));
				return;
			}
			releaseGrabbedVictim(false);
			this.allowInternalDeath = true;
		}
		super.onDeath(source);
	}

	@Override
	protected void onDeathUpdate() {
		if(!this.worldObj.isRemote) {
			if(this.bossPhase < 3 || !this.phase3Landed || this.authHealth > 0.0F) {
				this.deathTime = 0;
				this.isDead = false;
				return;
			}
			this.allowInternalDeath = true;
		}
		super.onDeathUpdate();
	}

	private void enforceServerAntiCheeseIntegrity() {
		if(this.worldObj.isRemote) return;
		if(!this.allowInternalDeath && this.isDead) {
			this.isDead = false;
			this.deathTime = 0;
		}
		float raw = super.getHealth();
		if(Float.isNaN(raw) || Math.abs(raw - this.authHealth) > 0.001F) {
			setAuthHealthInternal(this.authHealth);
		}
	}

	private void checkPhaseThresholdAfterDamage() {
		if(this.worldObj.isRemote) return;
		if(this.bossPhase == 1 && this.authHealth <= PHASE1_FLOOR) {
			setAuthHealthInternal(PHASE1_FLOOR);
			beginPhaseTransition(2);
		} else if(this.bossPhase == 2 && this.authHealth <= PHASE2_FLOOR) {
			setAuthHealthInternal(PHASE2_FLOOR);
			beginPhaseTransition(3);
		} else if(this.bossPhase >= 3 && this.phase3Landed && this.authHealth <= 0.0F) {
			this.allowInternalDeath = true;
		}
	}

	private void beginPhaseTransition(int nextPhase) {
		if(getBossState() == STATE_PHASE_TRANSITION) return;
		releaseGrabbedVictim(false);
		this.pendingNextPhase = nextPhase;
		this.rangedDamageAccum = 0.0F;
		this.groundAttackRounds = 0;
		this.airTimeTicks = 0;
		this.groundStuckTicks = 0;
		this.airSpeed = Math.max(0.65D, this.airSpeed);
		setBossFlag(FLAG_GLIDING, false);
		setBossFlag(FLAG_GROUND_POUNCE, false);
		this.motionY = Math.max(this.motionY, 0.72D);
		setBossState(STATE_PHASE_TRANSITION);

		this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 3.0F, 0.65F);
		this.worldObj.playSoundEffect(this.posX, this.posY, this.posZ, "ambient.weather.thunder", 2.0F, 0.82F);
	}

	// =========================================================================
	// 伤害与空地倍率结算
	// =========================================================================

	@Override
	public int getTotalArmorValue() { return 0; }

	@Override
	protected float applyArmorCalculations(DamageSource source, float damage) { return damage; }

	@Override
	public Entity[] getParts() { return this.parts; }

	@Override
	public World func_82194_d() { return this.worldObj; }

	@Override
	public boolean attackEntityFromPart(EntityDragonPart part, DamageSource source, float amount) {
		return handlePartDamage(part, source, amount);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if(this.handlingPartDamage) return super.attackEntityFrom(source, amount);
		return handlePartDamage(this.partBody, source, amount);
	}

	private boolean isRangedAttack(EntityDragonPart part, DamageSource source) {
		if(source == null) return true;
		if(source.isProjectile() || source.isExplosion() || source.isMagicDamage()) return true;
		Entity direct = source.getSourceOfDamage();
		Entity owner = source.getEntity();
		if(owner == null || direct != owner) return true;
		String type = source.damageType;
		if(type != null) {
			String lower = type.toLowerCase();
			if(lower.contains("bullet") || lower.contains("gun") || lower.contains("turret")
					|| lower.contains("arrow") || lower.contains("laser") || lower.contains("plasma")
					|| lower.contains("beam") || lower.contains("missile") || lower.contains("rocket")
					|| lower.contains("shrapnel") || lower.contains("artillery") || lower.contains("fireball")
					|| lower.contains("flamethrower") || lower.contains("projectile") || lower.contains("wave")
					|| lower.contains("radiation") || lower.contains("nuclear") || lower.contains("subatomic")) {
				return true;
			}
		}
		double dPart = part != null ? part.getDistanceSqToEntity(owner) : this.getDistanceSqToEntity(owner);
		double dBody = this.getDistanceSqToEntity(owner);
		return Math.min(dPart, dBody) > 8.5D * 8.5D;
	}

	private boolean handlePartDamage(EntityDragonPart part, DamageSource source, float amount) {
		if(source == null || amount <= 0.0F || Float.isNaN(amount)) return false;
		if(isPhaseInvulnerable()) {
			if(!this.worldObj.isRemote && (this.ticksExisted % 5 == 0)) {
				this.worldObj.playSoundAtEntity(this, "random.anvil_land", 0.7F, 1.85F);
			}
			return false;
		}
		if(source.getEntity() == this || source == DamageSource.fall || source == DamageSource.inWall
				|| source == DamageSource.drown || source == DamageSource.wither
				|| source == DamageSource.onFire || source == DamageSource.inFire
				|| source == DamageSource.lava || source == DamageSource.outOfWorld) {
			return false;
		}

		boolean ranged = isRangedAttack(part, source);
		float scaled = amount;

		if(this.bossPhase >= 3 && this.phase3Landed) {
			if(ranged) {
				playWingShieldDeflect();
				return false;
			}
			scaled *= 0.50F;
		} else if(isGroundDefensiveState()) {
			if(ranged) {
				playWingShieldDeflect();
				return false;
			}
			scaled *= 1.50F;
		} else {
			if(ranged) {
				scaled *= 0.25F;
			}
		}

		if(scaled <= 0.01F) return false;

		float beforeHp = this.authHealth;
		boolean hit;
		this.handlingPartDamage = true;
		try {
			hit = super.attackEntityFrom(source, scaled);
		} finally {
			this.handlingPartDamage = false;
		}

		if(hit && !this.worldObj.isRemote) {
			Entity attacker = source.getEntity();
			if(attacker instanceof EntityLivingBase && attacker != this
					&& !(attacker instanceof EntityEuropaArchgriffin)
					&& !(attacker instanceof EntityCorroShrike)) {
				if(!(attacker instanceof EntityPlayer && ((EntityPlayer) attacker).capabilities.disableDamage)) {
					this.setAttackTarget((EntityLivingBase) attacker);
				}
			}

			float dealt = Math.max(0.0F, beforeHp - this.authHealth);
			checkPhaseThresholdAfterDamage();

			if(ranged && dealt > 0.0F && this.bossPhase <= 2 && isAirborneState()
					&& getBossState() != STATE_PHASE_TRANSITION
					&& getBossState() != STATE_LANDING_FLARE) {
				this.rangedDamageAccum += dealt;
				if(this.rangedDamageAccum >= RANGED_LAND_GOAL) {
					this.rangedDamageAccum = 0.0F;
					initiateLandingNearTarget(true);
				}
			}
		}
		return hit;
	}

	@Override
	protected void damageEntity(DamageSource source, float amount) {
		if(this.worldObj.isRemote) {
			super.damageEntity(source, amount);
			return;
		}
		if(isPhaseInvulnerable() || amount <= 0.0F || Float.isNaN(amount)) return;

		float damage = net.minecraftforge.common.ForgeHooks.onLivingHurt(this, source, amount);
		if(damage <= 0.0F) return;
		damage = this.applyArmorCalculations(source, damage);
		damage = this.applyPotionDamageCalculations(source, damage);
		float preAbsorb = damage;
		damage = Math.max(damage - this.getAbsorptionAmount(), 0.0F);
		this.setAbsorptionAmount(this.getAbsorptionAmount() - (preAbsorb - damage));
		if(damage <= 0.0F) return;

		this.func_110142_aN().func_94547_a(source, this.authHealth, damage);
		float nextHp = Math.max(getCurrentPhaseFloor(), this.authHealth - damage);
		setAuthHealthInternal(nextHp);
		if(this.bossPhase >= 3 && this.phase3Landed && nextHp <= 0.0F) {
			this.allowInternalDeath = true;
		}
	}

	private void playWingShieldDeflect() {
		if(!this.worldObj.isRemote && (this.ticksExisted % 4 == 0)) {
			this.worldObj.playSoundAtEntity(this, "mob.irongolem.hit", 1.15F, 1.50F);
		}
	}

	@Override
	protected void fall(float distance) {}

	@Override
	public boolean canDespawn() { return false; }

	@Override
	public boolean isAIEnabled() { return false; }

	// =========================================================================
	// 客户端平滑插值与零双位移物理
	// =========================================================================

	@Override
	@SideOnly(Side.CLIENT)
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int incr) {
		super.setPositionAndRotation2(x, y, z, yaw, pitch, Math.max(2, Math.min(3, incr)));
	}

	@Override
	public void moveEntityWithHeading(float strafe, float forward) {
		// 关键防抖：客户端完全交由 EntityLivingBase 的 newPosRotationIncrements 插值驱动，严禁叠加本地 moveEntity！
		if(this.worldObj.isRemote) {
			return;
		}
		if(isAirborneState()) {
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.limbSwingAmount = 0.0F;
		} else {
			if(this.isInWater()) {
				this.motionY += 0.05D;
			}
			super.moveEntityWithHeading(strafe, forward);
		}
	}

	@Override
	public boolean canBePushed() {
		return false;
	}

	@Override
	protected void collideWithNearbyEntities() {
		// 20 吨巨兽不被脚下牛羊/玩家碰撞箱挤推产生微抖
	}

	@Override
	protected void updateEntityActionState() {
		// 关键修复：彻底屏蔽原版 EntityCreature/EntityMob 的遗留 AI（随机游荡、A*寻路、随机跳跃 isJumping 与 30° 抢写 rotationYaw）！
		// 原先未覆写此方法导致原版 AI 与自定义 tickServerAI 每 tick 互相抢写朝向与速度，引发剧烈抖动。
		this.entityAge = 0;
		this.moveStrafing = 0.0F;
		this.moveForward = 0.0F;
		this.isJumping = false;
		if(!this.worldObj.isRemote) {
			tickServerAI();
		}
	}

	// =========================================================================
	// 主循环
	// =========================================================================

	@Override
	public void onUpdate() {
		enforceServerAntiCheeseIntegrity();
		super.onUpdate();
		if(this.worldObj.isRemote && this.clientFilterInit) {
			// 在 EntityLivingBase.onUpdate() 末尾的 func_110146_f 之后强锁平滑机身朝向，防止原版抢写 renderYawOffset 扭身抖动！
			this.prevRenderYawOffset = this.prevClientSmoothYaw;
			this.renderYawOffset = this.clientSmoothYaw;
		}
		enforceServerAntiCheeseIntegrity();
	}

	@Override
	public void onLivingUpdate() {
		enforceServerAntiCheeseIntegrity();

		if(!this.worldObj.isRemote) {
			if(this.isPotionActive(Potion.poison)) this.removePotionEffect(Potion.poison.id);
			if(this.isPotionActive(Potion.wither)) this.removePotionEffect(Potion.wither.id);
			if(this.isBurning()) this.extinguish();
		}

		// super.onLivingUpdate() 会在服务端先调用 updateEntityActionState()(=tickServerAI)，再用本 tick 新速度执行 moveEntityWithHeading()，零 1-tick 滞后！
		super.onLivingUpdate();

		if(!this.worldObj.isRemote) {
			// 在 vanilla onLivingUpdate() 的 rotationYawHead = rotationYaw 之后再写入真实盯敌头偏角
			updateHeadTracking(this.getAttackTarget());
		} else {
			tickClientSmoothAnimation();
		}

		updateSubParts();
		enforceServerAntiCheeseIntegrity();
	}

	// =========================================================================
	// 服务端：真前推气动飞行 + 理性狮鹫捕猎 AI
	// =========================================================================

	private void tickServerAI() {
		if(!this.hasPatrolHome) {
			this.patrolHomeX = this.posX;
			this.patrolHomeZ = this.posZ;
			this.hasPatrolHome = true;
		}

		this.stateTimer++;
		this.dataWatcher.updateObject(DW_STATE_TICKS, Integer.valueOf(this.stateTimer));

		if(this.pullUpTicks > 0) this.pullUpTicks--;
		if(this.airSpecialCooldown > 0) this.airSpecialCooldown--;
		if(this.wingAttackCooldown > 0) this.wingAttackCooldown--;
		if(this.groundPounceCooldown > 0) this.groundPounceCooldown--;
		if(this.bossPhase == 2) {
			if(this.crowSummonCooldown > 0) this.crowSummonCooldown--;
			if(this.fireStrafeCooldown > 0) this.fireStrafeCooldown--;
		}

		tickActiveFirePatches();
		checkPhaseThresholdAfterDamage();

		EntityLivingBase prey = resolvePrey();
		byte st = getBossState();

		if(this.bossPhase == 2 && this.crowSummonCooldown <= 0
				&& (st == STATE_SOAR_HUNT || st == STATE_GROUND_DEFEND)
				&& prey != null) {
			summonPhase2SuperCrows(prey);
			this.crowSummonCooldown = 1200;
		}

		switch(st) {
			case STATE_DESCEND:          tickDescend(prey); break;
			case STATE_SOAR_HUNT:        tickSoarHunt(prey); break;
			case STATE_DIVE_LOCK:        tickDiveLock(prey); break;
			case STATE_DIVE_STOOP:       tickDiveStoop(prey); break;
			case STATE_GRAB_SWOOP:       tickGrabSwoop(prey); break;
			case STATE_GRAB_CARRY:       tickGrabCarry(); break;
			case STATE_LANDING_FLARE:    tickLandingFlare(prey); break;
			case STATE_GROUND_DEFEND:    tickGroundDefend(prey); break;
			case STATE_WING_STRIKE:      tickWingStrike(prey); break;
			case STATE_TAKEOFF_BLAST:    tickTakeoffBlast(); break;
			case STATE_PHASE_TRANSITION: tickPhaseTransition(prey); break;
			case STATE_FIRE_STRAFE:      tickFireStrafe(prey); break;
			case STATE_PHASE3_MIGRATE:   tickPhase3Migrate(); break;
			case STATE_PHASE3_LANDING:   tickPhase3Landing(); break;
			default:
				setBossState((this.bossPhase >= 3 && this.phase3Landed) ? STATE_GROUND_DEFEND : STATE_SOAR_HUNT);
				break;
		}

		this.renderYawOffset = this.rotationYaw;
	}

	private void updateHeadTracking(EntityLivingBase prey) {
		if(prey != null && prey.isEntityAlive()) {
			double dx = prey.posX - this.posX;
			double dy = (prey.posY + prey.getEyeHeight() * 0.7D) - (this.posY + 3.4D);
			double dz = prey.posZ - this.posZ;
			double hDist = Math.max(0.5D, Math.sqrt(dx * dx + dz * dz));
			float wantYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
			float relYaw = MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(wantYaw - this.rotationYaw), -55.0F, 55.0F);
			float wantPitch = MathHelper.clamp_float((float) (-Math.atan2(dy, hDist) * 180.0D / Math.PI), -25.0F, 50.0F);
			this.rotationYawHead = approachAngle(this.rotationYawHead, this.rotationYaw + relYaw, 10.0F);
			this.rotationPitch = approachAngle(this.rotationPitch, wantPitch, 6.0F);
		} else {
			this.rotationYawHead = approachAngle(this.rotationYawHead, this.rotationYaw, 8.0F);
			this.rotationPitch = approachAngle(this.rotationPitch, isAirborneState() ? 12.0F : 0.0F, 5.0F);
		}
	}

	/**
	 * 核心气动飞行推进器：速度严格沿机头朝向推进（绝不侧滑、倒飞或悬停原地抽搐），
	 * 依靠转弯半径切入平滑弧线，自动避开地面障碍。
	 */
	private void flyForwardToward(double tx, double ty, double tz, double desiredSpeed, float maxTurnDeg,
			double maxClimb, double maxDescent, boolean terrainAvoid) {
		double dx = tx - this.posX;
		double dz = tz - this.posZ;
		if(dx * dx + dz * dz > 1.0D) {
			float targetYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
			this.rotationYaw = approachAngle(this.rotationYaw, targetYaw, maxTurnDeg);
		}

		this.airSpeed += (desiredSpeed - this.airSpeed) * 0.14D;
		double rad = Math.toRadians(this.rotationYaw);
		double fwdX = -Math.sin(rad);
		double fwdZ =  Math.cos(rad);

		this.motionX = fwdX * this.airSpeed;
		this.motionZ = fwdZ * this.airSpeed;

		double goalY = ty;
		if(terrainAvoid) {
			double groundNow = getSurfaceY(this.posX, this.posZ);
			double groundAhead = getSurfaceY(this.posX + fwdX * 10.0D, this.posZ + fwdZ * 10.0D);
			double safeFloor = Math.max(groundNow, groundAhead) + 9.0D;
			if(goalY < safeFloor) goalY = safeFloor;
		}
		double desiredVy = MathHelper.clamp_double((goalY - this.posY) * 0.10D, -maxDescent, maxClimb);
		this.motionY += (desiredVy - this.motionY) * 0.16D;
	}

	@SuppressWarnings("rawtypes")
	private EntityLivingBase resolvePrey() {
		EntityPlayer nearestPlayer = this.worldObj.getClosestVulnerablePlayerToEntity(this, 128.0D);
		if(nearestPlayer != null && nearestPlayer.isEntityAlive() && !nearestPlayer.capabilities.disableDamage) {
			EntityLivingBase cur = this.getAttackTarget();
			if(cur instanceof EntityPlayer && cur.isEntityAlive() && cur.dimension == this.dimension
					&& !((EntityPlayer) cur).capabilities.disableDamage
					&& this.getDistanceSqToEntity(cur) <= 128.0D * 128.0D) {
				return cur;
			}
			this.setAttackTarget(nearestPlayer);
			return nearestPlayer;
		}

		EntityLivingBase cur = this.getAttackTarget();
		if(cur != null && !(cur instanceof EntityPlayer) && isFriendlyPrey(cur)
				&& cur.dimension == this.dimension
				&& this.getDistanceSqToEntity(cur) <= 96.0D * 96.0D) {
			return cur;
		}

		if((this.ticksExisted % 10) == 0) {
			AxisAlignedBB search = this.boundingBox.expand(96.0D, 48.0D, 96.0D);
			List list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, search);
			EntityLivingBase best = null;
			double bestDistSq = Double.MAX_VALUE;
			if(list != null) {
				for(int i = 0; i < list.size(); i++) {
					EntityLivingBase e = (EntityLivingBase) list.get(i);
					if(!isFriendlyPrey(e)) continue;
					double dSq = this.getDistanceSqToEntity(e);
					if(dSq < bestDistSq) {
						bestDistSq = dSq;
						best = e;
					}
				}
			}
			this.setAttackTarget(best);
			return best;
		}

		if(cur != null && (!cur.isEntityAlive() || cur instanceof EntityPlayer)) {
			this.setAttackTarget(null);
			return null;
		}
		return cur;
	}

	// ===== 1. 登场滑降 =====
	private void tickDescend(EntityLivingBase prey) {
		setBossFlag(FLAG_GLIDING, true);
		double tx = prey != null ? prey.posX : this.posX + (-Math.sin(Math.toRadians(this.rotationYaw)) * 20.0D);
		double tz = prey != null ? prey.posZ : this.posZ + ( Math.cos(Math.toRadians(this.rotationYaw)) * 20.0D);
		double ty = (prey != null ? prey.posY : getSurfaceY(tx, tz)) + 16.0D;

		flyForwardToward(tx, ty, tz, 0.58D, 5.5F, 0.25D, 0.38D, true);

		if(this.stateTimer == 1) {
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 3.0F, 0.76F);
		}
		if(this.stateTimer >= 40 || Math.abs(this.posY - ty) < 2.5D) {
			this.airTimeTicks = 0;
			setBossState(STATE_SOAR_HUNT);
		}
	}

	// ===== 2. 高空盘旋巡猎（真圆弧前推 + 拉起爬升 + 热气流滑翔）=====
	private void tickSoarHunt(EntityLivingBase prey) {
		if(this.bossPhase >= 3 && this.phase3Landed) {
			setBossState(STATE_GROUND_DEFEND);
			return;
		}
		this.airTimeTicks++;
		this.glideCycleTicks++;

		double anchorX = prey != null ? prey.posX : this.patrolHomeX;
		double anchorZ = prey != null ? prey.posZ : this.patrolHomeZ;
		double anchorY = prey != null ? prey.posY : getSurfaceY(anchorX, anchorZ);

		// 刚刚俯冲/起飞结束时，短促顺滑拉起（14 tick）即压坡折返，绝不飞离战场几十格！
		if(this.pullUpTicks > 0) {
			setBossFlag(FLAG_GLIDING, false);
			double rad = Math.toRadians(this.rotationYaw);
			double aheadX = this.posX - Math.sin(rad) * 18.0D;
			double aheadZ = this.posZ + Math.cos(rad) * 18.0D;
			double climbY = Math.max(anchorY + 13.0D, getSurfaceY(aheadX, aheadZ) + 12.0D);
			flyForwardToward(aheadX, climbY, aheadZ, 0.62D, 5.5F, 0.52D, 0.20D, true);
			if(this.ticksExisted % 20 == 0) {
				this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 2.0F, 0.76F);
			}
			return;
		}

		// 紧凑有压迫感的猛禽狩猎盘旋圈（半径 14~16 格、高度 11~14 格，始终盘旋在玩家上空视野核心）
		double desiredRadius = prey != null ? (this.bossPhase >= 2 ? 14.0D : 16.0D) : 24.0D;
		double curAng = Math.atan2(this.posZ - anchorZ, this.posX - anchorX);
		double leadAng = curAng + this.orbitDir * 0.68D;
		double leadX = anchorX + Math.cos(leadAng) * desiredRadius;
		double leadZ = anchorZ + Math.sin(leadAng) * desiredRadius;

		boolean highEnough = this.posY >= Math.max(anchorY + 10.5D, getSurfaceY(this.posX, this.posZ) + 10.0D);
		boolean gliding = highEnough && ((this.glideCycleTicks % 110) > 62);
		setBossFlag(FLAG_GLIDING, gliding);

		double cruiseY = Math.max(anchorY + (gliding ? 11.5D : 14.0D), getSurfaceY(leadX, leadZ) + 11.0D);
		double altExcess = this.posY - cruiseY;
		// 若刚从 Y>=160 高空抛落猎物归来，大幅提高盘旋俯降速率，数秒内帅气俯降回战场视野！
		double maxDescent = altExcess > 24.0D ? 1.05D : (altExcess > 10.0D ? 0.55D : 0.28D);
		double speed = this.bossPhase >= 2 ? (gliding ? 0.68D : 0.62D) : (gliding ? 0.58D : 0.54D);
		flyForwardToward(leadX, cruiseY, leadZ, speed, 7.5F, 0.36D, maxDescent, true);

		if(!gliding && this.ticksExisted % 26 == 0) {
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 1.85F, 0.72F + this.rand.nextFloat() * 0.14F);
		}

		if(prey == null) return;

		// 二阶段低空喷火扫射（40s CD）
		if(this.bossPhase == 2 && this.fireStrafeCooldown <= 0) {
			startFireStrafe(prey);
			return;
		}

		// 每 20 秒施放空中特技：确保有足够高度再切入俯冲/抓取，绝不贴草皮抽搐
		if(this.airSpecialCooldown <= 0 && this.posY >= prey.posY + 9.0D) {
			setBossFlag(FLAG_GLIDING, false);
			if(this.nextAirSpecialIsGrab) {
				this.nextAirSpecialIsGrab = false;
				setBossState(STATE_GRAB_SWOOP);
				this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 2.5F, 1.32F);
			} else {
				this.nextAirSpecialIsGrab = true;
				this.diveTargetX = prey.posX;
				this.diveTargetY = prey.posY + 0.5D;
				this.diveTargetZ = prey.posZ;
				setBossState(STATE_DIVE_LOCK);
				this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 2.6F, 1.18F);
			}
			return;
		}

		// 空中狩猎满 ~38 秒自主寻找平地降落
		if(this.airTimeTicks >= 760) {
			initiateLandingNearTarget(false);
		}
	}

	// ===== 3. 俯冲转弯占位 -> 游隼式收翼俯冲 =====
	private void tickDiveLock(EntityLivingBase prey) {
		setBossFlag(FLAG_GLIDING, false);
		if(prey == null || !prey.isEntityAlive()) {
			setBossState(STATE_SOAR_HUNT);
			return;
		}
		if(this.stateTimer <= 18) {
			this.diveTargetX = prey.posX + prey.motionX * 4.0D;
			this.diveTargetY = prey.posY + 0.4D;
			this.diveTargetZ = prey.posZ + prey.motionZ * 4.0D;
		}
		// 保持前飞速度转弯对准目标并微微爬升蓄势，绝不原地死刹
		flyForwardToward(this.diveTargetX, Math.max(this.posY + 1.5D, prey.posY + 16.0D), this.diveTargetZ,
				0.48D, 11.0F, 0.30D, 0.15D, true);

		double angleDiff = Math.abs(angleToPoint(this.diveTargetX, this.diveTargetZ));
		if(this.stateTimer >= 24 || (this.stateTimer >= 14 && angleDiff < 18.0D)) {
			setBossState(STATE_DIVE_STOOP);
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 2.6F, 1.25F);
		}
	}

	private void tickDiveStoop(EntityLivingBase prey) {
		setBossFlag(FLAG_GLIDING, false);
		double dx = this.diveTargetX - this.posX;
		double dy = this.diveTargetY - this.posY;
		double dz = this.diveTargetZ - this.posZ;
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double speed = this.bossPhase >= 2 ? 1.55D : 1.38D;

		if(this.stateTimer <= 3 && dist > 0.5D) {
			float targetYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
			this.rotationYaw = approachAngle(this.rotationYaw, targetYaw, 25.0F);
			this.airSpeed = speed;
			this.motionX = (dx / dist) * speed;
			this.motionY = (dy / dist) * speed;
			this.motionZ = (dz / dist) * speed;
		}

		if(!this.didCurrentAttackHit && (dist < 4.8D || this.onGround || this.isCollidedHorizontally)) {
			this.didCurrentAttackHit = true;
			dealDiveImpact(6.5D, 40.0F * getPhaseDamageMult());
			this.worldObj.playSoundAtEntity(this, "random.explode", 1.8F, 0.70F);
		}

		if(this.didCurrentAttackHit || this.stateTimer >= 36) {
			this.airSpeed = 0.60D;
			this.motionY = 0.52D;
			this.pullUpTicks = 14;
			this.airSpecialCooldown = 400; // 20s
			this.orbitDir = -this.orbitDir;
			setBossState(STATE_SOAR_HUNT);
		}
	}

	@SuppressWarnings("rawtypes")
	private void dealDiveImpact(double radius, float dmg) {
		AxisAlignedBB box = this.boundingBox.expand(radius, 4.0D, radius);
		List list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		if(list == null) return;
		for(int i = 0; i < list.size(); i++) {
			EntityLivingBase e = (EntityLivingBase) list.get(i);
			if(e == null || e == this || !e.isEntityAlive()) continue;
			if(e instanceof EntityCorroShrike || e instanceof EntityEuropaArchgriffin) continue;
			if(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage) continue;
			double dx = e.posX - this.posX;
			double dz = e.posZ - this.posZ;
			double dist = Math.sqrt(dx * dx + dz * dz);
			if(dist > radius + 1.5D) continue;

			e.attackEntityFrom(DamageSource.causeMobDamage(this), dmg);
			double inv = dist > 0.05D ? (1.0D / dist) : 1.0D;
			e.motionX += dx * inv * 1.35D;
			e.motionY += 0.45D;
			e.motionZ += dz * inv * 1.35D;
			e.velocityChanged = true;

			e.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 100, 4));
			e.addPotionEffect(new PotionEffect(Potion.blindness.id, 100, 0));
			e.addPotionEffect(new PotionEffect(Potion.weakness.id, 100, 4));
		}
	}

	// ===== 4. 顺航向低掠抓捕 -> 随机 2~4 区块 + 爬升至 Y≥160 抛落 =====
	private void tickGrabSwoop(EntityLivingBase prey) {
		setBossFlag(FLAG_GLIDING, false);
		if(prey == null || !prey.isEntityAlive()
				|| (prey instanceof EntityPlayer && ((EntityPlayer) prey).capabilities.disableDamage)) {
			this.pullUpTicks = 24;
			this.airSpecialCooldown = 200;
			setBossState(STATE_SOAR_HUNT);
			return;
		}

		flyForwardToward(prey.posX, prey.posY + 1.6D, prey.posZ,
				this.bossPhase >= 2 ? 1.15D : 1.02D, 11.0F, 0.35D, 0.65D, false);

		double dx = prey.posX - this.posX;
		double dy = (prey.posY + 1.0D) - this.posY;
		double dz = prey.posZ - this.posZ;
		if((dx * dx + dy * dy + dz * dz) <= 4.6D * 4.6D) {
			this.grabbedVictimId = prey.getUniqueID();
			this.dataWatcher.updateObject(DW_GRABBED_ENT_ID, Integer.valueOf(prey.getEntityId()));
			this.grabStartX = this.posX;
			this.grabStartZ = this.posZ;
			double angle = this.rand.nextDouble() * Math.PI * 2.0D;
			this.grabTargetHorizDist = 32.0D + this.rand.nextDouble() * 32.0D; // 2~4 区块
			this.grabDropX = this.posX + Math.cos(angle) * this.grabTargetHorizDist;
			this.grabDropZ = this.posZ + Math.sin(angle) * this.grabTargetHorizDist;
			// 抓住玩家时严格爬升至 Y >= 160；抓普通友善生物（羊/猪/铁傀儡等）只拉高 35 格抛摔，避免飞进云层白雾长时间看不见！
			if(prey instanceof EntityPlayer) {
				this.grabDropY = Math.max(166.0D, Math.min(236.0D, Math.max(this.posY + 65.0D, 166.0D)));
			} else {
				this.grabDropY = Math.min(220.0D, Math.max(getSurfaceY(this.posX, this.posZ) + 34.0D, this.posY + 30.0D));
			}

			setBossState(STATE_GRAB_CARRY);
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 2.5F, 1.45F);
			return;
		}

		// 若掠过目标未抓到或超时，顺势拉起升空（绝不在草皮上打转！）
		if(this.stateTimer >= 75 || (this.stateTimer > 28 && this.posY <= prey.posY + 2.2D && Math.abs(angleToPoint(prey.posX, prey.posZ)) > 80.0D)) {
			this.pullUpTicks = 14;
			this.airSpecialCooldown = 400;
			setBossState(STATE_SOAR_HUNT);
		}
	}

	private void tickGrabCarry() {
		setBossFlag(FLAG_GLIDING, false);
		EntityLivingBase victim = findGrabbedVictim();
		if(victim == null || !victim.isEntityAlive()
				|| (victim instanceof EntityPlayer && ((EntityPlayer) victim).capabilities.disableDamage)) {
			releaseGrabbedVictim(false);
			this.airSpecialCooldown = 400;
			setBossState(STATE_SOAR_HUNT);
			return;
		}

		boolean victimIsPlayer = (victim instanceof EntityPlayer);
		double minDropY = victimIsPlayer ? 160.0D : (this.grabDropY - 3.0D);
		flyForwardToward(this.grabDropX, this.grabDropY, this.grabDropZ, 0.72D, 7.0F, 0.85D, 0.20D, false);
		if(this.posY < minDropY + 2.0D) {
			this.motionY = Math.max(this.motionY, 0.75D);
		}

		double carryX = this.posX;
		double carryY = Math.max(4.0D, this.posY - 1.65D);
		double carryZ = this.posZ;
		victim.fallDistance = 0.0F;
		victim.motionX = this.motionX;
		victim.motionY = this.motionY;
		victim.motionZ = this.motionZ;

		if(victim instanceof EntityPlayerMP) {
			EntityPlayerMP mp = (EntityPlayerMP) victim;
			resetServerFloatingTicks(mp.playerNetServerHandler);
			mp.playerNetServerHandler.setPlayerLocation(carryX, carryY, carryZ, mp.rotationYaw, mp.rotationPitch);
		} else {
			victim.setPositionAndUpdate(carryX, carryY, carryZ);
		}
		victim.velocityChanged = true;

		if(this.ticksExisted % 18 == 0) {
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 2.1F, 0.85F);
		}

		double movedHoriz = Math.hypot(this.posX - this.grabStartX, this.posZ - this.grabStartZ);
		boolean reachedGoal = (this.posY >= minDropY && movedHoriz >= this.grabTargetHorizDist * 0.90D);
		boolean timeout = (this.posY >= minDropY && this.stateTimer >= 160) || this.stateTimer >= 260;

		if(reachedGoal || timeout) {
			releaseGrabbedVictim(true);
			this.airSpecialCooldown = 400;
			setBossState(STATE_SOAR_HUNT);
		}
	}

	@SuppressWarnings("rawtypes")
	private EntityLivingBase findGrabbedVictim() {
		if(this.grabbedVictimId == null || this.worldObj == null) return null;
		List players = this.worldObj.playerEntities;
		for(int i = 0; i < players.size(); i++) {
			EntityPlayer p = (EntityPlayer) players.get(i);
			if(p != null && this.grabbedVictimId.equals(p.getUniqueID()) && p.dimension == this.dimension) {
				return p;
			}
		}
		int id = getGrabbedEntityId();
		if(id >= 0) {
			Entity e = this.worldObj.getEntityByID(id);
			if(e instanceof EntityLivingBase && this.grabbedVictimId.equals(e.getUniqueID())) {
				return (EntityLivingBase) e;
			}
		}
		return null;
	}

	private void releaseGrabbedVictim(boolean dropHostile) {
		EntityLivingBase victim = findGrabbedVictim();
		this.grabbedVictimId = null;
		this.dataWatcher.updateObject(DW_GRABBED_ENT_ID, Integer.valueOf(-1));
		if(victim != null && victim.isEntityAlive()) {
			if(victim instanceof EntityPlayerMP) {
				resetServerFloatingTicks(((EntityPlayerMP) victim).playerNetServerHandler);
			}
			if(dropHostile) {
				victim.motionX *= 0.25D;
				victim.motionY = -0.25D;
				victim.motionZ *= 0.25D;
				victim.velocityChanged = true;
				this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 2.4F, 1.55F);
			}
		}
	}

	private static void resetServerFloatingTicks(NetHandlerPlayServer handler) {
		if(handler == null) return;
		if(!floatingFieldLookedUp) {
			floatingFieldLookedUp = true;
			String[] names = new String[] { "floatingTickCount", "field_147365_f" };
			for(int i = 0; i < names.length; i++) {
				try {
					Field f = NetHandlerPlayServer.class.getDeclaredField(names[i]);
					f.setAccessible(true);
					floatingTickCountField = f;
					break;
				} catch(Throwable ignored) {}
			}
		}
		if(floatingTickCountField != null) {
			try {
				floatingTickCountField.setInt(handler, 0);
			} catch(Throwable ignored) {}
		}
	}

	// ===== 5. 二阶段：强化酸鸦召唤 (60s CD) & 低空直线喷火扫射 (40s CD) =====
	@SuppressWarnings("rawtypes")
	private void summonPhase2SuperCrows(EntityLivingBase fallbackPrey) {
		AxisAlignedBB box = this.boundingBox.expand(96.0D, 96.0D, 96.0D);
		List players = this.worldObj.getEntitiesWithinAABB(EntityPlayer.class, box);
		List<EntityPlayer> validPlayers = new ArrayList<EntityPlayer>();
		if(players != null) {
			for(int i = 0; i < players.size(); i++) {
				EntityPlayer p = (EntityPlayer) players.get(i);
				if(p != null && p.isEntityAlive() && !p.capabilities.disableDamage) {
					validPlayers.add(p);
				}
			}
		}
		int count = Math.max(1, validPlayers.size()) * 10;

		for(int i = 0; i < count; i++) {
			double ang = (Math.PI * 2.0D * i) / count + this.rand.nextDouble() * 0.35D;
			double rad = 5.0D + this.rand.nextDouble() * 6.5D;
			double sx = this.posX + Math.cos(ang) * rad;
			double sz = this.posZ + Math.sin(ang) * rad;
			double sy = Math.min(246.0D, Math.max(getSurfaceY(sx, sz) + 4.0D, this.posY + 2.0D + this.rand.nextDouble() * 5.0D));

			EntityCorroShrike crow = new EntityCorroShrike(this.worldObj);
			crow.setLocationAndAngles(sx, sy, sz, this.rand.nextFloat() * 360.0F, 0.0F);
			EntityLivingBase target = validPlayers.isEmpty() ? fallbackPrey : validPlayers.get(i % validPlayers.size());
			crow.configureAsBossSummon(10.0F, 10.0F, target);
			this.worldObj.spawnEntityInWorld(crow);
		}

		this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 2.8F, 1.38F);
		this.worldObj.playSoundAtEntity(this, "mob.bat.hurt", 2.4F, 0.48F);
	}

	private void startFireStrafe(EntityLivingBase prey) {
		setBossFlag(FLAG_GLIDING, true);
		double dx = prey.posX - this.posX;
		double dz = prey.posZ - this.posZ;
		double len = Math.sqrt(dx * dx + dz * dz);
		if(len < 1.0D) {
			double rad = Math.toRadians(this.rotationYaw);
			this.strafeDirX = -Math.sin(rad);
			this.strafeDirZ =  Math.cos(rad);
		} else {
			this.strafeDirX = dx / len;
			this.strafeDirZ = dz / len;
		}
		this.strafeEntryX = prey.posX - this.strafeDirX * 20.0D;
		this.strafeEntryZ = prey.posZ - this.strafeDirZ * 20.0D;
		this.strafeBaseY = Math.max(prey.posY + 5.0D, getSurfaceY(prey.posX, prey.posZ) + 5.0D);
		this.strafeRunStarted = false;
		this.fireStrafeCooldown = 800; // 40s
		setBossState(STATE_FIRE_STRAFE);
		this.worldObj.playSoundAtEntity(this, "mob.ghast.charge", 2.5F, 0.65F);
	}

	private void tickFireStrafe(EntityLivingBase prey) {
		if(!this.strafeRunStarted) {
			flyForwardToward(this.strafeEntryX, this.strafeBaseY, this.strafeEntryZ, 0.88D, 10.0F, 0.35D, 0.50D, false);
			double dSq = (this.strafeEntryX - this.posX) * (this.strafeEntryX - this.posX)
					+ (this.strafeEntryZ - this.posZ) * (this.strafeEntryZ - this.posZ);
			if(dSq < 36.0D || this.stateTimer >= 24) {
				this.strafeRunStarted = true;
			}
			return;
		}

		double aheadX = this.posX + this.strafeDirX * 24.0D;
		double aheadZ = this.posZ + this.strafeDirZ * 24.0D;
		double lowY = Math.max(getSurfaceY(this.posX, this.posZ) + 4.8D, this.strafeBaseY);
		flyForwardToward(aheadX, lowY, aheadZ, 0.94D, 14.0F, 0.35D, 0.35D, false);

		if((this.stateTimer & 1) == 0) {
			Vec3 head = getHeadPosition();
			double px = head.xCoord + this.strafeDirX * 2.5D;
			double pz = head.zCoord + this.strafeDirZ * 2.5D;
			double py = getSurfaceY(px, pz);
			if(this.activeFirePatches.size() < 48) {
				this.activeFirePatches.add(new FirePatch(px, py, pz, 70));
			}
			if((this.stateTimer % 6) == 0) {
				this.worldObj.playSoundAtEntity(this, "mob.ghast.fireball", 1.8F, 0.80F + this.rand.nextFloat() * 0.2F);
			}
		}

		if(this.stateTimer >= 72) {
			setBossFlag(FLAG_GLIDING, false);
			this.pullUpTicks = 28;
			this.motionY = 0.50D;
			setBossState(STATE_SOAR_HUNT);
		}
	}

	@SuppressWarnings("rawtypes")
	private void tickActiveFirePatches() {
		if(this.activeFirePatches.isEmpty()) return;
		boolean checkDamage = (this.ticksExisted % 4) == 0;
		Iterator<FirePatch> it = this.activeFirePatches.iterator();
		while(it.hasNext()) {
			FirePatch patch = it.next();
			patch.ticksLeft--;
			if(patch.ticksLeft <= 0) {
				it.remove();
				continue;
			}
			if(checkDamage) {
				AxisAlignedBB hitBox = AxisAlignedBB.getBoundingBox(
						patch.x - 2.6D, patch.y - 1.2D, patch.z - 2.6D,
						patch.x + 2.6D, patch.y + 4.8D, patch.z + 2.6D);
				List targets = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, hitBox);
				if(targets == null) continue;
				for(int i = 0; i < targets.size(); i++) {
					EntityLivingBase e = (EntityLivingBase) targets.get(i);
					if(e == null || e == this || !e.isEntityAlive()) continue;
					if(e instanceof EntityCorroShrike || e instanceof EntityEuropaArchgriffin) continue;
					if(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage) continue;
					e.attackEntityFrom(DamageSource.inFire, 20.0F);
					e.setFire(6);
				}
			}
		}
	}

	// ===== 6. 平顺着陆、地面双翼防御 + 理性猫科转向逼近 + 5 轮翼击 + 爆发气浪起飞 =====
	private void initiateLandingNearTarget(boolean forcedByRanged) {
		releaseGrabbedVictim(false);
		setBossFlag(FLAG_GLIDING, false);
		EntityLivingBase target = this.getAttackTarget();
		double refX = target != null ? target.posX : this.posX;
		double refZ = target != null ? target.posZ : this.posZ;

		double[] spot = findSuitableLandingSpot(refX, refZ, 26);
		if(spot != null) {
			this.landTargetX = spot[0];
			this.landTargetY = spot[1];
			this.landTargetZ = spot[2];
		} else {
			this.landTargetX = refX;
			this.landTargetY = getSurfaceY(refX, refZ) + 0.3D;
			this.landTargetZ = refZ;
		}
		setBossState(STATE_LANDING_FLARE);
		this.worldObj.playSoundAtEntity(this, forcedByRanged ? "mob.enderdragon.growl" : "mob.enderdragon.wings",
				2.4F, forcedByRanged ? 1.38F : 0.72F);
	}

	private void tickLandingFlare(EntityLivingBase prey) {
		double dx = this.landTargetX - this.posX;
		double dz = this.landTargetZ - this.posZ;
		double dy = this.landTargetY - this.posY;
		double horizDist = Math.sqrt(dx * dx + dz * dz);

		// 真前推下滑进近：距落点越近空速越低，最后 5 格拉平轻落
		double desiredSpeed = MathHelper.clamp_double(horizDist * 0.06D + 0.14D, 0.14D, 0.72D);
		flyForwardToward(this.landTargetX, this.landTargetY, this.landTargetZ, desiredSpeed, 9.0F, 0.25D, 0.45D, false);

		if(this.onGround || (horizDist < 3.2D && Math.abs(dy) < 2.2D) || this.stateTimer >= 110) {
			this.motionX = 0.0D;
			this.motionY = 0.0D;
			this.motionZ = 0.0D;
			this.airSpeed = 0.0D;
			this.groundAttackRounds = 0;
			this.groundStuckTicks = 0;
			this.wingAttackCooldown = 22;
			this.groundPounceCooldown = 50;
			this.worldObj.playSoundAtEntity(this, "mob.irongolem.hit", 2.0F, 0.58F);
			setBossState(STATE_GROUND_DEFEND);
		}
	}

	private void tickGroundDefend(EntityLivingBase prey) {
		this.groundStuckTicks++;

		if(prey == null) {
			setBossFlag(FLAG_GROUND_POUNCE, false);
			this.motionX *= 0.65D;
			this.motionZ *= 0.65D;
			if(this.bossPhase <= 2 && this.groundStuckTicks >= 120) {
				beginTakeoffBlast();
			}
			return;
		}

		double dx = prey.posX - this.posX;
		double dz = prey.posZ - this.posZ;
		double dy = prey.posY - this.posY;
		double horizDist = Math.sqrt(dx * dx + dz * dz);

		if(this.bossPhase <= 2) {
			if(this.groundAttackRounds >= 5) {
				beginTakeoffBlast();
				return;
			}
			if((dy > 8.5D && this.groundStuckTicks >= 120) || this.groundStuckTicks >= 380) {
				beginTakeoffBlast();
				return;
			}
		}

		// 仅在距离 >1.2 格时平滑转向（防止猎物钻到肚皮正下方时原地陀螺狂转）
		double angleDiff = 0.0D;
		if(horizDist > 1.2D) {
			facePoint(prey.posX, prey.posZ, 8.5F);
			angleDiff = Math.abs(angleToPoint(prey.posX, prey.posZ));
		}

		// 进入翼击射程且大致正对目标 -> 发动清晰可读的巨翼横劈
		if(horizDist <= 7.6D && Math.abs(dy) <= 4.5D && angleDiff < 68.0D && this.wingAttackCooldown <= 0) {
			setBossFlag(FLAG_GROUND_POUNCE, false);
			byte side = (byte) (this.groundAttackRounds % 3);
			this.dataWatcher.updateObject(DW_WING_SIDE, Byte.valueOf(side));
			setBossState(STATE_WING_STRIKE);
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 2.5F, 0.66F);
			return;
		}

		// 中距离正对猎物时发动一次沉稳的猫科猛扑（只在 11.5~22 格远距追击时使用，不在贴脸原地乱跳）
		double rad = Math.toRadians(this.rotationYaw);
		double fwdX = -Math.sin(rad);
		double fwdZ =  Math.cos(rad);
		if(this.onGround && horizDist > 11.5D && horizDist < 22.0D && angleDiff < 22.0D
				&& this.groundPounceCooldown <= 0 && !isLiquidAhead(fwdX, fwdZ)) {
			this.groundPounceCooldown = this.bossPhase >= 2 ? 95 : 120;
			this.motionX = fwdX * 0.82D;
			this.motionZ = fwdZ * 0.82D;
			this.motionY = 0.40D;
			setBossFlag(FLAG_GROUND_POUNCE, true);
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 1.8F, 1.05F);
			return;
		}
		if(this.onGround) {
			setBossFlag(FLAG_GROUND_POUNCE, false);
		}

		// 迟滞距离控制（>6.2 格启动推进，<=4.6 格平稳停步），彻底消除临界点原地来回抽搐抖动！
		if(horizDist > 6.2D) this.groundAdvancing = true;
		else if(horizDist <= 4.6D) this.groundAdvancing = false;

		if(this.groundAdvancing && angleDiff < 50.0D && !isLiquidAhead(fwdX, fwdZ)) {
			double speed = this.bossPhase >= 2 ? 0.42D : 0.36D;
			this.motionX += (fwdX * speed - this.motionX) * 0.16D;
			this.motionZ += (fwdZ * speed - this.motionZ) * 0.16D;
			if(this.isCollidedHorizontally && this.onGround) {
				this.motionY = 0.50D;
			}
		} else {
			this.motionX *= 0.78D;
			this.motionZ *= 0.78D;
		}
	}

	private boolean isLiquidAhead(double dirX, double dirZ) {
		int ax = MathHelper.floor_double(this.posX + dirX * 3.0D);
		int az = MathHelper.floor_double(this.posZ + dirZ * 3.0D);
		if(!this.worldObj.blockExists(ax, 64, az)) return false;
		int y = this.worldObj.getTopSolidOrLiquidBlock(ax, az);
		Block b = this.worldObj.getBlock(ax, Math.max(1, y - 1), az);
		return b != null && b.getMaterial().isLiquid();
	}

	private void tickWingStrike(EntityLivingBase prey) {
		this.motionX *= 0.55D;
		this.motionZ *= 0.55D;
		if(prey != null && this.stateTimer < 11) {
			double dSq = (prey.posX - this.posX) * (prey.posX - this.posX) + (prey.posZ - this.posZ) * (prey.posZ - this.posZ);
			if(dSq > 1.5D) {
				facePoint(prey.posX, prey.posZ, 10.0F);
			}
		}
		if(this.stateTimer == 14 && !this.didCurrentAttackHit) {
			this.didCurrentAttackHit = true;
			dealWingArcStrike(8.4D, 150.0D, 60.0F * getPhaseDamageMult());
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 2.8F, 0.56F);
			this.worldObj.playSoundAtEntity(this, "mob.zombie.woodbreak", 1.8F, 0.62F);
		}
		if(this.stateTimer >= 30) {
			this.groundAttackRounds++;
			this.groundStuckTicks = 0;
			this.wingAttackCooldown = this.bossPhase >= 2 ? 26 : 34;
			if(this.bossPhase <= 2 && this.groundAttackRounds >= 5) {
				beginTakeoffBlast();
			} else {
				setBossState(STATE_GROUND_DEFEND);
			}
		}
	}

	@SuppressWarnings("rawtypes")
	private void dealWingArcStrike(double range, double coneDeg, float totalDmg) {
		double radYaw = Math.toRadians(this.rotationYaw);
		double fwdX = -Math.sin(radYaw);
		double fwdZ =  Math.cos(radYaw);
		double cosLimit = Math.cos(Math.toRadians(coneDeg * 0.5D));

		float normalHalf = totalDmg * 0.5F;
		float trueHalf = totalDmg * 0.5F;

		AxisAlignedBB box = this.boundingBox.expand(range, 3.8D, range);
		List list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		if(list == null) return;
		for(int i = 0; i < list.size(); i++) {
			EntityLivingBase e = (EntityLivingBase) list.get(i);
			if(e == null || e == this || !e.isEntityAlive()) continue;
			if(e instanceof EntityCorroShrike || e instanceof EntityEuropaArchgriffin) continue;
			if(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage) continue;

			double dx = e.posX - this.posX;
			double dz = e.posZ - this.posZ;
			double dist = Math.sqrt(dx * dx + dz * dz);
			if(dist > range + 1.2D) continue;
			double dot = dist > 0.05D ? (dx * fwdX + dz * fwdZ) / dist : 1.0D;
			if(dot < cosLimit && dist > 3.2D) continue;

			e.attackEntityFrom(DamageSource.causeMobDamage(this), normalHalf);
			double inv = dist > 0.05D ? (1.0D / dist) : 1.0D;
			e.motionX += dx * inv * 1.45D;
			e.motionY += 0.42D;
			e.motionZ += dz * inv * 1.45D;
			e.velocityChanged = true;

			if(e.isEntityAlive()) {
				float remain = e.getHealth() - trueHalf;
				if(remain <= 0.0F) {
					e.setHealth(0.0F);
					e.hurtResistantTime = 0;
					DamageSource trueSrc = DamageSource.causeMobDamage(this).setDamageBypassesArmor().setDamageIsAbsolute();
					e.attackEntityFrom(trueSrc, 1000.0F);
					if(e.isEntityAlive()) {
						e.onDeath(trueSrc);
					}
				} else {
					e.setHealth(remain);
				}
			}
		}
	}

	private void beginTakeoffBlast() {
		if(this.bossPhase >= 3 && this.phase3Landed) {
			setBossState(STATE_GROUND_DEFEND);
			return;
		}
		setBossFlag(FLAG_GROUND_POUNCE, false);
		setBossState(STATE_TAKEOFF_BLAST);
		this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 2.2F, 0.90F);
	}

	@SuppressWarnings("rawtypes")
	private void tickTakeoffBlast() {
		this.motionX *= 0.65D;
		this.motionZ *= 0.65D;
		if(this.stateTimer == 12 && !this.didCurrentAttackHit) {
			this.didCurrentAttackHit = true;
			AxisAlignedBB nearBox = this.boundingBox.expand(5.0D, 5.0D, 5.0D);
			List list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, nearBox);
			if(list != null) {
				for(int i = 0; i < list.size(); i++) {
					EntityLivingBase e = (EntityLivingBase) list.get(i);
					if(e == null || e == this || !e.isEntityAlive()) continue;
					if(e instanceof EntityCorroShrike || e instanceof EntityEuropaArchgriffin) continue;
					if(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage) continue;
					e.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 100, 4));
					e.addPotionEffect(new PotionEffect(Potion.weakness.id, 100, 4));
					double dx = e.posX - this.posX;
					double dz = e.posZ - this.posZ;
					double d = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
					e.motionX += (dx / d) * 0.95D;
					e.motionY += 0.36D;
					e.motionZ += (dz / d) * 0.95D;
					e.velocityChanged = true;
				}
			}
			double rad = Math.toRadians(this.rotationYaw);
			this.airSpeed = 0.58D;
			this.motionX = -Math.sin(rad) * 0.45D;
			this.motionZ =  Math.cos(rad) * 0.45D;
			this.motionY = 0.88D;
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 3.0F, 0.64F);
		}
		if(this.stateTimer >= 22) {
			this.airTimeTicks = 0;
			this.groundAttackRounds = 0;
			this.groundStuckTicks = 0;
			this.rangedDamageAccum = 0.0F;
			this.airSpecialCooldown = 320;
			this.pullUpTicks = 26;
			setBossState(STATE_SOAR_HUNT);
		}
	}

	// ===== 7. 转阶段 10s 无敌盘旋 & 三阶段 ~100 区块迁飞 =====
	private void tickPhaseTransition(EntityLivingBase prey) {
		setBossFlag(FLAG_GLIDING, false);
		double anchorX = prey != null ? prey.posX : this.posX;
		double anchorY = prey != null ? prey.posY : getSurfaceY(this.posX, this.posZ);
		double anchorZ = prey != null ? prey.posZ : this.posZ;

		double curAng = Math.atan2(this.posZ - anchorZ, this.posX - anchorX);
		double leadAng = curAng + this.orbitDir * 0.65D;
		double leadX = anchorX + Math.cos(leadAng) * 18.0D;
		double leadZ = anchorZ + Math.sin(leadAng) * 18.0D;
		double goalY = Math.max(anchorY + 19.0D, getSurfaceY(leadX, leadZ) + 17.0D);

		flyForwardToward(leadX, goalY, leadZ, 0.78D, 8.5F, 0.48D, 0.25D, true);

		if(this.stateTimer % 36 == 0) {
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 2.4F, 0.78F);
		}

		if(this.stateTimer >= 200) {
			this.bossPhase = this.pendingNextPhase;
			this.dataWatcher.updateObject(DW_PHASE, Byte.valueOf((byte) this.bossPhase));

			if(this.bossPhase == 2) {
				this.airTimeTicks = 0;
				this.airSpecialCooldown = 200;
				this.crowSummonCooldown = 100;
				this.fireStrafeCooldown = 180;
				setBossState(STATE_SOAR_HUNT);
				this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 3.0F, 0.58F);
			} else if(this.bossPhase >= 3) {
				startPhase3Migration();
			}
		}
	}

	private void startPhase3Migration() {
		this.phase3Landed = false;
		setBossFlag(FLAG_PHASE3_LANDED, false);
		setBossFlag(FLAG_GLIDING, false);

		double angle = this.rand.nextDouble() * Math.PI * 2.0D;
		this.migrateDirX = Math.cos(angle);
		this.migrateDirZ = Math.sin(angle);
		this.migrateTargetDist = 1568.0D + this.rand.nextDouble() * 96.0D; // ~100 区块
		this.migrateTraveled = 0.0D;
		this.lastMigrateX = this.posX;
		this.lastMigrateZ = this.posZ;

		setBossState(STATE_PHASE3_MIGRATE);
		this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 3.0F, 0.55F);
	}

	private void tickPhase3Migrate() {
		if(!hasPlayerWithinChaseRange()) {
			this.allowInternalDeath = true;
			super.setDead();
			return;
		}

		double stepDist = Math.hypot(this.posX - this.lastMigrateX, this.posZ - this.lastMigrateZ);
		if(stepDist < 16.0D) {
			this.migrateTraveled += stepDist;
		}
		this.lastMigrateX = this.posX;
		this.lastMigrateZ = this.posZ;

		double aheadX = this.posX + this.migrateDirX * 28.0D;
		double aheadZ = this.posZ + this.migrateDirZ * 28.0D;
		double groundY = Math.max(getSurfaceY(this.posX, this.posZ), getSurfaceY(aheadX, aheadZ));
		double cruiseY = Math.min(230.0D, Math.max(groundY + 18.0D, EuropaLostMode.SEA_LEVEL + 20.0D));

		flyForwardToward(aheadX, cruiseY, aheadZ, 0.88D, 7.0F, 0.45D, 0.35D, true);

		if(this.ticksExisted % 24 == 0) {
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.wings", 2.4F, 0.78F);
		}

		if(this.migrateTraveled >= this.migrateTargetDist && (this.stateTimer % 5 == 0)) {
			double[] spot = findSuitableLandingSpot(this.posX, this.posZ, 24);
			if(spot != null) {
				this.landTargetX = spot[0];
				this.landTargetY = spot[1];
				this.landTargetZ = spot[2];
				setBossState(STATE_PHASE3_LANDING);
				this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 3.0F, 0.65F);
			}
		}
	}

	private void tickPhase3Landing() {
		if(!hasPlayerWithinChaseRange()) {
			this.allowInternalDeath = true;
			super.setDead();
			return;
		}

		double dx = this.landTargetX - this.posX;
		double dz = this.landTargetZ - this.posZ;
		double dy = this.landTargetY - this.posY;
		double horizDist = Math.sqrt(dx * dx + dz * dz);

		double speed = MathHelper.clamp_double(horizDist * 0.06D + 0.14D, 0.14D, 0.72D);
		flyForwardToward(this.landTargetX, this.landTargetY, this.landTargetZ, speed, 9.0F, 0.25D, 0.45D, false);

		if(this.onGround || (horizDist < 3.2D && Math.abs(dy) < 2.0D) || this.stateTimer >= 120) {
			this.motionX = 0.0D;
			this.motionY = 0.0D;
			this.motionZ = 0.0D;
			this.airSpeed = 0.0D;
			this.phase3Landed = true;
			setBossFlag(FLAG_PHASE3_LANDED, true);
			this.groundAttackRounds = 0;
			this.wingAttackCooldown = 24;
			setBossState(STATE_GROUND_DEFEND);
			this.worldObj.playSoundAtEntity(this, "random.explode", 2.0F, 0.55F);
			this.worldObj.playSoundAtEntity(this, "mob.enderdragon.growl", 3.0F, 0.55F);
		}
	}

	@SuppressWarnings("rawtypes")
	private boolean hasPlayerWithinChaseRange() {
		List players = this.worldObj.playerEntities;
		if(players == null || players.isEmpty()) return false;
		double maxSq = CHASE_FAIL_DIST * CHASE_FAIL_DIST;
		for(int i = 0; i < players.size(); i++) {
			EntityPlayer p = (EntityPlayer) players.get(i);
			if(p == null || !p.isEntityAlive() || p.dimension != this.dimension) continue;
			if(this.getDistanceSqToEntity(p) <= maxSq) {
				return true;
			}
		}
		return false;
	}

	// =========================================================================
	// 合适着陆点扫描
	// =========================================================================

	private double[] findSuitableLandingSpot(double centerX, double centerZ, int maxRadius) {
		int cx = MathHelper.floor_double(centerX);
		int cz = MathHelper.floor_double(centerZ);
		for(int r = 0; r <= maxRadius; r += 4) {
			int steps = r == 0 ? 1 : Math.max(8, r);
			for(int i = 0; i < steps; i++) {
				double ang = (Math.PI * 2.0D * i) / steps;
				int tx = cx + MathHelper.floor_double(Math.cos(ang) * r);
				int tz = cz + MathHelper.floor_double(Math.sin(ang) * r);
				int surfaceY = checkLandingFootprint(tx, tz);
				if(surfaceY > 0) {
					return new double[] { tx + 0.5D, surfaceY + 0.2D, tz + 0.5D };
				}
			}
		}
		return null;
	}

	private int checkLandingFootprint(int tx, int tz) {
		if(!this.worldObj.blockExists(tx, 64, tz)) return -1;
		int centerY = this.worldObj.getTopSolidOrLiquidBlock(tx, tz);
		if(centerY < 2 || centerY > 235) return -1;

		int minY = centerY, maxY = centerY;
		for(int ox = -2; ox <= 2; ox++) {
			for(int oz = -2; oz <= 2; oz++) {
				int bx = tx + ox;
				int bz = tz + oz;
				if(!this.worldObj.blockExists(bx, 64, bz)) return -1;
				int y = this.worldObj.getTopSolidOrLiquidBlock(bx, bz);
				if(y < 2 || y > 235) return -1;
				Block ground = this.worldObj.getBlock(bx, y - 1, bz);
				Block above = this.worldObj.getBlock(bx, y, bz);
				if(ground == null || !ground.isOpaqueCube() || ground.getMaterial().isLiquid()) return -1;
				if(ModBlocks.acid_nuclear_seawater != null && (ground == ModBlocks.acid_nuclear_seawater || above == ModBlocks.acid_nuclear_seawater)) return -1;
				if(above != null && above.getMaterial().isLiquid()) return -1;
				if(y < minY) minY = y;
				if(y > maxY) maxY = y;
			}
		}
		if((maxY - minY) > 2) return -1;
		for(int h = 0; h < 7; h++) {
			Block b = this.worldObj.getBlock(tx, centerY + h, tz);
			if(b != null && b.getMaterial().blocksMovement()) return -1;
		}
		return centerY;
	}

	// =========================================================================
	// 角度与多部位同步辅助
	// =========================================================================

	private double angleToPoint(double tx, double tz) {
		double dx = tx - this.posX;
		double dz = tz - this.posZ;
		if(dx * dx + dz * dz < 1.0E-4D) return 0.0D;
		float targetYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
		return MathHelper.wrapAngleTo180_float(targetYaw - this.rotationYaw);
	}

	private void facePoint(double tx, double tz, float maxTurn) {
		double dx = tx - this.posX;
		double dz = tz - this.posZ;
		if(dx * dx + dz * dz < 1.0E-4D) return;
		float targetYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
		this.rotationYaw = approachAngle(this.rotationYaw, targetYaw, maxTurn);
	}

	private static float approachAngle(float current, float target, float maxDelta) {
		float delta = MathHelper.wrapAngleTo180_float(target - current);
		if(delta > maxDelta) delta = maxDelta;
		if(delta < -maxDelta) delta = -maxDelta;
		return current + delta;
	}

	private double getSurfaceY(double x, double z) {
		int bx = MathHelper.floor_double(x);
		int bz = MathHelper.floor_double(z);
		if(!this.worldObj.blockExists(bx, 64, bz)) return Math.max(EuropaLostMode.SEA_LEVEL, this.posY - 12.0D);
		return this.worldObj.getTopSolidOrLiquidBlock(bx, bz);
	}

	public Vec3 getHeadPosition() {
		double radYaw = Math.toRadians(this.rotationYaw);
		double fwdX = -Math.sin(radYaw);
		double fwdZ =  Math.cos(radYaw);
		return Vec3.createVectorHelper(this.posX + fwdX * 4.4D, this.posY + 3.5D, this.posZ + fwdZ * 4.4D);
	}

	private void updateSubParts() {
		double radYaw = Math.toRadians(this.rotationYaw);
		double fwdX = -Math.sin(radYaw);
		double fwdZ =  Math.cos(radYaw);
		double rightX = Math.cos(radYaw);
		double rightZ = Math.sin(radYaw);

		boolean defending = isGroundDefensiveState();
		byte st = getBossState();
		double wingSpread = isAirborneState() ? 5.8D : (st == STATE_WING_STRIKE || st == STATE_TAKEOFF_BLAST ? 6.0D : 2.8D);
		double wingFwd = defending && st == STATE_GROUND_DEFEND ? 2.4D : 0.0D;
		double wingY = isAirborneState() ? (2.6D + Math.sin(this.ticksExisted * 0.26D) * 1.2D) : 2.5D;

		movePart(this.partHead,      this.posX + fwdX * 4.2D, this.posY + 3.4D, this.posZ + fwdZ * 4.2D);
		movePart(this.partBody,      this.posX,               this.posY + 1.0D, this.posZ);
		movePart(this.partWingLeft,  this.posX - rightX * wingSpread + fwdX * wingFwd, this.posY + wingY, this.posZ - rightZ * wingSpread + fwdZ * wingFwd);
		movePart(this.partWingRight, this.posX + rightX * wingSpread + fwdX * wingFwd, this.posY + wingY, this.posZ + rightZ * wingSpread + fwdZ * wingFwd);
		movePart(this.partTail,      this.posX - fwdX * 4.6D, this.posY + 1.7D, this.posZ - fwdZ * 4.6D);
	}

	private static void movePart(EntityDragonPart part, double x, double y, double z) {
		part.onUpdate();
		part.setLocationAndAngles(x, y, z, 0.0F, 0.0F);
	}

	// =========================================================================
	// 客户端：零抖动低通滤波 + 60FPS 平滑骨骼通道 + 粒子
	// =========================================================================

	private static float approach(float cur, float target, float rate) {
		return cur + (target - cur) * rate;
	}

	private void tickClientSmoothAnimation() {
		byte st = getBossState();
		int stTicks = getStateTicks();
		boolean airborne = isAirborneState();

		double dispX = this.posX - this.prevPosX;
		double dispY = this.posY - this.prevPosY;
		double dispZ = this.posZ - this.prevPosZ;

		// 1. 低通速度与航向滤波器（与 EntityEuropaFlier 同源，彻底杜绝抖动与甩头！）
		if(!this.clientFilterInit || (dispX * dispX + dispY * dispY + dispZ * dispZ) > 36.0D) {
			this.clientFilterInit = true;
			this.clientSmoothVx = 0.0D;
			this.clientSmoothVy = 0.0D;
			this.clientSmoothVz = 0.0D;
			this.clientSmoothYaw = this.rotationYaw;
			this.prevClientSmoothYaw = this.rotationYaw;
			this.airBlend = airborne ? 1.0F : 0.0F;
		} else {
			this.clientSmoothVx += (dispX - this.clientSmoothVx) * 0.30D;
			this.clientSmoothVy += (dispY - this.clientSmoothVy) * 0.30D;
			this.clientSmoothVz += (dispZ - this.clientSmoothVz) * 0.30D;
			this.prevClientSmoothYaw = this.clientSmoothYaw;
		}

		double smoothHSpd = Math.sqrt(this.clientSmoothVx * this.clientSmoothVx + this.clientSmoothVz * this.clientSmoothVz);
		float desiredYaw;
		if(airborne && smoothHSpd > 0.05D) {
			desiredYaw = (float) (Math.atan2(this.clientSmoothVz, this.clientSmoothVx) * 180.0D / Math.PI) - 90.0F;
		} else {
			desiredYaw = this.rotationYaw;
		}
		float yawDiff = MathHelper.wrapAngleTo180_float(desiredYaw - this.clientSmoothYaw);
		// 地面用更柔顺的 0.16 低通滤波吸收 1.7.10 实体包 5.6° 朝向阶跃，彻底杜绝原地转向微抖！
		float yawGain = airborne ? 0.22F : 0.16F;
		float yawMax = airborne ? 12.0F : 8.0F;
		float yawStep = MathHelper.clamp_float(yawDiff * yawGain, -yawMax, yawMax);
		this.clientSmoothYaw += yawStep;

		// 仅驱动躯干平滑朝向 renderYawOffset，保留服务端同步的 rotationYawHead 实现真实低头转头盯敌！
		this.prevRenderYawOffset = this.prevClientSmoothYaw;
		this.renderYawOffset = this.clientSmoothYaw;

		// 2. 保存上一 tick 动画通道
		this.prevWingPhase = this.wingPhase;
		this.prevAirBlend = this.airBlend;
		this.prevGlideBlend = this.glideBlend;
		this.prevDiveBlend = this.diveBlend;
		this.prevShieldBlend = this.shieldBlend;
		this.prevGrabBlend = this.grabBlend;
		this.prevFireBlend = this.fireBlend;
		this.prevTakeoffProg = this.takeoffProg;
		this.prevLandingFlareBlend = this.landingFlareBlend;
		this.prevBankRoll = this.bankRoll;
		this.prevBodyPitch = this.bodyPitch;
		this.prevJawOpen = this.jawOpen;
		this.prevCrestFlare = this.crestFlare;
		this.prevWingStrikeProg = this.wingStrikeProg;
		this.prevWalkPhase = this.walkPhase;
		this.prevWalkAmp = this.walkAmp;

		boolean gliding = airborne && (isGlidingVisual() || st == STATE_DESCEND || st == STATE_FIRE_STRAFE);
		boolean diving = (st == STATE_DIVE_STOOP || st == STATE_GRAB_SWOOP);
		boolean shielding = (st == STATE_GROUND_DEFEND || st == STATE_WING_STRIKE);
		boolean grabbing = (st == STATE_GRAB_CARRY || st == STATE_GRAB_SWOOP);
		boolean breathingFire = (st == STATE_FIRE_STRAFE && stTicks > 20);
		boolean flareLanding = (st == STATE_LANDING_FLARE || st == STATE_PHASE3_LANDING);

		float flapRate;
		if(!airborne) flapRate = 0.05F;
		else if(diving) flapRate = 0.04F;
		else if(gliding) flapRate = 0.04F;
		else if(st == STATE_PHASE_TRANSITION || st == STATE_GRAB_CARRY) flapRate = 0.36F;
		else if(st == STATE_PHASE3_MIGRATE) flapRate = 0.32F;
		else flapRate = isPhase2() ? 0.29F : 0.24F;
		this.wingPhase += flapRate;

		this.airBlend = approach(this.airBlend, airborne ? 1.0F : 0.0F, 0.18F);
		this.glideBlend = approach(this.glideBlend, gliding ? 1.0F : 0.0F, 0.14F);
		this.diveBlend = approach(this.diveBlend, diving ? 1.0F : 0.0F, 0.24F);
		this.shieldBlend = approach(this.shieldBlend, shielding ? 1.0F : 0.0F, 0.20F);
		this.grabBlend = approach(this.grabBlend, grabbing ? 1.0F : 0.0F, 0.22F);
		this.fireBlend = approach(this.fireBlend, breathingFire ? 1.0F : 0.0F, 0.22F);
		this.landingFlareBlend = approach(this.landingFlareBlend, flareLanding ? 1.0F : 0.0F, 0.18F);

		float targetTakeoff = (st == STATE_TAKEOFF_BLAST) ? MathHelper.clamp_float(stTicks / 22.0F, 0.0F, 1.0F) : 0.0F;
		this.takeoffProg = (st == STATE_TAKEOFF_BLAST) ? targetTakeoff : approach(this.takeoffProg, 0.0F, 0.28F);

		float targetStrike = (st == STATE_WING_STRIKE) ? MathHelper.clamp_float(stTicks / 30.0F, 0.0F, 1.0F) : 0.0F;
		this.wingStrikeProg = (st == STATE_WING_STRIKE) ? targetStrike : approach(this.wingStrikeProg, 0.0F, 0.28F);

		// 压坡角与俯仰角均由低通滤波后的平滑速度与转弯角速度驱动 -> 绝对零抖动！
		float targetBank = airborne ? MathHelper.clamp_float(-yawStep * 0.055F, -0.45F, 0.45F) : 0.0F;
		this.bankRoll = approach(this.bankRoll, targetBank, 0.15F);

		float targetPitch = 0.0F;
		if(diving) {
			targetPitch = 0.52F;
		} else if(flareLanding) {
			targetPitch = -0.36F;
		} else if(st == STATE_GRAB_CARRY) {
			targetPitch = -0.22F;
		} else if(st == STATE_FIRE_STRAFE) {
			targetPitch = 0.12F;
		} else if(airborne && smoothHSpd > 0.05D) {
			targetPitch = MathHelper.clamp_float((float) (-Math.atan2(this.clientSmoothVy, Math.max(0.18D, smoothHSpd)) * 0.58D), -0.32F, 0.38F);
		}
		this.bodyPitch = approach(this.bodyPitch, targetPitch, 0.14F);

		// 沉稳巨兽步态驱动：仅在真正迈步移动（smoothHSpd > 0.04）或大幅转身时慢节奏迈腿，停步即稳，绝不原地高频抽腿！
		if(!airborne) {
			float moveActivity = smoothHSpd > 0.04D ? MathHelper.clamp_float((float) ((smoothHSpd - 0.03D) * 3.2D), 0.0F, 1.0F) : 0.0F;
			float turnActivity = Math.abs(yawStep) > 2.0F ? Math.min(0.40F, (Math.abs(yawStep) - 2.0F) * 0.07F) : 0.0F;
			float targetAmp = Math.max(moveActivity, turnActivity);
			this.walkAmp = approach(this.walkAmp, targetAmp, 0.12F);
			this.walkPhase += this.walkAmp * 0.22F;
		} else {
			this.walkAmp = approach(this.walkAmp, 0.0F, 0.16F);
		}

		float targetJaw = 0.0F;
		if(breathingFire) targetJaw = 0.90F;
		else if(st == STATE_DIVE_LOCK || st == STATE_PHASE_TRANSITION) targetJaw = 0.64F;
		else if(st == STATE_WING_STRIKE && stTicks >= 10 && stTicks <= 20) targetJaw = 0.60F;
		else if(st == STATE_TAKEOFF_BLAST && stTicks >= 6 && stTicks <= 16) targetJaw = 0.66F;
		this.jawOpen = approach(this.jawOpen, targetJaw, 0.22F);

		float targetCrest = isPhase2() ? 0.30F : 0.05F;
		if(diving) targetCrest = -0.22F;
		else if(st == STATE_PHASE_TRANSITION || st == STATE_DIVE_LOCK || st == STATE_TAKEOFF_BLAST) targetCrest = 0.70F;
		this.crestFlare = approach(this.crestFlare, targetCrest, 0.16F);

		// 3. 粒子特效
		if(isPhaseInvulnerable() && (this.ticksExisted % 2 == 0)) {
			for(int i = 0; i < 3; i++) {
				this.worldObj.spawnParticle("enchantmenttable",
						this.posX + (this.rand.nextDouble() - 0.5D) * 9.0D,
						this.posY + 1.5D + this.rand.nextDouble() * 4.5D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 9.0D,
						0.0D, 0.24D, 0.0D);
			}
			if(st == STATE_PHASE3_MIGRATE) {
				this.worldObj.spawnParticle("flame",
						this.posX + (this.rand.nextDouble() - 0.5D) * 4.0D,
						this.posY + 2.0D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 4.0D,
						0.0D, 0.05D, 0.0D);
				this.worldObj.spawnParticle("largesmoke",
						this.posX + (this.rand.nextDouble() - 0.5D) * 5.0D,
						this.posY + 1.5D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 5.0D,
						0.0D, 0.02D, 0.0D);
			}
		}

		if(isPhase2() && (this.ticksExisted % 3 == 0)) {
			this.worldObj.spawnParticle("happyVillager",
					this.posX + (this.rand.nextDouble() - 0.5D) * 8.0D,
					this.posY + 1.5D + this.rand.nextDouble() * 3.0D,
					this.posZ + (this.rand.nextDouble() - 0.5D) * 8.0D,
					0.0D, 0.04D, 0.0D);
		}

		if(st == STATE_DIVE_STOOP
				|| (st == STATE_WING_STRIKE && stTicks >= 12 && stTicks <= 18)
				|| (st == STATE_TAKEOFF_BLAST && stTicks >= 10 && stTicks <= 16)) {
			int n = (st == STATE_TAKEOFF_BLAST) ? 8 : 4;
			for(int i = 0; i < n; i++) {
				double a = this.rand.nextDouble() * Math.PI * 2.0D;
				this.worldObj.spawnParticle("cloud",
						this.posX + Math.cos(a) * (2.5D + this.rand.nextDouble() * 3.5D),
						this.posY + 0.6D + this.rand.nextDouble() * 1.5D,
						this.posZ + Math.sin(a) * (2.5D + this.rand.nextDouble() * 3.5D),
						Math.cos(a) * 0.42D, 0.08D, Math.sin(a) * 0.42D);
			}
		}

		if(st == STATE_FIRE_STRAFE && stTicks > 22) {
			Vec3 head = getHeadPosition();
			double radYaw = Math.toRadians(this.clientSmoothYaw);
			double fwdX = -Math.sin(radYaw);
			double fwdZ =  Math.cos(radYaw);
			for(int i = 0; i < 6; i++) {
				double t = 0.25D + i * 0.16D;
				this.worldObj.spawnParticle("flame",
						head.xCoord + fwdX * (t * 3.5D) + (this.rand.nextDouble() - 0.5D) * 1.2D,
						head.yCoord - t * 3.6D + (this.rand.nextDouble() - 0.5D) * 0.6D,
						head.zCoord + fwdZ * (t * 3.5D) + (this.rand.nextDouble() - 0.5D) * 1.2D,
						fwdX * 0.15D, -0.22D, fwdZ * 0.15D);
			}
			double fx = head.xCoord + fwdX * 2.6D;
			double fz = head.zCoord + fwdZ * 2.6D;
			double fy = getSurfaceY(fx, fz) + 0.15D;
			this.clientFlameX[this.clientFlameCursor] = fx;
			this.clientFlameY[this.clientFlameCursor] = fy;
			this.clientFlameZ[this.clientFlameCursor] = fz;
			this.clientFlameAge[this.clientFlameCursor] = 65;
			this.clientFlameCursor = (this.clientFlameCursor + 1) % CLIENT_FLAME_BUF;
		}
		for(int i = 0; i < CLIENT_FLAME_BUF; i++) {
			if(this.clientFlameAge[i] > 0) {
				this.clientFlameAge[i]--;
				if((this.ticksExisted + i) % 2 == 0) {
					this.worldObj.spawnParticle("flame",
							this.clientFlameX[i] + (this.rand.nextDouble() - 0.5D) * 2.8D,
							this.clientFlameY[i] + this.rand.nextDouble() * 0.8D,
							this.clientFlameZ[i] + (this.rand.nextDouble() - 0.5D) * 2.8D,
							0.0D, 0.08D, 0.0D);
					this.worldObj.spawnParticle("smoke",
							this.clientFlameX[i] + (this.rand.nextDouble() - 0.5D) * 2.5D,
							this.clientFlameY[i] + 0.4D + this.rand.nextDouble() * 1.0D,
							this.clientFlameZ[i] + (this.rand.nextDouble() - 0.5D) * 2.5D,
							0.0D, 0.10D, 0.0D);
				}
			}
		}
	}

	// =========================================================================
	// 掉落物 / 音效 / NBT
	// =========================================================================

	@Override
	protected void dropFewItems(boolean recentlyHit, int looting) {
		if(ModItems.europa_starmap_core != null) {
			int cores = 2 + this.rand.nextInt(3) + Math.min(2, Math.max(0, looting));
			this.dropItem(ModItems.europa_starmap_core, cores);
		}
		if(ModItems.silica_carapace_plate != null) {
			int plates = 6 + this.rand.nextInt(6) + Math.max(0, looting);
			this.dropItem(ModItems.silica_carapace_plate, plates);
		}
		if(com.hbm.items.ModItems.gem_alexandrite != null) {
			int gems = 2 + this.rand.nextInt(3);
			this.dropItem(com.hbm.items.ModItems.gem_alexandrite, gems);
		}
	}

	@Override
	protected String getLivingSound() { return "mob.enderdragon.growl"; }

	@Override
	protected String getHurtSound() { return "mob.enderdragon.hit"; }

	@Override
	protected String getDeathSound() { return "mob.enderdragon.end"; }

	@Override
	protected float getSoundVolume() { return 2.8F; }

	@Override
	protected float getSoundPitch() { return 0.72F + this.rand.nextFloat() * 0.14F; }

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setFloat("AuthHealth", this.authHealth);
		nbt.setInteger("BossPhase", this.bossPhase);
		nbt.setInteger("PendingNextPhase", this.pendingNextPhase);
		nbt.setBoolean("Phase3Landed", this.phase3Landed);
		nbt.setByte("BossState", getBossState());
		nbt.setInteger("StateTimer", this.stateTimer);
		nbt.setFloat("RangedAccum", this.rangedDamageAccum);
		nbt.setInteger("GroundRounds", this.groundAttackRounds);
		nbt.setInteger("AirSpecCD", this.airSpecialCooldown);
		nbt.setInteger("CrowCD", this.crowSummonCooldown);
		nbt.setInteger("FireCD", this.fireStrafeCooldown);
		nbt.setDouble("MigDirX", this.migrateDirX);
		nbt.setDouble("MigDirZ", this.migrateDirZ);
		nbt.setDouble("MigTraveled", this.migrateTraveled);
		nbt.setDouble("MigTarget", this.migrateTargetDist);
		nbt.setDouble("LandX", this.landTargetX);
		nbt.setDouble("LandY", this.landTargetY);
		nbt.setDouble("LandZ", this.landTargetZ);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		this.readingFromNBT = true;
		try {
			super.readEntityFromNBT(nbt);
		} finally {
			this.readingFromNBT = false;
		}
		this.bossPhase = nbt.hasKey("BossPhase") ? MathHelper.clamp_int(nbt.getInteger("BossPhase"), 1, 3) : 1;
		this.pendingNextPhase = nbt.hasKey("PendingNextPhase") ? MathHelper.clamp_int(nbt.getInteger("PendingNextPhase"), 1, 3) : this.bossPhase;
		this.phase3Landed = nbt.getBoolean("Phase3Landed");
		this.dataWatcher.updateObject(DW_PHASE, Byte.valueOf((byte) this.bossPhase));
		setBossFlag(FLAG_PHASE3_LANDED, this.phase3Landed);

		float savedHp = nbt.hasKey("AuthHealth") ? nbt.getFloat("AuthHealth") : super.getHealth();
		if(savedHp <= 0.0F && (!this.phase3Landed || this.bossPhase < 3)) {
			savedHp = Math.max(1.0F, getCurrentPhaseFloor());
		}
		setAuthHealthInternal(savedHp);

		byte st = nbt.hasKey("BossState") ? nbt.getByte("BossState") : STATE_SOAR_HUNT;
		if(st == STATE_GRAB_CARRY || st == STATE_GRAB_SWOOP) {
			st = STATE_SOAR_HUNT;
		}
		setBossState(st);
		this.stateTimer = nbt.getInteger("StateTimer");
		this.rangedDamageAccum = nbt.getFloat("RangedAccum");
		this.groundAttackRounds = nbt.getInteger("GroundRounds");
		if(nbt.hasKey("AirSpecCD")) this.airSpecialCooldown = nbt.getInteger("AirSpecCD");
		if(nbt.hasKey("CrowCD")) this.crowSummonCooldown = nbt.getInteger("CrowCD");
		if(nbt.hasKey("FireCD")) this.fireStrafeCooldown = nbt.getInteger("FireCD");
		if(nbt.hasKey("MigDirX")) this.migrateDirX = nbt.getDouble("MigDirX");
		if(nbt.hasKey("MigDirZ")) this.migrateDirZ = nbt.getDouble("MigDirZ");
		this.migrateTraveled = nbt.getDouble("MigTraveled");
		if(nbt.hasKey("MigTarget")) this.migrateTargetDist = nbt.getDouble("MigTarget");
		this.landTargetX = nbt.getDouble("LandX");
		this.landTargetY = nbt.getDouble("LandY");
		this.landTargetZ = nbt.getDouble("LandZ");
		this.lastMigrateX = this.posX;
		this.lastMigrateZ = this.posZ;
	}
}
