package com.makentmgreatagain.items;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.lwjgl.input.Keyboard;

import com.hbm.config.BombConfig;
import com.hbm.config.WeaponConfig;
import com.hbm.entity.effect.EntityBlackHole;
import com.hbm.entity.effect.EntityCloudFleija;
import com.hbm.entity.effect.EntityCloudFleijaRainbow;
import com.hbm.entity.effect.EntityCloudSolinium;
import com.hbm.entity.effect.EntityEMPBlast;
import com.hbm.entity.effect.EntityNukeTorex;
import com.hbm.entity.effect.EntityQuasar;
import com.hbm.entity.effect.EntityRagingVortex;
import com.hbm.entity.effect.EntityVortex;
import com.hbm.entity.logic.EntityBalefire;
import com.hbm.entity.logic.EntityNukeExplosionMK3;
import com.hbm.entity.logic.EntityNukeExplosionMK5;
import com.hbm.entity.projectile.EntityBoxcar;
import com.hbm.entity.projectile.EntityMeteor;
import com.hbm.explosion.ExplosionChaos;
import com.hbm.explosion.ExplosionNukeGeneric;
import com.hbm.explosion.vanillant.ExplosionVNT;
import com.hbm.explosion.vanillant.standard.BlockAllocatorStandard;
import com.hbm.explosion.vanillant.standard.BlockProcessorStandard;
import com.hbm.explosion.vanillant.standard.EntityProcessorCross;
import com.hbm.explosion.vanillant.standard.EntityProcessorCrossSmooth;
import com.hbm.explosion.vanillant.standard.ExplosionEffectWeapon;
import com.hbm.explosion.vanillant.standard.PlayerProcessorStandard;
import com.hbm.particle.helper.ExplosionCreator;
import com.hbm.extprop.HbmLivingProps;
import com.hbm.handler.radiation.ChunkRadiationManager;
import com.hbm.lib.ModDamageSource;
import com.hbm.util.ContaminationUtil;
import com.hbm.util.ContaminationUtil.ContaminationType;
import com.hbm.util.ContaminationUtil.HazardType;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.brew.BrewCatalog;
import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.brew.BrewData.BrewEffect;
import com.makentmgreatagain.brew.BrewDrunkHandler;
import com.makentmgreatagain.brew.BrewLocalization;
import com.makentmgreatagain.entity.EntityItemHelicopter;
import com.makentmgreatagain.entity.EntityThrownBottle;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModNetwork;
import com.makentmgreatagain.packet.CigaretteDrxEffectPacket;
import com.makentmgreatagain.packet.NukeShakePacket;
import com.makentmgreatagain.tileentity.TileEntityDisplayBottle;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * 专属工业酒瓶（meta 0 = 空瓶；meta 1 + NBT {@link BrewData} = 成品特调酒瓶）。
 *
 * <ul>
 *   <li>三层动态贴图：玻璃瓶身 + 随配方染色的酒液 + 随评级/切伦科夫发光染色的封蜡酒标；</li>
 *   <li>完整酒标 Tooltip：品酒评分、评级、酒精度、年份/辐照方式、风味词条、药效与酿造师落款；</li>
 *   <li>右键饮用（饮尽返还空酒瓶），Shift+右键方块顶面可摆放为 3D 桌面展示摆件。</li>
 * </ul>
 */
public class ItemIndustrialBottle extends Item {

	public static final int META_EMPTY = 0;
	public static final int META_FILLED = 1;
	/** 仅在贴标配方扣料瞬间用于抑制工作台额外返还空瓶的临时标记 */
	public static final String NBT_SUPPRESS_CONTAINER = "mngaNoContainer";
	public static final DamageSource DMG_ARSENIC_BREW = new DamageSource("mnga.arsenic_brew")
			.setDamageBypassesArmor().setDamageIsAbsolute();

	@SideOnly(Side.CLIENT)
	private IIcon iconBase;
	@SideOnly(Side.CLIENT)
	private IIcon iconLiquid;
	@SideOnly(Side.CLIENT)
	private IIcon iconLabel;
	@SideOnly(Side.CLIENT)
	private IIcon iconBigSmokeBase;
	@SideOnly(Side.CLIENT)
	private IIcon iconBigSmokeLiquid;
	@SideOnly(Side.CLIENT)
	private IIcon iconBigSmokeLabel;
	@SideOnly(Side.CLIENT)
	private IIcon iconRapidDecayBase;
	@SideOnly(Side.CLIENT)
	private IIcon iconRapidDecayLiquid;
	@SideOnly(Side.CLIENT)
	private IIcon iconRapidDecayLabel;

	public ItemIndustrialBottle() {
		setHasSubtypes(true);
		setMaxDamage(0);
		setMaxStackSize(16);
		setCreativeTab(ModCreativeTabs.TAB_BREW);
		setUnlocalizedName("industrial_bottle");
	}

	public static ItemStack createEmpty(int count) {
		return new ItemStack(com.makentmgreatagain.init.ModItems.industrial_bottle, count, META_EMPTY);
	}

	public static ItemStack createFilled(BrewData data) {
		ItemStack stack = new ItemStack(com.makentmgreatagain.init.ModItems.industrial_bottle, 1, META_FILLED);
		if(data != null) data.writeToStack(stack);
		return stack;
	}

	public static boolean isFilled(ItemStack stack) {
		return stack != null && stack.getItem() instanceof ItemIndustrialBottle && stack.getItemDamage() == META_FILLED;
	}

	/** 判断是否为已撕去/遮挡标签的无标酒瓶（禁止放入酿造机）。 */
	public static boolean isBlind(ItemStack stack) {
		if(!isFilled(stack)) return false;
		BrewData d = BrewData.fromStack(stack);
		return d != null && d.blindLabel;
	}

	@Override
	public int getItemStackLimit(ItemStack stack) {
		if(stack == null) return 16;
		if(isFilled(stack) || (stack.hasTagCompound() && !stack.stackTagCompound.hasNoTags())) {
			return 1;
		}
		return 16;
	}

	/** 标记该满瓶在本次合成扣除时不返还空瓶（仅贴标等原地保留瓶身的配方使用）。 */
	public static void markSuppressContainer(ItemStack stack) {
		if(!isFilled(stack)) return;
		if(!stack.hasTagCompound()) {
			stack.setTagCompound(new NBTTagCompound());
		}
		stack.stackTagCompound.setBoolean(NBT_SUPPRESS_CONTAINER, true);
	}

	/** 清理可能残留的容器抑制临时标记。 */
	public static void clearSuppressContainer(ItemStack stack) {
		if(stack == null || !stack.hasTagCompound()) return;
		if(stack.stackTagCompound.hasKey(NBT_SUPPRESS_CONTAINER)) {
			stack.stackTagCompound.removeTag(NBT_SUPPRESS_CONTAINER);
		}
	}

	@Override
	public boolean hasContainerItem(ItemStack stack) {
		if(!isFilled(stack)) return false;
		return !(stack.hasTagCompound() && stack.stackTagCompound.getBoolean(NBT_SUPPRESS_CONTAINER));
	}

