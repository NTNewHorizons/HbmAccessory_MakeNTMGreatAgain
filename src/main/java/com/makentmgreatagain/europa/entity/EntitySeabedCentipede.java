package com.makentmgreatagain.europa.entity;

import java.util.ArrayList;
import java.util.List;

import com.hbm.lib.ModDamageSource;
import com.hbm.util.DamageResistanceHandler.DamageClass;
import com.makentmgreatagain.europa.EuropaCentipedeTideManager;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 「渊底酸蜈」(Abyssal Acid Centipede)：
 * <ul>
 *   <li>宽 1 格，随机体长 <b>4~9 格</b>；每多 1 格 +2 生命（4 格 = 20 血，9 格 = 30 血）；</li>
 *   <li>完整实现 {@link IEntityMultiPart}：<b>每个体节都具备独立受击框与实体碰撞体积</b>，命中任意体节均可造成伤害；</li>
 *   <li>启用 {@code ignoreFrustumCheck = true}，杜绝头节出屏时整条多节模型突然消失；</li>
 *   <li>重做体长感知防堵 AI：移动前按自身体长探查前方净空深度与通道宽度，主动避开会卡死长躯体的狭窄死角与室内低顶棚，
 *       高污染时迅捷攀爬露天立柱/外墙/悬崖直扑玩家；</li>
 *   <li>流畅无穿模运动学：体节间距 0.84 格（与 14~15px 模型重叠零裂缝）、平滑转弯半径、
 *       相邻关节严格最大 90° 弯折限制、非相邻体节自碰撞防打结与方块防穿模推离。</li>
 * </ul>
 */
public class EntitySeabedCentipede extends EntityCreature implements IEntityMultiPart, IMob, IVomitResistant {

	public static final int MIN_SEGMENTS = 4;
	public static final int MAX_SEGMENTS = 9;
	/** 相邻体节中心距（0.84 格，配合 14~15px 实体体节模型实现 90° 弯折也零裂缝） */
	public static final double SEGMENT_SPACING = 0.84D;

	/** 4 个战术变种常量 */
	public static final int VARIANT_NORMAL  = 0;
	public static final int VARIANT_SWARMER = 1;
	public static final int VARIANT_ARMORED = 2;
	public static final int VARIANT_SPITTER = 3;

	/** DataWatcher 16: bit 0 = 垂直爬墙中, bit 1 = 高污染/渊潮追猎, bit 2 = 啃咬动作, bit 3 = 渊潮精英首领 */
	private static final int DW_STATE_FLAGS = 16;
	private static final int FLAG_CLIMBING  = 1;
	private static final int FLAG_ENRAGED   = 2;
	private static final int FLAG_BITING    = 4;
	private static final int FLAG_TIDE_ELITE = 1 << 3;
	/** DataWatcher 17: 体长体节数 (4..9) */
	private static final int DW_SEGMENT_COUNT = 17;
	/** DataWatcher 18: 战术变种 (0=常规, 1=疾行幼蜈, 2=重甲, 3=喷酸) */
	private static final int DW_VARIANT = 18;

	private static final double BASE_MOVE_SPEED = 0.36D;

	public final double[] segX = new double[MAX_SEGMENTS];
	public final double[] segY = new double[MAX_SEGMENTS];
	public final double[] segZ = new double[MAX_SEGMENTS];
	public final double[] prevSegX = new double[MAX_SEGMENTS];
	public final double[] prevSegY = new double[MAX_SEGMENTS];
	public final double[] prevSegZ = new double[MAX_SEGMENTS];

	public final float[] segYaw = new float[MAX_SEGMENTS];
	public final float[] segPitch = new float[MAX_SEGMENTS];
	public final float[] prevSegYaw = new float[MAX_SEGMENTS];
	public final float[] prevSegPitch = new float[MAX_SEGMENTS];

	private final double[] fwdX = new double[MAX_SEGMENTS];
	private final double[] fwdY = new double[MAX_SEGMENTS];
	private final double[] fwdZ = new double[MAX_SEGMENTS];
	/** 每节独立的物理垂直速度、着地/贴壁标记与所贴墙面朝向（彻底消除僵直悬空与穿石块） */
	private final double[] segVelY = new double[MAX_SEGMENTS];
	private final boolean[] segGrounded = new boolean[MAX_SEGMENTS];
	private final boolean[] segOnWall = new boolean[MAX_SEGMENTS];
	private final double[] segWallInX = new double[MAX_SEGMENTS];
	private final double[] segWallInZ = new double[MAX_SEGMENTS];
	private final List<AxisAlignedBB> tmpSegBoxes = new ArrayList<AxisAlignedBB>(8);
	private boolean segmentsInitialized = false;
	private int initializedSegCount = 0;
	private float initializedModelScale = 0.0F;

	/** 每个体节的独立子碰撞/受击实体（通过 getParts 暴露给 MC 射线与碰撞系统） */
	private EntityCentipedePart[] bodyParts;
	private int syncedPartCount = 0;

	public float walkPhase;
	public float prevWalkPhase;

	private double desiredDirX = 1.0D;
	private double desiredDirZ = 0.0D;
	private double curHeadingX = 1.0D;
	private double curHeadingZ = 0.0D;
	private int pathDecisionTimer = 0;
	private int turnCooldown = 0;
	private int idlePauseTimer = 0;
	private int unstuckTimer = 0;
	private int stuckCounter = 0;
	private int crestLedgeTicks = 0;
	private double lastCheckX, lastCheckY, lastCheckZ;

	/** 混合 A* 寻路 + 固定方向绕障 + 大跨度巡逻路点（根除盯墙发呆与原地转圈） */
	private PathEntity activeNavPath = null;
	private int navRepathCooldown = 0;
	private int detourTicks = 0;
	private int detourSide = 1;
	private double detourDirX = 1.0D;
	private double detourDirZ = 0.0D;
	private int wallStallCount = 0;
	private boolean hasPatrolPoint = false;
	private double patrolPointX;
	private double patrolPointY;
	private double patrolPointZ;
	private int patrolRemainTicks = 0;

	private int biteCooldown = 0;
	private int biteAnimTicks = 0;
	private int spitCooldown = 0;
	private int surgeTicks = 0;
	private boolean pollutionEnraged = false;
	private boolean frenzyRaider = false;
	private int frenzyRemainTicks = 0;
	private int provokedTimer = 0;
	private EntityLivingBase huntTarget = null;
	private boolean hasRaidAnchor = false;
	private double raidAnchorX;
	private double raidAnchorY;
	private double raidAnchorZ;
	private boolean surfaceSwimming = false;
	/** 同族分离向量（头部与体节），避免多只围攻时在目标点上叠成一团 */
	private double allySepX = 0.0D;
	private double allySepZ = 0.0D;
	/** 围攻时绕目标环形站位用的固定方位角（弧度）与是否已初始化 */
	private double assaultRingAngle = 0.0D;
	private boolean assaultRingAngleSet = false;
	/** 避免重甲酸蜈的 40% 弹道减伤在 attackEntityFrom 与 LivingHurtEvent 间重复结算 */
	private boolean ballisticReducedInAttack = false;

	public EntitySeabedCentipede(World world) {
		super(world);
		// 构造阶段一次性预分配 MAX_SEGMENTS 个子体节，保证服务端/客户端实体 ID 严格连续且永不重建替换
		this.bodyParts = new EntityCentipedePart[MAX_SEGMENTS];
		for(int i = 0; i < MAX_SEGMENTS; i++) {
			this.bodyParts[i] = new EntityCentipedePart(this, i, 0.92F, 0.68F);
		}
		this.setSize(0.92F, 0.68F);
		this.stepHeight = 1.05F;
		this.ignoreFrustumCheck = true;
		this.renderDistanceWeight = 3.0D;
		this.experienceValue = 6;
		if(world != null && !world.isRemote) {
			int len = MIN_SEGMENTS + world.rand.nextInt(MAX_SEGMENTS - MIN_SEGMENTS + 1);
			setSegmentCount(len);
			double ang = world.rand.nextDouble() * Math.PI * 2.0D;
			this.desiredDirX = Math.cos(ang);
			this.desiredDirZ = Math.sin(ang);
			this.curHeadingX = this.desiredDirX;
			this.curHeadingZ = this.desiredDirZ;
		}
		ensureBodyParts(getSegmentCount());
	}

	@Override
	public void setEntityId(int id) {
		super.setEntityId(id);
		if(this.bodyParts != null) {
			for(int i = 0; i < this.bodyParts.length; i++) {
				if(this.bodyParts[i] != null) {
					this.bodyParts[i].setEntityId(id + 1 + i);
				}
			}
		}
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_STATE_FLAGS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_SEGMENT_COUNT, Byte.valueOf((byte) MIN_SEGMENTS));
		this.dataWatcher.addObject(DW_VARIANT, Byte.valueOf((byte) VARIANT_NORMAL));
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(30.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(BASE_MOVE_SPEED);
		this.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(0.85D);
		this.getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(48.0D);
	}

	/** 基础生命 30 点；3 个体节以上每增加 1 个体节额外 +20 生命（4 节 = 50，5 节 = 70，…，9 节 = 150）。 */
	public static double computeBaseMaxHealth(int segs) {
		int extra = Math.max(0, segs - 3);
		return 30.0D + extra * 20.0D;
	}

	public int getVariant() {
		int v = this.dataWatcher.getWatchableObjectByte(DW_VARIANT);
		return MathHelper.clamp_int(v, VARIANT_NORMAL, VARIANT_SPITTER);
	}

	public boolean isTideElite() {
		return getStateFlag(FLAG_TIDE_ELITE);
	}

	/** 统一视觉与体节链缩放倍率（Entity 物理间距与 Render 渲染共用，彻底消除变种缩放导致的断节缝隙）。 */
	public float getVariantModelScale() {
		int v = getVariant();
		boolean elite = isTideElite();
		switch(v) {
		case VARIANT_SWARMER:
			return 0.82F;
		case VARIANT_ARMORED:
			return elite ? 1.22F : 1.12F;
		default:
			return elite ? 1.16F : 1.00F;
		}
	}

	/**
	 * 配置渊潮战术变种与精英首领属性（统一写入体节数、最大生命、移速并回满血）。
	 */
	public void configureTideVariant(int variant, boolean elite) {
		int v = MathHelper.clamp_int(variant, VARIANT_NORMAL, VARIANT_SPITTER);
		this.dataWatcher.updateObject(DW_VARIANT, Byte.valueOf((byte) v));
		setStateFlag(FLAG_TIDE_ELITE, elite);

		int segs;
		double maxHp;
		double moveSpeed = BASE_MOVE_SPEED;
		double knockbackRes = 0.85D;
		int exp;

		switch(v) {
		case VARIANT_SWARMER:
			segs = 4;
			maxHp = computeBaseMaxHealth(segs); // 50 HP
			moveSpeed = BASE_MOVE_SPEED * 1.38D;
			exp = 8;
			break;
		case VARIANT_ARMORED:
			if(elite) {
				segs = 9;
				maxHp = computeBaseMaxHealth(segs) * 2.0D; // 300 HP
				moveSpeed = BASE_MOVE_SPEED * 1.12D;
				knockbackRes = 1.00D;
				exp = 45;
			} else {
				segs = 7 + this.rand.nextInt(3); // 7..9 节
				maxHp = computeBaseMaxHealth(segs) * 1.5D; // 165..225 HP
				moveSpeed = BASE_MOVE_SPEED * 1.05D;
				knockbackRes = 0.95D;
				exp = 20 + (segs - 7) * 4;
			}
			break;
		case VARIANT_SPITTER:
			segs = 5 + this.rand.nextInt(2); // 5..6 节
			maxHp = computeBaseMaxHealth(segs); // 70..90 HP
			moveSpeed = BASE_MOVE_SPEED * 1.06D;
			exp = 14;
			break;
		case VARIANT_NORMAL:
		default:
			segs = 4 + this.rand.nextInt(3); // 4..6 节
			maxHp = computeBaseMaxHealth(segs); // 50..90 HP
			exp = 6 + segs;
			break;
		}

		this.dataWatcher.updateObject(DW_SEGMENT_COUNT, Byte.valueOf((byte) segs));
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(maxHp);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(moveSpeed);
		this.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(knockbackRes);
		this.setHealth((float) maxHp);
		this.experienceValue = exp;
		ensureBodyParts(segs);
		if(v == VARIANT_SPITTER) {
			this.spitCooldown = 22 + this.rand.nextInt(18);
		}
	}

	public int getSegmentCount() {
		int c = this.dataWatcher.getWatchableObjectByte(DW_SEGMENT_COUNT);
		return MathHelper.clamp_int(c, MIN_SEGMENTS, MAX_SEGMENTS);
	}

	/** 基础 30 血，3 节以上每多 1 节 +20 血（4 节 = 50，9 节 = 150）。 */
	public void setSegmentCount(int count) {
		int clamped = MathHelper.clamp_int(count, MIN_SEGMENTS, MAX_SEGMENTS);
		this.dataWatcher.updateObject(DW_SEGMENT_COUNT, Byte.valueOf((byte) clamped));
		double hp = computeBaseMaxHealth(clamped);
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(hp);
		this.setHealth((float) hp);
		this.experienceValue = 6 + clamped;
		ensureBodyParts(clamped);
	}

	private void ensureBodyParts(int count) {
		float scale = getVariantModelScale();
		if(this.bodyParts == null) {
			this.bodyParts = new EntityCentipedePart[MAX_SEGMENTS];
			int baseId = this.getEntityId();
			for(int i = 0; i < MAX_SEGMENTS; i++) {
				this.bodyParts[i] = new EntityCentipedePart(this, i, 0.92F * scale, 0.68F * scale);
				this.bodyParts[i].setEntityId(baseId + 1 + i);
			}
		}
		if(this.syncedPartCount == count && Math.abs(this.initializedModelScale - scale) < 0.01F) {
			return;
		}
		for(int i = 0; i < this.bodyParts.length; i++) {
			EntityCentipedePart part = this.bodyParts[i];
			if(part == null) continue;
			if(i < count) {
				float w = ((i == count - 1) ? 0.78F : 0.92F) * scale;
				float h = ((i == count - 1) ? 0.56F : 0.68F) * scale;
				part.setPartSize(w, h);
				part.active = true;
			} else {
				part.active = false;
				part.setPartSize(0.01F, 0.01F);
			}
		}
		this.syncedPartCount = count;
		this.initializedModelScale = scale;
	}

	// ==================== IEntityMultiPart：全体节受击与碰撞 ====================

	@Override
	public Entity[] getParts() {
		ensureBodyParts(getSegmentCount());
		return this.bodyParts;
	}

	@Override
	public World func_82194_d() {
		return this.worldObj;
	}

