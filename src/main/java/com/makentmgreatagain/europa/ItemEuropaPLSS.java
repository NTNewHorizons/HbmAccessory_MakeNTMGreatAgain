package com.makentmgreatagain.europa;

import java.util.List;

import com.hbm.handler.ArmorModHandler;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.armor.ItemArmorMod;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import api.hbm.fluidmk2.IFillableItem;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.LoaderState;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/**
 * 「PLSS 个人生命支持系统」(Personal Life Support System)：
 * <ul>
 *   <li>作为胸甲改造模块 ({@link ArmorModHandler#plate_only}) 安装在任意胸甲上（可在护甲改造台拆装）；</li>
 *   <li>内置 16,000 mB 氧气储罐 ({@link Fluids#OXYGEN})，支持所有 HBM 储罐/流体机直接充注；</li>
 *   <li>在欧罗巴有毒大气中可完全替代防毒面具（暴露在室外大气时每 0.5 秒消耗 1 mB 氧气，进入正压洁净室后暂停耗氧）；</li>
 *   <li>潜入酸腐核海海底时<strong>必须佩戴有氧 PLSS</strong>（每 0.5 秒消耗 2 mB 氧气维持满氧呼吸），否则持续扣氧气直至窒息。</li>
 * </ul>
 */
public class ItemEuropaPLSS extends ItemArmorMod implements IFillableItem {

	public static final int MAX_OXYGEN = 16_000;
	private static final String TAG_OXYGEN = "fuel";

	private static boolean spacePlssChecked = false;
	private static Item cachedSpacePlss = null;

	public ItemEuropaPLSS() {
		super(ArmorModHandler.plate_only, false, true, false, false);
		setUnlocalizedName("europa_plss");
		setTextureName(MakeNTMGreatAgain.MODID + ":europa_plss");
		setCreativeTab(ModCreativeTabs.TAB_GEAR);
		setMaxStackSize(1);
	}

	public static int getOxygen(ItemStack stack) {
		if(stack == null || stack.stackTagCompound == null) return 0;
		return Math.max(0, Math.min(MAX_OXYGEN, stack.stackTagCompound.getInteger(TAG_OXYGEN)));
	}

	public static void setOxygen(ItemStack stack, int mb) {
		if(stack == null) return;
		if(stack.stackTagCompound == null) stack.stackTagCompound = new NBTTagCompound();
		stack.stackTagCompound.setInteger(TAG_OXYGEN, Math.max(0, Math.min(MAX_OXYGEN, mb)));
	}

	public static ItemStack createWithOxygen(Item item, int mb) {
		ItemStack st = new ItemStack(item, 1, 0);
		setOxygen(st, mb);
		return st;
	}

	/**
	 * 运行时检测是否安装了航天版 (NTM: Space) 原生 PLSS ({@code hbm:item.oxy_plss})。
	 * 仅在进入 INITIALIZATION 阶段之后缓存空结果，避免 preInit 阶段模组加载先后导致的误判。
	 */
	public static Item getNativeSpacePlssItem() {
		if(cachedSpacePlss != null) return cachedSpacePlss;
		if(spacePlssChecked) return null;
		Item found = GameRegistry.findItem("hbm", "item.oxy_plss");
		if(found == null) {
			found = GameRegistry.findItem("hbm", "oxy_plss");
		}
		if(found != null) {
			cachedSpacePlss = found;
			spacePlssChecked = true;
			return found;
		}
		if(Loader.instance().hasReachedState(LoaderState.INITIALIZATION)) {
			spacePlssChecked = true;
		}
		return null;
	}

	/** 当前环境是否已存在航天版原生 PLSS。 */
	public static boolean hasNativeSpacePlss() {
		return getNativeSpacePlssItem() != null;
	}

	/** 判断给定护甲改造件是否为 PLSS（同时兼容本附属 {@link ItemEuropaPLSS} 与航天版 {@code ItemModOxy}）。 */
	public static boolean isPlssStack(ItemStack stack) {
		if(stack == null || stack.getItem() == null) return false;
		Item it = stack.getItem();
		if(it instanceof ItemEuropaPLSS) return true;
		Item spacePlss = getNativeSpacePlssItem();
		if(spacePlss != null && it == spacePlss) return true;
		return "com.hbm.items.armor.ItemModOxy".equals(it.getClass().getName());
	}

	/** 按当前环境创建首选 PLSS 物品栈：航天版下直接产出 {@code hbm:item.oxy_plss}，普通 HBM 下产出本附属 {@code europa_plss}。 */
	public static ItemStack createPreferredPlssStack(int mb) {
		Item spacePlss = getNativeSpacePlssItem();
		Item target = spacePlss != null ? spacePlss : com.makentmgreatagain.init.ModItems.europa_plss;
		if(target == null) return null;
		return createWithOxygen(target, mb);
	}

