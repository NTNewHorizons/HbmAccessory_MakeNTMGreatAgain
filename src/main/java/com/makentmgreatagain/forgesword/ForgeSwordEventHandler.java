package com.makentmgreatagain.forgesword;

import java.util.List;

import com.hbm.blocks.machine.NTMAnvil;
import com.hbm.items.ModItems;
import com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge;
import com.hbm.util.ContaminationUtil;
import com.hbm.util.ContaminationUtil.ContaminationType;
import com.hbm.util.ContaminationUtil.HazardType;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.DamageAffinity;
import com.makentmgreatagain.forgesword.ItemCustomForgeSword.ComputedStats;

import cpw.mods.fml.common.eventhandler.Event.Result;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/**
 * 定制锻刀全链路事件处理器（同时注册到 Forge 总线与 FML 总线）：
 * <ul>
 *   <li><b>电弧炉控温加热</b>（WorldTickEvent 监听 {@link TileEntityMachineArcFurnaceLarge}，对数慢速升温，超温销毁为废料）；</li>
 *   <li><b>1.7.10 无副手铁砧锻打</b>（Shift+右键架上/取下剑胚，HBM 粉碎锤敲击推进进度）；</li>
 *   <li><b>世界流体 / 工作台淬火</b>（按温度、流体剧烈度与韧性/稳定度判定淬裂报废）；</li>
 *   <li><b>战斗伤害与部件机制</b>（破甲、元素/真伤/扣血转化、弯刃顺劈、蛇刃流血、武士刀速斩、护手减伤、低稳反噬）。</li>
 * </ul>
 */
public class ForgeSwordEventHandler {

	/** 对数控温参数：20°C -> 1300°C 约 1.7 分钟，20°C -> 2200°C 约 3.1 分钟 */
	private static final double HEAT_K = 1.15D;
	private static final double HEAT_SCALE = 180.0D;
	private static final double HEAT_MIN_RATE = 0.20D;
	/** 允许流体淬火的最低温度 */
	public static final float MIN_QUENCH_TEMP_C = 300.0F;

	private static final ThreadLocal<Integer> SUPPRESS_REENTRY = new ThreadLocal<Integer>();

	private static void enterSuppress() {
		Integer cur = SUPPRESS_REENTRY.get();
		SUPPRESS_REENTRY.set(Integer.valueOf(cur == null ? 1 : cur.intValue() + 1));
	}

	private static void exitSuppress() {
		Integer cur = SUPPRESS_REENTRY.get();
		if(cur == null || cur.intValue() <= 1) SUPPRESS_REENTRY.remove();
		else SUPPRESS_REENTRY.set(Integer.valueOf(cur.intValue() - 1));
	}

	private static boolean isSuppressed() {
		Integer cur = SUPPRESS_REENTRY.get();
		return cur != null && cur.intValue() > 0;
	}

	// =========================================================================
	// 1. 电弧炉慢速对数控温加热与超温报废 (FML Bus: WorldTickEvent)
	// =========================================================================

	@SubscribeEvent
	public void onWorldTick(TickEvent.WorldTickEvent event) {
		if(event.phase != TickEvent.Phase.END) return;
		World world = event.world;
		if(world == null || world.isRemote) return;

		@SuppressWarnings("rawtypes")
		List teList = world.loadedTileEntityList;
		if(teList == null || teList.isEmpty()) return;

		for(int idx = 0; idx < teList.size(); idx++) {
			Object obj = teList.get(idx);
			if(!(obj instanceof TileEntityMachineArcFurnaceLarge)) continue;
			tickArcFurnace((TileEntityMachineArcFurnaceLarge) obj, world);
		}
	}

