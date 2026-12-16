package com.makentmgreatagain.forgesword;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;

/**
 * 定制锻造剑材料专属词条（{@link MaterialTrait}）与双料合金协同（{@link AlloySynergy}）判定系统。
 */
public final class ForgeTraitSystem {

	private ForgeTraitSystem() {}

	public enum BalanceProfile {
		FRONT_HEAVY("front_heavy"),
		BALANCED("balanced"),
		BACK_HEAVY("back_heavy");

		public final String id;

		BalanceProfile(String id) {
			this.id = id;
		}

		public String getNameKey() {
			return "mnga.forgesword.balance." + this.id;
		}
	}

	public enum MaterialTrait {
		MAGNETIC_PULL("magnetic_pull", new String[] { "magnetized_tungsten" }, false),
		AEROGEL_LIGHT("aerogel_light", new String[] { "aerogel", "helium" }, false),
		AUSTRALIUM_SURGE("australium_surge", new String[] { "australium" }, false),
		CRASHPROOF_SLAM("crashproof_slam", new String[] { "helicopter" }, false),
		XEN_PHASE("xen_phase", new String[] { "xen_crystal" }, false),
		RAD_REFLECT_SHIELD("rad_reflect_shield", new String[] { "lead", "bismuth" }, true),
		PHOSPHOR_EMBER("phosphor_ember", new String[] { "phosphorus", "balefire_gold", "lava" }, false),
		OSMIRIDIUM_HARDEN("osmiridium_harden", new String[] { "osmiridium", "durasteel" }, false),
		TUNGSTEN_HEAVY("tungsten_heavy", new String[] { "tungsten", "tungsten_carbide", "chainsteel" }, false),
		STARMETAL_NOVA("starmetal_nova", new String[] { "starmetal", "bscco", "electronium" }, false),
		ACID_CORRODE("acid_corrode", new String[] { "acid_gland", "sulfur", "arsenic_bronze", "mud" }, false),
		METEOR_VAMP("meteor_vamp", new String[] { "meteorite", "meteorite_forged", "cft" }, false),
		NEUTRON_EXECUTE("neutron_execute", new String[] { "dineutronium", "tetraneutronium", "condensed_neutronium", "tc388" }, false);

		public final String id;
		public final String[] materialIds;
		public final boolean guardOrPommelOnly;

		MaterialTrait(String id, String[] materialIds, boolean guardOrPommelOnly) {
			this.id = id;
			this.materialIds = materialIds;
			this.guardOrPommelOnly = guardOrPommelOnly;
		}

		public String getNameKey() {
			return "mnga.forgesword.trait." + this.id;
		}

		public String getDescKey() {
			return "mnga.forgesword.trait." + this.id + ".desc";
		}
	}

	public enum AlloySynergy {
		CEMENTED_CARBIDE("cemented_carbide",
				new String[] { "tungsten", "tungsten_carbide" },
				new String[] { "cobalt" }),
		MODERATED_CORE("moderated_core",
				new String[] { "uranium", "u235", "u233", "plutonium", "thorium", "u238m2", "ferrouranium" },
				new String[] { "graphite", "beryllium" }),
		SHIELDED_STABILITY("shielded_stability",
				new String[] { "lead", "pb209" },
				new String[] { "bismuth" }),
		OVERDRIVE_CONDUIT("overdrive_conduit",
				new String[] { "copper", "red_copper" },
				new String[] { "gold", "starmetal", "bscco" }),
		THERMAL_SHOCK_ALLOY("thermal_shock_alloy",
				new String[] { "titanium" },
				new String[] { "advanced_alloy", "desh" }),
		HYPER_DENSE_EDGE("hyper_dense_edge",
				new String[] { "combine_steel" },
				new String[] { "osmiridium", "helicopter", "meteorite_forged" }),
		LOW_MELT_TEMPER("low_melt_temper",
				new String[] { "bismuth", "bismuth_bronze" },
				new String[] { "copper", "red_copper", "bronze" }),
		UNSTABLE_OVERCLOCK("unstable_overclock",
				new String[] { "digamma", "antimatter", "schrabidium", "euphemium", "balefire_gold", "tc388" },
				new String[] { "lead", "pb209", "boron", "bismuth" });

		public final String id;
		public final String[] groupA;
		public final String[] groupB;

		AlloySynergy(String id, String[] groupA, String[] groupB) {
			this.id = id;
			this.groupA = groupA;
			this.groupB = groupB;
		}

		public String getNameKey() {
			return "mnga.forgesword.synergy." + this.id;
		}

		public String getDescKey() {
			return "mnga.forgesword.synergy." + this.id + ".desc";
		}
	}

	public static final class EvaluationResult {
		public final EnumSet<MaterialTrait> traits = EnumSet.noneOf(MaterialTrait.class);
		public final EnumSet<AlloySynergy> synergies = EnumSet.noneOf(AlloySynergy.class);
		public float frontRatio = 0.50F;
		public BalanceProfile balance = BalanceProfile.BALANCED;
	}

