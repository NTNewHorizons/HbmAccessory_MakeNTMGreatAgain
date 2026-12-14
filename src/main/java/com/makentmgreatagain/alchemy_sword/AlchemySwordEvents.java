package com.makentmgreatagain.alchemy_sword;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.player.PlayerPickupXpEvent;

/**
 * 淬炼魔剑事件监听：
 * <ol>
 *   <li>{@link PlayerPickupXpEvent}：主手持剑且未满阶段时，优先吸收经验球直接为剑身晋升；</li>
 *   <li>{@link LivingHealEvent} / {@link LivingUpdateEvent}：驱动禁疗百分比流血词条；</li>
 *   <li>{@link LivingFallEvent}：驱动挑飞坠落真伤词条。</li>
 * </ol>
 */
public class AlchemySwordEvents {

	public static final String NBT_BLEED_TICKS    = "mngaAlcBleedTicks";
	public static final String NBT_BLEED_PCT      = "mngaAlcBleedPct";
	public static final String NBT_BLEED_ATTACKER = "mngaAlcBleedAtk";

	public static final String NBT_LAUNCH_UNTIL    = "mngaAlcLaunchUntil";
	public static final String NBT_LAUNCH_BONUS    = "mngaAlcLaunchBonus";
	public static final String NBT_LAUNCH_ATTACKER = "mngaAlcLaunchAtk";

	@SubscribeEvent(priority = EventPriority.HIGH)
	public void onPlayerPickupXp(PlayerPickupXpEvent event) {
		if(event == null || event.entityPlayer == null || event.orb == null) return;
		EntityPlayer player = event.entityPlayer;
		if(player.worldObj == null || player.worldObj.isRemote) return;

		ItemStack held = player.getHeldItem();
		if(held == null || !(held.getItem() instanceof ItemAlchemySword)) return;
		if(AlchemySwordGrowth.isMaxStage(held)) return;

		int xpVal = event.orb.xpValue;
		if(xpVal <= 0) return;

		int absorbed = AlchemySwordGrowth.addXp(held, xpVal, player);
		if(absorbed > 0) {
			event.orb.xpValue = 0;
			event.orb.setDead();
			event.setCanceled(true);
			player.worldObj.playSoundAtEntity(player, "random.orb", 0.25F,
					0.9F + player.worldObj.rand.nextFloat() * 0.4F);
		}
	}

	@SubscribeEvent
	public void onLivingHeal(LivingHealEvent event) {
		if(event == null || event.entityLiving == null || event.entityLiving.worldObj == null) return;
		if(event.entityLiving.worldObj.isRemote) return;
		NBTTagCompound ed = event.entityLiving.getEntityData();
		if(ed.getInteger(NBT_BLEED_TICKS) > 0) {
			event.setCanceled(true);
		}
	}

	@SubscribeEvent
	public void onLivingUpdate(LivingUpdateEvent event) {
		if(event == null || event.entityLiving == null || event.entityLiving.worldObj == null) return;
		EntityLivingBase ent = event.entityLiving;
		if(ent.worldObj.isRemote || ent.isDead) return;

		NBTTagCompound ed = ent.getEntityData();
		int ticks = ed.getInteger(NBT_BLEED_TICKS);
		if(ticks <= 0) return;

		ticks--;
		if(ticks <= 0) {
			ed.removeTag(NBT_BLEED_TICKS);
			ed.removeTag(NBT_BLEED_PCT);
			ed.removeTag(NBT_BLEED_ATTACKER);
			return;
		}
		ed.setInteger(NBT_BLEED_TICKS, ticks);

		// 每秒（20 ticks）扣一次百分比流血
		if(ticks % 20 == 0) {
			float pct = Math.max(0.01F, Math.min(0.05F, ed.getFloat(NBT_BLEED_PCT)));
			float cut = Math.min(25.0F, Math.max(1.0F, ent.getMaxHealth() * pct));
			EntityLivingBase attacker = resolveLiving(ent, ed.getInteger(NBT_BLEED_ATTACKER));
			ItemAlchemySword.applyDirectHealthCut(ent, attacker, cut);
		}
	}

	@SubscribeEvent
	public void onLivingFall(LivingFallEvent event) {
		if(event == null || event.entityLiving == null || event.entityLiving.worldObj == null) return;
		EntityLivingBase ent = event.entityLiving;
		if(ent.worldObj.isRemote || ent.isDead) return;

		NBTTagCompound ed = ent.getEntityData();
		long until = ed.getLong(NBT_LAUNCH_UNTIL);
		if(until <= 0L) return;

		long now = ent.worldObj.getTotalWorldTime();
		float bonus = ed.getFloat(NBT_LAUNCH_BONUS);
		int atkId = ed.getInteger(NBT_LAUNCH_ATTACKER);

		ed.removeTag(NBT_LAUNCH_UNTIL);
		ed.removeTag(NBT_LAUNCH_BONUS);
		ed.removeTag(NBT_LAUNCH_ATTACKER);

		if(now <= until && event.distance >= 1.8F && bonus > 0.0F) {
			float fallBonus = Math.min(35.0F, bonus + event.distance * 1.5F);
			EntityLivingBase attacker = resolveLiving(ent, atkId);
			ItemAlchemySword.applyDirectHealthCut(ent, attacker, fallBonus);
		}
	}

	private static EntityLivingBase resolveLiving(EntityLivingBase ref, int entityId) {
		if(ref == null || ref.worldObj == null || entityId <= 0) return null;
		Entity e = ref.worldObj.getEntityByID(entityId);
		return (e instanceof EntityLivingBase) ? (EntityLivingBase) e : null;
	}
}
