package com.makentmgreatagain.herosword;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.hbm.handler.ability.IWeaponAbility;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.Item.ToolMaterial;
import net.minecraftforge.common.util.EnumHelper;

/**
 * 英雄剑 16 阶成长武器 + 7 款多段锻造半成品剑坯注册表。
 *
 * <p>命名采用 HBM 原版分段大名 + 括号工艺标签：
 * 断裂英雄剑 → 破碎英雄剑(锻接/锻平) → 重铸英雄剑(合金/刻蚀/淬火/钨钴)
 * → 英雄剑(晶化/核淬/镀铂/增殖) → 高能英雄剑(异晶/对撞/凝核) → 英雄钢剑。</p>
 */
public final class HeroSwordItems {

	private HeroSwordItems() { }

	public static ToolMaterial MAT_HERO_SWORD;

	// ---- 16 阶正式武器 ----
	public static ItemHeroSword hero_sword_01_fractured;
	public static ItemHeroSword hero_sword_02_shattered;
	public static ItemHeroSword hero_sword_03_welded;
	public static ItemHeroSword hero_sword_04_pressed;

	public static ItemHeroSword hero_sword_05_alloy;
	public static ItemHeroSword hero_sword_06_etched;
	public static ItemHeroSword hero_sword_07_quenched;
	public static ItemHeroSword hero_sword_08_tungsten;

	public static ItemHeroSword hero_sword_09_crystallized;
	public static ItemHeroSword hero_sword_10_nuke_quenched;
	public static ItemHeroSword hero_sword_11_platinum;
	public static ItemHeroSword hero_sword_12_bred;

	public static ItemHeroSword hero_sword_13_xen;
	public static ItemHeroSword hero_sword_14_collider;
	public static ItemHeroSword hero_sword_15_neutron;
	public static ItemHeroSword hero_sword_16_hero_steel;

	// ---- 7 款多段锻造中间剑坯（不可直接作武器挥砍）----
	public static ItemHeroSwordBlank hero_blank_07_diamond_clad;
	public static ItemHeroSwordBlank hero_blank_08_wc_0;
	public static ItemHeroSwordBlank hero_blank_08_wc_1;
	public static ItemHeroSwordBlank hero_blank_08_wc_2;
	public static ItemHeroSwordBlank hero_blank_08_wc_3;
	public static ItemHeroSwordBlank hero_blank_13_xen_0;
	public static ItemHeroSwordBlank hero_blank_13_xen_1;

	private static final List<ItemHeroSword> ALL_SWORDS = new ArrayList<ItemHeroSword>(16);
	private static final List<ItemHeroSwordBlank> ALL_BLANKS = new ArrayList<ItemHeroSwordBlank>(7);

	public static List<ItemHeroSword> getAllSwords() {
		return Collections.unmodifiableList(ALL_SWORDS);
	}

	public static List<ItemHeroSwordBlank> getAllBlanks() {
		return Collections.unmodifiableList(ALL_BLANKS);
	}

