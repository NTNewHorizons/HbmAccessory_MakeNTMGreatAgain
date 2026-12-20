package com.makentmgreatagain.europa;

import java.util.List;

import com.hbm.handler.ArmorModHandler;
import com.hbm.items.armor.ItemArmorMod;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModItems;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 「耐酸防腐覆层插件」(Acid-Proof Marine Cladding Mod) 及通用覆甲耐酸时长管理：
 * <ul>
 *   <li>玩家必须<strong>穿戴全套 4 件护甲</strong>且胸甲装有受支持的耐酸覆层，方可潜入酸腐核海水而不被强酸腐蚀；</li>
 *   <li>耐酸耐久分档（两端通用）：
 *     <ul>
 *       <li>耐酸防腐覆层（本附属）：<b>15 分钟（900 秒）</b></li>
 *       <li>橡胶覆层 ({@code cladding_rubber})：<b>25 分钟（1500 秒）</b></li>
 *       <li>Desh 覆层 ({@code cladding_desh})：<b>120 分钟（7200 秒）</b></li>
 *       <li>锆钛合金覆层 ({@code cladding_zircaloy_ti})：<b>300 分钟（18000 秒）</b></li>
 *       <li>Gh336 覆层 ({@code cladding_ghiorsium})：<b>600 分钟（36000 秒）</b></li>
 *       <li>航天版 CMB 覆层：<b>无限耐久</b></li>
 *     </ul>
 *   </li>
 * </ul>
 */
public class ItemAcidProofMod extends ItemArmorMod {

	/** 耐酸防腐覆层（本附属）累计浸泡时长：15 分钟（900 秒）。 */
	public static final int MAX_IMMERSION_SECONDS = 900;
	/** 橡胶覆层累计浸泡时长：25 分钟（1500 秒）。 */
	public static final int DURATION_RUBBER_SECONDS = 25 * 60;
	/** Desh 覆层累计浸泡时长：120 分钟（7200 秒）。 */
	public static final int DURATION_DESH_SECONDS = 120 * 60;
	/** 锆钛合金覆层累计浸泡时长：300 分钟（18000 秒，衔接 Desh 与 Gh336）。 */
	public static final int DURATION_ZIRCALOY_TI_SECONDS = 300 * 60;
	/** Gh336 覆层累计浸泡时长：600 分钟（36000 秒）。 */
	public static final int DURATION_GH336_SECONDS = 600 * 60;
	/** 无限耐酸耐久标记（航天版 CMB 覆层）。 */
	public static final int DURATION_INFINITE = -1;

	private static final String TAG_REMAINING_SEC = "acid_time";

	public ItemAcidProofMod() {
		super(ArmorModHandler.cladding, false, true, false, false);
		setUnlocalizedName("acid_proof_coating");
		setTextureName(MakeNTMGreatAgain.MODID + ":acid_proof_coating");
		setCreativeTab(ModCreativeTabs.TAB_GEAR);
		setMaxStackSize(1);
	}

	public static ItemStack createFull() {
		if(ModItems.acid_proof_coating == null) return null;
		ItemStack stack = new ItemStack(ModItems.acid_proof_coating, 1, 0);
		setRemainingSeconds(stack, MAX_IMMERSION_SECONDS);
		return stack;
	}

	/** 判断给定护甲插件是否为航天版 CMB 覆层（仅在航天版存在，通过物品名与类型动态识别，零硬依赖）。 */
	public static boolean isInfiniteSpaceCmbCladding(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		Item item = stack.getItem();
		if(item instanceof ItemAcidProofMod) return false;
		if(!(item instanceof ItemArmorMod)) return false;

		String unloc = item.getUnlocalizedName();
		if(unloc != null) {
			String lower = unloc.toLowerCase(java.util.Locale.ENGLISH);
			if(lower.contains("cmb") && (lower.contains("cladding") || lower.contains("insert"))) {
				return true;
			}
		}
		try {
			GameRegistry.UniqueIdentifier uid = GameRegistry.findUniqueIdentifierFor(item);
			if(uid != null && "hbm".equals(uid.modId) && uid.name != null) {
				String lower = uid.name.toLowerCase(java.util.Locale.ENGLISH);
				if(lower.contains("cmb") && (lower.contains("cladding") || lower.contains("insert"))) {
					return true;
				}
			}
		} catch(Throwable ignored) {}
		return false;
	}