	/**
	 * 从玩家穿戴的胸甲或头盔读取已安装的 PLSS 模块（无则返回 null）。
	 * <ul>
	 *   <li>本附属 {@link ItemEuropaPLSS} 安装在胸甲槽 {@link ArmorModHandler#plate_only}；</li>
	 *   <li>航天版 {@code ItemModOxy} 安装在头盔槽 {@link ArmorModHandler#plate_only} (索引 1)。</li>
	 * </ul>
	 */
	public static ItemStack getInstalledPLSS(EntityPlayer player) {
		if(player == null) return null;
		int[] armorSlots = new int[] { 2, 3 }; // 2 = 胸甲, 3 = 头盔
		int[] modSlots = new int[] { ArmorModHandler.plate_only, ArmorModHandler.helmet_only };
		for(int aIdx : armorSlots) {
			ItemStack armor = player.inventory.armorInventory[aIdx];
			if(armor == null) continue;
			for(int mSlot : modSlots) {
				ItemStack mod = ArmorModHandler.pryMod(armor, mSlot);
				if(isPlssStack(mod)) {
					return mod;
				}
			}
		}
		return null;
	}

	/** 消耗胸甲/头盔已装 PLSS 中的指定氧气量 (mB) 并写回对应护甲 NBT；返回扣除前是否有氧可供呼吸。 */
	public static boolean consumeInstalledOxygen(EntityPlayer player, int amountMb, boolean deductNow) {
		if(player == null) return false;
		int[] armorSlots = new int[] { 2, 3 };
		int[] modSlots = new int[] { ArmorModHandler.plate_only, ArmorModHandler.helmet_only };
		for(int aIdx : armorSlots) {
			ItemStack armor = player.inventory.armorInventory[aIdx];
			if(armor == null) continue;
			for(int mSlot : modSlots) {
				ItemStack mod = ArmorModHandler.pryMod(armor, mSlot);
				if(!isPlssStack(mod)) continue;

				int cur = (mod.getItem() instanceof ItemEuropaPLSS)
						? getOxygen(mod)
						: (mod.stackTagCompound != null ? Math.max(0, mod.stackTagCompound.getInteger(TAG_OXYGEN)) : 0);
				if(cur <= 0) continue;

				if(deductNow && amountMb > 0) {
					int next = Math.max(0, cur - amountMb);
					if(mod.getItem() instanceof ItemEuropaPLSS) {
						setOxygen(mod, next);
					} else {
						if(mod.stackTagCompound == null) mod.stackTagCompound = new NBTTagCompound();
						mod.stackTagCompound.setInteger(TAG_OXYGEN, next);
					}
					ArmorModHandler.applyMod(armor, mod);
				}
				return true;
			}
		}
		return false;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		// 航天版环境下隐藏附属 PLSS，防止创造栏/NEI 中与原生 hbm:oxy_plss 重复；基础版仅显示 1 个与合成输出一致的无 NBT PLSS，确保 NEI 可查配方
		if(hasNativeSpacePlss()) return;
		list.add(new ItemStack(item, 1, 0));
	}

	@Override
	public boolean showDurabilityBar(ItemStack stack) {
		return getOxygen(stack) > 0 && getOxygen(stack) < MAX_OXYGEN;
	}

	@Override
	public double getDurabilityForDisplay(ItemStack stack) {
		return 1.0D - ((double) getOxygen(stack) / (double) MAX_OXYGEN);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		int oxy = getOxygen(stack);
		EnumChatFormatting col = oxy > MAX_OXYGEN / 4 ? EnumChatFormatting.AQUA
				: (oxy > 0 ? EnumChatFormatting.YELLOW : EnumChatFormatting.RED);
		list.add(col + Fluids.OXYGEN.getLocalizedName() + ": " + oxy + " / " + MAX_OXYGEN + " mB");
		list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("item.europa_plss.desc1"));
		list.add("");
		super.addInformation(stack, player, list, ext);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addDesc(List list, ItemStack stack, ItemStack armor) {
		int oxy = getOxygen(stack);
		list.add(EnumChatFormatting.AQUA + "  " + stack.getDisplayName()
				+ " (" + Fluids.OXYGEN.getLocalizedName() + ": " + oxy + "/" + MAX_OXYGEN + " mB)");
	}

	// ---- IFillableItem (支持 HBM 流体储罐/电解机直接充氧) ----

	@Override
	public boolean acceptsFluid(FluidType type, ItemStack stack) {
		return type == Fluids.OXYGEN;
	}

	@Override
	public int tryFill(FluidType type, int amount, ItemStack stack) {
		if(!acceptsFluid(type, stack) || amount <= 0) return amount;
		int cur = getOxygen(stack);
		int added = Math.min(amount, MAX_OXYGEN - cur);
		setOxygen(stack, cur + added);
		return amount - added;
	}

	@Override
	public boolean providesFluid(FluidType type, ItemStack stack) {
		return false;
	}

	@Override
	public int tryEmpty(FluidType type, int amount, ItemStack stack) {
		return 0;
	}

	@Override
	public FluidType getFirstFluidType(ItemStack stack) {
		return getOxygen(stack) > 0 ? Fluids.OXYGEN : null;
	}

	@Override
	public int getFill(ItemStack stack) {
		return getOxygen(stack);
	}
}