	@Override
	public ItemStack getContainerItem(ItemStack stack) {
		return hasContainerItem(stack) ? createEmpty(1) : null;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister reg) {
		iconBase = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_base");
		iconLiquid = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_liquid");
		iconLabel = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_label");
		iconBigSmokeBase = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_bigsmoke_base");
		iconBigSmokeLiquid = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_bigsmoke_liquid");
		iconBigSmokeLabel = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_bigsmoke_label");
		iconRapidDecayBase = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_rapid_decay_base");
		iconRapidDecayLiquid = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_rapid_decay_liquid");
		iconRapidDecayLabel = reg.registerIcon(MakeNTMGreatAgain.MODID + ":industrial_bottle_rapid_decay_label");
		this.itemIcon = iconBase;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean requiresMultipleRenderPasses() {
		return true;
	}

	@Override
	public int getRenderPasses(int metadata) {
		return metadata == META_FILLED ? 3 : 1;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIconFromDamageForRenderPass(int meta, int pass) {
		if(meta != META_FILLED) return iconBase;
		if(pass == 1) return iconLiquid;
		if(pass == 2) return iconLabel;
		return iconBase;
	}

	private static boolean isBigSmoke(BrewData data) {
		return data != null && !data.blindLabel && "9号套餐".equals(data.autoName);
	}

	private static boolean isRapidDecay(BrewData data) {
		return data != null && !data.blindLabel && "快速衰变".equals(data.autoName);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(ItemStack stack, int pass) {
		if(isFilled(stack)) {
			BrewData data = BrewData.fromStack(stack);
			if(data != null && data.blindLabel) {
				// 无标酒瓶在物品栏与手中外观与普通酒瓶完全一致，不透出酒液颜色与评级酒标
				return iconBase;
			}
			if(isBigSmoke(data)) {
				if(pass == 1) return iconBigSmokeLiquid;
				if(pass == 2) return iconBigSmokeLabel;
				return iconBigSmokeBase;
			}
			if(isRapidDecay(data)) {
				if(pass == 1) return iconRapidDecayLiquid;
				if(pass == 2) return iconRapidDecayLabel;
				return iconRapidDecayBase;
			}
		}
		return getIconFromDamageForRenderPass(stack != null ? stack.getItemDamage() : 0, pass);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int getColorFromItemStack(ItemStack stack, int pass) {
		if(!isFilled(stack) || pass == 0) return 0xFFFFFF;
		BrewData data = BrewData.fromStack(stack);
		if(data == null) return pass == 1 ? 0xD99A3B : 0xC8A24A;
		if(data.blindLabel) return 0xFFFFFF;
		if(pass == 1) return data.color;
		if(isBigSmoke(data) || isRapidDecay(data)) return 0xFFFFFF;
		return data.sealColor;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean hasEffect(ItemStack stack, int pass) {
		if(!isFilled(stack) || pass != 0) return false;
		BrewData data = BrewData.fromStack(stack);
		return data != null && !data.blindLabel && (data.score >= 88.0F || data.cherenkovGlow);
	}

	@Override
	public String getUnlocalizedName(ItemStack stack) {
		return isFilled(stack) ? "item.industrial_bottle_filled" : "item.industrial_bottle";
	}

	@Override
	public String getItemStackDisplayName(ItemStack stack) {
		if(isFilled(stack)) {
			BrewData data = BrewData.fromStack(stack);
			if(data != null) {
				if(data.blindLabel) {
					return StatCollector.translateToLocal("item.industrial_bottle.name");
				}
				// 强制使用酿造机自身酒标名，不接受铁砧自定义改名
				return data.getGradeColor() + data.getDisplayName();
			}
		}
		return StatCollector.translateToLocal("item.industrial_bottle.name");
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		BrewCatalog.populateCreativeTab(item, list);
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		boolean shift = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
		if(!isFilled(stack)) {
			appendEmptyBottleTooltip(list, shift);
			return;
		}
		BrewData d = BrewData.fromStack(stack);
		if(d == null) return;

		if(d.blindLabel) {
			appendBlindBottleTooltip(list, shift);
			return;
		}

		String gradeTitle = I18n.format(d.getGradeLangKey());
		list.add(d.getGradeColor() + "[" + d.getGradeCode() + " · " + gradeTitle + "] "
				+ EnumChatFormatting.WHITE + String.format(Locale.ROOT, "%.1f", d.score) + " / 100"
				+ EnumChatFormatting.DARK_GRAY + " | "
				+ EnumChatFormatting.GOLD + String.format(Locale.ROOT, "%.1f%% vol", d.abv));

		// 全部效果（药效 + 辐射/治疗/净化/饱食/灭火/护肝/特性/经验/可燃）统一计入默认 5 条上限，超出按住 Shift 展开
		appendEffectTooltipLines(list, d, shift);

		// 继承自原料的特殊掉落危险词条、临界核爆装药与衰变倒计时
		if(d.hasDropHazard()) {
			int maxLv = d.getMaxDropHazardLevel();
			String lvSuffix = maxLv > 1 ? (" Lv." + maxLv) : "";
			list.add(EnumChatFormatting.RED + "[" + I18nUtil.resolveKey("trait.drop") + lvSuffix + "]");
		}
		if(d.isNukeArmed()) {
			list.add(EnumChatFormatting.DARK_RED + I18n.format(getNukeArmedLangKey(d.nukeType), d.nukeCoreYield));
		}
		float blastPwr = d.hazExplosive + d.hazHydro;
		if(blastPwr >= 1.5F) {
			list.add(EnumChatFormatting.RED + I18n.format("mnga.brew.label.blast_power",
					String.format(Locale.ROOT, "%.1f", blastPwr)));
		}
		if(d.hasDropFlag(BrewData.DROP_FLAG_CHOC_MILK)) {
			int lv = d.getDropLevel(14);
			list.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.choc_milk") + (lv > 1 ? (" Lv." + lv) : ""));
		}
		if(d.hasDropFlag(BrewData.DROP_FLAG_GLITCH)) {
			int lv = d.getDropLevel(15);
			list.add(EnumChatFormatting.LIGHT_PURPLE + I18n.format("mnga.brew.label.glitch") + (lv > 1 ? (" Lv." + lv) : ""));
		}
		if(d.hasDropFlag(BrewData.DROP_FLAG_DRX_CIG)) {
			int lv = d.getDropLevel(16);
			list.add(EnumChatFormatting.DARK_RED + I18n.format("mnga.brew.label.drx_cig") + (lv > 1 ? (" Lv." + lv) : ""));
		}
		if(d.hasDropFlag(BrewData.DROP_FLAG_EUPHEMIUM)) {
			int lv = d.getDropLevel(17);
			list.add(EnumChatFormatting.LIGHT_PURPLE + I18n.format("mnga.brew.label.euphemium") + (lv > 1 ? (" Lv." + lv) : ""));
		}
		if(d.hasDropFlag(BrewData.DROP_FLAG_ARSENIC)) {
			list.add(EnumChatFormatting.DARK_RED + I18n.format("mnga.brew.label.arsenic"));
		}
		if(d.cellarSecretMask != 0) {
			for(int bit = 0; bit < BrewData.SECRET_COUNT; bit++) {
				if(!d.hasCellarSecret(bit)) continue;
				String sKey = BrewData.getCellarSecretLangKey(bit);
				if(sKey != null) {
					list.add(EnumChatFormatting.LIGHT_PURPLE + I18n.format(sKey + ".effect"));
				}
			}
		}
		if(d.cellarMutMask != 0) {
			for(int bit = 0; bit < BrewData.MUT_COUNT; bit++) {
				if(!d.hasCellarMut(1 << bit)) continue;
				String mKey = BrewData.getCellarMutLangKey(bit);
				if(mKey != null) {
					list.add(EnumChatFormatting.AQUA + I18n.format(mKey + ".effect"));
				}
			}
		}
		if(d.hasCellarFlag(BrewData.CELLAR_BIT_SPARKLING)) {
			list.add(EnumChatFormatting.AQUA + I18n.format("mnga.brew.label.cellar_sparkling"));
		}
		if(d.hasCellarFlag(BrewData.CELLAR_BIT_VINEGAR)) {
			list.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.cellar_vinegar"));
		}
		if(d.hasCellarFlag(BrewData.CELLAR_BIT_MILESTONE_30)) {
			list.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.cellar_master"));
		}
		if(d.decayMaxTicks > 0) {
			int timer = stack.hasTagCompound() ? stack.stackTagCompound.getInteger("decayTimer") : 0;
			int pct = Math.min(100, Math.max(0, timer * 100 / Math.max(1, d.decayMaxTicks)));
			list.add(EnumChatFormatting.RED + I18n.format("mnga.brew.label.decay", pct));
		}

		if(BrewCatalog.isCatalogSample(d)) {
			String guideKey = BrewCatalog.getGuideLangKey(d);
			if(guideKey != null) {
				list.add(EnumChatFormatting.YELLOW + I18n.format("mnga.brew.label.guide", I18n.format(guideKey)));
			}
		}

		if(shift) {
			String routeStr = I18n.format(BrewData.getRouteLangKey(d.routeId));
			String agingStr = I18n.format(BrewData.getAgingLangKey(d.agingMode));
			String yearSuffix = d.agingYears > 0 ? (" " + I18n.format("mnga.brew.years", d.agingYears)) : "";
			list.add(EnumChatFormatting.YELLOW + routeStr
					+ EnumChatFormatting.DARK_GRAY + " | "
					+ (d.cherenkovGlow ? EnumChatFormatting.AQUA : EnumChatFormatting.GRAY) + agingStr + yearSuffix);
			if(!d.flavorTags.isEmpty()) {
				StringBuilder sb = new StringBuilder();
				for(int i = 0; i < d.flavorTags.size(); i++) {
					if(i > 0) sb.append(" · ");
					sb.append(BrewLocalization.localizeTag(d.flavorTags.get(i)));
				}
				list.add(EnumChatFormatting.AQUA + I18n.format("mnga.brew.label.flavors", sb.toString()));
			}
			if(d.hasDropFlag(BrewData.DROP_FLAG_HELICOPTER)) {
				int heliLv = d.getDropLevel(11);
				list.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.drop_heli")
						+ (heliLv > 1 ? (" Lv." + heliLv) : ""));
			}
			if(d.nukeCoreYield > 0 && !d.nukeIgniter) {
				list.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.nuke_core_only", d.nukeCoreYield));
			} else if(d.nukeIgniter && d.nukeCoreYield <= 0) {
				list.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.nuke_igniter_only"));
			}
			if(d.blendDepth > 0) {
				String depthKey = d.blendDepth >= 3 ? "mnga.brew.label.depth_abyss"
						: (d.blendDepth == 2 ? "mnga.brew.label.depth_dark" : "mnga.brew.label.depth_blend");
				list.add((d.blendDepth >= 2 ? EnumChatFormatting.DARK_PURPLE : EnumChatFormatting.GOLD)
						+ I18n.format(depthKey, d.blendDepth));
			}
			if(!d.brewedItems.isEmpty()) {
				addWrappedHistory(list, d.brewedItems);
			}
			list.add(EnumChatFormatting.GRAY + I18n.format("mnga.brew.label.radar",
					d.sweet, d.sour, d.bitter, d.spicy));
			list.add(EnumChatFormatting.DARK_GRAY + I18n.format("mnga.brew.label.signature",
					BrewLocalization.localizeBrewer(d.brewerName), Long.valueOf(d.brewDay), String.format(Locale.ROOT, "%02d", d.batchNumber)));
			if(d.cellarDays > 0) {
				list.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.cellar_days", d.cellarDays));
			}
			list.add(EnumChatFormatting.DARK_AQUA + I18n.format("mnga.brew.bottle.throw_hint"));
		} else {
			list.add(EnumChatFormatting.DARK_GRAY + I18n.format("mnga.brew.shift_hint"));
		}
	}

	/** 空酒瓶基础提示行。 */
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void appendEmptyBottleTooltip(List list, boolean shift) {
		if(list == null) return;
		list.add(EnumChatFormatting.GRAY + I18n.format("mnga.brew.bottle.empty_hint"));
	}

	/** 无标酒瓶极简提示行：仅显示遮蔽提示，不泄露任何属性或危害词条。 */
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void appendBlindBottleTooltip(List list, boolean shift) {
		if(list == null) return;
		list.add(EnumChatFormatting.GRAY + I18n.format("mnga.brew.blind.hint"));
	}

	/**
	 * 汇总酒液的全部效果（药效、辐射增减、疗伤、净化、饱食、灭火、护肝、饮用特性、经验加成、烈性可燃）：
	 * 默认最多显示 5 项，超出部分折叠为「... 另有 N 项效果」，按住 Shift 完整展开。
	 */
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void appendEffectTooltipLines(List out, BrewData d, boolean shift) {
		if(out == null || d == null) return;
		List<String> allEffects = new ArrayList<String>();
		for(int i = 0; i < d.effects.size(); i++) {
			BrewEffect e = d.effects.get(i);
			if(e.potionId < 0 || e.potionId >= Potion.potionTypes.length) continue;
			Potion pot = Potion.potionTypes[e.potionId];
			if(pot == null) continue;
			String pName = I18n.format(pot.getName());
			if(e.amplifier > 0 && !BrewData.isSingleLevelPotion(e.potionId)) {
				pName += " " + roman(e.amplifier + 1);
			}
			boolean isBad = com.hbm.potion.HbmPotion.getIsBadEffect(pot);
			EnumChatFormatting clr = isBad ? EnumChatFormatting.RED : EnumChatFormatting.GREEN;
			boolean treatInstant = pot.isInstant() && !(e.potionId == Potion.field_76443_y.id && e.durationTicks > 20);
			if(treatInstant) {
				allEffects.add(clr + (isBad ? " - " : " + ") + pName);
			} else {
				int secs = e.durationTicks / 20;
				String timeStr = String.format(Locale.ROOT, "%d:%02d", secs / 60, secs % 60);
				allEffects.add(clr + (isBad ? " - " : " + ") + pName + " (" + timeStr + ")");
			}
		}
		if(d.cleanseRad > 0.05F) {
			allEffects.add(EnumChatFormatting.GREEN + I18n.format("mnga.brew.label.cleanse_rad",
					String.format(Locale.ROOT, "%.1f", d.cleanseRad)));
		}
		if(d.residualRad > 0.05F) {
			EnumChatFormatting rClr = d.residualRad >= 10.0F ? EnumChatFormatting.RED : EnumChatFormatting.YELLOW;
			allEffects.add(rClr + I18n.format("mnga.brew.label.residual_rad",
					String.format(Locale.ROOT, "%.1f", d.residualRad)));
		}
		if(d.instantHeal > 0.1F) {
			allEffects.add(EnumChatFormatting.LIGHT_PURPLE + I18n.format("mnga.brew.label.instant_heal",
					String.format(Locale.ROOT, "%.1f", d.instantHeal)));
		}
		if(d.cureDebuffs) {
			allEffects.add(EnumChatFormatting.AQUA + I18n.format("mnga.brew.label.cure_debuffs"));
		}
		if(d.restoreFood > 0) {
			allEffects.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.restore_food", d.restoreFood));
		}
		if(d.extinguishFire) {
			allEffects.add(EnumChatFormatting.AQUA + I18n.format("mnga.brew.label.extinguish_fire"));
		}
		if(d.antiDizzy) {
			allEffects.add(EnumChatFormatting.GREEN + I18n.format("mnga.brew.label.anti_dizzy"));
		}
		String traitKey = BrewData.getSpecialTraitLangKey(d.specialTrait);
		if(traitKey != null) {
			allEffects.add(EnumChatFormatting.GOLD + I18n.format(traitKey));
		}
		if(d.xpBonus > 0) {
			allEffects.add(EnumChatFormatting.GREEN + I18n.format("mnga.brew.label.xp", d.xpBonus));
		}
		if(d.abv >= 75.0F) {
			allEffects.add(EnumChatFormatting.GOLD + I18n.format("mnga.brew.label.fuel_grade"));
		}

		final int defaultCap = 5;
		int limit = shift ? allEffects.size() : Math.min(defaultCap, allEffects.size());
		for(int i = 0; i < limit; i++) {
			out.add(allEffects.get(i));
		}
		if(!shift && allEffects.size() > defaultCap) {
			out.add(EnumChatFormatting.DARK_GRAY + I18n.format("mnga.brew.more_effects", allEffects.size() - defaultCap));
		}
	}

	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static void addWrappedHistory(List list, List<String> items) {
		String prefix = I18n.format("mnga.brew.label.history_prefix");
		String listSep = I18n.format("mnga.brew.list_sep");
		int maxChars = BrewLocalization.isChinese() ? 22 : 38;
		StringBuilder cur = new StringBuilder(prefix);
		int lineChars = prefix.length();
		for(int i = 0; i < items.size(); i++) {
			String token = BrewLocalization.resolveFluidTokens(items.get(i));
			if(token == null || token.length() == 0) continue;
			String sep = (cur.length() == prefix.length() || (cur.length() == 2 && cur.charAt(0) == ' ')) ? "" : listSep;
			if(lineChars > prefix.length() && lineChars + sep.length() + token.length() > maxChars) {
				list.add(EnumChatFormatting.YELLOW + cur.toString());
				cur = new StringBuilder("  ").append(token);
				lineChars = 2 + token.length();
			} else {
				cur.append(sep).append(token);
				lineChars += sep.length() + token.length();
			}
		}
		if(cur.length() > prefix.length() || (cur.length() > 2 && cur.charAt(0) == ' ')) {
			list.add(EnumChatFormatting.YELLOW + cur.toString());
		}
	}

	private static String roman(int n) {
		switch(n) {
		case 2: return "II";
		case 3: return "III";
		case 4: return "IV";
		case 5: return "V";
		case 6: return "VI";
		case 7: return "VII";
		case 8: return "VIII";
		case 9: return "IX";
		case 10: return "X";
		default: return Integer.toString(n);
		}
	}

	/** Shift+右键：对着已有展示酒瓶继续往同格添瓶（最多 4 瓶）；对着方块顶面新建 3D 展示酒瓶，完整保留 NBT。 */
	@Override
	public boolean onItemUse(ItemStack stack, EntityPlayer player, World world,
			int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
		if(player == null || !player.isSneaking()) return false;
		if(ModBlocks.display_bottle == null) return false;

		// 对已有展示酒瓶格继续添瓶（同格最多 4 瓶）
		if(world.getBlock(x, y, z) == ModBlocks.display_bottle) {
			TileEntity existing = world.getTileEntity(x, y, z);
			if(existing instanceof TileEntityDisplayBottle) {
				TileEntityDisplayBottle bottleTe = (TileEntityDisplayBottle) existing;
				if(bottleTe.getCount() < TileEntityDisplayBottle.MAX_BOTTLES) {
					if(!world.isRemote) {
						float yaw = ((player.rotationYaw + 180.0F) % 360.0F + 360.0F) % 360.0F;
						if(bottleTe.tryAddBottle(stack, yaw, hitX, hitZ)) {
							world.playSoundEffect(x + 0.5D, y + 0.3D, z + 0.5D,
									Block.soundTypeGlass.getStepResourcePath(), 0.7F, 1.12F + bottleTe.getCount() * 0.05F);
							if(!player.capabilities.isCreativeMode) {
								stack.stackSize--;
								if(stack.stackSize <= 0) player.destroyCurrentEquippedItem();
								player.inventory.markDirty();
								player.inventoryContainer.detectAndSendChanges();
							}
						}
					}
					return true;
				}
			}
			// 哪怕同格已满 4 瓶或放不下，也吞掉本次点击，避免回落到 onItemRightClick 误把酒瓶扔出去
			return true;
		}

		if(side != 1) return false;
		int px = x;
		int py = y + 1;
		int pz = z;
		if(!world.isSideSolid(x, y, z, net.minecraftforge.common.util.ForgeDirection.UP)) return false;
		Block target = world.getBlock(px, py, pz);
		if(!world.isAirBlock(px, py, pz) && !target.isReplaceable(world, px, py, pz)) return false;
		if(!player.canPlayerEdit(px, py, pz, side, stack)) return false;

		if(!world.isRemote) {
			world.setBlock(px, py, pz, ModBlocks.display_bottle, 0, 3);
			TileEntity te = world.getTileEntity(px, py, pz);
			if(te instanceof TileEntityDisplayBottle) {
				float yaw = ((player.rotationYaw + 180.0F) % 360.0F + 360.0F) % 360.0F;
				((TileEntityDisplayBottle) te).tryAddBottle(stack, yaw, hitX, hitZ);
			}
			world.playSoundEffect(px + 0.5D, py + 0.3D, pz + 0.5D,
					Block.soundTypeGlass.getStepResourcePath(), 0.7F, 1.15F);
			if(!player.capabilities.isCreativeMode) {
				stack.stackSize--;
				if(stack.stackSize <= 0) player.destroyCurrentEquippedItem();
				player.inventory.markDirty();
				player.inventoryContainer.detectAndSendChanges();
			}
		}
		return true;
	}

	@Override
	public boolean hasCustomEntity(ItemStack stack) {
		if(!isFilled(stack)) return false;
		BrewData d = BrewData.fromStack(stack);
		return d != null && d.hasDropFlag(BrewData.DROP_FLAG_HELICOPTER);
	}

	@Override
	public Entity createEntity(World world, Entity location, ItemStack stack) {
		if(hasCustomEntity(stack)) {
			return EntityItemHelicopter.fromDropped(world, location, stack);
		}
		return null;
	}

	@Override
	public boolean onEntityItemUpdate(EntityItem entityItem) {
		if(entityItem == null || entityItem.worldObj == null || entityItem.worldObj.isRemote) return false;
		ItemStack st = entityItem.getEntityItem();
		if(!isFilled(st)) return false;
		BrewData d = BrewData.fromStack(st);
		if(d != null && !d.blindLabel && d.hasDropHazard() && entityItem.onGround) {
			triggerDropBehaviors(entityItem.worldObj, entityItem.posX, entityItem.posY, entityItem.posZ, d, entityItem, false);
			entityItem.setDead();
			return true;
		}
		return false;
	}

	@Override
	public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean held) {
		if(world == null || world.isRemote || stack == null) return;
		clearSuppressContainer(stack);
		// 强制清理任何铁砧自定义显示名，避免酒瓶改名引发异常与斜体显示
		if(stack.hasTagCompound() && stack.stackTagCompound.hasKey("display", 10)) {
			NBTTagCompound disp = stack.stackTagCompound.getCompoundTag("display");
			if(disp.hasKey("Name")) {
				disp.removeTag("Name");
				if(disp.hasNoTags()) {
					stack.stackTagCompound.removeTag("display");
				}
			}
		}
		if(!isFilled(stack)) return;
		BrewData d = BrewData.fromStack(stack);
		if(d == null || d.blindLabel || d.decayMaxTicks <= 0) return;
		if(entity instanceof EntityPlayer && BrewDrunkHandler.isDecayFrozen((EntityPlayer) entity)) return;

		if(!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		int next = stack.stackTagCompound.getInteger("decayTimer") + 1;
		stack.stackTagCompound.setInteger("decayTimer", next);

		if(next >= d.decayMaxTicks) {
			if(d.decayNuclear) {
				// 继承自 HBM ItemUnstable 的原版核衰变引爆
				try {
					EntityNukeExplosionMK5 nuke = EntityNukeExplosionMK5.statFac(world, 25, entity.posX, entity.posY + 0.5D, entity.posZ);
					if(nuke != null) world.spawnEntityInWorld(nuke);
					EntityNukeTorex.statFacStandard(world, entity.posX, entity.posY + 1.0D, entity.posZ, 25);
				} catch(Throwable t) {
					world.newExplosion(null, entity.posX, entity.posY + 0.8D, entity.posZ, 12.0F, true, true);
				}
				world.playSoundAtEntity(entity, "hbm:entity.oldExplosion", 1.0F, 1.0F);
				entity.attackEntityFrom(ModDamageSource.nuclearBlast, 10000.0F);
			} else {
				world.newExplosion(null, entity.posX, entity.posY + 0.8D, entity.posZ, 4.5F, true, false);
				world.playSoundAtEntity(entity, "hbm:entity.oldExplosion", 1.0F, 1.0F);
				entity.attackEntityFrom(ModDamageSource.nuclearBlast, 18.0F);
				if(entity instanceof EntityLivingBase) {
					ContaminationUtil.contaminate((EntityLivingBase) entity, HazardType.RADIATION, ContaminationType.CREATIVE, 120.0F);
				}
				ChunkRadiationManager.proxy.incrementRad(world,
						MathHelper.floor_double(entity.posX),
						MathHelper.floor_double(entity.posY),
						MathHelper.floor_double(entity.posZ),
						60.0F);
			}
			stack.stackSize = 0;
		}
	}

	private static final int DRINK_USE_DURATION = 32;
	private static final int CHARGE_MAX_USE = 72000;
	private static final int CHARGE_MIN_THROW_TICKS = 8;
	private static final int CHARGE_FULL_TICKS = 40;

	/** 执行继承自原料的全部特殊掉落/投掷碎裂/饮用事件（支持多效果共存与复酿叠加等级放大威力）。 */
	@SuppressWarnings("unchecked")
	public static void triggerDropBehaviors(World world, double x, double y, double z, BrewData d, Entity source, boolean fromDrink) {
		if(world == null || world.isRemote || d == null || d.dropMask == BrewData.DROP_NONE) return;
		int bx = MathHelper.floor_double(x);
		int by = MathHelper.floor_double(y);
		int bz = MathHelper.floor_double(z);

		// 反物质单元（3F 起，每叠 1 级 +3.5F）
		int amatCellLv = d.getDropLevel(0);
		if(amatCellLv > 0 && WeaponConfig.dropCell) {
			float rad = Math.min(35.0F, 3.0F + (amatCellLv - 1) * 3.5F);
			try {
				new ExplosionVNT(world, x, y, z, rad).makeAmat().explode();
			} catch(Throwable t) {
				world.newExplosion(source, x, y, z, Math.min(20.0F, rad), true, true);
			}
		}
		// 反物质团（20F 起，每叠 1 级 +10F）
		int amatPelletLv = d.getDropLevel(1);
		if(amatPelletLv > 0 && WeaponConfig.dropCell) {
			float rad = Math.min(90.0F, 20.0F + (amatPelletLv - 1) * 10.0F);
			try {
				new ExplosionVNT(world, x, y, z, rad).makeAmat().explode();
			} catch(Throwable t) {
				world.newExplosion(source, x, y, z, Math.min(35.0F, rad * 0.5F), true, true);
			}
		}
		// 反Sa326单元：原版 Fólkvangr Field Sa326 清除爆炸（每叠 1 级半径放大 +45%）
		int aSchrabLv = d.getDropLevel(2);
		if(aSchrabLv > 0 && WeaponConfig.dropCell) {
			int radius = Math.min(300, Math.round(BombConfig.aSchrabRadius * (1.0F + (aSchrabLv - 1) * 0.45F)));
			try {
				EntityNukeExplosionMK3 ex = EntityNukeExplosionMK3.statFacFleija(world, x, y, z, radius);
				if(!ex.isDead) {
					world.playSoundEffect(x, y, z, "random.explode", 100.0F, world.rand.nextFloat() * 0.1F + 0.9F);
					world.spawnEntityInWorld(ex);
					EntityCloudFleija cloud = new EntityCloudFleija(world, radius);
					cloud.posX = x;
					cloud.posY = y;
					cloud.posZ = z;
					world.spawnEntityInWorld(cloud);
				}
			} catch(Throwable t) {
				world.newExplosion(source, x, y, z, Math.min(30.0F, radius * 0.25F), false, true);
			}
		}
		// 迪伽马粒子：原版 EntityQuasar 类星体奇点（每叠 1 级半径 +2.5F，饮用时额外施加迪伽马冲击）
		int digammaLv = d.getDropLevel(3);
		if(digammaLv > 0 && WeaponConfig.dropSing) {
			float qSize = Math.min(22.5F, 5.0F + (digammaLv - 1) * 2.5F);
			try {
				EntityQuasar quasar = new EntityQuasar(world, qSize);
				quasar.posX = x;
				quasar.posY = y;
				quasar.posZ = z;
				world.spawnEntityInWorld(quasar);
			} catch(Throwable ignored) {}
			if(fromDrink && source instanceof EntityLivingBase) {
				ContaminationUtil.applyDigammaData((EntityLivingBase) source, Math.min(10.0F, 1.5F * digammaLv));
			}
		}
		// 原型奇点：高穿甲冲击爆炸
		int protoLv = d.getDropLevel(4);
		if(protoLv > 0 && WeaponConfig.dropSing) {
			float rad = Math.min(25.0F, 5.0F + (protoLv - 1) * 3.0F);
			try {
				ExplosionVNT vnt = new ExplosionVNT(world, x, y, z, rad);
				vnt.setEntityProcessor(new EntityProcessorCrossSmooth(0.5, 250 * protoLv).setupPiercing(15.0F * protoLv, 0.5F));
				vnt.setPlayerProcessor(new PlayerProcessorStandard());
				vnt.setSFX(new ExplosionEffectWeapon((int) rad, 1.0F, 0.5F));
				vnt.explode();
			} catch(Throwable t) {
				world.newExplosion(source, x, y, z, rad, false, true);
			}
		}
		// 奇点 / 黑洞 / 狂暴奇点
		int vortexLv = d.getDropLevel(5);
		if(vortexLv > 0 && WeaponConfig.dropSing) {
			try {
				EntityVortex vortex = new EntityVortex(world, Math.min(7.5F, 1.5F + (vortexLv - 1) * 0.8F));
				vortex.setPosition(x, y, z);
				world.spawnEntityInWorld(vortex);
			} catch(Throwable ignored) {}
		}
		int bholeLv = d.getDropLevel(6);
		if(bholeLv > 0 && WeaponConfig.dropSing) {
			try {
				EntityBlackHole bhole = new EntityBlackHole(world, Math.min(7.5F, 1.5F + (bholeLv - 1) * 0.8F));
				bhole.setPosition(x, y, z);
				world.spawnEntityInWorld(bhole);
			} catch(Throwable ignored) {}
		}
		int sparkLv = d.getDropLevel(7);
		if(sparkLv > 0 && WeaponConfig.dropSing) {
			try {
				EntityRagingVortex rv = new EntityRagingVortex(world, Math.min(12.0F, 3.5F + (sparkLv - 1) * 1.2F));
				rv.setPosition(x, y, z);
				world.spawnEntityInWorld(rv);
			} catch(Throwable ignored) {}
		}
		// 异星晶体：原版大范围浮空上移（每叠 1 级半径 +8、高度 +20）
		int xenLv = d.getDropLevel(8);
		if(xenLv > 0 && WeaponConfig.dropCrys) {
			int r = Math.min(60, 25 + (xenLv - 1) * 8);
			int h = Math.min(150, 75 + (xenLv - 1) * 20);
			try {
				ExplosionChaos.floater(world, bx, by, bz, r, h);
				ExplosionChaos.move(world, bx, by, bz, r, 0, h, 0);
			} catch(Throwable ignored) {}
			if(fromDrink && source instanceof EntityLivingBase) {
				source.motionY = Math.min(3.5D, 1.6D + (xenLv - 1) * 0.35D);
				source.fallDistance = 0.0F;
				source.velocityChanged = true;
			}
		}
		// 恶魔核心：蓝闪强辐射爆并崩出螺丝刀
		int demonLv = d.getDropLevel(9);
		if(demonLv > 0) {
			double r = Math.min(25.0D, 7.0D + (demonLv - 1) * 3.0D);
			AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x - r, y - 4.0D, z - r, x + r, y + 4.0D, z + r);
			List<EntityLivingBase> list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			for(EntityLivingBase e : list) {
				e.addPotionEffect(new PotionEffect(Potion.blindness.id, 20 * (5 + (demonLv - 1) * 2), 0));
				ContaminationUtil.contaminate(e, HazardType.RADIATION, ContaminationType.CREATIVE, 500.0F * demonLv);
			}
			ChunkRadiationManager.proxy.incrementRad(world, bx, by, bz, 80.0F * demonLv);
			try {
				if(com.hbm.items.ModItems.screwdriver != null) {
					world.spawnEntityInWorld(new EntityItem(world, x, y + 0.3D, z, new ItemStack(com.hbm.items.ModItems.screwdriver)));
				}
			} catch(Throwable ignored) {}
			world.playSoundEffect(x, y, z, "random.anvil_land", 1.0F, 1.35F);
			world.playSoundEffect(x, y, z, "fireworks.blast", 1.1F, 1.5F);
		}
		// 死人开关
		int deadmanLv = d.getDropLevel(10);
		if(deadmanLv > 0 && WeaponConfig.dropDead) {
			float pwr = Math.min(60.0F, 15.0F + (deadmanLv - 1) * 8.0F);
			world.createExplosion(source, x, y, z, pwr, true);
		}
		// 武器化星爆单元：原版彩虹 Fólkvangr 爆炸
		int weaponizedLv = d.getDropLevel(12);
		if(weaponizedLv > 0 && WeaponConfig.dropStar) {
			int radius = Math.min(300, 100 + (weaponizedLv - 1) * 35);
			try {
				EntityNukeExplosionMK3 ex = EntityNukeExplosionMK3.statFacFleija(world, x, y, z, radius);
				if(!ex.isDead) {
					world.playSoundEffect(x, y, z, "random.explode", 100.0F, world.rand.nextFloat() * 0.1F + 0.9F);
					world.spawnEntityInWorld(ex);
					EntityCloudFleijaRainbow cloud = new EntityCloudFleijaRainbow(world, radius);
					cloud.posX = x;
					cloud.posY = y;
					cloud.posZ = z;
					world.spawnEntityInWorld(cloud);
				}
			} catch(Throwable t) {
				world.newExplosion(source, x, y, z, Math.min(30.0F, radius * 0.25F), false, true);
			}
		}
		// 耐摔合金：直接饮用时把玩家直升机弹射升空并播报 man 音效
		int heliLv = d.getDropLevel(11);
		if(fromDrink && heliLv > 0 && source instanceof EntityLivingBase) {
			source.motionY = Math.min(4.0D, 1.65D + (heliLv - 1) * 0.45D);
			source.fallDistance = 0.0F;
			source.velocityChanged = true;
			world.playSoundAtEntity(source, MakeNTMGreatAgain.MODID + ":man", 1.0F, 1.0F);
		}
		// HBM EMP 电磁脉冲：瘫痪并抽干周围机器电力，生成蓝色脉冲穹顶
		int empLv = d.getDropLevel(13);
		if(empLv > 0) {
			int empRadius = Math.min(100, 30 + (empLv - 1) * 15);
			try {
				ExplosionNukeGeneric.empBlast(world, bx, by, bz, empRadius);
				EntityEMPBlast wave = new EntityEMPBlast(world, empRadius);
				wave.posX = x;
				wave.posY = y + 0.5D;
				wave.posZ = z;
				world.spawnEntityInWorld(wave);
			} catch(Throwable ignored) {}
			world.playSoundEffect(x, y, z, "hbm:weapon.sparkShoot", 4.0F, 0.9F + world.rand.nextFloat() * 0.2F);
		}
		// HBM 巧克力牛奶梗：饮用或掷碎触发原版 50 格巨爆（每叠 1 级 +15）
		int chocLv = d.getDropLevel(14);
		if(chocLv > 0) {
			float rad = Math.min(110.0F, 50.0F + (chocLv - 1) * 15.0F);
			try {
				ExplosionCreator.composeEffectStandard(world, x, y + 0.5D, z);
			} catch(Throwable ignored) {}
			try {
				ExplosionVNT xnt = new ExplosionVNT(world, x, y + 0.5D, z, rad);
				xnt.setBlockAllocator(new BlockAllocatorStandard(32));
				xnt.setBlockProcessor(new BlockProcessorStandard().setNoDrop());
				xnt.setEntityProcessor(new EntityProcessorCross(5.0D));
				xnt.setPlayerProcessor(new PlayerProcessorStandard());
				xnt.explode();
			} catch(Throwable t) {
				world.newExplosion(source, x, y + 0.5D, z, Math.min(30.0F, rad * 0.4F), true, true);
			}
		}
		// HBM 故障物品（ItemGlitch）：饮用或掷碎触发天降货车箱 / 陨石 / 混沌彩蛋
		int glitchLv = d.getDropLevel(15);
		if(glitchLv > 0) {
			try {
				int pick = world.rand.nextInt(4);
				if(pick == 0) {
					int count = Math.min(8, glitchLv);
					for(int k = 0; k < count; k++) {
						EntityBoxcar boxcar = new EntityBoxcar(world);
						boxcar.posX = x + (k == 0 ? 0.0D : world.rand.nextGaussian() * 6.0D);
						boxcar.posY = y + 42.0D + k * 4.0D;
						boxcar.posZ = z + (k == 0 ? 0.0D : world.rand.nextGaussian() * 6.0D);
						world.spawnEntityInWorld(boxcar);
					}
				} else if(pick == 1) {
					EntityMeteor meteor = new EntityMeteor(world);
					meteor.posX = x;
					meteor.posY = y + 80.0D;
					meteor.posZ = z;
					meteor.motionX = (world.rand.nextDouble() - 0.5D) * 0.4D;
					meteor.motionY = -2.2D;
					meteor.motionZ = (world.rand.nextDouble() - 0.5D) * 0.4D;
					world.spawnEntityInWorld(meteor);
				} else if(pick == 2) {
					ExplosionChaos.igniteAllBlocks(world, bx, by, bz, Math.min(12, 4 + glitchLv * 2));
					world.playSoundEffect(x, y, z, "mob.endermen.portal", 1.2F, 0.5F);
				} else {
					EntityVortex v = new EntityVortex(world, Math.min(4.0F, 1.0F + glitchLv * 0.5F));
					v.setPosition(x, y + 0.5D, z);
					world.spawnEntityInWorld(v);
				}
			} catch(Throwable ignored) {}
		}
		// 附属 DRX 香烟：饮用触发原版 DRX 精神污染全屏演出与 4 档终局处决；掷碎释放重度迪伽马+黑肺毒雾
		int drxLv = d.getDropLevel(16);
		if(drxLv > 0) {
			if(fromDrink && source instanceof EntityPlayer) {
				EntityPlayer p = (EntityPlayer) source;
				HbmLivingProps.incrementBlackLung(p, 1000 * drxLv);
				HbmLivingProps.incrementAsbestos(p, 1000 * drxLv);
				HbmLivingProps.incrementRadiation(p, 60.0F * drxLv);
				HbmLivingProps.incrementDigamma(p, 0.6F * drxLv);
				world.playSoundEffect(p.posX, p.posY, p.posZ, "hbm:player.cough", 1.0F, 1.0F);
				NBTTagCompound ed = p.getEntityData();
				int nextStage = Math.min(4, ed.getInteger("mntga.cigCount") + 1);
				ed.setInteger("mntga.cigCount", nextStage);
				long durMs = ItemCigaretteDrx.getStageDurationMs(nextStage);
				ed.setLong(ItemCigaretteDrx.NBT_CIG_LOCK_UNTIL, System.currentTimeMillis() + durMs);
				if(p instanceof EntityPlayerMP) {
					ModNetwork.NETWORK.sendTo(new CigaretteDrxEffectPacket(nextStage), (EntityPlayerMP) p);
				}
				if(nextStage >= 4) {
					com.makentmgreatagain.hook.CigaretteKillHandler.scheduleKill(p, durMs);
				}
			} else {
				AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x - 6.0D, y - 3.0D, z - 6.0D, x + 6.0D, y + 4.0D, z + 6.0D);
				List<EntityLivingBase> list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
				for(EntityLivingBase e : list) {
					HbmLivingProps.incrementBlackLung(e, 600 * drxLv);
					HbmLivingProps.incrementAsbestos(e, 600 * drxLv);
					ContaminationUtil.applyDigammaData(e, Math.min(4.0F, 0.5F * drxLv));
				}
				world.playSoundEffect(x, y, z, "hbm:player.cough", 1.0F, 0.85F);
			}
		}
		// HBM 粉金苹果：绝对神佑级抗性 + 抗火 + 饱和（按叠加等级延长持续时间）
		int euphLv = d.getDropLevel(17);
		if(euphLv > 0) {
			int ticks = Math.min(20 * 600, 20 * 60 * euphLv);
			if(fromDrink && source instanceof EntityLivingBase) {
				EntityLivingBase living = (EntityLivingBase) source;
				living.addPotionEffect(new PotionEffect(Potion.resistance.id, ticks, 4));
				living.addPotionEffect(new PotionEffect(Potion.fireResistance.id, ticks, 0));
				living.addPotionEffect(new PotionEffect(Potion.field_76443_y.id, ticks, 4));
			} else {
				AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x - 4.0D, y - 2.0D, z - 4.0D, x + 4.0D, y + 3.0D, z + 4.0D);
				List<EntityLivingBase> list = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
				for(EntityLivingBase e : list) {
					if(e instanceof EntityPlayer) {
						e.addPotionEffect(new PotionEffect(Potion.resistance.id, ticks / 2, 4));
						e.addPotionEffect(new PotionEffect(Potion.fireResistance.id, ticks / 2, 0));
					}
				}
			}
		}
		// 白砷（砒霜）：酿在酒中喝下立即致死（绕过护甲、免疫与压窖保命）
		int arsenicLv = d.getDropLevel(18);
		if(arsenicLv > 0 && fromDrink && source instanceof EntityLivingBase) {
			EntityLivingBase victim = (EntityLivingBase) source;
			if(!(victim instanceof EntityPlayer && ((EntityPlayer) victim).capabilities.isCreativeMode)) {
				victim.attackEntityFrom(DMG_ARSENIC_BREW, 1_000_000.0F);
			}
		}
	}

	public static String getNukeArmedLangKey(int nukeType) {
		switch(nukeType) {
		case BrewData.NUKE_TYPE_BALEFIRE: return "mnga.brew.label.nuke_balefire";
		case BrewData.NUKE_TYPE_SOLINIUM: return "mnga.brew.label.nuke_solinium";
		case BrewData.NUKE_TYPE_FLEIJA:   return "mnga.brew.label.nuke_fleija";
		default:                          return "mnga.brew.label.nuke_armed";
		}
	}

	/** 临界核爆装药引爆（核燃料核心/弹头/核导弹 + 起爆装置）：按装药体系生成对应 HBM 原版核爆实体与蘑菇云。 */
	public static void triggerNukeDetonation(World world, double x, double y, double z, BrewData d) {
		if(world == null || world.isRemote || d == null || !d.isNukeArmed()) return;
		int strength = Math.max(25, Math.min(BrewData.MAX_NUKE_YIELD, d.nukeCoreYield));

		try {
			if(d.nukeType == BrewData.NUKE_TYPE_SOLINIUM) {
				int r = Math.min(250, strength);
				EntityNukeExplosionMK3 ex = EntityNukeExplosionMK3.statFacFleija(world, x, y, z, r).makeSol();
				if(!ex.isDead) {
					world.playSoundEffect(x, y, z, "random.explode", 100.0F, 0.9F + world.rand.nextFloat() * 0.1F);
					world.spawnEntityInWorld(ex);
					EntityCloudSolinium cloud = new EntityCloudSolinium(world, r);
					cloud.posX = x; cloud.posY = y; cloud.posZ = z;
					world.spawnEntityInWorld(cloud);
				}
			} else if(d.nukeType == BrewData.NUKE_TYPE_FLEIJA) {
				int r = Math.min(250, strength);
				EntityNukeExplosionMK3 ex = EntityNukeExplosionMK3.statFacFleija(world, x, y, z, r);
				if(!ex.isDead) {
					world.playSoundEffect(x, y, z, "random.explode", 100.0F, 0.9F + world.rand.nextFloat() * 0.1F);
					world.spawnEntityInWorld(ex);
					EntityCloudFleija cloud = new EntityCloudFleija(world, r);
					cloud.posX = x; cloud.posY = y; cloud.posZ = z;
					world.spawnEntityInWorld(cloud);
				}
			} else if(d.nukeType == BrewData.NUKE_TYPE_BALEFIRE) {
				EntityBalefire bf = new EntityBalefire(world);
				bf.setPosition(x, y, z);
				bf.destructionRange = Math.min(250, strength);
				world.spawnEntityInWorld(bf);
				EntityNukeTorex.statFacBale(world, x, y + 0.5D, z, strength);
			} else {
				EntityNukeExplosionMK5 nuke = EntityNukeExplosionMK5.statFac(world, strength, x, y, z);
				if(nuke != null) {
					world.spawnEntityInWorld(nuke);
				}
				EntityNukeTorex.statFacStandard(world, x, y + 0.5D, z, strength);
			}
		} catch(Throwable t) {
			try {
				EntityNukeExplosionMK5 fallback = EntityNukeExplosionMK5.statFac(world, strength, x, y, z);
				if(fallback != null) world.spawnEntityInWorld(fallback);
			} catch(Throwable ignored) {
				world.newExplosion(null, x, y, z, Math.min(35.0F, strength * 0.25F), true, true);
			}
		}
		ModNetwork.NETWORK.sendToAllAround(
				new NukeShakePacket.Message(5000, 1.7F),
				new NetworkRegistry.TargetPoint(world.provider.dimensionId, x, y, z, 512));
	}

	/** 按累计炸药/遇水当量触发分级 VNT 爆破：当量越高，爆破半径、实体伤害、冲击波与弹坑同步大幅放大。 */
	public static void triggerStackedBlast(World world, double x, double y, double z, float effPower, boolean fiery, Entity source) {
		if(world == null || world.isRemote || effPower <= 0.0F) return;
		float blastRadius = Math.min(60.0F, 2.2F + effPower * 0.55F);
		float maxDmg = Math.min(1500.0F, 18.0F + effPower * 12.0F);
		try {
			if(effPower < 4.5F) {
				// 轻度装药（单份火药/低当量遇水）：不炸毁建筑方块，按当量放大实体冲击伤害
				ExplosionVNT vnt = new ExplosionVNT(world, x, y, z, blastRadius, source);
				vnt.setEntityProcessor(new EntityProcessorCrossSmooth(1.0D, maxDmg));
				vnt.setPlayerProcessor(new PlayerProcessorStandard());
				vnt.setSFX(new ExplosionEffectWeapon((int) Math.max(3, blastRadius), 1.0F, 0.5F));
				vnt.explode();
			} else {
				// 复酿叠加 / TNT / C4 / 塞姆汀高能装药：真地形弹坑 + 高额范围伤害 + 震撼视效
				if(effPower >= 25.0F) {
					try {
						ExplosionCreator.composeEffectStandard(world, x, y + 0.5D, z);
					} catch(Throwable ignored) {}
				}
				ExplosionVNT vnt = new ExplosionVNT(world, x, y, z, blastRadius, source);
				vnt.setBlockAllocator(new BlockAllocatorStandard((int) Math.min(48, Math.max(16, blastRadius * 1.5F))));
				vnt.setBlockProcessor(new BlockProcessorStandard());
				vnt.setEntityProcessor(new EntityProcessorCrossSmooth(1.0D, maxDmg));
				vnt.setPlayerProcessor(new PlayerProcessorStandard());
				vnt.setSFX(new ExplosionEffectWeapon((int) Math.max(5, Math.min(45, blastRadius)), 1.0F + blastRadius * 0.08F, 0.65F));
				vnt.explode();
			}
		} catch(Throwable t) {
			world.newExplosion(source, x, y, z, Math.min(30.0F, blastRadius), fiery, effPower >= 4.5F);
		}
		if(fiery) {
			int cx = MathHelper.floor_double(x);
			int cy = MathHelper.floor_double(y);
			int cz = MathHelper.floor_double(z);
			int spread = Math.min(12, 2 + (int) (blastRadius * 0.30F));
			int patches = Math.min(48, 4 + (int) (effPower * 0.8F));
			for(int p = 0; p < patches; p++) {
				int fx = cx + world.rand.nextInt(spread * 2 + 1) - spread;
				int fy = cy + world.rand.nextInt(3) - 1;
				int fz = cz + world.rand.nextInt(spread * 2 + 1) - spread;
				if(world.isAirBlock(fx, fy, fz) && world.getBlock(fx, fy - 1, fz).getMaterial().isSolid()) {
					world.setBlock(fx, fy, fz, net.minecraft.init.Blocks.fire);
				}
			}
		}
	}

	@Override
	public int getMaxItemUseDuration(ItemStack stack) {
		if(isFilled(stack) && MakeNTMGreatAgain.proxy != null
				&& MakeNTMGreatAgain.proxy.isLocalPlayerChargingBottle(stack)) {
			return CHARGE_MAX_USE;
		}
		return DRINK_USE_DURATION;
	}

	@Override
	public EnumAction getItemUseAction(ItemStack stack) {
		if(!isFilled(stack)) return EnumAction.none;
		if(MakeNTMGreatAgain.proxy != null && MakeNTMGreatAgain.proxy.isLocalPlayerChargingBottle(stack)) {
			return EnumAction.bow;
		}
		return EnumAction.drink;
	}

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		if(isFilled(stack)) {
			// Shift+长按右键蓄力投掷（松开掷出，按住越久扔得越远）；普通长按右键饮用
			if(player.isSneaking()) {
				// 准星近距对着方块顶面或已有展示酒瓶时，优先防误掷（避免摆瓶手滑砸碎酒瓶）
				MovingObjectPosition mop = this.getMovingObjectPositionFromPlayer(world, player, false);
				if(mop != null && mop.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
					Block hit = world.getBlock(mop.blockX, mop.blockY, mop.blockZ);
					if(mop.sideHit == 1 || hit == ModBlocks.display_bottle) {
						return stack;
					}
				}
				player.setItemInUse(stack, CHARGE_MAX_USE);
			} else {
				player.setItemInUse(stack, DRINK_USE_DURATION);
			}
		}
		return stack;
	}