	private static void tickArcFurnace(TileEntityMachineArcFurnaceLarge te, World world) {
		if(te.slots == null || te.slots.length < 30) return;

		// A. 队列槽 slots[25..29] 自动送入熔炼格 slots[5..24]（无论炉盖开关或固液模式，只要未处于运行中就立刻上料）
		if(!te.isProgressing) {
			boolean moved = false;
			for(int q = 25; q < 30; q++) {
				ItemStack qs = te.slots[q];
				if(!ItemCustomForgeSword.isHeatable(qs)) continue;
				for(int s = 5; s < 25; s++) {
					if(te.slots[s] == null) {
						te.slots[s] = qs;
						te.slots[q] = null;
						moved = true;
						break;
					}
				}
			}
			if(moved) te.markDirty();
		}

		// 检查熔炼槽 slots[5..24] 中是否有待加热剑胚
		boolean hasHeatableSword = false;
		for(int i = 5; i < 25; i++) {
			if(ItemCustomForgeSword.isHeatable(te.slots[i])) {
				hasHeatableSword = true;
				break;
			}
		}
		if(!hasHeatableSword) return;

		// B. 若电弧炉里只放了剑胚（无其他标准矿石配方），抵消 updateEntity 刚加的开盖步长并自动合盖通电加热
		boolean heatingActive = te.isProgressing;
		if(!heatingActive && te.power > 0L && te.hasElectrodes() && te.liquids.isEmpty() && te.delay <= 0) {
			long consumption = (long) (1000L * Math.pow(5, Math.max(0, te.upgrade)));
			float lidStep = (float) (1.0D / (60.0D / (te.upgrade * 0.5D + 1.0D)));
			if(te.lid > lidStep + 0.001F) {
				// updateEntity 刚加过 1 倍 lidStep，这里扣 2 倍实现净平滑合盖
				te.lid -= lidStep * 2.0F;
				if(te.lid < 0.0F) te.lid = 0.0F;
				te.hasMaterial = true;
				te.networkPackNT(150);
			} else if(te.power >= consumption) {
				te.lid = 0.0F;
				te.power -= consumption;
				te.isProgressing = true;
				te.hasMaterial = true;
				te.decideElectrodeState();
				te.networkPackNT(150);
				heatingActive = true;
			}
		}

		if(!heatingActive) return;

		// C. 按对数减速 + 保底速率缓慢升温；超过上限温度立即销毁替换为 HBM 废料
		boolean dirty = false;
		for(int i = 5; i < 25; i++) {
			ItemStack st = te.slots[i];
			if(!ItemCustomForgeSword.isHeatable(st)) continue;

			float tempC = ItemCustomForgeSword.getCurrentTempC(st, world);
			float maxTempC = ItemCustomForgeSword.getMaxTempC(st);
			double deltaT = Math.max(HEAT_MIN_RATE,
					HEAT_K / Math.log(Math.E + Math.max(0.0D, tempC - 20.0D) / HEAT_SCALE));
			float nextTemp = (float) (tempC + deltaT);

			if(nextTemp > maxTempC) {
				// 超温熔毁报废 -> HBM 废料
				te.slots[i] = new ItemStack(ModItems.scrap, 1);
				world.playSoundEffect(te.xCoord + 0.5D, te.yCoord + 1.5D, te.zCoord + 0.5D, "random.fizz", 1.1F, 0.7F);
				dirty = true;
			} else {
				ItemCustomForgeSword.setCurrentTempC(st, nextTemp, world);
				dirty = true;
			}
		}
		if(dirty) {
			te.markDirty();
		}
	}

	// =========================================================================
	// 2. 分级铁砧架设剑胚 + HBM 粉碎锤锻打 + 世界流体淬火 (Forge Bus)
	// =========================================================================

