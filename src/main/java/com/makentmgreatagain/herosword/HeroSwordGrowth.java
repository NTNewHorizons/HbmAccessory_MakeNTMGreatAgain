package com.makentmgreatagain.herosword;

import net.minecraft.entity.EntityFlying;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;

/**
 * 英雄剑「陪伴成长」核心状态与结算引擎。
 *
 * <p>数据持久保存在玩家 {@code PERSISTED_NBT_TAG} 下，并同步镜像到剑身 NBT，
 * 因此经由任意 HBM 机器升阶或玩家死亡重生，历练等级、战绩铭刻、开锋进度与陪伴天数均永久保留。</p>
 */
public final class HeroSwordGrowth {

	private HeroSwordGrowth() { }

	public static final String PLAYER_TAG = "mnga_hero_growth";
	public static final String STACK_TAG  = "mngaHeroGrowth";

	// 瞬时战斗手感 NBT 键（存于 ItemStack 顶层，便于客户端渲染器读取）
	public static final String NBT_COMBO_COUNT     = "mngaHeroCombo";
	public static final String NBT_COMBO_EXPIRE    = "mngaHeroComboExp";
	public static final String NBT_MOMENTUM        = "mngaHeroMom";
	public static final String NBT_MOMENTUM_EXPIRE = "mngaHeroMomExp";
	public static final String NBT_PARRY_UNTIL     = "mngaHeroParryUntil";
	public static final String NBT_PARRY_CD_UNTIL  = "mngaHeroParryCd";
	public static final String NBT_AWAKEN_UNTIL    = "mngaHeroAwakenUntil";
	public static final String NBT_HAZARD_THROTTLE = "mngaHeroHazTick";

	public static final int MAX_LEVEL = 20;

	// 四大战绩铭刻位掩码
	public static final int MARK_UNDEAD = 1 << 0; // 斩亡者（亡灵 >= 30）
	public static final int MARK_ARMOR  = 1 << 1; // 破重甲（高甲/强敌 >= 15）
	public static final int MARK_AIR    = 1 << 2; // 猎空者（飞行/浮空 >= 15）
	public static final int MARK_EMBER  = 1 << 3; // 余烬行者（抗烈焰/辐射/核爆 >= 20）

	public static final int REQ_UNDEAD = 30;
	public static final int REQ_ARMOR  = 15;
	public static final int REQ_AIR    = 15;
	public static final int REQ_EMBER  = 20;

	/* ===================== 持久化读取与双向同步 ===================== */

	public static NBTTagCompound getOrCreatePlayerGrowth(EntityPlayer player) {
		NBTTagCompound data = player.getEntityData();
		NBTTagCompound persisted = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		NBTTagCompound growth = persisted.getCompoundTag(PLAYER_TAG);
		if(!persisted.hasKey(PLAYER_TAG)) {
			growth.setLong("firstDay", -1L);
			growth.setIntArray("breakProg", new int[4]);
			persisted.setTag(PLAYER_TAG, growth);
			data.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
		}
		if(!growth.hasKey("breakProg") || growth.getIntArray("breakProg").length < 4) {
			growth.setIntArray("breakProg", new int[4]);
		}
		return growth;
	}

	public static void savePlayerGrowth(EntityPlayer player, NBTTagCompound growth) {
		NBTTagCompound data = player.getEntityData();
		NBTTagCompound persisted = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		persisted.setTag(PLAYER_TAG, growth);
		data.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
	}

	/** 获取展示/计算用的成长快照（优先玩家，其次物品镜像） */
	public static NBTTagCompound readSnapshot(ItemStack stack, EntityPlayer player) {
		if(player != null && !player.worldObj.isRemote) {
			return getOrCreatePlayerGrowth(player);
		}
		if(stack != null && stack.hasTagCompound() && stack.getTagCompound().hasKey(STACK_TAG)) {
			return stack.getTagCompound().getCompoundTag(STACK_TAG);
		}
		if(player != null) {
			NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
			if(persisted.hasKey(PLAYER_TAG)) {
				return persisted.getCompoundTag(PLAYER_TAG);
			}
		}
		return new NBTTagCompound();
	}

