package com.makentmgreatagain.europa;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.hbm.handler.pollution.PollutionHandler;
import com.hbm.handler.pollution.PollutionHandler.PollutionType;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * HBM 盖革计数器风格「随身大气检测仪」(Handheld Atmosphere Analyzer)：
 * <ul>
 *   <li><b>随身实时 HUD</b>：只需放在快捷栏或背包内，即可在屏幕左上角实时显示当前大气压（kPa / atm）
 *       以及当前空气中所有流体组分百分比（与正压空气洗涤机完全一致）；</li>
 *   <li><b>低氧/毒气蜂鸣警报</b>：类似盖革计数器，处于缺氧（O2 &lt; 15%）、泄压或有毒/腐蚀杂气超标环境时周期性发出警示滴声；</li>
 *   <li><b>右键详细报告</b>：在聊天栏输出当前位置完整流体清单（含每项占比与精确气量 mB）与环境安全评估。</li>
 * </ul>
 */
public class ItemAtmosphereDetector extends Item {

	public ItemAtmosphereDetector() {
		setUnlocalizedName("atmosphere_detector");
		setTextureName(MakeNTMGreatAgain.MODID + ":atmosphere_detector");
		setCreativeTab(ModCreativeTabs.TAB_GEAR);
		setMaxStackSize(1);
	}

	/** 判断玩家背包或快捷栏中是否携带随身大气检测仪（与 HBM 盖革计数器一致，无需必须拿在手上）。 */
	public static boolean hasDetectorInInventory(EntityPlayer player) {
		if(player == null || player.inventory == null || ModItems.atmosphere_detector == null) return false;
		ItemStack[] main = player.inventory.mainInventory;
		if(main == null) return false;
		for(int i = 0; i < main.length; i++) {
			ItemStack st = main[i];
			if(st != null && st.getItem() == ModItems.atmosphere_detector) {
				return true;
			}
		}
		return false;
	}

	/** 计算某世界坐标处的室外环境基准气压（kPa）。 */
	public static float getOutdoorPressureKpa(World world) {
		if(world == null || !EuropaLostMode.isEuropaWorld(world)) return 101.3F;
		EuropaStormManager.StormData data = EuropaStormManager.getData(world);
		if(data == null) return 101.3F;
		return EuropaStormManager.computePressureKpa(data, world.getTotalWorldTime());
	}

	/** 统一计算某房间气池的当前大气压（kPa），供洗涤机与随身大气检测仪共用，保证两者读数完全一致。 */
	public static float computeCurrentPressureKpa(World world, EuropaRoomAtmosphere room) {
		float outdoor = getOutdoorPressureKpa(world);
		if(room == null) return outdoor;
		return room.computePressureKpa(outdoor);
	}