	@Override
	public void onUsingTick(ItemStack stack, EntityPlayer player, int count) {
		if(player == null || player.worldObj == null || player.worldObj.isRemote) return;
		if(count > 100) {
			int held = CHARGE_MAX_USE - count;
			if(held == CHARGE_MIN_THROW_TICKS) {
				player.worldObj.playSoundAtEntity(player, "random.click", 0.30F, 0.85F);
			} else if(held == CHARGE_FULL_TICKS) {
				player.worldObj.playSoundAtEntity(player, "random.click", 0.35F, 1.45F);
			}
		}
	}

	@Override
	public void onPlayerStoppedUsing(ItemStack stack, World world, EntityPlayer player, int timeLeft) {
		if(!isFilled(stack) || player == null) return;
		// 仅 Shift 蓄力投掷会话（timeLeft > 100）在松开右键时掷出；普通饮用中途松开不触发投掷
		if(timeLeft <= 100) return;

		int chargeTicks = Math.max(0, CHARGE_MAX_USE - timeLeft);
		// 防手滑误掷：必须持续长按蓄力至少 0.4 秒（8 tick）松开才会掷出，短点右键自动取消
		if(chargeTicks < CHARGE_MIN_THROW_TICKS) return;
		float f = Math.min(1.0F, (float) (chargeTicks - CHARGE_MIN_THROW_TICKS) / (float) (CHARGE_FULL_TICKS - CHARGE_MIN_THROW_TICKS));
		float velocity = 0.48F + ((f * f + f * 2.0F) / 3.0F) * 1.44F;
		if(BrewDrunkHandler.hasOrdnanceThrowBoost(player)) {
			velocity *= 1.25F;
		}

		world.playSoundAtEntity(player, "random.bow", 0.55F, 0.50F + f * 0.45F);
		if(!world.isRemote) {
			world.spawnEntityInWorld(new EntityThrownBottle(world, player, stack, velocity));
		}
		if(!player.capabilities.isCreativeMode) {
			stack.stackSize--;
			if(stack.stackSize <= 0) {
				player.destroyCurrentEquippedItem();
			}
			player.inventory.markDirty();
			player.inventoryContainer.detectAndSendChanges();
		}
	}

