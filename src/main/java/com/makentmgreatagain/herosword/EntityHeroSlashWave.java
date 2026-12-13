package com.makentmgreatagain.herosword;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 英雄剑穿透剑波 / 英雄圣斩 / 英雄鸣锋交叉双圣斩月牙剑气实体。
 */
public class EntityHeroSlashWave extends Entity {

	private static final int DW_STAGE     = 16;
	private static final int DW_HALFWIDTH = 17;
	private static final int DW_SANCTUM   = 18;
	private static final int DW_ROLL      = 19;

	private EntityPlayer owner;
	private ItemStack sourceSword;
	private float waveDamage = 60.0F;
	private float maxDistance = 14.0F;
	private float traveled = 0.0F;
	private boolean airHunter = false;
	private final Set<Integer> hitEntityIds = new HashSet<Integer>();

	public EntityHeroSlashWave(World world) {
		super(world);
		this.noClip = true;
		this.ignoreFrustumCheck = true;
		this.setSize(1.5F, 0.9F);
	}

	public EntityHeroSlashWave(World world, EntityPlayer owner, ItemStack sword, int stage,
			float damage, float maxDistance, float halfWidth, boolean sanctum, float rollDeg) {
		this(world);
		this.owner = owner;
		this.sourceSword = sword != null ? sword.copy() : null;
		this.waveDamage = damage;
		this.maxDistance = maxDistance;
		this.setStage(stage);
		this.setHalfWidth(halfWidth);
		this.setSanctum(sanctum);
		this.setRoll(rollDeg);

		NBTTagCompound g = HeroSwordGrowth.readSnapshot(sword, owner);
		this.airHunter = HeroSwordGrowth.hasMark(g, HeroSwordGrowth.MARK_AIR);

		Vec3 look = owner.getLookVec();
		double speed = (sanctum ? 1.55D : 1.35D) * (this.airHunter ? 1.20D : 1.0D);
		this.motionX = look.xCoord * speed;
		this.motionY = look.yCoord * speed;
		this.motionZ = look.zCoord * speed;

		this.rotationYaw = owner.rotationYaw;
		this.rotationPitch = owner.rotationPitch;
		this.prevRotationYaw = this.rotationYaw;
		this.prevRotationPitch = this.rotationPitch;

		this.setPosition(
				owner.posX + look.xCoord * 1.1D,
				owner.posY + owner.getEyeHeight() - 0.35D + look.yCoord * 1.1D,
				owner.posZ + look.zCoord * 1.1D);
	}

	@Override
	protected void entityInit() {
		this.dataWatcher.addObject(DW_STAGE, Integer.valueOf(12));
		this.dataWatcher.addObject(DW_HALFWIDTH, Float.valueOf(1.4F));
		this.dataWatcher.addObject(DW_SANCTUM, Byte.valueOf((byte) 0));
		this.dataWatcher.addObject(DW_ROLL, Float.valueOf(-18.0F));
	}

	public int getStage() { return this.dataWatcher.getWatchableObjectInt(DW_STAGE); }
	public void setStage(int stage) { this.dataWatcher.updateObject(DW_STAGE, Integer.valueOf(stage)); }

	public float getHalfWidth() { return this.dataWatcher.getWatchableObjectFloat(DW_HALFWIDTH); }
	public void setHalfWidth(float w) { this.dataWatcher.updateObject(DW_HALFWIDTH, Float.valueOf(w)); }

	public boolean isSanctum() { return this.dataWatcher.getWatchableObjectByte(DW_SANCTUM) != 0; }
	public void setSanctum(boolean sanctum) { this.dataWatcher.updateObject(DW_SANCTUM, Byte.valueOf((byte) (sanctum ? 1 : 0))); }

	public float getRoll() { return this.dataWatcher.getWatchableObjectFloat(DW_ROLL); }
	public void setRoll(float roll) { this.dataWatcher.updateObject(DW_ROLL, Float.valueOf(roll)); }

	@Override
	public void onUpdate() {
		this.lastTickPosX = this.posX;
		this.lastTickPosY = this.posY;
		this.lastTickPosZ = this.posZ;
		this.prevRotationYaw = this.rotationYaw;
		this.prevRotationPitch = this.rotationPitch;

		super.onUpdate();

		this.posX += this.motionX;
		this.posY += this.motionY;
		this.posZ += this.motionZ;

		double step = Math.sqrt(this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ);
		this.traveled += (float) step;

		if(!this.worldObj.isRemote) {
			if(this.traveled >= this.maxDistance || this.ticksExisted > 30 || step < 0.05D) {
				this.setDead();
				return;
			}
			checkHits();
		} else {
			spawnTrailParticles();
			if(this.ticksExisted > 32) {
				this.setDead();
			}
		}
	}