	/** 服务端定时/事件后把玩家成长数据镜像到剑身 NBT，确保客户端提示、渲染器与跨机器升阶一致 */
	public static void syncPlayerAndStack(EntityPlayer player, ItemStack stack) {
		if(player == null || stack == null || player.worldObj.isRemote) return;
		NBTTagCompound pg = getOrCreatePlayerGrowth(player);
		if(pg.getLong("firstDay") < 0L) {
			pg.setLong("firstDay", player.worldObj.getWorldTime() / 24000L);
			savePlayerGrowth(player, pg);
		}

		// 如果物品本身带了更高的成长进度（例如队友借剑），合并较高值防回档
		if(stack.hasTagCompound() && stack.getTagCompound().hasKey(STACK_TAG)) {
			NBTTagCompound sg = stack.getTagCompound().getCompoundTag(STACK_TAG);
			boolean changed = false;
			if(sg.getInteger("marks") != 0 && (pg.getInteger("marks") | sg.getInteger("marks")) != pg.getInteger("marks")) {
				pg.setInteger("marks", pg.getInteger("marks") | sg.getInteger("marks"));
				changed = true;
			}
			if(sg.getInteger("breakBits") != 0 && (pg.getInteger("breakBits") | sg.getInteger("breakBits")) != pg.getInteger("breakBits")) {
				pg.setInteger("breakBits", pg.getInteger("breakBits") | sg.getInteger("breakBits"));
				changed = true;
			}
			if(changed) savePlayerGrowth(player, pg);
		}

		// 构建轻量客户端镜像（不含大尺寸 spCount 映射，节省网络带宽）
		NBTTagCompound mirror = new NBTTagCompound();
		mirror.setInteger("xp", pg.getInteger("xp"));
		mirror.setInteger("lv", pg.getInteger("lv"));
		mirror.setInteger("kills", pg.getInteger("kills"));
		mirror.setInteger("bosses", pg.getInteger("bosses"));
		mirror.setInteger("undead", pg.getInteger("undead"));
		mirror.setInteger("armor", pg.getInteger("armor"));
		mirror.setInteger("air", pg.getInteger("air"));
		mirror.setInteger("hazard", pg.getInteger("hazard"));
		mirror.setInteger("marks", pg.getInteger("marks"));
		mirror.setInteger("breakBits", pg.getInteger("breakBits"));
		mirror.setIntArray("breakProg", pg.getIntArray("breakProg").clone());
		mirror.setLong("firstDay", pg.getLong("firstDay"));
		mirror.setInteger("seenCount", pg.getTagList("seen", 8).tagCount());

		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		NBTTagCompound cur = stack.getTagCompound().getCompoundTag(STACK_TAG);
		if(!mirror.equals(cur)) {
			stack.getTagCompound().setTag(STACK_TAG, mirror);
		}
	}

	/* ===================== 数值公式 ===================== */

	public static int xpForNextLevel(int level) {
		if(level >= MAX_LEVEL) return 0;
		return 60 + level * 45 + level * level * 8;
	}

	/** 剑意历练伤害倍率：Lv.0 → 1.00，Lv.20 → 1.30 (+30%) */
	public static float getLevelDamageMultiplier(NBTTagCompound g) {
		int lv = Math.min(MAX_LEVEL, Math.max(0, g.getInteger("lv")));
		return 1.0F + lv * 0.015F;
	}

	/** 剑意历练冷却倍率：Lv.0 → 1.00，Lv.20 → 0.85 (-15% CD) */
	public static double getLevelCooldownMultiplier(NBTTagCompound g) {
		int lv = Math.min(MAX_LEVEL, Math.max(0, g.getInteger("lv")));
		return 1.0D - lv * 0.0075D;
	}

	/** 返回当前阶位所属开锋大段：0=无需开锋(1~4阶)，1=重铸(5~8)，2=核炼(9~12)，3=高能(13~15)，4=终局(16) */
	public static int getBreakInTier(int stage) {
		if(stage <= 4) return 0;
		if(stage <= 8) return 1;
		if(stage <= 12) return 2;
		if(stage <= 15) return 3;
		return 4;
	}

	public static boolean isTierAwakened(NBTTagCompound g, int stage) {
		int tier = getBreakInTier(stage);
		if(tier == 0) return true;
		int bit = 1 << (tier - 1);
		return (g.getInteger("breakBits") & bit) != 0;
	}

	public static int getBreakInPercent(NBTTagCompound g, int stage) {
		int tier = getBreakInTier(stage);
		if(tier == 0) return 100;
		if(isTierAwakened(g, stage)) return 100;
		int[] arr = g.getIntArray("breakProg");
		if(arr == null || arr.length < tier) return 0;
		return Math.min(100, Math.max(0, arr[tier - 1]));
	}

	/** 温和版磨合倍率：未开锋 85% 起步，随磨合度线性涨到 100% */
	public static float getBreakInDamageMultiplier(NBTTagCompound g, int stage) {
		int pct = getBreakInPercent(g, stage);
		return 0.85F + 0.15F * (pct / 100.0F);
	}

