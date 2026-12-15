package com.makentmgreatagain.forgesword;

import com.hbm.blocks.machine.NTMAnvil;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 架设在 HBM 分级铁砧（{@link NTMAnvil}）顶面的防拾取剑胚展示实体。
 * <p>1.7.10 无副手方案：玩家 Shift+右键铁砧将剑胚固定于此，再手持 HBM 粉碎锤直接敲击锻打；
 * 铁砧被拆毁时自动安全掉落剑胚。</p>
 */
public class EntityAnvilSword extends Entity {

	private static final int DW_STACK  = 10;
	private static final int DW_FACING = 11;

	private int anvilX;
	private int anvilY;
	private int anvilZ;

	public EntityAnvilSword(World world) {
		super(world);
		this.setSize(0.85F, 0.25F);
		this.isImmuneToFire = true;
		this.noClip = true;
	}

	public EntityAnvilSword(World world, int ax, int ay, int az, int anvilMeta, ItemStack sword) {
		this(world);
		this.anvilX = ax;
		this.anvilY = ay;
		this.anvilZ = az;
		this.setPosition(ax + 0.5D, ay + 1.02D, az + 0.5D);
		this.setAnvilFacing(anvilMeta);
		this.setSwordStack(sword);
	}

	@Override
	protected void entityInit() {
		this.dataWatcher.addObjectByDataType(DW_STACK, 5); // ItemStack
		this.dataWatcher.addObject(DW_FACING, Byte.valueOf((byte) 2));
	}

	public ItemStack getSwordStack() {
		return this.dataWatcher.getWatchableObjectItemStack(DW_STACK);
	}

	public void setSwordStack(ItemStack stack) {
		if(stack != null) {
			this.dataWatcher.updateObject(DW_STACK, stack.copy());
			this.dataWatcher.setObjectWatched(DW_STACK);
		}
	}

	public int getAnvilFacing() {
		return this.dataWatcher.getWatchableObjectByte(DW_FACING) & 0xFF;
	}

	public void setAnvilFacing(int meta) {
		this.dataWatcher.updateObject(DW_FACING, Byte.valueOf((byte) meta));
	}

	public int getAnvilX() { return this.anvilX; }
	public int getAnvilY() { return this.anvilY; }
	public int getAnvilZ() { return this.anvilZ; }

	@Override
	public boolean canBeCollidedWith() {
		return true;
	}

	@Override
	public boolean canBePushed() {
		return false;
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		// 铁砧上的剑胚不吃普通攻击伤害；粉碎锤敲击由 ForgeSwordEventHandler 拦截处理
		return false;
	}

	@Override
	public void onUpdate() {
		super.onUpdate();
		this.motionX = 0.0D;
		this.motionY = 0.0D;
		this.motionZ = 0.0D;

		if(this.worldObj.isRemote) return;

		ItemStack stack = getSwordStack();
		if(stack == null || !(stack.getItem() instanceof ItemCustomForgeSword)) {
			this.setDead();
			return;
		}

		// 若下方不再是 HBM 分级铁砧，自动安全吐出剑胚
		int bx = MathHelper.floor_double(this.posX);
		int by = MathHelper.floor_double(this.posY - 0.25D);
		int bz = MathHelper.floor_double(this.posZ);
		Block below = this.worldObj.getBlock(bx, by, bz);
		if(!(below instanceof NTMAnvil)) {
			dropSwordAndRemove();
			return;
		}
		this.anvilX = bx;
		this.anvilY = by;
		this.anvilZ = bz;

		// 每秒同步一次自然冷却后的温度到客户端
		if((this.ticksExisted % 20) == 0) {
			float cur = ItemCustomForgeSword.getCurrentTempC(stack, this.worldObj);
			if(cur > ItemCustomForgeSword.AMBIENT_TEMP_C + 0.5F) {
				ItemCustomForgeSword.setCurrentTempC(stack, cur, this.worldObj);
				setSwordStack(stack);
			}
		}
	}

	public void dropSwordAndRemove() {
		if(!this.worldObj.isRemote) {
			ItemStack stack = getSwordStack();
			if(stack != null) {
				EntityItem drop = new EntityItem(this.worldObj, this.posX, this.posY + 0.15D, this.posZ, stack.copy());
				drop.delayBeforeCanPickup = 5;
				this.worldObj.spawnEntityInWorld(drop);
			}
		}
		this.setDead();
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound nbt) {
		this.anvilX = nbt.getInteger("AnvilX");
		this.anvilY = nbt.getInteger("AnvilY");
		this.anvilZ = nbt.getInteger("AnvilZ");
		setAnvilFacing(nbt.getByte("Facing"));
		if(nbt.hasKey("Sword")) {
			ItemStack st = ItemStack.loadItemStackFromNBT(nbt.getCompoundTag("Sword"));
			if(st != null) setSwordStack(st);
		}
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound nbt) {
		nbt.setInteger("AnvilX", this.anvilX);
		nbt.setInteger("AnvilY", this.anvilY);
		nbt.setInteger("AnvilZ", this.anvilZ);
		nbt.setByte("Facing", (byte) getAnvilFacing());
		ItemStack st = getSwordStack();
		if(st != null) {
			NBTTagCompound tag = new NBTTagCompound();
			st.writeToNBT(tag);
			nbt.setTag("Sword", tag);
		}
	}
}
