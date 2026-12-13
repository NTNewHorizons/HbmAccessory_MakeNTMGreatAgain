package com.makentmgreatagain.herosword;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * 9 阶及以上英雄剑的防爆防烧掉落物实体。
 *
 * <p>免疫火焰、岩浆、普通爆炸、核爆冲击波与欧罗巴酸海腐蚀，
 * 确保玩家把「英雄剑(晶化)」丢在核爆中心 0~10 格内时不会被气化，
 * 而是顺利淬炼蜕变为「英雄剑(核淬)」。</p>
 */
public class EntityItemHeroSword extends EntityItem {

	public EntityItemHeroSword(World world) {
		super(world);
		this.isImmuneToFire = true;
		this.lifespan = 72000;
	}

	public EntityItemHeroSword(World world, double x, double y, double z, ItemStack stack) {
		super(world, x, y, z, stack);
		this.isImmuneToFire = true;
		this.lifespan = 72000;
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		// 免疫一切非虚空伤害（火焰、岩浆、普通爆炸、核爆、酸海、仙人掌等）
		if(source == DamageSource.outOfWorld) {
			return super.attackEntityFrom(source, amount);
		}
		return false;
	}

	@Override
	protected void dealFireDamage(int amount) {
		// 免疫火焰与岩浆烧毁
	}

	@Override
	public void setFire(int seconds) {
		// 不着火
	}

	@Override
	public void onUpdate() {
		super.onUpdate();
		this.isImmuneToFire = true;
		if(this.worldObj.isRemote && (this.ticksExisted & 3) == 0) {
			ItemStack stack = this.getEntityItem();
			if(stack != null && stack.getItem() instanceof ItemHeroSword) {
				ItemHeroSword sword = (ItemHeroSword) stack.getItem();
				String p = sword.stage == 10 ? "flame"
						: (sword.stage == 16 ? "magicCrit" : "portal");
				this.worldObj.spawnParticle(p,
						this.posX + (this.rand.nextDouble() - 0.5D) * 0.45D,
						this.posY + 0.25D + this.rand.nextDouble() * 0.35D,
						this.posZ + (this.rand.nextDouble() - 0.5D) * 0.45D,
						0.0D, 0.03D, 0.0D);
			}
		}
	}
}
