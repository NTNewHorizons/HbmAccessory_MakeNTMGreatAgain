package com.makentmgreatagain.europa.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;

/**
 * 渊底酸蜈单个体节的子实体碰撞与受击框：
 * <ul>
 *   <li>每个体节均具备独立的 1 格宽实体碰撞箱（{@code 0.92 × 0.68}），玩家与其他生物无法穿体而过；</li>
 *   <li>玩家近战挥砍、箭矢、HBM 枪械弹药与爆炸命中任意体节时，均经 {@link IEntityMultiPart} 转发扣血至酸蜈本体。</li>
 * </ul>
 */
public class EntityCentipedePart extends EntityDragonPart {

	public final int segmentIndex;
	private final EntitySeabedCentipede owner;
	public boolean active = true;

	public EntityCentipedePart(EntitySeabedCentipede owner, int segmentIndex, float width, float height) {
		super(owner, "segment_" + segmentIndex, width, height);
		this.owner = owner;
		this.segmentIndex = segmentIndex;
		this.preventEntitySpawning = false;
	}

	public void setPartSize(float width, float height) {
		this.setSize(width, height);
	}

	@Override
	public boolean canBeCollidedWith() {
		return this.active && this.isEntityAlive();
	}

	@Override
	public boolean isEntityAlive() {
		return this.active && !this.isDead && this.owner != null && !this.owner.isDead
				&& this.owner.isEntityAlive() && this.owner.deathTime <= 0;
	}

	@Override
	public boolean canBePushed() {
		return false;
	}

	@Override
	public AxisAlignedBB getCollisionBox(Entity other) {
		// 玩家与其他实体碰触体节不会产生任何推挤或伤害效果
		return null;
	}

	@Override
	public AxisAlignedBB getBoundingBox() {
		return null;
	}

	@Override
	public void applyEntityCollision(Entity entity) {
		// 触碰体节无任何效果
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if(this.isEntityInvulnerable() || this.owner == null) return false;
		return this.owner.attackEntityFromPart(this, source, amount);
	}

	@Override
	public boolean isEntityEqual(Entity other) {
		return this == other || this.owner == other;
	}
}
