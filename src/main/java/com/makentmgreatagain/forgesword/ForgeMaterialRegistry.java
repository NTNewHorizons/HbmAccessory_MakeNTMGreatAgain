package com.makentmgreatagain.forgesword;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.hbm.hazard.HazardEntry;
import com.hbm.hazard.HazardRegistry;
import com.hbm.hazard.HazardSystem;
import com.hbm.hazard.type.HazardTypeAsbestos;
import com.hbm.hazard.type.HazardTypeBase;
import com.hbm.hazard.type.HazardTypeBlinding;
import com.hbm.hazard.type.HazardTypeCoal;
import com.hbm.hazard.type.HazardTypeDigamma;
import com.hbm.hazard.type.HazardTypeExplosive;
import com.hbm.hazard.type.HazardTypeHot;
import com.hbm.hazard.type.HazardTypeHydroactive;
import com.hbm.hazard.type.HazardTypeRadiation;
import com.hbm.items.ModItems;
import com.makentmgreatagain.init.HBMCompat;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 定制锻刀材料属性注册表（对齐 HBM 本体武器数值阶梯，兼容原版 HBM、HBM 航天版与本附属）：
 * <ul>
 *   <li>数值锚点参考 HBM 原版武器：铁(250/6) → 钢(750/6) → 钴/Desh(2500/12.5) → 星辉(3000/25)
 *       → CMB(8500/35) → Sa326 剑(10000/75) → 终局核素/双中子素/Tc-388(18000~32000 / 130~210)；</li>
 *   <li>完整保留原料的 HBM 原生非地形破坏危害（放射性、迪伽马、高温、致盲）；</li>
 *   <li>将易燃易爆（EXPLOSIVE）与遇水反应（HYDROACTIVE）等会炸毁地形的危害安全吸收，
 *       按对数比例转化为高级战斗能力（百分比破甲、绝对真伤、爆发增伤）。</li>
 * </ul>
 */
public final class ForgeMaterialRegistry {

	public enum DamageAffinity {
		PHYSICAL("physical", 0xD8DCE4),
		ACID("acid", 0x9CE848),
		RADIATION("radiation", 0x62FF62),
		FIRE("fire", 0xFF8833),
		ARC("arc", 0x64D8FF),
		TRUE_DMG("true_dmg", 0xFF4D6D),
		HP_CUT("hp_cut", 0xE040FB);

		public final String id;
		public final int color;

		DamageAffinity(String id, int color) {
			this.id = id;
			this.color = color;
		}

		public String getLangKey() {
			return "mnga.forgesword.affinity." + this.id;
		}
	}

	/** 从单个原料读取到的 HBM 原生危害快照 */
	public static final class HazardBundle {
		public float rad;
		public float digamma;
		public float hot;
		public float blinding;
		/** 易燃易爆 + 遇水反应等地形破坏危害当量（不会炸方块，转化为高阶战斗属性） */
		public float destructive;
	}

	public static final class MaterialSpec {
		public final String id;
		public final String displayNameFallback;
		public final int rgb;
		public final float maxTempC;
		public final int anvilTier; // 1..6
		public final float baseDurability; // 对齐 HBM 耐久阶梯：300 ~ 32000
		public final float attack;         // 对齐 HBM 伤害阶梯：7 ~ 210
		public final float attackSpeed;    // -0.25..+0.40
		public final float armorPierce;    // 0.0..0.75
		public final float toughness;      // 0.35..2.50（抗淬裂度）
		public final float stability;      // 0.20..1.50（反噬稳定度）
		public final DamageAffinity affinity;
		public final float affinityStrength; // 0.0..1.0

		public MaterialSpec(String id, String displayNameFallback, int rgb, float maxTempC, int anvilTier,
				float baseDurability, float attack, float attackSpeed, float armorPierce,
				float toughness, float stability, DamageAffinity affinity, float affinityStrength) {
			this.id = id;
			this.displayNameFallback = displayNameFallback;
			this.rgb = rgb & 0xFFFFFF;
			this.maxTempC = maxTempC;
			this.anvilTier = Math.max(1, Math.min(6, anvilTier));
			this.baseDurability = Math.max(150.0F, baseDurability);
			this.attack = attack;
			this.attackSpeed = attackSpeed;
			this.armorPierce = armorPierce;
			this.toughness = toughness;
			this.stability = stability;
			this.affinity = affinity != null ? affinity : DamageAffinity.PHYSICAL;
			this.affinityStrength = Math.max(0.0F, Math.min(1.0F, affinityStrength));
		}

		public String getLocalizedName() {
			String key = "mnga.forgesword.mat." + this.id;
			if(StatCollector.canTranslate(key)) {
				return StatCollector.translateToLocal(key);
			}
			return this.displayNameFallback;
		}
	}

	/** 坯料/部件按成分占比加权结算后的综合属性快照 */
	public static final class AlloyProfile {
		public final Map<String, Integer> composition;
		public final int totalCount;
		public final int rgb;
		public final float maxTempC;
		public final int reqAnvilTier;
		public final float baseDurability;
		public final float attack;
		public final float attackSpeed;
		public final float armorPierce;
		public final float toughness;
		public final float stability;
		public final DamageAffinity dominantAffinity;
		public final float affinityPower;
		public final float massBonusMult;
		// 保留的非破坏性原生危害
		public final float hazRad;
		public final float hazDigamma;
		public final float hazHot;
		public final float hazBlinding;
		// 安全转化后的地形破坏性危害当量 -> 破甲/真伤/爆发增幅
		public final float hazDestructive;
		public final float convertedPierceBonus;
		public final float convertedTrueDmgRatio;
		public final float convertedBurstMult;

		public AlloyProfile(Map<String, Integer> composition, int totalCount, int rgb, float maxTempC,
				int reqAnvilTier, float baseDurability, float attack, float attackSpeed, float armorPierce,
				float toughness, float stability, DamageAffinity dominantAffinity,
				float affinityPower, float massBonusMult,
				float hazRad, float hazDigamma, float hazHot, float hazBlinding, float hazDestructive) {
			this.composition = composition;
			this.totalCount = totalCount;
			this.rgb = rgb;
			this.maxTempC = maxTempC;
			this.reqAnvilTier = reqAnvilTier;
			this.baseDurability = baseDurability;
			this.attack = attack;
			this.attackSpeed = attackSpeed;
			this.armorPierce = armorPierce;
			this.toughness = toughness;
			this.stability = stability;
			this.dominantAffinity = dominantAffinity;
			this.affinityPower = affinityPower;
			this.massBonusMult = massBonusMult;
			this.hazRad = hazRad;
			this.hazDigamma = hazDigamma;
			this.hazHot = hazHot;
			this.hazBlinding = hazBlinding;
			this.hazDestructive = hazDestructive;

			if(hazDestructive > 0.05F) {
				// 将原本会炸毁地形的易燃易爆/遇水反应危害按对数安全折算为高级战斗能力
				float norm = (float) Math.min(1.0D, Math.log10(1.0D + hazDestructive * 1.4D) / 2.1D);
				this.convertedPierceBonus = norm * 0.34F;  // 最高 +34% 额外破甲
				this.convertedTrueDmgRatio = norm * 0.26F; // 最高 +26% 绝对真伤转化
				this.convertedBurstMult = 1.0F + norm * 0.28F; // 最高 +28% 爆发伤害倍率
			} else {
				this.convertedPierceBonus = 0.0F;
				this.convertedTrueDmgRatio = 0.0F;
				this.convertedBurstMult = 1.0F;
			}
		}