	@SubscribeEvent
	public void onPlayerInteract(PlayerInteractEvent event) {
		if(event == null || event.entityPlayer == null || event.world == null) return;
		EntityPlayer player = event.entityPlayer;
		World world = event.world;
		ItemStack held = player.getHeldItem();

		// 2A. 铁砧交互（架设 / 取下 / 粉碎锤敲击）
		if(event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
				|| event.action == PlayerInteractEvent.Action.LEFT_CLICK_BLOCK) {
			Block block = world.getBlock(event.x, event.y, event.z);
			if(block instanceof NTMAnvil) {
				EntityAnvilSword mounted = findMountedSword(world, event.x, event.y, event.z);

				// Shift+右键架上剑胚（无须开 GUI）
				if(event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK && player.isSneaking()) {
					if(mounted == null && held != null && held.getItem() instanceof ItemCustomForgeSword) {
						event.useBlock = Result.DENY;
						event.useItem = Result.DENY;
						event.setCanceled(true);
						if(!world.isRemote) {
							int meta = world.getBlockMetadata(event.x, event.y, event.z);
							ItemStack copy = held.copy();
							copy.stackSize = 1;
							EntityAnvilSword ent = new EntityAnvilSword(world, event.x, event.y, event.z, meta, copy);
							world.spawnEntityInWorld(ent);
							if(!player.capabilities.isCreativeMode) {
								held.stackSize--;
								if(held.stackSize <= 0) {
									player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
								}
								player.inventoryContainer.detectAndSendChanges();
							}
							world.playSoundEffect(event.x + 0.5D, event.y + 1.0D, event.z + 0.5D, "random.anvil_land", 0.55F, 1.25F);
						}
						return;
					}
					if(mounted != null && held == null) {
						event.useBlock = Result.DENY;
						event.useItem = Result.DENY;
						event.setCanceled(true);
						if(!world.isRemote) {
							retrieveMountedSword(player, mounted);
						}
						return;
					}
				}

				// 铁砧上架着剑胚 + 手持 HBM 粉碎锤（左键或右键均可敲击锻打）
				if(mounted != null && isSmashingHammer(held)) {
					event.useBlock = Result.DENY;
					event.useItem = Result.DENY;
					event.setCanceled(true);
					if(!world.isRemote) {
						tryHammerStrike(player, world, (NTMAnvil) block, mounted, held);
					}
					return;
				}
			}
		}

		// 2B. 可选流体淬火：手持已锻成型且趁热的剑胚右键世界流体方块
		if((event.action == PlayerInteractEvent.Action.RIGHT_CLICK_AIR
				|| event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK)
				&& held != null && held.getItem() instanceof ItemCustomForgeSword
				&& ItemCustomForgeSword.getState(held) == ItemCustomForgeSword.STATE_FORGED) {
			MovingObjectPosition mop = raytraceLiquid(world, player);
			if(mop != null && mop.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
				Block fluidBlock = world.getBlock(mop.blockX, mop.blockY, mop.blockZ);
				QuenchFluidType quench = QuenchFluidType.fromWorldBlock(fluidBlock);
				if(quench != null) {
					event.useBlock = Result.DENY;
					event.useItem = Result.DENY;
					event.setCanceled(true);
					if(!world.isRemote) {
						performWorldQuench(player, world, held, quench, mop.blockX + 0.5D, mop.blockY + 0.9D, mop.blockZ + 0.5D);
					}
				}
			}
		}
	}

	@SubscribeEvent
	public void onEntityInteract(EntityInteractEvent event) {
		if(event == null || !(event.target instanceof EntityAnvilSword)) return;
		EntityPlayer player = event.entityPlayer;
		EntityAnvilSword mounted = (EntityAnvilSword) event.target;
		World world = player.worldObj;
		ItemStack held = player.getHeldItem();

		if(player.isSneaking() && held == null) {
			event.setCanceled(true);
			if(!world.isRemote) {
				retrieveMountedSword(player, mounted);
			}
			return;
		}
		if(isSmashingHammer(held)) {
			event.setCanceled(true);
			if(!world.isRemote) {
				Block b = world.getBlock(mounted.getAnvilX(), mounted.getAnvilY(), mounted.getAnvilZ());
				if(b instanceof NTMAnvil) {
					tryHammerStrike(player, world, (NTMAnvil) b, mounted, held);
				}
			}
		}
	}

