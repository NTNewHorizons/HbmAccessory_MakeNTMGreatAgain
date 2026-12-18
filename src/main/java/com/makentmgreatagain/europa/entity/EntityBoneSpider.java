package com.makentmgreatagain.europa.entity;

import java.util.List;

import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaSpaceCompat;
import com.makentmgreatagain.init.ModItems;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 欧罗巴原生陆地大型敌对掠食者 —— 「骨棘酸蛛」(Bone-Spined Acid Spider)：
 * <ul>
 *   <li><b>全新 3D 连续表面法线攀爬引擎</b>：不再依赖原版平面寻路或四向墙面硬切，通过 3×3×3 邻域实心岩体加权合成连续表面法线
 *       {@code N=(nx,ny,nz)} 与表面切向航向 {@code F=(fx,fy,fz)}，在平地、45° 阶梯玄武岩山坡、70° 岩峰与 90° 绝壁上均可无缝贴壁穿行；</li>
 *   <li><b>对称核心碰撞箱 + 真实世界坐标 8 足步进 IK</b>：物理核心 {@code 1.65×1.65} 紧贴岩面绝不悬空架出山崖，
 *       视觉包络仍保持 {@code 2.4×2.5} 的巨型高脚异虫压迫感；8 条蛛足各自维护独立的世界落足点（含向岩壁内侧回抓射线），
 *       交替四足步态钉死岩石推进，彻底告别滑冰与僵直悬空；</li>
 *   <li>战斗：高血量、极高机动近战撕咬（必须用螯肢/口器正对玩家才可咬击）与悬崖猛扑、半血狂暴断棘（已移除远程骨刺齐射）。</li>
 * </ul>
 */
public class EntityBoneSpider extends EntityMob implements IVomitResistant {

	private static final int DW_FLAGS = 16;        // bit0=狂暴, bit1=贴附表面, bit2=飞扑
	private static final int DW_VOLLEY_TICKS = 17; // 保留同步槽兼容渲染器（恒为 0）
	private static final int DW_BITE_TICKS = 18;   // 螯肢撕咬动画倒计时 (0..12)
	private static final int DW_NORM_X = 19;       // 连续 3D 表面法线 N.x
	private static final int DW_NORM_Y = 20;       // 连续 3D 表面法线 N.y
	private static final int DW_NORM_Z = 21;       // 连续 3D 表面法线 N.z
	private static final int DW_FWD_X = 22;        // 连续 3D 躯干前向 F.x
	private static final int DW_FWD_Y = 23;        // 连续 3D 躯干前向 F.y
	private static final int DW_FWD_Z = 24;        // 连续 3D 躯干前向 F.z

	private static final byte FLAG_ENRAGED  = 1;
	private static final byte FLAG_ATTACHED = 2;
	private static final byte FLAG_LUNGING  = 4;

	public static final float[] LEG_BASE_YAW_SHARED = new float[] { 0.82F, 0.26F, -0.26F, -0.86F };
	public static final float[] LEG_X_OFF_SHARED    = new float[] { 5.8F, 5.8F, 6.2F, 7.2F };
	public static final float[] LEG_Z_OFF_SHARED    = new float[] { -5.5F, -1.0F, 3.5F, 8.0F };

	// ---- 服务端战斗与 3D 表面运动状态 ----
	private int pounceCooldown = 30;
	private int meleeCooldown = 0;
	private int lungeTicks = 0;
	private boolean shedTriggered = false;
	private double savedSurfaceVelY = 0.0D;
	private boolean hasSavedSurfaceVelY = false;

	private double srvNormX = 0.0D, srvNormY = 1.0D, srvNormZ = 0.0D;
	private double srvFwdX = 0.0D, srvFwdY = 0.0D, srvFwdZ = 1.0D;
	private double wanderDirX = 0.0D, wanderDirY = 0.0D, wanderDirZ = 1.0D;
	private int wanderTimer = 0;
	private int wanderPauseTimer = 0;
	private int stuckTicks = 0;
	private int detachGraceTicks = 0;
	private double stepSoundAccum = 0.0D;

	// ---- 客户端平滑 3D 正交基与体节/8 足真实世界步进 IK 状态（纯数值，服务端零依赖） ----
	private double cliNormX = 0.0D, cliNormY = 1.0D, cliNormZ = 0.0D;
	private double prevCliNormX = 0.0D, prevCliNormY = 1.0D, prevCliNormZ = 1.0D;
	private double cliFwdX = 0.0D, cliFwdY = 0.0D, cliFwdZ = 1.0D;
	private double prevCliFwdX = 0.0D, prevCliFwdY = 0.0D, prevCliFwdZ = 1.0D;
	private boolean clientBasisInit = false;

	private float segHeadPitchOffset = 0.0F;
	private float prevSegHeadPitchOffset = 0.0F;
	private float segAbdPitchOffset = 0.0F;
	private float prevSegAbdPitchOffset = 0.0F;

	// 8 条蛛足的世界坐标落足状态：0..3 = 左侧第 0..3 足，4..7 = 右侧第 0..3 足
	private final double[] footWX = new double[8];
	private final double[] footWY = new double[8];
	private final double[] footWZ = new double[8];
	private final double[] prevFootWX = new double[8];
	private final double[] prevFootWY = new double[8];
	private final double[] prevFootWZ = new double[8];

	private final double[] stepStartX = new double[8];
	private final double[] stepStartY = new double[8];
	private final double[] stepStartZ = new double[8];
	private final double[] stepEndX = new double[8];
	private final double[] stepEndY = new double[8];
	private final double[] stepEndZ = new double[8];
	private final float[] stepProgress = new float[] { 1F, 1F, 1F, 1F, 1F, 1F, 1F, 1F };
	private final boolean[] legHasFoothold = new boolean[8];
	private boolean legsInitialized = false;
	private float renderPartialTicks = 0.0F;

	public EntityBoneSpider(World world) {
		super(world);
		// 对称 1.65×1.65 躯干核心碰撞箱：halfW == halfH == 0.825，旋转任意表面角度均严格贴壁零浮空
		this.setSize(1.65F, 1.65F);
		this.stepHeight = 1.15F;
		this.experienceValue = 18;

		// 彻底移除原版平面 Move/Wander AI，仅保留游泳与目标索敌，所有 3D 表面移动由本类全权接管
		this.tasks.addTask(1, new EntityAISwimming(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 0, true));

		if(world != null && !world.isRemote) {
			double ang = world.rand.nextDouble() * Math.PI * 2.0D;
			this.srvFwdX = Math.cos(ang);
			this.srvFwdZ = Math.sin(ang);
			this.wanderDirX = this.srvFwdX;
			this.wanderDirZ = this.srvFwdZ;
		}
	}

