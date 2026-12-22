package com.makentmgreatagain.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

/**
 * 投掷态可燃雪球：
 * <ul>
 *   <li>严格遵循「原版雪球 2 倍伤害」冷笑话设定：砸玩家/普通生物 {@code 0 × 2 = 0} 伤害（带受击红闪与击退），砸烈焰人 {@code 3 × 2 = 6} 伤害；</li>
 *   <li>命中实体附带 2 秒着火效果，撞击处迸出雪沫与小火星粒子。</li>
 * </ul>
 */
public class EntityFlammableSnowball extends EntityThrowable {

	public EntityFlammableSnowball(World world) {
		super(world);
	}

	public EntityFlammableSnowball(World world, EntityLivingBase thrower) {
		super(world, thrower);
	}

	public EntityFlammableSnowball(World world, double x, double y, double z) {
		super(world, x, y, z);
	}

	@Override
	protected void onImpact(MovingObjectPosition mop) {
		if(mop.entityHit != null) {
			float dmg = (mop.entityHit instanceof EntityBlaze) ? 6.0F : 0.0F;
			EntityLivingBase thrower = this.getThrower();
			mop.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, thrower), dmg);
			if(!this.worldObj.isRemote && canIgniteEntity(mop.entityHit, thrower)) {
				mop.entityHit.setFire(2);
			}
		}

		for(int i = 0; i < 6; i++) {
			this.worldObj.spawnParticle("snowballpoof", this.posX, this.posY, this.posZ, 0.0D, 0.0D, 0.0D);
		}
		for(int i = 0; i < 3; i++) {
			this.worldObj.spawnParticle("flame",
					this.posX + (this.rand.nextDouble() - 0.5D) * 0.25D,
					this.posY + (this.rand.nextDouble() - 0.5D) * 0.25D,
					this.posZ + (this.rand.nextDouble() - 0.5D) * 0.25D,
					(this.rand.nextDouble() - 0.5D) * 0.06D,
					0.04D + this.rand.nextDouble() * 0.04D,
					(this.rand.nextDouble() - 0.5D) * 0.06D);
		}

		if(!this.worldObj.isRemote) {
			this.setDead();
		}
	}

	/** 遵守创造免伤与多人服务器 PvP/队伍友伤规则，防止关 PvP 时借点火误伤队友。 */
	private static boolean canIgniteEntity(net.minecraft.entity.Entity target, EntityLivingBase thrower) {
		if(target instanceof EntityPlayer) {
			EntityPlayer victim = (EntityPlayer) target;
			if(victim.capabilities.disableDamage) return false;
			if(thrower instanceof EntityPlayer && thrower != victim
					&& !((EntityPlayer) thrower).canAttackPlayer(victim)) {
				return false;
			}
		}
		return true;
	}
}
