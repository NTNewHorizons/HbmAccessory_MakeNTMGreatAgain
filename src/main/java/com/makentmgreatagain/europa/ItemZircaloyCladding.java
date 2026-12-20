package com.makentmgreatagain.europa;

import java.util.List;
import java.util.Locale;

import com.google.common.collect.Multimap;
import com.hbm.handler.ArmorModHandler;
import com.hbm.items.armor.ItemModCladding;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/**
 * 锆钛合金覆层（继承 {@link ItemModCladding}，保持 HBM 原生抗辐射兼容）：
 * <ul>
 *   <li>抗辐射：{@code +0.35}（衔接 Desh {@code 0.2} 与 Gh336 {@code 0.5}）；</li>
 *   <li>抗爆：{@code -15%}（每件独立乘算，4 件约 {@code -48%}）；</li>
 *   <li>抗酸伤：{@code -10%}（每件独立乘算，4 件约 {@code -34%}，酸海浸泡上限由 {@link ItemAcidProofMod} 管辖为 300 分钟）；</li>
 *   <li>抗击退：{@code +0.15}（低于原版铁覆层 {@code 0.5}，4 件 {@code +0.6}）。</li>
 * </ul>
 */
public class ItemZircaloyCladding extends ItemModCladding {

	public static final double RAD_RESIST = 0.35D;
	public static final float BLAST_MULT = 0.85F;
	public static final float ACID_MULT = 0.90F;
	public static final double KNOCKBACK_RESIST = 0.15D;

	public ItemZircaloyCladding() {
		super(RAD_RESIST);
		setUnlocalizedName("cladding_zircaloy_ti");
		setTextureName("makentmgreatagain:cladding_zircaloy_ti");
		setCreativeTab(ModCreativeTabs.TAB_GEAR);
	}

	private static boolean isAcidDamage(DamageSource src) {
		if(src == null) return false;
		String t = src.getDamageType();
		if(t == null) return false;
		return t.toLowerCase(Locale.ENGLISH).contains("acid");
	}

	private static boolean isBlastDamage(DamageSource src) {
		if(src == null) return false;
		if(src.isExplosion()) return true;
		String t = src.getDamageType();
		if(t == null) return false;
		String low = t.toLowerCase(Locale.ENGLISH);
		return low.contains("blast") || low.contains("nuke") || low.contains("nuclear");
	}

	@Override
	public void modDamage(LivingHurtEvent event, ItemStack armor) {
		if(event == null || event.source == null || event.ammount <= 0.0F) return;
		if(isBlastDamage(event.source)) {
			event.ammount *= BLAST_MULT;
		}
		if(isAcidDamage(event.source)) {
			event.ammount *= ACID_MULT;
		}
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public Multimap getModifiers(ItemStack armor) {
		Multimap multimap = super.getAttributeModifiers(armor);
		if(armor != null && armor.getItem() instanceof ItemArmor) {
			int type = ((ItemArmor) armor.getItem()).armorType;
			if(type >= 0 && type < ArmorModHandler.UUIDs.length) {
				multimap.put(SharedMonsterAttributes.knockbackResistance.getAttributeUnlocalizedName(),
						new AttributeModifier(ArmorModHandler.UUIDs[type], "MNGA Zircaloy-Ti Cladding Knockback", KNOCKBACK_RESIST, 0));
			}
		}
		return multimap;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack itemstack, EntityPlayer player, List list, boolean bool) {
		list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal("item.cladding_zircaloy_ti.rad"));
		list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("item.cladding_zircaloy_ti.blast"));
		list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocal("item.cladding_zircaloy_ti.acid"));
		list.add(EnumChatFormatting.WHITE + StatCollector.translateToLocal("item.cladding_zircaloy_ti.kb"));
		list.add("");
		// 跳过 ItemModCladding.addInformation 以免重复显示英文 "+0.35 rad-resistance"，沿用 HBM 本地化槽位提示
		list.add(EnumChatFormatting.DARK_PURPLE + I18nUtil.resolveKey("armorMod.applicableTo"));
		list.add("  " + I18nUtil.resolveKey("armorMod.all"));
		list.add(EnumChatFormatting.DARK_PURPLE + "Slot:");
		list.add("  " + I18nUtil.resolveKey("armorMod.type.cladding"));
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addDesc(List list, ItemStack stack, ItemStack armor) {
		list.add(EnumChatFormatting.AQUA + "  " + stack.getDisplayName()
				+ " " + StatCollector.translateToLocal("item.cladding_zircaloy_ti.summary"));
	}
}
