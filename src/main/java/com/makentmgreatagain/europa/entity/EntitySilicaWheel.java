package com.makentmgreatagain.europa.entity;

import java.util.List;

import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.ModItems;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 欧罗巴深海大型硅基异星巨兽 —— 「活体硅晶轮 / 硅晶吞蚀环」(Silica Torus Leviathan)：
 * <ul>
 *   <li><b>反常规硅基形态</b>：无头无尾无四肢，直径约 3.8 格的巨型中空 12 节多晶硅齿轮环，环心悬停一枚炽亮熔硅单晶核；</li>
 *   <li><b>水生栖息</b>：稀有刷新于欧罗巴深层酸腐核海水中（128 格内至多 1 只），平时竖直如巨型水下涡轮锯轮般高速旋转巡游；</li>
 *   <li><b>高难战斗节奏（250 HP，绝不破坏方块）</b>：
 *     <ol>
 *       <li><b>锯轮蓄力冲锋</b>：锁敌后竖环急剧加速预热 1.1s，随后沿锁定水线高速滚动碾压（高伤 + 击飞 + 迟缓），滚动时外甲自带 45% 减伤；</li>
 *       <li><b>晶盘展开吸能（核心弱点窗）</b>：冲锋结束或受创后，巨环骤然平铺张开成 4.4 格宽发光硅晶花盘 2.8s——此时减伤彻底失效且承伤 <b>×1.5</b>；</li>
 *       <li><b>压电震波 & 硅晶迸射</b>：晶盘收拢前爆发半径 6.5 格环形压电冲击波并向四周迸射 8~10 枚硅晶棱刺；</li>
 *       <li><b>半血晶壳过载（≤50% HP）</b>：震落 2 片高纯硅晶甲片，外甲减伤降至 25% 但转速与攻势大幅狂暴化。</li>
 *     </ol>
 *   </li>
 *   <li><b>产硅掉落（方案 B）</b>：击杀掉落 4~6 硅晶锭 + 4~6 高纯硅晶甲片（甲片粉碎/熔炼得 2 硅晶锭，化工厂/电弧炉精炼得 4 硅晶锭）。</li>
 * </ul>
 */
public class EntitySilicaWheel extends EntityMob implements IVomitResistant {

	public static final byte STATE_CRUISE = 0;
	public static final byte STATE_WINDUP = 1;
	public static final byte STATE_CHARGE = 2;
	public static final byte STATE_BLOOM  = 3;

	private static final int DW_STATE       = 16;
	private static final int DW_FLAGS       = 17;
	private static final int DW_SHOCK_TICKS = 18;

	private static final byte FLAG_OVERLOADED = 1;

	// ---- 服务端状态机字段 ----
	private int stateTicks = 0;
	private int chargeCooldown = 45;
	private int hitCooldown = 0;
	private int lostSightTicks = 0;
	private boolean overloadTriggered = false;
	private boolean bloomPulseFired = false;

	private double cruiseAngle = 0.0D;
	private double cruiseTargetY = 40.0D;
	private int cruiseTimer = 0;

	private double chargeDirX = 0.0D;
	private double chargeDirY = 0.0D;
	private double chargeDirZ = 1.0D;

	// ---- 客户端平滑渲染动画状态 ----
	public float wheelRollAngle = 0.0F;
	public float prevWheelRollAngle = 0.0F;
	public float bloomBlend = 0.0F;
	public float prevBloomBlend = 0.0F;
	public float corePulsePhase = 0.0F;
	public float prevCorePulsePhase = 0.0F;

	public EntitySilicaWheel(World world) {
		super(world);
		this.setSize(2.8F, 2.8F);
		this.experienceValue = 45;
		this.isImmuneToFire = true;
		if(world != null) {
			this.cruiseAngle = world.rand.nextDouble() * Math.PI * 2.0D;
			this.cruiseTargetY = 30.0D + world.rand.nextDouble() * 20.0D;
		}
	}

