package com.makentmgreatagain.herosword;

import java.util.List;

import com.hbm.handler.ability.IWeaponAbility;
import com.hbm.items.tool.ItemSwordAbility;
import com.hbm.util.i18n.I18nUtil;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 英雄剑系列（16 阶陪伴成长武器）。
 */
public class ItemHeroSword extends ItemSwordAbility {

	public static final int SKILL_NONE    = 0;
	public static final int SKILL_DASH    = 1;
	public static final int SKILL_WAVE    = 2;
	public static final int SKILL_SANCTUM = 3;

	public static final String NBT_SKILL_READY_TICK = "mngaHeroSkillReady";
	public static final String NBT_SKILL_ANIM_UNTIL = "mngaHeroSkillAnimUntil";
	public static final String NBT_SKILL_ANIM_KIND  = "mngaHeroSkillAnimKind";

	public final int stage;
	public int skillType = SKILL_NONE;
	public int baseCooldownTicks = 0;

	// 客户端视觉与手持动画参数
	public float glowR = 0.7F;
	public float glowG = 0.85F;
	public float glowB = 1.0F;
	public float secR  = 0.7F;
	public float secG  = 0.85F;
	public float secB  = 1.0F;
	public boolean hasSecondaryColor = false;
	public float glowIntensity = 0.0F;
	public float handScale = 1.30F;

	public ItemHeroSword(int stage, float damage, double movement, ToolMaterial material) {
		super(damage, movement, material);
		this.stage = stage;
		this.setMaxDamage(0);
		this.setMaxStackSize(1);
	}

	public ItemHeroSword setVisual(float r, float g, float b, float glowIntensity, float handScale) {
		this.glowR = r;
		this.glowG = g;
		this.glowB = b;
		this.secR = r;
		this.secG = g;
		this.secB = b;
		this.glowIntensity = glowIntensity;
		this.handScale = handScale;
		return this;
	}

	public ItemHeroSword setSecondaryColor(float r, float g, float b) {
		this.secR = r;
		this.secG = g;
		this.secB = b;
		this.hasSecondaryColor = true;
		return this;
	}

	public ItemHeroSword setActiveSkill(int skillType, int cooldownTicks) {
		this.skillType = skillType;
		this.baseCooldownTicks = cooldownTicks;
		return this;
	}

	@Override
	public ItemHeroSword addAbility(IWeaponAbility weaponAbility, int level) {
		super.addAbility(weaponAbility, level);
		return this;
	}

	@Override
	public ItemHeroSword setRarity(EnumRarity rarity) {
		super.setRarity(rarity);
		return this;
	}

	public float getBaseDamage() {
		return this.damage;
	}

	@Override
	public boolean isDamageable() {
		return false;
	}

