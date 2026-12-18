package com.makentmgreatagain.europa.entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.hbm.extprop.HbmLivingProps;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 欧罗巴失联原生水生鱼类公共基类：
 * <ul>
 *   <li>天然免疫酸腐核海水腐蚀、微弱辐射与欧罗巴有毒大气，但在陆地离水后仍会窒息挣扎；</li>
 *   <li>内置平滑三维游动 Steering 引擎（避障、防搁浅、平滑转向/俯仰、客户端鳍尾相位动画）；</li>
 *   <li>当前阶段不产生任何掉落物（待后续欧罗巴专属生物油线接入）。</li>
 * </ul>
 */
public abstract class EntityEuropaFish extends EntityWaterMob implements IVomitResistant {

	/** DataWatcher 16: 状态标志位 (bit 0 = 逃窜/激怒加速，bit 1 = 咬合/攻击动作) */
	protected static final int DW_STATE_FLAGS = 16;

	/** 当前期望三维游动方向（单位向量） */
	protected double swimDirX;
	protected double swimDirY;
	protected double swimDirZ;
	protected int dirChangeCooldown;

	/** 客户端动画状态（双端安全，仅渲染读取） */
	public float swimPhase;
	public float prevSwimPhase;
	public float swimPitch;
	public float prevSwimPitch;
	public float flopTilt;
	public float prevFlopTilt;

	/** 咬合/反击视觉动画计时器 */
	public int attackAnimTicks;

	/** 离开原生生态环境的持续失调计时（tick）：超过宽限期后缓慢扣血致死 */
	protected int habitatStressTicks;
	private boolean cachedInNativeHabitat = true;

