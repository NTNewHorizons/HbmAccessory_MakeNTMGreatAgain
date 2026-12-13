package com.makentmgreatagain.europa;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;

/**
 * 火山热液喷口 TileEntity：
 * <ul>
 *   <li>每隔 8 秒（160 tick）向上喷发随机 <b>4~11 格</b>高温热液射流（双端按同一周期哈希确定高度，伤害判定与视觉高度严格同步，遇实心顶盖截断）；</li>
 *   <li>喷发视觉走 HBM 原生平滑体积粒子（消除原版 cloud/reddust 锯齿白点渲染瑕疵）；</li>
 *   <li>喷发期间对接触高温射流的非创造生物每 0.5 秒造成 2.0 点（即 4 滴血/秒）无视护甲与减伤的直接扣血。</li>
 * </ul>
 */
public class TileEntityHydrothermalVent extends TileEntity {

	/** 喷发周期：8 秒 = 160 ticks */
	public static final int CYCLE_TICKS = 160;
	/** 单次高温射流持续时间：2.5 秒 = 50 ticks */
	public static final int ERUPT_TICKS = 50;
	/** 喷发前预兆冒烟时长：0.75 秒 = 15 ticks */
	private static final int WARN_TICKS = 15;
	/** 随机喷射高度范围：4 ~ 11 格（含两端） */
	public static final int MIN_JET_HEIGHT = 4;
	public static final int MAX_JET_HEIGHT = 11;

	/** 无视护甲与减伤的高温射流直接伤害源 */
	public static final DamageSource DMG_HYDROTHERMAL_JET = new DamageSource("mnga.hydrothermal_jet")
			.setDamageBypassesArmor()
			.setDamageIsAbsolute();

	private static final String TAG_LAST_JET_HIT = "mnga.ventJetHitTick";

	private int cachedPhase = -1;

	private int getPhaseOffset() {
		if(this.cachedPhase < 0) {
			int h = (this.xCoord * 73856093) ^ (this.yCoord * 19349663) ^ (this.zCoord * 83492791);
			this.cachedPhase = Math.abs(h % CYCLE_TICKS);
		}
		return this.cachedPhase;
	}

	/** 计算本轮喷发的确定性随机目标高度（4~11 格），双端完全一致。 */
	private int getCycleTargetHeight(long cycleIndex) {
		long h = (this.xCoord * 341873128712L) ^ (this.zCoord * 132897987541L) ^ (this.yCoord * 19349663L) ^ (cycleIndex * 0x9E3779B97F4A7C15L);
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h ^= (h >>> 31);
		int span = MAX_JET_HEIGHT - MIN_JET_HEIGHT + 1; // 8 (4..11)
		return MIN_JET_HEIGHT + (int) ((h & 0x7FFFFFFFL) % span);
	}

	@Override
	public void updateEntity() {
		if(this.worldObj == null) return;

		long adjusted = this.worldObj.getTotalWorldTime() + getPhaseOffset();
		long cycleIndex = adjusted / CYCLE_TICKS;
		int cycleTick = (int) (adjusted % CYCLE_TICKS);

		if(this.worldObj.isRemote) {
			if(cycleTick >= CYCLE_TICKS - WARN_TICKS) {
				com.makentmgreatagain.MakeNTMGreatAgain.proxy.tickHydrothermalVentWarning(
						this.worldObj, this.xCoord, this.yCoord, this.zCoord,
						cycleTick == CYCLE_TICKS - WARN_TICKS);
			} else if(cycleTick < ERUPT_TICKS) {
				int jetH = computeJetHeight(getCycleTargetHeight(cycleIndex));
				if(jetH > 0) {
					com.makentmgreatagain.MakeNTMGreatAgain.proxy.tickHydrothermalVentJet(
							this.worldObj, this.xCoord, this.yCoord, this.zCoord, cycleTick, jetH);
				}
			}
		} else if(cycleTick < ERUPT_TICKS) {
			updateServerDamage(this.worldObj.getTotalWorldTime(), cycleTick, cycleIndex);
		}
	}

	/** 计算当前射流可喷射的实际高度（上限为本轮 4~11 格随机高度，遇不透明实心顶盖截断）。 */
	private int computeJetHeight(int maxHeight) {
		for(int dy = 1; dy <= maxHeight; dy++) {
			int ty = this.yCoord + dy;
			if(ty >= 255) return dy - 1;
			Block b = this.worldObj.getBlock(this.xCoord, ty, this.zCoord);
			if(b != null && b.isOpaqueCube()) {
				return dy - 1;
			}
		}
		return maxHeight;
	}

	@SuppressWarnings("unchecked")
	private void updateServerDamage(long worldTick, int cycleTick, long cycleIndex) {
		// 每 10 ticks (0.5 秒) 扣 2.0 HP = 4 滴血/秒（无视护甲直接扣血）
		if((cycleTick % 10) != 0) return;

		int jetH = computeJetHeight(getCycleTargetHeight(cycleIndex));
		if(jetH <= 0) return;

		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
				this.xCoord - 0.15D, this.yCoord + 0.85D, this.zCoord - 0.15D,
				this.xCoord + 1.15D, this.yCoord + 1.0D + jetH, this.zCoord + 1.15D);
		List<EntityLivingBase> victims = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
		if(victims == null || victims.isEmpty()) return;

		for(int i = 0; i < victims.size(); i++) {
			EntityLivingBase living = victims.get(i);
			if(living == null || !living.isEntityAlive()) continue;
			if(living instanceof com.makentmgreatagain.europa.entity.EntityEuropaFish
					|| living instanceof com.makentmgreatagain.europa.entity.EntitySeabedCentipede
					|| living instanceof com.makentmgreatagain.europa.entity.EntityBoneSpider
					|| living instanceof com.makentmgreatagain.europa.entity.EntityFluoriteGolem
					|| living instanceof com.makentmgreatagain.europa.entity.EntitySilicaWheel
					|| living instanceof com.makentmgreatagain.europa.entity.EntityAcidPitcher) continue;
			if(living instanceof EntityPlayer && ((EntityPlayer) living).capabilities.isCreativeMode) continue;

			NBTTagCompound ed = living.getEntityData();
			long lastHit = ed.getLong(TAG_LAST_JET_HIT);
			if(worldTick - lastHit < 10L) continue;
			ed.setLong(TAG_LAST_JET_HIT, worldTick);

			living.hurtResistantTime = 0;
			living.attackEntityFrom(DMG_HYDROTHERMAL_JET, 2.0F);
		}
	}
}