	@SubscribeEvent
	public void onAttackEntity(AttackEntityEvent event) {
		if(event == null || !(event.target instanceof EntityAnvilSword)) return;
		EntityPlayer player = event.entityPlayer;
		EntityAnvilSword mounted = (EntityAnvilSword) event.target;
		ItemStack held = player.getHeldItem();
		event.setCanceled(true);
		if(!player.worldObj.isRemote && isSmashingHammer(held)) {
			Block b = player.worldObj.getBlock(mounted.getAnvilX(), mounted.getAnvilY(), mounted.getAnvilZ());
			if(b instanceof NTMAnvil) {
				tryHammerStrike(player, player.worldObj, (NTMAnvil) b, mounted, held);
			}
		}
	}

	private static boolean isSmashingHammer(ItemStack stack) {
		return stack != null && stack.getItem() != null && stack.getItem() == ModItems.smashing_hammer;
	}

	@SuppressWarnings("unchecked")
	private static EntityAnvilSword findMountedSword(World world, int ax, int ay, int az) {
		AxisAlignedBB box = AxisAlignedBB.getBoundingBox(ax, ay + 0.8D, az, ax + 1.0D, ay + 1.8D, az + 1.0D);
		List<EntityAnvilSword> list = world.getEntitiesWithinAABB(EntityAnvilSword.class, box);
		if(list == null || list.isEmpty()) return null;
		for(int i = 0; i < list.size(); i++) {
			EntityAnvilSword e = list.get(i);
			if(e != null && !e.isDead) return e;
		}
		return null;
	}

	private static void retrieveMountedSword(EntityPlayer player, EntityAnvilSword mounted) {
		ItemStack stack = mounted.getSwordStack();
		if(stack != null) {
			ItemStack copy = stack.copy();
			if(player.getHeldItem() == null) {
				player.inventory.setInventorySlotContents(player.inventory.currentItem, copy);
			} else if(!player.inventory.addItemStackToInventory(copy)) {
				player.dropPlayerItemWithRandomChoice(copy, false);
			}
			player.inventoryContainer.detectAndSendChanges();
		}
		mounted.setDead();
		player.worldObj.playSoundAtEntity(player, "random.pop", 0.6F, 1.1F);
	}

	private static void tryHammerStrike(EntityPlayer player, World world, NTMAnvil anvil,
			EntityAnvilSword mounted, ItemStack hammer) {
		ItemStack sword = mounted.getSwordStack();
		if(sword == null || !(sword.getItem() instanceof ItemCustomForgeSword)) return;

		int state = ItemCustomForgeSword.getState(sword);
		if(state != ItemCustomForgeSword.STATE_RAW_BLANK) {
			sendNotice(player, EnumChatFormatting.GREEN, "mnga.forgesword.msg.already_forged");
			return;
		}

		int reqTier = ItemCustomForgeSword.getReqAnvilTier(sword);
		if(anvil.tier < reqTier) {
			world.playSoundEffect(mounted.posX, mounted.posY, mounted.posZ, "random.anvil_land", 0.65F, 0.55F);
			sendNotice(player, EnumChatFormatting.RED, "mnga.forgesword.msg.anvil_tier_low",
					Integer.valueOf(reqTier), Integer.valueOf(anvil.tier));
			return;
		}

		float temp = ItemCustomForgeSword.getCurrentTempC(sword, world);
		float plastic = ItemCustomForgeSword.getPlasticThresholdC(sword);
		if(temp < plastic) {
			world.playSoundEffect(mounted.posX, mounted.posY, mounted.posZ, "random.anvil_land", 0.55F, 0.65F);
			sendNotice(player, EnumChatFormatting.YELLOW, "mnga.forgesword.msg.too_cold",
					Integer.valueOf(Math.round(temp)));
			return;
		}

		boolean finished = ItemCustomForgeSword.applyHammerStrike(sword, world);
		mounted.setSwordStack(sword);

		if(!player.capabilities.isCreativeMode && hammer.isItemStackDamageable()) {
			hammer.damageItem(1, player);
		}

		// 火星与铁砧音效
		world.playSoundEffect(mounted.posX, mounted.posY, mounted.posZ,
				finished ? "random.anvil_use" : "random.anvil_land",
				1.0F, finished ? 1.18F : (0.95F + world.rand.nextFloat() * 0.25F));
		spawnForgeSparks(world, mounted.posX, mounted.posY + 0.08D, mounted.posZ, finished ? 18 : 9);

		if(finished) {
			sendNotice(player, EnumChatFormatting.GREEN, "mnga.forgesword.msg.forge_complete");
		} else {
			ComputedStats st = ItemCustomForgeSword.computeStats(sword);
			int pct = (st.forgeHits * 100) / Math.max(1, st.forgeMaxHits);
			sendNotice(player, EnumChatFormatting.GOLD, "mnga.forgesword.msg.forge_progress",
					Integer.valueOf(pct), Integer.valueOf(Math.round(ItemCustomForgeSword.getCurrentTempC(sword, world))));
		}
	}