	/** 返回给定覆层的耐酸浸泡时长上限（秒）；返回 {@link #DURATION_INFINITE} 表示无限耐久，返回 {@code 0} 表示不具备耐酸防护。 */
	public static int getMaxImmersionSeconds(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return 0;
		Item item = stack.getItem();
		if(item instanceof ItemAcidProofMod) {
			return MAX_IMMERSION_SECONDS;
		}
		if(isInfiniteSpaceCmbCladding(stack)) {
			return DURATION_INFINITE;
		}
		if(item == com.hbm.items.ModItems.cladding_rubber) {
			return DURATION_RUBBER_SECONDS;
		}
		if(item == com.hbm.items.ModItems.cladding_desh) {
			return DURATION_DESH_SECONDS;
		}
		if(ModItems.cladding_zircaloy_ti != null && item == ModItems.cladding_zircaloy_ti) {
			return DURATION_ZIRCALOY_TI_SECONDS;
		}
		if(item == com.hbm.items.ModItems.cladding_ghiorsium) {
			return DURATION_GH336_SECONDS;
		}
		return 0;
	}

	public static boolean isSupportedAcidCladding(ItemStack stack) {
		return getMaxImmersionSeconds(stack) != 0;
	}

	public static boolean isInfiniteCladding(ItemStack stack) {
		return getMaxImmersionSeconds(stack) == DURATION_INFINITE;
	}

	public static int getRemainingSeconds(ItemStack stack) {
		int max = getMaxImmersionSeconds(stack);
		if(max == 0) return 0;
		if(max == DURATION_INFINITE) return Integer.MAX_VALUE;
		if(stack.stackTagCompound == null || !stack.stackTagCompound.hasKey(TAG_REMAINING_SEC)) {
			return max;
		}
		return Math.max(0, Math.min(max, stack.stackTagCompound.getInteger(TAG_REMAINING_SEC)));
	}

	public static void setRemainingSeconds(ItemStack stack, int seconds) {
		int max = getMaxImmersionSeconds(stack);
		if(max <= 0) return;
		if(stack.stackTagCompound == null) {
			stack.stackTagCompound = new NBTTagCompound();
		}
		stack.stackTagCompound.setInteger(TAG_REMAINING_SEC, Math.max(0, Math.min(max, seconds)));
	}

	/** 校验玩家是否穿戴了完整 4 件护甲（头盔 + 胸甲 + 护腿 + 靴子）。 */
	public static boolean hasFullArmorSet(EntityPlayer player) {
		if(player == null || player.inventory == null || player.inventory.armorInventory == null) return false;
		for(int i = 0; i < 4; i++) {
			if(player.inventory.armorInventory[i] == null) return false;
		}
		return true;
	}

	/** 获取胸甲中已安装的受支持耐酸覆层（优先识别航天版无限 CMB 覆层，未安装返回 null）。 */
	public static ItemStack getInstalledMod(EntityPlayer player) {
		if(player == null || player.inventory == null) return null;
		ItemStack chest = player.inventory.armorInventory[2];
		if(chest == null) return null;
		try {
			ItemStack cladding = ArmorModHandler.pryMod(chest, ArmorModHandler.cladding);
			if(isInfiniteCladding(cladding)) {
				return cladding;
			}
			ItemStack kevlar = ArmorModHandler.pryMod(chest, ArmorModHandler.kevlar);
			if(isInfiniteCladding(kevlar)) {
				return kevlar;
			}
			if(isSupportedAcidCladding(cladding)) {
				return cladding;
			}
		} catch(Throwable ignored) {}
		return null;
	}

