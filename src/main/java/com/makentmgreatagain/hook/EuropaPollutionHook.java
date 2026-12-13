package com.makentmgreatagain.hook;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import com.hbm.handler.pollution.PollutionHandler;
import com.hbm.handler.pollution.PollutionHandler.PollutionType;
import com.hbm.tileentity.machine.TileEntityChimneyBase;
import com.hbm.tileentity.machine.TileEntityChimneyIndustrial;
import com.makentmgreatagain.europa.EuropaCleanRoomManager;
import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.europa.EuropaRoomAtmosphere;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 欧罗巴污染系统隔离与原版 {@link PollutionHandler} 复用 Hook：
 * <ul>
 *   <li>写入分流：发生在洁净室内的产污优先进入房间气池/洗涤机负载；伸出舱外的烟囱按烟囱顶口坐标判定，正常写入欧罗巴室外 {@link PollutionHandler}；</li>
 *   <li>屏蔽穿墙效应：玩家或生物处于达标正压洁净室内时，跳过原版 64×64 柱状网格毒气/铅中毒/咳嗽效果；</li>
 *   <li>跳过无效空转：欧罗巴维度跳过 {@code PollutionHandler.handleWorldDestruction} 草皮破坏扫描；</li>
 *   <li>屏蔽渲染冲突：欧罗巴维度跳过 {@code ModEventHandlerRenderer} 的原版烟灰灰雾，避免与酸雾/风暴渲染打架。</li>
 * </ul>
 */
public final class EuropaPollutionHook {

	private static final ThreadLocal<Boolean> DIRECT_OUTDOOR_BYPASS = new ThreadLocal<Boolean>();

	private EuropaPollutionHook() {}

	/** 供洁净室泄压逻辑直接向欧罗巴室外 {@link PollutionHandler} 写入污染（绕过室内分流拦截）。 */
	public static void incrementOutdoorPollutionDirect(World world, int x, int y, int z, PollutionType type, float amount) {
		if(world == null || world.isRemote || type == null || amount <= 0.0F) return;
		Boolean prev = DIRECT_OUTDOOR_BYPASS.get();
		DIRECT_OUTDOOR_BYPASS.set(Boolean.TRUE);
		try {
			PollutionHandler.incrementPollution(world, x, y, z, type, amount);
		} finally {
			if(prev == null) {
				DIRECT_OUTDOOR_BYPASS.remove();
			} else {
				DIRECT_OUTDOOR_BYPASS.set(prev);
			}
		}
	}

	/**
	 * 由 ASM 注入 {@link PollutionHandler#incrementPollution(World, int, int, int, PollutionType, float)} 入口。
	 * @return {@code true} 表示已被欧罗巴室内洁净室气池截留，原方法应立即返回；{@code false} 表示照常写入室外污染表。
	 */
	public static boolean shouldDivertPollution(World world, int x, int y, int z, PollutionType type, float amount) {
		if(Boolean.TRUE.equals(DIRECT_OUTDOOR_BYPASS.get())) return false;
		if(world == null || world.isRemote || type == null || amount <= 0.0F) return false;
		if(!EuropaLostMode.isEuropaWorld(world)) return false;

		// 烟囱底座常位于室内，但烟囱顶口若已伸出屋顶到室外，应正常写入室外 PollutionHandler
		if(world.blockExists(x, y, z)) {
			TileEntity te = world.getTileEntity(x, y, z);
			if(te instanceof TileEntityChimneyBase) {
				int exhaustY = (te instanceof TileEntityChimneyIndustrial) ? (y + 23) : (y + 13);
				EuropaRoomAtmosphere topRoom = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, exhaustY, z);
				if(topRoom == null) {
					return false;
				}
				topRoom.injectIndoorPollution(type, amount);
				return true;
			}
		}

		EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y, z);
		if(room == null) {
			room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, x, y + 1, z);
		}
		if(room != null && (room.isCompliantCleanRoom() || room.getStatus() == EuropaRoomAtmosphere.STATUS_DEPRESSURIZING)) {
			room.injectIndoorPollution(type, amount);
			return true;
		}
		return false;
	}

	/**
	 * 由 ASM 注入 {@link PollutionHandler#handleWorldDestruction()} 的 {@code perWorld.entrySet()} 返回值过滤：
	 * 欧罗巴维度无草方块，直接剔除跳过每 tick 的地表侵蚀空转扫描（零中段跳转，100% 栈帧安全）。
	 */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static Set filterDestructionWorlds(Set entries) {
		if(entries == null || entries.isEmpty()) return entries;
		boolean hasEuropa = false;
		for(Object obj : entries) {
			if(obj instanceof Map.Entry) {
				Object key = ((Map.Entry) obj).getKey();
				if(key instanceof World && EuropaLostMode.isEuropaWorld((World) key)) {
					hasEuropa = true;
					break;
				}
			}
		}
		if(!hasEuropa) return entries;
		if(entries.size() == 1) return Collections.emptySet();
		Set filtered = new LinkedHashSet(entries.size());
		for(Object obj : entries) {
			if(obj instanceof Map.Entry) {
				Object key = ((Map.Entry) obj).getKey();
				if(key instanceof World && EuropaLostMode.isEuropaWorld((World) key)) {
					continue;
				}
			}
			filtered.add(obj);
		}
		return filtered;
	}

	/**
	 * 由 ASM 注入 {@code ModEventHandlerRenderer.thickenFog} 与 {@code tintFog} 读取 {@code renderSoot} 之后：
	 * 欧罗巴维度将烟灰渲染读数归零，屏蔽原版烟灰灰雾以免与欧罗巴酸雾/风暴冲突。
	 */
	@SideOnly(Side.CLIENT)
	public static float filterRenderSoot(float soot) {
		return shouldSuppressSootFog() ? 0.0F : soot;
	}

	/**
	 * 由 ASM 注入 {@code EntityEffectHandler.handlePollution(EntityLivingBase)} 入口。
	 * 实体位于欧罗巴达标正压洁净室内时，屏蔽原版 64×64 柱状网格穿墙施加的毒气、铅中毒与咳嗽效果。
	 */
	public static boolean shouldSkipEntityPollution(EntityLivingBase entity) {
		if(entity == null || entity.worldObj == null || entity.worldObj.isRemote) return false;
		if(!EuropaLostMode.isEuropaWorld(entity.worldObj)) return false;
		int px = MathHelper.floor_double(entity.posX);
		int py = MathHelper.floor_double(entity.posY + entity.getEyeHeight());
		int pz = MathHelper.floor_double(entity.posZ);
		return EuropaCleanRoomManager.isInCompliantCleanRoom(entity.worldObj, px, py, pz);
	}

	/**
	 * 由 ASM 注入 {@code ModEventHandlerRenderer.thickenFog} 与 {@code tintFog}：
	 * 欧罗巴维度屏蔽原版烟灰灰雾，避免与欧罗巴酸雾/酸雾暴渲染冲突。
	 */
	@SideOnly(Side.CLIENT)
	public static boolean shouldSuppressSootFog() {
		try {
			Minecraft mc = Minecraft.getMinecraft();
			return mc != null && mc.theWorld != null && EuropaLostMode.isEuropaWorld(mc.theWorld);
		} catch(Throwable ignored) {
			return false;
		}
	}
}
