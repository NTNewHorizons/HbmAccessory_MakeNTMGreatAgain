package com.makentmgreatagain.europa.entity;

import com.makentmgreatagain.europa.ItemAcidProofMod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 「裂渊硝鳗」(Nitrosyl Eel)：
 * <ul>
 *   <li>生态位：混沌裂渊蓝洞与深海暗渊（Y=12~36）的主动掠食者，焦黑多节蛇形躯体 + 暗红发光亚硝酰氯鳃裂 + 幽蓝鮟鱇诱饵触须 + 半透明硅晶尖牙；</li>
 *   <li>行为：平时潜伏在深海岩壁阴影中慢游，发现水中玩家或游经的氟膜灯鳉即高速扭动突袭咬击；
 *       咬中穿戴耐酸防腐覆层插件的玩家时会额外啃损 90 秒耐酸涂层的浸泡余量，制造深潜压迫感。</li>
 * </ul>
 */
public class EntityNitrosylEel extends EntityEuropaFish {

	private EntityLivingBase huntTarget;
	private int biteCooldown;
	private int targetScanCooldown;

	public EntityNitrosylEel(World world) {
		super(world);
		this.setSize(0.85F, 0.65F);
		this.experienceValue = 8;
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(36.0D);
		this.getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.25D);
	}

	@Override
	protected double getCruiseSpeed() {
		return 0.095D;
	}

	@Override
	protected double getBurstSpeed() {
		return 0.25D;
	}

	@Override
	protected int getPreferredMinY() {
		return 12;
	}

	@Override
	protected int getPreferredMaxY() {
		return 36;
	}

	@Override
	protected double getTurnResponsiveness() {
		return 0.20D;
	}

	@Override
	protected float getBaseTailFrequency() {
		return 0.22F;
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
				this.huntTarget = (EntityLivingBase) src;
			}
		}
		return hit;
	}

	@Override
	@SuppressWarnings("unchecked")
	protected double updateAquaticBehavior() {
		if(this.biteCooldown > 0) this.biteCooldown--;
		if(this.targetScanCooldown > 0) this.targetScanCooldown--;

		// 验证现有目标有效性（绝不攻击任何欧罗巴鱼类）
		if(this.huntTarget != null) {
			boolean invalid = !this.huntTarget.isEntityAlive()
					|| (this.huntTarget instanceof EntityEuropaFish)
					|| this.getDistanceSqToEntity(this.huntTarget) > 361.0D;
			if(!invalid && this.huntTarget instanceof EntityPlayer) {
				invalid = !isTargetPlayerValid((EntityPlayer) this.huntTarget, 19.0D);
			} else if(!invalid) {
				invalid = !isSwimmableLiquid(this.worldObj.getBlock(
						MathHelper.floor_double(this.huntTarget.posX),
						MathHelper.floor_double(this.huntTarget.posY + 0.3D),
						MathHelper.floor_double(this.huntTarget.posZ)));
			}
			if(invalid) {
				this.huntTarget = null;
			}
		}

		// 主动索敌：仅锁定水下 14 格内的非创造玩家，绝不攻击其他海鱼
		if(this.huntTarget == null && this.targetScanCooldown <= 0) {
			this.targetScanCooldown = 12;
			EntityPlayer nearestPlayer = this.worldObj.getClosestVulnerablePlayerToEntity(this, 14.0D);
			if(isTargetPlayerValid(nearestPlayer, 14.0D)) {
				this.huntTarget = nearestPlayer;
			}
		}

		if(this.huntTarget != null) {
			setStateFlag(1, true);
			steerToward(
					this.huntTarget.posX,
					this.huntTarget.posY + this.huntTarget.height * 0.5D,
					this.huntTarget.posZ,
					0.82D);

			double reach = (this.width + this.huntTarget.width) * 0.75D + 0.85D;
			if(this.biteCooldown <= 0 && this.getDistanceSqToEntity(this.huntTarget) <= reach * reach) {
				performSiliconFangBite(this.huntTarget);
			}
			return getBurstSpeed();
		}

		setStateFlag(1, false);
		tickRandomCruise(45, 110, 0.35D);
		return getCruiseSpeed();
	}

	private void performSiliconFangBite(EntityLivingBase victim) {
		this.biteCooldown = 28; // 1.4 秒撕咬间隔
		this.attackAnimTicks = 10;
		setStateFlag(2, true);

		float dmg = (victim instanceof EntityFluorofin) ? 6.0F : 6.0F;
		boolean landed = victim.attackEntityFrom(DamageSource.causeMobDamage(this), dmg);
		if(landed) {
			this.worldObj.playSoundAtEntity(this, "mob.spider.say", 0.55F, 0.55F);
			this.worldObj.playSoundAtEntity(this, "random.eat", 0.75F, 0.65F);

			// 咬中潜海玩家时，硅晶尖牙划破护甲耐酸覆层，额外消耗 90 秒耐酸余量
			if(victim instanceof EntityPlayer) {
				EntityPlayer p = (EntityPlayer) victim;
				if(ItemAcidProofMod.drainExtraSeconds(p, 90)) {
					this.worldObj.playSoundAtEntity(p, "random.fizz", 0.75F, 0.75F);
				}
			}
		}
	}

	@Override
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		if(!wasRecentlyHit) return;
		if(com.makentmgreatagain.init.ModItems.abyssal_eel_fang != null) {
			int fangs = 1 + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);
			this.dropItem(com.makentmgreatagain.init.ModItems.abyssal_eel_fang, fangs);
		}
		if(com.makentmgreatagain.init.ModItems.nitrosyl_venom_sac != null) {
			if(this.rand.nextInt(100) < (60 + Math.max(0, lootingModifier) * 15)) {
				this.dropItem(com.makentmgreatagain.init.ModItems.nitrosyl_venom_sac, 1);
			}
		}
	}
}