	/**
	 * 玩家身处酸腐核海水中时每秒（20 tick）调用一次：
	 * <ul>
	 *   <li>穿戴全套 4 件护甲且胸甲装有受支持的耐酸覆层 → 无限覆层直接放行，其余扣除 1 秒浸泡余量，返回 {@code true}；</li>
	 *   <li>未穿全套护甲或缺少有效覆层 → 返回 {@code false}（护甲开始被强酸腐蚀）。</li>
	 * </ul>
	 */
	public static boolean consumeImmersionSecond(EntityPlayer player) {
		if(!hasFullArmorSet(player)) return false;
		ItemStack chest = player.inventory.armorInventory[2];
		ItemStack mod = getInstalledMod(player);
		if(chest == null || mod == null) return false;

		if(isInfiniteCladding(mod)) {
			return true;
		}

		int rem = getRemainingSeconds(mod);
		if(rem <= 0) {
			ArmorModHandler.removeMod(chest, ArmorModHandler.cladding);
			return false;
		}

		int next = rem - 1;
		if(next <= 0) {
			ArmorModHandler.removeMod(chest, ArmorModHandler.cladding);
			if(player.worldObj != null && !player.worldObj.isRemote) {
				player.worldObj.playSoundAtEntity(player, "random.break", 0.85F, 0.9F);
				player.worldObj.playSoundAtEntity(player, "random.fizz", 0.8F, 0.8F);
				ChatComponentTranslation msg = new ChatComponentTranslation("mnga.europa.acid_coating.depleted");
				msg.getChatStyle().setColor(EnumChatFormatting.RED);
				player.addChatComponentMessage(msg);
			}
		} else {
			setRemainingSeconds(mod, next);
			ArmorModHandler.applyMod(chest, mod);
			// 剩余 5 分钟与 1 分钟时给一次轻提醒
			if((next == 300 || next == 60) && player.worldObj != null && !player.worldObj.isRemote) {
				ChatComponentTranslation msg = new ChatComponentTranslation(
						"mnga.europa.acid_coating.low", Integer.valueOf(next / 60));
				msg.getChatStyle().setColor(EnumChatFormatting.YELLOW);
				player.addChatComponentMessage(msg);
			}
		}
		return true;
	}

	/** 额外削减胸甲耐酸覆层的浸泡余量（例如被裂渊硝鳗硅晶尖牙咬破护甲覆层时调用；航天版无限 CMB 覆层免疫消耗）。 */
	public static boolean drainExtraSeconds(EntityPlayer player, int seconds) {
		if(seconds <= 0 || !hasFullArmorSet(player)) return false;
		ItemStack chest = player.inventory.armorInventory[2];
		ItemStack mod = getInstalledMod(player);
		if(chest == null || mod == null) return false;

		if(isInfiniteCladding(mod)) {
			return true;
		}

		int rem = getRemainingSeconds(mod);
		if(rem <= 0) {
			ArmorModHandler.removeMod(chest, ArmorModHandler.cladding);
			return false;
		}
		int next = rem - seconds;
		if(next <= 0) {
			ArmorModHandler.removeMod(chest, ArmorModHandler.cladding);
			if(player.worldObj != null && !player.worldObj.isRemote) {
				player.worldObj.playSoundAtEntity(player, "random.break", 0.85F, 0.9F);
				ChatComponentTranslation msg = new ChatComponentTranslation("mnga.europa.acid_coating.depleted");
				msg.getChatStyle().setColor(EnumChatFormatting.RED);
				player.addChatComponentMessage(msg);
			}
		} else {
			setRemainingSeconds(mod, next);
			ArmorModHandler.applyMod(chest, mod);
		}
		return true;
	}

	public static EnumChatFormatting getDurationColor(int rem, int max) {
		if(max == DURATION_INFINITE) return EnumChatFormatting.AQUA;
		if(rem > 300) return EnumChatFormatting.AQUA;
		if(rem > 120) return EnumChatFormatting.YELLOW;
		return EnumChatFormatting.RED;
	}

	public static String formatDuration(int seconds) {
		int s = Math.max(0, seconds);
		int mins = s / 60;
		int secs = s % 60;
		return String.format("%02dm %02ds", Integer.valueOf(mins), Integer.valueOf(secs));
	}

	@Override
	public boolean showDurabilityBar(ItemStack stack) {
		return getRemainingSeconds(stack) < MAX_IMMERSION_SECONDS;
	}

	@Override
	public double getDurabilityForDisplay(ItemStack stack) {
		return 1.0D - ((double) getRemainingSeconds(stack) / (double) MAX_IMMERSION_SECONDS);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		int rem = getRemainingSeconds(stack);
		EnumChatFormatting col = getDurationColor(rem, MAX_IMMERSION_SECONDS);
		list.add(col + StatCollector.translateToLocalFormatted(
				"item.acid_proof_coating.time", formatDuration(rem), formatDuration(MAX_IMMERSION_SECONDS)));
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("item.acid_proof_coating.desc1"));
		list.add("");
		super.addInformation(stack, player, list, ext);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addDesc(List list, ItemStack stack, ItemStack armor) {
		int rem = getRemainingSeconds(stack);
		EnumChatFormatting col = getDurationColor(rem, MAX_IMMERSION_SECONDS);
		list.add(col + "  " + stack.getDisplayName() + " (" + formatDuration(rem) + ")");
	}
}