	@Override
	protected boolean isAIEnabled() {
		return true;
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(90.0D);
		// 机动性提高 1 倍（×2.0）：0.33 -> 0.66
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.66D);
		this.getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(9.0D);
		this.getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(22.0D);
		this.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(0.55D);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_FLAGS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_VOLLEY_TICKS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_BITE_TICKS, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_NORM_X, Float.valueOf(0.0F));
		this.dataWatcher.addObject(DW_NORM_Y, Float.valueOf(1.0F));
		this.dataWatcher.addObject(DW_NORM_Z, Float.valueOf(0.0F));
		this.dataWatcher.addObject(DW_FWD_X, Float.valueOf(0.0F));
		this.dataWatcher.addObject(DW_FWD_Y, Float.valueOf(0.0F));
		this.dataWatcher.addObject(DW_FWD_Z, Float.valueOf(1.0F));
	}

	private boolean getFlag(byte mask) {
		return (this.dataWatcher.getWatchableObjectByte(DW_FLAGS) & mask) != 0;
	}

	private void setFlag(byte mask, boolean value) {
		byte cur = this.dataWatcher.getWatchableObjectByte(DW_FLAGS);
		byte next = value ? (byte) (cur | mask) : (byte) (cur & ~mask);
		if(next != cur) {
			this.dataWatcher.updateObject(DW_FLAGS, Byte.valueOf(next));
		}
	}

	public boolean isEnraged() {
		return getFlag(FLAG_ENRAGED);
	}

	public boolean isAttachedToSurface() {
		return getFlag(FLAG_ATTACHED);
	}

	public boolean isLunging() {
		return getFlag(FLAG_LUNGING);
	}

	public int getVolleyAnimTicks() {
		return this.dataWatcher.getWatchableObjectByte(DW_VOLLEY_TICKS) & 0xFF;
	}

	public int getBiteAnimTicks() {
		return this.dataWatcher.getWatchableObjectByte(DW_BITE_TICKS) & 0xFF;
	}

	public float getRenderPartialTicks() {
		return this.renderPartialTicks;
	}

	public void setRenderPartialTicks(float pt) {
		this.renderPartialTicks = pt;
	}

	public float getSegHeadPitchOffset(float pt) {
		return this.prevSegHeadPitchOffset + (this.segHeadPitchOffset - this.prevSegHeadPitchOffset) * pt;
	}

	public float getSegAbdPitchOffset(float pt) {
		return this.prevSegAbdPitchOffset + (this.segAbdPitchOffset - this.prevSegAbdPitchOffset) * pt;
	}

	public boolean hasProceduralLegsReady() {
		return this.legsInitialized;
	}

	public double getFootWorldX(int idx, float pt) {
		return this.prevFootWX[idx] + (this.footWX[idx] - this.prevFootWX[idx]) * pt;
	}

	public double getFootWorldY(int idx, float pt) {
		return this.prevFootWY[idx] + (this.footWY[idx] - this.prevFootWY[idx]) * pt;
	}

	public double getFootWorldZ(int idx, float pt) {
		return this.prevFootWZ[idx] + (this.footWZ[idx] - this.prevFootWZ[idx]) * pt;
	}

	/**
	 * 输出渲染与 IK 共用的精确 3D 正交基：
	 * {@code out[0..2] = R (右)}, {@code out[3..5] = U (背/表面法线)}, {@code out[6..8] = F (前/头朝向)}。
	 */
	public void getInterpolatedBasis(float pt, double[] out) {
		double ux, uy, uz, fx, fy, fz;
		if(this.clientBasisInit) {
			ux = this.prevCliNormX + (this.cliNormX - this.prevCliNormX) * pt;
			uy = this.prevCliNormY + (this.cliNormY - this.prevCliNormY) * pt;
			uz = this.prevCliNormZ + (this.cliNormZ - this.prevCliNormZ) * pt;
			fx = this.prevCliFwdX + (this.cliFwdX - this.prevCliFwdX) * pt;
			fy = this.prevCliFwdY + (this.cliFwdY - this.prevCliFwdY) * pt;
			fz = this.prevCliFwdZ + (this.cliFwdZ - this.prevCliFwdZ) * pt;
		} else {
			float yaw = this.prevRenderYawOffset + wrapDegrees(this.renderYawOffset - this.prevRenderYawOffset) * pt;
			double yr = yaw * 0.017453292519943295D;
			ux = 0.0D; uy = 1.0D; uz = 0.0D;
			fx = -Math.sin(yr); fy = 0.0D; fz = Math.cos(yr);
		}

		double uLen = Math.sqrt(ux * ux + uy * uy + uz * uz);
		if(uLen > 1e-5D) {
			ux /= uLen; uy /= uLen; uz /= uLen;
		} else {
			ux = 0.0D; uy = 1.0D; uz = 0.0D;
		}

		// Gram-Schmidt 正交化 F ⊥ U
		double dotFU = fx * ux + fy * uy + fz * uz;
		fx -= dotFU * ux;
		fy -= dotFU * uy;
		fz -= dotFU * uz;
		double fLen = Math.sqrt(fx * fx + fy * fy + fz * fz);
		if(fLen > 1e-5D) {
			fx /= fLen; fy /= fLen; fz /= fLen;
		} else {
			// 退化兜底：构造垂直于 U 的任意单位向量
			if(Math.abs(uy) < 0.9D) {
				fx = -uz; fy = 0.0D; fz = ux;
			} else {
				fx = 0.0D; fy = -uz; fz = uy;
			}
			fLen = Math.sqrt(fx * fx + fy * fy + fz * fz);
			fx /= fLen; fy /= fLen; fz /= fLen;
		}

		// 右手系右向量 R = F × U
		double rx = fy * uz - fz * uy;
		double ry = fz * ux - fx * uz;
		double rz = fx * uy - fy * ux;

		out[0] = rx; out[1] = ry; out[2] = rz;
		out[3] = ux; out[4] = uy; out[5] = uz;
		out[6] = fx; out[7] = fy; out[8] = fz;
	}

	public static float wrapDegrees(float deg) {
		deg = deg % 360.0F;
		if(deg >= 180.0F) deg -= 360.0F;
		if(deg < -180.0F) deg += 360.0F;
		return deg;
	}

	@Override
	public EnumCreatureAttribute getCreatureAttribute() {
		return EnumCreatureAttribute.ARTHROPOD;
	}

	@Override
	public boolean isOnLadder() {
		return false;
	}

	@Override
	public void setInWeb() {}

	@Override
	public boolean isPotionApplicable(PotionEffect effect) {
		if(effect != null && effect.getPotionID() == Potion.poison.id) return false;
		return super.isPotionApplicable(effect);
	}

	@Override
	protected void fall(float distance) {
		if(isAttachedToSurface()) return;
		super.fall(distance * 0.25F);
	}

	@Override
	protected boolean canDespawn() {
		return !this.hasCustomNameTag();
	}

	@Override
	public void moveEntityWithHeading(float strafe, float forward) {
		if(this.getHealth() > 0.0F && !this.isInWater() && !this.handleLavaMovement()) {
			if(!this.worldObj.isRemote) {
				if(isAttachedToSurface() && !isLunging()) {
					// 抵消 HBM Space 低重力 LivingUpdateEvent 在帧间注入的向上浮力，保证贴壁/平地爬行不被抬飞
					if(this.hasSavedSurfaceVelY && this.hurtTime <= 0) {
						this.motionY = this.savedSurfaceVelY;
					}
					// 贴附 3D 表面态：取消重力，直接按 3D 切向速度 + 法向吸附力移动
					this.moveEntity(this.motionX, this.motionY, this.motionZ);
					this.motionX *= 0.78D;
					this.motionY *= 0.78D;
					this.motionZ *= 0.78D;
					this.savedSurfaceVelY = this.motionY;
					this.fallDistance = 0.0F;
				} else {
					this.hasSavedSurfaceVelY = false;
					// 跃扑/悬空跌落态：严格遵循原版末尾重力契约，并在航天版欧罗巴低重力下压制飞扑漂浮，防止一扑上天
					boolean lowGravEuropa = EuropaSpaceCompat.isSpaceModLoaded()
							&& EuropaLostMode.isEuropaWorld(this.worldObj);
					if(isLunging() && lowGravEuropa) {
						this.motionY -= 0.055D;
					}
					if(this.motionY < -0.90D) this.motionY = -0.90D;
					this.moveEntity(this.motionX, this.motionY, this.motionZ);
					this.motionY -= 0.08D;
					this.motionY *= 0.9800000190734863D;
					if(this.motionY < -0.90D) this.motionY = -0.90D;
					this.motionX *= 0.92D;
					this.motionZ *= 0.92D;
				}
			}
			this.prevLimbSwingAmount = this.limbSwingAmount;
			double dx = this.posX - this.prevPosX;
			double dy = this.posY - this.prevPosY;
			double dz = this.posZ - this.prevPosZ;
			float spd = MathHelper.sqrt_double(dx * dx + dy * dy + dz * dz) * 4.0F;
			if(spd > 1.0F) spd = 1.0F;
			this.limbSwingAmount += (spd - this.limbSwingAmount) * 0.4F;
			this.limbSwing += this.limbSwingAmount;
			return;
		}
		this.hasSavedSurfaceVelY = false;
		super.moveEntityWithHeading(strafe, forward);
	}

	@Override
	public void onLivingUpdate() {
		super.onLivingUpdate();

		if(!this.worldObj.isRemote) {
			if(!this.isEntityAlive() || this.deathTime > 0) {
				this.setAttackTarget(null);
				if(getBiteAnimTicks() > 0) {
					this.dataWatcher.updateObject(DW_BITE_TICKS, Byte.valueOf((byte) 0));
				}
				setFlag(FLAG_ATTACHED, false);
				setFlag(FLAG_LUNGING, false);
				relaxNormalToUp();
				syncBasisToDataWatcher();
				return;
			}
			if(this.pounceCooldown > 0) this.pounceCooldown--;
			if(this.meleeCooldown > 0) this.meleeCooldown--;
			if(this.detachGraceTicks > 0) this.detachGraceTicks--;

			int bite = getBiteAnimTicks();
			if(bite > 0) {
				this.dataWatcher.updateObject(DW_BITE_TICKS, Byte.valueOf((byte) (bite - 1)));
			}

			if(!this.shedTriggered && this.getHealth() > 0.0F && this.getHealth() <= this.getMaxHealth() * 0.5F) {
				triggerSpineBurstEnrage();
			}

			EntityLivingBase target = this.getAttackTarget();
			if(target != null && target.isEntityAlive()) {
				if(target instanceof EntityBoneSpider || target instanceof EntityFluoriteGolem
						|| target instanceof EntitySilicaWheel || target instanceof EntityAcidPitcher
						|| target instanceof EntityEuropaFish) {
					this.setAttackTarget(null);
					target = null;
				}
			} else {
				target = null;
			}

			tickSurfaceSpiderLocomotion(target);

			if(target != null) {
				tickCombatSkills(target);
			}
		} else {
			updateClientBasisAndProceduralLegs();

			if(isEnraged() && (this.ticksExisted % 5 == 0)) {
				this.worldObj.spawnParticle("smoke",
						this.posX + (this.rand.nextDouble() - 0.5D) * 1.6D,
						this.posY + 0.9D + this.rand.nextDouble() * 0.9D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 1.6D,
						0.0D, 0.03D, 0.0D);
			}
		}
	}

	// =========================================================================
	// 服务端：全新 3D 连续表面法线感知与切平面自主攀爬引擎
	// =========================================================================

	private void tickSurfaceSpiderLocomotion(EntityLivingBase target) {
		if(this.getHealth() <= 0.0F) {
			setFlag(FLAG_ATTACHED, false);
			setFlag(FLAG_LUNGING, false);
			relaxNormalToUp();
			syncBasisToDataWatcher();
			return;
		}

		// 水中/岩浆中：主动划水追击或寻岸，靠岸撞墙时直接蹬水爬上岸壁
		if(this.isInWater() || this.handleLavaMovement()) {
			tickWaterSwimming(target);
			return;
		}

		// 1. 扫描实体中心周围 3×3×3 实心方块，加权合成连续 3D 表面法线 N
		double cx = this.posX;
		double cy = this.posY + this.height * 0.5D;
		double cz = this.posZ;
		double sumX = 0.0D, sumY = 0.0D, sumZ = 0.0D;
		double totalW = 0.0D;

		int minBX = MathHelper.floor_double(cx - 1.55D);
		int maxBX = MathHelper.floor_double(cx + 1.55D);
		int minBY = MathHelper.floor_double(cy - 1.55D);
		int maxBY = MathHelper.floor_double(cy + 1.55D);
		int minBZ = MathHelper.floor_double(cz - 1.55D);
		int maxBZ = MathHelper.floor_double(cz + 1.55D);

		for(int bx = minBX; bx <= maxBX; bx++) {
			for(int by = minBY; by <= maxBY; by++) {
				if(by < 0 || by > 255) continue;
				for(int bz = minBZ; bz <= maxBZ; bz++) {
					if(!isClimbableBlock(bx, by, bz)) continue;
					// 计算实体中心到该实心方块表面的最近点向量（比块中心精确得多，能锐利分辨阶梯与崖面）
					double nearX = MathHelper.clamp_double(cx, bx, bx + 1.0D);
					double nearY = MathHelper.clamp_double(cy, by, by + 1.0D);
					double nearZ = MathHelper.clamp_double(cz, bz, bz + 1.0D);
					double dx = cx - nearX;
					double dy = cy - nearY;
					double dz = cz - nearZ;
					double distSq = dx * dx + dy * dy + dz * dz;
					if(distSq > 1.75D * 1.75D) continue;
					if(distSq < 1e-6D) {
						dx = cx - (bx + 0.5D);
						dy = cy - (by + 0.5D);
						dz = cz - (bz + 0.5D);
						distSq = Math.max(0.01D, dx * dx + dy * dy + dz * dz);
					}
					double dist = Math.sqrt(distSq);
					// 距离越近权重按 1 / (d^2 + 0.08)^2 急剧放大，确保脚下与紧贴岩壁起主导作用
					double inv = 1.0D / (distSq + 0.08D);
					double w = inv * inv;
					// 忽略头顶/屋檐下侧方块，彻底杜绝爬到屋顶棱角时被吸成倒挂翻滚
					if(dy < -0.05D) continue;
					sumX += (dx / dist) * w;
					sumY += (dy / dist) * w;
					sumZ += (dz / dist) * w;
					totalW += w;
				}
			}
		}

		boolean hasSurface = (totalW > 0.05D) && (this.detachGraceTicks <= 0);
		// 脚踏非整块地面（如钢格栅、半砖、玻璃、平台等）时若已着地，兜底视为水平可行走表面，绝不原地瘫痪发呆
		if(!hasSurface && this.onGround && this.detachGraceTicks <= 0) {
			hasSurface = true;
			sumX = 0.0D;
			sumY = 1.0D;
			sumZ = 0.0D;
			totalW = 1.0D;
		}
		if(isLunging()) {
			this.lungeTicks++;
			if(this.onGround || this.isCollidedHorizontally || this.lungeTicks >= 26
					|| (hasSurface && this.motionY < 0.05D && this.detachGraceTicks <= 0)) {
				setFlag(FLAG_LUNGING, false);
				this.lungeTicks = 0;
			} else {
				hasSurface = false;
			}
		} else {
			this.lungeTicks = 0;
		}

		setFlag(FLAG_ATTACHED, hasSurface);

		if(hasSurface) {
			double sLen = Math.sqrt(sumX * sumX + sumY * sumY + sumZ * sumZ);
			if(sLen > 1e-5D) {
				double tnx = sumX / sLen;
				double tny = sumY / sLen;
				double tnz = sumZ / sLen;
				// 限制最大倾角在 89° 内（tny >= 0.02），可稳贴 90° 绝壁但绝不翻成倒挂/头朝下翻跟头
				if(tny < 0.02D) {
					tny = 0.02D;
					double hl = Math.sqrt(tnx * tnx + tnz * tnz);
					if(hl > 1e-4D) {
						double s = Math.sqrt(1.0D - tny * tny) / hl;
						tnx *= s; tnz *= s;
					} else {
						tnx = 0.0D; tny = 1.0D; tnz = 0.0D;
					}
				}
				double normRate = (target != null) ? 0.30D : 0.22D;
				this.srvNormX += (tnx - this.srvNormX) * normRate;
				this.srvNormY += (tny - this.srvNormY) * normRate;
				this.srvNormZ += (tnz - this.srvNormZ) * normRate;
				double nl = Math.sqrt(this.srvNormX * this.srvNormX + this.srvNormY * this.srvNormY + this.srvNormZ * this.srvNormZ);
				if(nl > 1e-5D) {
					this.srvNormX /= nl; this.srvNormY /= nl; this.srvNormZ /= nl;
				}
			}
		} else {
			relaxNormalToUp();
		}

		// 统计位移停滞计数，取代原先“贴墙 isCollidedHorizontally 就每 8 tick 乱换方向”的抽搐逻辑
		double stepMoved = Math.sqrt(
				(this.posX - this.prevPosX) * (this.posX - this.prevPosX)
				+ (this.posY - this.prevPosY) * (this.posY - this.prevPosY)
				+ (this.posZ - this.prevPosZ) * (this.posZ - this.prevPosZ));
		if(target == null && this.wanderPauseTimer <= 0 && stepMoved < 0.035D) {
			this.stuckTicks++;
		} else {
			this.stuckTicks = 0;
		}

		// 2. 计算期望 3D 移动方向并投影到当前表面切平面（机动性翻倍 ×2.0）
		double desX = 0.0D, desY = 0.0D, desZ = 0.0D;
		double speed = isEnraged() ? 0.50D : 0.39D;
		boolean wantMove = false;
		boolean wantFace = false;

		if(target != null) {
			double dx = target.posX - cx;
			double dy = (target.posY + target.height * 0.45D) - cy;
			double dz = target.posZ - cz;
			double distSq = dx * dx + dy * dy + dz * dz;
			double dist = Math.sqrt(Math.max(1e-6D, distSq));
			desX = dx / dist;
			desY = dy / dist;
			desZ = dz / dist;
			wantFace = true;

			// 近身撕咬判定：必须用嘴（躯干正前方 F）正对目标且口器进入咬合距离才可发动攻击
			boolean inBiteArc = canMouthBiteTarget(target);
			if(this.meleeCooldown <= 0 && inBiteArc) {
				this.attackEntityAsMob(target);
			}

			if(distSq > 1.75D || !inBiteArc) {
				wantMove = true;
			}
		} else {
			// 无目标：在欧罗巴丘陵、玄武岩绝壁与岩脊上自然巡爬与停驻张望
			if(this.wanderPauseTimer > 0) {
				this.wanderPauseTimer--;
				wantMove = false;
			} else {
				if(this.wanderTimer > 0) this.wanderTimer--;
				if(this.wanderTimer <= 0 || this.stuckTicks >= 16) {
					this.stuckTicks = 0;
					if(this.rand.nextInt(100) < 28 && this.wanderTimer <= 0) {
						this.wanderPauseTimer = 25 + this.rand.nextInt(45);
						this.wanderTimer = 50 + this.rand.nextInt(60);
					} else {
						pickNewWanderDirection();
					}
				}
				desX = this.wanderDirX;
				desY = this.wanderDirY;
				desZ = this.wanderDirZ;
				speed *= 0.58D;
				wantMove = true;
				wantFace = true;
			}
		}

		if(hasSurface) {
			double tx = 0.0D, ty = 0.0D, tz = 0.0D;
			if(wantFace) {
				// 投影期望方向到垂直于 N 的切平面
				double dotDN = desX * this.srvNormX + desY * this.srvNormY + desZ * this.srvNormZ;
				tx = desX - dotDN * this.srvNormX;
				ty = desY - dotDN * this.srvNormY;
				tz = desZ - dotDN * this.srvNormZ;
				double tLen = Math.sqrt(tx * tx + ty * ty + tz * tz);
				if(tLen > 0.08D) {
					tx /= tLen; ty /= tLen; tz /= tLen;
				} else {
					// 目标几乎垂直于当前表面（在墙背面）：优先保持沿当前前向继续翻越，避免原地 180° 抖动
					tx = this.srvFwdX; ty = this.srvFwdY; tz = this.srvFwdZ;
				}

				// 仅在平地（srvNormY > 0.75）撞到前方立墙时补充向上爬墙分量；已在崖壁/棱角上时绝不强行反转 ty！
				if(wantMove && this.srvNormY > 0.75D && this.isCollidedHorizontally && ty < 0.35D) {
					ty = Math.min(0.82D, ty + 0.52D);
					double tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
					if(tl > 1e-4D) { tx /= tl; ty /= tl; tz /= tl; }
				}

				// 限角速率平滑转向（追敌 24°/tick 极快甩头对嘴，巡逻 10°/tick 沉稳不打转）
				double maxTurnRad = (target != null) ? 0.42D : 0.175D;
				slewServerForward(tx, ty, tz, maxTurnRad);
			} else {
				// 停驻时保持 F 严格正交于 N
				orthonormalizeServerForward();
			}

			// 施加表面切向速度 + 沿 -N 的表面吸附力：
			// 跨过屋顶 90° 凸棱角（0.22 < srvNormY < 0.78）时降低吸附力，让切向速度顺畅带离棱角，绝不卡死在屋檐角打转！
			boolean onConvexCorner = (this.srvNormY > 0.22D && this.srvNormY < 0.78D);
			double adhesion = !wantMove ? 0.08D : (onConvexCorner ? 0.055D : 0.125D);
			double moveSpeed = wantMove ? speed : 0.0D;
			double targetVX = (wantMove ? this.srvFwdX * moveSpeed : 0.0D) - this.srvNormX * adhesion;
			double targetVY = (wantMove ? this.srvFwdY * moveSpeed : 0.0D) - this.srvNormY * adhesion;
			double targetVZ = (wantMove ? this.srvFwdZ * moveSpeed : 0.0D) - this.srvNormZ * adhesion;

			this.motionX += (targetVX - this.motionX) * 0.56D;
			this.motionY += (targetVY - this.motionY) * 0.56D;
			this.motionZ += (targetVZ - this.motionZ) * 0.56D;
			this.savedSurfaceVelY = this.motionY;
			this.hasSavedSurfaceVelY = true;
		} else {
			this.hasSavedSurfaceVelY = false;
			if(wantFace && target != null) {
				slewServerForward(desX, 0.0D, desZ, 0.38D);
			} else {
				orthonormalizeServerForward();
			}
		}

		// 同步实体基础朝向供视线/音效/头部追踪使用
		double horiz = Math.sqrt(this.srvFwdX * this.srvFwdX + this.srvFwdZ * this.srvFwdZ);
		if(horiz > 0.12D) {
			float bodyYaw = (float) (Math.atan2(this.srvFwdZ, this.srvFwdX) * (180.0D / Math.PI)) - 90.0F;
			this.rotationYaw = bodyYaw;
			this.renderYawOffset = bodyYaw;
		}
		if(target != null) {
			double tdx = target.posX - cx;
			double tdy = (target.posY + target.getEyeHeight()) - (cy + 0.2D);
			double tdz = target.posZ - cz;
			double th = Math.sqrt(tdx * tdx + tdz * tdz);
			this.rotationYawHead = (float) (Math.atan2(tdz, tdx) * (180.0D / Math.PI)) - 90.0F;
			this.rotationPitch = (float) (-(Math.atan2(tdy, Math.max(0.01D, th)) * (180.0D / Math.PI)));
		} else {
			this.rotationYawHead = this.rotationYaw;
			this.rotationPitch = (float) (-(Math.atan2(this.srvFwdY, Math.max(0.1D, horiz)) * (180.0D / Math.PI)));
		}

		// 贴表面爬行脚步声
		double moved = Math.sqrt(
				(this.posX - this.prevPosX) * (this.posX - this.prevPosX)
				+ (this.posY - this.prevPosY) * (this.posY - this.prevPosY)
				+ (this.posZ - this.prevPosZ) * (this.posZ - this.prevPosZ));
		if(hasSurface && moved < 2.0D) {
			this.stepSoundAccum += moved;
			if(this.stepSoundAccum >= 1.15D) {
				this.stepSoundAccum = 0.0D;
				this.playSound("mob.spider.step", 0.34F, 0.56F + this.rand.nextFloat() * 0.10F);
			}
		}

		syncBasisToDataWatcher();
	}

	/** 水中游动与自动登岸逻辑：追击目标或寻找最近岸壁，碰到岸边/堤墙直接跃升爬出水面。 */
	private void tickWaterSwimming(EntityLivingBase target) {
		setFlag(FLAG_ATTACHED, false);
		setFlag(FLAG_LUNGING, false);
		relaxNormalToUp();

		double cx = this.posX;
		double cy = this.posY + this.height * 0.5D;
		double cz = this.posZ;
		double swimX = this.wanderDirX;
		double swimZ = this.wanderDirZ;

		if(target != null) {
			double dx = target.posX - cx;
			double dz = target.posZ - cz;
			double h = Math.sqrt(dx * dx + dz * dz);
			if(h > 0.1D) {
				swimX = dx / h;
				swimZ = dz / h;
			}
			// 水面近身同样必须嘴部正对目标才可咬击
			if(this.meleeCooldown <= 0 && canMouthBiteTarget(target)) {
				this.attackEntityAsMob(target);
			}
		} else {
			if(this.wanderTimer > 0) this.wanderTimer--;
			if(this.wanderTimer <= 0) {
				// 优先向 8 格内最近的实心岸边/堤墙游去，避免长时间漂在海中
				if(!pickShoreDirection()) {
					pickNewWanderDirection();
				}
			}
			swimX = this.wanderDirX;
			swimZ = this.wanderDirZ;
		}

		double hLen = Math.sqrt(swimX * swimX + swimZ * swimZ);
		if(hLen > 1e-4D) {
			swimX /= hLen;
			swimZ /= hLen;
			slewServerForward(swimX, 0.0D, swimZ, 0.44D);
			double accel = (target != null ? (isEnraged() ? 0.140D : 0.110D) : 0.088D);
			this.motionX += this.srvFwdX * accel;
			this.motionZ += this.srvFwdZ * accel;
		}

		// 触及岸边或海中堤墙时猛蹬出水，顺利转入 3D 表面爬墙/登岸
		if(this.isCollidedHorizontally) {
			this.motionY = Math.max(this.motionY, 0.44D);
			this.motionX += this.srvFwdX * 0.14D;
			this.motionZ += this.srvFwdZ * 0.14D;
		}

		float bodyYaw = (float) (Math.atan2(this.srvFwdZ, this.srvFwdX) * (180.0D / Math.PI)) - 90.0F;
		this.rotationYaw = bodyYaw;
		this.renderYawOffset = bodyYaw;
		if(target != null) {
			double tdx = target.posX - cx;
			double tdy = (target.posY + target.getEyeHeight()) - (cy + 0.2D);
			double tdz = target.posZ - cz;
			double th = Math.sqrt(tdx * tdx + tdz * tdz);
			this.rotationYawHead = (float) (Math.atan2(tdz, tdx) * (180.0D / Math.PI)) - 90.0F;
			this.rotationPitch = (float) (-(Math.atan2(tdy, Math.max(0.01D, th)) * (180.0D / Math.PI)));
		} else {
			this.rotationYawHead = bodyYaw;
			this.rotationPitch = 0.0F;
		}

		syncBasisToDataWatcher();
	}

	/** 扫描 8 个方向 10 格内最近的实心岸体/堤墙，引导落海酸蛛主动游向岸边。 */
	private boolean pickShoreDirection() {
		int baseY = MathHelper.floor_double(this.posY + 0.5D);
		int bestDist = 999;
		double bestX = 0.0D, bestZ = 0.0D;
		for(int dir = 0; dir < 8; dir++) {
			double ang = dir * (Math.PI * 0.25D);
			double dx = Math.cos(ang);
			double dz = Math.sin(ang);
			for(int step = 2; step <= 10; step++) {
				int bx = MathHelper.floor_double(this.posX + dx * step);
				int bz = MathHelper.floor_double(this.posZ + dz * step);
				if(isClimbableBlock(bx, baseY, bz) || isClimbableBlock(bx, baseY + 1, bz)) {
					if(step < bestDist) {
						bestDist = step;
						bestX = dx;
						bestZ = dz;
					}
					break;
				}
			}
		}
		if(bestDist < 999) {
			this.wanderDirX = bestX;
			this.wanderDirY = 0.0D;
			this.wanderDirZ = bestZ;
			this.wanderTimer = 35;
			return true;
		}
		return false;
	}

	private void pickNewWanderDirection() {
		this.wanderTimer = 55 + this.rand.nextInt(65);
		double baseAng = Math.atan2(this.srvFwdZ, this.srvFwdX);
		double ang = baseAng + (this.rand.nextDouble() - 0.5D) * 1.9D;
		double dy = (this.rand.nextDouble() - 0.5D) * 0.36D;
		// 离地太高时偏向水平或缓降
		if(this.posY > 115.0D && dy > 0.0D) dy = -Math.abs(dy);
		double cosP = Math.sqrt(Math.max(0.25D, 1.0D - dy * dy));
		this.wanderDirX = Math.cos(ang) * cosP;
		this.wanderDirY = dy;
		this.wanderDirZ = Math.sin(ang) * cosP;
	}

	private void relaxNormalToUp() {
		this.srvNormX += (0.0D - this.srvNormX) * 0.20D;
		this.srvNormY += (1.0D - this.srvNormY) * 0.20D;
		this.srvNormZ += (0.0D - this.srvNormZ) * 0.20D;
		double nl = Math.sqrt(this.srvNormX * this.srvNormX + this.srvNormY * this.srvNormY + this.srvNormZ * this.srvNormZ);
		if(nl > 1e-5D) {
			this.srvNormX /= nl; this.srvNormY /= nl; this.srvNormZ /= nl;
		}
	}

	/** 在当前表面切平面内按严格上限角速度（弧度/tick）将 F 旋转向目标切向 T，彻底杜绝急转甩尾与 180° 陀螺打转。 */
	private void slewServerForward(double tx, double ty, double tz, double maxAngleRad) {
		orthonormalizeServerForward();
		// 先将 T 投影到当前表面切平面并归一化
		double dotTN = tx * this.srvNormX + ty * this.srvNormY + tz * this.srvNormZ;
		tx -= dotTN * this.srvNormX;
		ty -= dotTN * this.srvNormY;
		tz -= dotTN * this.srvNormZ;
		double tLen = Math.sqrt(tx * tx + ty * ty + tz * tz);
		if(tLen < 1e-5D) return;
		tx /= tLen; ty /= tLen; tz /= tLen;

		// 右手系右向量 R = F × N
		double rx = this.srvFwdY * this.srvNormZ - this.srvFwdZ * this.srvNormY;
		double ry = this.srvFwdZ * this.srvNormX - this.srvFwdX * this.srvNormZ;
		double rz = this.srvFwdX * this.srvNormY - this.srvFwdY * this.srvNormX;

		double cosA = MathHelper.clamp_double(this.srvFwdX * tx + this.srvFwdY * ty + this.srvFwdZ * tz, -1.0D, 1.0D);
		double sinA = rx * tx + ry * ty + rz * tz;
		double angle = Math.atan2(sinA, cosA);
		double step = MathHelper.clamp_double(angle, -maxAngleRad, maxAngleRad);

		double c = Math.cos(step);
		double s = Math.sin(step);
		double nfx = this.srvFwdX * c + rx * s;
		double nfy = this.srvFwdY * c + ry * s;
		double nfz = this.srvFwdZ * c + rz * s;
		this.srvFwdX = nfx;
		this.srvFwdY = nfy;
		this.srvFwdZ = nfz;
		orthonormalizeServerForward();
	}

	private void orthonormalizeServerForward() {
		double dot = this.srvFwdX * this.srvNormX + this.srvFwdY * this.srvNormY + this.srvFwdZ * this.srvNormZ;
		this.srvFwdX -= dot * this.srvNormX;
		this.srvFwdY -= dot * this.srvNormY;
		this.srvFwdZ -= dot * this.srvNormZ;
		double fl = Math.sqrt(this.srvFwdX * this.srvFwdX + this.srvFwdY * this.srvFwdY + this.srvFwdZ * this.srvFwdZ);
		if(fl > 1e-5D) {
			this.srvFwdX /= fl; this.srvFwdY /= fl; this.srvFwdZ /= fl;
		} else {
			if(Math.abs(this.srvNormY) < 0.9D) {
				this.srvFwdX = -this.srvNormZ; this.srvFwdY = 0.0D; this.srvFwdZ = this.srvNormX;
			} else {
				this.srvFwdX = 0.0D; this.srvFwdY = -this.srvNormZ; this.srvFwdZ = this.srvNormY;
			}
			fl = Math.sqrt(this.srvFwdX * this.srvFwdX + this.srvFwdY * this.srvFwdY + this.srvFwdZ * this.srvFwdZ);
			this.srvFwdX /= fl; this.srvFwdY /= fl; this.srvFwdZ /= fl;
		}
	}

	private void syncBasisToDataWatcher() {
		this.dataWatcher.updateObject(DW_NORM_X, Float.valueOf((float) this.srvNormX));
		this.dataWatcher.updateObject(DW_NORM_Y, Float.valueOf((float) this.srvNormY));
		this.dataWatcher.updateObject(DW_NORM_Z, Float.valueOf((float) this.srvNormZ));
		this.dataWatcher.updateObject(DW_FWD_X, Float.valueOf((float) this.srvFwdX));
		this.dataWatcher.updateObject(DW_FWD_Y, Float.valueOf((float) this.srvFwdY));
		this.dataWatcher.updateObject(DW_FWD_Z, Float.valueOf((float) this.srvFwdZ));
	}

	private boolean isClimbableBlock(int x, int y, int z) {
		if(y < 0 || y > 255 || !this.worldObj.blockExists(x, y, z)) return false;
		Block block = this.worldObj.getBlock(x, y, z);
		if(block == null || !block.getMaterial().blocksMovement() || block.getMaterial().isLiquid()) {
			return false;
		}
		if(block.renderAsNormalBlock()) return true;
		// 兼容钢格栅、玻璃、半砖、楼梯等有实心碰撞体积的建筑方块，避免酸蛛踩上格栅/甲板后丧失表面附着而原地停摆
		return block.getCollisionBoundingBoxFromPool(this.worldObj, x, y, z) != null;
	}

	// =========================================================================
	// 客户端：平滑 3D 正交基 + 独立头/腹探岩 + 8 足真实世界坐标步进 IK 引擎
	// =========================================================================

	private void updateClientBasisAndProceduralLegs() {
		double tnx = this.dataWatcher.getWatchableObjectFloat(DW_NORM_X);
		double tny = this.dataWatcher.getWatchableObjectFloat(DW_NORM_Y);
		double tnz = this.dataWatcher.getWatchableObjectFloat(DW_NORM_Z);
		double tfx = this.dataWatcher.getWatchableObjectFloat(DW_FWD_X);
		double tfy = this.dataWatcher.getWatchableObjectFloat(DW_FWD_Y);
		double tfz = this.dataWatcher.getWatchableObjectFloat(DW_FWD_Z);

		if(this.deathTime > 0 || this.getHealth() <= 0.0F) {
			tnx = 0.0D; tny = 1.0D; tnz = 0.0D;
		}

		if(!this.clientBasisInit) {
			this.clientBasisInit = true;
			this.cliNormX = this.prevCliNormX = tnx;
			this.cliNormY = this.prevCliNormY = tny;
			this.cliNormZ = this.prevCliNormZ = tnz;
			this.cliFwdX = this.prevCliFwdX = tfx;
			this.cliFwdY = this.prevCliFwdY = tfy;
			this.cliFwdZ = this.prevCliFwdZ = tfz;
		} else {
			this.prevCliNormX = this.cliNormX;
			this.prevCliNormY = this.cliNormY;
			this.prevCliNormZ = this.cliNormZ;
			this.prevCliFwdX = this.cliFwdX;
			this.prevCliFwdY = this.cliFwdY;
			this.prevCliFwdZ = this.cliFwdZ;

			this.cliNormX += (tnx - this.cliNormX) * 0.36D;
			this.cliNormY += (tny - this.cliNormY) * 0.36D;
			this.cliNormZ += (tnz - this.cliNormZ) * 0.36D;
			double nl = Math.sqrt(this.cliNormX * this.cliNormX + this.cliNormY * this.cliNormY + this.cliNormZ * this.cliNormZ);
			if(nl > 1e-5D) { this.cliNormX /= nl; this.cliNormY /= nl; this.cliNormZ /= nl; }

			this.cliFwdX += (tfx - this.cliFwdX) * 0.36D;
			this.cliFwdY += (tfy - this.cliFwdY) * 0.36D;
			this.cliFwdZ += (tfz - this.cliFwdZ) * 0.36D;
			double fl = Math.sqrt(this.cliFwdX * this.cliFwdX + this.cliFwdY * this.cliFwdY + this.cliFwdZ * this.cliFwdZ);
			if(fl > 1e-5D) { this.cliFwdX /= fl; this.cliFwdY /= fl; this.cliFwdZ /= fl; }
		}

		double[] basis = new double[9];
		getInterpolatedBasis(1.0F, basis);
		double rx = basis[0], ry = basis[1], rz = basis[2];
		double ux = basis[3], uy = basis[4], uz = basis[5];
		double fx = basis[6], fy = basis[7], fz = basis[8];

		double pivotY = this.height * 0.5D; // 0.825 格
		double cx = this.posX;
		double cy = this.posY + pivotY;
		double cz = this.posZ;

		// 1. 头部与腹部体节各自独立沿表面法线探测前方/后方岩面凹凸
		this.prevSegHeadPitchOffset = this.segHeadPitchOffset;
		this.prevSegAbdPitchOffset = this.segAbdPitchOffset;

		double headOff = probeSurfaceAlongNormal(
				cx + fx * 1.15D, cy + fy * 1.15D, cz + fz * 1.15D,
				ux, uy, uz, 0.80D, 1.95D, pivotY);
		float targetHeadOff = Double.isNaN(headOff) ? 0.0F
				: MathHelper.clamp_float(-(float) Math.atan2(headOff, 1.25D), -0.45F, 0.32F);
		this.segHeadPitchOffset += (targetHeadOff - this.segHeadPitchOffset) * 0.32F;

		double abdOff = probeSurfaceAlongNormal(
				cx - fx * 1.20D, cy - fy * 1.20D, cz - fz * 1.20D,
				ux, uy, uz, 0.80D, 1.95D, pivotY);
		float targetAbdOff = Double.isNaN(abdOff) ? 0.0F
				: MathHelper.clamp_float((float) Math.atan2(abdOff, 1.35D), -0.36F, 0.48F);
		this.segAbdPitchOffset += (targetAbdOff - this.segAbdPitchOffset) * 0.30F;

		// 2. 8 条蛛足真实世界坐标步进 IK（每条腿独立寻足、钉地推进、交替跨步）
		double vx = this.posX - this.prevPosX;
		double vy = this.posY - this.prevPosY;
		double vz = this.posZ - this.prevPosZ;
		double moved = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if(moved > 2.5D) {
			// 传送或首次加载：重置所有落足点
			this.legsInitialized = false;
			vx = vy = vz = 0.0D;
			moved = 0.0D;
		}
		// 预测落足前探量（适配 2 倍高速奔爬，迈步更干脆不滑冰）
		double leadX = MathHelper.clamp_double(vx * 2.4D, -0.82D, 0.82D);
		double leadY = MathHelper.clamp_double(vy * 2.4D, -0.82D, 0.82D);
		double leadZ = MathHelper.clamp_double(vz * 2.4D, -0.82D, 0.82D);

		// 统计两组交替步态当前是否有腿在空中（保证任何时刻至少 4 条对角腿牢牢抓岩）
		boolean groupAStepping = false;
		boolean groupBStepping = false;
		for(int k = 0; k < 8; k++) {
			if(this.stepProgress[k] < 0.99F) {
				if(isLegGroupA(k)) groupAStepping = true;
				else groupBStepping = true;
			}
		}

		double hipUpFromPivot = ((24.0D - 9.5D) * 0.0625D) - pivotY; // +0.08125 格
		boolean attached = isAttachedToSurface() && this.deathTime <= 0;
		float stepRate = isEnraged() ? 0.56F : 0.46F;
		double[] idealOut = new double[3];

		for(int sideIdx = 0; sideIdx < 2; sideIdx++) {
			float side = (sideIdx == 0) ? 1.0F : -1.0F; // 0=左侧(-R), 1=右侧(+R)
			for(int i = 0; i < 4; i++) {
				int k = sideIdx * 4 + i;
				this.prevFootWX[k] = this.footWX[k];
				this.prevFootWY[k] = this.footWY[k];
				this.prevFootWZ[k] = this.footWZ[k];

				// 髋关节世界坐标
				double rightOff = (-side * LEG_X_OFF_SHARED[i]) * 0.0625D;
				double fwdOff = (-(LEG_Z_OFF_SHARED[i] - 3.0D)) * 0.0625D;
				double hx = cx + rx * rightOff + ux * hipUpFromPivot + fx * fwdOff;
				double hy = cy + ry * rightOff + uy * hipUpFromPivot + fy * fwdOff;
				double hz = cz + rz * rightOff + uz * hipUpFromPivot + fz * fwdOff;

				// 腿在表面平面内的理想径向方向
				float yaw = LEG_BASE_YAW_SHARED[i];
				double cY = Math.cos(yaw);
				double sY = Math.sin(yaw);
				double radX = rx * (-side * cY) + fx * sY;
				double radY = ry * (-side * cY) + fy * sY;
				double radZ = rz * (-side * cY) + fz * sY;

				boolean foundRock = findBestLegFoothold(
						hx, hy, hz, radX, radY, radZ, ux, uy, uz,
						leadX, leadY, leadZ, attached, idealOut);
				this.legHasFoothold[k] = foundRock;

				if(!this.legsInitialized) {
					this.footWX[k] = this.prevFootWX[k] = idealOut[0];
					this.footWY[k] = this.prevFootWY[k] = idealOut[1];
					this.footWZ[k] = this.prevFootWZ[k] = idealOut[2];
					this.stepStartX[k] = this.stepEndX[k] = idealOut[0];
					this.stepStartY[k] = this.stepEndY[k] = idealOut[1];
					this.stepStartZ[k] = this.stepEndZ[k] = idealOut[2];
					this.stepProgress[k] = 1.0F;
					continue;
				}

				if(!attached) {
					// 水中主动划水：8 足按交替节律前后划动；空中跃起则柔顺收拢探空
					if(this.isInWater() || this.handleLavaMovement()) {
						float swimPhase = this.ticksExisted * 0.56F
								+ (isLegGroupA(k) ? 0.0F : (float) Math.PI)
								+ i * 0.42F;
						double paddleFwd = Math.sin(swimPhase) * 0.46D;
						double paddleUp  = Math.cos(swimPhase) * 0.24D;
						double tx = hx + radX * 1.05D + fx * paddleFwd - ux * (0.98D - paddleUp);
						double ty = hy + radY * 1.05D + fy * paddleFwd - uy * (0.98D - paddleUp);
						double tz = hz + radZ * 1.05D + fz * paddleFwd - uz * (0.98D - paddleUp);
						this.footWX[k] += (tx - this.footWX[k]) * 0.42D;
						this.footWY[k] += (ty - this.footWY[k]) * 0.42D;
						this.footWZ[k] += (tz - this.footWZ[k]) * 0.42D;
					} else {
						this.footWX[k] += (idealOut[0] - this.footWX[k]) * 0.35D;
						this.footWY[k] += (idealOut[1] - this.footWY[k]) * 0.35D;
						this.footWZ[k] += (idealOut[2] - this.footWZ[k]) * 0.35D;
					}
					this.stepProgress[k] = 1.0F;
					continue;
				}

				if(this.stepProgress[k] < 1.0F) {
					// 正在迈步：沿表面法线 U 划出利落拱弧，落向最新探测到的真实石块
					if(foundRock) {
						this.stepEndX[k] += (idealOut[0] - this.stepEndX[k]) * 0.40D;
						this.stepEndY[k] += (idealOut[1] - this.stepEndY[k]) * 0.40D;
						this.stepEndZ[k] += (idealOut[2] - this.stepEndZ[k]) * 0.40D;
					}
					this.stepProgress[k] = Math.min(1.0F, this.stepProgress[k] + stepRate);
					float t = this.stepProgress[k];
					float smooth = t * t * (3.0F - 2.0F * t);
					double arcLift = Math.sin(t * Math.PI) * 0.44D;
					this.footWX[k] = this.stepStartX[k] + (this.stepEndX[k] - this.stepStartX[k]) * smooth + ux * arcLift;
					this.footWY[k] = this.stepStartY[k] + (this.stepEndY[k] - this.stepStartY[k]) * smooth + uy * arcLift;
					this.footWZ[k] = this.stepStartZ[k] + (this.stepEndZ[k] - this.stepStartZ[k]) * smooth + uz * arcLift;
				} else {
					// 已着岩钉死状态：仅当脚被拉远超过步幅阈值（且对侧组稳稳抓岩）时才抬爪迈出下一步
					double ddx = idealOut[0] - this.footWX[k];
					double ddy = idealOut[1] - this.footWY[k];
					double ddz = idealOut[2] - this.footWZ[k];
					double stretchSq = ddx * ddx + ddy * ddy + ddz * ddz;

					// 同时检查爪尖到髋关节物理极限，防止身体急转时腿被拉脱臼
					double hdx = this.footWX[k] - hx;
					double hdy = this.footWY[k] - hy;
					double hdz = this.footWZ[k] - hz;
					double hipDistSq = hdx * hdx + hdy * hdy + hdz * hdz;

					boolean otherGroupBusy = isLegGroupA(k) ? groupBStepping : groupAStepping;
					boolean normalTrigger = (!otherGroupBusy) && stretchSq > (0.68D * 0.68D);
					boolean urgentTrigger = stretchSq > (1.35D * 1.35D) || hipDistSq > (2.15D * 2.15D) || hipDistSq < (0.55D * 0.55D);

					if(normalTrigger || urgentTrigger) {
						this.stepStartX[k] = this.footWX[k];
						this.stepStartY[k] = this.footWY[k];
						this.stepStartZ[k] = this.footWZ[k];
						this.stepEndX[k] = idealOut[0];
						this.stepEndY[k] = idealOut[1];
						this.stepEndZ[k] = idealOut[2];
						this.stepProgress[k] = 0.0F;
						if(isLegGroupA(k)) groupAStepping = true;
						else groupBStepping = true;
					}
				}
			}
		}
		this.legsInitialized = true;
	}

	private static boolean isLegGroupA(int k) {
		int side = k / 4;
		int idx = k % 4;
		return ((idx & 1) == 0) == (side == 0);
	}

	/**
	 * 3 级真实岩面寻足射线：
	 * <ol>
	 *   <li>标准步幅（1.15 格）沿 -U 探测表面；</li>
	 *   <li>若悬空或起点陷入紧邻凸岩，收爪至 0.68 格抓紧崖缘/岩壁；</li>
	 *   <li>若仍悬空（身探绝壁之外），从外侧斜向躯干内下方反打一条“崖壁回抓射线”，直接扣住脚下竖直岩面！</li>
	 * </ol>
	 */
	private boolean findBestLegFoothold(double hx, double hy, double hz,
			double radX, double radY, double radZ, double ux, double uy, double uz,
			double leadX, double leadY, double leadZ, boolean attached, double[] out) {
		if(attached) {
			// 第 1 级：标准步幅 1.15 格（带前进预判偏移）
			double p1x = hx + radX * 1.15D + leadX;
			double p1y = hy + radY * 1.15D + leadY;
			double p1z = hz + radZ * 1.15D + leadZ;
			MovingObjectPosition hit = raycastSurface(p1x, p1y, p1z, ux, uy, uz, 0.90D, 1.85D);
			if(hit != null && hit.hitVec != null && !isHitTooCloseToTop(hit, p1x, p1y, p1z, ux, uy, uz, 0.72D)) {
				out[0] = hit.hitVec.xCoord;
				out[1] = hit.hitVec.yCoord;
				out[2] = hit.hitVec.zCoord;
				return true;
			}

			// 第 2 级：收爪 0.68 格抓紧崖缘或紧贴凸岩
			double p2x = hx + radX * 0.68D + leadX * 0.5D;
			double p2y = hy + radY * 0.68D + leadY * 0.5D;
			double p2z = hz + radZ * 0.68D + leadZ * 0.5D;
			hit = raycastSurface(p2x, p2y, p2z, ux, uy, uz, 0.80D, 1.90D);
			if(hit != null && hit.hitVec != null) {
				out[0] = hit.hitVec.xCoord;
				out[1] = hit.hitVec.yCoord;
				out[2] = hit.hitVec.zCoord;
				return true;
			}

			// 第 3 级：崖壁回抓射线（从悬空外侧斜向内下方扫向山体侧壁，让探出崖边的腿卷下去扣住山体！）
			Vec3 s3 = Vec3.createVectorHelper(
					hx + radX * 1.10D - ux * 0.55D,
					hy + radY * 1.10D - uy * 0.55D,
					hz + radZ * 1.10D - uz * 0.55D);
			Vec3 e3 = Vec3.createVectorHelper(
					hx - radX * 0.25D - ux * 1.45D,
					hy - radY * 0.25D - uy * 1.45D,
					hz - radZ * 0.25D - uz * 1.45D);
			hit = this.worldObj.func_147447_a(s3, e3, false, true, false);
			if(hit != null && hit.hitVec != null) {
				out[0] = hit.hitVec.xCoord;
				out[1] = hit.hitVec.yCoord;
				out[2] = hit.hitVec.zCoord;
				return true;
			}
		}

		// 彻底悬空/飞扑兜底：自然微收下垂探空，拒绝海星僵直外张
		out[0] = hx + radX * 0.92D - ux * 1.15D;
		out[1] = hy + radY * 0.92D - uy * 1.15D;
		out[2] = hz + radZ * 0.92D - uz * 1.15D;
		return false;
	}

	private MovingObjectPosition raycastSurface(double ox, double oy, double oz,
			double ux, double uy, double uz, double above, double below) {
		Vec3 s = Vec3.createVectorHelper(ox + ux * above, oy + uy * above, oz + uz * above);
		Vec3 e = Vec3.createVectorHelper(ox - ux * below, oy - uy * below, oz - uz * below);
		return this.worldObj.func_147447_a(s, e, false, true, false);
	}

	private static boolean isHitTooCloseToTop(MovingObjectPosition hit, double ox, double oy, double oz,
			double ux, double uy, double uz, double limit) {
		double up = (hit.hitVec.xCoord - ox) * ux + (hit.hitVec.yCoord - oy) * uy + (hit.hitVec.zCoord - oz) * uz;
		return up > limit;
	}

	private double probeSurfaceAlongNormal(double ox, double oy, double oz,
			double ux, double uy, double uz, double above, double below, double pivotY) {
		MovingObjectPosition hit = raycastSurface(ox, oy, oz, ux, uy, uz, above, below);
		if(hit == null || hit.hitVec == null) return Double.NaN;
		double up = (hit.hitVec.xCoord - ox) * ux + (hit.hitVec.yCoord - oy) * uy + (hit.hitVec.zCoord - oz) * uz;
		return up + pivotY;
	}

	// =========================================================================
	// 战斗技能：嘴部正对咬合判定、高位/崖壁猛扑、半血狂暴断棘（无远程攻击）
	// =========================================================================

	/**
	 * 严格口器朝向校验：要求目标位于蜘蛛嘴部正前方窄扇区（切平面夹角 ≤ 28°，三维夹角 ≤ 45°）且在口器咬合范围内，
	 * 禁止侧面或背身凭碰撞箱蹭咬玩家。
	 */
	private boolean canMouthBiteTarget(EntityLivingBase target) {
		if(target == null || !target.isEntityAlive() || !this.canEntityBeSeen(target)) return false;
		double cx = this.posX;
		double cy = this.posY + this.height * 0.5D;
		double cz = this.posZ;
		double tx = target.posX;
		double ty = target.posY + target.height * 0.5D;
		double tz = target.posZ;

		double dx = tx - cx;
		double dy = ty - cy;
		double dz = tz - cz;
		double distSq = dx * dx + dy * dy + dz * dz;
		if(distSq > 4.41D) return false;

		// 检查从口器前端（沿 F 偏移 0.90 格）到目标的贴身咬合距离（1.30 格）
		double mouthX = cx + this.srvFwdX * 0.90D;
		double mouthY = cy + this.srvFwdY * 0.90D;
		double mouthZ = cz + this.srvFwdZ * 0.90D;
		double mdx = tx - mouthX;
		double mdy = ty - mouthY;
		double mdz = tz - mouthZ;
		if(mdx * mdx + mdy * mdy + mdz * mdz > 1.30D * 1.30D) return false;

		return isMouthAlignedWithTarget(dx, dy, dz, 0.80D, 0.55D);
	}

	/** 判断蜘蛛前向 F（口器朝向）是否正对目标向量 (dx, dy, dz)。 */
	private boolean isMouthAlignedWithTarget(double dx, double dy, double dz, double minTangentCos, double min3DCos) {
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if(dist < 0.05D) return true;
		double nx = dx / dist;
		double ny = dy / dist;
		double nz = dz / dist;

		double dot3D = this.srvFwdX * nx + this.srvFwdY * ny + this.srvFwdZ * nz;
		if(dot3D < min3DCos) return false;

		// 将目标向量投影到当前爬行表面切平面（垂直于 N），校验左右偏航角必须正对嘴部
		double dotN = nx * this.srvNormX + ny * this.srvNormY + nz * this.srvNormZ;
		double px = nx - dotN * this.srvNormX;
		double py = ny - dotN * this.srvNormY;
		double pz = nz - dotN * this.srvNormZ;
		double pLen = Math.sqrt(px * px + py * py + pz * pz);
		if(pLen < 0.15D) return dot3D >= minTangentCos;
		double dotTangent = (this.srvFwdX * px + this.srvFwdY * py + this.srvFwdZ * pz) / pLen;
		return dotTangent >= minTangentCos;
	}

	private void tickCombatSkills(EntityLivingBase target) {
		double distSq = this.getDistanceSqToEntity(target);
		boolean enraged = isEnraged();

		// 中近距离（4.0 ~ 8.0 格）正面猛扑（必须嘴部正对目标才扑击）
		if(this.pounceCooldown <= 0 && isAttachedToSurface() && distSq >= 16.0D && distSq <= 64.0D
				&& this.canEntityBeSeen(target)) {
			double dx = target.posX - this.posX;
			double dy = (target.posY + 0.5D) - (this.posY + this.height * 0.5D);
			double dz = target.posZ - this.posZ;
			if(!isMouthAlignedWithTarget(dx, dy, dz, 0.82D, 0.62D)) {
				return;
			}
			double horiz = Math.sqrt(dx * dx + dz * dz);
			if(horiz > 0.1D) {
				// 按目标水平距离自适应弹道初速，避免近距离一扑直接飞过头顶冲上高空
				double basePower = MathHelper.clamp_double(horiz / 7.5D, 0.52D, 0.88D);
				double power = enraged ? Math.min(1.02D, basePower * 1.12D) : basePower;
				double wallPush = (this.srvNormY < 0.70D) ? 0.18D : 0.0D;
				this.motionX = (dx / horiz) * power + this.srvNormX * wallPush;
				this.motionZ = (dz / horiz) * power + this.srvNormZ * wallPush;
				this.motionY = MathHelper.clamp_double(0.32D + dy * 0.05D, 0.24D, 0.44D);
				setFlag(FLAG_ATTACHED, false);
				setFlag(FLAG_LUNGING, true);
				this.hasSavedSurfaceVelY = false;
				this.lungeTicks = 0;
				this.detachGraceTicks = 6;
				this.pounceCooldown = enraged ? 42 : 60;
				this.worldObj.playSoundAtEntity(this, "mob.spider.say", 1.15F, 0.55F);
			}
		}
	}

	@SuppressWarnings("unchecked")
	private void triggerSpineBurstEnrage() {
		this.shedTriggered = true;
		setFlag(FLAG_ENRAGED, true);
		// 狂暴移速同步翻倍：0.39 -> 0.78
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.78D);
		this.getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(12.0D);

		this.worldObj.playSoundAtEntity(this, "mob.spider.death", 1.3F, 0.55F);
		this.worldObj.playSoundAtEntity(this, "mob.skeleton.hurt", 1.2F, 0.65F);

		if(ModItems.phosphor_bone_cluster != null) {
			this.entityDropItem(new ItemStack(ModItems.phosphor_bone_cluster, 1), 1.2F);
		}
		this.entityDropItem(new ItemStack(Items.dye, 2 + this.rand.nextInt(2), 15), 1.1F);

		List<EntityLivingBase> nearby = this.worldObj.getEntitiesWithinAABB(
				EntityLivingBase.class, this.boundingBox.expand(3.6D, 2.2D, 3.6D));
		if(nearby != null) {
			for(int i = 0; i < nearby.size(); i++) {
				EntityLivingBase v = nearby.get(i);
				if(v == null || v == this || !v.isEntityAlive()) continue;
				if(v instanceof EntityBoneSpider || v instanceof EntityFluoriteGolem
						|| v instanceof EntitySilicaWheel || v instanceof EntityAcidPitcher
						|| v instanceof EntityEuropaFish) continue;
				if(v instanceof EntityPlayer && ((EntityPlayer) v).capabilities.isCreativeMode) continue;
				v.attackEntityFrom(DamageSource.causeMobDamage(this), 6.0F);
				double kx = v.posX - this.posX;
				double kz = v.posZ - this.posZ;
				double kl = Math.sqrt(kx * kx + kz * kz);
				if(kl > 0.05D) {
					v.motionX += (kx / kl) * 0.65D;
					v.motionZ += (kz / kl) * 0.65D;
					v.motionY = Math.max(v.motionY, 0.35D);
				}
			}
		}
	}

	@Override
	public boolean attackEntityAsMob(Entity target) {
		boolean hit = super.attackEntityAsMob(target);
		if(hit) {
			this.meleeCooldown = isEnraged() ? 15 : 20;
			this.dataWatcher.updateObject(DW_BITE_TICKS, Byte.valueOf((byte) 12));
			if(target instanceof EntityLivingBase) {
				((EntityLivingBase) target).addPotionEffect(new PotionEffect(Potion.poison.id, 80, 0));
			}
			double dx = target.posX - this.posX;
			double dz = target.posZ - this.posZ;
			double d = Math.sqrt(dx * dx + dz * dz);
			if(d > 0.05D) {
				target.motionX += (dx / d) * 0.38D;
				target.motionZ += (dz / d) * 0.38D;
				target.motionY = Math.max(target.motionY, 0.22D);
			}
		}
		return hit;
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int loot = Math.max(0, lootingModifier);
		if(ModItems.phosphor_bone_cluster != null) {
			int clusters = 2 + this.rand.nextInt(3) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
			this.dropItem(ModItems.phosphor_bone_cluster, clusters);
		}
		int bones = 2 + this.rand.nextInt(3) + (loot > 0 ? this.rand.nextInt(loot + 1) : 0);
		this.dropItem(Items.bone, bones);
	}

	@Override
	protected String getLivingSound() {
		return "mob.spider.say";
	}

	@Override
	protected String getHurtSound() {
		return "mob.spider.say";
	}

	@Override
	protected String getDeathSound() {
		return "mob.spider.death";
	}

	@Override
	protected void func_145780_a(int x, int y, int z, Block block) {
		// 脚步声由 3D 表面爬行引擎统一控制，避免与平地判定重复发声
	}

	@Override
	protected float getSoundPitch() {
		return isEnraged() ? 0.62F : 0.52F;
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setBoolean("ShedTriggered", this.shedTriggered);
		nbt.setBoolean("Enraged", isEnraged());
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		this.shedTriggered = nbt.getBoolean("ShedTriggered");
		if(nbt.getBoolean("Enraged")) {
			setFlag(FLAG_ENRAGED, true);
			this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.78D);
			this.getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(12.0D);
		}
	}
}