	/** 由污染暴怒潮召唤时调用：将本只渊底酸蜈置为暴怒追猎态，从海底爬出四面八方围攻玩家（最长持续 4 分钟后自动平息）。 */
	public void setPollutionFrenzyTarget(EntityPlayer player) {
		this.frenzyRaider = true;
		this.frenzyRemainTicks = 4800;
		this.pollutionEnraged = true;
		setStateFlag(2, true);
		this.idlePauseTimer = 0;
		if(player != null && !player.capabilities.isCreativeMode) {
			this.huntTarget = player;
			initAssaultRingAngle(player.posX, player.posZ);
			double dx = player.posX - this.posX;
			double dz = player.posZ - this.posZ;
			double d = Math.sqrt(dx * dx + dz * dz);
			if(d > 0.01D) {
				this.desiredDirX = dx / d;
				this.desiredDirZ = dz / d;
				this.curHeadingX = this.desiredDirX;
				this.curHeadingZ = this.desiredDirZ;
			}
		}
	}

	/** 设置渊潮强攻目标坐标锚点（即使玩家处于创造模式测试炮塔，酸蜈也会浮水冲锋并爬上该平台）。 */
	public void setTideAssaultAnchor(double x, double y, double z) {
		this.hasRaidAnchor = true;
		this.raidAnchorX = x;
		this.raidAnchorY = y;
		this.raidAnchorZ = z;
		initAssaultRingAngle(x, z);
		aimFrenzyHeadingToward(x, z);
	}

	/** 以刷出位置相对目标的方位初始化环形站位角，保证成波刷出的个体天然分散在目标四周。 */
	private void initAssaultRingAngle(double tx, double tz) {
		if(this.assaultRingAngleSet) return;
		double dx = this.posX - tx;
		double dz = this.posZ - tz;
		if(dx * dx + dz * dz > 0.25D) {
			this.assaultRingAngle = Math.atan2(dz, dx);
		} else {
			this.assaultRingAngle = wrapRadians(this.getEntityId() * 2.399963229728653D);
		}
		this.assaultRingAngleSet = true;
	}

	/** 方便渊潮刷出后（含创造模式 OP 测试时）统一将初始航向对准目标平台方向。 */
	public void aimFrenzyHeadingToward(double tx, double tz) {
		double dx = tx - this.posX;
		double dz = tz - this.posZ;
		double d = Math.sqrt(dx * dx + dz * dz);
		if(d > 0.01D) {
			this.desiredDirX = dx / d;
			this.desiredDirZ = dz / d;
			this.curHeadingX = this.desiredDirX;
			this.curHeadingZ = this.desiredDirZ;
		}
	}

	public boolean isFrenzyRaider() {
		return this.frenzyRaider;
	}

	/** 判定是否为能量/微波/电磁/激光/等离子/亚原子类伤害（重甲酸蜈不减免，体节可传导）。 */
	public static boolean isEnergyDamage(DamageSource source) {
		if(source == null) return false;
		if(source == ModDamageSource.microwave
				|| source == ModDamageSource.electricity
				|| source == ModDamageSource.enervation
				|| source == ModDamageSource.broadcast
				|| source == ModDamageSource.ams
				|| source == ModDamageSource.amsCore
				|| ModDamageSource.getIsTau(source)
				|| ModDamageSource.getIsSubatomic(source)) {
			return true;
		}
		String type = source.damageType;
		if(type == null) return false;
		if(type.equals(ModDamageSource.s_laser)
				|| type.equals(ModDamageSource.s_emp)
				|| type.equals(ModDamageSource.s_immolator)
				|| type.equals(ModDamageSource.s_tau)
				|| type.equals(ModDamageSource.s_combineball)
				|| type.startsWith(ModDamageSource.s_zomg_prefix)) {
			return true;
		}
		return DamageClass.ELECTRIC.isApplicable(type)
				|| DamageClass.PLASMA.isApplicable(type)
				|| DamageClass.LASER.isApplicable(type)
				|| DamageClass.MICROWAVE.isApplicable(type)
				|| DamageClass.SUBATOMIC.isApplicable(type)
				|| "microwave".equalsIgnoreCase(type)
				|| "electricity".equalsIgnoreCase(type);
	}

	/** 判定该伤害是否应触发重甲酸蜈（VARIANT_ARMORED）的 40% 常规弹道/投射物减伤。 */
	public boolean isArmoredBallisticReduced(DamageSource source) {
		if(source == null || getVariant() != VARIANT_ARMORED) return false;
		if(!source.isProjectile()) return false;
		if(source.isExplosion() || source.isFireDamage() || source.isMagicDamage()) return false;
		if(isEnergyDamage(source)) return false;
		return true;
	}

	public boolean isBallisticReducedInAttack() {
		return this.ballisticReducedInAttack;
	}

	@Override
	public boolean attackEntityFromPart(EntityDragonPart part, DamageSource source, float amount) {
		if(source == null || amount <= 0.0F) return false;
		if(source.getEntity() == this) return false;
		if(this.worldObj != null && !this.worldObj.isRemote && source.getEntity() instanceof EntityLivingBase) {
			EntityLivingBase attacker = (EntityLivingBase) source.getEntity();
			if(!(attacker instanceof EntitySeabedCentipede)
					&& !(attacker instanceof EntityPlayer && ((EntityPlayer) attacker).capabilities.isCreativeMode)) {
				this.huntTarget = attacker;
				this.provokedTimer = 400; // 被激怒后追击反击 20 秒
				this.idlePauseTimer = 0;
				this.detourTicks = 0;
				this.hasPatrolPoint = false;
				this.surgeTicks = 45;
			}
		}
		if(part instanceof EntityCentipedePart && ((EntityCentipedePart) part).segmentIndex > 0) {
			// 投射物/炮塔弹药/能量/爆炸/火焰/魔法类命中体节按 0.45 倍率传导至本体
			boolean conductDamage = source.isProjectile()
					|| source.isExplosion()
					|| source.isFireDamage()
					|| source.isMagicDamage()
					|| isEnergyDamage(source)
					|| source.getEntity() == null;
			if(conductDamage) {
				return this.attackEntityFrom(source, amount * 0.45F);
			}
			// 近战击打体节同样传导减伤后的伤害（打头仍为 100% 伤害）；重甲变种附带低音量甲壳铿锵反馈
			boolean armored = (getVariant() == VARIANT_ARMORED);
			if(armored && this.worldObj != null && !this.worldObj.isRemote && source.getEntity() != null) {
				this.worldObj.playSoundAtEntity(part, "random.anvil_land", 0.22F, 1.65F + this.rand.nextFloat() * 0.20F);
			}
			return this.attackEntityFrom(source, amount * (armored ? 0.35F : 0.55F));
		}
		return this.attackEntityFrom(source, amount);
	}

	@Override
	protected void collideWithEntity(Entity entity) {
		// 碰触不产生额外推挤/碰伤效果
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if(source == DamageSource.inWall) return false;
		if(source != null && source.getEntity() instanceof EntitySeabedCentipede) return false;
		boolean appliedReduction = false;
		if(amount > 0.0F && isArmoredBallisticReduced(source)) {
			amount *= 0.60F;
			appliedReduction = true;
		}
		boolean hit;
		this.ballisticReducedInAttack = appliedReduction;
		try {
			hit = super.attackEntityFrom(source, amount);
		} finally {
			this.ballisticReducedInAttack = false;
		}
		if(hit && !this.worldObj.isRemote && source != null) {
			this.idlePauseTimer = 0;
			this.surgeTicks = 45;
			if(this.frenzyRaider) {
				this.detourTicks = 0;
				this.hasPatrolPoint = false;
			}
			Entity src = source.getEntity();
			if(src instanceof EntityLivingBase && !(src instanceof EntitySeabedCentipede)
					&& !(src instanceof EntityPlayer && ((EntityPlayer) src).capabilities.isCreativeMode)) {
				this.huntTarget = (EntityLivingBase) src;
				this.provokedTimer = 400;
			}
		}
		return hit;
	}

	@Override
	public void onDeath(DamageSource cause) {
		super.onDeath(cause);
		if(this.worldObj != null && !this.worldObj.isRemote) {
			EuropaCentipedeTideManager.onCentipedeDied(this.worldObj, this);
		}
	}

	@Override
	public void setDead() {
		if(this.worldObj != null && !this.worldObj.isRemote) {
			EuropaCentipedeTideManager.onCentipedeDied(this.worldObj, this);
		}
		super.setDead();
		if(this.bodyParts != null) {
			for(int i = 0; i < this.bodyParts.length; i++) {
				if(this.bodyParts[i] != null) {
					this.bodyParts[i].setDead();
				}
			}
		}
	}

	// ==================== 状态位与基础属性 ====================

	private void setStateFlag(int mask, boolean val) {
		byte cur = this.dataWatcher.getWatchableObjectByte(DW_STATE_FLAGS);
		byte next = val ? (byte) (cur | mask) : (byte) (cur & ~mask);
		if(next != cur) {
			this.dataWatcher.updateObject(DW_STATE_FLAGS, Byte.valueOf(next));
		}
	}

	public boolean getStateFlag(int mask) {
		return (this.dataWatcher.getWatchableObjectByte(DW_STATE_FLAGS) & mask) != 0;
	}

	public boolean isClimbingWall() {
		return getStateFlag(1);
	}

	public boolean isPollutionEnraged() {
		return getStateFlag(2);
	}

	public boolean isBitingVisual() {
		return getStateFlag(4);
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	protected void fall(float distance) {}

	@Override
	protected Item getDropItem() {
		return null;
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int eliteMult = isTideElite() ? 2 : 1;
		if(com.makentmgreatagain.init.ModItems.centipede_chitin_plate != null) {
			// 按体长 4..9 节掉落 1..2 块重甲节壳，越长掉越多；渊潮精英首领翻倍
			int segs = getSegmentCount();
			int base = 1 + Math.max(0, (segs - MIN_SEGMENTS) / 3); // 4-6->1, 7-9->2
			int plates = (base + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0)) * eliteMult;
			this.dropItem(com.makentmgreatagain.init.ModItems.centipede_chitin_plate, plates);
		}
		if(com.makentmgreatagain.init.ModItems.centipede_venom_gland != null) {
			if(this.rand.nextInt(100) < (50 + Math.max(0, lootingModifier) * 15)) {
				this.dropItem(com.makentmgreatagain.init.ModItems.centipede_venom_gland, eliteMult);
			}
		}
	}

	@Override
	protected void dropRareDrop(int par1) {}

	// ==================== 主循环：AI + 体节运动学 + 子体节碰撞同步 ====================

	@Override
	public void onLivingUpdate() {
		super.onLivingUpdate();

		int segCount = getSegmentCount();
		ensureBodyParts(segCount);

		if(this.biteCooldown > 0) this.biteCooldown--;
		if(this.spitCooldown > 0) this.spitCooldown--;
		if(this.surgeTicks > 0) this.surgeTicks--;
		if(this.biteAnimTicks > 0) {
			this.biteAnimTicks--;
			if(!this.worldObj.isRemote && this.biteAnimTicks == 0) {
				setStateFlag(4, false);
			}
		}

		if(!this.worldObj.isRemote) {
			this.fallDistance = 0.0F;
			if((this.ticksExisted % 20) == 0
					&& EuropaCentipedeTideManager.consumePendingCleanup(this.worldObj, this.getUniqueID().toString())) {
				this.setDead();
				return;
			}
			if(this.isEntityAlive() && this.deathTime <= 0) {
				updateLengthAwareAI(segCount);
			} else {
				this.motionX *= 0.80D;
				this.motionZ *= 0.80D;
			}
		} else if(this.isEntityAlive() && this.deathTime <= 0 && getVariant() == VARIANT_SPITTER) {
			// 喷酸蜈客户端头部偶发绿色酸液滴落粒子
			if(this.rand.nextInt(5) == 0) {
				double hx = this.segmentsInitialized ? this.segX[0] : this.posX;
				double hy = (this.segmentsInitialized ? this.segY[0] : (this.posY + 0.34D)) - 0.12D;
				double hz = this.segmentsInitialized ? this.segZ[0] : this.posZ;
				this.worldObj.spawnParticle("slime",
						hx + (this.rand.nextDouble() - 0.5D) * 0.42D,
						hy,
						hz + (this.rand.nextDouble() - 0.5D) * 0.42D,
						0.0D, -0.05D, 0.0D);
			}
		}

		// 行波步足相位（随真实移动速度顺畅推进）
		this.prevWalkPhase = this.walkPhase;
		double stepDx = this.posX - this.prevPosX;
		double stepDy = this.posY - this.prevPosY;
		double stepDz = this.posZ - this.prevPosZ;
		double moved = Math.sqrt(stepDx * stepDx + stepDy * stepDy + stepDz * stepDz);
		if(moved > 0.004D) {
			this.walkPhase += (float) Math.min(1.35D, moved * 4.4D);
		}

		// 更新无裂缝、防自穿、最大 90° 弯折体节链，并同步所有子体节碰撞与受击框
		updateSegmentChain(segCount, moved);
		syncBodyPartEntities(segCount);
	}