	@Override
	public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean inHand) {
		if(world == null || world.isRemote || !(entity instanceof EntityPlayer)) return;
		if(!EuropaLostMode.isEuropaWorld(world)) return;
		if(world.getTotalWorldTime() % 40L != 0L) return;

		EntityPlayer player = (EntityPlayer) entity;
		// 若背包携带多台检测仪，仅由第一台发声避免叠音
		if(!isFirstDetectorSlot(player, slot)) return;

		int px = MathHelper.floor_double(player.posX);
		int py = MathHelper.floor_double(player.posY + player.getEyeHeight());
		int pz = MathHelper.floor_double(player.posZ);
		EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, px, py, pz);
		if(room == null) return;

		float o2 = room.getO2Ratio();
		float[] hz = room.computeHazardGasRatios();
		boolean hazard = hz[0] >= 0.02F || hz[1] >= 0.02F;
		boolean dep = room.getStatus() == EuropaRoomAtmosphere.STATUS_DEPRESSURIZING;

		if(o2 < 0.05F || hazard) {
			world.playSoundAtEntity(player, "hbm:item.techBleep", 0.45F, 1.35F);
		} else if(o2 < 0.15F || dep) {
			world.playSoundAtEntity(player, "hbm:item.techBleep", 0.30F, 0.95F);
		}
	}

	private static boolean isFirstDetectorSlot(EntityPlayer player, int slot) {
		ItemStack[] main = player.inventory.mainInventory;
		for(int i = 0; i < slot && i < main.length; i++) {
			if(main[i] != null && main[i].getItem() == ModItems.atmosphere_detector) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		if(!world.isRemote) {
			world.playSoundAtEntity(player, "hbm:item.techBoop", 1.0F, 1.0F);
			printDetailedReport(world, player);
		}
		return stack;
	}

	private static void printDetailedReport(World world, EntityPlayer player) {
		sendLine(player, EnumChatFormatting.GOLD, "item.atmosphere_detector.report.header");

		if(!EuropaLostMode.isEuropaWorld(world)) {
			sendLine(player, EnumChatFormatting.GREEN, "item.atmosphere_detector.report.overworld");
			sendLine(player, EnumChatFormatting.AQUA, "item.atmosphere_detector.report.pressure",
					"101.3", "1.00");
			sendLine(player, EnumChatFormatting.GRAY, "item.atmosphere_detector.report.overworld_mix");
			return;
		}

		int px = MathHelper.floor_double(player.posX);
		int py = MathHelper.floor_double(player.posY + player.getEyeHeight());
		int pz = MathHelper.floor_double(player.posZ);
		EuropaRoomAtmosphere room = EuropaCleanRoomManager.getRoomAtmosphereAt(world, px, py, pz);
		float pressureKpa = computeCurrentPressureKpa(world, room);
		String kpaStr = String.format(Locale.US, "%.1f", Float.valueOf(pressureKpa));
		String atmStr = String.format(Locale.US, "%.2f", Float.valueOf(pressureKpa / 101.325F));

		if(room == null) {
			sendLine(player, EnumChatFormatting.YELLOW, "item.atmosphere_detector.report.outdoor");
			EnumChatFormatting pCol = pressureKpa < 80.0F ? EnumChatFormatting.RED
					: (pressureKpa < 98.0F ? EnumChatFormatting.YELLOW : EnumChatFormatting.AQUA);
			sendLine(player, pCol, "item.atmosphere_detector.report.pressure", kpaStr, atmStr);
			sendLine(player, EnumChatFormatting.DARK_GREEN, "item.atmosphere_detector.report.outdoor_eeloo");

			float soot = PollutionHandler.getPollution(world, px, py, pz, PollutionType.SOOT);
			float heavy = PollutionHandler.getPollution(world, px, py, pz, PollutionType.HEAVYMETAL);
			float poison = PollutionHandler.getPollution(world, px, py, pz, PollutionType.POISON);
			if(soot > 0.1F || heavy > 0.1F || poison > 0.1F) {
				sendLine(player, EnumChatFormatting.LIGHT_PURPLE, "item.atmosphere_detector.report.outdoor_poll",
						String.format(Locale.US, "%.1f", Float.valueOf(soot)),
						String.format(Locale.US, "%.1f", Float.valueOf(heavy)),
						String.format(Locale.US, "%.1f", Float.valueOf(poison)));
			}
			return;
		}

		boolean dep = room.getStatus() == EuropaRoomAtmosphere.STATUS_DEPRESSURIZING;
		if(dep) {
			sendLine(player, EnumChatFormatting.GOLD, "item.atmosphere_detector.report.depressurizing",
					Integer.valueOf(room.getVolume()));
		} else {
			sendLine(player, EnumChatFormatting.AQUA, "item.atmosphere_detector.report.sealed",
					Integer.valueOf(room.getVolume()));
		}

		EnumChatFormatting pCol = pressureKpa > 125.0F ? EnumChatFormatting.GOLD
				: (pressureKpa < 95.0F ? EnumChatFormatting.YELLOW : EnumChatFormatting.AQUA);
		sendLine(player, pCol, "item.atmosphere_detector.report.pressure", kpaStr, atmStr);

		float total = room.getTotalGasMb();
		float o2Pct = room.getO2Ratio() * 100.0F;
		float co2Pct = room.getCO2Ratio() * 100.0F;
		float rawPct = room.getRawAirRatio() * 100.0F;
		float smokePct = room.getSmokeRatio() * 100.0F;
		float steamPct = (room.getSteamMb() / total) * 100.0F;

		EnumChatFormatting o2Col = room.getO2Ratio() < 0.05F ? EnumChatFormatting.DARK_RED
				: (room.getO2Ratio() < 0.10F ? EnumChatFormatting.RED
				: (room.getO2Ratio() < 0.15F ? EnumChatFormatting.YELLOW : EnumChatFormatting.AQUA));
		sendFluidEntry(player, o2Col, "mnga.europa.fluid.oxygen", o2Pct, room.getOxygenMb());
		sendFluidEntry(player, EnumChatFormatting.GRAY, Fluids.CARBONDIOXIDE.getConditionalName(), co2Pct, room.getCo2Mb());

		if(rawPct >= 0.1F) {
			sendFluidEntry(player, EnumChatFormatting.DARK_GREEN, "mnga.europa.fluid.eeloo_raw", rawPct, room.getRawEelooAirMb());
		}
		if(steamPct >= 0.1F) {
			sendFluidEntry(player, EnumChatFormatting.WHITE, Fluids.STEAM.getConditionalName(), steamPct, room.getSteamMb());
		}
		if(smokePct >= 0.1F) {
			sendFluidEntry(player, EnumChatFormatting.DARK_GRAY, Fluids.SMOKE.getConditionalName(), smokePct, room.getSmokeMb());
		}

		List<Map.Entry<String, Float>> others = room.getTopOtherGases(32);
		for(Map.Entry<String, Float> e : others) {
			float mb = e.getValue().floatValue();
			float pct = (mb / total) * 100.0F;
			if(pct < 0.05F) continue;
			FluidType ft = Fluids.fromName(e.getKey());
			String nameKey = (ft != null && ft != Fluids.NONE) ? ft.getConditionalName() : e.getKey();
			EnumChatFormatting col = EnumChatFormatting.GOLD;
			if(ft != null && EuropaRoomAtmosphere.isToxicGas(ft)) col = EnumChatFormatting.LIGHT_PURPLE;
			else if(ft != null && EuropaRoomAtmosphere.isCorrosiveGas(ft)) col = EnumChatFormatting.GREEN;
			sendFluidEntry(player, col, nameKey, pct, mb);
		}

		float[] hz = room.computeHazardGasRatios();
		if(hz[1] >= 0.02F) {
			sendLine(player, EnumChatFormatting.GREEN, "mnga.europa.gas.corrosive_warn");
		}
		if(hz[0] >= 0.02F) {
			sendLine(player, EnumChatFormatting.LIGHT_PURPLE, "mnga.europa.gas.toxic_warn");
		} else if(hz[1] < 0.02F && room.getO2Ratio() < 0.15F) {
			sendLine(player, EnumChatFormatting.YELLOW, "mnga.europa.hypoxia.mild");
		}
	}

	private static void sendFluidEntry(EntityPlayer player, EnumChatFormatting color, String fluidLangKey, float pct, float mb) {
		ChatComponentText line = new ChatComponentText("  - ");
		line.getChatStyle().setColor(EnumChatFormatting.DARK_GRAY);
		ChatComponentTranslation nameComp = new ChatComponentTranslation(fluidLangKey);
		nameComp.getChatStyle().setColor(color);
		ChatComponentText valComp = new ChatComponentText(String.format(Locale.US, ": %.1f%% (%.0f mB)",
				Float.valueOf(pct), Float.valueOf(mb)));
		valComp.getChatStyle().setColor(EnumChatFormatting.RESET);
		line.appendSibling(nameComp);
		line.appendSibling(valComp);
		player.addChatComponentMessage(line);
	}

	private static void sendLine(EntityPlayer player, EnumChatFormatting color, String key, Object... args) {
		ChatComponentTranslation msg = new ChatComponentTranslation(key, args);
		msg.getChatStyle().setColor(color);
		player.addChatComponentMessage(msg);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("item.atmosphere_detector.desc1"));
	}
}
