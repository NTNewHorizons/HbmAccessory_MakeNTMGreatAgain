package com.makentmgreatagain.europa.entity;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

/**
 * 喷酸蜈（{@link EntitySeabedCentipede#VARIANT_SPITTER}）吐出的轻量化酸液弹：
 * <ul>
 *   <li>命中非同族实体造成少量酸蚀伤害与 4 秒缓慢 II，并在落点迸溅酸雾粒子；</li>
 *   <li>命中方块仅播溅射粒子与音效，<b>严禁破坏或改动任何方块</b>。</li>
 * </ul>
 */
public class EntityCentipedeAcidSpit extends EntityThrowable {

	private static final int MAX_LIFE_TICKS = 75;
	private float damage = 3.5F;
	private boolean clientSplashSpawned = false;

	public EntityCentipedeAcidSpit(World world) {
		super(world);
		this.setSize(0.32F, 0.32F);
	}

	public EntityCentipedeAcidSpit(World world, EntityLivingBase shooter, float damage) {
		super(world, shooter);
		this.setSize(0.32F, 0.32F);
		this.damage = damage;
	}

	public void launchToward(double tx, double ty, double tz, float speed, float inaccuracy) {
		double dx = tx - this.posX;
		double dy = ty - this.posY;
		double dz = tz - this.posZ;
		double horiz = Math.sqrt(dx * dx + dz * dz);
		// 轻度抛物线抬角补偿重力下坠
		double arcLift = horiz * 0.14D;
		this.setThrowableHeading(dx, dy + arcLift, dz, speed, inaccuracy);
	}

	@Override
	protected float getGravityVelocity() {
		return 0.026F;
	}

	@Override
	public void onUpdate() {
		super.onUpdate();
		if(this.ticksExisted > MAX_LIFE_TICKS) {
			this.setDead();
			return;
		}
		float horiz = MathHelper.sqrt_double(this.motionX * this.motionX + this.motionZ * this.motionZ);
		if(horiz > 0.001F || Math.abs(this.motionY) > 0.001D) {
			this.rotationYaw = (float) (Math.atan2(this.motionX, this.motionZ) * 180.0D / Math.PI);
			this.rotationPitch = (float) (Math.atan2(this.motionY, horiz) * 180.0D / Math.PI);
		}
		if(this.worldObj.isRemote) {
			this.worldObj.spawnParticle("slime",
					this.posX + (this.rand.nextDouble() - 0.5D) * 0.16D,
					this.posY + (this.rand.nextDouble() - 0.5D) * 0.16D,
					this.posZ + (this.rand.nextDouble() - 0.5D) * 0.16D,
					0.0D, -0.02D, 0.0D);
			if((this.ticksExisted & 1) == 0) {
				this.worldObj.spawnParticle("mobSpell",
						this.posX, this.posY, this.posZ,
						0.58D, 0.96D, 0.22D);
			}
		}
	}

	@Override
	protected void onImpact(MovingObjectPosition mop) {
		if(mop == null) return;
		EntityLivingBase thrower = this.getThrower();

		if(mop.entityHit != null) {
			Entity hit = mop.entityHit;
			if(hit == thrower
					|| hit instanceof EntitySeabedCentipede
					|| hit instanceof EntityCentipedePart
					|| hit instanceof EntityCentipedeAcidSpit) {
				return;
			}
			if(!this.worldObj.isRemote) {
				DamageSource ds = (new EntityDamageSourceIndirect(
						"mnga.centipede_acid_spit",
						this,
						thrower != null ? thrower : this)).setProjectile();
				boolean hurt = hit.attackEntityFrom(ds, this.damage);
				if(hurt && hit instanceof EntityLivingBase) {
					// 4 秒缓慢 II（amplifier = 1）
					((EntityLivingBase) hit).addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 80, 1));
				}
				this.worldObj.playSoundAtEntity(this, "random.fizz", 0.65F, 1.15F + this.rand.nextFloat() * 0.25F);
				this.worldObj.playSoundAtEntity(this, "mob.slime.small", 0.60F, 0.95F + this.rand.nextFloat() * 0.20F);
				this.worldObj.setEntityState(this, (byte) 3);
				this.setDead();
			} else {
				spawnAcidSplashParticles();
			}
			return;
		}

		// 命中方块：仅播溅射粒子与音效，绝对不破坏任何方块
		if(!this.worldObj.isRemote) {
			this.worldObj.playSoundAtEntity(this, "random.fizz", 0.52F, 1.25F + this.rand.nextFloat() * 0.25F);
			this.worldObj.setEntityState(this, (byte) 3);
			this.setDead();
		} else {
			spawnAcidSplashParticles();
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void handleHealthUpdate(byte id) {
		if(id == 3) {
			spawnAcidSplashParticles();
		} else {
			super.handleHealthUpdate(id);
		}
	}

	private void spawnAcidSplashParticles() {
		if(!this.worldObj.isRemote || this.clientSplashSpawned) return;
		this.clientSplashSpawned = true;
		for(int i = 0; i < 10; i++) {
			double vx = (this.rand.nextDouble() - 0.5D) * 0.28D;
			double vy = 0.04D + this.rand.nextDouble() * 0.18D;
			double vz = (this.rand.nextDouble() - 0.5D) * 0.28D;
			this.worldObj.spawnParticle("slime", this.posX, this.posY, this.posZ, vx, vy, vz);
		}
		for(int i = 0; i < 6; i++) {
			double ox = (this.rand.nextDouble() - 0.5D) * 0.55D;
			double oy = this.rand.nextDouble() * 0.35D;
			double oz = (this.rand.nextDouble() - 0.5D) * 0.55D;
			this.worldObj.spawnParticle("mobSpell", this.posX + ox, this.posY + oy, this.posZ + oz, 0.55D, 0.96D, 0.18D);
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setFloat("AcidDmg", this.damage);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		if(nbt.hasKey("AcidDmg")) {
			this.damage = nbt.getFloat("AcidDmg");
		}
	}
}