	public EntityEuropaFish(World world) {
		super(world);
		this.swimDirX = (world != null ? (world.rand.nextDouble() - 0.5D) : 1.0D);
		this.swimDirY = 0.0D;
		this.swimDirZ = (world != null ? (world.rand.nextDouble() - 0.5D) : 0.0D);
		normalizeSwimDir();
		this.dirChangeCooldown = 20;
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_STATE_FLAGS, Byte.valueOf((byte) 0));
	}

	protected void setStateFlag(int bitMask, boolean value) {
		byte cur = this.dataWatcher.getWatchableObjectByte(DW_STATE_FLAGS);
		byte next = value ? (byte) (cur | bitMask) : (byte) (cur & ~bitMask);
		if(next != cur) {
			this.dataWatcher.updateObject(DW_STATE_FLAGS, Byte.valueOf(next));
		}
	}

	public boolean getStateFlag(int bitMask) {
		return (this.dataWatcher.getWatchableObjectByte(DW_STATE_FLAGS) & bitMask) != 0;
	}

	public boolean isAlertOrHostile() {
		return getStateFlag(1);
	}

	public boolean isBitingVisual() {
		return getStateFlag(2);
	}

	/** 判断指定方块是否属于酸腐核海水。 */
	public static boolean isAcidSeawater(Block b) {
		return b != null && ModBlocks.acid_nuclear_seawater != null && b == ModBlocks.acid_nuclear_seawater;
	}

	public boolean isInAcidSeawater() {
		if(this.worldObj == null) return false;
		int bx = MathHelper.floor_double(this.posX);
		int bz = MathHelper.floor_double(this.posZ);
		int byMid = MathHelper.floor_double(this.posY + this.height * 0.45D);
		if(isAcidSeawater(this.worldObj.getBlock(bx, byMid, bz))) return true;
		int byFeet = MathHelper.floor_double(this.posY + 0.05D);
		return byFeet != byMid && isAcidSeawater(this.worldObj.getBlock(bx, byFeet, bz));
	}

	/**
	 * 校验当前是否处于原生生存环境（欧罗巴/Eeloo 维度的酸腐核海水）：
	 * <ul>
	 *   <li>在欧罗巴酸腐核海水中任意深度自由游动均保持健康，绝不因避障/追逐/巡游偏离偏好层位而自发饿死；</li>
	 *   <li>若被带离酸腐核海水（放入淡水、陆地或其他维度），则进入失调状态并缓慢死亡。</li>
	 * </ul>
	 */
	public boolean isInNativeHabitat() {
		return this.worldObj != null && EuropaLostMode.isEuropaWorld(this.worldObj) && isInAcidSeawater();
	}

	/**
	 * 判断伤害源是否来自玩家或其驯服宠物（或虚空 /kill），供海内无敌保护判定使用：
	 * 欧罗巴鱼类在酸腐核海水中免疫一切环境、大气、辐射、毒雾、窒息、热液与其他生物伤害，也不会互相攻击。
	 */
	public static boolean isAllowedUnderseaDamage(DamageSource source) {
		if(source == null) return false;
		if(source == DamageSource.outOfWorld) return true;
		Entity attacker = source.getEntity();
		Entity direct = source.getSourceOfDamage();
		if(attacker instanceof EntityEuropaFish || direct instanceof EntityEuropaFish) return false;
		if(attacker instanceof EntityPlayer || direct instanceof EntityPlayer) return true;
		if(attacker instanceof EntityAcidPetrel && ((EntityAcidPetrel) attacker).isTamed()) return true;
		if(attacker instanceof EntityTameable && ((EntityTameable) attacker).isTamed()) return true;
		return false;
	}

	@Override
	public boolean isPotionApplicable(PotionEffect effect) {
		if(effect != null) {
			int id = effect.getPotionID();
			if(id >= 0 && id < Potion.potionTypes.length && Potion.potionTypes[id] != null
					&& com.hbm.potion.HbmPotion.getIsBadEffect(Potion.potionTypes[id])) {
				return false;
			}
		}
		return super.isPotionApplicable(effect);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		// 鱼类之间绝不互相伤害
		if(source != null && (source.getEntity() instanceof EntityEuropaFish
				|| source.getSourceOfDamage() instanceof EntityEuropaFish)) {
			return false;
		}
		// 身处酸腐核海水中时免疫一切非玩家/非虚空伤害（含 NTM: Space 缺氧/毒气、HBM 辐射/污染/酸蚀、热液喷口、inWall、溺水、饥饿等）
		if(isInAcidSeawater() && !isAllowedUnderseaDamage(source)) {
			return false;
		}
		if(source == DamageSource.inWall && isInSuitableLiquid()) {
			return false;
		}
		return super.attackEntityFrom(source, amount);
	}

	/** 判断指定方块是否属于鱼类可呼吸、可游动的液体（酸腐核海水或普通水体，便于测试缸与原生海洋共用）。 */
	public static boolean isSwimmableLiquid(Block b) {
		if(b == null) return false;
		if(ModBlocks.acid_nuclear_seawater != null && b == ModBlocks.acid_nuclear_seawater) return true;
		return b.getMaterial() == Material.water;
	}

	public boolean isInSuitableLiquid() {
		if(this.worldObj == null) return false;
		if(this.isInWater()) return true;
		int bx = MathHelper.floor_double(this.posX);
		int by = MathHelper.floor_double(this.posY + this.height * 0.45D);
		int bz = MathHelper.floor_double(this.posZ);
		return isSwimmableLiquid(this.worldObj.getBlock(bx, by, bz));
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	/** 本阶段不做掉落物。 */
	@Override
	protected Item getDropItem() {
		return null;
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		// 暂不做掉落物
	}

	@Override
	protected void dropRareDrop(int par1) {
		// 暂不做掉落物
	}

	/** 常规巡航游速（格/tick） */
	protected abstract double getCruiseSpeed();

	/** 加速冲刺/逃窜游速（格/tick） */
	protected abstract double getBurstSpeed();

	/** 偏好活动水深下限 Y */
	protected abstract int getPreferredMinY();

	/** 偏好活动水深上限 Y */
	protected abstract int getPreferredMaxY();

	/** 转向响应平滑系数（0.05 ~ 0.35） */
	protected double getTurnResponsiveness() {
		return 0.14D;
	}

	/** 鳍尾摆动基础频率 */
	protected float getBaseTailFrequency() {
		return 0.24F;
	}

	/**
	 * 由各鱼种覆写的核心行为决策，每 tick 在服务端处于液体中时调用。
	 * @return 本 tick 目标速度标量（返回 <= 0 时按巡航速度处理）
	 */
	protected abstract double updateAquaticBehavior();

	@Override
	public void onEntityUpdate() {
		// 处理离水窒息，但不被原版水判定误伤
		int air = this.getAir();
		super.onEntityUpdate();
		if(this.isEntityAlive()) {
			if(isInSuitableLiquid()) {
				this.setAir(300);
			} else {
				air--;
				this.setAir(air);
				if(this.getAir() <= -20) {
					this.setAir(0);
					this.attackEntityFrom(DamageSource.drown, 2.0F);
				}
			}
		}
	}

	@Override
	public void onLivingUpdate() {
		super.onLivingUpdate();

		if(this.attackAnimTicks > 0) {
			this.attackAnimTicks--;
			if(!this.worldObj.isRemote && this.attackAnimTicks == 0) {
				setStateFlag(2, false);
			}
		}

		boolean inLiquid = isInSuitableLiquid();

		if(!this.worldObj.isRemote) {
			if(!this.isEntityAlive() || this.deathTime > 0) {
				setStateFlag(1, false);
				setStateFlag(2, false);
				this.motionX *= 0.82D;
				this.motionZ *= 0.82D;
				if(inLiquid) {
					this.motionY *= 0.85D;
				}
			} else {
				// 海中定期净化一切残留负面药水（如旧存档或第三方强行写入的中毒/凋零）与 HBM 辐射/污染累积，彻底杜绝无故掉血与毒雾漩涡
				if(((this.ticksExisted + this.getEntityId()) % 20) == 0 && isInAcidSeawater()) {
					this.setAir(300);
					if(this.isBurning()) this.extinguish();
					clearNegativePotionsAndHbmHazards();
				}

				// 错峰每 2 秒检测一次原生生态位匹配度（降低多鱼同帧扫描开销）：离开对应环境超过 5 秒后缓慢扣血致死
				if(((this.ticksExisted + this.getEntityId()) % 40) == 0) {
					this.cachedInNativeHabitat = isInNativeHabitat();
					if(this.cachedInNativeHabitat) {
						if(this.habitatStressTicks > 0) {
							this.habitatStressTicks = Math.max(0, this.habitatStressTicks - 80);
						}
					} else {
						this.habitatStressTicks += 40;
						if(this.habitatStressTicks >= 100) {
							this.attackEntityFrom(DamageSource.starve, 1.0F);
						}
					}
				}

				if(inLiquid) {
					this.fallDistance = 0.0F;
					double desiredSpeed = updateAquaticBehavior();
					if(desiredSpeed <= 0.0D) desiredSpeed = getCruiseSpeed();

					applyObstacleAndDepthAvoidance();
					normalizeSwimDir();

					double resp = getTurnResponsiveness();
					double targetVX = this.swimDirX * desiredSpeed;
					double targetVY = this.swimDirY * desiredSpeed;
					double targetVZ = this.swimDirZ * desiredSpeed;

					this.motionX += (targetVX - this.motionX) * resp;
					this.motionY += (targetVY - this.motionY) * resp;
					this.motionZ += (targetVZ - this.motionZ) * resp;

					updateYawFromMotion();
				} else {
					setStateFlag(1, false);
					// 搁浅在陆地上时偶尔挣扎弹跳
					if(this.onGround && this.rand.nextInt(18) == 0) {
						this.motionY = 0.26D;
						this.motionX += (this.rand.nextDouble() - 0.5D) * 0.18D;
						this.motionZ += (this.rand.nextDouble() - 0.5D) * 0.18D;
						this.rotationYaw += (this.rand.nextFloat() - 0.5F) * 70.0F;
						this.worldObj.playSoundAtEntity(this, "liquid.splash", 0.25F, 1.3F + this.rand.nextFloat() * 0.3F);
					}
				}
			}
		}

		// 客户端（与服务端同步）驱动平滑游动相位与俯仰角
		this.prevSwimPhase = this.swimPhase;
		this.prevSwimPitch = this.swimPitch;
		this.prevFlopTilt = this.flopTilt;

		double horizSpeed = Math.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
		double totalSpeed = Math.sqrt(horizSpeed * horizSpeed + this.motionY * this.motionY);
		float freq = getBaseTailFrequency() + (float) Math.min(0.65D, totalSpeed * 2.4D);
		if(!inLiquid) freq *= 1.8F;
		this.swimPhase += freq;

		float targetPitch = 0.0F;
		if(inLiquid && totalSpeed > 0.015D) {
			targetPitch = (float) (-Math.atan2(this.motionY, Math.max(0.02D, horizSpeed)) * (180.0D / Math.PI));
			targetPitch = MathHelper.clamp_float(targetPitch, -42.0F, 42.0F);
		}
		this.swimPitch += (targetPitch - this.swimPitch) * 0.18F;

		float targetFlop = (inLiquid || !flopsSidewaysOnLand()) ? 0.0F : 90.0F;
		this.flopTilt += (targetFlop - this.flopTilt) * 0.22F;

		// 客户端也平滑对齐朝向，防止插值抖动
		if(this.worldObj.isRemote && horizSpeed > 0.012D) {
			float targetYaw = (float) (Math.atan2(this.motionZ, this.motionX) * (180.0D / Math.PI)) - 90.0F;
			float delta = MathHelper.wrapAngleTo180_float(targetYaw - this.renderYawOffset);
			this.renderYawOffset += delta * 0.25F;
			this.rotationYawHead = this.renderYawOffset;
		}
	}

	@Override
	public void moveEntityWithHeading(float strafe, float forward) {
		if(isInSuitableLiquid()) {
			// 真·水中中性浮力移动：不套用原版水下下沉重力
			this.moveEntity(this.motionX, this.motionY, this.motionZ);
			this.motionX *= 0.92D;
			this.motionY *= 0.90D;
			this.motionZ *= 0.92D;

			this.prevLimbSwingAmount = this.limbSwingAmount;
			double dx = this.posX - this.prevPosX;
			double dz = this.posZ - this.prevPosZ;
			float f = MathHelper.sqrt_double(dx * dx + dz * dz) * 4.0F;
			if(f > 1.0F) f = 1.0F;
			this.limbSwingAmount += (f - this.limbSwingAmount) * 0.4F;
			this.limbSwing += this.limbSwingAmount;
		} else {
			super.moveEntityWithHeading(strafe, forward);
		}
	}

	protected void updateYawFromMotion() {
		double horizSq = this.motionX * this.motionX + this.motionZ * this.motionZ;
		if(horizSq > 0.00025D) {
			float targetYaw = (float) (Math.atan2(this.motionZ, this.motionX) * (180.0D / Math.PI)) - 90.0F;
			float delta = MathHelper.wrapAngleTo180_float(targetYaw - this.rotationYaw);
			this.rotationYaw += MathHelper.clamp_float(delta, -16.0F, 16.0F);
			this.renderYawOffset = this.rotationYaw;
			this.rotationYawHead = this.rotationYaw;
		}
	}

	/**
	 * 通用三维避障 + 水面防冲出 + 偏好水深软约束。
	 */
	protected void applyObstacleAndDepthAvoidance() {
		if(this.worldObj == null) return;

		// 1. 前方探测避障（探测 1.3 与 2.4 格前方）
		double probeDist = Math.max(1.2D, this.width + 0.7D);
		int fx = MathHelper.floor_double(this.posX + this.swimDirX * probeDist);
		int fy = MathHelper.floor_double(this.posY + this.height * 0.5D + this.swimDirY * probeDist);
		int fz = MathHelper.floor_double(this.posZ + this.swimDirZ * probeDist);
		if(!isSwimmableLiquid(this.worldObj.getBlock(fx, fy, fz)) || this.isCollidedHorizontally) {
			// 向左/右偏转并略微反向
			double oldX = this.swimDirX;
			double oldZ = this.swimDirZ;
			double turnSign = ((this.getEntityId() & 1) == 0 ? 1.0D : -1.0D);
			this.swimDirX = -oldX * 0.65D - oldZ * 0.75D * turnSign;
			this.swimDirZ = -oldZ * 0.65D + oldX * 0.75D * turnSign;
			this.dirChangeCooldown = Math.min(this.dirChangeCooldown, 12);
		}

		// 2. 水面天花板约束：避免无意冲出液面卡住
		int aboveY = MathHelper.floor_double(this.posY + this.height + 0.65D);
		Block above = this.worldObj.getBlock(MathHelper.floor_double(this.posX), aboveY, MathHelper.floor_double(this.posZ));
		if(!isSwimmableLiquid(above) && !allowSurfaceBreach()) {
			if(this.swimDirY > -0.15D) {
				this.swimDirY -= 0.35D;
			}
		}

		// 3. 海底防蹭地
		int belowY = MathHelper.floor_double(this.posY - 0.85D);
		Block below = this.worldObj.getBlock(MathHelper.floor_double(this.posX), belowY, MathHelper.floor_double(this.posZ));
		if(!isSwimmableLiquid(below)) {
			if(this.swimDirY < 0.2D) {
				this.swimDirY += 0.32D;
			}
		}

		// 4. 偏好水深软引导（仅在欧罗巴世界启用，防止用户在普通平坦水池测试时被强行拉向海底）
		if(EuropaLostMode.isEuropaWorld(this.worldObj)) {
			int minY = getPreferredMinY();
			int maxY = getPreferredMaxY();
			if(this.posY < minY) {
				this.swimDirY += 0.12D;
			} else if(this.posY > maxY) {
				this.swimDirY -= 0.12D;
			}
		}
	}

	protected boolean allowSurfaceBreach() {
		return false;
	}

	/** 搁浅离水时是否侧翻 90°（扁平蝠鲼与长鳗类应保持平贴地面，不竖立在翼尖上）。 */
	protected boolean flopsSidewaysOnLand() {
		return true;
	}

	/** 温和随机巡游更新 */
	protected void tickRandomCruise(int minInterval, int maxInterval, double verticalScale) {
		if(this.dirChangeCooldown > 0) {
			this.dirChangeCooldown--;
			return;
		}
		this.dirChangeCooldown = minInterval + this.rand.nextInt(Math.max(1, maxInterval - minInterval));
		double angle = Math.atan2(this.swimDirZ, this.swimDirX) + (this.rand.nextDouble() - 0.5D) * 1.9D;
		this.swimDirX = Math.cos(angle);
		this.swimDirZ = Math.sin(angle);
		this.swimDirY = (this.rand.nextDouble() - 0.5D) * verticalScale;
	}

	/** 朝目标点平滑转向 */
	protected void steerToward(double tx, double ty, double tz, double weight) {
		double dx = tx - this.posX;
		double dy = ty - (this.posY + this.height * 0.5D);
		double dz = tz - this.posZ;
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if(len < 0.001D) return;
		this.swimDirX += (dx / len) * weight;
		this.swimDirY += (dy / len) * weight;
		this.swimDirZ += (dz / len) * weight;
	}

	/** 背离危险点平滑转向 */
	protected void steerAwayFrom(double tx, double ty, double tz, double weight) {
		steerToward(this.posX * 2.0D - tx, (this.posY + this.height * 0.5D) * 2.0D - ty, this.posZ * 2.0D - tz, weight);
	}

	protected void normalizeSwimDir() {
		double len = Math.sqrt(this.swimDirX * this.swimDirX + this.swimDirY * this.swimDirY + this.swimDirZ * this.swimDirZ);
		if(len < 0.0001D) {
			this.swimDirX = 1.0D;
			this.swimDirY = 0.0D;
			this.swimDirZ = 0.0D;
		} else {
			this.swimDirX /= len;
			this.swimDirY /= len;
			this.swimDirZ /= len;
		}
	}

	protected boolean isTargetPlayerValid(EntityPlayer p, double maxRange) {
		if(p == null || !p.isEntityAlive() || p.capabilities.isCreativeMode) return false;
		if(this.getDistanceSqToEntity(p) > maxRange * maxRange) return false;
		return isSwimmableLiquid(this.worldObj.getBlock(
				MathHelper.floor_double(p.posX),
				MathHelper.floor_double(p.posY + 0.4D),
				MathHelper.floor_double(p.posZ)));
	}

	@Override
	public boolean getCanSpawnHere() {
		return isInSuitableLiquid() && this.worldObj.checkNoEntityCollision(this.boundingBox);
	}

	@Override
	protected boolean canDespawn() {
		return true;
	}

	@Override
	protected String getLivingSound() {
		return null;
	}

	@Override
	protected String getHurtSound() {
		return "game.neutral.hurt";
	}

	@Override
	protected String getDeathSound() {
		return "game.neutral.die";
	}

	@Override
	protected float getSoundVolume() {
		return 0.45F;
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setDouble("SwimDirX", this.swimDirX);
		nbt.setDouble("SwimDirY", this.swimDirY);
		nbt.setDouble("SwimDirZ", this.swimDirZ);
		nbt.setInteger("HabitatStress", this.habitatStressTicks);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		if(nbt.hasKey("SwimDirX")) {
			this.swimDirX = nbt.getDouble("SwimDirX");
			this.swimDirY = nbt.getDouble("SwimDirY");
			this.swimDirZ = nbt.getDouble("SwimDirZ");
			normalizeSwimDir();
		}
		this.habitatStressTicks = nbt.getInteger("HabitatStress");
	}

	@Override
	protected void updateEntityActionState() {
		// 禁用原版地面 EntityCreature 漫游逻辑，完全由三维水生 Steering 驱动；保留自然刷没计数与清理
		++this.entityAge;
		this.despawnEntity();
	}

	@SuppressWarnings("unchecked")
	private void clearNegativePotionsAndHbmHazards() {
		Collection<PotionEffect> effects = this.getActivePotionEffects();
		if(effects != null && !effects.isEmpty()) {
			List<Integer> toRemove = null;
			for(PotionEffect pe : effects) {
				if(pe == null) continue;
				int id = pe.getPotionID();
				if(id >= 0 && id < Potion.potionTypes.length && Potion.potionTypes[id] != null
						&& com.hbm.potion.HbmPotion.getIsBadEffect(Potion.potionTypes[id])) {
					if(toRemove == null) toRemove = new ArrayList<Integer>(4);
					toRemove.add(Integer.valueOf(id));
				}
			}
			if(toRemove != null) {
				for(int i = 0; i < toRemove.size(); i++) {
					this.removePotionEffect(toRemove.get(i).intValue());
				}
			}
		}
		try {
			if(HbmLivingProps.getRadiation(this) > 0.0F) HbmLivingProps.setRadiation(this, 0.0F);
			if(HbmLivingProps.getDigamma(this) > 0.0F) HbmLivingProps.setDigamma(this, 0.0F);
			if(HbmLivingProps.getAsbestos(this) > 0) HbmLivingProps.setAsbestos(this, 0);
			if(HbmLivingProps.getBlackLung(this) > 0) HbmLivingProps.setBlackLung(this, 0);
			if(HbmLivingProps.getContagion(this) > 0) HbmLivingProps.setContagion(this, 0);
		} catch(Throwable ignored) {}
	}

	@Override
	public boolean attackEntityAsMob(Entity target) {
		return false;
	}
}
