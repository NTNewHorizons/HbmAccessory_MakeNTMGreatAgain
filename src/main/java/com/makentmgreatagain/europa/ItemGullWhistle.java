package com.makentmgreatagain.europa;

import java.util.List;

import com.makentmgreatagain.europa.entity.EntityAcidPetrel;
import com.makentmgreatagain.europa.entity.EuropaGullRecallData;
import com.makentmgreatagain.init.ModAchievements;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 「海鸥口哨」(Acid Gull Whistle) 多模式战术指令哨：
 * <ul>
 *   <li><b>潜行 + 右键</b>：循环切换 5 种操控模式；</li>
 *   <li><b>右键</b>：执行当前模式指令（落肩召回 / 原地停留 / 盘旋护主 / 定点集火 / 搜寻捡物）。</li>
 * </ul>
 */
public class ItemGullWhistle extends Item {

	public static final int MODE_RECALL = 0; // 呼唤全部宠物海鸥落肩（含停留态与跨区块）
	public static final int MODE_STAY   = 1; // 全员下肩/停止任务并原地或飞往准星方块停留
	public static final int MODE_PATROL = 2; // 全员升空盘旋跟随并自动护主
	public static final int MODE_ATTACK = 3; // 准星锁定目标（最远 36 格），命令攻击型海鸥集火俯冲
	public static final int MODE_LOOT   = 4; // 搜寻 24 格内掉落物并运回玩家背包（满包丢脚底）
	public static final int MODE_COUNT  = 5;

	private static final String TAG_LAST_BLOW = "mnga_whistle_tick";
	private static final String TAG_MODE      = "mnga_whistle_mode";

	public ItemGullWhistle() {
		this.setMaxStackSize(1);
		this.setFull3D();
	}

	public static int getMode(ItemStack stack) {
		if(stack == null || stack.stackTagCompound == null) return MODE_RECALL;
		int m = stack.stackTagCompound.getInteger(TAG_MODE);
		return (m >= 0 && m < MODE_COUNT) ? m : MODE_RECALL;
	}

	public static void setMode(ItemStack stack, int mode) {
		if(stack == null) return;
		if(stack.stackTagCompound == null) {
			stack.stackTagCompound = new NBTTagCompound();
		}
		stack.stackTagCompound.setInteger(TAG_MODE, ((mode % MODE_COUNT) + MODE_COUNT) % MODE_COUNT);
	}

	/** 服务端统一执行口哨模式切换（潜行+右键 与 潜行+滚轮 共用）。 */
	public static void cycleMode(World world, EntityPlayer player, ItemStack stack, int delta) {
		if(world == null || world.isRemote || player == null || stack == null) return;
		int step = (delta < 0) ? -1 : 1;
		int next = ((getMode(stack) + step) % MODE_COUNT + MODE_COUNT) % MODE_COUNT;
		setMode(stack, next);
		world.playSoundAtEntity(player, "random.click", 0.50F, 1.35F + next * 0.12F);
		ChatComponentTranslation modeComp = new ChatComponentTranslation("mnga.gull.whistle.mode." + next);
		sendMsg(player, EnumChatFormatting.AQUA, "mnga.gull.whistle.mode_switched", modeComp);
	}

	@Override
	public String getItemStackDisplayName(ItemStack stack) {
		String base = super.getItemStackDisplayName(stack);
		String modeName = StatCollector.translateToLocal("mnga.gull.whistle.mode." + getMode(stack));
		return base + " [" + modeName + "]";
	}

	@Override
	@SuppressWarnings("unchecked")
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		if(world == null || player == null) return stack;

		// 潜行 + 右键：切换口哨指令模式
		if(player.isSneaking()) {
			if(!world.isRemote) {
				cycleMode(world, player, stack, 1);
			}
			return stack;
		}

		long now = world.getTotalWorldTime();
		if(stack.stackTagCompound != null) {
			long prev = stack.stackTagCompound.getLong(TAG_LAST_BLOW);
			if(now >= prev && (now - prev) < 12L) {
				return stack;
			}
		}

		int mode = getMode(stack);

		// 客户端音符粒子反馈
		if(world.isRemote) {
			for(int i = 0; i < 3; i++) {
				world.spawnParticle("note",
						player.posX + (world.rand.nextDouble() - 0.5D) * 0.5D,
						player.posY + 0.35D + world.rand.nextDouble() * 0.25D,
						player.posZ + (world.rand.nextDouble() - 0.5D) * 0.5D,
						0.20D + mode * 0.18D + i * 0.06D, 0.0D, 0.0D);
			}
			return stack;
		}