	private static void performWorldQuench(EntityPlayer player, World world, ItemStack sword,
			QuenchFluidType quench, double fx, double fy, double fz) {
		float temp = ItemCustomForgeSword.getCurrentTempC(sword, world);
		if(temp < MIN_QUENCH_TEMP_C) {
			sendNotice(player, EnumChatFormatting.YELLOW, "mnga.forgesword.msg.quench_too_cold",
					Integer.valueOf(Math.round(temp)));
			return;
		}

		boolean ok = ItemCustomForgeSword.applyQuench(sword, quench, world, world.rand);
		world.playSoundEffect(fx, fy, fz, "random.fizz", 1.25F, 0.85F + world.rand.nextFloat() * 0.25F);
		spawnQuenchSteam(world, fx, fy, fz, ok ? 16 : 24);

		if(!ok) {
			// 淬裂报废 -> 变为 HBM 废料
			player.inventory.setInventorySlotContents(player.inventory.currentItem, new ItemStack(ModItems.scrap, 1));
			player.inventoryContainer.detectAndSendChanges();
			world.playSoundEffect(fx, fy, fz, "random.break", 1.1F, 0.75F);
			sendNotice(player, EnumChatFormatting.RED, "mnga.forgesword.msg.quench_cracked");
		} else {
			player.inventoryContainer.detectAndSendChanges();
			world.playSoundEffect(fx, fy, fz, "random.orb", 0.75F, 1.25F);
			sendNotice(player, EnumChatFormatting.AQUA, "mnga.forgesword.msg.quench_success",
					new ChatComponentTranslation(quench.getNameKey()));
		}
	}

	/** 工作台容器淬火落地掷骰（预览槽不随机抖动，真正取出合成结果时判定淬裂并返还空容器）。 */
	@SubscribeEvent
	public void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
		if(event == null || event.player == null || event.player.worldObj == null || event.player.worldObj.isRemote) return;
		ItemStack crafted = event.crafting;
		if(crafted == null || !(crafted.getItem() instanceof ItemCustomForgeSword)) return;
		if(!crafted.hasTagCompound() || !crafted.getTagCompound().hasKey("PendingQuench")) return;

		String qId = crafted.getTagCompound().getString("PendingQuench");
		float entryTemp = crafted.getTagCompound().getFloat("PendingQuenchTemp");
		crafted.getTagCompound().removeTag("PendingQuench");
		crafted.getTagCompound().removeTag("PendingQuenchTemp");

		QuenchFluidType quench = QuenchFluidType.byId(qId);
		if(quench == QuenchFluidType.NONE) return;