	public static boolean hasMark(NBTTagCompound g, int markBit) {
		return (g.getInteger("marks") & markBit) != 0;
	}

	/* ===================== 击杀结算（历练 + 首杀 + 铭刻 + 开锋）===================== */

	public static void recordKill(EntityPlayer player, ItemStack stack, EntityLivingBase victim) {
		if(player == null || victim == null || player.worldObj.isRemote) return;
		if(!(stack != null && stack.getItem() instanceof ItemHeroSword)) return;
		if(victim == player) return;

		ItemHeroSword sword = (ItemHeroSword) stack.getItem();
		NBTTagCompound g = getOrCreatePlayerGrowth(player);
		if(g.getLong("firstDay") < 0L) {
			g.setLong("firstDay", player.worldObj.getWorldTime() / 24000L);
		}

		boolean isBoss = isBossEntity(victim);
		boolean isElite = isBoss || victim.getMaxHealth() >= 50.0F || victim.getTotalArmorValue() >= 6;
		boolean isHostile = (victim instanceof IMob) || isBoss || victim.getMaxHealth() >= 40.0F;

		g.setInteger("kills", g.getInteger("kills") + 1);
		if(isBoss) {
			g.setInteger("bosses", g.getInteger("bosses") + 1);
		}

		// 1. 物种首杀 & 刷怪笼防刷衰减
		String speciesKey = getSpeciesKey(victim);
		boolean firstKill = addSeenSpecies(g, speciesKey);
		NBTTagCompound spMap = g.getCompoundTag("spCount");
		int spKills = spMap.getInteger(speciesKey) + 1;
		spMap.setInteger(speciesKey, spKills);
		g.setTag("spCount", spMap);

		int gainedXp = 0;
		if(isHostile) {
			float base = Math.max(4.0F, victim.getMaxHealth() * 0.45F);
			if(isBoss) base *= 3.0F;
			float decay = 1.0F;
			if(!isElite) {
				if(spKills > 200) decay = 0.10F;
				else if(spKills > 80) decay = 0.25F;
				else if(spKills > 25) decay = 0.50F;
			} else if(spKills > 80) {
				decay = 0.60F;
			}
			gainedXp = Math.max(1, Math.round(base * decay));
		} else {
			// 非敌对生物只给极低基础值，防止宰羊刷级
			gainedXp = (spKills <= 10) ? 1 : 0;
		}

		if(firstKill && isHostile) {
			gainedXp += 35;
			sendNotice(player, EnumChatFormatting.AQUA, "mnga.herosword.msg.first_kill", Integer.valueOf(35));
		}

		if(gainedXp > 0) {
			addXp(player, g, gainedXp);
		}

		// 2. 四大战绩铭刻推进
		if(victim.getCreatureAttribute() == EnumCreatureAttribute.UNDEAD) {
			int u = g.getInteger("undead") + 1;
			g.setInteger("undead", u);
			if(u >= REQ_UNDEAD && tryUnlockMark(player, g, MARK_UNDEAD, "mnga.herosword.mark.undead")) {
				// unlocked
			}
			// 斩亡者特质：亡灵击杀掉额外经验球
			if(hasMark(g, MARK_UNDEAD)) {
				player.worldObj.spawnEntityInWorld(new EntityXPOrb(player.worldObj, victim.posX, victim.posY + 0.5D, victim.posZ, 3));
			}
		}

		if(isElite) {
			int a = g.getInteger("armor") + 1;
			g.setInteger("armor", a);
			if(a >= REQ_ARMOR) {
				tryUnlockMark(player, g, MARK_ARMOR, "mnga.herosword.mark.armor");
			}
		}

		if(isAirborneTarget(victim)) {
			int f = g.getInteger("air") + 1;
			g.setInteger("air", f);
			if(f >= REQ_AIR) {
				tryUnlockMark(player, g, MARK_AIR, "mnga.herosword.mark.air");
			}
		}

		// 3. 温和版锋芒磨合（5/9/13/16 大段）
		if(isHostile) {
			int breakGain = isBoss ? 50 : (isElite ? 22 : 6);
			addBreakIn(player, g, sword.stage, breakGain);
		}

		savePlayerGrowth(player, g);
		syncPlayerAndStack(player, stack);
	}

	/** 技能命中也会推进少量开锋磨合（+3%） */
	public static void addSkillBreakIn(EntityPlayer player, ItemStack stack, int stage) {
		if(player == null || player.worldObj.isRemote) return;
		NBTTagCompound g = getOrCreatePlayerGrowth(player);
		if(!isTierAwakened(g, stage)) {
			addBreakIn(player, g, stage, 3);
			savePlayerGrowth(player, g);
			syncPlayerAndStack(player, stack);
		}
	}

