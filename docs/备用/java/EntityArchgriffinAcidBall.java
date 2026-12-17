package com.makentmgreatagain.europa.entity;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

/**
 * 渊蚀大狮鹫高空强酸吐息弹：
 * <ul>
 *   <li>飞行态：高腐蚀荧光酸球，砸中目标或地面炸开 3.2 格溅射伤害 + 中毒 II；</li>
 *   <li>残留酸池态（零方块破坏）：落地后化为持续 4 秒（80 tick）的沸腾强酸雾池，持续灼伤踏入者后自动消散。</li>
 * </ul>
 */
public class EntityArchgriffinAcidBall extends EntityThrowable {

	private static final int DW_PUDDLE = 16;

	private float directDamage = 14.0F;
	private int puddleTicks = 0;

	public EntityArchgriffinAcidBall(World world) {
		super(world);
		this.setSize(0.75F, 0.75F);
	}

	public EntityArchgriffinAcidBall(World world, EntityLivingBase thrower, float damage) {
		super(world, thrower);
		this.setSize(0.75F, 0.75F);
		this.directDamage = damage;
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_PUDDLE, Byte.valueOf((byte) 0));
	}

	public boolean isPuddleMode() {
		return this.dataWatcher.getWatchableObjectByte(DW_PUDDLE) != 0;
	}

	private void enterPuddleMode() {
		this.dataWatcher.updateObject(DW_PUDDLE, Byte.valueOf((byte) 1));
		this.motionX = 0.0D;
		this.motionY = 0.0D;
		this.motionZ = 0.0D;
		this.puddleTicks = 0;
	}

	public void launchAt(double tx, double ty, double tz, float speed) {
		double dx = tx - this.posX;
		double dy = ty - this.posY;
		double dz = tz - this.posZ;
		double horiz = Math.sqrt(dx * dx + dz * dz);
		this.setThrowableHeading(dx, dy + horiz * 0.08D, dz, speed, 1.5F);
	}

	@Override
	protected float getGravityVelocity() {
		return isPuddleMode() ? 0.0F : 0.025F;
	}

	@Override
	public void onUpdate() {
		if(isPuddleMode()) {
			this.puddleTicks++;
			if(this.worldObj.isRemote) {
				if(this.ticksExisted % 2 == 0) {
					for(int i = 0; i < 3; i++) {
						double ang = this.rand.nextDouble() * Math.PI * 2.0D;
						double r = this.rand.nextDouble() * 2.2D;
						this.worldObj.spawnParticle("happyVillager",
								this.posX + Math.cos(ang) * r,
								this.posY + 0.15D,
								this.posZ + Math.sin(ang) * r,
								0.0D, 0.05D, 0.0D);
					}
					this.worldObj.spawnParticle("smoke",
							this.posX + (this.rand.nextDouble() - 0.5D) * 3.0D,
							this.posY + 0.2D,
							this.posZ + (this.rand.nextDouble() - 0.5D) * 3.0D,
							0.0D, 0.06D, 0.0D);
				}
			} else {
				if(this.puddleTicks % 15 == 5) {
					damageEntitiesInRadius(2.4D, 4.0F, false);
				}
				if(this.puddleTicks >= 80) {
					this.setDead();
				}
			}
			return;
		}

		super.onUpdate();
		if(this.ticksExisted > 120) {
			this.setDead();
			return;
		}
		if(this.worldObj.isRemote) {
			this.worldObj.spawnParticle("happyVillager",
					this.posX + (this.rand.nextDouble() - 0.5D) * 0.4D,
					this.posY + (this.rand.nextDouble() - 0.5D) * 0.4D,
					this.posZ + (this.rand.nextDouble() - 0.5D) * 0.4D,
					0.0D, 0.02D, 0.0D);
		}
	}

	@Override
	protected void onImpact(MovingObjectPosition mop) {
		if(isPuddleMode()) return;
		if(mop != null && mop.entityHit != null) {
			if(mop.entityHit == this.getThrower() || mop.entityHit instanceof EntityEuropaArchgriffin) {
				return;
			}
		}
		if(!this.worldObj.isRemote) {
			damageEntitiesInRadius(3.2D, this.directDamage, true);
			this.worldObj.playSoundAtEntity(this, "random.fizz", 1.6F, 0.65F);
			enterPuddleMode();
		}
	}

	@SuppressWarnings("rawtypes")
	private void damageEntitiesInRadius(double radius, float dmg, boolean splashPoison) {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				this.posX - radius, this.posY - 1.5D, this.posZ - radius,
				this.posX + radius, this.posY + 2.5D, this.posZ + radius);
		List list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		if(list == null) return;
		Entity thrower = this.getThrower();
		DamageSource src = thrower != null
				? new EntityDamageSourceIndirect("archgriffin_acid", this, thrower).setMagicDamage()
				: DamageSource.magic;
		for(int i = 0; i < list.size(); i++) {
			EntityLivingBase e = (EntityLivingBase) list.get(i);
			if(e == null || !e.isEntityAlive() || e == thrower || e instanceof EntityEuropaArchgriffin) continue;
			if(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.disableDamage) continue;
			if(e.getDistanceSq(this.posX, this.posY, this.posZ) <= (radius + 0.6D) * (radius + 0.6D)) {
				e.attackEntityFrom(src, dmg);
				if(splashPoison) {
					e.addPotionEffect(new PotionEffect(Potion.poison.id, 80, 1));
				}
			}
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setFloat("AcidDmg", this.directDamage);
		nbt.setBoolean("Puddle", isPuddleMode());
		nbt.setInteger("PuddleTicks", this.puddleTicks);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		if(nbt.hasKey("AcidDmg")) this.directDamage = nbt.getFloat("AcidDmg");
		if(nbt.getBoolean("Puddle")) {
			this.dataWatcher.updateObject(DW_PUDDLE, Byte.valueOf((byte) 1));
			this.puddleTicks = nbt.getInteger("PuddleTicks");
		}
	}
}