	@Override
	protected boolean isAIEnabled() {
		return false;
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(250.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.42D);
		this.getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(13.0D);
		this.getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(44.0D);
		this.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(0.88D);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_STATE, Byte.valueOf(STATE_CRUISE));
		this.dataWatcher.addObject(DW_FLAGS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_SHOCK_TICKS, Byte.valueOf((byte) 0));
	}

	public byte getWheelState() {
		return this.dataWatcher.getWatchableObjectByte(DW_STATE);
	}

	private void setWheelState(byte st) {
		if(getWheelState() != st) {
			this.dataWatcher.updateObject(DW_STATE, Byte.valueOf(st));
		}
		this.stateTicks = 0;
		this.bloomPulseFired = false;
	}

	public boolean isOverloaded() {
		return (this.dataWatcher.getWatchableObjectByte(DW_FLAGS) & FLAG_OVERLOADED) != 0;
	}

	private void setOverloaded(boolean val) {
		byte cur = this.dataWatcher.getWatchableObjectByte(DW_FLAGS);
		byte next = val ? (byte) (cur | FLAG_OVERLOADED) : (byte) (cur & ~FLAG_OVERLOADED);
		if(next != cur) {
			this.dataWatcher.updateObject(DW_FLAGS, Byte.valueOf(next));
		}
	}

	public int getShockTicks() {
		return this.dataWatcher.getWatchableObjectByte(DW_SHOCK_TICKS) & 0xFF;
	}

	private void setShockTicks(int ticks) {
		this.dataWatcher.updateObject(DW_SHOCK_TICKS, Byte.valueOf((byte) MathHelper.clamp_int(ticks, 0, 20)));
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean isPushedByWater() {
		return false;
	}

	@Override
	public boolean isPotionApplicable(PotionEffect effect) {
		if(effect != null && (effect.getPotionID() == Potion.poison.id
				|| effect.getPotionID() == Potion.wither.id)) {
			return false;
		}
		return super.isPotionApplicable(effect);
	}

	@Override
	protected void fall(float distance) {
		// 硅晶环体免疫坠落伤害
	}

	@Override
	protected boolean canDespawn() {
		return !this.hasCustomNameTag();
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if(source == null) return false;
		if(source == DamageSource.drown || source == DamageSource.inFire
				|| source == DamageSource.onFire || source == DamageSource.lava
				|| source == DamageSource.fall) {
			return false;
		}

		// 伤害调节：滚动闭合态外层硅晶环抗伤 45%（过载破壳后 25%）；展开晶盘态熔硅核完全暴露，承伤 ×1.5！
		float adjusted = amount;
		if(!source.isDamageAbsolute() && source != DamageSource.outOfWorld) {
			if(getWheelState() == STATE_BLOOM) {
				adjusted = amount * 1.50F;
			} else {
				adjusted = amount * (isOverloaded() ? 0.75F : 0.55F);
			}
		}

		boolean hit = super.attackEntityFrom(source, adjusted);
		if(hit && !this.worldObj.isRemote) {
			Entity attacker = source.getEntity();
			if(attacker instanceof EntityPlayer && !((EntityPlayer) attacker).capabilities.isCreativeMode) {
				this.setAttackTarget((EntityLivingBase) attacker);
			}
			if(getWheelState() == STATE_BLOOM) {
				// 命中晶核清脆高音回响，明确反馈弱点暴击
				this.worldObj.playSoundAtEntity(this, "random.orb", 0.90F, 1.45F + this.rand.nextFloat() * 0.20F);
			} else {
				this.worldObj.playSoundAtEntity(this, "dig.glass", 0.75F, 0.70F + this.rand.nextFloat() * 0.15F);
			}
		}
		return hit;
	}

	@Override
	public void moveEntityWithHeading(float strafe, float forward) {
		if(this.worldObj.isRemote) return;
		if(this.getHealth() <= 0.0F) {
			this.motionY -= 0.05D;
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.85D;
			this.motionZ *= 0.85D;
			return;
		}

		boolean submerged = isInSwimmableFluid();
		this.moveEntity(this.motionX, this.motionY, this.motionZ);
		if(submerged) {
			double drag = (getWheelState() == STATE_CHARGE) ? 0.94D : 0.88D;
			this.motionX *= drag;
			this.motionY *= drag;
			this.motionZ *= drag;
			this.fallDistance = 0.0F;
		} else {
			// 若冲出水面，受重力自然压回海面而不漂浮上天
			this.motionY -= 0.055D;
			if(this.motionY < -0.65D) this.motionY = -0.65D;
			this.motionX *= 0.90D;
			this.motionZ *= 0.90D;
		}
	}

	@Override
	public IChatComponent func_145748_c_() {
		if(this.hasCustomNameTag()) {
			return new ChatComponentText(this.getCustomNameTag());
		}
		return new ChatComponentTranslation("entity.makentmgreatagain.mnga_silica_wheel.name");
	}

	private boolean isTargetInOrOnSea(EntityLivingBase target) {
		if(target == null) return false;
		if(target.isInWater()) return true;
		int bx = MathHelper.floor_double(target.posX);
		int by = MathHelper.floor_double(target.posY + 0.1D);
		int bz = MathHelper.floor_double(target.posZ);
		if(this.worldObj.blockExists(bx, by, bz) && EntityEuropaFish.isSwimmableLiquid(this.worldObj.getBlock(bx, by, bz))) {
			return true;
		}
		// 兼容海面驾驶气垫船（船底紧贴水面）
		if(target.ridingEntity != null && target.posY <= EuropaLostMode.SEA_LEVEL + 2.0D) {
			int wy = MathHelper.floor_double(target.posY - 0.6D);
			if(this.worldObj.blockExists(bx, wy, bz) && EntityEuropaFish.isSwimmableLiquid(this.worldObj.getBlock(bx, wy, bz))) {
				return true;
			}
		}
		return false;
	}

	/** 严禁穿墙/隔地板锁敌与造成伤害：从球体中心向目标中心做方块遮挡射线判定 */
	private boolean hasClearLineOfSight(EntityLivingBase target) {
		if(target == null) return false;
		Vec3 from = Vec3.createVectorHelper(this.posX, this.posY + this.height * 0.5D, this.posZ);
		Vec3 to = Vec3.createVectorHelper(target.posX, target.posY + target.height * 0.5D, target.posZ);
		MovingObjectPosition hit = this.worldObj.func_147447_a(from, to, false, true, false);
		if(hit == null) return true;
		// 若仅擦到自身中心偏下，再补测球顶到目标眼睛一次（避免海床边缘误挡水下视线）
		Vec3 fromTop = Vec3.createVectorHelper(this.posX, this.posY + this.height * 0.85D, this.posZ);
		Vec3 toEye = Vec3.createVectorHelper(target.posX, target.posY + target.getEyeHeight(), target.posZ);
		return this.worldObj.func_147447_a(fromTop, toEye, false, true, false) == null;
	}

	private boolean isInSwimmableFluid() {
		if(this.isInWater()) return true;
		int bx = MathHelper.floor_double(this.posX);
		int by = MathHelper.floor_double(this.posY + this.height * 0.45D);
		int bz = MathHelper.floor_double(this.posZ);
		if(!this.worldObj.blockExists(bx, by, bz)) return false;
		Block b = this.worldObj.getBlock(bx, by, bz);
		return EntityEuropaFish.isSwimmableLiquid(b);
	}

	@Override
	public void onLivingUpdate() {
		super.onLivingUpdate();
		this.setAir(300);

		if(!this.worldObj.isRemote) {
			tickServerAI();
		} else {
			tickClientVisuals();
		}
	}

	private void tickServerAI() {
		if(this.getHealth() <= 0.0F) return;

		if(this.chargeCooldown > 0) this.chargeCooldown--;
		if(this.hitCooldown > 0) this.hitCooldown--;
		int shock = getShockTicks();
		if(shock > 0) setShockTicks(shock - 1);

		// 半血触发「晶壳过载」二阶段：当场震落 2 片高纯硅晶甲片
		if(!this.overloadTriggered && this.getHealth() <= this.getMaxHealth() * 0.50F) {
			triggerOverloadPhase();
		}

		// 索敌：仅锁定处于水域/海面且无实心方块遮挡的玩家，严禁隔墙或隔基地地板索敌
		EntityLivingBase target = this.getAttackTarget();
		if(target != null) {
			boolean seen = hasClearLineOfSight(target);
			boolean inSea = isTargetInOrOnSea(target);
			if(!seen || !inSea) {
				this.lostSightTicks++;
			} else {
				this.lostSightTicks = 0;
			}
			if(!target.isEntityAlive()
					|| (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode)
					|| this.getDistanceSqToEntity(target) > 48.0D * 48.0D
					|| target.posY > EuropaLostMode.SEA_LEVEL + 6.0D
					|| this.lostSightTicks > 50) {
				this.setAttackTarget(null);
				this.lostSightTicks = 0;
				target = null;
			}
		}
		if(target == null && (this.ticksExisted % 10 == 0)) {
			EntityPlayer p = this.worldObj.getClosestVulnerablePlayerToEntity(this, 36.0D);
			if(p != null && isTargetInOrOnSea(p) && hasClearLineOfSight(p)) {
				this.setAttackTarget(p);
				this.lostSightTicks = 0;
				target = p;
			}
		}

		byte state = getWheelState();
		this.stateTicks++;
		boolean over = isOverloaded();

		switch(state) {
			case STATE_CRUISE:
				tickCruise(target, over);
				break;
			case STATE_WINDUP:
				tickWindup(target, over);
				break;
			case STATE_CHARGE:
				tickCharge(target, over);
				break;
			case STATE_BLOOM:
				tickBloom(target, over);
				break;
			default:
				setWheelState(STATE_CRUISE);
				break;
		}

		// 防止贴顶浮出水面太高
		double maxWaterY = EuropaLostMode.SEA_LEVEL - 2.1D;
		if(this.posY > maxWaterY && state != STATE_CHARGE) {
			this.motionY -= 0.04D;
		}
	}

	private void tickCruise(EntityLivingBase target, boolean over) {
		if(target == null) {
			// 无目标：在深海中如巨型涡轮环般平稳巡航
			if(this.cruiseTimer <= 0 || this.isCollidedHorizontally) {
				this.cruiseTimer = 50 + this.rand.nextInt(60);
				this.cruiseAngle += (this.rand.nextDouble() - 0.5D) * 1.8D;
				this.cruiseTargetY = MathHelper.clamp_double(
						22.0D + this.rand.nextDouble() * (EuropaLostMode.SEA_LEVEL - 28.0D),
						16.0D, EuropaLostMode.SEA_LEVEL - 4.0D);
			}
			this.cruiseTimer--;
			double spd = 0.14D;
			double vx = Math.cos(this.cruiseAngle) * spd;
			double vz = Math.sin(this.cruiseAngle) * spd;
			double vy = MathHelper.clamp_double((this.cruiseTargetY - this.posY) * 0.04D, -0.09D, 0.09D);
			this.motionX += (vx - this.motionX) * 0.14D;
			this.motionY += (vy - this.motionY) * 0.14D;
			this.motionZ += (vz - this.motionZ) * 0.14D;
			faceVelocity(this.motionX, this.motionZ, 8.0F);
			return;
		}

		double dx = target.posX - this.posX;
		double dy = (Math.min(target.posY + 0.3D, EuropaLostMode.SEA_LEVEL - 1.5D)) - (this.posY + this.height * 0.45D);
		double dz = target.posZ - this.posZ;
		double distSq = dx * dx + dy * dy + dz * dz;
		double dist = Math.sqrt(Math.max(1e-4D, distSq));

		double chaseSpd = over ? 0.30D : 0.22D;
		double tx = (dx / dist) * chaseSpd;
		double ty = MathHelper.clamp_double((dy / dist) * chaseSpd, -0.22D, 0.22D);
		double tz = (dz / dist) * chaseSpd;
		this.motionX += (tx - this.motionX) * 0.18D;
		this.motionY += (ty - this.motionY) * 0.18D;
		this.motionZ += (tz - this.motionZ) * 0.18D;
		faceVelocity(dx, dz, 14.0F);

		// 近身碾压接触伤害（必须无实心墙体阻挡）
		boolean canSeeTarget = hasClearLineOfSight(target);
		if(this.hitCooldown <= 0 && distSq < 3.1D * 3.1D && canSeeTarget) {
			dealWheelSliceDamage(target, over ? 11.0F : 9.0F, 0.55D);
		}

		// 进入中距离且冷却就绪：竖起巨轮蓄力冲锋！
		if(this.chargeCooldown <= 0 && distSq >= 20.0D && distSq <= 900.0D && canSeeTarget) {
			setWheelState(STATE_WINDUP);
			this.worldObj.playSoundAtEntity(this, "mob.irongolem.throw", 1.35F, 0.48F);
			this.worldObj.playSoundAtEntity(this, "random.fizz", 0.90F, 0.55F);
		} else if(this.chargeCooldown <= 0 && distSq < 20.0D && canSeeTarget) {
			// 玩家一直贴脸周旋：直接展成晶球裂壳放震波逼退并给出弱点窗
			setWheelState(STATE_BLOOM);
			this.worldObj.playSoundAtEntity(this, "mob.endermen.portal", 0.85F, 0.75F);
		}
	}

	private void tickWindup(EntityLivingBase target, boolean over) {
		int windupDur = over ? 16 : 22;
		// 悬停刹住，急速空转蓄能并死死瞄准玩家
		this.motionX *= 0.72D;
		this.motionY *= 0.72D;
		this.motionZ *= 0.72D;

		if(target != null) {
			double dx = target.posX - this.posX;
			double aimY = Math.min(target.posY + 0.2D, EuropaLostMode.SEA_LEVEL - 1.2D);
			double dy = aimY - (this.posY + this.height * 0.45D);
			double dz = target.posZ - this.posZ;
			double len = Math.sqrt(Math.max(1e-4D, dx * dx + dy * dy + dz * dz));
			this.chargeDirX = dx / len;
			this.chargeDirY = MathHelper.clamp_double(dy / len, -0.65D, 0.55D);
			this.chargeDirZ = dz / len;
			faceVelocity(dx, dz, 22.0F);
		}

		if(this.stateTicks >= windupDur) {
			setWheelState(STATE_CHARGE);
			this.worldObj.playSoundAtEntity(this, "random.explode", 1.15F, 1.45F);
			this.worldObj.playSoundAtEntity(this, "mob.blaze.breathe", 1.25F, 0.55F);
		}
	}

	@SuppressWarnings("unchecked")
	private void tickCharge(EntityLivingBase target, boolean over) {
		int chargeDur = over ? 32 : 36;
		double speed = over ? 0.98D : 0.78D;
		this.motionX = this.chargeDirX * speed;
		this.motionY = this.chargeDirY * speed;
		this.motionZ = this.chargeDirZ * speed;
		faceVelocity(this.chargeDirX, this.chargeDirZ, 24.0F);

		// 锯轮沿路径切割命中范围内所有非友方生物
		if(this.hitCooldown <= 0) {
			List<EntityLivingBase> hits = this.worldObj.getEntitiesWithinAABB(
					EntityLivingBase.class, this.boundingBox.expand(0.75D, 0.65D, 0.75D));
			if(hits != null) {
				for(int i = 0; i < hits.size(); i++) {
					EntityLivingBase v = hits.get(i);
					if(!isValidCombatVictim(v) || !hasClearLineOfSight(v)) continue;
					dealWheelSliceDamage(v, over ? 16.0F : 13.5F, 1.15D);
				}
			}
		}

		// 撞墙或冲锋结束 → 立即平铺展开成 4.4 格发光晶盘进入吸能弱点窗口！
		if(this.stateTicks >= chargeDur || (this.stateTicks > 8 && this.isCollidedHorizontally)) {
			setWheelState(STATE_BLOOM);
			this.worldObj.playSoundAtEntity(this, "random.glass", 1.25F, 0.68F);
		}
	}

	private void tickBloom(EntityLivingBase target, boolean over) {
		int bloomDur = over ? 46 : 56;
		// 展开成水平晶盘原地悬停吸能，核心完全暴露给玩家输出
		this.motionX *= 0.76D;
		this.motionY *= 0.76D;
		this.motionZ *= 0.76D;

		// 临近合拢前（倒数 8 tick）：爆发环形压电冲击波 + 四周硅晶棱刺迸射！
		if(!this.bloomPulseFired && this.stateTicks >= bloomDur - 8) {
			this.bloomPulseFired = true;
			triggerBloomShockwaveAndShards(target, over);
		}

		if(this.stateTicks >= bloomDur) {
			this.chargeCooldown = over ? 36 : 56;
			setWheelState(STATE_CRUISE);
			this.worldObj.playSoundAtEntity(this, "mob.irongolem.hit", 1.10F, 0.78F);
		}
	}

	@SuppressWarnings("unchecked")
	private void triggerBloomShockwaveAndShards(EntityLivingBase target, boolean over) {
		setShockTicks(14);
		this.worldObj.playSoundAtEntity(this, "random.explode", 1.25F, 1.25F);
		this.worldObj.playSoundAtEntity(this, "random.glass", 1.40F, 0.95F);

		double cx = this.posX;
		double cy = this.posY + this.height * 0.5D;
		double cz = this.posZ;

		// 1. 半径 6.5 格环形压电震波（击退贴脸玩家）
		double radius = over ? 7.2D : 6.4D;
		List<EntityLivingBase> nearby = this.worldObj.getEntitiesWithinAABB(
				EntityLivingBase.class, this.boundingBox.expand(radius, 3.8D, radius));
		if(nearby != null) {
			for(int i = 0; i < nearby.size(); i++) {
				EntityLivingBase v = nearby.get(i);
				if(!isValidCombatVictim(v)) continue;
				double dx = v.posX - cx;
				double dy = (v.posY + v.height * 0.5D) - cy;
				double dz = v.posZ - cz;
				double dSq = dx * dx + dy * dy + dz * dz;
				if(dSq > radius * radius) continue;
				if(!hasClearLineOfSight(v)) continue;
				v.attackEntityFrom(DamageSource.causeMobDamage(this), over ? 11.0F : 9.0F);
				v.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 0));
				double d = Math.max(0.2D, Math.sqrt(dx * dx + dz * dz));
				v.motionX += (dx / d) * 0.95D;
				v.motionZ += (dz / d) * 0.95D;
				v.motionY = Math.max(v.motionY + 0.30D, 0.32D);
				v.velocityChanged = true;
			}
		}

		// 2. 环形迸射 8（过载 10）枚硅晶棱刺（其中 1 枚对齐目标方向，其余均匀环射）
		int count = over ? 10 : 8;
		double baseAng = (target != null)
				? Math.atan2(target.posZ - cz, target.posX - cx)
				: (this.rand.nextDouble() * Math.PI * 2.0D);
		double aimY = (target != null) ? (target.posY + target.height * 0.45D) : cy;
		float shardDmg = over ? 8.5F : 7.0F;

		for(int i = 0; i < count; i++) {
			double ang = baseAng + (Math.PI * 2.0D * i) / count;
			EntityEuropaSpike shard = new EntityEuropaSpike(
					this.worldObj, this, EntityEuropaSpike.TYPE_SILICA_SHARD, shardDmg);
			double ox = cx + Math.cos(ang) * 1.95D;
			double oz = cz + Math.sin(ang) * 1.95D;
			shard.setPosition(ox, cy, oz);
			double tx = ox + Math.cos(ang) * 12.0D;
			double tz = oz + Math.sin(ang) * 12.0D;
			shard.launchToward(tx, aimY, tz, over ? 1.30F : 1.12F, 1.5F);
			this.worldObj.spawnEntityInWorld(shard);
		}
	}

	private void triggerOverloadPhase() {
		this.overloadTriggered = true;
		setOverloaded(true);
		setShockTicks(14);
		this.worldObj.playSoundAtEntity(this, "random.glass", 1.60F, 0.60F);
		this.worldObj.playSoundAtEntity(this, "mob.irongolem.death", 1.35F, 0.55F);

		if(ModItems.silica_carapace_plate != null) {
			this.entityDropItem(new ItemStack(ModItems.silica_carapace_plate, 2), 1.4F);
		}
	}

	private void dealWheelSliceDamage(EntityLivingBase victim, float damage, double knockback) {
		this.hitCooldown = 14;
		if(victim.attackEntityFrom(DamageSource.causeMobDamage(this), damage)) {
			victim.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 0));
			double dx = victim.posX - this.posX;
			double dz = victim.posZ - this.posZ;
			double d = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
			victim.motionX += (dx / d) * knockback;
			victim.motionZ += (dz / d) * knockback;
			victim.motionY = Math.max(victim.motionY + 0.25D, 0.28D);
			victim.velocityChanged = true;
			this.worldObj.playSoundAtEntity(this, "mob.irongolem.hit", 1.15F, 1.10F);
		}
	}

	private boolean isValidCombatVictim(EntityLivingBase v) {
		if(v == null || v == this || !v.isEntityAlive()) return false;
		if(v instanceof EntitySilicaWheel || v instanceof EntityEuropaFish
				|| v instanceof EntitySeabedCentipede || v instanceof EntityAcidPitcher
				|| v instanceof EntityBoneSpider || v instanceof EntityFluoriteGolem) {
			return false;
		}
		if(v instanceof EntityPlayer && ((EntityPlayer) v).capabilities.isCreativeMode) return false;
		return true;
	}

	private void faceVelocity(double dx, double dz, float maxTurn) {
		if(dx * dx + dz * dz < 1e-4D) return;
		float targetYaw = (float) (Math.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
		float delta = MathHelper.wrapAngleTo180_float(targetYaw - this.rotationYaw);
		this.rotationYaw += MathHelper.clamp_float(delta, -maxTurn, maxTurn);
		this.renderYawOffset = this.rotationYaw;
		this.rotationYawHead = this.rotationYaw;
	}

	private void tickClientVisuals() {
		this.prevWheelRollAngle = this.wheelRollAngle;
		this.prevBloomBlend = this.bloomBlend;
		this.prevCorePulsePhase = this.corePulsePhase;

		byte state = getWheelState();
		boolean over = isOverloaded();
		double disp = Math.sqrt(
				(this.posX - this.prevPosX) * (this.posX - this.prevPosX)
				+ (this.posY - this.prevPosY) * (this.posY - this.prevPosY)
				+ (this.posZ - this.prevPosZ) * (this.posZ - this.prevPosZ));

		float spinDeg;
		if(state == STATE_CHARGE) {
			spinDeg = over ? 24.0F : 18.0F;
		} else if(state == STATE_WINDUP) {
			spinDeg = over ? 18.0F : 12.0F;
		} else if(state == STATE_BLOOM) {
			spinDeg = over ? 3.5F : 2.2F;
		} else {
			spinDeg = (over ? 5.0F : 3.2F) + (float) Math.min(12.0D, disp * 26.0D);
		}
		this.wheelRollAngle += spinDeg;
		this.corePulsePhase += over ? 0.24F : 0.14F;

		float targetBloom = (state == STATE_BLOOM) ? 1.0F : 0.0F;
		this.bloomBlend += (targetBloom - this.bloomBlend) * 0.22F;

		// 深海球体翻滚带起的气泡与水花粒子（纯自然水下质感）
		if(this.ticksExisted % 2 == 0) {
			double ang = this.rand.nextDouble() * Math.PI * 2.0D;
			double rad = 1.55D + this.bloomBlend * 0.45D;
			double px = this.posX + Math.cos(ang) * rad;
			double py = this.posY + this.height * 0.5D + (this.rand.nextDouble() - 0.5D) * 1.4D;
			double pz = this.posZ + Math.sin(ang) * rad;
			this.worldObj.spawnParticle(state == STATE_CHARGE || state == STATE_BLOOM ? "splash" : "bubble",
					px, py, pz, 0.0D, 0.04D, 0.0D);
		}
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int loot = Math.max(0, lootingModifier);
		// 方案 B：4~6 硅晶锭 + 4~6 高纯硅晶甲片（甲片可粉碎/熔炼 2× 硅，或电弧炉/化工厂精炼 4× 硅）
		if(com.hbm.items.ModItems.ingot_silicon != null) {
			int ingots = 4 + this.rand.nextInt(3) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
			this.dropItem(com.hbm.items.ModItems.ingot_silicon, ingots);
		}
		if(ModItems.silica_carapace_plate != null) {
			int plates = 4 + this.rand.nextInt(3) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
			this.dropItem(ModItems.silica_carapace_plate, plates);
		}
		int quartz = 4 + this.rand.nextInt(5) + loot;
		this.dropItem(Items.quartz, quartz);
	}

	@Override
	protected String getLivingSound() {
		return "mob.irongolem.walk";
	}

	@Override
	protected String getHurtSound() {
		return "dig.glass";
	}

	@Override
	protected String getDeathSound() {
		return "random.glass";
	}

	@Override
	protected float getSoundPitch() {
		return isOverloaded() ? 0.72F : 0.55F;
	}

	@Override
	protected float getSoundVolume() {
		return 1.15F;
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setBoolean("Overloaded", this.overloadTriggered);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		this.overloadTriggered = nbt.getBoolean("Overloaded");
		setOverloaded(this.overloadTriggered);
	}
}
