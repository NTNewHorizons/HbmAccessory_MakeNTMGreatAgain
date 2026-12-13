package com.makentmgreatagain.europa.entity;

import java.util.List;

import com.makentmgreatagain.europa.EuropaLostMode;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * 「硫囊蝠鲼」(Sulfur-Sac Ray)：
 * <ul>
 *   <li>生态位：开阔中海与火山外围巡游的大型异星鳐鱼，宽大翼展、腹下挂有搏动的琥珀色浮力硫油囊与长鞭尾；</li>
 *   <li>行为：平时中立温和慢速滑翔；受到攻击后喷射酸雾油云（短时致盲 + 缓慢）并甩尾反击，随后脱离战团。</li>
 * </ul>
 */
public class EntitySulfurRay extends EntityEuropaFish {

	private EntityLivingBase revengeTarget;
	private int revengeTimer;
	private int mistCooldown;
	private int tailStrikeCooldown;

	public EntitySulfurRay(World world) {
		super(world);
		this.setSize(1.85F, 0.55F);
		this.experienceValue = 5;
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(28.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.18D);
	}

	@Override
	protected double getCruiseSpeed() {
		return 0.085D;
	}

	@Override
	protected double getBurstSpeed() {
		return 0.19D;
	}

	@Override
	protected int getPreferredMinY() {
		return 28;
	}

	@Override
	protected int getPreferredMaxY() {
		return EuropaLostMode.SEA_LEVEL - 5;
	}

	@Override
	protected double getTurnResponsiveness() {
		return 0.085D;
	}

	@Override
	protected float getBaseTailFrequency() {
		return 0.14F;
	}

	@Override
	protected boolean flopsSidewaysOnLand() {
		return false;
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		boolean hit = super.attackEntityFrom(source, amount);
		if(hit && !this.worldObj.isRemote && source != null) {
			Entity src = source.getEntity();
			if(src instanceof EntityLivingBase && !(src instanceof EntityEuropaFish)) {
				this.revengeTarget = (EntityLivingBase) src;
				this.revengeTimer = 240; // 12 秒反击期
				if(this.mistCooldown <= 0) {
					releaseDefensiveOilMist();
				}
			}
		}
		return hit;
	}

	/** 受激释放腐蚀性琥珀酸雾油云：遮蔽视野并减速近距攻击者。 */
	@SuppressWarnings("unchecked")
	private void releaseDefensiveOilMist() {
		this.mistCooldown = 110; // 5.5 秒冷却
		this.worldObj.playSoundAtEntity(this, "random.fizz", 0.9F, 0.65F);
		this.worldObj.playSoundAtEntity(this, "liquid.splash", 0.85F, 0.75F);

		List<EntityLivingBase> victims = this.worldObj.getEntitiesWithinAABB(
				EntityLivingBase.class, this.boundingBox.expand(4.5D, 3.5D, 4.5D));
		if(victims != null) {
			for(int i = 0; i < victims.size(); i++) {
				EntityLivingBase v = victims.get(i);
				if(v == this || v instanceof EntityEuropaFish) continue;
				if(v instanceof EntityPlayer && ((EntityPlayer) v).capabilities.isCreativeMode) continue;
				v.addPotionEffect(new PotionEffect(Potion.blindness.id, 80, 0));
				v.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 100, 1));
			}
		}

		// 触发客户端油雾粒子广播
		this.worldObj.setEntityState(this, (byte) 18);
	}

	@Override
	public void handleHealthUpdate(byte state) {
		if(state == 18 && this.worldObj.isRemote) {
			for(int i = 0; i < 36; i++) {
				double ox = (this.rand.nextDouble() - 0.5D) * 2.6D;
				double oy = (this.rand.nextDouble() - 0.5D) * 1.4D;
				double oz = (this.rand.nextDouble() - 0.5D) * 2.6D;
				this.worldObj.spawnParticle("mobSpell",
						this.posX + ox, this.posY + 0.3D + oy, this.posZ + oz,
						0.82D, 0.56D, 0.14D);
				if((i & 1) == 0) {
					this.worldObj.spawnParticle("largesmoke",
							this.posX + ox * 0.7D, this.posY + 0.25D + oy * 0.6D, this.posZ + oz * 0.7D,
							ox * 0.04D, oy * 0.03D, oz * 0.04D);
				}
			}
			return;
		}
		super.handleHealthUpdate(state);
	}

	@Override
	protected double updateAquaticBehavior() {
		if(this.mistCooldown > 0) this.mistCooldown--;
		if(this.tailStrikeCooldown > 0) this.tailStrikeCooldown--;

		if(this.revengeTimer > 0 && this.revengeTarget != null) {
			this.revengeTimer--;
			if(!this.revengeTarget.isEntityAlive()
					|| (this.revengeTarget instanceof EntityPlayer && ((EntityPlayer) this.revengeTarget).capabilities.isCreativeMode)
					|| this.getDistanceSqToEntity(this.revengeTarget) > 324.0D) {
				this.revengeTarget = null;
				this.revengeTimer = 0;
			}
		}

		if(this.revengeTarget != null && this.revengeTimer > 0) {
			setStateFlag(1, true);
			double distSq = this.getDistanceSqToEntity(this.revengeTarget);

			if(this.tailStrikeCooldown <= 0 && distSq < 9.0D) {
				// 甩尾反击
				this.tailStrikeCooldown = 36;
				this.attackAnimTicks = 12;
				setStateFlag(2, true);
				if(this.revengeTarget.attackEntityFrom(DamageSource.causeMobDamage(this), 5.0F)) {
					double dx = this.revengeTarget.posX - this.posX;
					double dz = this.revengeTarget.posZ - this.posZ;
					double d = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
					this.revengeTarget.motionX += (dx / d) * 0.55D;
					this.revengeTarget.motionY += 0.18D;
					this.revengeTarget.motionZ += (dz / d) * 0.55D;
					this.worldObj.playSoundAtEntity(this, "mob.irongolem.throw", 0.55F, 1.35F);
				}
				if(this.mistCooldown <= 0) {
					releaseDefensiveOilMist();
				}
				// 反击后顺势拉开一点距离盘旋
				steerAwayFrom(this.revengeTarget.posX, this.revengeTarget.posY, this.revengeTarget.posZ, 0.75D);
				return getBurstSpeed();
			}

			if(this.tailStrikeCooldown > 18) {
				// 攻击后短暂盘旋脱离
				steerAwayFrom(this.revengeTarget.posX, this.revengeTarget.posY, this.revengeTarget.posZ, 0.45D);
			} else {
				steerToward(this.revengeTarget.posX, this.revengeTarget.posY + 0.5D, this.revengeTarget.posZ, 0.55D);
			}
			return getBurstSpeed();
		}

		setStateFlag(1, false);
		tickRandomCruise(75, 160, 0.25D);
		return getCruiseSpeed();
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		if(!wasRecentlyHit) return;
		if(com.makentmgreatagain.init.ModItems.sulfur_ray_hide != null) {
			int hideCount = 1 + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);
			this.dropItem(com.makentmgreatagain.init.ModItems.sulfur_ray_hide, hideCount);
		}
		if(com.makentmgreatagain.init.ModItems.sulfur_mist_sac != null) {
			int sacCount = this.rand.nextInt(2) + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);
			if(sacCount > 0) {
				this.dropItem(com.makentmgreatagain.init.ModItems.sulfur_mist_sac, sacCount);
			}
		}
	}
}