	public static EvaluationResult evaluate(NBTTagCompound bladeAlloy, NBTTagCompound gripAlloy,
			NBTTagCompound pommelAlloy, NBTTagCompound guardAlloy) {
		EvaluationResult out = new EvaluationResult();

		Map<String, Integer> bladeMap = readMats(bladeAlloy);
		Map<String, Integer> gripMap = readMats(gripAlloy);
		Map<String, Integer> pommelMap = readMats(pommelAlloy);
		Map<String, Integer> guardMap = readMats(guardAlloy);

		int bladeTotal = sumCounts(bladeMap);
		int gripTotal = sumCounts(gripMap);
		int pommelTotal = sumCounts(pommelMap);
		int guardTotal = sumCounts(guardMap);

		int frontBackDenom = bladeTotal + gripTotal + pommelTotal;
		if(frontBackDenom > 0) {
			out.frontRatio = (float) bladeTotal / (float) frontBackDenom;
		}
		if(out.frontRatio > 0.56F) {
			out.balance = BalanceProfile.FRONT_HEAVY;
		} else if(out.frontRatio < 0.42F) {
			out.balance = BalanceProfile.BACK_HEAVY;
		} else {
			out.balance = BalanceProfile.BALANCED;
		}

		Map<String, Integer> swordMap = new HashMap<String, Integer>();
		mergeInto(swordMap, bladeMap);
		mergeInto(swordMap, gripMap);
		mergeInto(swordMap, pommelMap);
		mergeInto(swordMap, guardMap);
		int swordTotal = bladeTotal + gripTotal + pommelTotal + guardTotal;

		// 1. 判定材料专属词条（整剑 >= 25% 或核心部件 >= 30%）
		for(MaterialTrait trait : MaterialTrait.values()) {
			if(trait.guardOrPommelOnly) {
				if(groupShare(guardMap, guardTotal, trait.materialIds) >= 0.30F
						|| groupShare(pommelMap, pommelTotal, trait.materialIds) >= 0.30F) {
					out.traits.add(trait);
				}
			} else {
				boolean active = groupShare(swordMap, swordTotal, trait.materialIds) >= 0.25F
						|| groupShare(bladeMap, bladeTotal, trait.materialIds) >= 0.30F
						|| groupShare(gripMap, gripTotal, trait.materialIds) >= 0.30F
						|| groupShare(pommelMap, pommelTotal, trait.materialIds) >= 0.30F
						|| groupShare(guardMap, guardTotal, trait.materialIds) >= 0.30F;
				if(active) {
					out.traits.add(trait);
				}
			}
		}

		// 2. 判定合金协同（常规协同：两组在整剑或剑刃中各自占比 >= 18%；危险配对单独判定）
		for(AlloySynergy syn : AlloySynergy.values()) {
			if(syn == AlloySynergy.UNSTABLE_OVERCLOCK) {
				// 危险配对：剑刃含 >= 15% 高能失稳料，且整剑缺少铅/硼/铋稳定剂 (< 10%)
				boolean volatileBlade = groupShare(bladeMap, bladeTotal, syn.groupA) >= 0.15F;
				boolean lacksStabilizer = groupShare(swordMap, swordTotal, syn.groupB) < 0.10F;
				if(volatileBlade && lacksStabilizer) {
					out.synergies.add(syn);
				}
				continue;
			}
			boolean swordMatch = groupShare(swordMap, swordTotal, syn.groupA) >= 0.18F
					&& groupShare(swordMap, swordTotal, syn.groupB) >= 0.18F;
			boolean bladeMatch = groupShare(bladeMap, bladeTotal, syn.groupA) >= 0.18F
					&& groupShare(bladeMap, bladeTotal, syn.groupB) >= 0.18F;
			if(swordMatch || bladeMatch) {
				out.synergies.add(syn);
			}
		}

		return out;
	}

	private static Map<String, Integer> readMats(NBTTagCompound alloyTag) {
		Map<String, Integer> map = new HashMap<String, Integer>();
		if(alloyTag == null || !alloyTag.hasKey("Mats")) return map;
		NBTTagCompound mats = alloyTag.getCompoundTag("Mats");
		@SuppressWarnings("unchecked")
		Iterator<String> it = mats.func_150296_c().iterator();
		while(it.hasNext()) {
			String k = it.next();
			int c = mats.getInteger(k);
			if(c > 0) map.put(k, Integer.valueOf(c));
		}
		return map;
	}

	private static int sumCounts(Map<String, Integer> map) {
		int sum = 0;
		for(Integer v : map.values()) {
			if(v != null) sum += v.intValue();
		}
		return sum;
	}

	private static void mergeInto(Map<String, Integer> dst, Map<String, Integer> src) {
		for(Map.Entry<String, Integer> e : src.entrySet()) {
			Integer prev = dst.get(e.getKey());
			dst.put(e.getKey(), Integer.valueOf((prev != null ? prev.intValue() : 0) + e.getValue().intValue()));
		}
	}

	private static float groupShare(Map<String, Integer> map, int total, String[] groupIds) {
		if(total <= 0 || map.isEmpty() || groupIds == null) return 0.0F;
		int count = 0;
		for(int i = 0; i < groupIds.length; i++) {
			Integer v = map.get(groupIds[i]);
			if(v != null) count += v.intValue();
		}
		return (float) count / (float) total;
	}
}
