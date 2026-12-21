package com.makentmgreatagain.items;

import java.util.List;

import com.hbm.util.BobMathUtil;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.init.ModItems;

import api.hbm.energymk2.IBatteryItem;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;

/**
 * 附属过渡级储能单元（严格对齐 HBM 原版 ItemBatteryPack 公式、渲染模型与电池座交互）：
 * <ul>
 *   <li>{@link EnumAddonBatteryPack#BATTERY_LFP}：磷酸铁锂电池（介于锂离子电池 10k 与钠铁电池 50k 之间）</li>
 *   <li>{@link EnumAddonBatteryPack#CAPACITOR_ZIRCALOY_TI}：锆钛电容器（介于铌电容 100k 与钽电容 500k 之间）</li>
 * </ul>
 */
public class ItemAddonBatteryPack extends Item implements IBatteryItem {

	public ItemAddonBatteryPack() {
		this.setHasSubtypes(true);
		this.setMaxStackSize(1);
		this.setCreativeTab(ModCreativeTabs.TAB_MACHINES);
		this.setUnlocalizedName("addon_battery_pack");
	}

	public enum EnumAddonBatteryPack {
		/** 磷酸铁锂电池：25 kHE/t 放电、250 kHE/t 充电、450 MHE 容量（15 分钟放电，与原版电池同比例） */
		BATTERY_LFP("battery_lfp", 25_000L, false),
		/** 锆钛电容器：250 kHE/t 充放电、150 MHE 容量（30 秒充放电，与原版电容同比例） */
		CAPACITOR_ZIRCALOY_TI("capacitor_zircaloy_ti", 250_000L, true);

		private static final EnumAddonBatteryPack[] VALUES = values();

		public final String tex;
		public final ResourceLocation texture;
		public final long capacity;
		public final long chargeRate;
		public final long dischargeRate;
		private final boolean capacitor;

		EnumAddonBatteryPack(String tex, long dischargeRate, boolean capacitor) {
			this(tex,
					capacitor ? (dischargeRate * 20L * 30L) : (dischargeRate * 20L * 60L * 15L),
					capacitor ? dischargeRate : dischargeRate * 10L,
					dischargeRate,
					capacitor);
		}

		EnumAddonBatteryPack(String tex, long capacity, long chargeRate, long dischargeRate, boolean capacitor) {
			this.tex = tex;
			this.texture = new ResourceLocation("makentmgreatagain", "textures/models/machines/" + tex + ".png");
			this.capacity = capacity;
			this.chargeRate = chargeRate;
			this.dischargeRate = dischargeRate;
			this.capacitor = capacitor;
		}

		public boolean isCapacitor() {
			return this.capacitor;
		}

		public ItemStack stack() {
			return new ItemStack(ModItems.addon_battery_pack, 1, this.ordinal());
		}

		public static EnumAddonBatteryPack fromMeta(int meta) {
			if(meta < 0 || meta >= VALUES.length) return VALUES[0];
			return VALUES[meta];
		}
	}

	@Override
	public String getUnlocalizedName(ItemStack stack) {
		EnumAddonBatteryPack pack = EnumAddonBatteryPack.fromMeta(stack != null ? stack.getItemDamage() : 0);
		return "item." + pack.tex;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister reg) {
		// 物品栏、手持与掉落物统一由 ItemRenderAddonBatteryPack 渲染 3D 模型，不加载 2D 图标
	}

	@Override
	public void chargeBattery(ItemStack stack, long i) {
		if(stack.hasTagCompound()) {
			stack.stackTagCompound.setLong("charge", stack.stackTagCompound.getLong("charge") + i);
		} else {
			stack.stackTagCompound = new NBTTagCompound();
			stack.stackTagCompound.setLong("charge", i);
		}
	}

	@Override
	public void setCharge(ItemStack stack, long i) {
		if(stack.hasTagCompound()) {
			stack.stackTagCompound.setLong("charge", i);
		} else {
			stack.stackTagCompound = new NBTTagCompound();
			stack.stackTagCompound.setLong("charge", i);
		}
	}

	@Override
	public void dischargeBattery(ItemStack stack, long i) {
		if(stack.hasTagCompound()) {
			stack.stackTagCompound.setLong("charge", stack.stackTagCompound.getLong("charge") - i);
		} else {
			stack.stackTagCompound = new NBTTagCompound();
			stack.stackTagCompound.setLong("charge", 0);
		}
	}

	@Override
	public long getCharge(ItemStack stack) {
		if(stack.hasTagCompound()) {
			return stack.stackTagCompound.getLong("charge");
		} else {
			stack.stackTagCompound = new NBTTagCompound();
			stack.stackTagCompound.setLong("charge", 0);
			return stack.stackTagCompound.getLong("charge");
		}
	}

	@Override
	public long getMaxCharge(ItemStack stack) {
		return EnumAddonBatteryPack.fromMeta(stack.getItemDamage()).capacity;
	}

	@Override
	public long getChargeRate(ItemStack stack) {
		return EnumAddonBatteryPack.fromMeta(stack.getItemDamage()).chargeRate;
	}

	@Override
	public long getDischargeRate(ItemStack stack) {
		return EnumAddonBatteryPack.fromMeta(stack.getItemDamage()).dischargeRate;
	}

	@Override
	public boolean showDurabilityBar(ItemStack stack) {
		return getDurabilityForDisplay(stack) != 0;
	}

	@Override
	public double getDurabilityForDisplay(ItemStack stack) {
		return 1D - (double) getCharge(stack) / (double) getMaxCharge(stack);
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack itemstack, EntityPlayer player, List list, boolean bool) {
		long maxCharge = this.getMaxCharge(itemstack);
		long chargeRate = this.getChargeRate(itemstack);
		long dischargeRate = this.getDischargeRate(itemstack);
		long charge = maxCharge;

		if(itemstack.hasTagCompound()) charge = getCharge(itemstack);

		list.add(EnumChatFormatting.GREEN + "Energy stored: " + BobMathUtil.getShortNumber(charge) + "/" + BobMathUtil.getShortNumber(maxCharge) + "HE (" + (charge * 1000 / maxCharge / 10D) + "%)");
		list.add(EnumChatFormatting.YELLOW + "Charge rate: " + BobMathUtil.getShortNumber(chargeRate) + "HE/t");
		list.add(EnumChatFormatting.YELLOW + "Discharge rate: " + BobMathUtil.getShortNumber(dischargeRate) + "HE/t");
		list.add(EnumChatFormatting.GOLD + "Time for full charge: " + (maxCharge / chargeRate / 20 / 60D) + "min");
		list.add(EnumChatFormatting.GOLD + "Charge lasts for: " + (maxCharge / dischargeRate / 20 / 60D) + "min");
	}

	public static ItemStack makeEmptyBattery(ItemStack stack) {
		stack.stackTagCompound = new NBTTagCompound();
		stack.stackTagCompound.setLong("charge", 0);
		return stack;
	}

	public static ItemStack makeFullBattery(ItemStack stack) {
		stack.stackTagCompound = new NBTTagCompound();
		stack.stackTagCompound.setLong("charge", ((IBatteryItem) stack.getItem()).getMaxCharge(stack));
		return stack;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		for(EnumAddonBatteryPack pack : EnumAddonBatteryPack.values()) {
			list.add(makeEmptyBattery(new ItemStack(item, 1, pack.ordinal())));
			list.add(makeFullBattery(new ItemStack(item, 1, pack.ordinal())));
		}
	}
}