	/** 用原版 MC 耐久条样式显示右键技能冷却（冷却中出现，满绿即就绪并自动隐藏，不消耗真实耐久） */
	@Override
	@SideOnly(Side.CLIENT)
	public boolean showDurabilityBar(ItemStack stack) {
		if(this.skillType == SKILL_NONE) return false;
		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.theWorld == null) return false;
		return getCooldownFraction(stack, mc.theWorld, mc.thePlayer) > 0.001F;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public double getDurabilityForDisplay(ItemStack stack) {
		if(this.skillType == SKILL_NONE) return 0.0D;
		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.theWorld == null) return 0.0D;
		return (double) getCooldownFraction(stack, mc.theWorld, mc.thePlayer);
	}

	/* ===================== 技能冷却与伤害计算 ===================== */

	public int getEffectiveCooldown(ItemStack stack, EntityPlayer player) {
		if(this.baseCooldownTicks <= 0) return 0;
		NBTTagCompound g = HeroSwordGrowth.readSnapshot(stack, player);
		double mult = HeroSwordGrowth.getLevelCooldownMultiplier(g);
		return Math.max(20, (int) Math.round(this.baseCooldownTicks * mult));
	}

	public float getCooldownFraction(ItemStack stack, World world, EntityPlayer player) {
		if(this.skillType == SKILL_NONE || world == null || stack == null || !stack.hasTagCompound()) return 0.0F;
		long ready = stack.getTagCompound().getLong(NBT_SKILL_READY_TICK);
		long remain = ready - world.getTotalWorldTime();
		if(remain <= 0L) return 0.0F;
		int cd = Math.max(1, getEffectiveCooldown(stack, player));
		float f = (float) remain / (float) cd;
		return f > 1.0F ? 1.0F : f;
	}

	/** 供技能（突进斩击/穿透剑波/英雄圣斩）计算含历练与开锋后的伤害 */
	public float computeScaledSkillDamage(ItemStack stack, EntityPlayer player, float skillMult) {
		NBTTagCompound g = HeroSwordGrowth.readSnapshot(stack, player);
		float lvMult = HeroSwordGrowth.getLevelDamageMultiplier(g);
		float bkMult = HeroSwordGrowth.getBreakInDamageMultiplier(g, this.stage);
		return this.damage * skillMult * lvMult * bkMult;
	}

	/* ===================== 持有更新：陪伴成长双向同步 ===================== */

	@Override
	public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean held) {
		if(world.isRemote || !(entity instanceof EntityPlayer)) return;
		if((entity.ticksExisted & 7) != 0) return;

		HeroSwordGrowth.syncPlayerAndStack((EntityPlayer) entity, stack);
	}

	/* ===================== 挥剑手感音效反馈 ===================== */

	@Override
	public boolean onEntitySwing(EntityLivingBase entityLiving, ItemStack stack) {
		if(entityLiving != null && entityLiving.worldObj != null && !entityLiving.worldObj.isRemote
				&& !entityLiving.isSwingInProgress && this.stage >= 3) {
			if(this.stage >= 13) {
				entityLiving.worldObj.playSoundAtEntity(entityLiving, "random.bow", 0.28F, 0.92F + entityLiving.getRNG().nextFloat() * 0.14F);
				if(this.stage == 16) {
					entityLiving.worldObj.playSoundAtEntity(entityLiving, "random.orb", 0.12F, 1.75F + entityLiving.getRNG().nextFloat() * 0.20F);
				}
			} else if(this.stage >= 8) {
				entityLiving.worldObj.playSoundAtEntity(entityLiving, "random.bow", 0.24F, 1.15F + entityLiving.getRNG().nextFloat() * 0.14F);
			} else {
				entityLiving.worldObj.playSoundAtEntity(entityLiving, "random.bow", 0.18F, 1.42F + entityLiving.getRNG().nextFloat() * 0.16F);
			}
		}
		return super.onEntitySwing(entityLiving, stack);
	}

	/* ===================== 近战命中（无限耐久 + HBM 词条）===================== */

	@Override
	public boolean hitEntity(ItemStack stack, EntityLivingBase victim, EntityLivingBase attacker) {
		if(!attacker.worldObj.isRemote && attacker instanceof EntityPlayer && canOperate(stack)) {
			super.hitEntity(stack, victim, attacker);
			if(stack.getItemDamage() != 0) stack.setItemDamage(0);
		}
		return true;
	}

	/* ===================== 右键主动技 & 9 阶+ 潜行瞬时弹反 ===================== */

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		long now = world.getTotalWorldTime();
		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		NBTTagCompound tag = stack.getTagCompound();

		// 9~16 阶：潜行 + 右键触发 0.35 秒（7 tick）瞬时弹反架势（独立 2.5 秒小冷却）
		if(this.stage >= 9 && player.isSneaking()) {
			long parryCd = tag.getLong(HeroSwordGrowth.NBT_PARRY_CD_UNTIL);
			if(now >= parryCd) {
				tag.setLong(HeroSwordGrowth.NBT_PARRY_UNTIL, now + 7L);
				tag.setLong(HeroSwordGrowth.NBT_PARRY_CD_UNTIL, now + 50L);
				if(!world.isRemote) {
					world.playSoundAtEntity(player, "random.click", 0.55F, 1.55F);
				}
				return stack;
			}
		}

		if(this.skillType == SKILL_NONE) {
			return super.onItemRightClick(stack, world, player);
		}

		long readyTick = tag.getLong(NBT_SKILL_READY_TICK);
		if(now < readyTick) {
			return stack;
		}

		int cd = getEffectiveCooldown(stack, player);
		tag.setLong(NBT_SKILL_READY_TICK, now + cd);
		tag.setLong(NBT_SKILL_ANIM_UNTIL, now + 12L);
		tag.setInteger(NBT_SKILL_ANIM_KIND, this.skillType);
		player.swingItem();

		if(!world.isRemote) {
			if(this.skillType == SKILL_DASH) {
				executeDashSlash(stack, world, player);
			} else if(this.skillType == SKILL_WAVE) {
				executeSlashWave(stack, world, player, false);
			} else if(this.skillType == SKILL_SANCTUM) {
				executeSlashWave(stack, world, player, true);
			}
		} else {
			spawnClientSkillParticles(world, player, this.skillType);
		}
		return stack;
	}

	private void executeDashSlash(ItemStack stack, World world, EntityPlayer player) {
		Vec3 look = player.getLookVec();
		double hLen = Math.sqrt(look.xCoord * look.xCoord + look.zCoord * look.zCoord);
		double dx = hLen > 1.0E-4D ? look.xCoord / hLen : 0.0D;
		double dz = hLen > 1.0E-4D ? look.zCoord / hLen : 0.0D;

		int mom = HeroSwordGrowth.getMomentum(stack, world);
		boolean fullSpin = (mom >= 5);
		if(fullSpin) {
			HeroSwordGrowth.clearMomentum(stack);
		}

		player.motionX = dx * 1.45D;
		player.motionY = Math.max(player.motionY, 0.24D);
		player.motionZ = dz * 1.45D;
		player.fallDistance = 0.0F;
		player.velocityChanged = true;

		world.playSoundAtEntity(player, "mob.irongolem.throw", 0.9F, fullSpin ? 1.55F : 1.35F);

		double radius = fullSpin ? 4.0D : 2.6D;
		double cx = player.posX + dx * (fullSpin ? 2.2D : 2.6D);
		double cy = player.posY + 1.0D;
		double cz = player.posZ + dz * (fullSpin ? 2.2D : 2.6D);
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(cx - radius, cy - 1.5D, cz - radius, cx + radius, cy + 1.8D, cz + radius);
		@SuppressWarnings("unchecked")
		List<EntityLivingBase> targets = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
		float dmg = computeScaledSkillDamage(stack, player, fullSpin ? 1.65F : 1.35F);
		boolean hitAny = false;
		for(EntityLivingBase target : targets) {
			if(target == null || target == player || !target.isEntityAlive()) continue;
			if(target == player.ridingEntity || target.riddenByEntity == player) continue;
			boolean hit;
			HeroSwordWorldEvents.enterSuppressedDamage();
			try {
				target.hurtResistantTime = 0;
				hit = target.attackEntityFrom(DamageSource.causePlayerDamage(player), dmg);
			} finally {
				HeroSwordWorldEvents.exitSuppressedDamage();
			}
			if(hit) {
				hitAny = true;
				this.hitEntity(stack, target, player);
				target.motionX += dx * 0.55D;
				target.motionY += 0.25D;
				target.motionZ += dz * 0.55D;
			}
		}
		if(hitAny) {
			HeroSwordGrowth.addSkillBreakIn(player, stack, this.stage);
		}
		if(fullSpin) {
			world.playSoundAtEntity(player, "random.orb", 0.85F, 1.45F);
		}
	}

	private void executeSlashWave(ItemStack stack, World world, EntityPlayer player, boolean sanctum) {
		boolean twinSlash = (this.stage >= 13) && HeroSwordGrowth.consumeHeroAwakenedState(stack, world);
		if(twinSlash) {
			HeroSwordGrowth.clearMomentum(stack);
		}

		float range = sanctum ? 20.0F : 14.0F;
		float halfWidth = sanctum ? 2.2F : 1.4F;
		float dmgMult = sanctum ? 1.50F : 1.25F;

		float waveDmg = computeScaledSkillDamage(stack, player, dmgMult);

		if(twinSlash) {
			// 英雄鸣锋：交叉双圣斩（一左一右错角双波）
			float twinDmg = waveDmg * 0.80F;
			EntityHeroSlashWave w1 = new EntityHeroSlashWave(world, player, stack, this.stage,
					twinDmg, range * 1.10F, halfWidth * 1.08F, sanctum, -28.0F);
			EntityHeroSlashWave w2 = new EntityHeroSlashWave(world, player, stack, this.stage,
					twinDmg, range * 1.10F, halfWidth * 1.08F, sanctum, 28.0F);
			world.spawnEntityInWorld(w1);
			world.spawnEntityInWorld(w2);
			world.playSoundAtEntity(player, "mob.wither.shoot", 0.85F, 1.85F);
			world.playSoundAtEntity(player, "random.orb", 1.0F, 1.55F);
		} else {
			EntityHeroSlashWave wave = new EntityHeroSlashWave(world, player, stack, this.stage,
					waveDmg, range, halfWidth, sanctum, sanctum ? -10.0F : -18.0F);
			world.spawnEntityInWorld(wave);
			if(sanctum) {
				world.playSoundAtEntity(player, "mob.wither.shoot", 0.75F, 1.65F);
				world.playSoundAtEntity(player, "random.orb", 0.85F, 1.35F);
			} else {
				world.playSoundAtEntity(player, "mob.ghast.fireball", 0.55F, 1.85F);
			}
		}
	}

	@SideOnly(Side.CLIENT)
	private void spawnClientSkillParticles(World world, EntityPlayer player, int kind) {
		Vec3 look = player.getLookVec();
		int count = (kind == SKILL_SANCTUM) ? 26 : 14;
		for(int i = 0; i < count; i++) {
			double spread = (kind == SKILL_SANCTUM) ? 1.6D : 0.9D;
			double px = player.posX + look.xCoord * (1.0D + i * 0.12D) + (world.rand.nextDouble() - 0.5D) * spread;
			double py = player.posY + 1.1D + (world.rand.nextDouble() - 0.5D) * 0.7D;
			double pz = player.posZ + look.zCoord * (1.0D + i * 0.12D) + (world.rand.nextDouble() - 0.5D) * spread;
			String p = (kind == SKILL_DASH && this.stage == 10) ? "flame"
					: (kind == SKILL_SANCTUM ? "magicCrit" : "crit");
			world.spawnParticle(p, px, py, pz, look.xCoord * 0.35D, 0.04D, look.zCoord * 0.35D);
		}
	}

	/* ===================== 9 阶+ 掉落物抗爆抗火抗酸海 ===================== */

	@Override
	public boolean hasCustomEntity(ItemStack stack) {
		return this.stage >= 9;
	}

	@Override
	public Entity createEntity(World world, Entity location, ItemStack itemstack) {
		if(this.stage < 9) return null;
		EntityItemHeroSword ent = new EntityItemHeroSword(world, location.posX, location.posY, location.posZ, itemstack);
		ent.motionX = location.motionX;
		ent.motionY = location.motionY;
		ent.motionZ = location.motionZ;
		ent.delayBeforeCanPickup = 25;
		return ent;
	}

	/* ===================== HBM 风格简洁提示 & Shift 陪伴档案 ===================== */

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings("unchecked")
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		super.addInformation(stack, player, list, ext);

		// 1. HBM 风格简短斜体描述
		String descKey = this.getUnlocalizedName() + ".desc";
		String[] lines = I18nUtil.resolveKeyArray(descKey);
		if(lines != null) {
			for(String line : lines) {
				if(line != null && !line.equals(descKey)) {
					list.add(EnumChatFormatting.ITALIC + line);
				}
			}
		}

		// 2. 主动技
		if(this.skillType != SKILL_NONE) {
			String skillKey = this.skillType == SKILL_DASH ? "mnga.herosword.skill.dash"
					: (this.skillType == SKILL_WAVE ? "mnga.herosword.skill.wave" : "mnga.herosword.skill.sanctum");
			int cdSec = Math.max(1, Math.round(getEffectiveCooldown(stack, player) / 20.0F));
			list.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey(skillKey, cdSec));
		}

		// 3. 9 阶 / 15 阶特殊升阶提示
		if(this.stage == 9) {
			list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.herosword.hint.nuke_quench"));
		} else if(this.stage == 15) {
			list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.herosword.hint.dfc_crate"));
		}

		// 4. 剑意历练 & 开锋磨合摘要
		NBTTagCompound g = HeroSwordGrowth.readSnapshot(stack, player);
		int lv = g.getInteger("lv");
		int dmgPct = Math.round(lv * 1.5F);
		if(lv > 0 || g.getInteger("xp") > 0) {
			list.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("mnga.herosword.growth.summary", lv, dmgPct));
		}
		int breakPct = HeroSwordGrowth.getBreakInPercent(g, this.stage);
		if(breakPct < 100) {
			list.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.herosword.growth.breakin", breakPct));
		}

		// 5. Shift 展开百战档案与手感机制
		if(GuiScreen.isShiftKeyDown()) {
			int xp = g.getInteger("xp");
			int req = HeroSwordGrowth.xpForNextLevel(lv);
			int cdPct = (int) Math.round(lv * 0.75D);
			if(lv >= HeroSwordGrowth.MAX_LEVEL) {
				list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.herosword.growth.max", cdPct));
			} else {
				list.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.herosword.growth.xp", lv, xp, req, cdPct));
			}

			long days = 0L;
			if(player != null && player.worldObj != null && g.getLong("firstDay") >= 0L) {
				days = Math.max(0L, (player.worldObj.getWorldTime() / 24000L) - g.getLong("firstDay"));
			}
			list.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("mnga.herosword.growth.record",
					g.getInteger("kills"), g.getInteger("seenCount"), g.getInteger("bosses"), days));

			// 四大铭刻状态
			int marks = g.getInteger("marks");
			if(marks != 0) {
				StringBuilder sb = new StringBuilder();
				if((marks & HeroSwordGrowth.MARK_UNDEAD) != 0) appendMark(sb, "mnga.herosword.mark.undead");
				if((marks & HeroSwordGrowth.MARK_ARMOR) != 0)  appendMark(sb, "mnga.herosword.mark.armor");
				if((marks & HeroSwordGrowth.MARK_AIR) != 0)    appendMark(sb, "mnga.herosword.mark.air");
				if((marks & HeroSwordGrowth.MARK_EMBER) != 0)  appendMark(sb, "mnga.herosword.mark.ember");
				list.add(EnumChatFormatting.GOLD + I18nUtil.resolveKey("mnga.herosword.growth.marks", sb.toString()));
			} else {
				list.add(EnumChatFormatting.DARK_GRAY + I18nUtil.resolveKey("mnga.herosword.growth.marks_none"));
			}

			// 当前阶位战斗手感提示
			String feelKey = this.stage <= 4 ? "mnga.herosword.feel.tier1"
					: (this.stage <= 8 ? "mnga.herosword.feel.tier2"
					: (this.stage <= 12 ? "mnga.herosword.feel.tier3" : "mnga.herosword.feel.tier4"));
			list.add(EnumChatFormatting.DARK_AQUA + I18nUtil.resolveKey(feelKey));
		} else {
			list.add(EnumChatFormatting.DARK_GRAY + I18nUtil.resolveKey("mnga.herosword.growth.shift"));
		}
	}

	@SideOnly(Side.CLIENT)
	private static void appendMark(StringBuilder sb, String key) {
		if(sb.length() > 0) sb.append(" / ");
		sb.append(I18nUtil.resolveKey(key));
	}
}
