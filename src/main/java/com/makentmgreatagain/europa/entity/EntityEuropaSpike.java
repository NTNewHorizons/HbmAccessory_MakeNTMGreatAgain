package com.makentmgreatagain.europa.entity;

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
 * 欧罗巴陆地敌对生物通用尖刺投射物：
 * <ul>
 *   <li>{@link #TYPE_BONE_SPINE} (0)：骨棘酸蛛甩射的磷化骨刺（穿刺物理伤害 + 短暂减速）；</li>
 *   <li>{@link #TYPE_FLUORITE_SHARD} (1)：氟晶石魔发射的氟晶棱刺（高能穿刺 + 短暂氟酸中毒）；</li>
 *   <li>{@link #TYPE_SILICA_SHARD} (2)：活体硅晶轮绽放迸射的高纯硅晶棱刺（水中极低阻力高速穿刺 + 减速）。</li>
 * </ul>
 */
public class EntityEuropaSpike extends EntityThrowable {

	public static final byte TYPE_BONE_SPINE = 0;
	public static final byte TYPE_FLUORITE_SHARD = 1;
	public static final byte TYPE_SILICA_SHARD = 2;

	private static final int DW_SPIKE_TYPE = 16;

	private float damage = 6.0F;
	private int maxLife = 80;

	public EntityEuropaSpike(World world) {
		super(world);
		this.setSize(0.35F, 0.35F);
	}

	public EntityEuropaSpike(World world, EntityLivingBase shooter, byte type, float damage) {
		super(world, shooter);
		this.setSize(0.35F, 0.35F);
		this.setSpikeType(type);
		this.damage = damage;
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		this.dataWatcher.addObject(DW_SPIKE_TYPE, Byte.valueOf(TYPE_BONE_SPINE));
	}

	public byte getSpikeType() {
		return this.dataWatcher.getWatchableObjectByte(DW_SPIKE_TYPE);
	}

	public void setSpikeType(byte type) {
		this.dataWatcher.updateObject(DW_SPIKE_TYPE, Byte.valueOf(type));
	}

	public void launchToward(double tx, double ty, double tz, float speed, float inaccuracy) {
		double dx = tx - this.posX;
		double dy = ty - this.posY;
		double dz = tz - this.posZ;
		double horiz = Math.sqrt(dx * dx + dz * dz);
		// 极轻微弹道抬角补偿低重力
		double arcLift = horiz * (getSpikeType() == TYPE_BONE_SPINE ? 0.045D : 0.025D);
		this.setThrowableHeading(dx, dy + arcLift, dz, speed, inaccuracy);
	}

	@Override
	protected float getGravityVelocity() {
		byte t = getSpikeType();
		if(t == TYPE_SILICA_SHARD) return 0.004F;
		return t == TYPE_BONE_SPINE ? 0.018F : 0.009F;
	}

	@Override
	public void onUpdate() {
		super.onUpdate();
		if(this.ticksExisted > this.maxLife) {
			this.setDead();
			return;
		}
		// 根据速度更新朝向，保证 3D 模型尖端始终对准飞行方向
		float horiz = MathHelper.sqrt_double(this.motionX * this.motionX + this.motionZ * this.motionZ);
		if(horiz > 0.001F || Math.abs(this.motionY) > 0.001D) {
			this.rotationYaw = (float) (Math.atan2(this.motionX, this.motionZ) * 180.0D / Math.PI);
			this.rotationPitch = (float) (Math.atan2(this.motionY, horiz) * 180.0D / Math.PI);
		}

		if(this.worldObj.isRemote && (this.ticksExisted % 2 == 0)) {
			if(getSpikeType() == TYPE_FLUORITE_SHARD) {
				this.worldObj.spawnParticle("happyVillager",
						this.posX + (this.rand.nextDouble() - 0.5D) * 0.18D,
						this.posY + (this.rand.nextDouble() - 0.5D) * 0.18D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 0.18D,
						0.0D, 0.01D, 0.0D);
			} else if(getSpikeType() == TYPE_SILICA_SHARD) {
				this.worldObj.spawnParticle("bubble",
						this.posX + (this.rand.nextDouble() - 0.5D) * 0.16D,
						this.posY + (this.rand.nextDouble() - 0.5D) * 0.16D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 0.16D,
						0.0D, 0.01D, 0.0D);
			} else {
				this.worldObj.spawnParticle("smoke",
						this.posX + (this.rand.nextDouble() - 0.5D) * 0.14D,
						this.posY + (this.rand.nextDouble() - 0.5D) * 0.14D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 0.14D,
						0.0D, 0.0D, 0.0D);
			}
		}
	}

	@Override
	protected void onImpact(MovingObjectPosition mop) {
		if(mop == null) return;
		EntityLivingBase thrower = this.getThrower();

		if(mop.entityHit != null) {
			Entity hit = mop.entityHit;
			if(hit == thrower) return;
			// 不误伤同阵营原生怪物
			if(hit instanceof EntityBoneSpider || hit instanceof EntityFluoriteGolem
					|| hit instanceof EntitySilicaWheel
					|| hit instanceof EntityEuropaFish || hit instanceof EntitySeabedCentipede
					|| hit instanceof EntityCentipedePart) {
				return;
			}

			if(!this.worldObj.isRemote) {
				byte st = getSpikeType();
				String dmgName = st == TYPE_FLUORITE_SHARD ? "mnga.fluorite_shard"
						: (st == TYPE_SILICA_SHARD ? "mnga.silica_shard" : "mnga.bone_spine");
				DamageSource ds = new EntityDamageSourceIndirect(
						dmgName,
						this, thrower != null ? thrower : this).setProjectile();
				boolean hurt = hit.attackEntityFrom(ds, this.damage);
				if(hurt && hit instanceof EntityLivingBase) {
					EntityLivingBase living = (EntityLivingBase) hit;
					if(st == TYPE_FLUORITE_SHARD) {
						living.addPotionEffect(new PotionEffect(Potion.poison.id, 80, 0));
					} else {
						living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 0));
					}
				}
				this.worldObj.playSoundAtEntity(this,
						st == TYPE_BONE_SPINE ? "mob.skeleton.hurt" : "random.glass",
						0.7F, 1.15F + this.rand.nextFloat() * 0.25F);
			}
			spawnImpactParticles();
			if(!this.worldObj.isRemote) this.setDead();
			return;
		}

		// 命中方块
		if(!this.worldObj.isRemote) {
			this.worldObj.playSoundAtEntity(this,
					getSpikeType() == TYPE_FLUORITE_SHARD ? "dig.glass" : "dig.stone",
					0.55F, 1.2F + this.rand.nextFloat() * 0.25F);
			this.setDead();
		} else {
			spawnImpactParticles();
		}
	}

	private void spawnImpactParticles() {
		if(!this.worldObj.isRemote) return;
		String p = (getSpikeType() == TYPE_FLUORITE_SHARD) ? "magicCrit" : "crit";
		for(int i = 0; i < 6; i++) {
			this.worldObj.spawnParticle(p,
					this.posX, this.posY, this.posZ,
					(this.rand.nextDouble() - 0.5D) * 0.25D,
					this.rand.nextDouble() * 0.20D,
					(this.rand.nextDouble() - 0.5D) * 0.25D);
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound nbt) {
		super.writeEntityToNBT(nbt);
		nbt.setByte("SpikeType", getSpikeType());
		nbt.setFloat("SpikeDmg", this.damage);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound nbt) {
		super.readEntityFromNBT(nbt);
		if(nbt.hasKey("SpikeType")) setSpikeType(nbt.getByte("SpikeType"));
		if(nbt.hasKey("SpikeDmg")) this.damage = nbt.getFloat("SpikeDmg");
	}
}
