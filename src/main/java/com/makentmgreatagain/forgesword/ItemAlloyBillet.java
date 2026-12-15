package com.makentmgreatagain.forgesword;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.AlloyProfile;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.DamageAffinity;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.MaterialSpec;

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
 * 无限叠料合金坯料（工作台无序叠料，NBT 记录成分表与总份数）。
 */
public class ItemAlloyBillet extends Item {

	public static final String NBT_ALLOY = "ForgeAlloy";

	public ItemAlloyBillet() {
		this.setUnlocalizedName("forge_alloy_billet");
		this.setTextureName("makentmgreatagain:sword/alloy_billet");
		this.setMaxStackSize(1);
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
	}

	public static NBTTagCompound getAlloyTag(ItemStack stack) {
		if(stack == null || !stack.hasTagCompound() || !stack.getTagCompound().hasKey(NBT_ALLOY)) {
			return null;
		}
		return stack.getTagCompound().getCompoundTag(NBT_ALLOY);
	}

	public static boolean hasAlloy(ItemStack stack) {
		NBTTagCompound tag = getAlloyTag(stack);
		return tag != null && tag.getInteger("Total") > 0;
	}

	public static ItemStack createBillet(Map<String, Integer> composition) {
		return createBillet(composition, 0F, 0F, 0F, 0F, 0F);
	}

	public static ItemStack createBillet(Map<String, Integer> composition,
			float totalRadSum, float totalDigammaSum, float totalHotSum,
			float totalBlindingSum, float totalDestructiveSum) {
		ItemStack stack = new ItemStack(ForgeSwordItems.alloy_billet, 1);
		NBTTagCompound root = new NBTTagCompound();
		root.setTag(NBT_ALLOY, ForgeMaterialRegistry.buildAlloyTag(
				composition, totalRadSum, totalDigammaSum, totalHotSum, totalBlindingSum, totalDestructiveSum));
		stack.setTagCompound(root);
		return stack;
	}

	public static ItemStack createSampleBillet(String matId, int count) {
		Map<String, Integer> map = new LinkedHashMap<String, Integer>();
		map.put(matId, Integer.valueOf(Math.max(1, count)));
		return createBillet(map);
	}

	public static int getColor(ItemStack stack) {
		NBTTagCompound tag = getAlloyTag(stack);
		if(tag != null && tag.hasKey("RGB")) {
			return tag.getInteger("RGB");
		}
		return 0xC6CCD4;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int getColorFromItemStack(ItemStack stack, int pass) {
		return getColor(stack);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		list.add(createSampleBillet("steel", 4));
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		if(!hasAlloy(stack)) {
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("mnga.forgesword.billet.empty"));
			return;
		}
		AlloyProfile p = ForgeMaterialRegistry.computeProfile(getAlloyTag(stack));
		list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocalFormatted(
				"mnga.forgesword.billet.summary",
				Integer.valueOf(p.totalCount),
				Integer.valueOf(Math.round(p.maxTempC)),
				Integer.valueOf(p.reqAnvilTier)));

		if(p.dominantAffinity != DamageAffinity.PHYSICAL) {
			list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.billet.affinity",
					StatCollector.translateToLocal(p.dominantAffinity.getLangKey())));
		}
		String onHitText = ItemCustomForgeSword.buildOnHitHazardText(p.hazRad, p.hazDigamma, p.hazHot, p.hazBlinding);
		if(!onHitText.isEmpty()) {
			list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.tooltip.onhit_hazards", onHitText));
		}
		if(p.hazDestructive > 0.05F) {
			list.add(EnumChatFormatting.LIGHT_PURPLE + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.tooltip.destructive_conv",
					String.format(Locale.ROOT, "%.0f%%", Float.valueOf(p.convertedPierceBonus * 100.0F)),
					String.format(Locale.ROOT, "%.0f%%", Float.valueOf(p.convertedTrueDmgRatio * 100.0F)),
					String.format(Locale.ROOT, "%.0f%%", Float.valueOf((p.convertedBurstMult - 1.0F) * 100.0F))));
		}

		List<Map.Entry<String, Integer>> sorted = p.getSortedComponents();
		int maxShow = Math.min(4, sorted.size());
		for(int i = 0; i < maxShow; i++) {
			Map.Entry<String, Integer> e = sorted.get(i);
			MaterialSpec sp = ForgeMaterialRegistry.getById(e.getKey());
			float pct = (e.getValue().intValue() * 100.0F) / Math.max(1, p.totalCount);
			list.add(EnumChatFormatting.GRAY + "  " + sp.getLocalizedName() + ": "
					+ String.format(Locale.ROOT, "%.0f%%", Float.valueOf(pct))
					+ " (" + e.getValue().intValue() + ")");
		}
		if(sorted.size() > maxShow) {
			list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.billet.more", Integer.valueOf(sorted.size() - maxShow)));
		}
		list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.forgesword.billet.hint"));
	}
}