	public static void init() {
		if(hero_sword_01_fractured != null) return;

		MAT_HERO_SWORD = EnumHelper.addToolMaterial("MNGA_HERO_STEEL", 4, 0, 50.0F, 0.0F, 22);

		// ==== 第一段：残剑期（1~4 阶）====
		hero_sword_01_fractured = regSword(new ItemHeroSword(1, 8.0F, 0.00D, MAT_HERO_SWORD)
				.setVisual(0.45F, 0.34F, 0.28F, 0.0F, 1.12F)
				.setRarity(EnumRarity.common), "hero_sword_01_fractured");

		hero_sword_02_shattered = regSword(new ItemHeroSword(2, 12.0F, 0.00D, MAT_HERO_SWORD)
				.setVisual(0.95F, 0.45F, 0.16F, 0.12F, 1.18F)
				.setRarity(EnumRarity.common), "hero_sword_02_shattered");

		hero_sword_03_welded = regSword(new ItemHeroSword(3, 18.0F, 0.00D, MAT_HERO_SWORD)
				.setVisual(0.68F, 0.72F, 0.78F, 0.0F, 1.24F)
				.addAbility(IWeaponAbility.BEHEADER, 0)
				.setRarity(EnumRarity.common), "hero_sword_03_welded");

		hero_sword_04_pressed = regSword(new ItemHeroSword(4, 26.0F, 0.04D, MAT_HERO_SWORD)
				.setVisual(0.74F, 0.80F, 0.88F, 0.08F, 1.28F)
				.addAbility(IWeaponAbility.BEHEADER, 0)
				.setRarity(EnumRarity.common), "hero_sword_04_pressed");

		// ==== 第二段：重铸期（5~8 阶，解锁右键突进斩）====
		hero_sword_05_alloy = regSword(new ItemHeroSword(5, 36.0F, 0.06D, MAT_HERO_SWORD)
				.setVisual(0.88F, 0.56F, 0.30F, 0.22F, 1.32F)
				.setActiveSkill(ItemHeroSword.SKILL_DASH, 90)
				.addAbility(IWeaponAbility.FIRE, 0)
				.setRarity(EnumRarity.uncommon), "hero_sword_05_alloy");

		hero_sword_06_etched = regSword(new ItemHeroSword(6, 48.0F, 0.08D, MAT_HERO_SWORD)
				.setVisual(0.56F, 0.88F, 0.44F, 0.28F, 1.35F)
				.setActiveSkill(ItemHeroSword.SKILL_DASH, 90)
				.addAbility(IWeaponAbility.PHOSPHORUS, 0)
				.setRarity(EnumRarity.uncommon), "hero_sword_06_etched");

		hero_sword_07_quenched = regSword(new ItemHeroSword(7, 64.0F, 0.10D, MAT_HERO_SWORD)
				.setVisual(0.42F, 0.68F, 0.96F, 0.32F, 1.38F)
				.setActiveSkill(ItemHeroSword.SKILL_DASH, 85)
				.addAbility(IWeaponAbility.FIRE, 1)
				.addAbility(IWeaponAbility.PHOSPHORUS, 0)
				.setRarity(EnumRarity.uncommon), "hero_sword_07_quenched");

		hero_sword_08_tungsten = regSword(new ItemHeroSword(8, 84.0F, 0.12D, MAT_HERO_SWORD)
				.setVisual(0.36F, 0.68F, 0.98F, 0.42F, 1.42F)
				.setActiveSkill(ItemHeroSword.SKILL_DASH, 80)
				.addAbility(IWeaponAbility.STUN, 0)
				.addAbility(IWeaponAbility.CHAINSAW, 0)
				.setRarity(EnumRarity.rare), "hero_sword_08_tungsten");

		// ==== 第三段：核炼期（9~12 阶，9 阶起解锁弹反，12 阶进化穿透剑波）====
		hero_sword_09_crystallized = regSword(new ItemHeroSword(9, 108.0F, 0.14D, MAT_HERO_SWORD)
				.setVisual(0.92F, 0.56F, 0.86F, 0.48F, 1.46F)
				.setActiveSkill(ItemHeroSword.SKILL_DASH, 80)
				.addAbility(IWeaponAbility.STUN, 1)
				.setRarity(EnumRarity.rare), "hero_sword_09_crystallized");

		hero_sword_10_nuke_quenched = regSword(new ItemHeroSword(10, 136.0F, 0.16D, MAT_HERO_SWORD)
				.setVisual(1.00F, 0.58F, 0.16F, 0.58F, 1.50F)
				.setSecondaryColor(0.46F, 0.96F, 1.00F)
				.setActiveSkill(ItemHeroSword.SKILL_DASH, 75)
				.addAbility(IWeaponAbility.VAMPIRE, 1)
				.addAbility(IWeaponAbility.STUN, 1)
				.addAbility(IWeaponAbility.FIRE, 1)
				.setRarity(EnumRarity.rare), "hero_sword_10_nuke_quenched");

		hero_sword_11_platinum = regSword(new ItemHeroSword(11, 168.0F, 0.18D, MAT_HERO_SWORD)
				.setVisual(1.00F, 0.86F, 0.46F, 0.60F, 1.54F)
				.setSecondaryColor(0.94F, 0.96F, 1.00F)
				.setActiveSkill(ItemHeroSword.SKILL_DASH, 75)
				.addAbility(IWeaponAbility.VAMPIRE, 1)
				.addAbility(IWeaponAbility.PHOSPHORUS, 1)
				.setRarity(EnumRarity.rare), "hero_sword_11_platinum");

		hero_sword_12_bred = regSword(new ItemHeroSword(12, 204.0F, 0.20D, MAT_HERO_SWORD)
				.setVisual(0.32F, 0.96F, 0.52F, 0.68F, 1.58F)
				.setActiveSkill(ItemHeroSword.SKILL_WAVE, 70)
				.addAbility(IWeaponAbility.RADIATION, 1)
				.addAbility(IWeaponAbility.VAMPIRE, 1)
				.setRarity(EnumRarity.rare), "hero_sword_12_bred");

		// ==== 第四段：终局期（13~16 阶，三连/弹反鸣锋双斩）====
		hero_sword_13_xen = regSword(new ItemHeroSword(13, 245.0F, 0.22D, MAT_HERO_SWORD)
				.setVisual(0.74F, 0.38F, 1.00F, 0.74F, 1.62F)
				.setActiveSkill(ItemHeroSword.SKILL_WAVE, 70)
				.addAbility(IWeaponAbility.VAMPIRE, 2)
				.addAbility(IWeaponAbility.STUN, 2)
				.setRarity(EnumRarity.epic), "hero_sword_13_xen");

		hero_sword_14_collider = regSword(new ItemHeroSword(14, 290.0F, 0.24D, MAT_HERO_SWORD)
				.setVisual(1.00F, 0.40F, 0.22F, 0.82F, 1.66F)
				.setSecondaryColor(0.38F, 0.94F, 1.00F)
				.setActiveSkill(ItemHeroSword.SKILL_WAVE, 65)
				.addAbility(IWeaponAbility.RADIATION, 2)
				.addAbility(IWeaponAbility.VAMPIRE, 2)
				.addAbility(IWeaponAbility.FIRE, 1)
				.setRarity(EnumRarity.epic), "hero_sword_14_collider");

		hero_sword_15_neutron = regSword(new ItemHeroSword(15, 340.0F, 0.26D, MAT_HERO_SWORD)
				.setVisual(0.68F, 0.88F, 1.00F, 0.88F, 1.70F)
				.setSecondaryColor(0.95F, 0.98F, 1.00F)
				.setActiveSkill(ItemHeroSword.SKILL_WAVE, 65)
				.addAbility(IWeaponAbility.VAMPIRE, 3)
				.addAbility(IWeaponAbility.STUN, 3)
				.addAbility(IWeaponAbility.PHOSPHORUS, 1)
				.setRarity(EnumRarity.epic), "hero_sword_15_neutron");

		hero_sword_16_hero_steel = regSword(new ItemHeroSword(16, 400.0F, 0.30D, MAT_HERO_SWORD)
				.setVisual(0.45F, 0.92F, 1.00F, 1.00F, 1.76F)
				.setSecondaryColor(1.00F, 0.86F, 0.42F)
				.setActiveSkill(ItemHeroSword.SKILL_SANCTUM, 60)
				.addAbility(IWeaponAbility.VAMPIRE, 4)
				.addAbility(IWeaponAbility.STUN, 3)
				.addAbility(IWeaponAbility.PHOSPHORUS, 1)
				.addAbility(IWeaponAbility.BEHEADER, 0)
				.setRarity(EnumRarity.epic), "hero_sword_16_hero_steel");

		// ==== 7 款中间剑坯 ====
		hero_blank_07_diamond_clad = regBlank(new ItemHeroSwordBlank(0.35F, 0.92F, 0.98F, 0.20F, EnumRarity.uncommon), "hero_blank_07_diamond_clad");
		hero_blank_08_wc_0 = regBlank(new ItemHeroSwordBlank(0.50F, 0.52F, 0.56F, 0.00F, EnumRarity.uncommon), "hero_blank_08_wc_0");
		hero_blank_08_wc_1 = regBlank(new ItemHeroSwordBlank(0.96F, 0.36F, 0.12F, 0.26F, EnumRarity.uncommon), "hero_blank_08_wc_1");
		hero_blank_08_wc_2 = regBlank(new ItemHeroSwordBlank(1.00F, 0.72F, 0.22F, 0.42F, EnumRarity.rare), "hero_blank_08_wc_2");
		hero_blank_08_wc_3 = regBlank(new ItemHeroSwordBlank(0.55F, 0.84F, 1.00F, 0.56F, EnumRarity.rare), "hero_blank_08_wc_3");
		hero_blank_13_xen_0 = regBlank(new ItemHeroSwordBlank(0.68F, 0.36F, 0.94F, 0.22F, EnumRarity.rare), "hero_blank_13_xen_0");
		hero_blank_13_xen_1 = regBlank(new ItemHeroSwordBlank(0.86F, 0.54F, 1.00F, 0.52F, EnumRarity.epic), "hero_blank_13_xen_1");
	}

	private static ItemHeroSword regSword(Item item, String name) {
		ItemHeroSword sword = (ItemHeroSword) item;
		sword.setUnlocalizedName(name);
		sword.setTextureName("makentmgreatagain:" + name);
		sword.setCreativeTab(ModCreativeTabs.TAB_GEAR);
		GameRegistry.registerItem(sword, name);
		ALL_SWORDS.add(sword);
		return sword;
	}

	private static ItemHeroSwordBlank regBlank(ItemHeroSwordBlank blank, String name) {
		blank.setUnlocalizedName(name);
		blank.setTextureName("makentmgreatagain:" + name);
		GameRegistry.registerItem(blank, name);
		ALL_BLANKS.add(blank);
		return blank;
	}
}