	@Override
	public ItemStack onEaten(ItemStack stack, World world, EntityPlayer player) {
		if(!isFilled(stack)) return stack;
		BrewData d = BrewData.fromStack(stack);

		if(!world.isRemote && d != null) {
			// 1) 净化负面状态（先净化，再施加本瓶正面效果，确保不会误清刚加上的 Buff）
			if(d.cureDebuffs) {
				@SuppressWarnings("unchecked")
				Collection<PotionEffect> active = new ArrayList<PotionEffect>(player.getActivePotionEffects());
				for(PotionEffect pe : active) {
					int pid = pe.getPotionID();
					if(pid >= 0 && pid < Potion.potionTypes.length && Potion.potionTypes[pid] != null
							&& com.hbm.potion.HbmPotion.getIsBadEffect(Potion.potionTypes[pid])) {
						player.removePotionEffect(pid);
					}
				}
			}

			for(int i = 0; i < d.effects.size(); i++) {
				BrewEffect e = d.effects.get(i);
				if(e.potionId >= 0 && e.potionId < Potion.potionTypes.length && Potion.potionTypes[e.potionId] != null) {
					Potion pot = Potion.potionTypes[e.potionId];
					boolean treatInstant = pot.isInstant() && !(e.potionId == Potion.field_76443_y.id && e.durationTicks > 20);
					if(treatInstant) {
						pot.affectEntity(player, player, e.amplifier, 1.0D);
					} else {
						player.addPotionEffect(new PotionEffect(e.potionId, e.durationTicks, e.amplifier));
					}
				}
			}
			// 彩蛋「冰冰冰」：饮用时同步清空自身辐射、缓冲区、迪伽马与沾染
			if("冰冰冰".equals(d.autoName)) {
				HbmLivingProps.setRadiation(player, 0.0F);
				HbmLivingProps.setRadBuf(player, 0.0F);
				HbmLivingProps.setDigamma(player, 0.0F);
				HbmLivingProps.getCont(player).clear();
			}
			// 彩蛋「扎啤」：喝下后在聊天栏广播「这个<玩家名>扎啤吧」
			if("扎啤".equals(d.autoName)) {
				net.minecraft.util.ChatComponentTranslation zhapiMsg = new net.minecraft.util.ChatComponentTranslation(
						"mnga.brew.drink.zhapi", player.getCommandSenderName());
				zhapiMsg.getChatStyle().setColor(net.minecraft.util.EnumChatFormatting.LIGHT_PURPLE);
				net.minecraft.server.MinecraftServer srv = net.minecraft.server.MinecraftServer.getServer();
				if(srv != null && srv.getConfigurationManager() != null) {
					srv.getConfigurationManager().sendChatMsg(zhapiMsg);
				} else {
					player.addChatComponentMessage(zhapiMsg);
				}
			}

			// 2) 瞬间疗伤、液体饱食、极寒灭火、清醒护肝（免高度醉酒反胃）
			if(d.instantHeal > 0.1F) {
				player.heal(d.instantHeal);
			}
			if(d.restoreFood > 0) {
				player.getFoodStats().addStats(d.restoreFood, 0.7F);
			}
			if(d.extinguishFire) {
				player.extinguish();
			}

			// 高度烈酒触发微醺/醉酒反应（带清醒护肝或钢铁护胃属性时免疫醉酒反胃）
			if(d.abv >= 45.0F && !d.antiDizzy && d.specialTrait != BrewData.TRAIT_IRON_STOMACH) {
				int dizzyTicks = (int) Math.min(20 * 45, 100 + (d.abv - 45.0F) * 8.0F);
				player.addPotionEffect(new PotionEffect(Potion.confusion.id, dizzyTicks, 0));
			}

			// 3) 清除辐射与残留辐射结算
			if(d.cleanseRad > 0.05F) {
				float cur = HbmLivingProps.getRadiation(player);
				HbmLivingProps.setRadiation(player, Math.max(0.0F, cur - d.cleanseRad));
			}
			if(d.residualRad > 0.05F) {
				HbmLivingProps.incrementRadiation(player, d.residualRad);
			}
			// 3B) 保留下来的 HBM 原料原生危害词条：饮用时同样产生真实对应的生理/物理反应与环境辐射泄漏
			if(d.hazRadiation > 0.05F) {
				ContaminationUtil.contaminate(player, HazardType.RADIATION, ContaminationType.CREATIVE,
						Math.min(20_000.0F, d.hazRadiation * 2.0F));
			}
			if(!"快速衰变".equals(d.autoName) && (d.hazRadiation >= 1.0F || d.residualRad >= 10.0F)) {
				float leakRad = Math.min(20_000.0F, d.hazRadiation * 0.5F + d.residualRad * 0.35F);
				if(leakRad > 0.05F) {
					ChunkRadiationManager.proxy.incrementRad(world,
							MathHelper.floor_double(player.posX),
							MathHelper.floor_double(player.posY),
							MathHelper.floor_double(player.posZ),
							leakRad);
				}
			}
			if(d.hazDigamma > 0.0F) {
				ContaminationUtil.applyDigammaData(player, Math.min(2.5F, d.hazDigamma * 3.0F));
			}
			if(d.hazHot > 0.0F && !d.extinguishFire) {
				player.setFire((int) Math.max(3, Math.min(30, Math.ceil(d.hazHot * 1.4F))));
				if(d.hazHot >= 6.0F) {
					player.attackEntityFrom(DamageSource.onFire, Math.min(18.0F, (d.hazHot - 4.0F) * 0.75F));
				}
			}
			if(d.hazBlinding > 0.0F) {
				int blindTicks = Math.max(80, Math.min(20 * 35, (int) Math.ceil(d.hazBlinding * 6.0F)));
				player.addPotionEffect(new PotionEffect(Potion.blindness.id, blindTicks, 0));
			}
			if(d.hazAsbestos > 0.0F) {
				HbmLivingProps.incrementAsbestos(player, (int) Math.max(10, Math.min(800, Math.ceil(d.hazAsbestos * 15.0F))));
			}
			if(d.hazCoal > 0.0F) {
				HbmLivingProps.incrementBlackLung(player, (int) Math.max(10, Math.min(800, Math.ceil(d.hazCoal * 15.0F))));
			}
			if(d.hazHydro > 0.0F || d.hazExplosive >= 2.0F || (d.hazExplosive > 0.0F && (player.isBurning() || d.igniteBurp))) {
				// 炸药/遇水爆破当量随复酿累加，真实放大爆破半径、实体伤害与地形破坏
				float effPower = d.hazHydro + d.hazExplosive;
				boolean fiery = d.hazHot > 0.0F || d.igniteBurp || d.abv >= 70.0F;
				triggerStackedBlast(world, player.posX, player.posY + 0.8D, player.posZ, effPower, fiery, player);
			}
			if(d.xpBonus > 0) {
				player.addExperience(d.xpBonus);
			}

			// 4) 特有主动饮用机制（非固定药水玩法）、暗窖秘境/里程碑专属效应与微醺缓伤度结算
			applySpecialDrinkTrait(world, player, d.specialTrait);
			applyCellarDrinkBonuses(world, player, d);
			BrewDrunkHandler.onDrinkBrew(player, d);

			// 成就追踪：记录已品尝的隐藏地窖特质，以及「曼巴特调 · 24号」4 分钟高空坠落窗口
			if(d.cellarSecretMask != 0) {
				com.makentmgreatagain.init.ModAchievements.recordCellarSecretsDrunk(player, d.cellarSecretMask);
			}
			if("曼巴特调 · 24号".equals(d.autoName)) {
				com.makentmgreatagain.init.ModAchievements.markMambaDrink(player, 20L * 240L);
			}

			// 4B) 继承自原料的特殊掉落/湮灭/奇点/清除爆炸/迪伽马类星体/耐摔合金效果 + 核燃料核心起爆：直接饮用时触发
			if(d.dropMask != BrewData.DROP_NONE) {
				triggerDropBehaviors(world, player.posX, player.posY + 0.5D, player.posZ, d, player, true);
			}
			if(d.isNukeArmed()) {
				triggerNukeDetonation(world, player.posX, player.posY + 0.5D, player.posZ, d);
			}

			// 衰变倒计时酒临爆抢饮（进度 >= 65%）：压下爆炸并换来短时肾上腺爆发
			if(d.decayMaxTicks > 0 && stack.hasTagCompound()) {
				int timer = stack.stackTagCompound.getInteger("decayTimer");
				if(timer >= (int) (d.decayMaxTicks * 0.65F)) {
					player.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 20 * 25, 1));
					player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 20 * 25, 1));
					player.addExperience(40);
					player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.clutch_decay"));
				}
			}

			// 盲盒无标瓶：喝完当场揭晓真身；若抽中 S/S+ 名酒或带有陈年异变则解锁隐藏成就「盲品大师」
			if(d.blindLabel) {
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.blind.reveal",
						d.getGradeCode(), d.getDisplayName()));
				if(d.score >= 88.0F || d.cellarMutMask != 0) {
					com.makentmgreatagain.init.ModAchievements.unlock(
							player, com.makentmgreatagain.init.ModAchievements.blind_taster);
				}
			}

			// 饮用不同奇遇/翻车批次时触发专属风味台词与音效
			if("9号套餐".equals(d.autoName)) {
				world.playSoundAtEntity(player, MakeNTMGreatAgain.MODID + ":ohman", 1.0F, 1.0F);
			} else if("铀子厨特调".equals(d.autoName)) {
				world.playSoundAtEntity(player, MakeNTMGreatAgain.MODID + ":ciallo", 1.0F, 1.0F);
			} else if(d.flavorTags.contains("发酵翻车") || d.flavorTags.contains("工业垃圾")) {
				int quip = world.rand.nextInt(3);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.trash." + quip));
				world.playSoundAtEntity(player, "random.burp", 0.75F, 0.45F + world.rand.nextFloat() * 0.15F);
			} else if(d.flavorTags.contains("无心插柳")) {
				int quip = world.rand.nextInt(3);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.serendipity." + quip));
				world.playSoundAtEntity(player, "random.levelup", 0.65F, 1.15F);
			} else if(d.flavorTags.contains("醉翁之意")) {
				int quip = world.rand.nextInt(3);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.poetic." + quip));
				world.playSoundAtEntity(player, "random.orb", 0.75F, 1.05F);
			} else if(d.blendDepth >= 2 || d.score < 45.0F) {
				int quip = world.rand.nextInt(5);
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.dark." + quip));
				world.playSoundAtEntity(player, "random.burp", 0.7F, 0.55F + world.rand.nextFloat() * 0.2F);
			} else {
				world.playSoundAtEntity(player, "random.burp", 0.5F, world.rand.nextFloat() * 0.1F + 0.9F);
			}
		} else if(world.isRemote && d != null) {
			if(d.blendDepth >= 2 || d.score < 45.0F) {
				for(int i = 0; i < 14; i++) {
					world.spawnParticle(i % 2 == 0 ? "slime" : "mobSpell",
							player.posX + (world.rand.nextDouble() - 0.5D) * 0.8D,
							player.posY + 0.6D + world.rand.nextDouble() * 1.1D,
							player.posZ + (world.rand.nextDouble() - 0.5D) * 0.8D,
							0.25D, 0.65D, 0.20D);
				}
			}
			if(d.igniteBurp) {
				for(int i = 0; i < 10; i++) {
					world.spawnParticle("flame",
							player.posX + (world.rand.nextDouble() - 0.5D) * 0.5D,
							player.posY + player.getEyeHeight() - 0.2D,
							player.posZ + (world.rand.nextDouble() - 0.5D) * 0.5D,
							(world.rand.nextDouble() - 0.5D) * 0.08D, 0.04D, (world.rand.nextDouble() - 0.5D) * 0.08D);
				}
			}
			if(d.cherenkovGlow) {
				for(int i = 0; i < 12; i++) {
					world.spawnParticle("magicCrit",
							player.posX + (world.rand.nextDouble() - 0.5D) * 0.7D,
							player.posY + 0.8D + world.rand.nextDouble() * 0.8D,
							player.posZ + (world.rand.nextDouble() - 0.5D) * 0.7D,
							0.0D, 0.05D, 0.0D);
				}
			}
			if(d.hasCellarFlag(BrewData.CELLAR_BIT_SPARKLING) || d.hasCellarFlag(BrewData.CELLAR_BIT_MILESTONE_30)) {
				for(int i = 0; i < 16; i++) {
					world.spawnParticle("fireworksSpark",
							player.posX + (world.rand.nextDouble() - 0.5D) * 0.9D,
							player.posY + 0.9D + world.rand.nextDouble() * 0.9D,
							player.posZ + (world.rand.nextDouble() - 0.5D) * 0.9D,
							(world.rand.nextDouble() - 0.5D) * 0.12D, 0.08D, (world.rand.nextDouble() - 0.5D) * 0.12D);
				}
			}
		}

		// 留底续杯异变：35% 概率喝完不消耗酒瓶（服务端立即同步背包，避免客户端误显示为空瓶）
		if(!player.capabilities.isCreativeMode) {
			if(!world.isRemote && d != null && d.hasCellarMut(BrewData.MUT_FLAG_FREE_SIP) && world.rand.nextFloat() < 0.35F) {
				player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.mut.free_sip"));
				if(player instanceof EntityPlayerMP) {
					((EntityPlayerMP) player).sendContainerToPlayer(player.inventoryContainer);
				}
				return stack;
			}
			stack.stackSize--;
			ItemStack empty = createEmpty(1);
			if(stack.stackSize <= 0) {
				return empty;
			}
			if(!player.inventory.addItemStackToInventory(empty)) {
				player.dropPlayerItemWithRandomChoice(empty, false);
			}
		}
		return stack;
	}

	/** 暗窖专属饮用特效：瓶内天然起泡、30天镇窖闻香共享光环、以及 6 大隐藏秘境的独有被动/情境加成。 */
	@SuppressWarnings("unchecked")
	private static void applyCellarDrinkBonuses(World world, EntityPlayer player, BrewData d) {
		if(world == null || player == null || d == null) return;

		// 天然起泡：清脆开香槟砰声 + 额外饱食与短时轻快提速
		if(d.hasCellarFlag(BrewData.CELLAR_BIT_SPARKLING)) {
			world.playSoundAtEntity(player, "random.pop", 1.0F, 1.35F);
			world.playSoundAtEntity(player, "fireworks.launch", 0.45F, 1.6F);
			player.getFoodStats().addStats(2, 0.5F);
			player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 20 * 15, 0));
		}

		// 30 天镇窖老酒：开封闻香共享光环（周围 6 格内所有玩家/友方共享醇香回血、再生与经验）
		if(d.hasCellarFlag(BrewData.CELLAR_BIT_MILESTONE_30)) {
			AxisAlignedBB box = player.boundingBox.expand(6.0D, 3.5D, 6.0D);
			List<EntityLivingBase> allies = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			int sharedCount = 0;
			for(EntityLivingBase e : allies) {
				if(e instanceof EntityPlayer || e instanceof net.minecraft.entity.passive.EntityVillager
						|| e instanceof net.minecraft.entity.passive.EntityTameable
						|| e instanceof net.minecraft.entity.monster.EntityGolem) {
					e.heal(4.0F);
					e.addPotionEffect(new PotionEffect(Potion.regeneration.id, 20 * 15, 0));
					e.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 20 * 20, 0));
					if(e instanceof EntityPlayer && e != player) {
						((EntityPlayer) e).addExperience(20);
						sharedCount++;
					}
				}
			}
			world.playSoundAtEntity(player, "random.levelup", 0.6F, 1.25F);
			player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.cellar_share", Integer.valueOf(sharedCount + 1)));
		}

		// 隐藏地窖多特质与随机陈年异变（由 BrewDrunkHandler 事件系统独立结算）
		if(d.cellarSecretMask != 0 || d.cellarMutMask != 0) {
			BrewDrunkHandler.activateCellarBonuses(player, d);
		}
	}

	@SuppressWarnings("unchecked")
	private static void applySpecialDrinkTrait(World world, EntityPlayer player, int trait) {
		switch(trait) {
		case BrewData.TRAIT_PHASE_BLINK: {
			// 向准星前方安全闪烁 3~7 格
			Vec3 look = player.getLookVec();
			double bestX = player.posX, bestY = player.posY, bestZ = player.posZ;
			boolean moved = false;
			for(int step = 2; step <= 7; step++) {
				double tx = player.posX + look.xCoord * step;
				double ty = player.posY + look.yCoord * step;
				double tz = player.posZ + look.zCoord * step;
				int bx = MathHelper.floor_double(tx);
				int by = MathHelper.floor_double(ty);
				int bz = MathHelper.floor_double(tz);
				if(by > 1 && by < 250 && world.isAirBlock(bx, by, bz) && world.isAirBlock(bx, by + 1, bz)) {
					bestX = tx; bestY = ty; bestZ = tz;
					moved = true;
				}
			}
			if(moved) {
				player.setPositionAndUpdate(bestX, bestY, bestZ);
				player.fallDistance = 0.0F;
				world.playSoundAtEntity(player, "mob.endermen.portal", 0.9F, 1.1F);
			}
			break;
		}
		case BrewData.TRAIT_THERMAL_SHOCK: {
			// 烈焰冲击波：点燃并击退周围 4.5 格内非玩家生物
			AxisAlignedBB box = player.boundingBox.expand(4.5D, 2.5D, 4.5D);
			List<EntityLivingBase> mobs = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			for(EntityLivingBase mob : mobs) {
				if(mob == player) continue;
				mob.setFire(6);
				double dx = mob.posX - player.posX;
				double dz = mob.posZ - player.posZ;
				double len = Math.max(0.2D, Math.sqrt(dx * dx + dz * dz));
				mob.addVelocity((dx / len) * 0.65D, 0.30D, (dz / len) * 0.65D);
			}
			world.playSoundAtEntity(player, "mob.ghast.fireball", 0.7F, 1.1F);
			break;
		}
		case BrewData.TRAIT_RAD_PULSE: {
			// 切伦科夫脉冲：削弱并迟缓周围 6 格敌对生物
			AxisAlignedBB box = player.boundingBox.expand(6.0D, 3.0D, 6.0D);
			List<EntityLivingBase> mobs = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			for(EntityLivingBase mob : mobs) {
				if(mob == player) continue;
				mob.addPotionEffect(new PotionEffect(Potion.weakness.id, 20 * 10, 1));
				mob.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 20 * 8, 1));
			}
			world.playSoundAtEntity(player, "random.fizz", 0.7F, 1.5F);
			break;
		}
		case BrewData.TRAIT_IRON_STOMACH: {
			player.addPotionEffect(new PotionEffect(Potion.field_76444_x.id, 20 * 120, 1));
			break;
		}
		case BrewData.TRAIT_LUCKY_SURGE: {
			int bonusXp = 30 + world.rand.nextInt(61);
			player.addExperience(bonusXp);
			int[] surprisePool = new int[] {
					Potion.moveSpeed.id, Potion.digSpeed.id, Potion.damageBoost.id,
					Potion.jump.id, Potion.regeneration.id, Potion.resistance.id
			};
			int pid = surprisePool[world.rand.nextInt(surprisePool.length)];
			player.addPotionEffect(new PotionEffect(pid, 20 * 120, 1));
			player.addChatMessage(new ChatComponentTranslation("mnga.brew.drink.lucky_surge", Integer.valueOf(bonusXp)));
			break;
		}
		case BrewData.TRAIT_BOTANICAL_AURA: {
			int px = MathHelper.floor_double(player.posX);
			int py = MathHelper.floor_double(player.posY);
			int pz = MathHelper.floor_double(player.posZ);
			for(int dx = -2; dx <= 2; dx++) {
				for(int dz = -2; dz <= 2; dz++) {
					for(int dy = -1; dy <= 1; dy++) {
						Block b = world.getBlock(px + dx, py + dy, pz + dz);
						if(b instanceof IGrowable) {
							IGrowable g = (IGrowable) b;
							if(g.func_149851_a(world, px + dx, py + dy, pz + dz, false)) {
								g.func_149853_b(world, world.rand, px + dx, py + dy, pz + dz);
							}
						}
					}
				}
			}
			player.heal(3.0F);
			break;
		}
		case BrewData.TRAIT_MAGNET_SIPHON: {
			// 磁力虹吸：将周围 12 格内的掉落物与经验球直接拉到脚边
			AxisAlignedBB box = player.boundingBox.expand(12.0D, 6.0D, 12.0D);
			List<EntityItem> items = world.getEntitiesWithinAABB(EntityItem.class, box);
			for(EntityItem item : items) {
				if(!item.isDead) {
					item.delayBeforeCanPickup = 0;
					item.setPosition(player.posX, player.posY + 0.25D, player.posZ);
				}
			}
			List<EntityXPOrb> orbs = world.getEntitiesWithinAABB(EntityXPOrb.class, box);
			for(EntityXPOrb orb : orbs) {
				if(!orb.isDead) {
					orb.setPosition(player.posX, player.posY + 0.25D, player.posZ);
				}
			}
			world.playSoundAtEntity(player, "random.orb", 0.7F, 1.35F);
			break;
		}
		case BrewData.TRAIT_CRYO_NOVA: {
			// 极寒霜环：熄灭自身火焰并重度冻结迟缓周围 6 格敌怪
			player.extinguish();
			AxisAlignedBB box = player.boundingBox.expand(6.0D, 3.0D, 6.0D);
			List<EntityLivingBase> mobs = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			for(EntityLivingBase mob : mobs) {
				if(mob == player) continue;
				mob.extinguish();
				mob.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 20 * 12, 3));
				mob.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 20 * 12, 1));
			}
			world.playSoundAtEntity(player, "dig.glass", 0.7F, 1.4F);
			break;
		}
		case BrewData.TRAIT_BERSERK_RUSH: {
			// 狂暴沸血：血量充裕时微损 2 点生命换取短时爆发级三阶力量与加速
			if(player.getHealth() > 6.0F) {
				player.setHealth(player.getHealth() - 2.0F);
			}
			player.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 20 * 45, 2));
			player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 20 * 45, 1));
			player.addPotionEffect(new PotionEffect(Potion.digSpeed.id, 20 * 45, 1));
			world.playSoundAtEntity(player, "mob.enderdragon.growl", 0.45F, 1.35F);
			break;
		}
		case BrewData.TRAIT_PHANTOM_STEP: {
			// 幽影潜行：短时隐身 + 迅捷 + 跳跃，便于快速脱战或潜入
			player.addPotionEffect(new PotionEffect(Potion.invisibility.id, 20 * 35, 0));
			player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 20 * 35, 1));
			player.addPotionEffect(new PotionEffect(Potion.jump.id, 20 * 35, 1));
			world.playSoundAtEntity(player, "mob.endermen.portal", 0.55F, 1.45F);
			break;
		}
		case BrewData.TRAIT_ARC_DISCHARGE: {
			// 带电弧光：向周围 5 格敌怪放出低压电弧麻痹并短时提速
			AxisAlignedBB box = player.boundingBox.expand(5.0D, 2.5D, 5.0D);
			List<EntityLivingBase> mobs = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
			for(EntityLivingBase mob : mobs) {
				if(mob == player) continue;
				mob.attackEntityFrom(DamageSource.magic, 3.5F);
				mob.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 20 * 5, 1));
			}
			player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 20 * 10, 1));
			world.playSoundAtEntity(player, "random.fizz", 0.75F, 1.6F);
			break;
		}
		default:
			break;
		}
	}
}