		if(stack.stackTagCompound == null) {
			stack.stackTagCompound = new NBTTagCompound();
		}
		stack.stackTagCompound.setLong(TAG_LAST_BLOW, now);

		switch(mode) {
		case MODE_STAY:
			handleStayCommand(world, player);
			break;
		case MODE_PATROL:
			handlePatrolCommand(world, player);
			break;
		case MODE_ATTACK:
			handleAttackCommand(world, player);
			break;
		case MODE_LOOT:
			handleLootCommand(world, player);
			break;
		case MODE_RECALL:
		default:
			handleRecallCommand(world, player);
			break;
		}
		return stack;
	}

	@SuppressWarnings("unchecked")
	private static void handleRecallCommand(World world, EntityPlayer player) {
		world.playSoundAtEntity(player, "note.flute", 0.90F, 1.95F);
		world.playSoundAtEntity(player, "random.orb", 0.35F, 1.85F);

		if(EntityAcidPetrel.isOwnerInLiquid(player) || player.isSprinting()
				|| player.isPlayerSleeping()
				|| !EntityAcidPetrel.canGullReachOrPerchOwner(world, player)) {
			sendMsg(player, EnumChatFormatting.YELLOW, "mnga.gull.whistle.cannot_perch");
			return;
		}

		int called = 0;
		int alreadyOnShoulder = 0;
		List<EntityAcidPetrel> gulls = world.getEntitiesWithinAABB(
				EntityAcidPetrel.class,
				player.boundingBox.expand(96.0D, 64.0D, 96.0D));
		if(gulls != null) {
			for(int i = 0; i < gulls.size(); i++) {
				EntityAcidPetrel g = gulls.get(i);
				if(!g.isOwner(player) || g.isBabyGull()) continue;
				if(g.isShoulderPerched()) {
					alreadyOnShoulder++;
					continue;
				}
				if(g.callToShoulderByWhistle(player)) {
					called++;
				}
			}
		}

		called += EuropaGullRecallData.recallOwnerNow(world, player, true);

		if(called > 0) {
			sendMsg(player, EnumChatFormatting.GREEN, "mnga.gull.whistle.called", Integer.valueOf(called));
		} else if(alreadyOnShoulder > 0) {
			sendMsg(player, EnumChatFormatting.GRAY, "mnga.gull.whistle.already_on");
		} else {
			sendMsg(player, EnumChatFormatting.GRAY, "mnga.gull.whistle.none");
		}
	}

	@SuppressWarnings("unchecked")
	private static void handleStayCommand(World world, EntityPlayer player) {
		world.playSoundAtEntity(player, "note.flute", 0.85F, 1.25F);

		MovingObjectPosition blockHit = rayTraceBlock(world, player, 24.0D);
		boolean hasTargetBlock = (blockHit != null && blockHit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK);
		int tx = hasTargetBlock ? blockHit.blockX : 0;
		int ty = hasTargetBlock ? blockHit.blockY : 0;
		int tz = hasTargetBlock ? blockHit.blockZ : 0;

		int count = 0;
		List<EntityAcidPetrel> gulls = world.getEntitiesWithinAABB(
				EntityAcidPetrel.class,
				player.boundingBox.expand(48.0D, 32.0D, 48.0D));
		if(gulls != null) {
			for(int i = 0; i < gulls.size(); i++) {
				EntityAcidPetrel g = gulls.get(i);
				if(g.commandStayByWhistle(player, tx, ty, tz, hasTargetBlock)) {
					count++;
				}
			}
		}
		if(count > 0) {
			sendMsg(player, EnumChatFormatting.AQUA, "mnga.gull.whistle.stay", Integer.valueOf(count));
		} else {
			sendMsg(player, EnumChatFormatting.GRAY, "mnga.gull.whistle.none");
		}
	}

	@SuppressWarnings("unchecked")
	private static void handlePatrolCommand(World world, EntityPlayer player) {
		world.playSoundAtEntity(player, "note.flute", 0.88F, 1.65F);

		int count = 0;
		int lowHpSkipped = 0;
		List<EntityAcidPetrel> gulls = world.getEntitiesWithinAABB(
				EntityAcidPetrel.class,
				player.boundingBox.expand(64.0D, 48.0D, 64.0D));
		if(gulls != null) {
			for(int i = 0; i < gulls.size(); i++) {
				EntityAcidPetrel g = gulls.get(i);
				if(!g.isOwner(player) || g.isBabyGull()) continue;
				if(g.isLowHpResting()) {
					lowHpSkipped++;
					continue;
				}
				if(g.commandPatrolByWhistle(player)) {
					count++;
				}
			}
		}
		count += EuropaGullRecallData.recallOwnerNow(world, player, false);

		if(count > 0) {
			sendMsg(player, EnumChatFormatting.GREEN, "mnga.gull.whistle.patrol", Integer.valueOf(count));
		}
		if(lowHpSkipped > 0) {
			sendMsg(player, EnumChatFormatting.YELLOW, "mnga.gull.whistle.low_hp_resting", Integer.valueOf(lowHpSkipped));
		} else if(count == 0) {
			sendMsg(player, EnumChatFormatting.GRAY, "mnga.gull.whistle.none");
		}
	}

	@SuppressWarnings("unchecked")
	private static void handleAttackCommand(World world, EntityPlayer player) {
		world.playSoundAtEntity(player, "note.flute", 0.95F, 2.15F);

		EntityLivingBase target = rayTraceLivingTarget(world, player, 36.0D);
		if(target == null) {
			sendMsg(player, EnumChatFormatting.YELLOW, "mnga.gull.whistle.no_target");
			return;
		}

		int sent = 0;
		int lowHpSkipped = 0;
		List<EntityAcidPetrel> gulls = world.getEntitiesWithinAABB(
				EntityAcidPetrel.class,
				player.boundingBox.expand(64.0D, 48.0D, 64.0D));
		if(gulls != null) {
			for(int i = 0; i < gulls.size(); i++) {
				EntityAcidPetrel g = gulls.get(i);
				if(!g.isOwner(player) || g.isBabyGull() || !g.hasCombatBeakTalons()) continue;
				if(g.isLowHpResting()) {
					lowHpSkipped++;
					continue;
				}
				if(g.commandAttackByWhistle(player, target)) {
					sent++;
				}
			}
		}
		if(sent > 0) {
			sendMsg(player, EnumChatFormatting.RED, "mnga.gull.whistle.attack",
					Integer.valueOf(sent), target.getCommandSenderName());
		}
		if(lowHpSkipped > 0) {
			sendMsg(player, EnumChatFormatting.YELLOW, "mnga.gull.whistle.low_hp_resting", Integer.valueOf(lowHpSkipped));
		} else if(sent == 0) {
			sendMsg(player, EnumChatFormatting.GRAY, "mnga.gull.whistle.no_combat_gull");
		}
	}

	@SuppressWarnings("unchecked")
	private static void handleLootCommand(World world, EntityPlayer player) {
		world.playSoundAtEntity(player, "note.flute", 0.88F, 1.80F);

		int count = 0;
		int lowHpSkipped = 0;
		List<EntityAcidPetrel> gulls = world.getEntitiesWithinAABB(
				EntityAcidPetrel.class,
				player.boundingBox.expand(64.0D, 48.0D, 64.0D));
		if(gulls != null) {
			for(int i = 0; i < gulls.size(); i++) {
				EntityAcidPetrel g = gulls.get(i);
				if(!g.isOwner(player) || g.isBabyGull()) continue;
				if(g.isLowHpResting()) {
					lowHpSkipped++;
					continue;
				}
				if(g.commandLootSweepByWhistle(player)) {
					count++;
				}
			}
		}
		if(count > 0) {
			sendMsg(player, EnumChatFormatting.GOLD, "mnga.gull.whistle.loot", Integer.valueOf(count));
			ModAchievements.unlock(player, ModAchievements.gull_fries);
		}
		if(lowHpSkipped > 0) {
			sendMsg(player, EnumChatFormatting.YELLOW, "mnga.gull.whistle.low_hp_resting", Integer.valueOf(lowHpSkipped));
		} else if(count == 0) {
			sendMsg(player, EnumChatFormatting.GRAY, "mnga.gull.whistle.none");
		}
	}

	private static MovingObjectPosition rayTraceBlock(World world, EntityPlayer player, double range) {
		double eyeY = player.posY + (player.isSneaking() ? 1.54D : 1.62D) - (double) player.yOffset;
		Vec3 eye = Vec3.createVectorHelper(player.posX, eyeY, player.posZ);
		Vec3 look = player.getLookVec();
		Vec3 end = Vec3.createVectorHelper(
				eye.xCoord + look.xCoord * range,
				eye.yCoord + look.yCoord * range,
				eye.zCoord + look.zCoord * range);
		return world.func_147447_a(eye, end, false, true, false);
	}

	@SuppressWarnings("unchecked")
	private static EntityLivingBase rayTraceLivingTarget(World world, EntityPlayer player, double range) {
		double eyeY = player.posY + (player.isSneaking() ? 1.54D : 1.62D) - (double) player.yOffset;
		Vec3 eye = Vec3.createVectorHelper(player.posX, eyeY, player.posZ);
		Vec3 look = player.getLookVec();
		Vec3 end = Vec3.createVectorHelper(
				eye.xCoord + look.xCoord * range,
				eye.yCoord + look.yCoord * range,
				eye.zCoord + look.zCoord * range);

		// 注意：MC 1.7.10 的 rayTraceBlocks / func_147447_a 会原地修改起点 Vec3！必须传独立拷贝，不能复用 eye/end
		Vec3 rayStart = Vec3.createVectorHelper(eye.xCoord, eye.yCoord, eye.zCoord);
		Vec3 rayEnd = Vec3.createVectorHelper(end.xCoord, end.yCoord, end.zCoord);
		MovingObjectPosition blockHit = world.func_147447_a(rayStart, rayEnd, false, true, false);
		double maxDist = (blockHit != null && blockHit.hitVec != null) ? eye.distanceTo(blockHit.hitVec) : range;

		AxisAlignedBB searchBox = player.boundingBox
				.addCoord(look.xCoord * range, look.yCoord * range, look.zCoord * range)
				.expand(2.0D, 2.0D, 2.0D);
		List<Entity> list = world.getEntitiesWithinAABBExcludingEntity(player, searchBox);
		EntityLivingBase directBest = null;
		double directBestDist = maxDist;

		EntityLivingBase coneBest = null;
		double coneBestScore = Double.MAX_VALUE;

		if(list != null) {
			for(int i = 0; i < list.size(); i++) {
				Entity e = list.get(i);
				if(!(e instanceof EntityLivingBase) || !e.isEntityAlive()) continue;
				if(e instanceof EntityAcidPetrel && ((EntityAcidPetrel) e).isOwner(player)) continue;

				// 1. 优先精确射线命中（适度外扩 0.65 格便于瞄准移动目标）
				AxisAlignedBB bb = e.boundingBox.expand(0.65D, 0.65D, 0.65D);
				if(bb.isVecInside(eye)) {
					return (EntityLivingBase) e;
				}
				MovingObjectPosition intercept = bb.calculateIntercept(eye, end);
				if(intercept != null && intercept.hitVec != null) {
					double d = eye.distanceTo(intercept.hitVec);
					if(d <= directBestDist) {
						directBestDist = d;
						directBest = (EntityLivingBase) e;
					}
					continue;
				}

				// 2. 兜底窄准星锥角（约 6° 内且无实体墙阻挡），让实战移动瞄准更顺手
				double cx = e.posX - eye.xCoord;
				double cy = (e.posY + e.height * 0.55D) - eye.yCoord;
				double cz = e.posZ - eye.zCoord;
				double dist = Math.sqrt(cx * cx + cy * cy + cz * cz);
				if(dist > 0.2D && dist <= maxDist) {
					double dot = (cx * look.xCoord + cy * look.yCoord + cz * look.zCoord) / dist;
					if(dot >= 0.994D) {
						double perp = dist * Math.sqrt(Math.max(0.0D, 1.0D - dot * dot));
						double score = perp * 4.0D + dist * 0.08D;
						if(score < coneBestScore) {
							coneBestScore = score;
							coneBest = (EntityLivingBase) e;
						}
					}
				}
			}
		}
		return (directBest != null) ? directBest : coneBest;
	}

	private static void sendMsg(EntityPlayer player, EnumChatFormatting color, String key, Object... args) {
		ChatComponentTranslation msg = new ChatComponentTranslation(key, args);
		msg.getChatStyle().setColor(color);
		player.addChatComponentMessage(msg);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		String modeName = StatCollector.translateToLocal("mnga.gull.whistle.mode." + getMode(stack));
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocalFormatted("item.gull_whistle.mode_line", modeName));
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("item.gull_whistle.desc"));
		list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("item.gull_whistle.desc2"));
	}
}