	/** 持剑承受火焰/爆炸/核辐射/酸蚀伤害时推进「余烬行者」铭刻 */
	public static boolean onHazardHit(EntityPlayer player, ItemStack stack, DamageSource source) {
		if(player == null || source == null || player.worldObj.isRemote) return false;
		if(!isHazardDamage(source)) return false;

		NBTTagCompound g = getOrCreatePlayerGrowth(player);
		boolean hasEmber = hasMark(g, MARK_EMBER);

		long now = player.worldObj.getTotalWorldTime();
		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		long last = stack.getTagCompound().getLong(NBT_HAZARD_THROTTLE);
		if(now - last >= 15L) {
			stack.getTagCompound().setLong(NBT_HAZARD_THROTTLE, now);
			if(!hasEmber) {
				int h = g.getInteger("hazard") + 1;
				g.setInteger("hazard", h);
				if(h >= REQ_EMBER) {
					hasEmber = tryUnlockMark(player, g, MARK_EMBER, "mnga.herosword.mark.ember");
				}
				savePlayerGrowth(player, g);
				syncPlayerAndStack(player, stack);
			}
		}
		return hasEmber;
	}

	private static void addXp(EntityPlayer player, NBTTagCompound g, int amount) {
		int lv = g.getInteger("lv");
		if(lv >= MAX_LEVEL) return;
		int xp = g.getInteger("xp") + amount;
		boolean leveled = false;
		while(lv < MAX_LEVEL) {
			int req = xpForNextLevel(lv);
			if(xp >= req) {
				xp -= req;
				lv++;
				leveled = true;
			} else {
				break;
			}
		}
		if(lv >= MAX_LEVEL) xp = 0;
		g.setInteger("lv", lv);
		g.setInteger("xp", xp);
		if(leveled) {
			player.worldObj.playSoundAtEntity(player, "random.levelup", 0.75F, 1.25F);
			sendNotice(player, EnumChatFormatting.GOLD, "mnga.herosword.msg.level_up", Integer.valueOf(lv));
		}
	}

	private static void addBreakIn(EntityPlayer player, NBTTagCompound g, int stage, int gain) {
		int tier = getBreakInTier(stage);
		if(tier == 0 || isTierAwakened(g, stage)) return;
		int[] arr = g.getIntArray("breakProg");
		if(arr == null || arr.length < 4) arr = new int[4];
		int idx = tier - 1;
		int val = Math.min(100, arr[idx] + gain);
		arr[idx] = val;
		g.setIntArray("breakProg", arr);
		if(val >= 100) {
			g.setInteger("breakBits", g.getInteger("breakBits") | (1 << idx));
			player.worldObj.playSoundAtEntity(player, "random.anvil_use", 0.65F, 1.55F);
			player.worldObj.playSoundAtEntity(player, "random.orb", 0.90F, 1.35F);
			sendNotice(player, EnumChatFormatting.GOLD, "mnga.herosword.msg.awakened");
		}
	}

	private static boolean tryUnlockMark(EntityPlayer player, NBTTagCompound g, int bit, String nameKey) {
		int cur = g.getInteger("marks");
		if((cur & bit) != 0) return true;
		g.setInteger("marks", cur | bit);
		player.worldObj.playSoundAtEntity(player, "random.orb", 0.95F, 1.25F);
		ChatComponentTranslation markName = new ChatComponentTranslation(nameKey);
		ChatComponentTranslation msg = new ChatComponentTranslation("mnga.herosword.msg.mark_unlock", markName);
		msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
		player.addChatMessage(msg);
		return true;
	}

	private static void sendNotice(EntityPlayer player, EnumChatFormatting color, String key, Object... args) {
		ChatComponentTranslation msg = new ChatComponentTranslation(key, args);
		msg.getChatStyle().setColor(color);
		player.addChatMessage(msg);
	}

	private static boolean addSeenSpecies(NBTTagCompound g, String key) {
		if(key == null || key.isEmpty()) return false;
		NBTTagList list = g.getTagList("seen", 8);
		for(int i = 0; i < list.tagCount(); i++) {
			if(key.equals(list.getStringTagAt(i))) return false;
		}
		if(list.tagCount() >= 128) return false;
		list.appendTag(new NBTTagString(key));
		g.setTag("seen", list);
		return true;
	}

	private static String getSpeciesKey(EntityLivingBase entity) {
		String s = EntityList.getEntityString(entity);
		return s != null ? s : entity.getClass().getSimpleName();
	}

	public static boolean isBossEntity(EntityLivingBase e) {
		return (e instanceof IBossDisplayData) || (e instanceof EntityWither) || (e instanceof EntityDragon)
				|| e.getMaxHealth() >= 150.0F;
	}