	private void checkHits() {
		float hw = getHalfWidth();
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				this.posX - hw, this.posY - 1.15D, this.posZ - hw,
				this.posX + hw, this.posY + 1.15D, this.posZ + hw);

		@SuppressWarnings("unchecked")
		List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		for(EntityLivingBase target : list) {
			if(target == null || !target.isEntityAlive()) continue;
			if(target == this.owner) continue;
			if(this.owner != null && (target == this.owner.ridingEntity || target.riddenByEntity == this.owner)) continue;
			if(target instanceof EntityTameable && ((EntityTameable) target).isTamed()) {
				EntityLivingBase petOwner = ((EntityTameable) target).getOwner();
				if(petOwner == this.owner) continue;
			}
			if(!this.hitEntityIds.add(Integer.valueOf(target.getEntityId()))) continue;

			float dmg = this.waveDamage;
			if(this.airHunter && HeroSwordGrowth.isAirborneTarget(target)) {
				dmg *= 1.25F;
			}

			DamageSource src = this.owner != null
					? DamageSource.causePlayerDamage(this.owner)
					: DamageSource.magic;
			boolean hit;
			HeroSwordWorldEvents.enterSuppressedDamage();
			try {
				target.hurtResistantTime = 0;
				hit = target.attackEntityFrom(src, dmg);
			} finally {
				HeroSwordWorldEvents.exitSuppressedDamage();
			}
			if(hit) {
				if(this.owner != null && this.sourceSword != null && this.sourceSword.getItem() instanceof ItemHeroSword) {
					ItemHeroSword sword = (ItemHeroSword) this.sourceSword.getItem();
					sword.hitEntity(this.sourceSword, target, this.owner);
					ItemStack held = this.owner.getHeldItem();
					if(held != null && held.getItem() instanceof ItemHeroSword) {
						HeroSwordGrowth.addSkillBreakIn(this.owner, held, ((ItemHeroSword) held.getItem()).stage);
					}
				}
				if(isSanctum()) {
					double len = Math.max(0.01D, Math.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ));
					target.motionX += (this.motionX / len) * 0.45D;
					target.motionY += 0.18D;
					target.motionZ += (this.motionZ / len) * 0.45D;
				}
			}
		}
	}

	private void spawnTrailParticles() {
		if((this.ticksExisted & 1) != 0) return;
		float hw = getHalfWidth();
		float yawRad = (float) Math.toRadians(this.rotationYaw);
		double rx = MathHelper.cos(yawRad);
		double rz = MathHelper.sin(yawRad);
		int n = isSanctum() ? 5 : 3;
		String p = isSanctum() ? "magicCrit" : (getStage() == 14 ? "flame" : "portal");
		for(int i = 0; i < n; i++) {
			double side = (this.rand.nextDouble() * 2.0D - 1.0D) * hw;
			double px = this.posX + rx * side;
			double py = this.posY + (this.rand.nextDouble() - 0.5D) * 0.45D;
			double pz = this.posZ + rz * side;
			this.worldObj.spawnParticle(p, px, py, pz, 0.0D, 0.01D, 0.0D);
		}
	}

	@Override
	public boolean shouldRenderInPass(int pass) {
		return pass == 1;
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound tag) {
		this.waveDamage = tag.getFloat("dmg");
		this.maxDistance = tag.getFloat("maxD");
		this.traveled = tag.getFloat("trav");
		this.airHunter = tag.getBoolean("airH");
		setStage(tag.getInteger("stage"));
		setHalfWidth(tag.getFloat("hw"));
		setSanctum(tag.getBoolean("sanctum"));
		setRoll(tag.hasKey("roll") ? tag.getFloat("roll") : -18.0F);
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound tag) {
		tag.setFloat("dmg", this.waveDamage);
		tag.setFloat("maxD", this.maxDistance);
		tag.setFloat("trav", this.traveled);
		tag.setBoolean("airH", this.airHunter);
		tag.setInteger("stage", getStage());
		tag.setFloat("hw", getHalfWidth());
		tag.setBoolean("sanctum", isSanctum());
		tag.setFloat("roll", getRoll());
	}
}
