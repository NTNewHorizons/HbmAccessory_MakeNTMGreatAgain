package com.makentmgreatagain.herosword;

import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/**
 * 英雄剑 14 阶+「对撞居合突刺」空间光效斩痕实体：
 * 在起点至终点（15~35 格）之间渲染一条高速衰减的高能对撞光束与螺旋光环，所有联机玩家同步可见。
 */
public class EntityHeroIaiBeam extends Entity implements IEntityAdditionalSpawnData {

	public double startX, startY, startZ;
	public double endX, endY, endZ;
	public int stage = 14;
	public float charge = 1.0F;
	public int maxLifeTicks = 14;

	public EntityHeroIaiBeam(World world) {
		super(world);
		this.noClip = true;
		this.ignoreFrustumCheck = true;
		this.setSize(0.5F, 0.5F);
	}

	public EntityHeroIaiBeam(World world, double sx, double sy, double sz,
			double ex, double ey, double ez, int stage, float charge) {
		this(world);
		this.startX = sx;
		this.startY = sy;
		this.startZ = sz;
		this.endX = ex;
		this.endY = ey;
		this.endZ = ez;
		this.stage = stage;
		this.charge = charge;
		this.maxLifeTicks = 12 + Math.round(charge * 6.0F);
		// 实体坐标放在光束中点，确保追踪半径覆盖整条 15~35 格斩痕
		double mx = (sx + ex) * 0.5D;
		double my = (sy + ey) * 0.5D;
		double mz = (sz + ez) * 0.5D;
		this.setPosition(mx, my, mz);
		this.prevPosX = this.lastTickPosX = mx;
		this.prevPosY = this.lastTickPosY = my;
		this.prevPosZ = this.lastTickPosZ = mz;
	}

	@Override
	protected void entityInit() {}

	@Override
	public void writeSpawnData(ByteBuf buf) {
		buf.writeDouble(this.startX);
		buf.writeDouble(this.startY);
		buf.writeDouble(this.startZ);
		buf.writeDouble(this.endX);
		buf.writeDouble(this.endY);
		buf.writeDouble(this.endZ);
		buf.writeByte(this.stage);
		buf.writeFloat(this.charge);
		buf.writeByte(this.maxLifeTicks);
	}

	@Override
	public void readSpawnData(ByteBuf buf) {
		this.startX = buf.readDouble();
		this.startY = buf.readDouble();
		this.startZ = buf.readDouble();
		this.endX = buf.readDouble();
		this.endY = buf.readDouble();
		this.endZ = buf.readDouble();
		this.stage = buf.readByte() & 0xFF;
		this.charge = buf.readFloat();
		this.maxLifeTicks = Math.max(8, buf.readByte() & 0xFF);
		double mx = (this.startX + this.endX) * 0.5D;
		double my = (this.startY + this.endY) * 0.5D;
		double mz = (this.startZ + this.endZ) * 0.5D;
		this.setPosition(mx, my, mz);
		this.prevPosX = this.lastTickPosX = mx;
		this.prevPosY = this.lastTickPosY = my;
		this.prevPosZ = this.lastTickPosZ = mz;
	}

	@Override
	public void onUpdate() {
		super.onUpdate();
		if(this.worldObj.isRemote && this.ticksExisted <= 3) {
			double dx = this.endX - this.startX;
			double dy = this.endY - this.startY;
			double dz = this.endZ - this.startZ;
			int samples = 14 + Math.round(this.charge * 12.0F);
			for(int i = 0; i < samples; i++) {
				double t = this.rand.nextDouble();
				double px = this.startX + dx * t + (this.rand.nextDouble() - 0.5D) * 0.55D;
				double py = this.startY + dy * t + (this.rand.nextDouble() - 0.5D) * 0.55D;
				double pz = this.startZ + dz * t + (this.rand.nextDouble() - 0.5D) * 0.55D;
				this.worldObj.spawnParticle(i % 2 == 0 ? "magicCrit" : "flame", px, py, pz, 0.0D, 0.03D, 0.0D);
			}
		}
		if(this.ticksExisted > this.maxLifeTicks) {
			this.setDead();
		}
	}

	@Override
	public boolean shouldRenderInPass(int pass) {
		return pass == 1;
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound tag) {
		this.setDead();
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound tag) {}
}