		ComputedStats st = ItemCustomForgeSword.computeStats(crafted);
		float crackChance = quench.computeCrackChance(entryTemp, st.maxTempC, st.toughness, st.stability);
		World world = event.player.worldObj;
		// 若所用 HBM 流体容器本身没有 vanilla containerItem，合成消耗后自动返还空容器
		if(event.craftMatrix != null) {
			for(int i = 0; i < event.craftMatrix.getSizeInventory(); i++) {
				ItemStack ing = event.craftMatrix.getStackInSlot(i);
				if(ing == null || ing.getItem() instanceof ItemCustomForgeSword) continue;
				if(QuenchFluidType.fromFluidContainer(ing) != null && !ing.getItem().hasContainerItem(ing)) {
					ItemStack empty = QuenchFluidType.getEmptyContainerAfterQuench(ing);
					if(empty != null) {
						if(!event.player.inventory.addItemStackToInventory(empty)) {
							event.player.dropPlayerItemWithRandomChoice(empty, false);
						}
					}
					break;
				}
			}
		}
		world.playSoundAtEntity(event.player, "random.fizz", 1.1F, 0.9F);

		if(world.rand.nextFloat() < crackChance) {
			// 淬裂报废：直接替换为空手/合成结果变为废料
			crafted.func_150996_a(ModItems.scrap);
			crafted.setItemDamage(0);
			crafted.setTagCompound(null);
			world.playSoundAtEntity(event.player, "random.break", 1.0F, 0.75F);
			sendNotice(event.player, EnumChatFormatting.RED, "mnga.forgesword.msg.quench_cracked");
		} else {
			sendNotice(event.player, EnumChatFormatting.AQUA, "mnga.forgesword.msg.quench_success",
					new ChatComponentTranslation(quench.getNameKey()));
		}
	}

	private static MovingObjectPosition raytraceLiquid(World world, EntityPlayer player) {
		float pitch = player.rotationPitch;
		float yaw = player.rotationYaw;
		double x = player.posX;
		double y = player.posY + 1.62D - player.yOffset;
		double z = player.posZ;
		Vec3 start = Vec3.createVectorHelper(x, y, z);
		float cosYaw = MathHelper.cos(-yaw * 0.017453292F - (float) Math.PI);
		float sinYaw = MathHelper.sin(-yaw * 0.017453292F - (float) Math.PI);
		float cosPitch = -MathHelper.cos(-pitch * 0.017453292F);
		float sinPitch = MathHelper.sin(-pitch * 0.017453292F);
		Vec3 end = start.addVector(sinYaw * cosPitch * 4.5D, sinPitch * 4.5D, cosYaw * cosPitch * 4.5D);
		return world.func_147447_a(start, end, true, false, false);
	}

	private static void spawnForgeSparks(World world, double x, double y, double z, int count) {
		if(!(world instanceof WorldServer)) return;
		WorldServer ws = (WorldServer) world;
		ws.func_147487_a("lava", x, y, z, count, 0.25D, 0.12D, 0.25D, 0.08D);
		ws.func_147487_a("flame", x, y, z, count / 2, 0.20D, 0.10D, 0.20D, 0.04D);
	}

	private static void spawnQuenchSteam(World world, double x, double y, double z, int count) {
		if(!(world instanceof WorldServer)) return;
		WorldServer ws = (WorldServer) world;
		ws.func_147487_a("cloud", x, y, z, count, 0.30D, 0.20D, 0.30D, 0.05D);
		ws.func_147487_a("splash", x, y, z, count, 0.35D, 0.15D, 0.35D, 0.08D);
	}

	private static void sendNotice(EntityPlayer player, EnumChatFormatting color, String key, Object... args) {
		if(player == null) return;
		ChatComponentTranslation msg = new ChatComponentTranslation(key, args);
		msg.getChatStyle().setColor(color);
		player.addChatMessage(msg);
	}

	// =========================================================================
	// 3. 定制剑战斗机制结算 (Forge Bus: LivingHurtEvent)
	// =========================================================================

	@SubscribeEvent
	public void onLivingHurt(LivingHurtEvent event) {
		if(event == null || event.entityLiving == null || event.entityLiving.worldObj.isRemote) return;
		if(isSuppressed()) return;
		if(event.source == null || event.ammount <= 0.0F) return;

		// A. 持剑防守：护手减伤被动
		if(event.entityLiving instanceof EntityPlayer) {
			EntityPlayer def = (EntityPlayer) event.entityLiving;
			ItemStack held = def.getHeldItem();
			if(held != null && held.getItem() instanceof ItemCustomForgeSword
					&& !event.source.isDamageAbsolute()
					&& event.source != DamageSource.outOfWorld) {
				ComputedStats dst = ItemCustomForgeSword.computeStats(held);
				if(dst.guardDefenseDR > 0.0F) {
					float dr = def.isBlocking() ? Math.min(0.45F, dst.guardDefenseDR * 2.0F) : dst.guardDefenseDR;
					event.ammount *= (1.0F - dr);
				}
			}
		}

		// B. 玩家持定制剑进攻
		Entity attackerEnt = event.source.getEntity();
		if(!(attackerEnt instanceof EntityPlayer)) return;
		if(event.source.isProjectile()) return;
		EntityPlayer attacker = (EntityPlayer) attackerEnt;
		ItemStack held = attacker.getHeldItem();
		if(held == null || !(held.getItem() instanceof ItemCustomForgeSword)) return;

		ComputedStats st = ItemCustomForgeSword.computeStats(held);
		if(st.state == ItemCustomForgeSword.STATE_RAW_BLANK) {
			// 生剑胚未锻打：锁死极低钝击伤害，不触发任何特殊机制
			event.ammount = Math.min(event.ammount, 2.0F);
			return;
		}

		EntityLivingBase target = event.entityLiving;
		float dmg = event.ammount;

		// 1) 部件造型机制：弯尾/武士刀跳劈暴击、向上弯护手反击增伤
		boolean isFallingCrit = !attacker.onGround && attacker.fallDistance > 0.0F;
		if(isFallingCrit && (st.pommel == SwordPartType.POMMEL_CURVED_TAIL || st.blade == SwordPartType.BLADE_KATANA)) {
			dmg *= (st.blade == SwordPartType.BLADE_KATANA ? 1.22F : 1.12F);
		}

		// 2) 攻速影响：高攻速压低目标无敌帧，实现干脆利落的连斩手感
		if(st.attackSpeedBonus > 0.05F) {
			int shave = Math.min(7, Math.round(st.attackSpeedBonus * 12.0F));
			int targetHurts = Math.max(11, 20 - shave);
			target.maxHurtResistantTime = targetHurts;
		}

		// 3) 破甲穿刺转化
		float pierceDmg = dmg * Math.min(0.75F, st.armorPierce * 0.65F);
		event.ammount = Math.max(1.0F, dmg - pierceDmg);

		enterSuppress();
		try {
			if(pierceDmg > 0.4F) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor(), pierceDmg);
			}

			// 4) 元素 / 特殊伤害转化
			applyAffinityEffect(attacker, target, st, dmg);

			// 5) 弯曲刃 / 长把顺劈 AoE
			if(st.blade == SwordPartType.BLADE_CURVED || st.grip == SwordPartType.GRIP_LONG) {
				double radius = (st.blade == SwordPartType.BLADE_CURVED && st.grip == SwordPartType.GRIP_LONG) ? 3.4D : 2.5D;
				float cleaveDmg = dmg * (st.blade == SwordPartType.BLADE_CURVED ? 0.55F : 0.35F);
				AxisAlignedBB box = target.boundingBox.expand(radius, 1.2D, radius);
				@SuppressWarnings("unchecked")
				List<EntityLivingBase> near = target.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
				for(int i = 0; i < near.size(); i++) {
					EntityLivingBase e = near.get(i);
					if(e == null || e == attacker || e == target || !e.isEntityAlive()) continue;
					e.attackEntityFrom(DamageSource.causePlayerDamage(attacker), cleaveDmg);
				}
			}

			// 6) 马来蛇刃持续撕裂流血
			if(st.blade == SwordPartType.BLADE_KRIS) {
				target.addPotionEffect(new PotionEffect(Potion.wither.id, 60, 0));
			}

			// 7) 低温淬火脆化减速
			if(st.state == ItemCustomForgeSword.STATE_QUENCHED && st.quench == QuenchFluidType.CRYO) {
				target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 2));
			}

			// 8) 低稳定度高危合金反噬（玩家往剑里狂堆高危核素/迪伽马而不加稳定剂时）
			if(st.stability < 0.72F && !attacker.capabilities.isCreativeMode) {
				float chance = Math.min(0.45F, (0.72F - st.stability) * 0.75F);
				if(attacker.worldObj.rand.nextFloat() < chance) {
					if(st.affinity == DamageAffinity.RADIATION) {
						ContaminationUtil.contaminate(attacker, HazardType.RADIATION, ContaminationType.CREATIVE, 1.8F);
					} else if(st.affinity == DamageAffinity.FIRE) {
						attacker.setFire(2);
					} else {
						attacker.attackEntityFrom(DamageSource.magic, 1.5F);
					}
				}
			}
		} finally {
			exitSuppress();
		}
	}

	private static void applyAffinityEffect(EntityPlayer attacker, EntityLivingBase target, ComputedStats st, float baseDmg) {
		if(st.affinity == DamageAffinity.PHYSICAL || st.affinityPower <= 0.05F) return;
		float p = st.affinityPower;

		switch(st.affinity) {
		case ACID:
			target.addPotionEffect(new PotionEffect(Potion.weakness.id, 80, p > 0.6F ? 1 : 0));
			target.addPotionEffect(new PotionEffect(Potion.poison.id, 70, p > 0.65F ? 1 : 0));
			break;
		case RADIATION:
			ContaminationUtil.contaminate(target, HazardType.RADIATION, ContaminationType.CREATIVE, 8.0F + 28.0F * p);
			break;
		case FIRE:
			target.setFire(3 + Math.round(5.0F * p));
			if(st.quench == QuenchFluidType.BALEFIRE) {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.inFire, baseDmg * 0.18F);
			}
			break;
		case ARC:
			// 电弧跳链附近 1~2 名敌人
			AxisAlignedBB box = target.boundingBox.expand(3.5D, 2.0D, 3.5D);
			@SuppressWarnings("unchecked")
			List<EntityLivingBase> near = target.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box);
			int chained = 0;
			for(int i = 0; i < near.size() && chained < 2; i++) {
				EntityLivingBase e = near.get(i);
				if(e == null || e == attacker || e == target || !e.isEntityAlive()) continue;
				e.attackEntityFrom(DamageSource.magic, baseDmg * (0.28F * p));
				chained++;
			}
			break;
		case TRUE_DMG:
			float trueDmg = Math.max(1.5F, baseDmg * (0.28F * p));
			target.hurtResistantTime = 0;
			target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor().setDamageIsAbsolute(), trueDmg);
			break;
		case HP_CUT:
			float cut = Math.min(40.0F, Math.max(1.0F, target.getMaxHealth() * (0.035F * p)));
			if(target.getHealth() > cut + 0.5F) {
				target.setHealth(target.getHealth() - cut);
			} else {
				target.hurtResistantTime = 0;
				target.attackEntityFrom(DamageSource.causePlayerDamage(attacker).setDamageBypassesArmor().setDamageIsAbsolute(), cut + 2.0F);
			}
			break;
		default:
			break;
		}
	}
}
