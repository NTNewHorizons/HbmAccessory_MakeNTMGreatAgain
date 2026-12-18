package com.makentmgreatagain.forgesword;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.lwjgl.input.Keyboard;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.AlloyProfile;
import com.makentmgreatagain.forgesword.ForgeMaterialRegistry.DamageAffinity;
import com.makentmgreatagain.forgesword.ForgeTraitSystem.AlloySynergy;
import com.makentmgreatagain.forgesword.ForgeTraitSystem.BalanceProfile;
import com.makentmgreatagain.forgesword.ForgeTraitSystem.EvaluationResult;
import com.makentmgreatagain.forgesword.ForgeTraitSystem.MaterialTrait;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * 高度自定义锻造剑（2D 多层染色渲染：Pass 0 托手、Pass 1 把手、Pass 2 剑刃、Pass 3 护手、Pass 4 高温/淬火叠层）。
 * <ul>
 *   <li>State 0 = {@link #STATE_RAW_BLANK}（未煅烧生剑胚，不可正常战斗）</li>
 *   <li>State 1 = {@link #STATE_FORGED}（锻打成型 / 自然风冷可用，也可复温进行可选流体淬火）</li>
 *   <li>State 2 = {@link #STATE_QUENCHED}（已完成流体淬火）</li>
 * </ul>
 */
public class ItemCustomForgeSword extends ItemSword {

	public static final String NBT_ROOT = "ForgeSword";

	public static final int STATE_RAW_BLANK = 0;
	public static final int STATE_FORGED    = 1;
	public static final int STATE_QUENCHED  = 2;

	private static final UUID MOVE_SPEED_UUID = UUID.fromString("9E4B1D70-4A31-4E5A-9C2F-1A0B2C3D4E5F");

	public enum HeatTreatment {
		NONE("none"),
		OIL_TEMPER("oil_temper"),
		CRYO_TREAT("cryo_treat");

		public final String id;

		HeatTreatment(String id) {
			this.id = id;
		}

		public static HeatTreatment byId(String id) {
			if(id == null || id.isEmpty()) return NONE;
			for(HeatTreatment ht : values()) {
				if(ht.id.equals(id)) return ht;
			}
			return NONE;
		}

		public String getNameKey() {
			return "mnga.forgesword.heattreat." + this.id;
		}
	}
	/** 数值/危害缓存版本号：用于自动升级旧存档里已锻造剑的耐久上限与危害词条缓存 */
	private static final int STAT_VERSION   = 2;

	public static final float AMBIENT_TEMP_C = 20.0F;
	/** 离开电弧炉后的自然冷却系数（每秒按指数趋近 20°C，高温约 45~65 秒仍保持塑性） */
	private static final double COOLING_LAMBDA_PER_SEC = 0.0055D;

	@SideOnly(Side.CLIENT)
	private IIcon[] partIcons;
	@SideOnly(Side.CLIENT)
	private IIcon emptyIcon;
	@SideOnly(Side.CLIENT)
	private IIcon hotOverlayIcon;
	@SideOnly(Side.CLIENT)
	private IIcon quenchOverlayIcon;

	public static final class ComputedStats {
		public int state;
		public SwordPartType pommel;
		public SwordPartType grip;
		public SwordPartType blade;
		public SwordPartType guard; // may be null
		public int pommelRgb, gripRgb, bladeRgb, guardRgb;
		public float maxTempC;
		public int reqAnvilTier;
		public int forgeHits;
		public int forgeMaxHits;
		public float qualityMult; // 0.85..1.35 (hidden forging quality)
		public QuenchFluidType quench;
		public float attackDamage;
		public float attackSpeedBonus;
		public float armorPierce;
		public float toughness;
		public float stability;
		public int maxDurability;
		public DamageAffinity affinity;
		public float affinityPower;
		public float guardDefenseDR;
		// 继承自原料的非破坏性 HBM 危害
		public float hazRad;
		public float hazDigamma;
		public float hazHot;
		public float hazBlinding;
		// 地形破坏类危害安全转化后的战斗属性
		public float hazDestructive;
		public float convertedPierceBonus;
		public float convertedTrueDmgRatio;
		public float convertedBurstMult = 1.0F;
		public BalanceProfile balance;
		public float frontRatio;
		public HeatTreatment heatTreatment;
		public EnumSet<MaterialTrait> traits;
		public EnumSet<AlloySynergy> synergies;
		public float moveSpeedBonus;
		public float critDamageBonus;
		public boolean clayCoated;
		public boolean clayQuenched;
		public boolean masterwork;
	}

	/** 单锤锻打结果（用于驱动分级锻造砧的温区音画反馈与大师锻造判定）。 */
	public static final class StrikeResult {
		public final boolean finished;
		/** 2 = 极佳塑性温区(完美一锤), 1 = 标准塑性温区, 0 = 濒冷警告温区 */
		public final int grade;
		public final float tempRatio;
		public final boolean masterwork;

		public StrikeResult(boolean finished, int grade, float tempRatio, boolean masterwork) {
			this.finished = finished;
			this.grade = grade;
			this.tempRatio = tempRatio;
			this.masterwork = masterwork;
		}
	}

	public ItemCustomForgeSword() {
		super(ToolMaterial.IRON);
		this.setUnlocalizedName("custom_forge_sword");
		this.setMaxStackSize(1);
		this.setMaxDamage(500);
		this.setFull3D();
		this.setCreativeTab(ModCreativeTabs.TAB_GEAR);
	}

	// =========================================================================
	// NBT Assembly & State Helpers
	// =========================================================================

	public static NBTTagCompound getData(ItemStack stack) {
		if(stack == null || !stack.hasTagCompound() || !stack.getTagCompound().hasKey(NBT_ROOT)) {
			return null;
		}
		return stack.getTagCompound().getCompoundTag(NBT_ROOT);
	}

	public static NBTTagCompound getOrCreateData(ItemStack stack) {
		if(!stack.hasTagCompound()) {
			stack.setTagCompound(new NBTTagCompound());
		}
		NBTTagCompound root = stack.getTagCompound();
		if(!root.hasKey(NBT_ROOT)) {
			root.setTag(NBT_ROOT, new NBTTagCompound());
		}
		return root.getCompoundTag(NBT_ROOT);
	}

	/** 从 1 剑刃 + 1 把手 + 1 托手 + 可选 1 护手拼装为未煅烧生剑胚。 */
	public static ItemStack assembleBlank(ItemStack bladeStack, ItemStack gripStack,
			ItemStack pommelStack, ItemStack guardStack) {
		SwordPartType bladeT = ItemSwordPart.getPartType(bladeStack);
		SwordPartType gripT = ItemSwordPart.getPartType(gripStack);
		SwordPartType pommelT = ItemSwordPart.getPartType(pommelStack);
		SwordPartType guardT = (guardStack != null) ? ItemSwordPart.getPartType(guardStack) : null;

		if(bladeT == null || bladeT.category != SwordPartType.SlotCategory.BLADE) return null;
		if(gripT == null || gripT.category != SwordPartType.SlotCategory.GRIP) return null;
		if(pommelT == null || pommelT.category != SwordPartType.SlotCategory.POMMEL) return null;
		if(guardStack != null && (guardT == null || guardT.category != SwordPartType.SlotCategory.GUARD)) return null;

		ItemStack sword = new ItemStack(ForgeSwordItems.custom_forge_sword, 1);
		NBTTagCompound data = getOrCreateData(sword);
		data.setInteger("State", STATE_RAW_BLANK);

		NBTTagCompound bladeAlloy = copyAlloyOrDefault(bladeStack);
		NBTTagCompound gripAlloy = copyAlloyOrDefault(gripStack);
		NBTTagCompound pommelAlloy = copyAlloyOrDefault(pommelStack);
		NBTTagCompound guardAlloy = (guardStack != null) ? copyAlloyOrDefault(guardStack) : null;

		AlloyProfile bp = ForgeMaterialRegistry.computeProfile(bladeAlloy);
		AlloyProfile gp = ForgeMaterialRegistry.computeProfile(gripAlloy);
		AlloyProfile pp = ForgeMaterialRegistry.computeProfile(pommelAlloy);
		AlloyProfile gdp = (guardAlloy != null) ? ForgeMaterialRegistry.computeProfile(guardAlloy) : null;

		data.setInteger("BladeId", bladeT.meta);
		data.setInteger("GripId", gripT.meta);
		data.setInteger("PommelId", pommelT.meta);
		data.setInteger("GuardId", guardT != null ? guardT.meta : -1);

		data.setTag("BladeAlloy", bladeAlloy);
		data.setTag("GripAlloy", gripAlloy);
		data.setTag("PommelAlloy", pommelAlloy);
		if(guardAlloy != null) {
			data.setTag("GuardAlloy", guardAlloy);
		}

		data.setInteger("BladeRGB", bp.rgb);
		data.setInteger("GripRGB", gp.rgb);
		data.setInteger("PommelRGB", pp.rgb);
		data.setInteger("GuardRGB", gdp != null ? gdp.rgb : 0xFFFFFF);

		// 综合上限温度：以剑刃为核心（65%），其余部件共同影响（35%），保证混材结构有真实热约束
		float compositeMaxTemp;
		if(gdp != null) {
			compositeMaxTemp = bp.maxTempC * 0.60F + gp.maxTempC * 0.14F + pp.maxTempC * 0.11F + gdp.maxTempC * 0.15F;
		} else {
			compositeMaxTemp = bp.maxTempC * 0.68F + gp.maxTempC * 0.18F + pp.maxTempC * 0.14F;
		}
		int maxTier = Math.max(bp.reqAnvilTier, Math.max(gp.reqAnvilTier, pp.reqAnvilTier));
		if(gdp != null && gdp.reqAnvilTier > maxTier) maxTier = gdp.reqAnvilTier;

		data.setFloat("MaxTempC", compositeMaxTemp);
		data.setFloat("TempC", AMBIENT_TEMP_C);
		data.setLong("LastTempTick", 0L);
		data.setInteger("ReqTier", maxTier);
		data.setInteger("ForgeHits", 0);
		data.setInteger("ForgeMaxHits", bladeT.getRecommendedForgeHits());
		data.setFloat("QualitySum", 0.0F);
		data.setFloat("QualityMult", 1.0F);
		data.setString("Quench", QuenchFluidType.NONE.id);
		data.setInteger("MaxDurability", 200);
		data.setInteger("StatVer", STAT_VERSION);
		writeCombinedHazards(data, bp, gp, pp, gdp);
		return sword;
	}

	private static float computeShieldFraction(AlloyProfile p) {
		if(p == null || p.totalCount <= 0 || p.composition == null) return 0.0F;
		int shielded = 0;
		for(java.util.Map.Entry<String, Integer> e : p.composition.entrySet()) {
			String k = e.getKey();
			if("lead".equals(k) || "bismuth".equals(k) || "threx".equals(k)
					|| "combine_steel".equals(k) || "tungsten".equals(k) || "tungsten_carbide".equals(k)) {
				shielded += e.getValue().intValue();
			}
		}
		return (float) shielded / (float) Math.max(1, p.totalCount);
	}

	private static void writeCombinedHazards(NBTTagCompound data, AlloyProfile bp, AlloyProfile gp,
			AlloyProfile pp, AlloyProfile gdp) {
		float wb = (gdp != null) ? 0.60F : 0.68F;
		float wg = (gdp != null) ? 0.14F : 0.18F;
		float wp = (gdp != null) ? 0.11F : 0.14F;
		float wgd = (gdp != null) ? 0.15F : 0.0F;

		float rad = bp.hazRad * wb + gp.hazRad * wg + pp.hazRad * wp + (gdp != null ? gdp.hazRad * wgd : 0.0F);
		float dig = bp.hazDigamma * wb + gp.hazDigamma * wg + pp.hazDigamma * wp + (gdp != null ? gdp.hazDigamma * wgd : 0.0F);
		float hot = Math.max(bp.hazHot * 0.85F,
				bp.hazHot * wb + gp.hazHot * wg + pp.hazHot * wp + (gdp != null ? gdp.hazHot * wgd : 0.0F));
		float bli = bp.hazBlinding * wb + gp.hazBlinding * wg + pp.hazBlinding * wp + (gdp != null ? gdp.hazBlinding * wgd : 0.0F);
		float des = bp.hazDestructive * wb + gp.hazDestructive * wg + pp.hazDestructive * wp + (gdp != null ? gdp.hazDestructive * wgd : 0.0F);

		float shield = computeShieldFraction(gp) * 0.16F + computeShieldFraction(pp) * 0.10F
				+ (gdp != null ? computeShieldFraction(gdp) * 0.18F : 0.0F);
		shield = Math.max(0.0F, Math.min(0.40F, shield));

		data.setBoolean("HazTracked", true);
		data.setFloat(HazardTransformerForgeSword.NBT_HAZ_RAD, Math.max(0.0F, rad));
		data.setFloat(HazardTransformerForgeSword.NBT_HAZ_DIGAMMA, Math.max(0.0F, dig));
		data.setFloat(HazardTransformerForgeSword.NBT_HAZ_HOT, Math.max(0.0F, hot));
		data.setFloat(HazardTransformerForgeSword.NBT_HAZ_BLINDING, Math.max(0.0F, bli));
		data.setFloat(HazardTransformerForgeSword.NBT_HAZ_DESTRUCTIVE, Math.max(0.0F, des));
		data.setFloat("CarrierRadShield", shield);
	}

	private static NBTTagCompound copyAlloyOrDefault(ItemStack part) {
		NBTTagCompound a = ItemSwordPart.getAlloyTag(part);
		if(a != null) return (NBTTagCompound) a.copy();
		ItemStack sample = ItemAlloyBillet.createSampleBillet("steel", 4);
		return (NBTTagCompound) ItemAlloyBillet.getAlloyTag(sample).copy();
	}

	public static int getState(ItemStack stack) {
		NBTTagCompound data = getData(stack);
		return data != null ? data.getInteger("State") : STATE_RAW_BLANK;
	}

	public static float getMaxTempC(ItemStack stack) {
		NBTTagCompound data = getData(stack);
		if(data != null && data.hasKey("MaxTempC")) {
			return Math.max(400.0F, data.getFloat("MaxTempC"));
		}
		return 1400.0F;
	}

	public static int getReqAnvilTier(ItemStack stack) {
		NBTTagCompound data = getData(stack);
		return data != null ? Math.max(1, Math.min(6, data.getInteger("ReqTier"))) : 1;
	}

	/** 塑性可锻打下限温度（不展示给玩家，按上限温度 48% 最低 350°C 判定）。 */
	public static float getPlasticThresholdC(ItemStack stack) {
		return Math.max(350.0F, getMaxTempC(stack) * 0.48F);
	}

	/** 根据保存的温度、时间戳与当前世界时间计算实时自然降温结果（供淬火落地与界面实时计算共用）。 */
	public static float computeCooledTempC(float savedTempC, long lastTempTick, World world) {
		if(savedTempC <= AMBIENT_TEMP_C + 0.05F) return AMBIENT_TEMP_C;
		if(world == null || lastTempTick <= 0L) return savedTempC;
		long dt = world.getTotalWorldTime() - lastTempTick;
		if(dt <= 0L) return savedTempC;
		double elapsedSec = dt / 20.0D;
		double cooled = AMBIENT_TEMP_C + (savedTempC - AMBIENT_TEMP_C) * Math.exp(-COOLING_LAMBDA_PER_SEC * elapsedSec);
		if(cooled < AMBIENT_TEMP_C + 0.5D) return AMBIENT_TEMP_C;
		return (float) cooled;
	}

	/** 读取当前实时温度（按世界时间差自然衰减回 20°C）。 */
	public static float getCurrentTempC(ItemStack stack, World world) {
		NBTTagCompound data = getData(stack);
		if(data == null) return AMBIENT_TEMP_C;
		float saved = data.hasKey("TempC") ? data.getFloat("TempC") : AMBIENT_TEMP_C;
		return computeCooledTempC(saved, data.getLong("LastTempTick"), world);
	}

	public static void setCurrentTempC(ItemStack stack, float tempC, World world) {
		NBTTagCompound data = getOrCreateData(stack);
		float clamped = Math.max(AMBIENT_TEMP_C, tempC);
		data.setFloat("TempC", clamped);
		if(world != null) {
			data.setLong("LastTempTick", world.getTotalWorldTime());
		}
	}

	/** 是否可放入电弧炉加热（生剑胚需加热锻打；已锻或未做二次热处理的淬火剑也可复温）。 */
	public static boolean isHeatable(ItemStack stack) {
		if(stack == null || !(stack.getItem() instanceof ItemCustomForgeSword)) return false;
		int st = getState(stack);
		if(st == STATE_RAW_BLANK || st == STATE_FORGED) return true;
		return st == STATE_QUENCHED && getHeatTreatment(stack) == HeatTreatment.NONE;
	}

	public static HeatTreatment getHeatTreatment(ItemStack stack) {
		NBTTagCompound data = getData(stack);
		return data != null ? HeatTreatment.byId(data.getString("HeatTreat")) : HeatTreatment.NONE;
	}

	public static void applyHeatTreatment(ItemStack stack, HeatTreatment ht) {
		NBTTagCompound data = getOrCreateData(stack);
		data.setString("HeatTreat", (ht != null ? ht : HeatTreatment.NONE).id);
		data.setFloat("TempC", AMBIENT_TEMP_C);
		recomputeAndCacheDurability(stack);
	}

	public static boolean isClayCoated(ItemStack stack) {
		NBTTagCompound data = getData(stack);
		return data != null && data.getBoolean("ClayCoated");
	}

	public static void setClayCoated(ItemStack stack, boolean coated) {
		NBTTagCompound data = getOrCreateData(stack);
		data.setBoolean("ClayCoated", coated);
	}

	public static boolean isClayQuenched(ItemStack stack) {
		NBTTagCompound data = getData(stack);
		return data != null && data.getBoolean("ClayQuenched");
	}

	public static boolean isMasterwork(ItemStack stack) {
		NBTTagCompound data = getData(stack);
		return data != null && data.getBoolean("Masterwork");
	}

	/** 统一计算含合金协同与覆土烧刃减免后的最终淬裂报废率。 */
	public static float computeEffectiveCrackChance(ItemStack stack, QuenchFluidType fluid, float entryTemp) {
		if(stack == null || fluid == null || fluid == QuenchFluidType.NONE) return 0.0F;
		ComputedStats st = computeStats(stack);
		float crackChance = fluid.computeCrackChance(entryTemp, st.maxTempC, st.toughness, st.stability);
		if(st.synergies.contains(AlloySynergy.THERMAL_SHOCK_ALLOY)) {
			crackChance *= 0.70F;
		}
		if(st.synergies.contains(AlloySynergy.LOW_MELT_TEMPER)) {
			crackChance *= 0.65F;
		}
		if(isClayCoated(stack) || isClayQuenched(stack)) {
			crackChance *= 0.45F;
		}
		return Math.max(0.0F, Math.min(0.95F, crackChance));
	}

	/**
	 * 在锻造砧上对已成型/已淬火成品剑进行单部件无损替换，返回被拆下的旧部件（若原护手槽为空则返回 null）。
	 * 保留原有锻造品质、淬火、二次热处理、覆土烧刃与剩余耐久比例。
	 */
	public static ItemStack replacePart(ItemStack sword, ItemStack newPart) {
		if(sword == null || !(sword.getItem() instanceof ItemCustomForgeSword) || newPart == null) return null;
		SwordPartType newType = ItemSwordPart.getPartType(newPart);
		if(newType == null) return null;

		NBTTagCompound data = getOrCreateData(sword);
		int oldMaxDur = Math.max(1, getMaxDamageValue(sword));
		int curDmg = Math.max(0, sword.getItemDamage());
		// 精确追踪磨损比例，避免高耐久换低耐久再换回时因四舍五入归零白嫖修复
		double dmgRatio;
		if(curDmg <= 0) {
			dmgRatio = 0.0D;
			data.removeTag("WearRatio");
			data.removeTag("WearSyncDmg");
		} else {
			double rawRatio = Math.min(1.0D, (double) curDmg / (double) oldMaxDur);
			if(data.hasKey("WearRatio") && data.hasKey("WearSyncDmg")) {
				double savedRatio = Math.max(0.0D, Math.min(1.0D, data.getDouble("WearRatio")));
				int syncDmg = data.getInteger("WearSyncDmg");
				if(curDmg == syncDmg) {
					dmgRatio = savedRatio;
				} else if(curDmg > syncDmg) {
					double deltaRatio = (double) (curDmg - syncDmg) / (double) oldMaxDur;
					dmgRatio = Math.min(1.0D, savedRatio + deltaRatio);
				} else {
					dmgRatio = rawRatio;
				}
			} else {
				dmgRatio = rawRatio;
			}
		}

		ItemStack oldPartOut = null;
		NBTTagCompound newAlloy = copyAlloyOrDefault(newPart);
		AlloyProfile newProf = ForgeMaterialRegistry.computeProfile(newAlloy);

		switch(newType.category) {
		case BLADE: {
			SwordPartType oldT = SwordPartType.byMeta(data.getInteger("BladeId"));
			NBTTagCompound oldAlloy = data.hasKey("BladeAlloy") ? (NBTTagCompound) data.getCompoundTag("BladeAlloy").copy() : null;
			oldPartOut = buildPartStack(oldT, oldAlloy);
			data.setInteger("BladeId", newType.meta);
			data.setTag("BladeAlloy", newAlloy);
			data.setInteger("BladeRGB", newProf.rgb);
			break;
		}
		case GRIP: {
			SwordPartType oldT = SwordPartType.byMeta(data.getInteger("GripId"));
			NBTTagCompound oldAlloy = data.hasKey("GripAlloy") ? (NBTTagCompound) data.getCompoundTag("GripAlloy").copy() : null;
			oldPartOut = buildPartStack(oldT, oldAlloy);
			data.setInteger("GripId", newType.meta);
			data.setTag("GripAlloy", newAlloy);
			data.setInteger("GripRGB", newProf.rgb);
			break;
		}
		case POMMEL: {
			SwordPartType oldT = SwordPartType.byMeta(data.getInteger("PommelId"));
			NBTTagCompound oldAlloy = data.hasKey("PommelAlloy") ? (NBTTagCompound) data.getCompoundTag("PommelAlloy").copy() : null;
			oldPartOut = buildPartStack(oldT, oldAlloy);
			data.setInteger("PommelId", newType.meta);
			data.setTag("PommelAlloy", newAlloy);
			data.setInteger("PommelRGB", newProf.rgb);
			break;
		}
		case GUARD: {
			int oldGuardId = data.hasKey("GuardId") ? data.getInteger("GuardId") : -1;
			if(oldGuardId >= 0) {
				SwordPartType oldT = SwordPartType.byMeta(oldGuardId);
				NBTTagCompound oldAlloy = data.hasKey("GuardAlloy") ? (NBTTagCompound) data.getCompoundTag("GuardAlloy").copy() : null;
				oldPartOut = buildPartStack(oldT, oldAlloy);
			}
			data.setInteger("GuardId", newType.meta);
			data.setTag("GuardAlloy", newAlloy);
			data.setInteger("GuardRGB", newProf.rgb);
			break;
		}
		}

		// 重算综合上限温度、铁砧阶数、耐久与危害
		AlloyProfile bp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("BladeAlloy"));
		AlloyProfile gp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("GripAlloy"));
		AlloyProfile pp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("PommelAlloy"));
		boolean hasGuard = data.hasKey("GuardId") && data.getInteger("GuardId") >= 0 && data.hasKey("GuardAlloy");
		AlloyProfile gdp = hasGuard ? ForgeMaterialRegistry.computeProfile(data.getCompoundTag("GuardAlloy")) : null;

		float compositeMaxTemp = (gdp != null)
				? (bp.maxTempC * 0.60F + gp.maxTempC * 0.14F + pp.maxTempC * 0.11F + gdp.maxTempC * 0.15F)
				: (bp.maxTempC * 0.68F + gp.maxTempC * 0.18F + pp.maxTempC * 0.14F);
		int maxTier = Math.max(bp.reqAnvilTier, Math.max(gp.reqAnvilTier, pp.reqAnvilTier));
		if(gdp != null && gdp.reqAnvilTier > maxTier) maxTier = gdp.reqAnvilTier;

		data.setFloat("MaxTempC", compositeMaxTemp);
		data.setInteger("ReqTier", maxTier);
		recomputeAndCacheDurability(sword);

		int newMaxDur = Math.max(1, getMaxDamageValue(sword));
		if(dmgRatio <= 0.0D) {
			sword.setItemDamage(0);
			data.removeTag("WearRatio");
			data.removeTag("WearSyncDmg");
		} else {
			int newDmg = (int) Math.ceil(dmgRatio * (double) newMaxDur - 1e-9D);
			newDmg = Math.max(1, Math.min(newMaxDur - 1, newDmg));
			sword.setItemDamage(newDmg);
			data.setDouble("WearRatio", dmgRatio);
			data.setInteger("WearSyncDmg", newDmg);
		}
		return oldPartOut;
	}

	private static ItemStack buildPartStack(SwordPartType type, NBTTagCompound alloyTag) {
		if(type == null || ForgeSwordItems.sword_part == null) return null;
		ItemStack st = new ItemStack(ForgeSwordItems.sword_part, 1, type.meta);
		NBTTagCompound root = new NBTTagCompound();
		if(alloyTag != null) {
			root.setTag(ItemAlloyBillet.NBT_ALLOY, alloyTag);
		} else {
			ItemStack sample = ItemAlloyBillet.createSampleBillet("steel", 4);
			root.setTag(ItemAlloyBillet.NBT_ALLOY, ItemAlloyBillet.getAlloyTag(sample).copy());
		}
		st.setTagCompound(root);
		return st;
	}

	private static int getMaxDamageValue(ItemStack sword) {
		NBTTagCompound data = getData(sword);
		if(data != null && data.hasKey("MaxDurability")) {
			return Math.max(100, data.getInteger("MaxDurability"));
		}
		return Math.max(100, computeStats(sword).maxDurability);
	}

	/**
	 * 在锻造砧上使用合金坯料复锻修复受损成品剑（同料重合度越高修复比例越大：25% ~ 75% 最大耐久），返回实际修复点数。
	 */
	public static int repairWithBillet(ItemStack sword, ItemStack billet) {
		if(sword == null || billet == null || sword.getItemDamage() <= 0) return 0;
		NBTTagCompound data = getData(sword);
		NBTTagCompound billetAlloy = ItemAlloyBillet.getAlloyTag(billet);
		if(data == null || billetAlloy == null) return 0;

		AlloyProfile bladeProf = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("BladeAlloy"));
		AlloyProfile billetProf = ForgeMaterialRegistry.computeProfile(billetAlloy);

		float overlap = 0.0F;
		if(bladeProf.composition != null && billetProf.composition != null
				&& bladeProf.totalCount > 0 && billetProf.totalCount > 0) {
			for(java.util.Map.Entry<String, Integer> e : bladeProf.composition.entrySet()) {
				Integer bCnt = billetProf.composition.get(e.getKey());
				if(bCnt != null && bCnt.intValue() > 0) {
					float shareA = (float) e.getValue().intValue() / (float) bladeProf.totalCount;
					float shareB = (float) bCnt.intValue() / (float) billetProf.totalCount;
					overlap += Math.min(shareA, shareB);
				}
			}
		}
		overlap = Math.max(0.0F, Math.min(1.0F, overlap));
		float repairFrac = 0.25F + 0.50F * overlap;
		int maxDur = getMaxDamageValue(sword);
		int curDmg = sword.getItemDamage();
		int heal = Math.min(curDmg, Math.max(25, Math.round(maxDur * repairFrac)));
		sword.setItemDamage(Math.max(0, curDmg - heal));
		data.removeTag("WearRatio");
		data.removeTag("WearSyncDmg");
		return heal;
	}

	/** 获取在指定阶数锻造砧上的实际所需总锤击数（每高出 2 阶减少 1 锤，保底 5 锤）。 */
	public static int getEffectiveForgeMaxHits(ItemStack stack, int anvilTier) {
		NBTTagCompound data = getData(stack);
		int baseMaxHits = (data != null) ? Math.max(6, data.getInteger("ForgeMaxHits")) : 10;
		int tierDiff = Math.max(0, anvilTier - getReqAnvilTier(stack));
		return Math.max(5, baseMaxHits - (tierDiff / 2));
	}

	/** 推进一次分级铁砧锤击锻打，返回是否刚好完成 100%。 */
	public static boolean applyHammerStrike(ItemStack stack, World world) {
		return applyHammerStrike(stack, world, getReqAnvilTier(stack));
	}

	/** 推进一次分级铁砧锤击锻打（含 6 阶锻造砧超阶红利），返回是否刚好完成 100%。 */
	public static boolean applyHammerStrike(ItemStack stack, World world, int anvilTier) {
		return applyHammerStrikeEx(stack, world, anvilTier).finished;
	}

	/** 推进一次分级铁砧锤击锻打并返回温区评级（完美/标准/濒冷）与大师锻造判定。 */
	public static StrikeResult applyHammerStrikeEx(ItemStack stack, World world, int anvilTier) {
		NBTTagCompound data = getOrCreateData(stack);
		float temp = getCurrentTempC(stack, world);
		float maxTemp = getMaxTempC(stack);
		float plastic = getPlasticThresholdC(stack);

		int tierDiff = Math.max(0, anvilTier - getReqAnvilTier(stack));
		float maxQCap = Math.min(1.50F, 1.35F + 0.03F * tierDiff);

		// 本锤品质评分：越贴近上限温度而不超温，隐藏锻打品质越高（0.85..maxQCap）
		float ratio = (temp - plastic) / Math.max(1.0F, (maxTemp - plastic));
		ratio = Math.max(0.0F, Math.min(1.0F, ratio));
		int grade = (ratio >= 0.78F) ? 2 : (ratio >= 0.35F ? 1 : 0);
		float hitQuality = 0.85F + (maxQCap - 0.85F) * (float) Math.pow(ratio, 1.35D);

		int hits = data.getInteger("ForgeHits") + 1;
		int maxHits = getEffectiveForgeMaxHits(stack, anvilTier);
		float qSum = data.getFloat("QualitySum") + hitQuality;
		data.setInteger("ForgeHits", Math.min(hits, maxHits));
		data.setFloat("QualitySum", qSum);

		// 超阶红利：每高 1 阶导热降温更慢
		float coolPerHit = 18.0F * Math.max(0.45F, 1.0F - 0.12F * tierDiff);
		setCurrentTempC(stack, Math.max(AMBIENT_TEMP_C, temp - coolPerHit), world);

		if(hits >= maxHits) {
			float avgQ = Math.max(0.85F, Math.min(maxQCap, qSum / Math.max(1, hits)));
			boolean masterwork = avgQ >= 1.28F;
			data.setFloat("QualityMult", avgQ);
			data.setBoolean("Masterwork", masterwork);
			data.setInteger("State", STATE_FORGED);
			recomputeAndCacheDurability(stack);
			return new StrikeResult(true, grade, ratio, masterwork);
		}
		return new StrikeResult(false, grade, ratio, false);
	}

	public static boolean applyQuench(ItemStack stack, QuenchFluidType fluid, World world, java.util.Random rand) {
		return applyQuench(stack, fluid, fluid != null ? fluid.glowRgb : 0xFFFFFF, world, rand);
	}

	/** 执行流体淬火；返回 true 表示成功淬火，false 表示淬裂报废！ */
	public static boolean applyQuench(ItemStack stack, QuenchFluidType fluid, int quenchColor, World world, java.util.Random rand) {
		if(stack == null || fluid == null || fluid == QuenchFluidType.NONE) return true;
		float temp = getCurrentTempC(stack, world);
		float crackChance = computeEffectiveCrackChance(stack, fluid, temp);
		if(rand != null && rand.nextFloat() < crackChance) {
			return false;
		}
		NBTTagCompound data = getOrCreateData(stack);
		data.setString("Quench", fluid.id);
		data.setInteger("QuenchColor", quenchColor);
		data.setInteger("State", STATE_QUENCHED);
		if(data.getBoolean("ClayCoated")) {
			data.setBoolean("ClayCoated", false);
			data.setBoolean("ClayQuenched", true);
		}
		setCurrentTempC(stack, AMBIENT_TEMP_C, world);
		recomputeAndCacheDurability(stack);
		return true;
	}

	public static void applyQuenchPreview(ItemStack stack, QuenchFluidType fluid) {
		applyQuenchPreview(stack, fluid, fluid != null ? fluid.glowRgb : 0xFFFFFF);
	}

	/** 预览/直接写淬火状态（用于工作台预览展示，淬裂掷骰由 ItemCraftedEvent 落地）。 */
	public static void applyQuenchPreview(ItemStack stack, QuenchFluidType fluid, int quenchColor) {
		NBTTagCompound data = getOrCreateData(stack);
		data.setString("Quench", fluid.id);
		data.setInteger("QuenchColor", quenchColor);
		data.setInteger("State", STATE_QUENCHED);
		if(data.getBoolean("ClayCoated")) {
			data.setBoolean("ClayCoated", false);
			data.setBoolean("ClayQuenched", true);
		}
		data.setFloat("TempC", AMBIENT_TEMP_C);
		recomputeAndCacheDurability(stack);
	}

	public static void recomputeAndCacheDurability(ItemStack stack) {
		ComputedStats st = computeStats(stack);
		NBTTagCompound data = getOrCreateData(stack);
		data.setInteger("MaxDurability", Math.max(100, st.maxDurability));
		data.setInteger("StatVer", STAT_VERSION);
		AlloyProfile bp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("BladeAlloy"));
		AlloyProfile gp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("GripAlloy"));
		AlloyProfile pp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("PommelAlloy"));
		AlloyProfile gdp = (data.hasKey("GuardAlloy"))
				? ForgeMaterialRegistry.computeProfile(data.getCompoundTag("GuardAlloy")) : null;
		writeCombinedHazards(data, bp, gp, pp, gdp);
	}

	/** 计算整把剑的综合战斗与工程面板。 */
	public static ComputedStats computeStats(ItemStack stack) {
		ComputedStats out = new ComputedStats();
		NBTTagCompound data = getData(stack);
		if(data == null) {
			out.state = STATE_RAW_BLANK;
			out.pommel = SwordPartType.POMMEL_PLAIN;
			out.grip = SwordPartType.GRIP_STANDARD;
			out.blade = SwordPartType.BLADE_VANILLA;
			out.guard = SwordPartType.GUARD_STRAIGHT;
			out.pommelRgb = 0x9AA2AE;
			out.gripRgb = 0x8A6648;
			out.bladeRgb = 0xC8D0DC;
			out.guardRgb = 0xC2A258;
			out.maxTempC = 1480.0F;
			out.reqAnvilTier = 2;
			out.forgeMaxHits = 10;
			out.qualityMult = 1.0F;
			out.quench = QuenchFluidType.NONE;
			out.attackDamage = 2.0F;
			out.toughness = 1.0F;
			out.stability = 1.0F;
			out.maxDurability = 200;
			out.affinity = DamageAffinity.PHYSICAL;
			out.balance = BalanceProfile.BALANCED;
			out.frontRatio = 0.50F;
			out.heatTreatment = HeatTreatment.NONE;
			out.traits = EnumSet.noneOf(MaterialTrait.class);
			out.synergies = EnumSet.noneOf(AlloySynergy.class);
			return out;
		}

		out.state = data.getInteger("State");
		out.pommel = SwordPartType.byMeta(data.getInteger("PommelId"));
		out.grip = SwordPartType.byMeta(data.getInteger("GripId"));
		out.blade = SwordPartType.byMeta(data.getInteger("BladeId"));
		int gId = data.hasKey("GuardId") ? data.getInteger("GuardId") : -1;
		out.guard = (gId >= 0) ? SwordPartType.byMeta(gId) : null;

		out.pommelRgb = data.hasKey("PommelRGB") ? data.getInteger("PommelRGB") : 0xB8C0CA;
		out.gripRgb = data.hasKey("GripRGB") ? data.getInteger("GripRGB") : 0x9A7A58;
		out.bladeRgb = data.hasKey("BladeRGB") ? data.getInteger("BladeRGB") : 0xCCD4E0;
		out.guardRgb = data.hasKey("GuardRGB") ? data.getInteger("GuardRGB") : 0xC8A85A;

		out.maxTempC = getMaxTempC(stack);
		out.reqAnvilTier = getReqAnvilTier(stack);
		out.forgeHits = data.getInteger("ForgeHits");
		out.forgeMaxHits = Math.max(6, data.getInteger("ForgeMaxHits"));
		out.qualityMult = data.hasKey("QualityMult") ? Math.max(0.85F, Math.min(1.50F, data.getFloat("QualityMult"))) : 1.0F;
		out.quench = QuenchFluidType.byId(data.getString("Quench"));

		AlloyProfile bp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("BladeAlloy"));
		AlloyProfile gp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("GripAlloy"));
		AlloyProfile pp = ForgeMaterialRegistry.computeProfile(data.getCompoundTag("PommelAlloy"));
		AlloyProfile gdp = (out.guard != null && data.hasKey("GuardAlloy"))
				? ForgeMaterialRegistry.computeProfile(data.getCompoundTag("GuardAlloy")) : null;

		// 部件材质权重：剑刃主导伤害与破甲（78%~82%），把手/托手/护手主导攻速、韧性、稳定度与辐射屏蔽
		float baseAtk;
		if(gdp != null) {
			baseAtk = bp.attack * bp.massBonusMult * 0.78F
					+ gp.attack * gp.massBonusMult * 0.09F
					+ pp.attack * pp.massBonusMult * 0.06F
					+ gdp.attack * gdp.massBonusMult * 0.07F;
		} else {
			baseAtk = bp.attack * bp.massBonusMult * 0.82F
					+ gp.attack * gp.massBonusMult * 0.11F
					+ pp.attack * pp.massBonusMult * 0.07F;
		}

		float shapeDmgMult = out.blade.damageMod
				* (1.0F + out.grip.damageMod + out.pommel.damageMod + (out.guard != null ? out.guard.damageMod : 0.04F));

		float speed = bp.attackSpeed * 0.45F + gp.attackSpeed * 0.30F + pp.attackSpeed * 0.25F
				+ (out.blade.speedMod - 1.0F) + out.grip.speedMod + out.pommel.speedMod
				+ (out.guard != null ? out.guard.speedMod : 0.08F); // 无护手更轻快

		float pierce = bp.armorPierce * 0.78F + gp.armorPierce * 0.10F + pp.armorPierce * 0.12F
				+ out.blade.pierceBonus + out.grip.pierceBonus + out.pommel.pierceBonus
				+ (out.guard != null ? out.guard.pierceBonus : 0.0F);

		float tough = bp.toughness * 0.55F + gp.toughness * 0.20F + pp.toughness * 0.12F
				+ (gdp != null ? gdp.toughness * 0.13F : gp.toughness * 0.10F);

		float stab = bp.stability * 0.50F + gp.stability * 0.18F + pp.stability * 0.14F
				+ (gdp != null ? gdp.stability * 0.18F : pp.stability * 0.12F);
		stab *= out.blade.stabilityMod;
		stab += out.grip.stabilityMod + out.pommel.stabilityMod + (out.guard != null ? out.guard.stabilityMod : -0.04F);

		// 汇总继承危害与破坏转化加成
		float wb = (gdp != null) ? 0.60F : 0.68F;
		float wg = (gdp != null) ? 0.14F : 0.18F;
		float wp = (gdp != null) ? 0.11F : 0.14F;
		float wgd = (gdp != null) ? 0.15F : 0.0F;
		out.hazRad = bp.hazRad * wb + gp.hazRad * wg + pp.hazRad * wp + (gdp != null ? gdp.hazRad * wgd : 0.0F);
		out.hazDigamma = bp.hazDigamma * wb + gp.hazDigamma * wg + pp.hazDigamma * wp + (gdp != null ? gdp.hazDigamma * wgd : 0.0F);
		out.hazHot = Math.max(bp.hazHot * 0.85F,
				bp.hazHot * wb + gp.hazHot * wg + pp.hazHot * wp + (gdp != null ? gdp.hazHot * wgd : 0.0F));
		out.hazBlinding = bp.hazBlinding * wb + gp.hazBlinding * wg + pp.hazBlinding * wp + (gdp != null ? gdp.hazBlinding * wgd : 0.0F);
		out.hazDestructive = bp.hazDestructive * wb + gp.hazDestructive * wg + pp.hazDestructive * wp + (gdp != null ? gdp.hazDestructive * wgd : 0.0F);

		if(out.hazDestructive > 0.05F) {
			float norm = (float) Math.min(1.0D, Math.log10(1.0D + out.hazDestructive * 1.4D) / 2.1D);
			out.convertedPierceBonus = norm * 0.34F;
			out.convertedTrueDmgRatio = norm * 0.26F;
			out.convertedBurstMult = 1.0F + norm * 0.28F;
		} else {
			out.convertedPierceBonus = 0.0F;
			out.convertedTrueDmgRatio = 0.0F;
			out.convertedBurstMult = 1.0F;
		}

		QuenchFluidType q = (out.state == STATE_QUENCHED) ? out.quench : QuenchFluidType.NONE;
		NBTTagCompound bladeTag = data.getCompoundTag("BladeAlloy");
		NBTTagCompound gripTag = data.getCompoundTag("GripAlloy");
		NBTTagCompound pommelTag = data.getCompoundTag("PommelAlloy");
		NBTTagCompound guardTag = (out.guard != null && data.hasKey("GuardAlloy")) ? data.getCompoundTag("GuardAlloy") : null;
		EvaluationResult eval = ForgeTraitSystem.evaluate(bladeTag, gripTag, pommelTag, guardTag);
		out.balance = eval.balance;
		out.frontRatio = eval.frontRatio;
		out.traits = eval.traits;
		out.synergies = eval.synergies;
		out.heatTreatment = getHeatTreatment(stack);

		float moveSpd = 0.0F;
		float critBonus = (out.guard == null) ? 0.18F : 0.0F;
		if(out.guard == null) {
			speed += 0.12F;
		}
		if(out.traits.contains(MaterialTrait.AEROGEL_LIGHT)) {
			moveSpd += 0.12F;
		}

		// 重心配重调整
		float balDmgMult = 1.0F;
		float balDurMult = 1.0F;
		if(out.balance == BalanceProfile.FRONT_HEAVY) {
			balDmgMult = 1.10F;
			pierce += 0.08F;
			speed -= 0.10F;
		} else if(out.balance == BalanceProfile.BACK_HEAVY) {
			balDmgMult = 0.94F;
			speed += 0.14F;
			moveSpd += 0.06F;
		} else {
			stab += 0.12F;
			balDurMult = 1.10F;
		}

		// 合金协同面板加成
		float synDmgMult = 1.0F;
		float synDurMult = 1.0F;
		if(out.synergies.contains(AlloySynergy.CEMENTED_CARBIDE)) {
			pierce += 0.12F;
			synDurMult *= 1.20F;
		}
		if(out.synergies.contains(AlloySynergy.THERMAL_SHOCK_ALLOY)) {
			synDmgMult *= 1.10F;
		}
		if(out.synergies.contains(AlloySynergy.LOW_MELT_TEMPER)) {
			stab += 0.18F;
			synDurMult *= 1.15F;
		}
		if(out.synergies.contains(AlloySynergy.UNSTABLE_OVERCLOCK)) {
			synDmgMult *= 1.28F;
			pierce += 0.10F;
			stab -= 0.15F;
		}

		// 覆土烧刃（刚刃韧背）与大师锻造加成
		out.clayCoated = data.getBoolean("ClayCoated");
		out.clayQuenched = data.getBoolean("ClayQuenched");
		out.masterwork = data.getBoolean("Masterwork");
		float craftExtraDmg = 1.0F;
		float craftExtraDur = 1.0F;
		if(out.clayQuenched) {
			pierce += 0.08F;
			critBonus += (out.blade == SwordPartType.BLADE_KATANA || out.blade == SwordPartType.BLADE_CURVED) ? 0.20F : 0.15F;
			stab += 0.12F;
			craftExtraDur *= 1.22F;
		}
		if(out.masterwork) {
			craftExtraDmg *= 1.06F;
			craftExtraDur *= 1.10F;
		}

		// 二次热处理工艺加成
		float htDmgMult = 1.0F;
		float htDurMult = 1.0F;
		if(out.state == STATE_QUENCHED) {
			if(out.heatTreatment == HeatTreatment.OIL_TEMPER) {
				htDurMult = 1.28F;
				stab += 0.20F;
				htDmgMult = 0.95F;
			} else if(out.heatTreatment == HeatTreatment.CRYO_TREAT) {
				pierce += 0.10F;
				critBonus += 0.15F;
				htDurMult = 0.88F;
			}
		}

		float finalAtk = baseAtk * shapeDmgMult * out.qualityMult * q.damageMult * out.convertedBurstMult
				* balDmgMult * synDmgMult * htDmgMult * craftExtraDmg;
		pierce = Math.min(0.90F, pierce + q.pierceBonus + out.convertedPierceBonus);
		stab = Math.max(0.15F, stab + q.stabilityDelta);

		// 耐久计算（对齐 HBM 原版阶梯：钢 ~1200、CMB ~10000、Sa326+Au198 ~9000~12000、双中子素/Tc388 30000+）
		float durWeighted;
		if(gdp != null) {
			durWeighted = bp.baseDurability * 0.68F + gp.baseDurability * 0.13F
					+ pp.baseDurability * 0.08F + gdp.baseDurability * 0.11F;
		} else {
			durWeighted = bp.baseDurability * 0.74F + gp.baseDurability * 0.15F
					+ pp.baseDurability * 0.11F;
		}
		float durBase = durWeighted * out.blade.durabilityMod
				* (1.0F + out.grip.durabilityMod + out.pommel.durabilityMod + (out.guard != null ? out.guard.durabilityMod : 0.0F))
				* (0.90F + 0.25F * bp.massBonusMult)
				* out.qualityMult
				* q.durabilityMult
				* balDurMult
				* synDurMult
				* htDurMult
				* craftExtraDur;

		DamageAffinity aff = bp.dominantAffinity;
		float affPow = bp.affinityPower;
		if(q != QuenchFluidType.NONE && q.affinity != DamageAffinity.PHYSICAL) {
			// 流体淬火可覆盖或强力增幅特殊伤害倾向
			if(aff == DamageAffinity.PHYSICAL || q == QuenchFluidType.DIGAMMA || q == QuenchFluidType.BALEFIRE || affPow < 0.55F) {
				aff = q.affinity;
				affPow = Math.max(affPow, q == QuenchFluidType.DIGAMMA ? 0.72F : 0.55F);
			} else {
				affPow = Math.min(1.0F, affPow + 0.25F);
			}
		}

		out.attackDamage = (out.state == STATE_RAW_BLANK) ? 2.0F : Math.max(4.0F, finalAtk);
		out.attackSpeedBonus = Math.max(-0.35F, Math.min(0.65F, speed));
		out.armorPierce = (out.state == STATE_RAW_BLANK) ? 0.0F : pierce;
		out.toughness = tough;
		out.stability = stab;
		out.maxDurability = (out.state == STATE_RAW_BLANK) ? 200 : Math.max(250, Math.min(50000, Math.round(durBase)));
		out.affinity = (out.state == STATE_RAW_BLANK) ? DamageAffinity.PHYSICAL : aff;
		out.affinityPower = (out.state == STATE_RAW_BLANK) ? 0.0F : affPow;

		float guardDR = 0.0F;
		if(out.guard == SwordPartType.GUARD_STRAIGHT) guardDR = 0.10F;
		else if(out.guard == SwordPartType.GUARD_S_CURVE) guardDR = 0.12F;
		else if(out.guard == SwordPartType.GUARD_UP) guardDR = 0.07F;
		else if(out.guard == SwordPartType.GUARD_WING_UP) guardDR = 0.08F;
		out.guardDefenseDR = (out.state == STATE_RAW_BLANK) ? 0.0F : guardDR;
		out.moveSpeedBonus = (out.state == STATE_RAW_BLANK) ? 0.0F : moveSpd;
		out.critDamageBonus = (out.state == STATE_RAW_BLANK) ? 0.0F : critBonus;
		return out;
	}

	// =========================================================================
	// Durability, Attributes & Cooling Tick
	// =========================================================================

	@Override
	public int getMaxDamage(ItemStack stack) {
		NBTTagCompound data = getData(stack);
		if(data != null) {
			if(data.getInteger("StatVer") >= STAT_VERSION && data.hasKey("MaxDurability")) {
				return Math.max(100, data.getInteger("MaxDurability"));
			}
			return Math.max(100, computeStats(stack).maxDurability);
		}
		return 500;
	}

	@Override
	public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean isCurrentItem) {
		if(world == null || world.isRemote) return;
		NBTTagCompound data = getData(stack);
		if(data != null && (data.getInteger("StatVer") < STAT_VERSION || !data.getBoolean("HazTracked"))) {
			recomputeAndCacheDurability(stack);
		}
		// 自然冷却由 (TempC, LastTempTick, worldTime) 实时平滑推算，冷却途中绝不每秒写 NBT（避免服务器发包抖手、打断格挡）；
		// 仅在彻底降回常温时落盘一次 20°C，彻底消除后续计算
		if((world.getTotalWorldTime() % 40L) == 0L) {
			if(data != null && data.getFloat("TempC") > AMBIENT_TEMP_C + 0.5F) {
				float now = getCurrentTempC(stack, world);
				if(now <= AMBIENT_TEMP_C + 0.5F) {
					setCurrentTempC(stack, AMBIENT_TEMP_C, world);
				}
			}
		}
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public Multimap getAttributeModifiers(ItemStack stack) {
		Multimap map = HashMultimap.create();
		ComputedStats st = computeStats(stack);
		// 原版空手基础为 1.0，挂属性修饰符时扣除 1.0 使总面板精确等于 st.attackDamage
		double bonus = Math.max(1.0D, st.attackDamage - 1.0D);
		map.put(SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName(),
				new AttributeModifier(field_111210_e, "Custom forge sword damage", bonus, 0));
		if(st.moveSpeedBonus > 0.001F) {
			map.put(SharedMonsterAttributes.movementSpeed.getAttributeUnlocalizedName(),
					new AttributeModifier(MOVE_SPEED_UUID, "Custom forge sword speed", st.moveSpeedBonus, 2));
		}
		return map;
	}

	@Override
	public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
		int state = getState(stack);
		// 1. 潜行 + 右键：触发 5 种剑刃专属轻量战技（与普通右键举剑格挡/护手弹反互不冲突）
		if(player != null && player.isSneaking() && state != STATE_RAW_BLANK) {
			if(!world.isRemote) {
				ForgeSwordEventHandler.tryTriggerBladeArt(player, world, stack);
			}
			return stack;
		}
		// 2. 趁热对准世界内流体方块直接右键淬火（支持水/油/强酸核海/低温/巴尔之火/迪伽马）
		if(player != null && state == STATE_FORGED) {
			net.minecraft.util.MovingObjectPosition mop = this.getMovingObjectPositionFromPlayer(world, player, true);
			if(mop != null && mop.typeOfHit == net.minecraft.util.MovingObjectPosition.MovingObjectType.BLOCK) {
				net.minecraft.block.Block blk = world.getBlock(mop.blockX, mop.blockY, mop.blockZ);
				QuenchFluidType qf = QuenchFluidType.fromWorldBlock(blk);
				if(qf != null && qf != QuenchFluidType.NONE) {
					float temp = getCurrentTempC(stack, world);
					if(temp >= ForgeSwordEventHandler.MIN_QUENCH_TEMP_C) {
						if(!world.isRemote) {
							world.playSoundAtEntity(player, "random.fizz", 1.15F, 0.9F);
							boolean ok = applyQuench(stack, qf, qf.glowRgb, world, world.rand);
							if(!ok) {
								world.playSoundAtEntity(player, "random.break", 1.0F, 0.75F);
								ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.RED, "mnga.forgesword.msg.quench_cracked");
								return new ItemStack(com.hbm.items.ModItems.scrap, 1);
							}
							ForgeSwordEventHandler.sendNotice(player, EnumChatFormatting.AQUA, "mnga.forgesword.msg.quench_success",
									new net.minecraft.util.ChatComponentTranslation(qf.getNameKey()));
						}
						return stack;
					}
				}
			}
		}
		return super.onItemRightClick(stack, world, player);
	}

	@Override
	public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
		if(getState(stack) == STATE_RAW_BLANK) {
			// 生剑胚不可正常作战，每次敲打仅消耗少许耐久，不触发武器特效
			stack.damageItem(1, attacker);
			return true;
		}
		stack.damageItem(1, attacker);
		return true;
	}

	// =========================================================================
	// 2D Multi-Pass Tinted Rendering (Pass 0..4)
	// =========================================================================

	@Override
	@SideOnly(Side.CLIENT)
	public void registerIcons(IIconRegister reg) {
		this.partIcons = new IIcon[SwordPartType.VALUES.length];
		for(int i = 0; i < SwordPartType.VALUES.length; i++) {
			this.partIcons[i] = reg.registerIcon(SwordPartType.VALUES[i].getPartIconName());
		}
		this.emptyIcon = reg.registerIcon("makentmgreatagain:sword/empty_layer");
		this.hotOverlayIcon = reg.registerIcon("makentmgreatagain:sword/forge_overlay_hot");
		this.quenchOverlayIcon = reg.registerIcon("makentmgreatagain:sword/forge_overlay_quench");
		this.itemIcon = this.partIcons[SwordPartType.BLADE_VANILLA.meta];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean requiresMultipleRenderPasses() {
		return true;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int getRenderPasses(int metadata) {
		return 5;
	}

	/** 判断指定渲染层是否实际有像素需要绘制（供手持/砧上 3D 挤出渲染器跳过空层）。 */
	@SideOnly(Side.CLIENT)
	public boolean isRenderPassActive(ItemStack stack, int pass) {
		NBTTagCompound data = getData(stack);
		if(pass == 3) {
			int guardId = (data != null && data.hasKey("GuardId")) ? data.getInteger("GuardId") : SwordPartType.GUARD_STRAIGHT.meta;
			return guardId >= 0;
		}
		if(pass == 4) {
			return data != null && data.getInteger("State") == STATE_QUENCHED
					&& QuenchFluidType.byId(data.getString("Quench")) != QuenchFluidType.NONE;
		}
		return pass >= 0 && pass <= 2;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(ItemStack stack, int pass) {
		if(this.partIcons == null) return this.itemIcon;
		NBTTagCompound data = getData(stack);
		int pommelId = (data != null && data.hasKey("PommelId")) ? data.getInteger("PommelId") : SwordPartType.POMMEL_PLAIN.meta;
		int gripId   = (data != null && data.hasKey("GripId"))   ? data.getInteger("GripId")   : SwordPartType.GRIP_STANDARD.meta;
		int bladeId  = (data != null && data.hasKey("BladeId"))  ? data.getInteger("BladeId")  : SwordPartType.BLADE_VANILLA.meta;
		int guardId  = (data != null && data.hasKey("GuardId"))  ? data.getInteger("GuardId")  : SwordPartType.GUARD_STRAIGHT.meta;

		switch(pass) {
		case 0: return safePartIcon(pommelId);
		case 1: return safePartIcon(gripId);
		case 2: return safePartIcon(bladeId);
		case 3: return (guardId >= 0) ? safePartIcon(guardId) : this.emptyIcon;
		case 4:
			if(data != null && data.getInteger("State") == STATE_QUENCHED
					&& QuenchFluidType.byId(data.getString("Quench")) != QuenchFluidType.NONE) {
				return this.quenchOverlayIcon;
			}
			return this.emptyIcon;
		default:
			return this.emptyIcon;
		}
	}

	@SideOnly(Side.CLIENT)
	private IIcon safePartIcon(int id) {
		if(id < 0 || id >= this.partIcons.length) return this.emptyIcon;
		return this.partIcons[id];
	}

	public static float getHeatFraction(ItemStack stack, World world) {
		float temp = getCurrentTempC(stack, world);
		float maxT = getMaxTempC(stack);
		return Math.max(0.0F, Math.min(1.0F, (temp - 420.0F) / Math.max(200.0F, maxT - 420.0F)));
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int getColorFromItemStack(ItemStack stack, int pass) {
		NBTTagCompound data = getData(stack);
		float heatFrac = getHeatFraction(stack, (Minecraft.getMinecraft() != null) ? Minecraft.getMinecraft().theWorld : null);
		float heatAmt = heatFrac * 0.78F;

		int baseColor;
		switch(pass) {
		case 0:
			baseColor = (data != null && data.hasKey("PommelRGB")) ? data.getInteger("PommelRGB") : 0xB8C0CA;
			return blendHeatColor(baseColor, heatAmt);
		case 1:
			baseColor = (data != null && data.hasKey("GripRGB")) ? data.getInteger("GripRGB") : 0x9C7856;
			return blendHeatColor(baseColor, heatAmt);
		case 2:
			baseColor = (data != null && data.hasKey("BladeRGB")) ? data.getInteger("BladeRGB") : 0xCCD6E2;
			return blendHeatColor(baseColor, heatAmt);
		case 3:
			baseColor = (data != null && data.hasKey("GuardRGB")) ? data.getInteger("GuardRGB") : 0xD2AF5A;
			return blendHeatColor(baseColor, heatAmt);
		case 4:
			if(data != null && data.getInteger("State") == STATE_QUENCHED) {
				if(data.hasKey("QuenchColor")) {
					return data.getInteger("QuenchColor");
				}
				return QuenchFluidType.byId(data.getString("Quench")).glowRgb;
			}
			return 0xFFFFFF;
		default:
			return 0xFFFFFF;
		}
	}

	@SideOnly(Side.CLIENT)
	private static float getClientTempC(ItemStack stack) {
		World w = (Minecraft.getMinecraft() != null) ? Minecraft.getMinecraft().theWorld : null;
		return getCurrentTempC(stack, w);
	}

	private static int computeIncandescentColor(float frac) {
		// 暗红 -> 炽橙 -> 亮金白
		float f = Math.max(0.0F, Math.min(1.0F, frac));
		int r = 255;
		int g = (int) (60 + 185 * f);
		int b = (int) (20 + 160 * Math.max(0.0F, (f - 0.55F) / 0.45F));
		return (r << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
	}

	private static int blendHeatColor(int rgb, float amt) {
		if(amt <= 0.01F) return rgb;
		int hr = 255;
		int hg = (int) (95 + 125 * amt);
		int hb = (int) (35 + 75 * amt);
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		int nr = Math.min(255, (int) (r + (hr - r) * amt));
		int ng = Math.min(255, (int) (g + (hg - g) * amt));
		int nb = Math.min(255, (int) (b + (hb - b) * amt));
		return (nr << 16) | (ng << 8) | nb;
	}

	// =========================================================================
	// Creative Tab Sample & Strictly Compliant Tooltip
	// =========================================================================

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubItems(Item item, CreativeTabs tab, List list) {
		ItemStack steelBillet = ItemAlloyBillet.createSampleBillet("steel", 8);
		ItemStack goldBillet = ItemAlloyBillet.createSampleBillet("gold", 4);
		ItemStack sample = assembleBlank(
				ItemSwordPart.createPartFromBillet(SwordPartType.BLADE_VANILLA, steelBillet),
				ItemSwordPart.createPartFromBillet(SwordPartType.GRIP_STANDARD, steelBillet),
				ItemSwordPart.createPartFromBillet(SwordPartType.POMMEL_PLAIN, goldBillet),
				ItemSwordPart.createPartFromBillet(SwordPartType.GUARD_STRAIGHT, goldBillet));
		if(sample != null) {
			list.add(sample);
		}
	}

	/** 将继承自原料的 HBM 危害格式化为武器命中攻击属性摘要（用于 Shift 详情及坯料/部件预览）。 */
	@SideOnly(Side.CLIENT)
	public static String buildOnHitHazardText(float hazRad, float hazDigamma, float hazHot, float hazBlinding) {
		StringBuilder sb = new StringBuilder();
		if(hazRad > 0.05F) {
			float radDose = Math.min(2500.0F, Math.max(hazRad, (float) (5.0D + 12.0D * Math.log10(1.0D + hazRad))));
			String radStr = (radDose >= 100.0F)
					? String.format(Locale.ROOT, "%.0f", Float.valueOf(radDose))
					: String.format(Locale.ROOT, "%.1f", Float.valueOf(radDose));
			sb.append(StatCollector.translateToLocalFormatted("mnga.forgesword.tooltip.onhit_rad", radStr));
		}
		if(hazDigamma > 0.001F) {
			if(sb.length() > 0) sb.append(" · ");
			float digDose = Math.min(4.0F, Math.max(0.05F, hazDigamma * 1.2F));
			sb.append(StatCollector.translateToLocalFormatted("mnga.forgesword.tooltip.onhit_digamma",
					String.format(Locale.ROOT, "%.2f", Float.valueOf(digDose))));
		}
		if(hazHot > 0.1F) {
			if(sb.length() > 0) sb.append(" · ");
			int burnSec = Math.min(15, Math.max(2, Math.round(hazHot * 1.2F)));
			sb.append(StatCollector.translateToLocalFormatted("mnga.forgesword.tooltip.onhit_hot",
					Integer.valueOf(burnSec)));
		}
		if(hazBlinding > 0.1F) {
			if(sb.length() > 0) sb.append(" · ");
			int blindSec = Math.max(2, Math.round(Math.min(140, Math.max(40, Math.round(hazBlinding * 20.0F))) / 20.0F));
			sb.append(StatCollector.translateToLocalFormatted("mnga.forgesword.tooltip.onhit_blind",
					Integer.valueOf(blindSec)));
		}
		return sb.toString();
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
		ComputedStats st = computeStats(stack);
		World w = (player != null && player.worldObj != null) ? player.worldObj
				: (Minecraft.getMinecraft() != null ? Minecraft.getMinecraft().theWorld : null);
		float curTemp = getCurrentTempC(stack, w);

		// 温度行：生剑胚始终置顶显示；已锻造/已淬火成品在未加热（常温）时自动隐藏，只有加热后才置顶显示（严禁最佳温区提示）
		boolean showTemp = (st.state == STATE_RAW_BLANK) || (curTemp > AMBIENT_TEMP_C + 1.0F);
		if(showTemp) {
			EnumChatFormatting tempCol;
			float ratio = curTemp / Math.max(1.0F, st.maxTempC);
			if(ratio >= 0.90F) tempCol = EnumChatFormatting.RED;
			else if(ratio >= 0.60F) tempCol = EnumChatFormatting.GOLD;
			else if(curTemp >= 250.0F) tempCol = EnumChatFormatting.YELLOW;
			else tempCol = EnumChatFormatting.GRAY;

			list.add(tempCol + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.tooltip.temp",
					Integer.valueOf(Math.round(curTemp)),
					Integer.valueOf(Math.round(st.maxTempC))));
		}

		// ===== 前半段（常驻精简信息）：状态 + 核心面板 =====
		if(st.state == STATE_RAW_BLANK) {
			int pct = (st.forgeHits * 100) / Math.max(1, st.forgeMaxHits);
			list.add(EnumChatFormatting.RED + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.tooltip.state_blank", Integer.valueOf(pct)));
			list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.tooltip.req_anvil", Integer.valueOf(st.reqAnvilTier)));
		} else if(st.state == STATE_FORGED) {
			String forgedText = StatCollector.translateToLocal("mnga.forgesword.tooltip.state_forged");
			if(st.masterwork) {
				forgedText = forgedText + " " + EnumChatFormatting.GOLD + StatCollector.translateToLocal("mnga.forgesword.tooltip.masterwork_tag");
			}
			list.add(EnumChatFormatting.GREEN + forgedText);
			if(st.clayCoated) {
				list.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal("mnga.forgesword.tooltip.clay_coated"));
			}
		} else {
			String qText = StatCollector.translateToLocalFormatted(
					"mnga.forgesword.tooltip.state_quenched",
					StatCollector.translateToLocal(st.quench.getNameKey()));
			if(st.masterwork) {
				qText = qText + " " + EnumChatFormatting.GOLD + StatCollector.translateToLocal("mnga.forgesword.tooltip.masterwork_tag");
			}
			list.add(EnumChatFormatting.AQUA + qText);
		}

		if(st.state != STATE_RAW_BLANK) {
			String pierceStr = String.format(Locale.ROOT, "%.0f%%", Float.valueOf(st.armorPierce * 100.0F));
			String spdStr = String.format(Locale.ROOT, "%+.0f%%", Float.valueOf(st.attackSpeedBonus * 100.0F));
			list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocalFormatted(
					"mnga.forgesword.tooltip.combat_line", pierceStr, spdStr));
		}

		// ===== 后半段（按住 Shift 展开）：重心/工艺、攻击附带/破坏转化、词条协同与部件特性 =====
		if(Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT)) {
			if(st.state == STATE_RAW_BLANK) {
				list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.forgesword.tooltip.blank_hint"));
			} else if(st.state == STATE_FORGED) {
				list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.forgesword.tooltip.quench_optional"));
			}

			if(st.state != STATE_RAW_BLANK) {
				String craftText = StatCollector.translateToLocal(st.quench.getNameKey());
				if(st.clayQuenched) {
					craftText = craftText + " · " + StatCollector.translateToLocal("mnga.forgesword.tooltip.clay_quenched_tag");
				}
				if(st.heatTreatment != HeatTreatment.NONE) {
					craftText = craftText + " · " + StatCollector.translateToLocal(st.heatTreatment.getNameKey());
				}
				list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocalFormatted(
						"mnga.forgesword.tooltip.balance_craft",
						StatCollector.translateToLocal(st.balance.getNameKey()),
						craftText));
				list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocal("mnga.forgesword.art." + st.blade.id));

				if(st.affinity != DamageAffinity.PHYSICAL) {
					list.add(EnumChatFormatting.LIGHT_PURPLE + StatCollector.translateToLocalFormatted(
							"mnga.forgesword.tooltip.affinity_line",
							StatCollector.translateToLocal(st.affinity.getLangKey()),
							String.format(Locale.ROOT, "%.0f%%", Float.valueOf(st.affinityPower * 100.0F))));
				}

				String onHitText = buildOnHitHazardText(st.hazRad, st.hazDigamma, st.hazHot, st.hazBlinding);
				if(!onHitText.isEmpty()) {
					list.add(EnumChatFormatting.GREEN + StatCollector.translateToLocalFormatted(
							"mnga.forgesword.tooltip.onhit_hazards", onHitText));
				}

				if(st.hazDestructive > 0.05F) {
					list.add(EnumChatFormatting.LIGHT_PURPLE + StatCollector.translateToLocalFormatted(
							"mnga.forgesword.tooltip.destructive_conv",
							String.format(Locale.ROOT, "%.0f%%", Float.valueOf(st.convertedPierceBonus * 100.0F)),
							String.format(Locale.ROOT, "%.0f%%", Float.valueOf(st.convertedTrueDmgRatio * 100.0F)),
							String.format(Locale.ROOT, "%.0f%%", Float.valueOf((st.convertedBurstMult - 1.0F) * 100.0F))));
				}
				if(st.stability < 0.72F) {
					list.add(EnumChatFormatting.DARK_RED + StatCollector.translateToLocal("mnga.forgesword.tooltip.unstable_warn"));
				}
			}

			list.add(EnumChatFormatting.DARK_AQUA + StatCollector.translateToLocal(st.blade.getTraitLangKey()));
			list.add(EnumChatFormatting.DARK_AQUA + StatCollector.translateToLocal(st.grip.getTraitLangKey()));
			list.add(EnumChatFormatting.DARK_AQUA + StatCollector.translateToLocal(st.pommel.getTraitLangKey()));
			if(st.guard != null) {
				list.add(EnumChatFormatting.DARK_AQUA + StatCollector.translateToLocal(st.guard.getTraitLangKey()));
			} else {
				list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.forgesword.tooltip.no_guard"));
			}
			for(MaterialTrait tr : st.traits) {
				list.add(EnumChatFormatting.YELLOW + "• " + StatCollector.translateToLocal(tr.getNameKey())
						+ ": " + EnumChatFormatting.GRAY + StatCollector.translateToLocal(tr.getDescKey()));
			}
			for(AlloySynergy syn : st.synergies) {
				list.add(EnumChatFormatting.AQUA + "• " + StatCollector.translateToLocal(syn.getNameKey())
						+ ": " + EnumChatFormatting.GRAY + StatCollector.translateToLocal(syn.getDescKey()));
			}
		} else {
			list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("mnga.forgesword.tooltip.hold_shift"));
		}
	}
}