	/**
	 * 混合 A* 路点 + 酸海表层浮游 + 承诺单侧绕障运动 AI：
	 * <ul>
	 *   <li>陆地/基地甲板优先复用原生 A* 路径提取拐角路点，自然绕过墙体、板条箱与廊柱，不再死顶一面墙；</li>
	 *   <li>目标位于正上方/正下方或紧闭室内部可直达时，禁止反复 180° 折返转圈，自动切入 8~15 格大跨度外围巡猎路点；</li>
	 *   <li>受阻脱困时锁定单一绕行侧 50~70 ticks，不被近距直指逻辑次帧覆盖，彻底根除来回抽搐与原地打转。</li>
	 * </ul>
	 */
	private void updateLengthAwareAI(int segCount) {
		int slot = this.ticksExisted + this.getEntityId();
		if(this.pathDecisionTimer > 0) this.pathDecisionTimer--;
		if(this.turnCooldown > 0) this.turnCooldown--;
		if(this.idlePauseTimer > 0) this.idlePauseTimer--;
		if(this.unstuckTimer > 0) this.unstuckTimer--;
		if(this.crestLedgeTicks > 0) this.crestLedgeTicks--;
		if(this.navRepathCooldown > 0) this.navRepathCooldown--;
		if(this.detourTicks > 0) this.detourTicks--;
		if(this.patrolRemainTicks > 0) {
			this.patrolRemainTicks--;
			if(this.patrolRemainTicks == 0) {
				this.hasPatrolPoint = false;
			}
		}

		// 1. 仇恨与暴怒态维护
		if(this.provokedTimer > 0) {
			this.provokedTimer--;
			if(this.provokedTimer == 0 && !this.frenzyRaider) {
				this.huntTarget = null;
			}
		}

		if(this.frenzyRaider) {
			if(this.frenzyRemainTicks > 0) {
				this.frenzyRemainTicks--;
			}
			if(this.frenzyRemainTicks <= 0) {
				this.frenzyRaider = false;
				this.pollutionEnraged = false;
				setStateFlag(2, false);
				if(this.provokedTimer <= 0) {
					this.huntTarget = null;
				}
			}
		}

		// 过密自清理：仅清理非渊潮、非激怒的野生堆积个体
		if((slot % 100) == 0 && this.ticksExisted > 200 && this.provokedTimer <= 0
				&& !this.frenzyRaider && !isTideElite()
				&& !this.isNoDespawnRequired() && !this.hasCustomNameTag()) {
			AxisAlignedBB crowdBox = AxisAlignedBB.getBoundingBox(
					this.posX - 48.0D, 1.0D, this.posZ - 48.0D,
					this.posX + 48.0D, 140.0D, this.posZ + 48.0D);
			@SuppressWarnings("unchecked")
			List<EntitySeabedCentipede> nearby = this.worldObj.getEntitiesWithinAABB(EntitySeabedCentipede.class, crowdBox);
			if(nearby != null && nearby.size() > 12) {
				this.setDead();
				return;
			}
		}

		if((slot % 10) == 0) {
			if(this.frenzyRaider) {
				this.pollutionEnraged = true;
				setStateFlag(2, true);
				boolean needPlayer = (this.huntTarget == null || !this.huntTarget.isEntityAlive()
						|| !(this.huntTarget instanceof EntityPlayer)
						|| ((EntityPlayer) this.huntTarget).capabilities.isCreativeMode);
				if(needPlayer) {
					EntityPlayer nearest = this.worldObj.getClosestVulnerablePlayerToEntity(this, 128.0D);
					if(nearest != null) {
						this.huntTarget = nearest;
					} else if(this.huntTarget != null && (!this.huntTarget.isEntityAlive()
							|| (this.huntTarget instanceof EntityPlayer && ((EntityPlayer) this.huntTarget).capabilities.isCreativeMode))) {
						this.huntTarget = null;
					}
				}
			} else if((slot % 40) == 0) {
				this.pollutionEnraged = false;
				setStateFlag(2, false);
				if(this.huntTarget != null && (!this.huntTarget.isEntityAlive()
						|| (this.huntTarget instanceof EntityPlayer && ((EntityPlayer) this.huntTarget).capabilities.isCreativeMode)
						|| this.getDistanceSqToEntity(this.huntTarget) > 400.0D)) {
					this.huntTarget = null;
					this.provokedTimer = 0;
				}
			}
		}

		if(this.huntTarget != null && (!this.huntTarget.isEntityAlive()
				|| (this.huntTarget instanceof EntityPlayer && ((EntityPlayer) this.huntTarget).capabilities.isCreativeMode))) {
			this.huntTarget = null;
		}
		if(this.huntTarget != null) {
			this.hasRaidAnchor = true;
			this.raidAnchorX = this.huntTarget.posX;
			this.raidAnchorY = this.huntTarget.posY;
			this.raidAnchorZ = this.huntTarget.posZ;
			this.idlePauseTimer = 0;
		}

		boolean hasAssaultGoal = (this.huntTarget != null) || (this.frenzyRaider && this.hasRaidAnchor);
		if(hasAssaultGoal) {
			// 参战/渊潮个体绝不原地打盹停顿，保持持续猛攻欲望
			this.idlePauseTimer = 0;
		}
		double goalX = (this.huntTarget != null) ? this.huntTarget.posX : this.raidAnchorX;
		double goalY = (this.huntTarget != null) ? this.huntTarget.posY : this.raidAnchorY;
		double goalZ = (this.huntTarget != null) ? this.huntTarget.posZ : this.raidAnchorZ;

		// 1a. 同族分离 + 近身环形围攻站位：多只酸蜈不再全部冲向玩家中心叠成一团，
		// 而是按各自方位停在目标四周 1.9~2.28 格的环上，面向目标撕咬；挤在一起时沿环切线错开。
		this.allySepX = 0.0D;
		this.allySepZ = 0.0D;
		if(hasAssaultGoal) {
			updateAllySeparation();
		}
		double rawGoalDistSq = (goalX - this.posX) * (goalX - this.posX) + (goalZ - this.posZ) * (goalZ - this.posZ);
		double rawGoalDy = goalY - this.posY;
		boolean ringAssault = false;
		// 有真实猎物时绕其本人站位；创造模式测试只有强攻锚点时，同样绕锚点分散成环形，而不是全部重叠在锚点中心
		double ringCenterX = (this.huntTarget != null) ? this.huntTarget.posX : this.raidAnchorX;
		double ringCenterY = (this.huntTarget != null) ? this.huntTarget.posY : this.raidAnchorY;
		double ringCenterZ = (this.huntTarget != null) ? this.huntTarget.posZ : this.raidAnchorZ;
		if(hasAssaultGoal && getVariant() != VARIANT_SPITTER
				&& rawGoalDistSq <= 49.0D && Math.abs(rawGoalDy) <= 3.2D) {
			initAssaultRingAngle(ringCenterX, ringCenterZ);
			double sepSq = this.allySepX * this.allySepX + this.allySepZ * this.allySepZ;
			if(sepSq > 0.0001D) {
				double tangentX = -Math.sin(this.assaultRingAngle);
				double tangentZ = Math.cos(this.assaultRingAngle);
				double tangential = this.allySepX * tangentX + this.allySepZ * tangentZ;
				this.assaultRingAngle = wrapRadians(this.assaultRingAngle
						+ MathHelper.clamp_double(tangential * 0.035D, -0.06D, 0.06D));
			}
			double scale = getVariantModelScale();
			double ringRadius = Math.min(2.28D, 1.90D + Math.max(0.0D, scale - 1.0F) * 0.45D
					+ (this.getEntityId() & 3) * 0.07D);
			// 环位点若被墙体/家具占住，则沿环旋转寻找最近的可站立即位，避免死磕墙里的点
			double ringAngle = this.assaultRingAngle;
			boolean ringOpen = false;
			for(int attempt = 0; attempt < 6; attempt++) {
				double rx = ringCenterX + Math.cos(ringAngle) * ringRadius;
				double rz = ringCenterZ + Math.sin(ringAngle) * ringRadius;
				int bx = MathHelper.floor_double(rx);
				int bz = MathHelper.floor_double(rz);
				int bodyY = MathHelper.floor_double(ringCenterY + 0.25D);
				Block b1 = this.worldObj.getBlock(bx, bodyY, bz);
				Block b2 = this.worldObj.getBlock(bx, bodyY + 1, bz);
				if(!b1.getMaterial().isSolid() && !b2.getMaterial().isSolid()) {
					this.assaultRingAngle = wrapRadians(ringAngle);
					ringOpen = true;
					break;
				}
				ringAngle += 0.52D;
			}
			if(ringOpen) {
				goalX = ringCenterX + Math.cos(this.assaultRingAngle) * ringRadius;
				goalZ = ringCenterZ + Math.sin(this.assaultRingAngle) * ringRadius;
				goalY = ringCenterY;
				ringAssault = true;
			}
		}

		// 1b. 自然伏地停顿（仅限野生非参战个体）
		if(!hasAssaultGoal && this.idlePauseTimer > 0) {
			this.surfaceSwimming = false;
			this.motionX *= 0.65D;
			this.motionZ *= 0.65D;
			this.stuckCounter = 0;
			setStateFlag(1, false);
			float yawNow = yawFromDir(this.curHeadingX, this.curHeadingZ);
			this.rotationYaw = yawNow;
			this.renderYawOffset = yawNow;
			this.rotationYawHead = yawNow;
			return;
		}

		boolean inAcidWater = isInAcidSeawaterNow();
		boolean wantSurfaceSwim = hasAssaultGoal && inAcidWater && (goalY >= EuropaLostMode.SEA_LEVEL - 1.5D);
		double toGoalX = goalX - this.posX;
		double toGoalZ = goalZ - this.posZ;
		double goalHorizDistSq = toGoalX * toGoalX + toGoalZ * toGoalZ;
		double goalDy = goalY - this.posY;
		boolean holdingRing = ringAssault && goalHorizDistSq < 0.64D && Math.abs(goalDy) < 2.0D && this.detourTicks <= 0;

		// 喷酸蜈远程定点条件（水平 6~20 格 + 视线畅通 + 不在爬墙）
		boolean spitterHoldAndSpit = (this.huntTarget != null
				&& getVariant() == VARIANT_SPITTER
				&& goalHorizDistSq >= 36.0D && goalHorizDistSq <= 400.0D
				&& !isClimbingWall()
				&& Math.abs(goalDy) <= 12.0D
				&& this.canEntityBeSeen(this.huntTarget));

		// 近身咬击刹车状态（距离生存目标 < 2.2 格且高度差 < 1.8 格）：贴近后稳住咬击，不冲过头绕圈
		boolean closeMeleeBrake = (this.huntTarget != null
				&& goalHorizDistSq < 4.84D
				&& Math.abs(goalDy) < 1.8D
				&& this.canEntityBeSeen(this.huntTarget));

		// 2. 位移停滞检测（每 16 tick 采样一次真实推进，绕障后迅速重回主攻）
		if((slot % 16) == 0) {
			double dSq = (this.posX - this.lastCheckX) * (this.posX - this.lastCheckX)
					+ (this.posY - this.lastCheckY) * (this.posY - this.lastCheckY)
					+ (this.posZ - this.lastCheckZ) * (this.posZ - this.lastCheckZ);
			this.lastCheckX = this.posX;
			this.lastCheckY = this.posY;
			this.lastCheckZ = this.posZ;

			if(spitterHoldAndSpit || closeMeleeBrake || holdingRing) {
				this.stuckCounter = 0;
				this.wallStallCount = 0;
			} else if(dSq < 0.36D) {
				this.stuckCounter++;
				if(this.stuckCounter >= 1) {
					this.stuckCounter = 0;
					this.wallStallCount++;
					this.activeNavPath = null;
					this.navRepathCooldown = 20;

					if(this.wallStallCount >= 3 && !inAcidWater) {
						// 连续 3 次撞死墙（如目标藏在全封闭混凝土室内）：沿基地外围 5~10 格短程包抄找入口，不再远遁
						this.wallStallCount = 0;
						this.detourTicks = 0;
						pickSweepingPatrolPoint(hasAssaultGoal ? goalX : this.posX,
								hasAssaultGoal ? goalZ : this.posZ, 5.5D, 10.5D, hasAssaultGoal);
						if(hasAssaultGoal && this.patrolRemainTicks > 55) {
							this.patrolRemainTicks = 55;
						}
					} else {
						// 敏捷单侧绕行（参战 22~32 tick 迅速绕过墙角后立刻回扑）
						beginCommittedDetour(segCount, hasAssaultGoal);
					}
				}
			} else {
				this.stuckCounter = 0;
				if(dSq > 1.8D) {
					this.wallStallCount = 0;
				}
			}
		}

		// 3. 方向决策（严格优先级：环位停驻面向目标 > 喷酸定点 > 承诺绕障 > 近身刹车咬合 > 酸海表层直扑 > 巡逻 > A* 寻路/直线猛冲）
		if(holdingRing && this.huntTarget != null) {
			double toTX = this.huntTarget.posX - this.posX;
			double toTZ = this.huntTarget.posZ - this.posZ;
			double td = Math.max(0.001D, Math.sqrt(toTX * toTX + toTZ * toTZ));
			this.desiredDirX = toTX / td;
			this.desiredDirZ = toTZ / td;
		} else if(spitterHoldAndSpit) {
			double d = Math.max(0.001D, Math.sqrt(goalHorizDistSq));
			this.desiredDirX = toGoalX / d;
			this.desiredDirZ = toGoalZ / d;
		} else if(this.detourTicks > 0) {
			if(this.huntTarget != null && this.detourTicks < 18 && Math.abs(goalDy) < 2.2D
					&& this.canEntityBeSeen(this.huntTarget)) {
				double d = Math.max(0.001D, Math.sqrt(goalHorizDistSq));
				if(!hasObstacleWithin(toGoalX / d, toGoalZ / d, 2)) {
					this.detourTicks = 0;
					this.desiredDirX = toGoalX / d;
					this.desiredDirZ = toGoalZ / d;
				}
			}
			if(this.detourTicks > 0) {
				if(this.isCollidedHorizontally && this.turnCooldown <= 0) {
					this.turnCooldown = 14;
					this.detourSide = -this.detourSide;
					double a = Math.atan2(this.curHeadingZ, this.curHeadingX) + this.detourSide * 1.45D;
					this.detourDirX = Math.cos(a);
					this.detourDirZ = Math.sin(a);
				}
				this.desiredDirX = this.detourDirX;
				this.desiredDirZ = this.detourDirZ;
			}
		} else if(closeMeleeBrake) {
			double d = Math.max(0.001D, Math.sqrt(goalHorizDistSq));
			this.desiredDirX = toGoalX / d;
			this.desiredDirZ = toGoalZ / d;
		} else if(hasAssaultGoal) {
			// 3a. 创造模式测试：一旦逼近基地锚点（<= 8 格且同层），沿基地防线快速游走逼近炮塔，不停顿打盹
			boolean creativeDeckSweep = (this.huntTarget == null
					&& !inAcidWater
					&& goalHorizDistSq <= 64.0D
					&& Math.abs(goalDy) <= 3.5D);
			// 3b. 目标位于正上方/正下方（水平 < 2.6 格但高差 >= 2.2 格）：避免原地转圈
			boolean verticalDeadzone = (goalHorizDistSq < 6.76D && Math.abs(goalDy) >= 2.2D);

			if(creativeDeckSweep) {
				if(!this.hasPatrolPoint) {
					pickSweepingPatrolPoint(goalX, goalZ, 5.5D, 11.5D, true);
				}
				steerAlongPatrolPoint(segCount, true);
			} else if(this.hasPatrolPoint && !inAcidWater) {
				if(this.huntTarget != null && Math.abs(goalDy) < 2.5D && goalHorizDistSq < 256.0D
						&& this.canEntityBeSeen(this.huntTarget)) {
					double d = Math.max(0.001D, Math.sqrt(goalHorizDistSq));
					if(!hasObstacleWithin(toGoalX / d, toGoalZ / d, 2)) {
						this.hasPatrolPoint = false;
						this.patrolRemainTicks = 0;
						this.desiredDirX = toGoalX / d;
						this.desiredDirZ = toGoalZ / d;
					} else {
						steerAlongPatrolPoint(segCount, true);
					}
				} else {
					steerAlongPatrolPoint(segCount, true);
				}
			} else if(wantSurfaceSwim && !isClimbingWall()) {
				// 酸海表层直扑目标/平台边缘
				double d = Math.max(0.001D, Math.sqrt(goalHorizDistSq));
				this.desiredDirX = toGoalX / d;
				this.desiredDirZ = toGoalZ / d;
			} else if(verticalDeadzone && !isClimbingWall()) {
				if(!steerAlongNavPath(goalX, goalY, goalZ)) {
					pickSweepingPatrolPoint(goalX, goalZ, 6.0D, 11.0D, true);
					if(this.patrolRemainTicks > 50) this.patrolRemainTicks = 50;
					steerAlongPatrolPoint(segCount, true);
				}
			} else if(!isClimbingWall()) {
				// 陆地/甲板追杀：直视无障直扑，有建筑遮挡走 A* 拐点
				double d = Math.max(0.001D, Math.sqrt(goalHorizDistSq));
				double ndx = toGoalX / d;
				double ndz = toGoalZ / d;
				boolean clearDirect = (this.huntTarget != null && Math.abs(goalDy) <= 1.8D
						&& goalHorizDistSq <= 225.0D
						&& this.canEntityBeSeen(this.huntTarget)
						&& !hasObstacleWithin(ndx, ndz, Math.min(4, Math.max(1, (int) d))));
				if(clearDirect) {
					this.activeNavPath = null;
					this.desiredDirX = ndx;
					this.desiredDirZ = ndz;
				} else if(!steerAlongNavPath(goalX, goalY, goalZ)) {
					if((goalDy > 0.8D || (this.pollutionEnraged && this.posY < EuropaLostMode.SEA_LEVEL + 5.0D)
							|| isLowClimbableBarrier(ndx, ndz))
							&& canClimbWallInDirection(ndx, ndz, wantSurfaceSwim)) {
						this.desiredDirX = ndx;
						this.desiredDirZ = ndz;
					} else if(this.pathDecisionTimer <= 0 || (this.isCollidedHorizontally && this.turnCooldown <= 0)) {
						this.pathDecisionTimer = 20;
						this.turnCooldown = 14;
						chooseBestClearanceDirection(segCount, true, goalX, goalY, goalZ, false, wantSurfaceSwim);
					}
				}
			}
		} else {
			// 野生海床/地面长直线巡游
			if(!this.hasPatrolPoint) {
				pickSweepingPatrolPoint(this.posX, this.posZ, 10.0D, 18.0D, false);
			}
			steerAlongPatrolPoint(segCount, false);
		}

		// 3c. 非停驻状态叠加同族分离，避免多人围攻/集团冲锋时多只收束到同一条直线或同一点
		if(hasAssaultGoal && !holdingRing && !spitterHoldAndSpit) {
			double sepLenSq = this.allySepX * this.allySepX + this.allySepZ * this.allySepZ;
			if(sepLenSq > 0.0004D) {
				this.desiredDirX += this.allySepX * 0.85D;
				this.desiredDirZ += this.allySepZ * 0.85D;
				double nd = Math.sqrt(this.desiredDirX * this.desiredDirX + this.desiredDirZ * this.desiredDirZ);
				if(nd > 0.001D) {
					this.desiredDirX /= nd;
					this.desiredDirZ /= nd;
				}
			}
		}

		// 4. 头部平滑转向（带微小死区杜绝左右抖动）
		double curAng = Math.atan2(this.curHeadingZ, this.curHeadingX);
		double desAng = Math.atan2(this.desiredDirZ, this.desiredDirX);
		double diff = wrapRadians(desAng - curAng);
		double absDiff = Math.abs(diff);
		if(absDiff < 0.05D) {
			this.curHeadingX = this.desiredDirX;
			this.curHeadingZ = this.desiredDirZ;
		} else {
			double maxTurnRad = closeMeleeBrake ? 0.28D : (hasAssaultGoal ? 0.20D : 0.12D);
			curAng += MathHelper.clamp_double(diff, -maxTurnRad, maxTurnRad);
			this.curHeadingX = Math.cos(curAng);
			this.curHeadingZ = Math.sin(curAng);
		}

		// 5. 移动、表层游弋与智能攀爬判定
		double speedMult = MathHelper.clamp_double(
				this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue() / BASE_MOVE_SPEED,
				0.5D, 2.0D);
		double surgeMult = (this.surgeTicks > 0) ? 1.22D : 1.0D;
		double speed = (hasAssaultGoal ? (this.pollutionEnraged ? 0.31D : 0.25D) : 0.18D) * speedMult * surgeMult;
		if(closeMeleeBrake) {
			// 贴近目标时平稳降速咬击，绝不冲过头绕圈
			speed *= (goalHorizDistSq < 2.25D ? 0.22D : 0.55D);
		} else if(absDiff > 0.85D) {
			speed *= 0.55D;
		} else if(absDiff > 0.40D) {
			speed *= 0.80D;
		}

		boolean climbing = false;
		this.surfaceSwimming = false;

		boolean wallAhead = hasSolidWallAhead(this.curHeadingX, this.curHeadingZ, wantSurfaceSwim);
		boolean canClimbHere = wallAhead
				&& hasVerticalClimbClearance(this.curHeadingX, this.curHeadingZ)
				&& (wantSurfaceSwim || canClimbWallToOpenTop(this.curHeadingX, this.curHeadingZ));

		if(hasAssaultGoal) {
			if(holdingRing) {
				// 已在环位：不再向目标中心推进，只保留同族轻推侧移并面向目标维持咬合
				this.surfaceSwimming = false;
				this.motionX = this.motionX * 0.55D + this.allySepX * 0.09D;
				this.motionZ = this.motionZ * 0.55D + this.allySepZ * 0.09D;
				this.stuckCounter = 0;
				this.wallStallCount = 0;
			} else if(spitterHoldAndSpit) {
				this.motionX *= 0.45D;
				this.motionZ *= 0.45D;
				this.stuckCounter = 0;
				if(this.spitCooldown <= 0 && absDiff < 1.10D) {
					fireAcidSpit(this.huntTarget);
				}
			} else {
				boolean lowBarrierToGoal = !this.hasPatrolPoint
						&& (this.curHeadingX * toGoalX + this.curHeadingZ * toGoalZ > 0.0D)
						&& isLowClimbableBarrier(this.curHeadingX, this.curHeadingZ);
				boolean wantClimb = (this.detourTicks <= 0)
						&& ((goalDy > 0.8D && !this.hasPatrolPoint)
								|| (this.pollutionEnraged && this.posY < EuropaLostMode.SEA_LEVEL + 5.0D)
								|| lowBarrierToGoal);
				if(wantClimb && canClimbHere) {
					climbing = true;
					this.crestLedgeTicks = 0;
					this.motionY = 0.28D * Math.min(1.25D, speedMult);
					this.motionX = this.curHeadingX * (0.16D * speedMult);
					this.motionZ = this.curHeadingZ * (0.16D * speedMult);
				} else if((this.isClimbingWall() && !wallAhead && goalDy >= -3.5D) || this.crestLedgeTicks > 0) {
					if(this.isClimbingWall() && !wallAhead) {
						this.crestLedgeTicks = 7;
					}
					this.motionY = Math.max(this.motionY, 0.12D);
					this.motionX = this.curHeadingX * (speed * 1.30D);
					this.motionZ = this.curHeadingZ * (speed * 1.30D);
				} else if(wantSurfaceSwim) {
					// 酸海表层高速破浪直扑基地
					this.surfaceSwimming = true;
					double targetSurfY = EuropaLostMode.SEA_LEVEL + 0.55D;
					double yErr = targetSurfY - this.posY;
					this.motionY = MathHelper.clamp_double(yErr * 0.30D, -0.16D, 0.28D);
					this.motionX += (this.curHeadingX * (speed * 1.12D) - this.motionX) * 0.38D;
					this.motionZ += (this.curHeadingZ * (speed * 1.12D) - this.motionZ) * 0.38D;
				} else {
					this.motionX += (this.curHeadingX * speed - this.motionX) * 0.38D;
					this.motionZ += (this.curHeadingZ * speed - this.motionZ) * 0.38D;
				}
			}

			// 强攻近身撕咬：必须满足双向射线无墙体/玻璃/关门阻挡，杜绝隔墙咬伤
			double biteReach = 2.65D + Math.max(0.0F, getVariantModelScale() - 1.0F) * 0.55D;
			if(this.huntTarget != null && this.biteCooldown <= 0 && this.getDistanceSqToEntity(this.huntTarget) <= biteReach * biteReach) {
				double targetX = this.huntTarget.posX;
				double targetY = this.huntTarget.posY + this.huntTarget.height * 0.5D;
				double targetZ = this.huntTarget.posZ;
				double toX = targetX - this.segX[0];
				double toY = targetY - this.segY[0];
				double toZ = targetZ - this.segZ[0];
				double toLen = Math.sqrt(toX * toX + toY * toY + toZ * toZ);
				if(toLen > 0.001D
						&& hasClearAttackRay(this.segX[0], this.segY[0], this.segZ[0], targetX, targetY, targetZ)
						&& hasClearAttackRay(this.posX, this.posY + this.getEyeHeight(), this.posZ, targetX, targetY, targetZ)) {
					double alignDot = (toX * this.fwdX[0] + toY * this.fwdY[0] + toZ * this.fwdZ[0]) / toLen;
					if(alignDot >= 0.35D) {
						int v = getVariant();
						boolean elite = isTideElite();
						float dmg = (v == VARIANT_SWARMER) ? 7.0F
								: (v == VARIANT_ARMORED ? (elite ? 19.0F : 13.5F)
								: (v == VARIANT_SPITTER ? 7.5F : 9.5F));
						this.biteCooldown = (v == VARIANT_SWARMER) ? 10 : (v == VARIANT_ARMORED ? (elite ? 12 : 14) : 12);
						this.biteAnimTicks = 10;
						setStateFlag(4, true);
						if(this.huntTarget.attackEntityFrom(DamageSource.causeMobDamage(this), dmg)) {
							int poisonDur = (v == VARIANT_ARMORED || elite) ? 120 : 100;
							int poisonAmp = (v == VARIANT_ARMORED || elite) ? 1 : 0;
							this.huntTarget.addPotionEffect(new PotionEffect(Potion.poison.id, poisonDur, poisonAmp));
							this.huntTarget.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, elite ? 60 : 40, elite ? 1 : 0));
							this.worldObj.playSoundAtEntity(this, "mob.spider.say", 0.75F, elite ? 0.45F : 0.62F);
						}
					}
				}
			}
		} else {
			// 海床巡游：仅翻越 1~2 格低礁
			if(canClimbHere && this.posY < EuropaLostMode.SEA_LEVEL - 6.0D) {
				int wx = MathHelper.floor_double(this.posX + this.curHeadingX * 0.85D);
				int wy = MathHelper.floor_double(this.posY);
				int wz = MathHelper.floor_double(this.posZ + this.curHeadingZ * 0.85D);
				if(!this.worldObj.getBlock(wx, wy + 2, wz).getMaterial().isSolid()) {
					climbing = true;
					this.motionY = 0.18D;
					this.motionX = this.curHeadingX * 0.11D;
					this.motionZ = this.curHeadingZ * 0.11D;
				}
			}
			if(!climbing) {
				this.motionX += (this.curHeadingX * speed - this.motionX) * 0.32D;
				this.motionZ += (this.curHeadingZ * speed - this.motionZ) * 0.32D;
			}
		}

		setStateFlag(1, climbing);

		float targetYaw = yawFromDir(this.curHeadingX, this.curHeadingZ);
		this.rotationYaw = targetYaw;
		this.renderYawOffset = targetYaw;
		this.rotationYawHead = targetYaw;
	}

	/** 扫描附近同族头部与体节，累加水平排斥向量（封顶 1.2），让围攻个体彼此保持间距。 */
	private void updateAllySeparation() {
		this.allySepX = 0.0D;
		this.allySepZ = 0.0D;
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				this.posX - 6.0D, this.posY - 2.5D, this.posZ - 6.0D,
				this.posX + 6.0D, this.posY + 2.5D, this.posZ + 6.0D);
		@SuppressWarnings("unchecked")
		List<EntitySeabedCentipede> nearby = this.worldObj.getEntitiesWithinAABB(EntitySeabedCentipede.class, box);
		if(nearby == null) return;
		for(int i = 0; i < nearby.size(); i++) {
			EntitySeabedCentipede other = nearby.get(i);
			if(other == null || other == this || !other.isEntityAlive()) continue;
			addAllyRepulsion(other, other.posX, other.posZ, 2.9D, 1.0D);
			if(other.segmentsInitialized) {
				int segs = Math.min(other.getSegmentCount(), MAX_SEGMENTS);
				for(int s = 1; s < segs; s++) {
					addAllyRepulsion(other, other.segX[s], other.segZ[s], 1.7D, 0.75D);
				}
			}
		}
		double len = Math.sqrt(this.allySepX * this.allySepX + this.allySepZ * this.allySepZ);
		if(len > 1.2D) {
			this.allySepX *= 1.2D / len;
			this.allySepZ *= 1.2D / len;
		}
	}

	private void addAllyRepulsion(EntitySeabedCentipede other, double ox, double oz, double radius, double weight) {
		double dx = this.posX - ox;
		double dz = this.posZ - oz;
		double dSq = dx * dx + dz * dz;
		if(dSq >= radius * radius) return;
		double d = Math.sqrt(dSq);
		double nx;
		double nz;
		if(d < 0.05D) {
			double ang = (this.getEntityId() - other.getEntityId()) * 2.399963229728653D;
			nx = Math.cos(ang);
			nz = Math.sin(ang);
			d = 0.05D;
		} else {
			nx = dx / d;
			nz = dz / d;
		}
		double strength = (radius - d) / radius * weight;
		this.allySepX += nx * strength;
		this.allySepZ += nz * strength;
	}

	/** 进入承诺单侧绕障状态（参战时短促 22~32 tick 绕角即回扑；野生 45~60 tick）。 */
	private void beginCommittedDetour(int segCount, boolean assault) {
		double baseAng = Math.atan2(this.curHeadingZ, this.curHeadingX);
		int probe = Math.min(Math.max(4, segCount), 6);
		double leftClear = probeCorridorClearance(Math.cos(baseAng + 1.35D), Math.sin(baseAng + 1.35D), probe);
		double rightClear = probeCorridorClearance(Math.cos(baseAng - 1.35D), Math.sin(baseAng - 1.35D), probe);
		if(Math.abs(leftClear - rightClear) > 0.6D) {
			this.detourSide = (leftClear >= rightClear) ? 1 : -1;
		} else {
			this.detourSide = this.rand.nextBoolean() ? 1 : -1;
		}
		double candAng = baseAng + this.detourSide * 1.45D;
		double backClear = probeCorridorClearance(Math.cos(baseAng + Math.PI), Math.sin(baseAng + Math.PI), probe);
		if(Math.max(leftClear, rightClear) < 1.5D && backClear > 2.5D) {
			candAng = baseAng + Math.PI + (this.rand.nextDouble() - 0.5D) * 0.6D;
		}
		this.detourDirX = Math.cos(candAng);
		this.detourDirZ = Math.sin(candAng);
		this.detourTicks = assault ? (22 + this.rand.nextInt(11)) : (45 + this.rand.nextInt(16));
		this.turnCooldown = 14;
	}

	/**
	 * 使用原生 A* 寻路获取绕开墙体与建筑的下一个可行走拐点；
	 * 仅在路径有效且终结点确实比当前更靠近目标（或可顺畅推进）时返回 {@code true}。
	 */
	private boolean steerAlongNavPath(double tx, double ty, double tz) {
		if(this.navRepathCooldown <= 0 || this.activeNavPath == null || this.activeNavPath.isFinished()) {
			this.navRepathCooldown = 24;
			this.activeNavPath = this.getNavigator().getPathToXYZ(tx, ty, tz);
		}
		if(this.activeNavPath == null || this.activeNavPath.isFinished()) {
			return false;
		}
		// 检查路径终点是否真正有效（若终点离目标还比自己更远，说明路径不通，交由攀爬或巡逻接管）
		PathPoint end = this.activeNavPath.getFinalPathPoint();
		if(end != null) {
			double endDistSq = (end.xCoord + 0.5D - tx) * (end.xCoord + 0.5D - tx)
					+ (end.zCoord + 0.5D - tz) * (end.zCoord + 0.5D - tz);
			double myDistSq = (this.posX - tx) * (this.posX - tx) + (this.posZ - tz) * (this.posZ - tz);
			if(endDistSq > myDistSq + 16.0D && endDistSq > 36.0D) {
				this.activeNavPath = null;
				return false;
			}
		}

		while(!this.activeNavPath.isFinished()) {
			Vec3 wp = this.activeNavPath.getVectorFromIndex(this, this.activeNavPath.getCurrentPathIndex());
			double dx = wp.xCoord - this.posX;
			double dz = wp.zCoord - this.posZ;
			double dSq = dx * dx + dz * dz;
			if(dSq < 1.85D) {
				this.activeNavPath.incrementPathIndex();
				continue;
			}
			double d = Math.sqrt(dSq);
			this.desiredDirX = dx / d;
			this.desiredDirZ = dz / d;
			return true;
		}
		return false;
	}

	/** 清理掉已替换为双参版本的旧单参绕障入口 */

	/** 选取一个 8~16 格外的真实可站立大跨度巡逻路点（基地甲板或开阔海床），杜绝小圈来回踱步。 */
	private void pickSweepingPatrolPoint(double centerX, double centerZ, double minDist, double maxDist, boolean preferDryDeck) {
		double curAng = Math.atan2(this.curHeadingZ, this.curHeadingX);
		int baseY = MathHelper.floor_double(this.posY);

		double bestX = this.posX;
		double bestY = this.posY;
		double bestZ = this.posZ;
		double bestScore = -1e9D;
		boolean found = false;

		for(int attempt = 0; attempt < 14; attempt++) {
			double ang;
			if(attempt < 8) {
				// 优先沿前进大扇区或围绕基地中心均匀扩散，避免频繁 180° 折返画圈
				ang = preferDryDeck
						? (this.rand.nextDouble() * Math.PI * 2.0D)
						: (curAng + (this.rand.nextDouble() - 0.5D) * 2.4D);
			} else {
				ang = this.rand.nextDouble() * Math.PI * 2.0D;
			}
			double dist = minDist + this.rand.nextDouble() * (maxDist - minDist);
			double rx = (preferDryDeck ? centerX : this.posX) + Math.cos(ang) * dist;
			double rz = (preferDryDeck ? centerZ : this.posZ) + Math.sin(ang) * dist;
			int bx = MathHelper.floor_double(rx);
			int bz = MathHelper.floor_double(rz);
			if(!this.worldObj.blockExists(bx, MathHelper.clamp_int(baseY, 1, 250), bz)) continue;

			// 寻找该坐标附近真实可落脚地表（±3 格高度内）
			int groundY = -1;
			for(int dy = 3; dy >= -3; dy--) {
				int y = baseY + dy;
				if(y < 2 || y > 250) continue;
				Block floor = this.worldObj.getBlock(bx, y - 1, bz);
				Block b0 = this.worldObj.getBlock(bx, y, bz);
				Block b1 = this.worldObj.getBlock(bx, y + 1, bz);
				boolean solidFloor = floor != null && floor.getMaterial().blocksMovement() && !floor.getMaterial().isLiquid();
				boolean clearSpace = (b0 == null || !b0.getMaterial().blocksMovement())
						&& (b1 == null || !b1.getMaterial().blocksMovement());
				if(solidFloor && clearSpace) {
					if(preferDryDeck && (b0 == ModBlocks.acid_nuclear_seawater || floor == ModBlocks.acid_nuclear_seawater)) {
						continue;
					}
					groundY = y;
					break;
				}
			}
			if(groundY < 0) continue;

			double selfDistSq = (rx - this.posX) * (rx - this.posX) + (rz - this.posZ) * (rz - this.posZ);
			if(selfDistSq < 25.0D) continue; // 至少距当前位置 5 格以上，杜绝原地小圈
			double dirAng = Math.atan2(rz - this.posZ, rx - this.posX);
			double turnCost = Math.abs(wrapRadians(dirAng - curAng));
			double score = Math.sqrt(selfDistSq) - turnCost * 2.2D;
			if(score > bestScore) {
				bestScore = score;
				bestX = bx + 0.5D;
				bestY = groundY;
				bestZ = bz + 0.5D;
				found = true;
			}
		}

		if(found) {
			this.hasPatrolPoint = true;
			this.patrolPointX = bestX;
			this.patrolPointY = bestY;
			this.patrolPointZ = bestZ;
			this.patrolRemainTicks = 110 + this.rand.nextInt(50);
			this.activeNavPath = null;
			this.navRepathCooldown = 0;
		} else {
			// 找不到干燥甲板点时沿开阔方向长距离推进
			this.hasPatrolPoint = false;
			double a = curAng + (this.rand.nextBoolean() ? 0.9D : -0.9D);
			this.desiredDirX = Math.cos(a);
			this.desiredDirZ = Math.sin(a);
			this.detourDirX = this.desiredDirX;
			this.detourDirZ = this.desiredDirZ;
			this.detourTicks = 45;
		}
	}

	/** 沿当前巡逻路点平滑推进（结合 A* 绕障），到达后仅野生个体停顿，参战个体立刻切换下一逼近点。 */
	private void steerAlongPatrolPoint(int segCount, boolean deckPatrol) {
		if(!this.hasPatrolPoint) return;
		double dx = this.patrolPointX - this.posX;
		double dz = this.patrolPointZ - this.posZ;
		double dSq = dx * dx + dz * dz;
		if(dSq < 5.0D) {
			this.hasPatrolPoint = false;
			this.patrolRemainTicks = 0;
			this.activeNavPath = null;
			if(!deckPatrol && !this.frenzyRaider && this.huntTarget == null) {
				this.idlePauseTimer = 30 + this.rand.nextInt(38);
			}
			return;
		}
		if(steerAlongNavPath(this.patrolPointX, this.patrolPointY, this.patrolPointZ)) {
			return;
		}
		double d = Math.sqrt(dSq);
		this.desiredDirX = dx / d;
		this.desiredDirZ = dz / d;
	}

	/** 检查指定方向前方的墙体是否真的有可登顶的开阔顶缘（排除直接顶进悬空天花板底面的无效攀爬）。 */
	private boolean canClimbWallInDirection(double dx, double dz, boolean checkUpperEdge) {
		return hasSolidWallAhead(dx, dz, checkUpperEdge)
				&& hasVerticalClimbClearance(dx, dz)
				&& canClimbWallToOpenTop(dx, dz);
	}

	/** 向上扫描墙面 1~8 格，确保不会爬到一半撞进正上方封顶屋檐/悬空底板卡死。 */
	private boolean canClimbWallToOpenTop(double dx, double dz) {
		return canClimbWallToOpenTop(dx, dz, 8);
	}

	private boolean canClimbWallToOpenTop(double dx, double dz, int maxHeight) {
		int cx = MathHelper.floor_double(this.posX);
		int cz = MathHelper.floor_double(this.posZ);
		int wx = MathHelper.floor_double(this.posX + dx * 0.90D);
		int wz = MathHelper.floor_double(this.posZ + dz * 0.90D);
		int baseY = MathHelper.floor_double(this.posY + 0.05D);
		for(int h = 1; h <= maxHeight; h++) {
			int y = baseY + h;
			if(y > 252) return false;
			// 当前竖直爬升通道正上方出现实心屋檐/底板：不可登顶，直接放弃攀爬改绕行！
			if(this.worldObj.getBlock(cx, y, cz).getMaterial().isSolid()) {
				return false;
			}
			// 墙面在高度 h 处结束且顶部至少有 2 格净空：说明可顺利翻上平台/屋顶
			if(!isClimbableObstacle(wx, y, wz) && !isClimbableObstacle(wx, y + 1, wz)) {
				return true;
			}
		}
		return false;
	}

	/** 判定前方障碍是否为高度 <= 3 格的可翻越低矮护栏/矮墙（同层追击时可直接翻越，避免被铁丝网/护栏挡死）。 */
	private boolean isLowClimbableBarrier(double dx, double dz) {
		return hasSolidWallAhead(dx, dz, false)
				&& hasVerticalClimbClearance(dx, dz)
				&& canClimbWallToOpenTop(dx, dz, 3);
	}

	/**
	 * 双向射线遮挡检测：检查两点之间是否被带碰撞箱的方块（墙体、玻璃、关闭门扇、楼板等）阻挡。
	 * 忽略液体与无碰撞植物，并对起点可能卡入实心方块内部的情况做反向复检。
	 */
	private boolean hasClearAttackRay(double x0, double y0, double z0, double x1, double y1, double z1) {
		if(this.worldObj == null) return false;
		// 注意：MC 1.7.10 的 func_147447_a 会原地修改起点 Vec3，两次检测必须各自构造新向量
		if(this.worldObj.func_147447_a(
				Vec3.createVectorHelper(x0, y0, z0),
				Vec3.createVectorHelper(x1, y1, z1),
				false, true, false) != null) {
			return false;
		}
		return this.worldObj.func_147447_a(
				Vec3.createVectorHelper(x1, y1, z1),
				Vec3.createVectorHelper(x0, y0, z0),
				false, true, false) == null;
	}

	/** 喷酸蜈向目标喷射一发酸液弹（每 28~39 tick 一次，零方块破坏；发射前校验防穿墙）。 */
	private void fireAcidSpit(EntityLivingBase target) {
		if(target == null || !target.isEntityAlive()) return;
		double hx = this.segmentsInitialized ? this.segX[0] : this.posX;
		double hy = (this.segmentsInitialized ? this.segY[0] : (this.posY + 0.34D)) + 0.18D;
		double hz = this.segmentsInitialized ? this.segZ[0] : this.posZ;
		double tx = target.posX;
		double ty = target.posY + target.height * 0.55D;
		double tz = target.posZ;
		if(!hasClearAttackRay(hx, hy, hz, tx, ty, tz)) {
			return;
		}

		double sx = hx + this.curHeadingX * 0.55D;
		double sy = hy;
		double sz = hz + this.curHeadingZ * 0.55D;
		if(!hasClearAttackRay(hx, hy, hz, sx, sy, sz)) {
			// 头节贴着薄墙/玻璃/门扇时退回头节中心发射，避免酸弹出生在墙体另一侧
			sx = hx;
			sy = hy;
			sz = hz;
		}

		this.spitCooldown = 28 + this.rand.nextInt(12);
		this.biteAnimTicks = 10;
		setStateFlag(FLAG_BITING, true);

		EntityCentipedeAcidSpit spit = new EntityCentipedeAcidSpit(this.worldObj, this, 7.5F);
		spit.setPosition(sx, sy, sz);
		spit.launchToward(tx, ty, tz, 1.42F, 1.1F);
		this.worldObj.spawnEntityInWorld(spit);
		this.worldObj.playSoundAtEntity(this, "mob.slime.attack", 0.85F, 1.25F + this.rand.nextFloat() * 0.20F);
		this.worldObj.playSoundAtEntity(this, "random.fizz", 0.45F, 1.35F);
	}

	/** 判定当前是否浸泡在酸腐核海水或普通水域中（用于表层游弋突袭）。 */
	private boolean isInAcidSeawaterNow() {
		if(this.worldObj == null) return false;
		if(this.isInWater()) return true;
		int bx = MathHelper.floor_double(this.posX);
		int by = MathHelper.floor_double(this.posY + 0.15D);
		int bz = MathHelper.floor_double(this.posZ);
		if(by >= 0 && by <= 255 && this.worldObj.blockExists(bx, by, bz)) {
			Block b = this.worldObj.getBlock(bx, by, bz);
			if(b == ModBlocks.acid_nuclear_seawater || b.getMaterial().isLiquid()) return true;
		}
		int byLow = MathHelper.floor_double(this.posY - 0.65D);
		if(byLow >= 0 && byLow <= 255 && this.worldObj.blockExists(bx, byLow, bz)) {
			Block bLow = this.worldObj.getBlock(bx, byLow, bz);
			if(bLow == ModBlocks.acid_nuclear_seawater || bLow.getMaterial().isLiquid()) return true;
		}
		return false;
	}

	/**
	 * 体长感知方向评分器：
	 * 按自身体长（4~9 格）向候选角前瞻探测净空长度、左右留宽、是否会把自己堵进死角，选出最顺畅的行进方向。
	 */
	private void chooseBestClearanceDirection(int segCount, boolean hasGoal,
			double goalX, double goalY, double goalZ, boolean escapeMode, boolean checkUpperWall) {
		double baseAngle = Math.atan2(this.curHeadingZ, this.curHeadingX);
		double targetAngle = baseAngle;
		if(hasGoal) {
			targetAngle = Math.atan2(goalZ - this.posZ, goalX - this.posX);
		}

		// 前瞻探测距离与体长挂钩：长蜈蚣需要更长的开阔走廊才不会堵住自己
		int probeSteps = Math.min(Math.max(4, segCount), 7);
		// 随机打乱左右检测偏好，避免平局时总是往同一侧转弯形成同向绕圈
		double sgn = this.rand.nextBoolean() ? 1.0D : -1.0D;
		double[] offsets = escapeMode
				? new double[] { -1.57D * sgn, 1.57D * sgn, -2.35D * sgn, 2.35D * sgn, -0.78D * sgn, 0.78D * sgn, 3.14D }
				: new double[] { 0.0D, 0.55D * sgn, -0.55D * sgn, 1.15D * sgn, -1.15D * sgn, 1.85D * sgn, -1.85D * sgn, 2.55D * sgn };

		double bestAng = baseAngle;
		double bestScore = -1e9D;

		for(int i = 0; i < offsets.length; i++) {
			double candAng = (hasGoal && !escapeMode ? targetAngle : baseAngle) + offsets[i];
			double dx = Math.cos(candAng);
			double dz = Math.sin(candAng);

			double clearance = probeCorridorClearance(dx, dz, probeSteps);
			boolean climbableGoalWall = hasGoal && !escapeMode
					&& goalY > this.posY + 0.6D
					&& hasSolidWallAhead(dx, dz, checkUpperWall)
					&& hasVerticalClimbClearance(dx, dz);

			double score = clearance * 3.0D;
			// 仅在不是目标攀爬外墙时，才对低净空死胡同施加惩罚（防止攀墙前被重罚拐离基地外墙）
			if(!climbableGoalWall && clearance < probeSteps * 0.50D) {
				score -= (probeSteps - clearance) * 4.2D;
			}

			// 自由巡游撞墙重选时，降低中等转向惩罚，鼓励直接切入最开阔的跨房直线，而非贴墙小角度滑圈
			double turnPenalty = Math.abs(wrapRadians(candAng - baseAngle));
			score -= turnPenalty * (escapeMode ? 0.5D : (hasGoal ? 2.0D : 1.1D));

			if(hasGoal && !escapeMode) {
				double alignErr = Math.abs(wrapRadians(candAng - targetAngle));
				score -= alignErr * 4.5D;
				// 如果需要上爬且该方向正好对着可攀爬且无顶棚堵死的外墙/柱子，给予强加分直攀上平台
				if(climbableGoalWall) {
					score += 18.0D;
				}
			} else if(!escapeMode) {
				// 正常海床模式：避免爬向海平面以上的陆地/高崖
				if(EuropaLostMode.isEuropaWorld(this.worldObj) && this.posY >= EuropaLostMode.SEA_LEVEL - 5.0D) {
					int tx = MathHelper.floor_double(this.posX + dx * 3.0D);
					int tz = MathHelper.floor_double(this.posZ + dz * 3.0D);
					if(this.worldObj.getBlock(tx, MathHelper.floor_double(this.posY) - 1, tz) == ModBlocks.acid_nuclear_seawater) {
						score += 4.0D;
					}
				}
				score += (this.rand.nextDouble() - 0.5D) * 2.2D;
			}

			if(score > bestScore) {
				bestScore = score;
				bestAng = candAng;
			}
		}

		this.desiredDirX = Math.cos(bestAng);
		this.desiredDirZ = Math.sin(bestAng);
	}

	/** 检查前方 distBlocks 格内是否即将撞上 2 格高实心墙体（用于判断是否需要打断当前直线巡游）。 */
	private boolean hasObstacleWithin(double dx, double dz, int distBlocks) {
		int baseY = MathHelper.floor_double(this.posY + 0.25D);
		for(int s = 1; s <= distBlocks; s++) {
			int bx = MathHelper.floor_double(this.posX + dx * s);
			int bz = MathHelper.floor_double(this.posZ + dz * s);
			if(!this.worldObj.blockExists(bx, baseY, bz)) return true;
			Block b0 = this.worldObj.getBlock(bx, baseY, bz);
			Block b1 = this.worldObj.getBlock(bx, baseY + 1, bz);
			if(b0 != null && b0.getMaterial().isSolid() && b1 != null && b1.getMaterial().isSolid()) {
				return true;
			}
		}
		return false;
	}

	/** 沿指定水平方向前瞻 probeSteps 格，估算可顺畅通过的走廊长度（兼顾两侧宽度，防止长蜈蚣钻入死胡同）。 */
	private double probeCorridorClearance(double dx, double dz, int probeSteps) {
		double perpX = -dz;
		double perpZ = dx;
		double score = 0.0D;
		int baseY = MathHelper.floor_double(this.posY + 0.25D);

		for(int step = 1; step <= probeSteps; step++) {
			int bx = MathHelper.floor_double(this.posX + dx * step);
			int bz = MathHelper.floor_double(this.posZ + dz * step);
			if(!this.worldObj.blockExists(bx, baseY, bz)) break;

			Block at = this.worldObj.getBlock(bx, baseY, bz);
			Block above = this.worldObj.getBlock(bx, baseY + 1, bz);
			boolean blocked0 = at != null && at.getMaterial().isSolid();
			boolean blocked1 = above != null && above.getMaterial().isSolid();

			if(blocked0 && blocked1) {
				// 实心墙体堵住前路，提前终止计数
				break;
			}
			// 1 格低台阶可轻易迈上（stepHeight=1.05）
			score += blocked0 ? 0.65D : 1.0D;

			// 自由巡游时检测前方深崖落差（>= 4 格无实心落脚点），避免长蜈蚣盲目冲下悬崖摔成一团
			if(step <= 3 && !blocked0) {
				boolean hasFloor = false;
				for(int drop = 1; drop <= 3; drop++) {
					Block below = this.worldObj.getBlock(bx, baseY - drop, bz);
					if(below != null && (below.getMaterial().isSolid() || below == ModBlocks.acid_nuclear_seawater)) {
						hasFloor = true;
						break;
					}
				}
				if(!hasFloor) {
					score -= 2.2D;
				}
			}

			// 侧面净空加分（越宽敞越不容易把 4~9 格长躯体卡成一团）
			if(step <= 3) {
				int lx = MathHelper.floor_double(this.posX + dx * step + perpX);
				int lz = MathHelper.floor_double(this.posZ + dz * step + perpZ);
				int rx = MathHelper.floor_double(this.posX + dx * step - perpX);
				int rz = MathHelper.floor_double(this.posZ + dz * step - perpZ);
				if(!this.worldObj.getBlock(lx, baseY, lz).getMaterial().isSolid()) score += 0.20D;
				if(!this.worldObj.getBlock(rx, baseY, rz).getMaterial().isSolid()) score += 0.20D;
			}
		}
		return score;
	}

	private boolean hasSolidWallAhead(double dx, double dz, boolean checkUpperEdge) {
		// 使用脚底高度 (+0.05) 并双距探测 (0.62 & 0.90)，确保细柱金属栏杆 (fence_metal) 攀爬至脚底完全越顶才松攀
		int byFeet = MathHelper.floor_double(this.posY + 0.05D);
		int bxNear = MathHelper.floor_double(this.posX + dx * 0.62D);
		int bzNear = MathHelper.floor_double(this.posZ + dz * 0.62D);
		if(isClimbableObstacle(bxNear, byFeet, bzNear)) return true;

		int bxFar = MathHelper.floor_double(this.posX + dx * 0.90D);
		int bzFar = MathHelper.floor_double(this.posZ + dz * 0.90D);
		if(isClimbableObstacle(bxFar, byFeet, bzFar)) return true;

		if(checkUpperEdge || this.isClimbingWall()) {
			if(isClimbableObstacle(bxNear, byFeet + 1, bzNear) || isClimbableObstacle(bxFar, byFeet + 1, bzFar)) {
				return true;
			}
		}
		// 兼容 1.5 格高金属护栏/栅栏：脚底虽升至上方空气格，下层栏杆碰撞顶面仍高于 posY 时继续爬至完全越顶
		if(hasTallBarrierOverhangingFeet(bxNear, byFeet - 1, bzNear)
				|| hasTallBarrierOverhangingFeet(bxFar, byFeet - 1, bzFar)) {
			return true;
		}
		return false;
	}

	private boolean hasTallBarrierOverhangingFeet(int x, int y, int z) {
		if(!isClimbableObstacle(x, y, z)) return false;
		Block b = this.worldObj.getBlock(x, y, z);
		AxisAlignedBB probe = AxisAlignedBB.getBoundingBox(x, y, z, x + 1.0D, y + 2.0D, z + 1.0D);
		this.tmpSegBoxes.clear();
		b.addCollisionBoxesToList(this.worldObj, x, y, z, probe, this.tmpSegBoxes, this);
		for(int k = 0; k < this.tmpSegBoxes.size(); k++) {
			if(this.tmpSegBoxes.get(k).maxY > this.posY + 0.05D) {
				return true;
			}
		}
		return false;
	}

	private boolean isClimbableObstacle(int x, int y, int z) {
		if(y < 0 || y > 255 || !this.worldObj.blockExists(x, y, z)) return false;
		Block b = this.worldObj.getBlock(x, y, z);
		return b != null && b.getMaterial().blocksMovement() && !b.getMaterial().isLiquid();
	}

	/** 确认当前位置正上方至少有 2 格非实心空间，防止蜈蚣在室内一头爬进天花板卡住。 */
	private boolean hasVerticalClimbClearance(double dx, double dz) {
		int cx = MathHelper.floor_double(this.posX);
		int cy = MathHelper.floor_double(this.posY);
		int cz = MathHelper.floor_double(this.posZ);
		if(this.worldObj.getBlock(cx, cy + 1, cz).getMaterial().isSolid()) return false;
		if(this.worldObj.getBlock(cx, cy + 2, cz).getMaterial().isSolid()) return false;
		return true;
	}

	@Override
	public void moveEntityWithHeading(float strafe, float forward) {
		if(isClimbingWall()) {
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.82D;
			this.motionZ *= 0.82D;
		} else if(this.surfaceSwimming) {
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.84D;
			this.motionY *= 0.80D;
			this.motionZ *= 0.84D;
		} else {
			this.motionY -= (this.isInWater() ? 0.06D : 0.085D);
			if(this.motionY < -0.38D) this.motionY = -0.38D;
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.80D;
			this.motionZ *= 0.80D;
		}
	}

	/**
	 * 变种等比跟随链式体节求解器（严格距离不变量 + 零延迟脊柱对齐）：
	 * <ul>
	 *   <li>间距与脚底高度按 {@link #getVariantModelScale()} 精确缩放，杜绝 0.82× 疾行幼蜈断节缝隙与 1.22× 首领穿叠；</li>
	 *   <li>头部朝向依据真实三维位移平滑更新，不再因贴栏杆/短墙误把第 1 节硬压进地面导致侧向弹飞；</li>
	 *   <li>每节末尾严格收束至精确间距，保证任意帧下相邻体节始终紧咬不断节、不拧麻花、不卷成团。</li>
	 * </ul>
	 */
	private void updateSegmentChain(int n, double headMoved) {
		final float scale = getVariantModelScale();
		final double headSpacing = 0.72D * scale;
		final double bodySpacing = 0.76D * scale;
		final double segHalfH = 0.34D * scale;

		double headX = this.posX;
		double headY = this.posY + segHalfH;
		double headZ = this.posZ;

		float yawRad = (this.rotationYaw + 90.0F) * (float) (Math.PI / 180.0D);
		double hfx = Math.cos(yawRad);
		double hfz = Math.sin(yawRad);

		// 首次初始化，或客户端收到大幅瞬移时整链重置，杜绝首帧拉伸/错位
		if(!this.segmentsInitialized || headMoved > 4.0D) {
			this.segmentsInitialized = true;
			this.initializedSegCount = n;
			this.segX[0] = headX;
			this.segY[0] = headY;
			this.segZ[0] = headZ;
			this.fwdX[0] = hfx;
			this.fwdY[0] = 0.0D;
			this.fwdZ[0] = hfz;
			float initYaw = yawFromDir(hfx, hfz);
			this.segYaw[0] = initYaw;
			this.prevSegYaw[0] = initYaw;
			this.segPitch[0] = 0.0F;
			this.prevSegPitch[0] = 0.0F;
			this.prevSegX[0] = headX;
			this.prevSegY[0] = headY;
			this.prevSegZ[0] = headZ;

			for(int i = 1; i < MAX_SEGMENTS; i++) {
				double sp = (i == 1) ? headSpacing : bodySpacing;
				this.segX[i] = this.segX[i - 1] - hfx * sp;
				this.segY[i] = this.segY[i - 1];
				this.segZ[i] = this.segZ[i - 1] - hfz * sp;
				this.segVelY[i] = 0.0D;
				if(this.worldObj != null) {
					snapSegmentToNearbyFloor(i, segHalfH);
					enforceExactSegmentSpacing(i, sp);
				}
				this.prevSegX[i] = this.segX[i];
				this.prevSegY[i] = this.segY[i];
				this.prevSegZ[i] = this.segZ[i];
				this.fwdX[i] = hfx;
				this.fwdY[i] = 0.0D;
				this.fwdZ[i] = hfz;
				this.segYaw[i] = initYaw;
				this.prevSegYaw[i] = initYaw;
				this.segPitch[i] = 0.0F;
				this.prevSegPitch[i] = 0.0F;
			}
			return;
		}

		// 若客户端后置同步增加了体节数（例如 4 -> 9），平滑接续新增尾节
		if(n > this.initializedSegCount) {
			int start = Math.max(1, this.initializedSegCount);
			for(int i = start; i < n; i++) {
				double sp = (i == 1) ? headSpacing : bodySpacing;
				this.segX[i] = this.segX[i - 1] - this.fwdX[i - 1] * sp;
				this.segY[i] = this.segY[i - 1] - this.fwdY[i - 1] * sp;
				this.segZ[i] = this.segZ[i - 1] - this.fwdZ[i - 1] * sp;
				this.segVelY[i] = 0.0D;
				this.prevSegX[i] = this.segX[i];
				this.prevSegY[i] = this.segY[i];
				this.prevSegZ[i] = this.segZ[i];
				this.fwdX[i] = this.fwdX[i - 1];
				this.fwdY[i] = this.fwdY[i - 1];
				this.fwdZ[i] = this.fwdZ[i - 1];
				this.segYaw[i] = this.segYaw[i - 1];
				this.prevSegYaw[i] = this.segYaw[i - 1];
				this.segPitch[i] = this.segPitch[i - 1];
				this.prevSegPitch[i] = this.segPitch[i - 1];
			}
			this.initializedSegCount = n;
		}

		for(int i = 0; i < n; i++) {
			this.prevSegX[i] = this.segX[i];
			this.prevSegY[i] = this.segY[i];
			this.prevSegZ[i] = this.segZ[i];
			this.prevSegYaw[i] = this.segYaw[i];
			this.prevSegPitch[i] = this.segPitch[i];
		}

		// 1. 头部（第 0 节）：仅在实际垂直上爬时才抬头，静止或平爬时沿真实运动/脊柱方向平稳过渡
		this.segX[0] = headX;
		this.segY[0] = headY;
		this.segZ[0] = headZ;
		this.segGrounded[0] = this.onGround;
		this.segOnWall[0] = isClimbingWall();

		double headDy = this.posY - this.prevPosY;
		double targetFx = hfx;
		double targetFy = 0.0D;
		double targetFz = hfz;
		if(isClimbingWall() && headDy > 0.035D) {
			double climbSlope = MathHelper.clamp_double(headDy / 0.22D, 0.35D, 0.92D);
			double horizScale = Math.sqrt(Math.max(0.08D, 1.0D - climbSlope * climbSlope));
			targetFx = hfx * horizScale;
			targetFy = climbSlope;
			targetFz = hfz * horizScale;
		} else if(n > 1) {
			double spineDy = (headY - this.segY[1]) / Math.max(0.2D, headSpacing);
			double pitchComp = MathHelper.clamp_double(spineDy, -0.45D, 0.45D);
			double horizScale = Math.sqrt(Math.max(0.15D, 1.0D - pitchComp * pitchComp));
			targetFx = hfx * horizScale;
			targetFy = pitchComp;
			targetFz = hfz * horizScale;
		}

		this.fwdX[0] += (targetFx - this.fwdX[0]) * 0.42D;
		this.fwdY[0] += (targetFy - this.fwdY[0]) * 0.42D;
		this.fwdZ[0] += (targetFz - this.fwdZ[0]) * 0.42D;
		double f0Len = Math.sqrt(this.fwdX[0] * this.fwdX[0] + this.fwdY[0] * this.fwdY[0] + this.fwdZ[0] * this.fwdZ[0]);
		if(f0Len > 0.0001D) {
			this.fwdX[0] /= f0Len;
			this.fwdY[0] /= f0Len;
			this.fwdZ[0] /= f0Len;
		}
		this.segYaw[0] = smoothWrapAngle(this.prevSegYaw[0], yawFromDir(this.fwdX[0], this.fwdZ[0]), 0.65F);
		float desiredHeadPitch = pitchFromDir(this.fwdX[0], this.fwdY[0], this.fwdZ[0]);
		this.segPitch[0] = this.prevSegPitch[0] + (desiredHeadPitch - this.prevSegPitch[0]) * 0.50F;

		// 2. 顺序跟随解算（每节先贴地/浮水，再施加防折返锥与精确间距不变量，彻底根除断节/侧飞/拧团）
		for(int i = 1; i < n; i++) {
			double sp = (i == 1) ? headSpacing : bodySpacing;
			this.segGrounded[i] = false;
			this.segOnWall[i] = false;
			this.segWallInX[i] = 0.0D;
			this.segWallInZ[i] = 0.0D;

			// 2a. 轻柔贴地 / 酸海浮游 / 悬空垂落（仅作用于 Y 轴，绝不暴力横向弹飞）
			if(this.worldObj != null) {
				double floorY = findSegmentFloorBelow(this.segX[i], this.segY[i], this.segZ[i], segHalfH);
				boolean nearWall = probeSegmentAdjacentWall(i);

				if(!Double.isNaN(floorY)) {
					double targetY = floorY + segHalfH;
					if(this.segY[i] <= targetY + 0.18D) {
						this.segGrounded[i] = true;
						this.segVelY[i] = 0.0D;
						this.segY[i] += (targetY - this.segY[i]) * 0.55D;
					} else {
						this.segVelY[i] = Math.max(-0.32D, this.segVelY[i] - 0.065D);
						this.segY[i] = Math.max(targetY, this.segY[i] + this.segVelY[i]);
						if(this.segY[i] <= targetY + 0.02D) {
							this.segGrounded[i] = true;
							this.segVelY[i] = 0.0D;
						}
					}
				} else if(nearWall && (isClimbingWall() || this.segY[i - 1] > this.segY[i] + 0.12D)) {
					this.segOnWall[i] = true;
					this.segVelY[i] *= 0.35D;
				} else {
					int sbx = MathHelper.floor_double(this.segX[i]);
					int sby = MathHelper.floor_double(this.segY[i] - 0.55D);
					int sbz = MathHelper.floor_double(this.segZ[i]);
					boolean segInSea = isPollutionEnraged()
							&& sby >= 0 && sby <= 255 && this.worldObj.blockExists(sbx, sby, sbz)
							&& this.worldObj.getBlock(sbx, sby, sbz) == ModBlocks.acid_nuclear_seawater;
					if(segInSea && this.segY[0] >= EuropaLostMode.SEA_LEVEL - 0.5D) {
						double floatTargetY = Math.min(this.segY[i - 1], EuropaLostMode.SEA_LEVEL + 0.55D + segHalfH);
						this.segVelY[i] = 0.0D;
						this.segY[i] += (floatTargetY - this.segY[i]) * 0.28D;
					} else {
						double grav = this.isInWater() ? 0.040D : 0.060D;
						this.segVelY[i] = Math.max(-0.30D, this.segVelY[i] - grav);
						this.segY[i] += this.segVelY[i];
					}
				}
			}

			// 2b. 柔和弯折锥 + 严格间距约束
			enforceSegmentConeAndSpacing(i, sp);

			// 2c. 温和实心完整方块表面抬升（忽略细栏杆，避免把体节弹出链外），随后再次锁死精确间距
			if(this.worldObj != null) {
				int bx = MathHelper.floor_double(this.segX[i]);
				int by = MathHelper.floor_double(this.segY[i]);
				int bz = MathHelper.floor_double(this.segZ[i]);
				if(isSolidWallBlock(bx, by, bz)) {
					if(!isSolidWallBlock(bx, by + 1, bz)) {
						this.segY[i] = (by + 1.0D) + segHalfH;
						this.segGrounded[i] = true;
						this.segVelY[i] = 0.0D;
					} else {
						// 侧面略微推出完整墙体
						double px = this.segX[i - 1] - (bx + 0.5D);
						double pz = this.segZ[i - 1] - (bz + 0.5D);
						double pLen = Math.sqrt(px * px + pz * pz);
						if(pLen > 0.01D) {
							this.segX[i] += (px / pLen) * 0.22D;
							this.segZ[i] += (pz / pLen) * 0.22D;
						}
					}
					// 黄金不变量：体节位置最终永远严格等于前节后方精确 sp 距离，零裂缝零压缩！
					enforceExactSegmentSpacing(i, sp);
				}
			}

			// 2d. 脊柱前向单位向量与紧跟无延迟朝向（每节轴线严格指向前一节中心）
			double fx = this.segX[i - 1] - this.segX[i];
			double fy = this.segY[i - 1] - this.segY[i];
			double fz = this.segZ[i - 1] - this.segZ[i];
			double fLen = Math.sqrt(fx * fx + fy * fy + fz * fz);
			if(fLen > 0.0001D) {
				this.fwdX[i] = fx / fLen;
				this.fwdY[i] = fy / fLen;
				this.fwdZ[i] = fz / fLen;
			} else {
				this.fwdX[i] = this.fwdX[i - 1];
				this.fwdY[i] = this.fwdY[i - 1];
				this.fwdZ[i] = this.fwdZ[i - 1];
			}

			double horiz = Math.sqrt(this.fwdX[i] * this.fwdX[i] + this.fwdZ[i] * this.fwdZ[i]);
			float targetYaw;
			if(horiz > 0.22D) {
				targetYaw = yawFromDir(this.fwdX[i], this.fwdZ[i]);
			} else if(this.segOnWall[i] && (this.segWallInX[i] != 0.0D || this.segWallInZ[i] != 0.0D)) {
				double sign = (this.fwdY[i] >= 0.0D) ? 1.0D : -1.0D;
				targetYaw = yawFromDir(this.segWallInX[i] * sign, this.segWallInZ[i] * sign);
			} else {
				targetYaw = this.segYaw[i - 1];
			}

			this.segYaw[i] = smoothWrapAngle(this.prevSegYaw[i], targetYaw, 0.85F);
			float targetPitch = pitchFromDir(this.fwdX[i], this.fwdY[i], this.fwdZ[i]);
			this.segPitch[i] = this.prevSegPitch[i] + (targetPitch - this.prevSegPitch[i]) * 0.85F;
		}

		// 非垂直攀爬时钳制头部相对第 1 节的最大偏航角，防止原地调头拧断颈部
		if(n > 1 && Math.abs(this.fwdY[0]) < 0.55D) {
			float neckDiff = MathHelper.wrapAngleTo180_float(this.segYaw[0] - this.segYaw[1]);
			if(neckDiff > 45.0F) {
				this.segYaw[0] = this.segYaw[1] + 45.0F;
			} else if(neckDiff < -45.0F) {
				this.segYaw[0] = this.segYaw[1] - 45.0F;
			}
		}
	}

	/** 黄金不变量：强制第 i 节与第 i-1 节精确保持距离 spacing。 */
	private void enforceExactSegmentSpacing(int i, double spacing) {
		double vx = this.segX[i] - this.segX[i - 1];
		double vy = this.segY[i] - this.segY[i - 1];
		double vz = this.segZ[i] - this.segZ[i - 1];
		double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if(len < 0.0001D) {
			this.segX[i] = this.segX[i - 1] - this.fwdX[i - 1] * spacing;
			this.segY[i] = this.segY[i - 1] - this.fwdY[i - 1] * spacing;
			this.segZ[i] = this.segZ[i - 1] - this.fwdZ[i - 1] * spacing;
		} else {
			double scale = spacing / len;
			this.segX[i] = this.segX[i - 1] + vx * scale;
			this.segY[i] = this.segY[i - 1] + vy * scale;
			this.segZ[i] = this.segZ[i - 1] + vz * scale;
		}
	}

	/** 施加平滑弯折锥限制（平地最大 ~60°、跨墙/爬坡最大 ~75°）并严格锁定精确间距 spacing。 */
	private void enforceSegmentConeAndSpacing(int i, double spacing) {
		double px = this.segX[i - 1];
		double py = this.segY[i - 1];
		double pz = this.segZ[i - 1];

		double vx = this.segX[i] - px;
		double vy = this.segY[i] - py;
		double vz = this.segZ[i] - pz;
		double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
		double bx, by, bz;
		if(len < 0.0001D) {
			bx = -this.fwdX[i - 1];
			by = -this.fwdY[i - 1];
			bz = -this.fwdZ[i - 1];
		} else {
			bx = vx / len;
			by = vy / len;
			bz = vz / len;
		}

		double pbx = -this.fwdX[i - 1];
		double pby = -this.fwdY[i - 1];
		double pbz = -this.fwdZ[i - 1];
		double dot = bx * pbx + by * pby + bz * pbz;
		boolean verticalAction = !this.segGrounded[i] || !this.segGrounded[i - 1]
				|| this.segOnWall[i] || isClimbingWall() || Math.abs(by - pby) > 0.15D;
		double minDot = verticalAction ? 0.25D : 0.50D;
		if(dot < minDot) {
			double push = (minDot + 0.04D) - dot;
			bx += pbx * push;
			by += pby * push;
			bz += pbz * push;
			double bLen = Math.sqrt(bx * bx + by * by + bz * bz);
			if(bLen > 0.0001D) {
				bx /= bLen;
				by /= bLen;
				bz /= bLen;
			}
		}

		this.segX[i] = px + bx * spacing;
		this.segY[i] = py + by * spacing;
		this.segZ[i] = pz + bz * spacing;
	}

	/** 强制第 i 节与第 i-1 节保持精确间距 SEGMENT_SPACING。 */
	private void enforceSegmentSpacing(int i) {
		double vx = this.segX[i] - this.segX[i - 1];
		double vy = this.segY[i] - this.segY[i - 1];
		double vz = this.segZ[i] - this.segZ[i - 1];
		double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if(len < 0.0001D) {
			this.segX[i] = this.segX[i - 1] - this.fwdX[i - 1] * SEGMENT_SPACING;
			this.segY[i] = this.segY[i - 1] - this.fwdY[i - 1] * SEGMENT_SPACING;
			this.segZ[i] = this.segZ[i - 1] - this.fwdZ[i - 1] * SEGMENT_SPACING;
		} else {
			double scale = SEGMENT_SPACING / len;
			this.segX[i] = this.segX[i - 1] + vx * scale;
			this.segY[i] = this.segY[i - 1] + vy * scale;
			this.segZ[i] = this.segZ[i - 1] + vz * scale;
		}
	}

	/** 强制间距并施加柔顺弯折锥限制（平地拐弯舒展，陡坡/爬墙/垂落允许灵活弯折至 ~95°）。 */
	private void enforceSegmentSpacingAndCone(int i, boolean applyCone) {
		double px = this.segX[i - 1];
		double py = this.segY[i - 1];
		double pz = this.segZ[i - 1];

		double vx = this.segX[i] - px;
		double vy = this.segY[i] - py;
		double vz = this.segZ[i] - pz;
		double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
		double bx, by, bz;
		if(len < 0.0001D) {
			bx = -this.fwdX[i - 1];
			by = -this.fwdY[i - 1];
			bz = -this.fwdZ[i - 1];
		} else {
			bx = vx / len;
			by = vy / len;
			bz = vz / len;
		}

		if(applyCone) {
			double pbx = -this.fwdX[i - 1];
			double pby = -this.fwdY[i - 1];
			double pbz = -this.fwdZ[i - 1];
			double dot = bx * pbx + by * pby + bz * pbz;
			boolean verticalAction = !this.segGrounded[i] || !this.segGrounded[i - 1]
					|| this.segOnWall[i] || isClimbingWall() || Math.abs(by - pby) > 0.12D;
			double minDot = verticalAction ? -0.05D : (i == 1 ? 0.72D : 0.55D);
			if(dot < minDot) {
				double perpX = bx - dot * pbx;
				double perpY = by - dot * pby;
				double perpZ = bz - dot * pbz;
				double perpLen = Math.sqrt(perpX * perpX + perpY * perpY + perpZ * perpZ);
				double sinMax = Math.sqrt(Math.max(0.0D, 1.0D - minDot * minDot));
				if(perpLen > 0.0001D) {
					double inv = sinMax / perpLen;
					bx = pbx * minDot + perpX * inv;
					by = pby * minDot + perpY * inv;
					bz = pbz * minDot + perpZ * inv;
				} else {
					bx = pbx;
					by = pby;
					bz = pbz;
				}
			}
		}

		this.segX[i] = px + bx * SEGMENT_SPACING;
		this.segY[i] = py + by * SEGMENT_SPACING;
		this.segZ[i] = pz + bz * SEGMENT_SPACING;
	}

	/** 探测本节正下方 0.65 格内最高实心支撑面 Y（未命中返回 NaN）。 */
	private double findSegmentFloorBelow(double x, double y, double z, double segHalfH) {
		int bx = MathHelper.floor_double(x);
		int bz = MathHelper.floor_double(z);
		int topY = MathHelper.floor_double(y - segHalfH + 0.12D);
		int botY = MathHelper.floor_double(y - segHalfH - 0.55D);
		double bestTop = Double.NaN;

		for(int by = topY; by >= botY; by--) {
			if(by < 0 || by > 255 || !this.worldObj.blockExists(bx, by, bz)) continue;
			Block b = this.worldObj.getBlock(bx, by, bz);
			if(b == null || !b.getMaterial().blocksMovement() || b.getMaterial().isLiquid()) continue;
			AxisAlignedBB probe = AxisAlignedBB.getBoundingBox(x - 0.28D, by, z - 0.28D, x + 0.28D, by + 1.0D, z + 0.28D);
			this.tmpSegBoxes.clear();
			b.addCollisionBoxesToList(this.worldObj, bx, by, bz, probe, this.tmpSegBoxes, this);
			for(int k = 0; k < this.tmpSegBoxes.size(); k++) {
				AxisAlignedBB bb = this.tmpSegBoxes.get(k);
				if(bb.maxY <= y + 0.15D && (Double.isNaN(bestTop) || bb.maxY > bestTop)) {
					bestTop = bb.maxY;
				}
			}
			if(!Double.isNaN(bestTop)) return bestTop;
		}
		return bestTop;
	}

	/** 探测本节四邻（±X/±Z 距中心 0.52 格处）是否存在实心岩壁，并记录墙面内法线。 */
	private boolean probeSegmentAdjacentWall(int idx) {
		double x = this.segX[idx];
		double y = this.segY[idx];
		double z = this.segZ[idx];
		int by = MathHelper.floor_double(y);
		if(by < 0 || by > 255) return false;

		int wx = 0, wz = 0;
		if(isSolidWallBlock(MathHelper.floor_double(x + 0.52D), by, MathHelper.floor_double(z))) wx += 1;
		if(isSolidWallBlock(MathHelper.floor_double(x - 0.52D), by, MathHelper.floor_double(z))) wx -= 1;
		if(isSolidWallBlock(MathHelper.floor_double(x), by, MathHelper.floor_double(z + 0.52D))) wz += 1;
		if(isSolidWallBlock(MathHelper.floor_double(x), by, MathHelper.floor_double(z - 0.52D))) wz -= 1;

		if(wx != 0 || wz != 0) {
			double len = Math.sqrt(wx * wx + wz * wz);
			this.segWallInX[idx] = wx / len;
			this.segWallInZ[idx] = wz / len;
			return true;
		}
		return false;
	}

	/** 初始化时将单个体节贴到附近 1.5 格内的真实地表。 */
	private void snapSegmentToNearbyFloor(int idx, double segHalfH) {
		int bx = MathHelper.floor_double(this.segX[idx]);
		int bz = MathHelper.floor_double(this.segZ[idx]);
		int startY = MathHelper.floor_double(this.segY[idx] + 1.0D);
		int endY = MathHelper.floor_double(this.segY[idx] - 1.5D);
		for(int by = startY; by >= endY; by--) {
			if(isSolidWallBlock(bx, by, bz) && !isSolidWallBlock(bx, by + 1, bz)) {
				this.segY[idx] = (by + 1) + segHalfH;
				return;
			}
		}
	}

	/**
	 * 对单个体节执行精确的实心方块 AABB 推离（零分配复用来复查 8 邻域方块）：
	 * 彻底解决长蜈蚣爬越阶梯玄武岩或转角时体节直接扎进石块里消失的穿模问题！
	 */
	private void resolveSegmentBlockCollision(int idx, double hw, double hh) {
		double x = this.segX[idx];
		double y = this.segY[idx];
		double z = this.segZ[idx];

		int minX = MathHelper.floor_double(x - hw);
		int maxX = MathHelper.floor_double(x + hw);
		int minY = MathHelper.floor_double(y - hh);
		int maxY = MathHelper.floor_double(y + hh);
		int minZ = MathHelper.floor_double(z - hw);
		int maxZ = MathHelper.floor_double(z + hw);

		AxisAlignedBB segBox = AxisAlignedBB.getBoundingBox(x - hw, y - hh, z - hw, x + hw, y + hh, z + hw);
		this.tmpSegBoxes.clear();
		for(int bx = minX; bx <= maxX; bx++) {
			for(int by = minY; by <= maxY; by++) {
				if(by < 0 || by > 255) continue;
				for(int bz = minZ; bz <= maxZ; bz++) {
					if(!this.worldObj.blockExists(bx, by, bz)) continue;
					Block b = this.worldObj.getBlock(bx, by, bz);
					if(b == null || !b.getMaterial().blocksMovement() || b.getMaterial().isLiquid()) continue;
					b.addCollisionBoxesToList(this.worldObj, bx, by, bz, segBox, this.tmpSegBoxes, this);
				}
			}
		}

		if(this.tmpSegBoxes.isEmpty()) return;

		final double eps = 0.002D;
		for(int k = 0; k < this.tmpSegBoxes.size(); k++) {
			AxisAlignedBB box = this.tmpSegBoxes.get(k);
			double oxPos = box.maxX - (x - hw);
			double oxNeg = (x + hw) - box.minX;
			double oyPos = box.maxY - (y - hh);
			double oyNeg = (y + hh) - box.minY;
			double ozPos = box.maxZ - (z - hw);
			double ozNeg = (z + hw) - box.minZ;
			if(oxPos <= 0.0D || oxNeg <= 0.0D || oyPos <= 0.0D || oyNeg <= 0.0D || ozPos <= 0.0D || ozNeg <= 0.0D) {
				continue;
			}

			// 若本节刚好压在阶梯顶面（沉入深度 <= 0.54 格）且正上方透空，优先向上推上台阶面，不侧滑掉落
			boolean canStepUp = (oyPos <= 0.54D)
					&& !isSolidWallBlock(MathHelper.floor_double(x), MathHelper.floor_double(box.maxY + hh), MathHelper.floor_double(z));
			if(canStepUp) {
				y += oyPos + eps;
				this.segGrounded[idx] = true;
				if(this.segVelY[idx] < 0.0D) this.segVelY[idx] = 0.0D;
				continue;
			}

			// 否则沿最小穿透轴推出实心方块
			double minPen = oxPos;
			int axis = 0; // 0:+X, 1:-X, 2:+Y, 3:-Y, 4:+Z, 5:-Z
			if(oxNeg < minPen) { minPen = oxNeg; axis = 1; }
			if(oyPos < minPen) { minPen = oyPos; axis = 2; }
			if(oyNeg < minPen) { minPen = oyNeg; axis = 3; }
			if(ozPos < minPen) { minPen = ozPos; axis = 4; }
			if(ozNeg < minPen) { minPen = ozNeg; axis = 5; }

			switch(axis) {
			case 0:
				x += oxPos + eps;
				this.segOnWall[idx] = true;
				this.segWallInX[idx] = -1.0D;
				this.segWallInZ[idx] = 0.0D;
				break;
			case 1:
				x -= oxNeg + eps;
				this.segOnWall[idx] = true;
				this.segWallInX[idx] = 1.0D;
				this.segWallInZ[idx] = 0.0D;
				break;
			case 2:
				y += oyPos + eps;
				this.segGrounded[idx] = true;
				if(this.segVelY[idx] < 0.0D) this.segVelY[idx] = 0.0D;
				break;
			case 3:
				y -= oyNeg + eps;
				if(this.segVelY[idx] > 0.0D) this.segVelY[idx] = 0.0D;
				break;
			case 4:
				z += ozPos + eps;
				this.segOnWall[idx] = true;
				this.segWallInX[idx] = 0.0D;
				this.segWallInZ[idx] = -1.0D;
				break;
			case 5:
				z -= ozNeg + eps;
				this.segOnWall[idx] = true;
				this.segWallInX[idx] = 0.0D;
				this.segWallInZ[idx] = 1.0D;
				break;
			}
		}

		this.segX[idx] = x;
		this.segY[idx] = y;
		this.segZ[idx] = z;
	}

	/** 节间中点防切石角：若相邻两节连线中点切入 90° 实心方角，将后节略微推离该石角使其顺棱拱过。 */
	private void resolveSegmentCornerBridge(int i) {
		double mx = 0.5D * (this.segX[i - 1] + this.segX[i]);
		double my = 0.5D * (this.segY[i - 1] + this.segY[i]);
		double mz = 0.5D * (this.segZ[i - 1] + this.segZ[i]);
		int bx = MathHelper.floor_double(mx);
		int by = MathHelper.floor_double(my);
		int bz = MathHelper.floor_double(mz);
		if(!isSolidWallBlock(bx, by, bz)) return;

		// 优先向上拱过崖檐，否则沿远离该石块中心的水平方向推离
		if(!isSolidWallBlock(bx, by + 1, bz)) {
			this.segY[i] += 0.16D;
		} else {
			double outX = this.segX[i] - (bx + 0.5D);
			double outZ = this.segZ[i] - (bz + 0.5D);
			double oLen = Math.sqrt(outX * outX + outZ * outZ);
			if(oLen > 0.01D) {
				this.segX[i] += (outX / oLen) * 0.16D;
				this.segZ[i] += (outZ / oLen) * 0.16D;
			}
		}
	}

	private boolean isSolidWallBlock(int x, int y, int z) {
		if(y < 0 || y > 255 || !this.worldObj.blockExists(x, y, z)) return false;
		Block b = this.worldObj.getBlock(x, y, z);
		return b != null && b.getMaterial().blocksMovement() && b.renderAsNormalBlock();
	}

	/** 同步每个体节子实体的精确坐标与受击包围盒（碰触体节不对玩家产生任何推挤或负面效果）。 */
	private void syncBodyPartEntities(int segCount) {
		if(this.bodyParts == null) return;
		for(int i = 0; i < this.bodyParts.length; i++) {
			EntityCentipedePart part = this.bodyParts[i];
			if(part == null) continue;
			if(i < segCount) {
				part.active = true;
				part.onUpdate();
				part.setLocationAndAngles(
						this.segX[i],
						this.segY[i] - part.height * 0.5D,
						this.segZ[i],
						this.segYaw[i],
						this.segPitch[i]);
			} else {
				part.active = false;
				part.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, 0.0F);
			}
		}
	}

	private static double wrapRadians(double a) {
		while(a > Math.PI) a -= Math.PI * 2.0D;
		while(a < -Math.PI) a += Math.PI * 2.0D;
		return a;
	}

	private static float yawFromDir(double fx, double fz) {
		return (float) (Math.atan2(fz, fx) * (180.0D / Math.PI)) - 90.0F;
	}

	private static float pitchFromDir(double fx, double fy, double fz) {
		double horiz = Math.sqrt(fx * fx + fz * fz);
		return (float) (-Math.atan2(fy, Math.max(0.001D, horiz)) * (180.0D / Math.PI));
	}

	private static float smoothWrapAngle(float prev, float target, float factor) {
		return prev + MathHelper.wrapAngleTo180_float(target - prev) * factor;
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setInteger("SegmentCount", getSegmentCount());
		nbt.setByte("CentipedeVariant", (byte) getVariant());
		nbt.setBoolean("TideElite", isTideElite());
		nbt.setBoolean("AssaultRingAngleSet", this.assaultRingAngleSet);
		nbt.setDouble("AssaultRingAngle", this.assaultRingAngle);
		nbt.setBoolean("FrenzyRaider", this.frenzyRaider);
		if(this.frenzyRaider) {
			nbt.setInteger("FrenzyRemainTicks", this.frenzyRemainTicks);
			if(this.hasRaidAnchor) {
				nbt.setBoolean("HasRaidAnchor", true);
				nbt.setDouble("RaidAnchorX", this.raidAnchorX);
				nbt.setDouble("RaidAnchorY", this.raidAnchorY);
				nbt.setDouble("RaidAnchorZ", this.raidAnchorZ);
			}
		}
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		this.assaultRingAngleSet = nbt.getBoolean("AssaultRingAngleSet");
		this.assaultRingAngle = nbt.getDouble("AssaultRingAngle");
		this.frenzyRaider = nbt.getBoolean("FrenzyRaider");
		if(this.frenzyRaider) {
			this.pollutionEnraged = true;
			this.frenzyRemainTicks = nbt.hasKey("FrenzyRemainTicks") ? nbt.getInteger("FrenzyRemainTicks") : 3000;
			setStateFlag(FLAG_ENRAGED, true);
			if(nbt.getBoolean("HasRaidAnchor")) {
				this.hasRaidAnchor = true;
				this.raidAnchorX = nbt.getDouble("RaidAnchorX");
				this.raidAnchorY = nbt.getDouble("RaidAnchorY");
				this.raidAnchorZ = nbt.getDouble("RaidAnchorZ");
			}
		}
		int variant = nbt.hasKey("CentipedeVariant")
				? MathHelper.clamp_int(nbt.getByte("CentipedeVariant"), VARIANT_NORMAL, VARIANT_SPITTER)
				: VARIANT_NORMAL;
		boolean elite = nbt.getBoolean("TideElite");
		this.dataWatcher.updateObject(DW_VARIANT, Byte.valueOf((byte) variant));
		setStateFlag(FLAG_TIDE_ELITE, elite);

		if(nbt.hasKey("SegmentCount")) {
			int len = MathHelper.clamp_int(nbt.getInteger("SegmentCount"), MIN_SEGMENTS, MAX_SEGMENTS);
			this.dataWatcher.updateObject(DW_SEGMENT_COUNT, Byte.valueOf((byte) len));
			if(variant == VARIANT_NORMAL && !elite) {
				double hp = computeBaseMaxHealth(len);
				this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(hp);
				if(this.getHealth() > hp) this.setHealth((float) hp);
			}
			ensureBodyParts(len);
		}
	}

	@Override
	protected void updateEntityActionState() {
		// 禁用原版地面 EntityCreature 漫游，但必须保留 entityAge 计数与 despawnEntity()，否则 canDespawn() 永不触发
		++this.entityAge;
		this.despawnEntity();
	}

	@Override
	protected boolean canDespawn() {
		return !this.frenzyRaider;
	}

	@Override
	public boolean getCanSpawnHere() {
		if(this.worldObj == null || ModBlocks.acid_nuclear_seawater == null) return false;
		int bx = MathHelper.floor_double(this.posX);
		int by = MathHelper.floor_double(this.posY);
		int bz = MathHelper.floor_double(this.posZ);
		return this.worldObj.getBlock(bx, by, bz) == ModBlocks.acid_nuclear_seawater
				&& this.worldObj.getBlock(bx, by - 1, bz).getMaterial().isSolid();
	}

	@Override
	protected String getLivingSound() {
		return "mob.silverfish.say";
	}

	@Override
	protected String getHurtSound() {
		return "mob.silverfish.hit";
	}

	@Override
	protected String getDeathSound() {
		return "mob.silverfish.kill";
	}

	@Override
	protected float getSoundPitch() {
		return 0.55F + this.rand.nextFloat() * 0.15F;
	}
}