		public List<Map.Entry<String, Integer>> getSortedComponents() {
			List<Map.Entry<String, Integer>> list = new ArrayList<Map.Entry<String, Integer>>(this.composition.entrySet());
			Collections.sort(list, new Comparator<Map.Entry<String, Integer>>() {
				@Override
				public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
					return Integer.compare(b.getValue().intValue(), a.getValue().intValue());
				}
			});
			return list;
		}
	}

	private static final Map<String, MaterialSpec> BY_ID = new LinkedHashMap<String, MaterialSpec>();
	private static final Map<String, MaterialSpec> BY_OREDICT = new HashMap<String, MaterialSpec>();
	private static final Map<String, MaterialSpec> BY_ITEM_KEY = new HashMap<String, MaterialSpec>();
	private static final Map<String, MaterialSpec> AUTO_CACHE = new ConcurrentHashMap<String, MaterialSpec>();
	private static volatile boolean initialized = false;

	private ForgeMaterialRegistry() {}

	public static synchronized void init() {
		if(initialized) return;
		initialized = true;
		registerBuiltinMaterials();
	}

	private static void reg(MaterialSpec spec, String[] oreNames, Item... directItems) {
		BY_ID.put(spec.id, spec);
		if(oreNames != null) {
			for(int i = 0; i < oreNames.length; i++) {
				if(oreNames[i] != null && !oreNames[i].isEmpty()) {
					BY_OREDICT.put(oreNames[i], spec);
				}
			}
		}
		if(directItems != null) {
			for(int i = 0; i < directItems.length; i++) {
				if(directItems[i] != null) {
					BY_ITEM_KEY.put(itemWildcardKey(directItems[i]), spec);
				}
			}
		}
	}

	private static void regCompatItem(String id, String hbmFieldName) {
		MaterialSpec spec = BY_ID.get(id);
		if(spec == null) return;
		ItemStack st = HBMCompat.hbmItem(hbmFieldName);
		if(st != null && st.getItem() != null) {
			BY_ITEM_KEY.put(itemWildcardKey(st.getItem()), spec);
		}
	}

	private static String itemWildcardKey(Item item) {
		String name = Item.itemRegistry.getNameForObject(item);
		return name != null ? name : item.getUnlocalizedName();
	}

	private static String itemExactKey(ItemStack stack) {
		return itemWildcardKey(stack.getItem()) + "@" + stack.getItemDamage();
	}

	private static void registerBuiltinMaterials() {
		// ================= Tier 1 (1 阶：钢锻造砧) =================
		reg(new MaterialSpec("iron", "Iron", 0xD2D6DC, 1250F, 1,
				420F, 8.0F, 0.00F, 0.06F, 1.05F, 1.15F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotIron", "dustIron", "plateIron" }, Items.iron_ingot);

		reg(new MaterialSpec("copper", "Copper", 0xD9824C, 980F, 1,
				360F, 7.2F, 0.12F, 0.04F, 0.95F, 1.10F, DamageAffinity.ARC, 0.22F),
				new String[] { "ingotCopper", "dustCopper", "plateCopper" }, ModItems.ingot_copper, ModItems.powder_copper);

		reg(new MaterialSpec("red_copper", "Red Copper", 0xE06040, 1080F, 1,
				520F, 9.0F, 0.14F, 0.06F, 1.00F, 1.05F, DamageAffinity.ARC, 0.38F),
				new String[] { "ingotRedCopper", "ingotMingrade", "dustRedCopper" }, ModItems.ingot_red_copper);

		reg(new MaterialSpec("gold", "Gold", 0xF5D248, 920F, 1,
				280F, 7.5F, 0.24F, 0.05F, 0.65F, 1.15F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotGold", "dustGold", "plateGold" }, Items.gold_ingot);

		reg(new MaterialSpec("lead", "Lead", 0x5E6478, 620F, 1,
				620F, 8.5F, -0.14F, 0.04F, 1.25F, 1.48F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotLead", "dustLead", "plateLead" }, ModItems.ingot_lead, ModItems.powder_lead);

		reg(new MaterialSpec("aluminium", "Aluminium", 0xDCE6EE, 760F, 1,
				380F, 7.2F, 0.22F, 0.05F, 0.95F, 1.15F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotAluminum", "ingotAluminium", "dustAluminum", "dustAluminium" }, ModItems.ingot_aluminium);

		reg(new MaterialSpec("zinc", "Zinc", 0xB8C8C4, 680F, 1,
				400F, 7.8F, 0.08F, 0.05F, 0.95F, 1.15F, DamageAffinity.ACID, 0.18F),
				new String[] { "ingotZinc", "dustZinc" });

		reg(new MaterialSpec("arsenic_bronze", "Arsenic Bronze", 0xB58D62, 1060F, 1,
				780F, 10.5F, 0.06F, 0.10F, 1.10F, 0.96F, DamageAffinity.ACID, 0.34F),
				new String[] { "ingotArsenicBronze" }, ModItems.ingot_arsenic_bronze);

		reg(new MaterialSpec("bismuth_bronze", "Bismuth Bronze", 0x7FA89B, 1100F, 1,
				880F, 10.0F, 0.05F, 0.08F, 1.25F, 1.25F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotBismuthBronze" }, ModItems.ingot_bismuth_bronze);

		reg(new MaterialSpec("graphite", "Graphite", 0x4C5058, 1750F, 1,
				640F, 9.2F, 0.10F, 0.10F, 1.00F, 1.20F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotGraphite", "dustGraphite" }, ModItems.ingot_graphite);

		reg(new MaterialSpec("silicon", "Silicon", 0x7A8496, 1320F, 1,
				520F, 8.8F, 0.08F, 0.08F, 0.85F, 1.12F, DamageAffinity.ARC, 0.20F),
				new String[] { "billetSilicon", "ingotSilicon", "dustSilicon" }, ModItems.billet_silicon);

		reg(new MaterialSpec("sulfur", "Sulfur", 0xE6D84E, 650F, 1,
				260F, 9.5F, 0.04F, 0.10F, 0.55F, 0.80F, DamageAffinity.ACID, 0.48F),
				new String[] { "dustSulfur" }, ModItems.sulfur);

		reg(new MaterialSpec("calcium", "Calcium", 0xE8EAE2, 840F, 1,
				340F, 7.6F, 0.06F, 0.05F, 0.85F, 1.05F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotCalcium", "dustCalcium" }, ModItems.ingot_calcium);

		reg(new MaterialSpec("nickel", "Nickel", 0xC4C2B0, 1450F, 1,
				760F, 9.6F, 0.04F, 0.08F, 1.25F, 1.25F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotNickel", "dustNickel" });

		reg(new MaterialSpec("steel", "Steel", 0x9AA2AE, 1480F, 1,
				950F, 11.5F, 0.02F, 0.10F, 1.35F, 1.32F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotSteel", "dustSteel", "plateSteel" }, ModItems.ingot_steel, ModItems.powder_steel);

		reg(new MaterialSpec("gunmetal", "Gunmetal", 0x6C5C52, 1280F, 1,
				820F, 11.0F, 0.04F, 0.10F, 1.25F, 1.20F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotGunMetal", "plateGunMetal" }, ModItems.ingot_gunmetal);

		// ================= Tier 2 (2 阶：钴锻造砧) =================
		reg(new MaterialSpec("titanium", "Titanium", 0xC6D2E0, 1660F, 2,
				1400F, 13.5F, 0.16F, 0.14F, 1.55F, 1.35F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotTitanium", "dustTitanium", "plateTitanium" }, ModItems.ingot_titanium, ModItems.powder_titanium);

		reg(new MaterialSpec("tungsten", "Tungsten", 0x586270, 2450F, 2,
				2800F, 21.0F, -0.10F, 0.22F, 1.70F, 1.35F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotTungsten", "dustTungsten" }, ModItems.ingot_tungsten, ModItems.powder_tungsten);

		reg(new MaterialSpec("cobalt", "Cobalt", 0x4A88F0, 1580F, 2,
				2400F, 17.5F, 0.14F, 0.16F, 1.30F, 1.15F, DamageAffinity.ARC, 0.42F),
				new String[] { "ingotCobalt", "dustCobalt", "billetCobalt" }, ModItems.ingot_cobalt, ModItems.powder_cobalt);

		reg(new MaterialSpec("beryllium", "Beryllium", 0xA8C89E, 1420F, 2,
				1500F, 15.0F, 0.20F, 0.15F, 1.10F, 1.00F, DamageAffinity.RADIATION, 0.28F),
				new String[] { "ingotBeryllium", "dustBeryllium", "billetBeryllium" }, ModItems.ingot_beryllium);

		reg(new MaterialSpec("durasteel", "High-Speed Steel", 0x7A8490, 1680F, 2,
				2600F, 18.5F, 0.10F, 0.18F, 1.65F, 1.35F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotDuraSteel", "ingotHighSpeedSteel", "dustDuraSteel" }, ModItems.ingot_dura_steel);

		reg(new MaterialSpec("stainless", "Stainless Steel", 0xCFD8E2, 1520F, 2,
				2200F, 15.5F, 0.06F, 0.14F, 1.60F, 1.40F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotStainlessSteel", "plateStainlessSteel" });

		reg(new MaterialSpec("weaponsteel", "Weapon Steel", 0x525A66, 1720F, 2,
				3100F, 22.0F, 0.06F, 0.22F, 1.60F, 1.30F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotWeaponSteel", "plateWeaponSteel" }, ModItems.ingot_weaponsteel);

		reg(new MaterialSpec("boron", "Boron", 0x3D4048, 2070F, 2,
				1900F, 16.5F, 0.04F, 0.20F, 1.25F, 1.25F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotBoron", "dustBoron" }, ModItems.ingot_boron);

		reg(new MaterialSpec("cadmium", "Cadmium", 0x7D8B9C, 820F, 2,
				1300F, 14.5F, 0.04F, 0.12F, 1.20F, 1.28F, DamageAffinity.ACID, 0.25F),
				new String[] { "ingotCadmium", "dustCadmium" }, ModItems.ingot_cadmium);

		reg(new MaterialSpec("tantalum", "Tantalum", 0x6B7484, 2950F, 2,
				2900F, 19.5F, 0.00F, 0.20F, 1.75F, 1.40F, DamageAffinity.ARC, 0.25F),
				new String[] { "ingotTantalum", "gemTantalum", "dustTantalum" }, ModItems.ingot_tantalium, ModItems.gem_tantalium);

		reg(new MaterialSpec("niobium", "Niobium", 0x9AA6BC, 2470F, 2,
				2500F, 18.0F, 0.06F, 0.18F, 1.65F, 1.35F, DamageAffinity.ARC, 0.30F),
				new String[] { "ingotNiobium", "dustNiobium" }, ModItems.ingot_niobium);

		reg(new MaterialSpec("zirconium", "Zirconium", 0xC8C0B4, 1850F, 2,
				2100F, 16.0F, 0.08F, 0.16F, 1.50F, 1.30F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotZirconium", "billetZirconium", "dustZirconium" }, ModItems.ingot_zirconium);

		reg(new MaterialSpec("arsenic", "Arsenic", 0x8A7A6E, 920F, 2,
				1050F, 15.5F, 0.08F, 0.16F, 0.85F, 0.88F, DamageAffinity.ACID, 0.50F),
				new String[] { "ingotArsenic", "dustArsenic" }, ModItems.ingot_arsenic);

		reg(new MaterialSpec("gallium", "Gallium", 0xB8CCE0, 720F, 2,
				1200F, 14.0F, 0.16F, 0.14F, 1.15F, 1.15F, DamageAffinity.ARC, 0.32F),
				new String[] { "ingotGallium", "dustGallium" });

		reg(new MaterialSpec("uranium", "Uranium", 0x6EE062, 1400F, 2,
				2600F, 24.0F, -0.06F, 0.22F, 1.15F, 0.80F, DamageAffinity.RADIATION, 0.65F),
				new String[] { "ingotUranium", "ingotUranium238", "dustUranium", "billetUranium" },
				ModItems.ingot_uranium, ModItems.ingot_u238, ModItems.billet_u238);

		reg(new MaterialSpec("u235", "Uranium-235", 0x7CFF66, 1480F, 2,
				3200F, 30.0F, -0.04F, 0.26F, 1.15F, 0.72F, DamageAffinity.RADIATION, 0.78F),
				new String[] { "ingotUranium235", "ingotU235", "billetU235" },
				ModItems.ingot_u235, ModItems.billet_u235);

		reg(new MaterialSpec("u233", "Uranium-233", 0x88FF7A, 1500F, 2,
				3300F, 32.0F, -0.02F, 0.28F, 1.15F, 0.70F, DamageAffinity.RADIATION, 0.80F),
				new String[] { "ingotUranium233", "ingotU233", "billetU233" },
				ModItems.ingot_u233, ModItems.billet_u233);

		reg(new MaterialSpec("thorium", "Thorium", 0x9C7A52, 1680F, 2,
				2200F, 19.0F, -0.02F, 0.18F, 1.25F, 0.92F, DamageAffinity.RADIATION, 0.42F),
				new String[] { "ingotThorium", "ingotTh232", "dustThorium" }, ModItems.ingot_th232, ModItems.billet_th232);

		reg(new MaterialSpec("diamond", "Diamond", 0x6EF0F0, 2100F, 2,
				2200F, 18.0F, 0.12F, 0.26F, 0.95F, 1.05F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "gemDiamond", "dustDiamond" }, Items.diamond, ModItems.powder_diamond);

		reg(new MaterialSpec("phosphorus", "White Phosphorus", 0xF0E6A8, 860F, 2,
				1100F, 20.0F, 0.10F, 0.18F, 0.55F, 0.58F, DamageAffinity.FIRE, 0.78F),
				new String[] { "ingotPhosphorus", "dustPhosphorus" }, ModItems.ingot_phosphorus, ModItems.powder_fire);

		// ================= Tier 3 (3 阶：Desh 锻造砧) =================
		reg(new MaterialSpec("desh", "Desh", 0xD8503C, 1780F, 3,
				3200F, 24.0F, 0.08F, 0.18F, 1.45F, 1.18F, DamageAffinity.FIRE, 0.45F),
				new String[] { "ingotDesh", "dustDesh" }, ModItems.ingot_desh, ModItems.powder_desh);

		reg(new MaterialSpec("saturnite", "Saturnite", 0x86A4C4, 1720F, 3,
				3000F, 25.0F, 0.10F, 0.20F, 1.48F, 1.22F, DamageAffinity.FIRE, 0.50F),
				new String[] { "ingotSaturnite", "plateSaturnite" }, ModItems.ingot_saturnite);

		reg(new MaterialSpec("magnetized_tungsten", "Magnetized Tungsten", 0x4E687A, 2550F, 3,
				3600F, 28.0F, -0.04F, 0.26F, 1.65F, 1.22F, DamageAffinity.ARC, 0.52F),
				new String[] { "ingotMagnetizedTungsten", "dustMagnetizedTungsten" }, ModItems.ingot_magnetized_tungsten);

		reg(new MaterialSpec("advanced_alloy", "Advanced Alloy", 0xE88238, 1620F, 3,
				4200F, 26.0F, 0.06F, 0.18F, 1.55F, 1.28F, DamageAffinity.FIRE, 0.35F),
				new String[] { "ingotAdvancedAlloy", "plateAdvancedAlloy", "dustAdvancedAlloy" },
				com.makentmgreatagain.init.ModItems.ingot_advanced_alloy);

		reg(new MaterialSpec("palladium", "Palladium", 0xDCE4EC, 1555F, 3,
				3600F, 29.0F, 0.16F, 0.24F, 1.55F, 1.30F, DamageAffinity.ARC, 0.40F),
				new String[] { "ingotPalladium", "dustPalladium" });

		reg(new MaterialSpec("iridium", "Iridium", 0xB8C8DC, 2460F, 3,
				4800F, 32.0F, 0.04F, 0.28F, 1.85F, 1.38F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotIridium", "dustIridium" });

		reg(new MaterialSpec("meteorite", "Meteorite", 0x62506E, 2100F, 3,
				4000F, 31.0F, 0.02F, 0.24F, 1.50F, 1.10F, DamageAffinity.FIRE, 0.40F),
				new String[] { "ingotMeteorite" }, ModItems.ingot_meteorite);

		reg(new MaterialSpec("chainsteel", "Chainsteel", 0x5C5E68, 2200F, 3,
				4600F, 34.0F, -0.08F, 0.26F, 1.80F, 1.25F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotChainSteel" }, ModItems.ingot_chainsteel);

		reg(new MaterialSpec("plutonium", "Plutonium", 0x88F098, 1280F, 3,
				3000F, 34.0F, -0.04F, 0.26F, 0.96F, 0.64F, DamageAffinity.RADIATION, 0.82F),
				new String[] { "ingotPlutonium", "ingotPu239", "ingotPu238", "ingotPu240", "dustPlutonium", "billetPu239", "billetPu238" },
				ModItems.ingot_plutonium, ModItems.ingot_pu239, ModItems.ingot_pu238, ModItems.billet_pu239, ModItems.billet_pu238);

		reg(new MaterialSpec("tc99", "Technetium-99", 0xA8C8D0, 2150F, 3,
				3400F, 32.0F, 0.06F, 0.24F, 1.25F, 0.82F, DamageAffinity.RADIATION, 0.62F),
				new String[] { "ingotTechnetium", "billetTechnetium", "ingotTc99" }, ModItems.ingot_technetium);

		reg(new MaterialSpec("sr90", "Strontium-90", 0xD8E89E, 1180F, 3,
				2900F, 35.0F, 0.04F, 0.22F, 1.00F, 0.68F, DamageAffinity.RADIATION, 0.76F),
				new String[] { "ingotStrontium90", "ingotSr90", "billetSr90" }, ModItems.ingot_sr90, ModItems.billet_sr90);

		reg(new MaterialSpec("neptunium", "Neptunium", 0x62C2B0, 1520F, 3,
				4200F, 44.0F, 0.04F, 0.28F, 1.12F, 0.68F, DamageAffinity.RADIATION, 0.78F),
				new String[] { "ingotNeptunium", "billetNeptunium" }, ModItems.ingot_neptunium, ModItems.billet_neptunium);

		reg(new MaterialSpec("americium", "Americium", 0x8E8EA0, 1580F, 3,
				4400F, 48.0F, 0.04F, 0.30F, 1.15F, 0.64F, DamageAffinity.RADIATION, 0.82F),
				new String[] { "ingotAmericium241", "ingotAmericium242", "billetAm241", "billetAm242" },
				ModItems.ingot_am241, ModItems.ingot_am242, ModItems.billet_am241, ModItems.billet_am242);

		reg(new MaterialSpec("ra226", "Radium-226", 0x98FFBA, 1350F, 3,
				3600F, 46.0F, 0.10F, 0.28F, 1.00F, 0.62F, DamageAffinity.RADIATION, 0.85F),
				new String[] { "ingotRa226", "billetRa226" }, ModItems.ingot_ra226, ModItems.billet_ra226);

		reg(new MaterialSpec("gaas", "Gallium Arsenide", 0x6E7AA8, 1240F, 3,
				3100F, 33.0F, 0.18F, 0.26F, 1.15F, 1.08F, DamageAffinity.ARC, 0.56F),
				new String[] { "ingotGalliumArsenide", "billetGalliumArsenide" });

		reg(new MaterialSpec("lanthanium", "Lanthanum", 0xA8C0E8, 1350F, 3,
				3500F, 36.0F, 0.10F, 0.24F, 1.25F, 0.90F, DamageAffinity.ARC, 0.45F),
				new String[] { "ingotLanthanum", "ingotLanthanium" }, ModItems.ingot_lanthanium);

		reg(new MaterialSpec("actinium", "Actinium", 0x70E8F0, 1480F, 3,
				3800F, 44.0F, 0.10F, 0.28F, 1.05F, 0.66F, DamageAffinity.RADIATION, 0.82F),
				new String[] { "ingotActinium" }, ModItems.ingot_actinium);

		reg(new MaterialSpec("mercury", "Mercury", 0xD0D8E2, 600F, 3,
				2400F, 30.0F, 0.18F, 0.22F, 0.90F, 0.85F, DamageAffinity.ACID, 0.55F),
				new String[] { "ingotMercury" }, ModItems.ingot_mercury);

		reg(new MaterialSpec("mud", "Solidified Watz", 0x5C6B3C, 1150F, 3,
				2800F, 36.0F, -0.04F, 0.30F, 1.05F, 0.72F, DamageAffinity.ACID, 0.78F),
				new String[] { "ingotMud" }, ModItems.ingot_mud);

		reg(new MaterialSpec("lava", "Lava", 0xFF6A1A, 1950F, 3,
				3200F, 38.0F, 0.04F, 0.24F, 1.10F, 0.76F, DamageAffinity.FIRE, 0.88F),
				new String[] { "ingotLava" });

		reg(new MaterialSpec("acid_gland", "Europa Acid Gland", 0x86E842, 1180F, 3,
				3200F, 38.0F, 0.16F, 0.40F, 1.05F, 0.88F, DamageAffinity.ACID, 0.92F),
				null,
				com.makentmgreatagain.init.ModItems.centipede_venom_gland,
				com.makentmgreatagain.init.ModItems.pitcher_acid_gland);

		reg(new MaterialSpec("peek", "PEEK", 0xD6C296, 1380F, 3,
				4500F, 26.0F, 0.22F, 0.16F, 1.95F, 1.45F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotPEEK", "dustPEEK" },
				com.makentmgreatagain.init.ModItems.ingot_peek,
				com.makentmgreatagain.init.ModItems.powder_peek);

		// 锆钛耐蚀合金：3 阶热工耐蚀中坚材料，补齐钢/钛与 4 阶碳化钨之间的空档
		reg(new MaterialSpec("zircaloy_ti", "Zircaloy-Ti", 0x5B9E98, 1680F, 3,
				4100F, 34.0F, 0.10F, 0.24F, 1.52F, 1.32F, DamageAffinity.FIRE, 0.42F),
				new String[] { "ingotZircaloyTi", "dustZircaloyTi" },
				com.makentmgreatagain.init.ModItems.ingot_zircaloy_ti,
				com.makentmgreatagain.init.ModItems.powder_zircaloy_ti);

		// ================= Tier 4 (4 阶：铀铁合金锻造砧) =================
		reg(new MaterialSpec("ferrouranium", "Ferrouranium", 0x628A62, 1560F, 4,
				4200F, 38.0F, -0.05F, 0.26F, 1.45F, 1.02F, DamageAffinity.RADIATION, 0.50F),
				new String[] { "ingotFerrouranium" }, ModItems.ingot_ferrouranium);

		reg(new MaterialSpec("tcalloy", "Tc-99 Alloy", 0xB8C6D8, 1850F, 4,
				4600F, 36.0F, 0.08F, 0.24F, 1.55F, 1.24F, DamageAffinity.ACID, 0.35F),
				new String[] { "ingotTechnetiumSteel", "ingotTCAlloy" }, ModItems.ingot_tcalloy);

		reg(new MaterialSpec("cdalloy", "Cadmium Steel", 0x8C9EB2, 1760F, 4,
				4500F, 35.0F, 0.06F, 0.22F, 1.60F, 1.38F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotCadmiumSteel", "ingotCDAlloy" }, ModItems.ingot_cdalloy);

		reg(new MaterialSpec("meteorite_forged", "Forged Meteorite", 0x4A3A5C, 2500F, 4,
				6400F, 50.0F, 0.04F, 0.34F, 1.90F, 1.28F, DamageAffinity.FIRE, 0.52F),
				new String[] { "ingotMeteoriteForged" }, ModItems.ingot_meteorite_forged);

		reg(new MaterialSpec("bscco", "BSCCO Superconductor", 0x4E8CD8, 1950F, 4,
				5200F, 48.0F, 0.20F, 0.32F, 1.50F, 1.24F, DamageAffinity.ARC, 0.78F),
				new String[] { "ingotBSCCO" }, ModItems.ingot_bscco);

		reg(new MaterialSpec("cft", "Crystalline Fullerite", 0x363A46, 2800F, 4,
				6800F, 46.0F, 0.16F, 0.36F, 1.95F, 1.35F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotCFT", "ingotFullerene" }, ModItems.ingot_cft);

		reg(new MaterialSpec("tungsten_carbide", "Tungsten Carbide", 0x444C58, 2850F, 4,
				6800F, 52.0F, -0.06F, 0.40F, 2.10F, 1.42F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotTungstenCarbide" },
				com.makentmgreatagain.init.ModItems.powder_cobalt_tungsten_ingot);

		reg(new MaterialSpec("starmetal", "Starmetal", 0x6CA8FF, 2400F, 4,
				5200F, 44.0F, 0.16F, 0.32F, 1.70F, 1.25F, DamageAffinity.ARC, 0.68F),
				new String[] { "ingotStarmetal", "ingotStar" }, ModItems.ingot_starmetal);

		reg(new MaterialSpec("australium", "Australium", 0xFFD93B, 1980F, 4,
				5000F, 42.0F, 0.24F, 0.28F, 1.55F, 1.30F, DamageAffinity.ARC, 0.45F),
				new String[] { "ingotAustralium", "dustAustralium" }, ModItems.ingot_australium);

		reg(new MaterialSpec("bismuth", "Bismuth", 0xB89CE0, 1450F, 4,
				5200F, 36.0F, 0.06F, 0.24F, 1.65F, 1.50F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotBismuth", "billetBismuth" }, ModItems.ingot_bismuth, ModItems.billet_bismuth);

		// 铂：仅匹配本附属独立矿辞 MngaPlatinum 与本附属物品
		reg(new MaterialSpec("platinum", "Platinum", 0xE2ECF4, 2050F, 4,
				5800F, 44.0F, 0.18F, 0.30F, 1.70F, 1.42F, DamageAffinity.ARC, 0.38F),
				new String[] { "ingotMngaPlatinum", "dustMngaPlatinum" },
				com.makentmgreatagain.init.ModItems.ingot_platinum, com.makentmgreatagain.init.ModItems.powder_platinum);

		reg(new MaterialSpec("erbium", "Erbium", 0xE892C8, 1920F, 4,
				4800F, 42.0F, 0.14F, 0.28F, 1.45F, 1.22F, DamageAffinity.ARC, 0.55F),
				new String[] { "ingotErbium", "dustErbium" },
				com.makentmgreatagain.init.ModItems.ingot_erbium, com.makentmgreatagain.init.ModItems.powder_erbium);

		reg(new MaterialSpec("cobalt60", "Cobalt-60", 0x3C9EFF, 1700F, 4,
				4500F, 52.0F, 0.10F, 0.30F, 1.20F, 0.60F, DamageAffinity.RADIATION, 0.88F),
				new String[] { "ingotCo60", "billetCo60" }, ModItems.ingot_co60, ModItems.billet_co60);

		reg(new MaterialSpec("au198", "Gold-198", 0xFFE45E, 1420F, 4,
				4400F, 68.0F, 0.22F, 0.32F, 1.15F, 0.54F, DamageAffinity.RADIATION, 0.96F),
				new String[] { "ingotAu198", "billetAu198", "dustAu198", "ingotGold198" },
				ModItems.ingot_au198, ModItems.billet_au198, ModItems.powder_au198);

		reg(new MaterialSpec("polonium", "Polonium-210", 0xA8FF6E, 1380F, 4,
				3800F, 58.0F, 0.12F, 0.32F, 0.90F, 0.48F, DamageAffinity.RADIATION, 0.94F),
				new String[] { "ingotPolonium", "billetPolonium" }, ModItems.ingot_polonium, ModItems.billet_polonium);

		reg(new MaterialSpec("pb209", "Lead-209", 0x6A7596, 1260F, 4,
				4100F, 50.0F, -0.06F, 0.28F, 1.30F, 0.88F, DamageAffinity.RADIATION, 0.72F),
				new String[] { "ingotLead209", "ingotPb209", "billetPb209" }, ModItems.ingot_pb209, ModItems.billet_pb209);

		reg(new MaterialSpec("u238m2", "Metastable U238-2", 0x5CE878, 1680F, 4,
				4800F, 54.0F, 0.00F, 0.32F, 1.25F, 0.76F, DamageAffinity.RADIATION, 0.80F),
				new String[] { "ingotU238m2" }, ModItems.ingot_u238m2);

		reg(new MaterialSpec("schraranium", "Schraranium", 0x5EE0CC, 2100F, 4,
				5500F, 52.0F, 0.08F, 0.34F, 1.45F, 0.96F, DamageAffinity.ARC, 0.55F),
				new String[] { "ingotSchraranium" }, ModItems.ingot_schraranium);

		reg(new MaterialSpec("threx", "Threx", 0x985CE8, 2500F, 4,
				9600F, 62.0F, 0.02F, 0.36F, 2.25F, 1.50F, DamageAffinity.RADIATION, 0.48F),
				new String[] { "ingotThrex", "dustThrex" },
				com.makentmgreatagain.init.ModItems.ingot_threx, com.makentmgreatagain.init.ModItems.powder_threx);

		reg(new MaterialSpec("aerogel", "Aerogel", 0xB8F0FF, 2300F, 4,
				5400F, 38.0F, 0.30F, 0.24F, 1.80F, 1.45F, DamageAffinity.ARC, 0.35F),
				new String[] { "ingotAerogel" }, com.makentmgreatagain.init.ModItems.ingot_aerogel);

		reg(new MaterialSpec("helium", "Solid Helium", 0x9AEFFF, 1600F, 4,
				4200F, 36.0F, 0.32F, 0.24F, 1.55F, 1.38F, DamageAffinity.ARC, 0.42F),
				new String[] { "ingotHelium" }, com.makentmgreatagain.init.ModItems.ingot_helium);

		reg(new MaterialSpec("chitin_plate", "Heavy Carapace", 0x6E825A, 1550F, 4,
				6200F, 40.0F, 0.06F, 0.28F, 1.95F, 1.35F, DamageAffinity.ACID, 0.48F),
				null, com.makentmgreatagain.init.ModItems.centipede_chitin_plate);

		// ================= Tier 5 (5 阶：铋青铜锻造砧) =================
		reg(new MaterialSpec("combine_steel", "CMB Steel", 0x4E5C7E, 2350F, 5,
				9200F, 62.0F, 0.06F, 0.38F, 2.05F, 1.45F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotCombineSteel", "plateCombineSteel", "dustCombineSteel" }, ModItems.ingot_combine_steel);

		reg(new MaterialSpec("osmiridium", "Osmiridium", 0x8AD0E8, 2700F, 5,
				9800F, 68.0F, 0.04F, 0.42F, 2.25F, 1.42F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotOsmiridium" }, ModItems.ingot_osmiridium);

		reg(new MaterialSpec("schrabidium", "Schrabidium", 0x7CEEFF, 2650F, 5,
				11500F, 84.0F, 0.14F, 0.48F, 1.90F, 1.12F, DamageAffinity.ARC, 0.82F),
				new String[] { "ingotSchrabidium", "dustSchrabidium", "billetSchrabidium" },
				ModItems.ingot_schrabidium, ModItems.powder_schrabidium, ModItems.billet_schrabidium);

		reg(new MaterialSpec("schrabidate", "Ferric Schrabidate", 0x4EC0D4, 2750F, 5,
				12500F, 78.0F, 0.08F, 0.44F, 2.15F, 1.32F, DamageAffinity.ARC, 0.65F),
				new String[] { "ingotSchrabidate", "dustSchrabidate" }, ModItems.ingot_schrabidate);

		reg(new MaterialSpec("solinium", "Solinium-327", 0x4E8E9E, 2550F, 5,
				12000F, 96.0F, 0.10F, 0.52F, 1.60F, 0.72F, DamageAffinity.RADIATION, 0.92F),
				new String[] { "ingotSolinium", "billetSolinium" }, ModItems.ingot_solinium, ModItems.billet_solinium);

		reg(new MaterialSpec("curium", "Curium", 0xC8A8F0, 2200F, 5,
				9600F, 82.0F, 0.06F, 0.44F, 1.45F, 0.72F, DamageAffinity.RADIATION, 0.88F),
				new String[] { "ingotCurium", "ingotCm244", "ingotCm245", "billetCm244", "billetCm245" });

		reg(new MaterialSpec("bk247", "Berkelium-247", 0x9EE8A2, 2250F, 5,
				10200F, 88.0F, 0.08F, 0.46F, 1.40F, 0.68F, DamageAffinity.RADIATION, 0.90F),
				new String[] { "ingotBerkelium247", "ingotBk247", "billetBk247" });

		reg(new MaterialSpec("californium", "Californium", 0xB8FF70, 2300F, 5,
				10800F, 94.0F, 0.08F, 0.48F, 1.35F, 0.60F, DamageAffinity.RADIATION, 0.94F),
				new String[] { "ingotCalifornium251", "ingotCalifornium252", "ingotCf251", "ingotCf252", "billetCf251", "billetCf252" });

		reg(new MaterialSpec("einsteinium", "Einsteinium", 0xD87EFF, 2400F, 5,
				11200F, 102.0F, 0.10F, 0.50F, 1.30F, 0.56F, DamageAffinity.RADIATION, 0.96F),
				new String[] { "ingotEinsteinium253", "ingotEs253", "billetEs253" });

		reg(new MaterialSpec("weidanium", "Weidanium", 0xE89C4E, 2500F, 5,
				11800F, 86.0F, 0.12F, 0.44F, 1.75F, 1.15F, DamageAffinity.FIRE, 0.65F),
				new String[] { "ingotWeidanium" });

		reg(new MaterialSpec("reiium", "Reiium", 0x5EB8FF, 2550F, 5,
				12000F, 90.0F, 0.16F, 0.46F, 1.70F, 1.18F, DamageAffinity.ARC, 0.72F),
				new String[] { "ingotReiium" });

		reg(new MaterialSpec("unobtainium", "Unobtainium", 0x7A6EFF, 2700F, 5,
				14000F, 92.0F, 0.10F, 0.48F, 2.00F, 1.35F, DamageAffinity.TRUE_DMG, 0.55F),
				new String[] { "ingotUnobtainium" });

		reg(new MaterialSpec("daffergon", "Daffergon", 0xE8D858, 2600F, 5,
				12200F, 88.0F, 0.18F, 0.44F, 1.70F, 1.20F, DamageAffinity.ARC, 0.65F),
				new String[] { "ingotDaffergon" });

		reg(new MaterialSpec("verticium", "Verticium", 0x62E89E, 2650F, 5,
				12400F, 90.0F, 0.14F, 0.46F, 1.75F, 1.22F, DamageAffinity.ACID, 0.68F),
				new String[] { "ingotVerticium" });

		reg(new MaterialSpec("helicopter", "Crashproof Alloy", 0xF2B840, 2600F, 5,
				24000F, 76.0F, 0.16F, 0.38F, 2.40F, 1.48F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotHelicopter" }, com.makentmgreatagain.init.ModItems.ingot_helicopter);

		reg(new MaterialSpec("xen_crystal", "Xen Crystal", 0xC864FF, 2800F, 5,
				13500F, 118.0F, 0.24F, 0.54F, 1.45F, 0.78F, DamageAffinity.ARC, 0.88F),
				null,
				com.makentmgreatagain.init.ModItems.crystal_xen_metastable,
				com.makentmgreatagain.init.ModItems.crystal_xen);

		// ================= Tier 6 (6 阶：CMB 钢锻造砧) =================
		reg(new MaterialSpec("euphemium", "Euphemium", 0xFF9EE0, 2900F, 6,
				16500F, 120.0F, 0.22F, 0.56F, 2.20F, 1.25F, DamageAffinity.TRUE_DMG, 0.82F),
				new String[] { "ingotEuphemium", "dustEuphemium" }, ModItems.ingot_euphemium, ModItems.powder_euphemium);

		reg(new MaterialSpec("dineutronium", "Dineutronium", 0x62728A, 3400F, 6,
				22000F, 148.0F, -0.06F, 0.62F, 2.50F, 1.40F, DamageAffinity.TRUE_DMG, 0.78F),
				new String[] { "ingotDineutronium", "dustDineutronium" }, ModItems.ingot_dineutronium, ModItems.powder_dineutronium);

		reg(new MaterialSpec("tetraneutronium", "Tetraneutronium", 0x4E607A, 3500F, 6,
				25000F, 162.0F, -0.04F, 0.65F, 2.50F, 1.42F, DamageAffinity.TRUE_DMG, 0.84F),
				new String[] { "ingotTetraneutronium" });

		reg(new MaterialSpec("condensed_neutronium", "Condensed Neutronium", 0x7A94B8, 3550F, 6,
				28000F, 178.0F, 0.04F, 0.66F, 2.50F, 1.45F, DamageAffinity.HP_CUT, 0.84F),
				null, com.makentmgreatagain.init.ModItems.ingot_condensed_neutronium);

		reg(new MaterialSpec("balefire_gold", "Balefire Gold", 0x9EFF4E, 2600F, 6,
				11000F, 112.0F, 0.16F, 0.48F, 1.35F, 0.52F, DamageAffinity.FIRE, 0.95F),
				new String[] { "ingotBalefireGold", "billetBalefireGold" }, ModItems.billet_balefire_gold, ModItems.egg_balefire_shard);

		reg(new MaterialSpec("electronium", "Electronium", 0x72E4FF, 3200F, 6,
				19500F, 152.0F, 0.24F, 0.58F, 1.85F, 1.15F, DamageAffinity.ARC, 0.96F),
				new String[] { "ingotElectronium" }, ModItems.ingot_electronium);

		reg(new MaterialSpec("gh336", "Gh336", 0xB8E078, 3150F, 6,
				17500F, 144.0F, 0.12F, 0.56F, 1.75F, 0.85F, DamageAffinity.RADIATION, 0.92F),
				new String[] { "ingotGh336", "ingotGhiorsium", "billetGh336" }, ModItems.ingot_gh336);

		reg(new MaterialSpec("hafnium", "Hafnium Ceramic", 0x9AA0AE, 3300F, 6,
				21000F, 136.0F, 0.04F, 0.54F, 2.35F, 1.42F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotHafnium", "dustHafnium" });

		reg(new MaterialSpec("gwenium", "Gwenium", 0xFF7AE0, 3350F, 6,
				24000F, 168.0F, 0.18F, 0.64F, 2.05F, 1.10F, DamageAffinity.TRUE_DMG, 0.88F),
				new String[] { "ingotGwenium" });

		reg(new MaterialSpec("tennessine", "Tennessine", 0xB858FF, 3250F, 6,
				18500F, 164.0F, 0.16F, 0.62F, 1.45F, 0.68F, DamageAffinity.ACID, 0.94F),
				new String[] { "ingotTennessine" });

		reg(new MaterialSpec("digamma", "Digamma", 0xFF3642, 3100F, 6,
				18000F, 172.0F, 0.12F, 0.72F, 1.15F, 0.28F, DamageAffinity.HP_CUT, 1.00F),
				new String[] { "ingotDigamma", "dustDigamma" },
				ModItems.powder_magic, ModItems.particle_digamma);

		reg(new MaterialSpec("tc388", "Tx-388", 0xFF66B8, 3600F, 6,
				32000F, 205.0F, 0.10F, 0.72F, 1.90F, 0.65F, DamageAffinity.TRUE_DMG, 0.96F),
				null,
				com.makentmgreatagain.init.ModItems.ingot_tc388,
				com.makentmgreatagain.init.ModItems.powder_tc388);

		// 兼容原版/航天版反射补齐（缺失字段静默跳过，绝不崩服）
		regCompatItem("digamma", "ingot_digamma");
		regCompatItem("digamma", "billet_digamma");
		regCompatItem("zinc", "powder_zinc");
		regCompatItem("zinc", "ingot_zinc");
		regCompatItem("advanced_alloy", "plate_advanced_alloy");
		regCompatItem("nickel", "ingot_nickel");
		regCompatItem("nickel", "powder_nickel");
		regCompatItem("stainless", "ingot_stainless");
		regCompatItem("stainless", "plate_stainless");
		regCompatItem("gallium", "ingot_gallium");
		regCompatItem("gallium", "powder_gallium");
		regCompatItem("palladium", "ingot_palladium");
		regCompatItem("palladium", "powder_palladium");
		regCompatItem("iridium", "ingot_iridium");
		regCompatItem("gaas", "ingot_gaas");
		regCompatItem("gaas", "billet_gaas");
		regCompatItem("lava", "ingot_lava");
		regCompatItem("curium", "ingot_cm242");
		regCompatItem("curium", "ingot_cm243");
		regCompatItem("curium", "ingot_cm244");
		regCompatItem("curium", "ingot_cm245");
		regCompatItem("curium", "ingot_cm246");
		regCompatItem("curium", "ingot_cm247");
		regCompatItem("curium", "ingot_cm_fuel");
		regCompatItem("curium", "ingot_cm_mix");
		regCompatItem("bk247", "ingot_bk247");
		regCompatItem("californium", "ingot_cf251");
		regCompatItem("californium", "ingot_cf252");
		regCompatItem("einsteinium", "ingot_es253");
		regCompatItem("einsteinium", "ingot_es255");
		regCompatItem("weidanium", "ingot_weidanium");
		regCompatItem("reiium", "ingot_reiium");
		regCompatItem("unobtainium", "ingot_unobtainium");
		regCompatItem("daffergon", "ingot_daffergon");
		regCompatItem("verticium", "ingot_verticium");
		regCompatItem("tetraneutronium", "ingot_tetraneutronium");
		regCompatItem("hafnium", "ingot_hafnium");
		regCompatItem("gwenium", "ingot_gwenium");
		regCompatItem("tennessine", "ingot_tennessine");
	}

	/** 从单个 HBM 原料中提取全部危害：保留非破坏危害，并将地形破坏类危害归并到 destructive 当量。 */
	public static HazardBundle extractHazards(ItemStack stack) {
		HazardBundle hb = new HazardBundle();
		if(stack == null || stack.getItem() == null) return hb;
		try {
			// ItemDigamma（如迪伽马粒子）不走 HazardSystem，在 onUpdate 每 tick 施加 1/60 DRX（约 0.333 DRX/s）
			Item item = stack.getItem();
			if(item == ModItems.particle_digamma || "ItemDigamma".equals(item.getClass().getSimpleName())) {
				hb.digamma += (1.0F / 3.0F);
			}

			// 必须遍历 getHazardsFromStack 并用 instanceof 判定类型，因为 CompositeTankHazardGuard
			// 已将 HOT / BLINDING / EXPLOSIVE / HYDROACTIVE 包装为子类实例
			List<HazardEntry> entries = HazardSystem.getHazardsFromStack(stack);
			if(entries != null && !entries.isEmpty()) {
				List<HazardTypeBase> seen = new ArrayList<HazardTypeBase>(entries.size());
				for(int i = 0; i < entries.size(); i++) {
					HazardEntry entry = entries.get(i);
					if(entry == null) continue;
					HazardTypeBase type = entry.getType();
					if(type == null || seen.contains(type)) continue;
					seen.add(type);

					float lvl = HazardSystem.getHazardLevelFromStack(stack, type);
					if(lvl <= 0.0F) continue;

					if(type instanceof HazardTypeRadiation) {
						hb.rad += lvl;
					} else if(type instanceof HazardTypeDigamma) {
						hb.digamma += lvl;
					} else if(type instanceof HazardTypeHot) {
						hb.hot = Math.max(hb.hot, lvl);
					} else if(type instanceof HazardTypeBlinding) {
						hb.blinding += lvl;
					} else if(type instanceof HazardTypeExplosive) {
						// 地形破坏 / 爆炸类危害：绝不直接挂在剑上炸地形，统一折算进 destructive 转为高阶战斗属性
						hb.destructive += lvl * 2.5F;
					} else if(type instanceof HazardTypeHydroactive) {
						hb.destructive += lvl * 2.2F;
					} else if(type instanceof HazardTypeAsbestos) {
						hb.destructive += lvl * 0.45F;
					} else if(type instanceof HazardTypeCoal) {
						hb.destructive += lvl * 0.30F;
					}
				}
			}

			// 常见直接爆炸物兜底（如火药/TNT/C4/塞姆汀/白磷等未挂 HazardTypeExplosive 的物品）
			if(item == Items.gunpowder) hb.destructive += 2.5F;
			else if(item == Items.fire_charge || item == ModItems.powder_fire) hb.destructive += 3.0F;
			else if(item == ModItems.ingot_phosphorus) { hb.hot = Math.max(hb.hot, 4.0F); hb.destructive += 4.0F; }
			else if(item == ModItems.ball_dynamite || item == ModItems.stick_dynamite) hb.destructive += 6.0F;
			else if(item == ModItems.ball_tnt || item == ModItems.stick_tnt) hb.destructive += 8.0F;
			else if(item == ModItems.ingot_semtex || item == ModItems.stick_semtex) hb.destructive += 12.0F;
			else if(item == ModItems.ingot_c4 || item == ModItems.stick_c4) hb.destructive += 16.0F;
		} catch(Throwable ignored) {}
		return hb;
	}

	/** 兼容旧存档尚未写入 HazTracked 的坯料/部件：按显式材质 ID 推算合理的默认危害快照。 */
	private static void addLegacyFallbackHazards(String matId, double weight, float[] out5) {
		if("u235".equals(matId)) { out5[0] += (float) (1.0D * weight); }
		else if("u233".equals(matId)) { out5[0] += (float) (5.0D * weight); }
		else if("uranium".equals(matId)) { out5[0] += (float) (0.35D * weight); }
		else if("plutonium".equals(matId)) { out5[0] += (float) (5.0D * weight); }
		else if("au198".equals(matId)) { out5[0] += (float) (500.0D * weight); out5[2] += (float) (5.0D * weight); }
		else if("cobalt60".equals(matId)) { out5[0] += (float) (30.0D * weight); }
		else if("polonium".equals(matId)) { out5[0] += (float) (75.0D * weight); }
		else if("ra226".equals(matId)) { out5[0] += (float) (7.5D * weight); }
		else if("neptunium".equals(matId)) { out5[0] += (float) (2.5D * weight); }
		else if("americium".equals(matId)) { out5[0] += (float) (8.5D * weight); }
		else if("schrabidium".equals(matId)) { out5[0] += (float) (15.0D * weight); out5[3] += (float) (3.0D * weight); }
		else if("solinium".equals(matId)) { out5[0] += (float) (17.5D * weight); out5[3] += (float) (3.0D * weight); }
		else if("balefire_gold".equals(matId)) { out5[0] += (float) (1000.0D * weight); out5[2] += (float) (8.0D * weight); }
		else if("digamma".equals(matId)) { out5[1] += (float) (0.33D * weight); }
		else if("phosphorus".equals(matId)) { out5[2] += (float) (4.0D * weight); out5[4] += (float) (4.0D * weight); }
	}

	/** 按材质 ID 取回 MaterialSpec（包括自动解析兜底生成的 ID）。 */
	public static MaterialSpec getById(String id) {
		init();
		if(id == null || id.isEmpty()) return BY_ID.get("iron");
		MaterialSpec spec = BY_ID.get(id);
		if(spec != null) return spec;
		spec = AUTO_CACHE.get(id);
		if(spec != null) return spec;
		int h = id.hashCode();
		int r = 110 + ((h >>> 16) & 0x7F);
		int g = 110 + ((h >>> 8) & 0x7F);
		int b = 110 + (h & 0x7F);
		MaterialSpec fb = new MaterialSpec(id, id.replace("auto:", ""), (r << 16) | (g << 8) | b,
				1350F, 2, 1400F, 14.0F, 0.02F, 0.12F, 1.10F, 1.00F, DamageAffinity.PHYSICAL, 0.0F);
		AUTO_CACHE.put(id, fb);
		return fb;
	}

	/** 判断物品是否可作为锻刀坯料原料，并解析其属性（返回 null 表示不支持）。 */
	public static MaterialSpec resolve(ItemStack stack) {
		init();
		if(stack == null || stack.getItem() == null) return null;
		Item item = stack.getItem();

		if(item instanceof ItemAlloyBillet || item instanceof ItemSwordMold
				|| item instanceof ItemSwordPart || item instanceof ItemCustomForgeSword
				|| item instanceof ItemForgingHammer) {
			return null;
		}

		// 1. 显式精确 Item 匹配
		String exact = itemExactKey(stack);
		MaterialSpec spec = BY_ITEM_KEY.get(exact);
		if(spec != null) return spec;
		String wild = itemWildcardKey(item);
		spec = BY_ITEM_KEY.get(wild);
		if(spec != null) return spec;

		// 2. 显式 OreDictionary 匹配
		int[] oreIds = OreDictionary.getOreIDs(stack);
		String matchedOre = null;
		for(int i = 0; i < oreIds.length; i++) {
			String oreName = OreDictionary.getOreName(oreIds[i]);
			MaterialSpec odSpec = BY_OREDICT.get(oreName);
			if(odSpec != null) return odSpec;
			if(matchedOre == null && isMetalOrCrystalOre(oreName)) {
				matchedOre = oreName;
			}
		}

		// 3. 通用自动解析兜底：支持所有未显式列出的矿辞金属/晶体 与 HBM HazardSystem 危害物品
		HazardBundle hb = extractHazards(stack);
		boolean hasHazard = (hb.rad > 0.01F || hb.digamma > 0.001F || hb.hot > 0.1F
				|| hb.blinding > 0.1F || hb.destructive > 0.1F);
		if(matchedOre == null && !hasHazard) {
			return null;
		}

		String autoId = "auto:" + (matchedOre != null ? matchedOre : exact);
		MaterialSpec cached = AUTO_CACHE.get(autoId);
		if(cached != null) return cached;

		MaterialSpec derived = deriveAutoSpec(autoId, matchedOre, stack, hb);
		AUTO_CACHE.put(autoId, derived);
		return derived;
	}

	private static boolean isMetalOrCrystalOre(String ore) {
		if(ore == null || ore.length() < 5) return false;
		return ore.startsWith("ingot") || ore.startsWith("dust") || ore.startsWith("crystal")
				|| ore.startsWith("gem") || ore.startsWith("billet") || ore.startsWith("plate");
	}

	private static String cleanAutoMaterialLabel(String rawName, String oreName) {
		String s = (rawName != null) ? rawName.replaceAll("\u00A7.", "").trim() : "";
		String[] suffixes = {
			"坯料", "晶体", "宝石", "锭", "粉", "粒", "板", "块",
			" Ingot", " Dust", " Nugget", " Plate", " Block", " Billet", " Crystal", " Gem"
		};
		for(int i = 0; i < suffixes.length; i++) {
			String suf = suffixes[i];
			if(s.length() > suf.length() && s.regionMatches(true, s.length() - suf.length(), suf, 0, suf.length())) {
				s = s.substring(0, s.length() - suf.length()).trim();
				break;
			}
		}
		if(!s.isEmpty()) return s;
		if(rawName != null && !rawName.trim().isEmpty()) return rawName.trim();
		return (oreName != null) ? oreName : "Unknown";
	}

	private static MaterialSpec deriveAutoSpec(String autoId, String oreName, ItemStack stack, HazardBundle hb) {
		String label = cleanAutoMaterialLabel(stack.getDisplayName(), oreName);
		int h = (oreName != null ? oreName : itemExactKey(stack)).hashCode();
		int r = 120 + ((h >>> 16) & 0x6F);
		int g = 120 + ((h >>> 8) & 0x6F);
		int b = 120 + (h & 0x6F);

		float maxTemp = 1320F + (Math.abs(h) % 650);
		int tier = 1;
		float dur = 900F;
		float atk = 11.0F;
		float spd = 0.02F;
		float pierce = 0.10F;
		float tough = 1.10F;
		float stab = 1.05F;
		DamageAffinity aff = DamageAffinity.PHYSICAL;
		float affPow = 0.0F;

		if(oreName != null) {
			if(oreName.startsWith("crystal") || oreName.startsWith("gem")) {
				dur = 1800F;
				atk += 6.0F;
				pierce += 0.10F;
				tough -= 0.10F;
				tier = 2;
			} else if(oreName.startsWith("billet")) {
				dur = 2200F;
				atk += 8.0F;
				tier = 2;
			}
		}

		if(hb.digamma > 0.001F) {
			r = 245; g = 55; b = 68;
			tier = 6;
			maxTemp = Math.max(maxTemp, 2900F);
			dur = Math.max(dur, 14000F);
			atk = Math.max(atk, 125.0F + Math.min(55.0F, hb.digamma * 40.0F));
			pierce = Math.min(0.72F, pierce + 0.45F);
			stab = 0.35F;
			aff = DamageAffinity.HP_CUT;
			affPow = 0.92F;
		} else if(hb.rad > 0.1F) {
			float radLog = (float) Math.log10(1.0F + hb.rad);
			r = 105; g = 235; b = 105;
			tier = Math.max(tier, hb.rad >= 100.0F ? 6 : (hb.rad >= 25.0F ? 5 : (hb.rad >= 5.0F ? 4 : (hb.rad >= 1.0F ? 3 : 2))));
			maxTemp = Math.max(maxTemp, 1450F + radLog * 300F);
			dur = Math.max(dur, 1800F + radLog * 2400F);
			atk = Math.max(atk, 18.0F + Math.min(82.0F, radLog * 22.0F));
			pierce = Math.min(0.55F, pierce + 0.10F + radLog * 0.09F);
			stab = Math.max(0.42F, 1.00F - radLog * 0.16F);
			aff = DamageAffinity.RADIATION;
			affPow = Math.min(0.96F, 0.38F + radLog * 0.20F);
		} else if(hb.hot > 0.5F || hb.destructive > 1.0F) {
			r = 242; g = 128; b = 52;
			tier = Math.max(tier, hb.destructive >= 10.0F ? 3 : 2);
			maxTemp = Math.max(maxTemp, 1800F);
			dur = Math.max(dur, 2200F);
			atk = Math.max(atk, 22.0F + Math.min(38.0F, (float) Math.log10(1.0F + hb.destructive) * 18.0F));
			stab = 0.72F;
			aff = DamageAffinity.FIRE;
			affPow = 0.68F;
		} else if(hb.blinding > 0.5F) {
			r = 140; g = 232; b = 255;
			tier = Math.max(tier, 3);
			dur = Math.max(dur, 5500F);
			atk = Math.max(atk, 46.0F);
			pierce += 0.16F;
			aff = DamageAffinity.ARC;
			affPow = 0.62F;
		}

		int rgb = ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
		return new MaterialSpec(autoId, label, rgb, maxTemp, tier, dur, atk, spd, pierce, tough, stab, aff, affPow);
	}

	/** 从 NBT 化合物（ForgeAlloy）解析并结算加权合金属性快照（含继承危害与破坏转化）。 */
	public static AlloyProfile computeProfile(NBTTagCompound alloyTag) {
		init();
		Map<String, Integer> comp = new LinkedHashMap<String, Integer>();
		int total = 0;

		if(alloyTag != null && alloyTag.hasKey("AutoSpecs")) {
			hydrateAutoSpecsFromTag(alloyTag.getCompoundTag("AutoSpecs"));
		}

		if(alloyTag != null && alloyTag.hasKey("Mats")) {
			NBTTagCompound mats = alloyTag.getCompoundTag("Mats");
			@SuppressWarnings("unchecked")
			Iterator<String> it = mats.func_150296_c().iterator();
			while(it.hasNext()) {
				String k = it.next();
				int cnt = mats.getInteger(k);
				if(cnt > 0) {
					comp.put(k, Integer.valueOf(cnt));
					total += cnt;
				}
			}
		}

		if(total <= 0) {
			MaterialSpec iron = getById("iron");
			comp.put(iron.id, Integer.valueOf(1));
			return new AlloyProfile(comp, 1, iron.rgb, iron.maxTempC, iron.anvilTier,
					iron.baseDurability, iron.attack, iron.attackSpeed, iron.armorPierce,
					iron.toughness, iron.stability, iron.affinity, iron.affinityStrength, 1.0F,
					0F, 0F, 0F, 0F, 0F);
		}

		double rSum = 0.0D, gSum = 0.0D, bSum = 0.0D;
		double tempSum = 0.0D;
		double durSum = 0.0D;
		double atkSum = 0.0D;
		double spdSum = 0.0D;
		double pierceSum = 0.0D;
		double toughSum = 0.0D;
		double stabSum = 0.0D;
		double[] affWeights = new double[DamageAffinity.values().length];

		int tier10 = 0;
		int tierAny = 1;

		for(Map.Entry<String, Integer> e : comp.entrySet()) {
			MaterialSpec sp = getById(e.getKey());
			double w = (double) e.getValue().intValue() / (double) total;
			rSum += ((sp.rgb >> 16) & 0xFF) * w;
			gSum += ((sp.rgb >> 8) & 0xFF) * w;
			bSum += (sp.rgb & 0xFF) * w;
			tempSum += sp.maxTempC * w;
			durSum += sp.baseDurability * w;
			atkSum += sp.attack * w;
			spdSum += sp.attackSpeed * w;
			pierceSum += sp.armorPierce * w;
			toughSum += sp.toughness * w;
			stabSum += sp.stability * w;

			if(sp.affinity != DamageAffinity.PHYSICAL && sp.affinityStrength > 0.0F) {
				affWeights[sp.affinity.ordinal()] += w * sp.affinityStrength;
			}
			if(sp.anvilTier > tierAny) tierAny = sp.anvilTier;
			if(w >= 0.10D && sp.anvilTier > tier10) tier10 = sp.anvilTier;
		}

		int reqTier = (tier10 > 0) ? tier10 : tierAny;
		int rr = Math.max(0, Math.min(255, (int) Math.round(rSum)));
		int gg = Math.max(0, Math.min(255, (int) Math.round(gSum)));
		int bb = Math.max(0, Math.min(255, (int) Math.round(bSum)));
		int rgb = (rr << 16) | (gg << 8) | bb;

		DamageAffinity domAff = DamageAffinity.PHYSICAL;
		double bestAff = 0.14D;
		DamageAffinity[] affs = DamageAffinity.values();
		for(int i = 1; i < affs.length; i++) {
			if(affWeights[i] > bestAff) {
				bestAff = affWeights[i];
				domAff = affs[i];
			}
		}

		// 温和的对数堆料边际加成：1 份 -> 1.03x，8 份 -> 1.15x，32 份 -> 1.30x，256 份 -> ~1.58x（上限 1.65x）
		float massMult = (float) Math.min(1.65D, 1.0D + 0.14D * Math.log(1.0D + total / 4.0D));

		// 读取该坯料继承的加权 HBM 原生危害（存的是「总当量 ÷ 总份数」后的加权均值）；
		// 若为旧版未写 HazTracked 的存档物品，按已知成分补算合理默认值
		float hazRad, hazDig, hazHot, hazBli, hazDes;
		if(alloyTag != null && alloyTag.getBoolean("HazTracked")) {
			hazRad = alloyTag.getFloat(HazardTransformerForgeSword.NBT_HAZ_RAD);
			hazDig = alloyTag.getFloat(HazardTransformerForgeSword.NBT_HAZ_DIGAMMA);
			hazHot = alloyTag.getFloat(HazardTransformerForgeSword.NBT_HAZ_HOT);
			hazBli = alloyTag.getFloat(HazardTransformerForgeSword.NBT_HAZ_BLINDING);
			hazDes = alloyTag.getFloat(HazardTransformerForgeSword.NBT_HAZ_DESTRUCTIVE);
		} else {
			float[] fb = new float[5];
			for(Map.Entry<String, Integer> e : comp.entrySet()) {
				double w = (double) e.getValue().intValue() / (double) total;
				addLegacyFallbackHazards(e.getKey(), w, fb);
			}
			hazRad = fb[0];
			hazDig = fb[1];
			hazHot = fb[2];
			hazBli = fb[3];
			hazDes = fb[4];
		}

		return new AlloyProfile(
				comp,
				total,
				rgb,
				(float) tempSum,
				reqTier,
				(float) durSum,
				(float) atkSum,
				(float) spdSum,
				(float) pierceSum,
				(float) toughSum,
				(float) stabSum,
				domAff,
				domAff == DamageAffinity.PHYSICAL ? 0.0F : (float) Math.min(1.0D, bestAff * 1.15D),
				massMult,
				hazRad,
				hazDig,
				hazHot,
				hazBli,
				hazDes);
	}

	/** 写回汇总缓存字段（含加权保留危害与破坏转化当量），方便 Tooltip 与 HazardTransformer O(1) 读取。 */
	public static NBTTagCompound buildAlloyTag(Map<String, Integer> composition,
			float totalRadSum, float totalDigammaSum, float totalHotSum,
			float totalBlindingSum, float totalDestructiveSum) {
		NBTTagCompound tag = new NBTTagCompound();
		NBTTagCompound mats = new NBTTagCompound();
		int total = 0;
		for(Map.Entry<String, Integer> e : composition.entrySet()) {
			if(e.getValue() != null && e.getValue().intValue() > 0) {
				mats.setInteger(e.getKey(), e.getValue().intValue());
				total += e.getValue().intValue();
			}
		}
		tag.setTag("Mats", mats);
		tag.setInteger("Total", total);

		// 将 auto:... 自动推导材质的关键参数随 NBT 持久化，保证远程客户端与服务器重启后属性 100% 一致
		NBTTagCompound autoSpecs = new NBTTagCompound();
		for(String k : composition.keySet()) {
			if(k != null && k.startsWith("auto:")) {
				MaterialSpec sp = AUTO_CACHE.get(k);
				if(sp != null) {
					autoSpecs.setTag(k, writeSpecToTag(sp));
				}
			}
		}
		if(!autoSpecs.hasNoTags()) {
			tag.setTag("AutoSpecs", autoSpecs);
		}

		float inv = total > 0 ? (1.0F / (float) total) : 0.0F;
		tag.setBoolean("HazTracked", true);
		tag.setFloat(HazardTransformerForgeSword.NBT_HAZ_RAD, Math.max(0.0F, totalRadSum * inv));
		tag.setFloat(HazardTransformerForgeSword.NBT_HAZ_DIGAMMA, Math.max(0.0F, totalDigammaSum * inv));
		tag.setFloat(HazardTransformerForgeSword.NBT_HAZ_HOT, Math.max(0.0F, totalHotSum * inv));
		tag.setFloat(HazardTransformerForgeSword.NBT_HAZ_BLINDING, Math.max(0.0F, totalBlindingSum * inv));
		tag.setFloat(HazardTransformerForgeSword.NBT_HAZ_DESTRUCTIVE, Math.max(0.0F, totalDestructiveSum * inv));

		AlloyProfile p = computeProfile(tag);
		tag.setInteger("RGB", p.rgb);
		tag.setFloat("MaxTempC", p.maxTempC);
		tag.setInteger("ReqTier", p.reqAnvilTier);
		return tag;
	}

	private static NBTTagCompound writeSpecToTag(MaterialSpec sp) {
		NBTTagCompound t = new NBTTagCompound();
		t.setString("N", sp.displayNameFallback != null ? sp.displayNameFallback : sp.id);
		t.setInteger("C", sp.rgb);
		t.setFloat("T", sp.maxTempC);
		t.setInteger("R", sp.anvilTier);
		t.setFloat("D", sp.baseDurability);
		t.setFloat("A", sp.attack);
		t.setFloat("S", sp.attackSpeed);
		t.setFloat("P", sp.armorPierce);
		t.setFloat("G", sp.toughness);
		t.setFloat("B", sp.stability);
		t.setInteger("F", sp.affinity.ordinal());
		t.setFloat("W", sp.affinityStrength);
		return t;
	}

	private static void hydrateAutoSpecsFromTag(NBTTagCompound autoSpecs) {
		if(autoSpecs == null || autoSpecs.hasNoTags()) return;
		@SuppressWarnings("unchecked")
		Iterator<String> it = autoSpecs.func_150296_c().iterator();
		while(it.hasNext()) {
			String id = it.next();
			if(id == null || !id.startsWith("auto:") || AUTO_CACHE.containsKey(id)) continue;
			NBTTagCompound t = autoSpecs.getCompoundTag(id);
			if(t == null || t.hasNoTags()) continue;
			int affIdx = t.getInteger("F");
			DamageAffinity[] vals = DamageAffinity.values();
			DamageAffinity aff = (affIdx >= 0 && affIdx < vals.length) ? vals[affIdx] : DamageAffinity.PHYSICAL;
			MaterialSpec sp = new MaterialSpec(
					id,
					t.getString("N"),
					t.getInteger("C"),
					Math.max(400.0F, t.getFloat("T")),
					t.getInteger("R"),
					Math.max(150.0F, t.getFloat("D")),
					Math.max(4.0F, t.getFloat("A")),
					t.getFloat("S"),
					t.getFloat("P"),
					Math.max(0.35F, t.getFloat("G")),
					Math.max(0.20F, t.getFloat("B")),
					aff,
					t.getFloat("W"));
			AUTO_CACHE.put(id, sp);
		}
	}

	/** 便捷重载（无危害样本坯料用）。 */
	public static NBTTagCompound buildAlloyTag(Map<String, Integer> composition) {
		return buildAlloyTag(composition, 0F, 0F, 0F, 0F, 0F);
	}
}
