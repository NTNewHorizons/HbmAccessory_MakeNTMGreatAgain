package com.makentmgreatagain.forgesword;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.hbm.hazard.HazardRegistry;
import com.hbm.hazard.HazardSystem;
import com.hbm.items.ModItems;
import com.makentmgreatagain.init.HBMCompat;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.oredict.OreDictionary;

/**
 * 定制锻刀材料属性注册表（兼容原版 HBM、HBM 航天版与本附属新增材料）。
 * <ul>
 *   <li>显式收录 HBM 常用金属锭/粉/晶体/核素/合金；</li>
 *   <li>未显式收录的矿辞金属（ingot/dust/gem/crystal/billet/plate）与 HBM HazardSystem 危害物
 *       走通用自动解析兜底，保证任何 HBM 材质都能投进坯料参与配比。</li>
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

	public static final class MaterialSpec {
		public final String id;
		public final String displayNameFallback;
		public final int rgb;
		public final float maxTempC;
		public final int anvilTier; // 1..4
		public final float attack;
		public final float attackSpeed; // -0.25..+0.40
		public final float armorPierce; // 0.0..0.75
		public final float toughness; // 0.25..2.50
		public final float stability; // 0.15..1.50
		public final DamageAffinity affinity;
		public final float affinityStrength; // 0.0..1.0

		public MaterialSpec(String id, String displayNameFallback, int rgb, float maxTempC, int anvilTier,
				float attack, float attackSpeed, float armorPierce, float toughness, float stability,
				DamageAffinity affinity, float affinityStrength) {
			this.id = id;
			this.displayNameFallback = displayNameFallback;
			this.rgb = rgb & 0xFFFFFF;
			this.maxTempC = maxTempC;
			this.anvilTier = Math.max(1, Math.min(4, anvilTier));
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
		public final float attack;
		public final float attackSpeed;
		public final float armorPierce;
		public final float toughness;
		public final float stability;
		public final DamageAffinity dominantAffinity;
		public final float affinityPower;
		public final float massBonusMult;

		public AlloyProfile(Map<String, Integer> composition, int totalCount, int rgb, float maxTempC,
				int reqAnvilTier, float attack, float attackSpeed, float armorPierce,
				float toughness, float stability, DamageAffinity dominantAffinity,
				float affinityPower, float massBonusMult) {
			this.composition = composition;
			this.totalCount = totalCount;
			this.rgb = rgb;
			this.maxTempC = maxTempC;
			this.reqAnvilTier = reqAnvilTier;
			this.attack = attack;
			this.attackSpeed = attackSpeed;
			this.armorPierce = armorPierce;
			this.toughness = toughness;
			this.stability = stability;
			this.dominantAffinity = dominantAffinity;
			this.affinityPower = affinityPower;
			this.massBonusMult = massBonusMult;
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
	private static final Map<String, MaterialSpec> AUTO_CACHE = new HashMap<String, MaterialSpec>();
	private static boolean initialized = false;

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
		// ================= Tier 1 (铁砧 1 阶) =================
		reg(new MaterialSpec("iron", "Iron", 0xD2D6DC, 1250F, 1,
				7.0F, 0.00F, 0.06F, 1.05F, 1.15F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotIron", "dustIron", "plateIron" }, Items.iron_ingot);

		reg(new MaterialSpec("copper", "Copper", 0xD9824C, 980F, 1,
				6.2F, 0.12F, 0.04F, 0.95F, 1.10F, DamageAffinity.ARC, 0.22F),
				new String[] { "ingotCopper", "dustCopper", "plateCopper" }, ModItems.ingot_copper, ModItems.powder_copper);

		reg(new MaterialSpec("red_copper", "Red Copper", 0xE06040, 1080F, 1,
				7.4F, 0.14F, 0.06F, 1.00F, 1.05F, DamageAffinity.ARC, 0.38F),
				new String[] { "ingotRedCopper", "ingotMingrade", "dustRedCopper" }, ModItems.ingot_red_copper);

		reg(new MaterialSpec("gold", "Gold", 0xF5D248, 920F, 1,
				6.0F, 0.24F, 0.05F, 0.65F, 1.15F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotGold", "dustGold", "plateGold" }, Items.gold_ingot);

		reg(new MaterialSpec("lead", "Lead", 0x5E6478, 620F, 1,
				6.8F, -0.14F, 0.04F, 1.25F, 1.45F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotLead", "dustLead", "plateLead" }, ModItems.ingot_lead, ModItems.powder_lead);

		reg(new MaterialSpec("aluminium", "Aluminium", 0xDCE6EE, 760F, 1,
				6.0F, 0.22F, 0.05F, 0.95F, 1.15F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotAluminum", "ingotAluminium", "dustAluminum", "dustAluminium" }, ModItems.ingot_aluminium);

		reg(new MaterialSpec("zinc", "Zinc", 0xB8C8C4, 680F, 1,
				6.4F, 0.08F, 0.05F, 0.95F, 1.15F, DamageAffinity.ACID, 0.18F),
				new String[] { "ingotZinc", "dustZinc" });

		reg(new MaterialSpec("arsenic_bronze", "Arsenic Bronze", 0xB58D62, 1060F, 1,
				8.2F, 0.06F, 0.10F, 1.10F, 0.96F, DamageAffinity.ACID, 0.34F),
				new String[] { "ingotArsenicBronze" }, ModItems.ingot_arsenic_bronze);

		reg(new MaterialSpec("bismuth_bronze", "Bismuth Bronze", 0x7FA89B, 1100F, 1,
				8.0F, 0.05F, 0.08F, 1.25F, 1.25F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotBismuthBronze" }, ModItems.ingot_bismuth_bronze);

		reg(new MaterialSpec("graphite", "Graphite", 0x4C5058, 1750F, 1,
				7.2F, 0.10F, 0.10F, 1.00F, 1.20F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotGraphite", "dustGraphite" }, ModItems.ingot_graphite);

		reg(new MaterialSpec("silicon", "Silicon", 0x7A8496, 1320F, 1,
				7.0F, 0.08F, 0.08F, 0.85F, 1.12F, DamageAffinity.ARC, 0.20F),
				new String[] { "billetSilicon", "ingotSilicon", "dustSilicon" }, ModItems.billet_silicon);

		reg(new MaterialSpec("sulfur", "Sulfur", 0xE6D84E, 650F, 1,
				7.5F, 0.04F, 0.10F, 0.55F, 0.80F, DamageAffinity.ACID, 0.48F),
				new String[] { "dustSulfur" }, ModItems.sulfur);

		// ================= Tier 2 (钢砧 2 阶) =================
		reg(new MaterialSpec("steel", "Steel", 0x9AA2AE, 1480F, 2,
				9.2F, 0.02F, 0.10F, 1.35F, 1.32F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotSteel", "dustSteel", "plateSteel" }, ModItems.ingot_steel, ModItems.powder_steel);

		reg(new MaterialSpec("advanced_alloy", "Advanced Alloy", 0xE88238, 1620F, 2,
				11.2F, 0.06F, 0.16F, 1.50F, 1.28F, DamageAffinity.FIRE, 0.35F),
				new String[] { "ingotAdvancedAlloy", "plateAdvancedAlloy", "dustAdvancedAlloy" },
				com.makentmgreatagain.init.ModItems.ingot_advanced_alloy);

		reg(new MaterialSpec("titanium", "Titanium", 0xC6D2E0, 1660F, 2,
				10.4F, 0.16F, 0.14F, 1.55F, 1.35F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotTitanium", "dustTitanium", "plateTitanium" }, ModItems.ingot_titanium, ModItems.powder_titanium);

		reg(new MaterialSpec("tungsten", "Tungsten", 0x586270, 2450F, 2,
				12.5F, -0.10F, 0.22F, 1.65F, 1.35F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotTungsten", "dustTungsten" }, ModItems.ingot_tungsten, ModItems.powder_tungsten);

		reg(new MaterialSpec("magnetized_tungsten", "Magnetized Tungsten", 0x4E687A, 2550F, 2,
				13.4F, -0.04F, 0.26F, 1.60F, 1.22F, DamageAffinity.ARC, 0.52F),
				new String[] { "ingotMagnetizedTungsten", "dustMagnetizedTungsten" }, ModItems.ingot_magnetized_tungsten);

		reg(new MaterialSpec("cobalt", "Cobalt", 0x4A88F0, 1580F, 2,
				11.0F, 0.14F, 0.16F, 1.25F, 1.15F, DamageAffinity.ARC, 0.42F),
				new String[] { "ingotCobalt", "dustCobalt", "billetCobalt" }, ModItems.ingot_cobalt, ModItems.powder_cobalt);

		reg(new MaterialSpec("beryllium", "Beryllium", 0xA8C89E, 1420F, 2,
				9.8F, 0.20F, 0.15F, 1.05F, 1.00F, DamageAffinity.RADIATION, 0.28F),
				new String[] { "ingotBeryllium", "dustBeryllium", "billetBeryllium" }, ModItems.ingot_beryllium);

		reg(new MaterialSpec("desh", "Desh", 0xD8503C, 1780F, 2,
				12.4F, 0.08F, 0.18F, 1.40F, 1.18F, DamageAffinity.FIRE, 0.45F),
				new String[] { "ingotDesh", "dustDesh" }, ModItems.ingot_desh, ModItems.powder_desh);

		reg(new MaterialSpec("saturnite", "Saturnite", 0x86A4C4, 1720F, 2,
				12.0F, 0.10F, 0.20F, 1.45F, 1.22F, DamageAffinity.FIRE, 0.50F),
				new String[] { "ingotSaturnite", "plateSaturnite" }, ModItems.ingot_saturnite);

		reg(new MaterialSpec("uranium", "Uranium", 0x6EE062, 1400F, 2,
				12.8F, -0.06F, 0.22F, 1.10F, 0.78F, DamageAffinity.RADIATION, 0.65F),
				new String[] { "ingotUranium", "ingotUranium238", "ingotUranium235", "dustUranium", "billetUranium" },
				ModItems.ingot_uranium, ModItems.ingot_u238, ModItems.ingot_u235);

		reg(new MaterialSpec("ferrouranium", "Ferrouranium", 0x628A62, 1560F, 2,
				13.2F, -0.05F, 0.24F, 1.40F, 1.00F, DamageAffinity.RADIATION, 0.50F),
				new String[] { "ingotFerrouranium" }, ModItems.ingot_ferrouranium);

		reg(new MaterialSpec("thorium", "Thorium", 0x9C7A52, 1680F, 2,
				11.6F, -0.02F, 0.18F, 1.25F, 0.92F, DamageAffinity.RADIATION, 0.42F),
				new String[] { "ingotThorium", "ingotTh232", "dustThorium" }, ModItems.ingot_th232);

		reg(new MaterialSpec("plutonium", "Plutonium", 0x88F098, 1280F, 2,
				14.2F, -0.04F, 0.24F, 0.92F, 0.62F, DamageAffinity.RADIATION, 0.80F),
				new String[] { "ingotPlutonium", "ingotPu239", "ingotPu238", "ingotPu240", "dustPlutonium" },
				ModItems.ingot_plutonium, ModItems.ingot_pu239, ModItems.ingot_pu238);

		reg(new MaterialSpec("tcalloy", "Tc-99 Alloy", 0xB8C6D8, 1850F, 2,
				12.6F, 0.08F, 0.20F, 1.50F, 1.24F, DamageAffinity.ACID, 0.30F),
				new String[] { "ingotTechnetiumSteel", "ingotTCAlloy" }, ModItems.ingot_tcalloy);

		reg(new MaterialSpec("cdalloy", "Cadmium Steel", 0x8C9EB2, 1760F, 2,
				12.2F, 0.06F, 0.18F, 1.55F, 1.38F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotCadmiumSteel", "ingotCDAlloy" }, ModItems.ingot_cdalloy);

		reg(new MaterialSpec("diamond", "Diamond", 0x6EF0F0, 2100F, 2,
				11.8F, 0.12F, 0.26F, 0.90F, 1.05F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "gemDiamond", "dustDiamond" }, Items.diamond, ModItems.powder_diamond);

		reg(new MaterialSpec("phosphorus", "White Phosphorus", 0xF0E6A8, 860F, 2,
				10.5F, 0.10F, 0.16F, 0.50F, 0.58F, DamageAffinity.FIRE, 0.78F),
				new String[] { "ingotPhosphorus", "dustPhosphorus" }, ModItems.ingot_phosphorus, ModItems.powder_fire);

		// ================= Tier 3 (Desh / 油阶铁砧 3 阶) =================
		reg(new MaterialSpec("combine_steel", "CMB Steel", 0x4E5C7E, 2350F, 3,
				16.5F, 0.06F, 0.30F, 1.95F, 1.45F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotCombineSteel", "plateCombineSteel", "dustCombineSteel" }, ModItems.ingot_combine_steel);

		reg(new MaterialSpec("tungsten_carbide", "Tungsten Carbide", 0x444C58, 2850F, 3,
				17.2F, -0.06F, 0.38F, 2.05F, 1.40F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotTungstenCarbide" },
				com.makentmgreatagain.init.ModItems.powder_cobalt_tungsten_ingot);

		reg(new MaterialSpec("starmetal", "Starmetal", 0x6CA8FF, 2400F, 3,
				17.8F, 0.16F, 0.32F, 1.65F, 1.25F, DamageAffinity.ARC, 0.68F),
				new String[] { "ingotStarmetal", "ingotStar" }, ModItems.ingot_starmetal);

		reg(new MaterialSpec("osmiridium", "Osmiridium", 0x8AD0E8, 2700F, 3,
				18.5F, 0.04F, 0.36F, 2.15F, 1.42F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotOsmiridium" }, ModItems.ingot_osmiridium);

		reg(new MaterialSpec("australium", "Australium", 0xFFD93B, 1980F, 3,
				16.2F, 0.24F, 0.24F, 1.55F, 1.30F, DamageAffinity.ARC, 0.45F),
				new String[] { "ingotAustralium", "dustAustralium" }, ModItems.ingot_australium);

		reg(new MaterialSpec("bismuth", "Bismuth", 0xB89CE0, 1450F, 3,
				14.5F, 0.06F, 0.22F, 1.60F, 1.50F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotBismuth", "billetBismuth" }, ModItems.ingot_bismuth, ModItems.billet_bismuth);

		reg(new MaterialSpec("platinum", "Platinum", 0xE2ECF4, 2050F, 3,
				15.8F, 0.18F, 0.28F, 1.65F, 1.42F, DamageAffinity.ARC, 0.35F),
				new String[] { "ingotPlatinum", "dustPlatinum" },
				com.makentmgreatagain.init.ModItems.ingot_platinum, com.makentmgreatagain.init.ModItems.powder_platinum);

		reg(new MaterialSpec("erbium", "Erbium", 0xE892C8, 1920F, 3,
				15.4F, 0.14F, 0.26F, 1.45F, 1.22F, DamageAffinity.ARC, 0.55F),
				new String[] { "ingotErbium", "dustErbium" },
				com.makentmgreatagain.init.ModItems.ingot_erbium, com.makentmgreatagain.init.ModItems.powder_erbium);

		reg(new MaterialSpec("cobalt60", "Cobalt-60", 0x3C9EFF, 1700F, 3,
				17.0F, 0.10F, 0.28F, 1.15F, 0.58F, DamageAffinity.RADIATION, 0.85F),
				new String[] { "ingotCo60", "billetCo60" }, ModItems.ingot_co60, ModItems.billet_co60);

		reg(new MaterialSpec("polonium", "Polonium-210", 0xA8FF6E, 1380F, 3,
				18.2F, 0.12F, 0.30F, 0.80F, 0.45F, DamageAffinity.RADIATION, 0.92F),
				new String[] { "ingotPolonium", "billetPolonium" }, ModItems.ingot_polonium, ModItems.billet_polonium);

		reg(new MaterialSpec("neptunium", "Neptunium", 0x62C2B0, 1520F, 3,
				16.4F, 0.04F, 0.28F, 1.05F, 0.66F, DamageAffinity.RADIATION, 0.78F),
				new String[] { "ingotNeptunium", "billetNeptunium" }, ModItems.ingot_neptunium, ModItems.billet_neptunium);

		reg(new MaterialSpec("americium", "Americium", 0x8E8EA0, 1580F, 3,
				16.8F, 0.04F, 0.30F, 1.10F, 0.62F, DamageAffinity.RADIATION, 0.82F),
				new String[] { "ingotAmericium241", "ingotAmericium242", "billetAm241" },
				ModItems.ingot_am241, ModItems.ingot_am242);

		reg(new MaterialSpec("acid_gland", "Europa Acid Gland", 0x86E842, 1180F, 3,
				14.8F, 0.16F, 0.38F, 0.95F, 0.88F, DamageAffinity.ACID, 0.92F),
				null,
				com.makentmgreatagain.init.ModItems.centipede_venom_gland,
				com.makentmgreatagain.init.ModItems.pitcher_acid_gland);

		reg(new MaterialSpec("threx", "Threx", 0x985CE8, 2500F, 3,
				19.5F, 0.02F, 0.34F, 2.20F, 1.48F, DamageAffinity.RADIATION, 0.45F),
				new String[] { "ingotThrex", "dustThrex" },
				com.makentmgreatagain.init.ModItems.ingot_threx, com.makentmgreatagain.init.ModItems.powder_threx);

		reg(new MaterialSpec("aerogel", "Aerogel", 0xB8F0FF, 2300F, 3,
				13.5F, 0.30F, 0.22F, 1.75F, 1.45F, DamageAffinity.ARC, 0.35F),
				new String[] { "ingotAerogel" }, com.makentmgreatagain.init.ModItems.ingot_aerogel);

		// ================= Tier 4 (核砧 / Sa 阶铁砧 4 阶) =================
		reg(new MaterialSpec("schrabidium", "Schrabidium", 0x7CEEFF, 2650F, 4,
				24.0F, 0.14F, 0.48F, 1.85F, 1.10F, DamageAffinity.ARC, 0.82F),
				new String[] { "ingotSchrabidium", "dustSchrabidium", "billetSchrabidium" },
				ModItems.ingot_schrabidium, ModItems.powder_schrabidium);

		reg(new MaterialSpec("schrabidate", "Ferric Schrabidate", 0x4EC0D4, 2750F, 4,
				22.5F, 0.08F, 0.44F, 2.10F, 1.32F, DamageAffinity.ARC, 0.65F),
				new String[] { "ingotSchrabidate", "dustSchrabidate" }, ModItems.ingot_schrabidate);

		reg(new MaterialSpec("solinium", "Solinium-327", 0x4E8E9E, 2550F, 4,
				25.0F, 0.10F, 0.50F, 1.55F, 0.72F, DamageAffinity.RADIATION, 0.90F),
				new String[] { "ingotSolinium", "billetSolinium" }, ModItems.ingot_solinium, ModItems.billet_solinium);

		reg(new MaterialSpec("euphemium", "Euphemium", 0xFF9EE0, 2900F, 4,
				27.5F, 0.22F, 0.56F, 2.15F, 1.25F, DamageAffinity.TRUE_DMG, 0.80F),
				new String[] { "ingotEuphemium", "dustEuphemium" }, ModItems.ingot_euphemium, ModItems.powder_euphemium);

		reg(new MaterialSpec("dineutronium", "Dineutronium", 0x62728A, 3400F, 4,
				30.0F, -0.06F, 0.62F, 2.50F, 1.40F, DamageAffinity.TRUE_DMG, 0.75F),
				new String[] { "ingotDineutronium", "dustDineutronium" }, ModItems.ingot_dineutronium, ModItems.powder_dineutronium);

		reg(new MaterialSpec("condensed_neutronium", "Condensed Neutronium", 0x7A94B8, 3550F, 4,
				32.0F, 0.04F, 0.65F, 2.50F, 1.45F, DamageAffinity.HP_CUT, 0.82F),
				null, com.makentmgreatagain.init.ModItems.ingot_condensed_neutronium);

		reg(new MaterialSpec("balefire_gold", "Balefire Gold", 0x9EFF4E, 2600F, 4,
				26.0F, 0.16F, 0.45F, 1.30F, 0.52F, DamageAffinity.FIRE, 0.95F),
				new String[] { "ingotBalefireGold", "billetBalefireGold" }, ModItems.billet_balefire_gold, ModItems.egg_balefire_shard);

		reg(new MaterialSpec("xen_crystal", "Xen Crystal", 0xC864FF, 2800F, 4,
				26.5F, 0.24F, 0.52F, 1.40F, 0.78F, DamageAffinity.ARC, 0.88F),
				null,
				com.makentmgreatagain.init.ModItems.crystal_xen_metastable,
				com.makentmgreatagain.init.ModItems.crystal_xen);

		reg(new MaterialSpec("digamma", "Digamma", 0xFF3642, 3100F, 4,
				34.0F, 0.12F, 0.72F, 1.10F, 0.28F, DamageAffinity.HP_CUT, 1.00F),
				new String[] { "ingotDigamma", "dustDigamma", "ingotSchraranium" },
				ModItems.powder_magic, ModItems.particle_digamma);

		reg(new MaterialSpec("tc388", "Tx-388", 0xFF66B8, 3600F, 4,
				35.0F, 0.10F, 0.70F, 1.85F, 0.65F, DamageAffinity.TRUE_DMG, 0.95F),
				null,
				com.makentmgreatagain.init.ModItems.ingot_tc388,
				com.makentmgreatagain.init.ModItems.powder_tc388);

		reg(new MaterialSpec("helicopter", "Crashproof Alloy", 0xF2B840, 2600F, 4,
				21.0F, 0.16F, 0.36F, 2.35F, 1.45F, DamageAffinity.PHYSICAL, 0.0F),
				new String[] { "ingotHelicopter" }, com.makentmgreatagain.init.ModItems.ingot_helicopter);

		// 兼容原版/航天版反射补齐（缺失字段静默跳过，绝不崩服）
		regCompatItem("digamma", "ingot_digamma");
		regCompatItem("digamma", "billet_digamma");
		regCompatItem("zinc", "powder_zinc");
		regCompatItem("zinc", "ingot_zinc");
	}

	/** 按材质 ID 取回 MaterialSpec（包括自动解析兜底生成的 ID）。 */
	public static MaterialSpec getById(String id) {
		init();
		if(id == null || id.isEmpty()) return BY_ID.get("iron");
		MaterialSpec spec = BY_ID.get(id);
		if(spec != null) return spec;
		spec = AUTO_CACHE.get(id);
		if(spec != null) return spec;
		// 反序列化存档里曾自动生成的未知材质 ID，给稳定确定性兜底
		int h = id.hashCode();
		int r = 110 + ((h >>> 16) & 0x7F);
		int g = 110 + ((h >>> 8) & 0x7F);
		int b = 110 + (h & 0x7F);
		MaterialSpec fb = new MaterialSpec(id, id.replace("auto:", ""), (r << 16) | (g << 8) | b,
				1350F, 2, 9.0F, 0.02F, 0.10F, 1.05F, 1.00F, DamageAffinity.PHYSICAL, 0.0F);
		AUTO_CACHE.put(id, fb);
		return fb;
	}

	/** 判断物品是否可作为锻刀坯料原料，并解析其属性（返回 null 表示不支持）。 */
	public static MaterialSpec resolve(ItemStack stack) {
		init();
		if(stack == null || stack.getItem() == null) return null;
		Item item = stack.getItem();

		// 禁止把坯料、锻模、部件、定制剑本身当成原料重复套娃
		if(item instanceof ItemAlloyBillet || item instanceof ItemSwordMold
				|| item instanceof ItemSwordPart || item instanceof ItemCustomForgeSword) {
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
		float rad = 0.0F;
		float digamma = 0.0F;
		float hot = 0.0F;
		float explosive = 0.0F;
		float hydro = 0.0F;
		float blinding = 0.0F;
		try {
			rad = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.RADIATION);
			digamma = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.DIGAMMA);
			hot = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.HOT);
			explosive = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.EXPLOSIVE);
			hydro = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.HYDROACTIVE);
			blinding = HazardSystem.getHazardLevelFromStack(stack, HazardRegistry.BLINDING);
		} catch(Throwable ignored) {}

		boolean hasHazard = (rad > 0.01F || digamma > 0.001F || hot > 0.1F || explosive > 0.1F || hydro > 0.1F || blinding > 0.1F);
		if(matchedOre == null && !hasHazard) {
			return null;
		}

		String autoId = "auto:" + (matchedOre != null ? matchedOre : exact);
		MaterialSpec cached = AUTO_CACHE.get(autoId);
		if(cached != null) return cached;

		MaterialSpec derived = deriveAutoSpec(autoId, matchedOre, stack, rad, digamma, hot, explosive, hydro, blinding);
		AUTO_CACHE.put(autoId, derived);
		return derived;
	}

	private static boolean isMetalOrCrystalOre(String ore) {
		if(ore == null || ore.length() < 5) return false;
		return ore.startsWith("ingot") || ore.startsWith("dust") || ore.startsWith("crystal")
				|| ore.startsWith("gem") || ore.startsWith("billet") || ore.startsWith("plate");
	}

	private static MaterialSpec deriveAutoSpec(String autoId, String oreName, ItemStack stack,
			float rad, float digamma, float hot, float explosive, float hydro, float blinding) {
		String label = oreName != null ? oreName : stack.getDisplayName();
		int h = (oreName != null ? oreName : itemExactKey(stack)).hashCode();
		int r = 120 + ((h >>> 16) & 0x6F);
		int g = 120 + ((h >>> 8) & 0x6F);
		int b = 120 + (h & 0x6F);

		float maxTemp = 1320F + (Math.abs(h) % 650);
		int tier = 1;
		float atk = 8.0F;
		float spd = 0.02F;
		float pierce = 0.10F;
		float tough = 1.05F;
		float stab = 1.05F;
		DamageAffinity aff = DamageAffinity.PHYSICAL;
		float affPow = 0.0F;

		if(oreName != null) {
			if(oreName.startsWith("crystal") || oreName.startsWith("gem")) {
				atk += 2.2F;
				pierce += 0.08F;
				tough -= 0.15F;
				tier = 2;
			} else if(oreName.startsWith("billet")) {
				atk += 3.0F;
				tier = 2;
			}
		}

		if(digamma > 0.001F) {
			r = 245; g = 55; b = 68;
			tier = 4;
			maxTemp = Math.max(maxTemp, 2850F);
			atk += 18.0F + Math.min(8.0F, digamma * 20.0F);
			pierce = Math.min(0.70F, pierce + 0.45F);
			stab = 0.35F;
			aff = DamageAffinity.HP_CUT;
			affPow = 0.90F;
		} else if(rad > 0.1F) {
			float radLog = (float) Math.log10(1.0F + rad);
			r = 105; g = 235; b = 105;
			tier = Math.max(tier, rad >= 50.0F ? 4 : (rad >= 5.0F ? 3 : 2));
			maxTemp = Math.max(maxTemp, 1450F + radLog * 280F);
			atk += 4.5F + Math.min(12.0F, radLog * 4.2F);
			pierce = Math.min(0.50F, pierce + 0.10F + radLog * 0.07F);
			stab = Math.max(0.40F, 1.00F - radLog * 0.18F);
			aff = DamageAffinity.RADIATION;
			affPow = Math.min(0.95F, 0.35F + radLog * 0.22F);
		} else if(hot > 0.5F || explosive > 0.5F) {
			r = 242; g = 128; b = 52;
			tier = Math.max(tier, 2);
			maxTemp = Math.max(maxTemp, 1750F);
			atk += 4.0F;
			stab = 0.72F;
			aff = DamageAffinity.FIRE;
			affPow = 0.65F;
		} else if(hydro > 0.5F || blinding > 0.5F) {
			r = 155; g = 235; b = 85;
			tier = Math.max(tier, 2);
			atk += 3.5F;
			pierce += 0.12F;
			stab = 0.80F;
			aff = DamageAffinity.ACID;
			affPow = 0.58F;
		}

		int rgb = ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
		return new MaterialSpec(autoId, label, rgb, maxTemp, tier, atk, spd, pierce, tough, stab, aff, affPow);
	}

	/** 从 NBT 化合物（ForgeAlloy）解析并结算加权合金属性快照。 */
	public static AlloyProfile computeProfile(NBTTagCompound alloyTag) {
		init();
		Map<String, Integer> comp = new LinkedHashMap<String, Integer>();
		int total = 0;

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
					iron.attack, iron.attackSpeed, iron.armorPierce, iron.toughness, iron.stability,
					iron.affinity, iron.affinityStrength, 1.0F);
		}

		double rSum = 0.0D, gSum = 0.0D, bSum = 0.0D;
		double tempSum = 0.0D;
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

		return new AlloyProfile(
				comp,
				total,
				rgb,
				(float) tempSum,
				reqTier,
				(float) atkSum,
				(float) spdSum,
				(float) pierceSum,
				(float) toughSum,
				(float) stabSum,
				domAff,
				domAff == DamageAffinity.PHYSICAL ? 0.0F : (float) Math.min(1.0D, bestAff * 1.15D),
				massMult);
	}

	/** 写回汇总缓存字段（RGB/MaxTempC/ReqTier/Total），方便 Tooltip 与渲染 O(1) 读取。 */
	public static NBTTagCompound buildAlloyTag(Map<String, Integer> composition) {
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
		AlloyProfile p = computeProfile(tag);
		tag.setInteger("RGB", p.rgb);
		tag.setFloat("MaxTempC", p.maxTempC);
		tag.setInteger("ReqTier", p.reqAnvilTier);
		return tag;
	}
}