	public static boolean isAirborneTarget(EntityLivingBase e) {
		if(e instanceof EntityFlying || e instanceof EntityBat || e instanceof EntityBlaze
				|| e instanceof EntityDragon || e instanceof EntityWither) {
			return true;
		}
		String cls = e.getClass().getSimpleName();
		if(cls.contains("Shrike") || cls.contains("Petrel") || cls.contains("Ghast") || cls.contains("Phantom")) {
			return true;
		}
		return !e.onGround && !e.isInWater() && e.fallDistance < 0.5F && e.motionY >= -0.08D;
	}

	public static boolean isHazardDamage(DamageSource src) {
		if(src == null) return false;
		if(src.isFireDamage() || src.isExplosion()) return true;
		String t = src.getDamageType();
		if(t == null) return false;
		String low = t.toLowerCase();
		return low.contains("rad") || low.contains("nuke") || low.contains("nuclear")
				|| low.contains("acid") || low.contains("blast") || low.contains("burn")
				|| low.contains("laser") || low.contains("plasma");
	}

	/* ===================== 战斗手感：连击 / 剑势 / 鸣锋 ===================== */

	/** 1~4 阶：4 连击触发破势重击 */
	public static boolean stepEarlyCombo(ItemStack stack, World world) {
		if(stack == null || world == null) return false;
		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		NBTTagCompound tag = stack.getTagCompound();
		long now = world.getTotalWorldTime();
		int count = (now <= tag.getLong(NBT_COMBO_EXPIRE)) ? tag.getInteger(NBT_COMBO_COUNT) : 0;
		count++;
		tag.setLong(NBT_COMBO_EXPIRE, now + 80L);
		if(count >= 4) {
			tag.setInteger(NBT_COMBO_COUNT, 0);
			return true;
		}
		tag.setInteger(NBT_COMBO_COUNT, count);
		return false;
	}

	/** 5~16 阶：读取当前剑势层数（0~5） */
	public static int getMomentum(ItemStack stack, World world) {
		if(stack == null || world == null || !stack.hasTagCompound()) return 0;
		NBTTagCompound tag = stack.getTagCompound();
		if(world.getTotalWorldTime() > tag.getLong(NBT_MOMENTUM_EXPIRE)) return 0;
		return Math.min(5, Math.max(0, tag.getInteger(NBT_MOMENTUM)));
	}

	/** 5~16 阶：命中叠剑势，13~16 阶满层触发 6 秒「英雄鸣锋」 */
	public static int addMomentum(ItemStack stack, World world, int stage, int add) {
		if(stack == null || world == null) return 0;
		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		NBTTagCompound tag = stack.getTagCompound();
		long now = world.getTotalWorldTime();
		int cur = (now <= tag.getLong(NBT_MOMENTUM_EXPIRE)) ? tag.getInteger(NBT_MOMENTUM) : 0;
		int next = Math.min(5, cur + add);
		tag.setInteger(NBT_MOMENTUM, next);
		tag.setLong(NBT_MOMENTUM_EXPIRE, now + 120L);
		if(stage >= 13 && next >= 5 && now > tag.getLong(NBT_AWAKEN_UNTIL)) {
			tag.setLong(NBT_AWAKEN_UNTIL, now + 120L);
		}
		return next;
	}

	public static void clearMomentum(ItemStack stack) {
		if(stack != null && stack.hasTagCompound()) {
			stack.getTagCompound().setInteger(NBT_MOMENTUM, 0);
		}
	}

	public static boolean isHeroAwakenedState(ItemStack stack, World world) {
		if(stack == null || world == null || !stack.hasTagCompound()) return false;
		return world.getTotalWorldTime() <= stack.getTagCompound().getLong(NBT_AWAKEN_UNTIL);
	}

	public static void triggerHeroAwakenedState(ItemStack stack, World world) {
		if(stack == null || world == null) return;
		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		stack.getTagCompound().setLong(NBT_AWAKEN_UNTIL, world.getTotalWorldTime() + 120L);
	}

	public static boolean consumeHeroAwakenedState(ItemStack stack, World world) {
		if(!isHeroAwakenedState(stack, world)) return false;
		stack.getTagCompound().setLong(NBT_AWAKEN_UNTIL, 0L);
		return true;
	}

	public static boolean isParryActive(ItemStack stack, World world) {
		if(stack == null || world == null || !stack.hasTagCompound()) return false;
		return world.getTotalWorldTime() <= stack.getTagCompound().getLong(NBT_PARRY_UNTIL);
	}
}
