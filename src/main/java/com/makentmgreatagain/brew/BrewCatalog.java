package com.makentmgreatagain.brew;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.hbm.potion.HbmPotion;
import com.makentmgreatagain.brew.BrewData.BrewEffect;
import com.makentmgreatagain.init.ModItems;
import com.makentmgreatagain.items.ItemIndustrialBottle;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;

/**
 * 酿造与藏酒创造标签页的 35 款安全藏酒目录（1 空瓶 + 34 成品酒），
 * 仅收录无易燃易爆/掉落危险/核装药/衰变危害的常规佳酿、特色工艺酒与暗窖自然陈化酒，
 * 并统一为 Tooltip 与 NEI 提供「大致怎么酿 / 怎么窖藏」的配方指引。
 */
public final class BrewCatalog {

	private BrewCatalog() {}

	public static final class CatalogEntry {
		public final String id;
		public final String autoName;
		public final boolean isCellar;
		public final String guideLangKey;
		public final String dialLangKey;
		private final DataBuilder builder;

		CatalogEntry(String id, String autoName, boolean isCellar, DataBuilder builder) {
			this.id = id;
			this.autoName = autoName;
			this.isCellar = isCellar;
			this.guideLangKey = "mnga.brew.guide." + id;
			this.dialLangKey = "mnga.brew.guide." + id + ".dial";
			this.builder = builder;
		}

		public BrewData createData() {
			BrewData d = builder.build();
			d.autoName = autoName;
			if(d.brewerName == null || d.brewerName.length() == 0) {
				d.brewerName = isCellar ? "暗窖典藏" : "名庄典藏";
			}
			d.batchNumber = 1;
			d.brewDay = 1L;
			// 强制清零所有危险/爆炸/掉落/衰变/核装药字段，确保创造目录绝对安全
			d.hazRadiation = 0.0F;
			d.hazDigamma = 0.0F;
			d.hazHot = 0.0F;
			d.hazBlinding = 0.0F;
			d.hazAsbestos = 0.0F;
			d.hazCoal = 0.0F;
			d.hazHydro = 0.0F;
			d.hazExplosive = 0.0F;
			d.residualRad = "铀子厨特调".equals(autoName) ? 0.721F : ("快速衰变".equals(autoName) ? 200.0F : 0.0F);
			d.dropMask = BrewData.DROP_NONE;
			for(int i = 0; i < BrewData.DROP_FLAG_COUNT; i++) {
				d.dropCounts[i] = 0;
			}
			d.decayMaxTicks = 0;
			d.decayNuclear = false;
			d.nukeCoreYield = 0;
			d.nukeIgniter = false;
			d.nukeType = BrewData.NUKE_TYPE_STANDARD;
			return d;
		}

		public ItemStack createStack(Item bottleItem) {
			Item item = bottleItem != null ? bottleItem : ModItems.industrial_bottle;
			if(item == null) return null;
			ItemStack stack = new ItemStack(item, 1, ItemIndustrialBottle.META_FILLED);
			createData().writeToStack(stack);
			return stack;
		}
	}

	private interface DataBuilder {
		BrewData build();
	}

	private static List<CatalogEntry> entries;
	private static Map<String, CatalogEntry> byName;
	private static ItemStack cachedTabIcon;

	private static void ensureInit() {
		if(entries != null) return;
		List<CatalogEntry> list = new ArrayList<CatalogEntry>(34);

		// ==================== 一、13 款安全传奇与彩蛋名酒 ====================

		// 1. 波尔多传世红酒
		list.add(new CatalogEntry("bordeaux", "波尔多传世红酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NATURAL, 18,
						14.5F, 94.0F, 0x7A1128, 0xFFD24D, false, 42, 22, 14, 8);
				addTags(d, "★ 传说秘酿", "红宝石挂杯", "庄园橡木");
				addEff(d, Potion.regeneration.id, 20 * 150, 1);
				addEff(d, Potion.resistance.id, 20 * 240, 0);
				d.restoreFood = 4;
				return d;
			}
		}));

		// 2. 高地单麦威士忌
		list.add(new CatalogEntry("whisky", "高地单麦威士忌", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NATURAL, 21,
						46.0F, 92.5F, 0xC97622, 0xE6B84C, false, 22, 10, 26, 36);
				addTags(d, "★ 传说秘酿", "泥煤烟熏", "单桶麦芽");
				addEff(d, Potion.damageBoost.id, 20 * 180, 1);
				addEff(d, Potion.resistance.id, 20 * 180, 0);
				return d;
			}
		}));

		// 3. 诺文斯克月光私酒
		list.add(new CatalogEntry("moonshine", "诺文斯克月光私酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NATURAL, 12,
						72.0F, 91.0F, 0xE6F4FA, 0xB8E2F2, false, 18, 8, 16, 48);
				addTags(d, "★ 传说秘酿", "六次精馏", "藏身处私酿");
				addEff(d, Potion.damageBoost.id, 20 * 180, 1);
				addEff(d, Potion.resistance.id, 20 * 180, 0);
				return d;
			}
		}));

		// 4. 古法百草陶瓮酒
		list.add(new CatalogEntry("herbal", "古法百草陶瓮酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_PHARMA, BrewData.AGING_STONE, 16,
						24.0F, 93.0F, 0x5FB86A, 0xD4B56A, false, 18, 14, 34, 12);
				addTags(d, "★ 传说秘酿", "石瓮百草", "强心回春");
				d.cleanseRad = 60.0F;
				d.antiDizzy = true;
				addEff(d, Potion.regeneration.id, 20 * 210, 1);
				addEff(d, Potion.resistance.id, 20 * 240, 0);
				addEff(d, Potion.field_76434_w.id, 20 * 240, 0);
				return d;
			}
		}));

		// 5. 镉柳净辐青酿
		list.add(new CatalogEntry("willow", "镉柳净辐青酿", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_PHARMA, BrewData.AGING_LEAD, 10,
						22.0F, 93.5F, 0x3AC29E, 0x80F2D4, false, 14, 18, 36, 10);
				addTags(d, "★ 传说秘酿", "富镉柳韵", "铅盾清辐");
				d.cleanseRad = 120.0F;
				d.antiDizzy = true;
				addRadX(d, 20 * 360);
				addEff(d, Potion.resistance.id, 20 * 240, 1);
				return d;
			}
		}));

		// 6. 废土战地圣水
		list.add(new CatalogEntry("elixir", "废土战地圣水", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_PHARMA, BrewData.AGING_RESTED, 8,
						16.0F, 94.5F, 0xFFB84D, 0xFFE680, false, 32, 16, 22, 8);
				addTags(d, "★ 传说秘酿", "战地灵药", "清辐回春");
				d.cleanseRad = 150.0F;
				d.instantHeal = 6.0F;
				d.cureDebuffs = true;
				addEff(d, Potion.regeneration.id, 20 * 150, 1);
				addRadX(d, 20 * 300);
				return d;
			}
		}));

		// 7. 翡翠飞叶苦艾酒
		list.add(new CatalogEntry("absinthe", "翡翠飞叶苦艾酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_PHARMA, BrewData.AGING_STONE, 14,
						68.0F, 95.0F, 0x38D96C, 0xA8FF78, true, 16, 12, 44, 28);
				addTags(d, "★ 传说秘酿", "绿精灵", "飘逸隐踪");
				addEff(d, Potion.invisibility.id, 20 * 240, 0);
				addEff(d, Potion.nightVision.id, 20 * 240, 0);
				addEff(d, Potion.jump.id, 20 * 240, 1);
				addEff(d, Potion.resistance.id, 20 * 240, 1);
				return d;
			}
		}));

		// 8. 废土烟枪重泥煤
		list.add(new CatalogEntry("peated_smoke", "废土烟枪重泥煤", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NATURAL, 15,
						64.0F, 93.5F, 0x8F5A24, 0x62FF7A, true, 12, 10, 42, 46);
				addTags(d, "★ 传说秘酿", "焦烟核菌", "老兵烈魂");
				addEff(d, Potion.damageBoost.id, 20 * 240, 1);
				addEff(d, Potion.resistance.id, 20 * 240, 1);
				addEff(d, Potion.nightVision.id, 20 * 240, 0);
				return d;
			}
		}));

		// 9. 量子香槟
		list.add(new CatalogEntry("quantum", "量子香槟", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_RESTED, 5,
						18.0F, 95.0F, 0x33EBFF, 0x66F5FF, true, 52, 18, 10, 12);
				addTags(d, "★ 传说秘酿", "星耀气泡", "量子微醺");
				d.xpBonus = 45;
				addEff(d, Potion.moveSpeed.id, 20 * 240, 1);
				addEff(d, Potion.digSpeed.id, 20 * 240, 1);
				return d;
			}
		}));

		// 10. 异星暮光甘露
		list.add(new CatalogEntry("xen", "异星暮光甘露", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_NUCLEAR, BrewData.AGING_RESTED, 12,
						28.0F, 96.0F, 0x7A5CFF, 0xC77DFF, true, 30, 16, 14, 18);
				addTags(d, "★ 传说秘酿", "异界极光", "星尘回甘");
				d.xpBonus = 120;
				addEff(d, Potion.nightVision.id, 20 * 300, 0);
				addEff(d, Potion.digSpeed.id, 20 * 240, 1);
				addEff(d, Potion.jump.id, 20 * 240, 1);
				return d;
			}
		}));

		// 11. 切尔诺贝利之泪
		list.add(new CatalogEntry("chernobyl", "切尔诺贝利之泪", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_NUCLEAR, BrewData.AGING_GAMMA, 30,
						42.0F, 95.5F, 0x2CE6FF, 0x38F2FF, true, 12, 14, 24, 26);
				addTags(d, "★ 传说秘酿", "冰蓝绝唱", "电离悲歌");
				d.cleanseRad = 35.0F;
				addEff(d, Potion.nightVision.id, 20 * 240, 0);
				addEff(d, Potion.damageBoost.id, 20 * 180, 1);
				addRadX(d, 20 * 240);
				return d;
			}
		}));

		// 12. 冰冰冰
		list.add(new CatalogEntry("bingbingbing", "冰冰冰", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NONE, 0,
						9.9F, 97.5F, 0x42E8FF, 0x55F0FF, true, 12, 18, 28, 6);
				addTags(d, "99.1%纯度", "透心凉", "上头极速");
				d.cleanseRad = 200.0F;
				d.extinguishFire = true;
				d.antiDizzy = true;
				d.cureDebuffs = true;
				d.specialTrait = BrewData.TRAIT_CRYO_NOVA;
				addRadX(d, 20 * 180);
				addEff(d, Potion.digSpeed.id, 20 * 180, 1);
				addEff(d, Potion.moveSpeed.id, 20 * 180, 1);
				addEff(d, Potion.nightVision.id, 20 * 180, 0);
				addEff(d, Potion.weakness.id, 20 * 120, 0);
				return d;
			}
		}));

		// 13. 曼巴特调 · 24号（纯净饮用版，不带掉落自旋等特殊掉落词条）
		list.add(new CatalogEntry("mamba", "曼巴特调 · 24号", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_RESTED, 8,
						24.0F, 96.0F, 0x8D38FF, 0xFFD24D, true, 28, 12, 24, 16);
				addTags(d, "★ 传说秘酿", "紫金荣光", "曼巴精神");
				d.xpBonus = 24;
				addEff(d, Potion.jump.id, 20 * 240, 2);
				addEff(d, Potion.moveSpeed.id, 20 * 240, 1);
				addEff(d, Potion.resistance.id, 20 * 180, 1);
				return d;
			}
		}));

		// ==================== 二、6 款路线 / 器皿 / 特殊事件代表酒 ====================

		// 14. 木桶精酿果酒
		list.add(new CatalogEntry("craft_oak", "木桶精酿果酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NATURAL, 10,
						12.5F, 86.0F, 0xC94E42, 0xE6B84C, false, 50, 22, 10, 6);
				addTags(d, "橡木醇香", "清甜果酸", "微醺甘醇");
				d.restoreFood = 5;
				d.specialTrait = BrewData.TRAIT_BOTANICAL_AURA;
				addEff(d, Potion.field_76444_x.id, 20 * 180, 1);
				addEff(d, Potion.jump.id, 20 * 180, 0);
				return d;
			}
		}));

		// 15. 铜釜脱硫烈酒
		list.add(new CatalogEntry("distill_copper", "铜釜脱硫烈酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_COPPER, 8,
						56.0F, 88.5F, 0xD98B38, 0xF2B857, false, 20, 8, 12, 42);
				addTags(d, "铜釜脱硫", "醇厚麦汁", "烘烤谷香");
				addEff(d, Potion.damageBoost.id, 20 * 180, 1);
				addEff(d, Potion.fireResistance.id, 20 * 180, 0);
				return d;
			}
		}));

		// 16. 石瓮草本药酒
		list.add(new CatalogEntry("pharma_stone", "石瓮草本药酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_PHARMA, BrewData.AGING_STONE, 14,
						18.0F, 89.0F, 0x4EA86B, 0xC8A24A, false, 18, 14, 38, 10);
				addTags(d, "玄武地窖", "草药秘辛", "明目回甘");
				d.antiDizzy = true;
				d.instantHeal = 4.0F;
				addEff(d, Potion.field_76434_w.id, 20 * 240, 0);
				addEff(d, Potion.regeneration.id, 20 * 150, 0);
				addEff(d, Potion.resistance.id, 20 * 200, 0);
				return d;
			}
		}));

		// 17. 铅盾净酿酒
		list.add(new CatalogEntry("vessel_lead", "铅盾净酿酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_PHARMA, BrewData.AGING_LEAD, 6,
						20.0F, 87.5F, 0x628099, 0x99C2D9, false, 16, 14, 34, 12);
				addTags(d, "铅盾净酿", "清辐回春", "解毒澄清");
				d.cleanseRad = 80.0F;
				d.antiDizzy = true;
				addRadX(d, 20 * 240);
				addEff(d, Potion.resistance.id, 20 * 200, 0);
				return d;
			}
		}));

		// 18. 冰窖冷萃酒
		list.add(new CatalogEntry("vessel_cryo", "冰窖冷萃酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_CRYO, 6,
						16.0F, 88.0F, 0x6CD9F5, 0xA8EEFF, false, 44, 24, 8, 4);
				addTags(d, "冰窖冷萃", "冰爽沁喉", "清甜果酸");
				d.extinguishFire = true;
				d.specialTrait = BrewData.TRAIT_CRYO_NOVA;
				addEff(d, Potion.fireResistance.id, 20 * 240, 0);
				addEff(d, Potion.moveSpeed.id, 20 * 180, 0);
				return d;
			}
		}));

		// 19. 醒神清露（醉翁之意不在酒）
		list.add(new CatalogEntry("beyond_bottle", "醒神清露", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_RESTED, 3,
						3.5F, 92.0F, 0x6BF0D0, 0xA6FFE8, false, 36, 20, 12, 4);
				addTags(d, "醉翁之意", "不在酒中", "清冽顺口");
				d.xpBonus = 135;
				d.antiDizzy = true;
				d.cureDebuffs = true;
				d.instantHeal = 5.0F;
				d.restoreFood = 6;
				d.specialTrait = BrewData.TRAIT_MAGNET_SIPHON;
				addEff(d, Potion.nightVision.id, 20 * 240, 0);
				addEff(d, Potion.digSpeed.id, 20 * 240, 1);
				return d;
			}
		}));

		// ==================== 三、12 款 HBM 暗窖隐藏地窖酒 ====================

		// 20. 深水工程酒
		list.add(new CatalogEntry("cellar_deep_sea", "深水工程酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_STONE, 10, 14.0F, 91.5F, 0x1E90D6, 0x70D4FF, false,
						BrewData.SECRET_BIT_DEEP_SEA, "深水工程", "地窖老熟");
				addEff(d, Potion.waterBreathing.id, 20 * 240, 0);
				return d;
			}
		}));

		// 21. 压窖保命酒
		list.add(new CatalogEntry("cellar_bedrock", "压窖保命酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_STONE, 10, 28.0F, 94.0F, 0x4A1C7A, 0xC084FC, false,
						BrewData.SECRET_BIT_BEDROCK, "压窖保命", "地窖老熟");
				addEff(d, Potion.resistance.id, 20 * 240, 0);
				return d;
			}
		}));

		// 22. 稳态隔绝酒
		list.add(new CatalogEntry("cellar_end_void", "稳态隔绝酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_RESTED, 10, 22.0F, 93.0F, 0xA855F7, 0xE9D5FF, false,
						BrewData.SECRET_BIT_END_VOID, "稳态隔绝", "地窖老熟");
				d.cureDebuffs = true;
				addEff(d, Potion.nightVision.id, 20 * 240, 0);
				return d;
			}
		}));

		// 23. 金窖保养酒
		list.add(new CatalogEntry("cellar_gilded", "金窖保养酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_NATURAL, 12, 16.0F, 96.0F, 0xF5C542, 0xFFF099, false,
						BrewData.SECRET_BIT_GILDED, "金窖保养", "地窖老熟");
				d.xpBonus = 30;
				addEff(d, Potion.regeneration.id, 20 * 150, 0);
				return d;
			}
		}));

		// 24. 催产菌酿
		list.add(new CatalogEntry("cellar_mycelium", "催产菌酿", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_RESTED, 10, 12.0F, 90.0F, 0x7A5C99, 0xB89CD9, false,
						BrewData.SECRET_BIT_MYCELIUM, "催产菌酿", "地窖老熟");
				d.restoreFood = 4;
				addEff(d, Potion.regeneration.id, 20 * 120, 0);
				return d;
			}
		}));

		// 25. 核池冷酿
		list.add(new CatalogEntry("cellar_cryo_rad", "核池冷酿", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_GAMMA, 10, 24.0F, 96.0F, 0x2CE6FF, 0x7CF4FF, true,
						BrewData.SECRET_BIT_CRYO_RAD, "核池冷酿", "地窖老熟");
				d.extinguishFire = true;
				d.cleanseRad = 50.0F;
				addRadX(d, 20 * 240);
				return d;
			}
		}));

		// 26. 工坊催产酒
		list.add(new CatalogEntry("cellar_furnace", "工坊催产酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_RESTED, 10, 34.0F, 91.0F, 0xD9481E, 0xFFA26B, false,
						BrewData.SECRET_BIT_FURNACE, "工坊催产", "地窖老熟");
				addEff(d, Potion.fireResistance.id, 20 * 240, 0);
				return d;
			}
		}));

		// 27. 机房充能酒
		list.add(new CatalogEntry("cellar_redstone", "机房充能酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_RESTED, 10, 20.0F, 92.0F, 0xE63946, 0xFF9E9E, false,
						BrewData.SECRET_BIT_REDSTONE, "机房充能", "地窖老熟");
				addEff(d, Potion.moveSpeed.id, 20 * 180, 0);
				return d;
			}
		}));

		// 28. 清肺排毒酒
		list.add(new CatalogEntry("cellar_lead_shield", "清肺排毒酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_LEAD, 10, 18.0F, 92.5F, 0x628099, 0xA8C8DE, false,
						BrewData.SECRET_BIT_LEAD_SHIELD, "清肺排毒", "地窖老熟");
				d.antiDizzy = true;
				d.cleanseRad = 40.0F;
				addEff(d, Potion.resistance.id, 20 * 200, 0);
				return d;
			}
		}));

		// 29. 拆迁工兵酒
		list.add(new CatalogEntry("cellar_workshop", "拆迁工兵酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_STONE, 10, 26.0F, 91.5F, 0xA8B0B8, 0xDCE3EB, false,
						BrewData.SECRET_BIT_WORKSHOP, "拆迁工兵", "地窖老熟");
				addEff(d, Potion.digSpeed.id, 20 * 240, 1);
				return d;
			}
		}));

		// 30. 高空施工酒
		list.add(new CatalogEntry("cellar_sky_loft", "高空施工酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_RESTED, 10, 15.0F, 91.0F, 0xCBE8FF, 0xEBF7FF, false,
						BrewData.SECRET_BIT_SKY_LOFT, "高空施工", "地窖老熟");
				addEff(d, Potion.jump.id, 20 * 200, 0);
				return d;
			}
		}));

		// 31. 防爆工兵酒（纯防爆饮品，酒瓶本身无任何爆炸危险）
		list.add(new CatalogEntry("cellar_ordnance", "防爆工兵酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseCellarBrew(BrewData.AGING_STONE, 10, 32.0F, 92.0F, 0x7A3828, 0xD98B6A, false,
						BrewData.SECRET_BIT_ORDNANCE, "防爆工兵", "地窖老熟");
				addEff(d, Potion.resistance.id, 20 * 240, 0);
				return d;
			}
		}));

		// ==================== 四、3 款暗窖自然演进风味酒 ====================

		// 32. 天然起泡酒
		list.add(new CatalogEntry("cellar_sparkling", "天然起泡酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NATURAL, 9,
						11.5F, 89.5F, 0xF0DF7A, 0xFFF4B8, false, 48, 22, 8, 6);
				d.cellarDays = 7;
				d.cellarFlags = BrewData.CELLAR_BIT_MILESTONE_7 | BrewData.CELLAR_BIT_SPARKLING;
				addTags(d, "天然起泡", "地窖老熟", "微醺甘醇");
				addEff(d, Potion.moveSpeed.id, 20 * 200, 0);
				addEff(d, Potion.jump.id, 20 * 200, 0);
				return d;
			}
		}));

		// 33. 陈年老醋
		list.add(new CatalogEntry("cellar_vinegar", "陈年老醋", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_STONE, 32,
						2.0F, 90.0F, 0x6B3B18, 0xC8984C, false, 14, 95, 16, 6);
				d.cellarDays = 32;
				d.cellarFlags = BrewData.CELLAR_BIT_MILESTONE_7 | BrewData.CELLAR_BIT_MILESTONE_15
						| BrewData.CELLAR_BIT_MILESTONE_30 | BrewData.CELLAR_BIT_VINEGAR;
				d.cureDebuffs = true;
				d.instantHeal = 4.0F;
				d.antiDizzy = true;
				addTags(d, "陈年老醋", "酸爽醒神");
				addEff(d, Potion.digSpeed.id, 20 * 200, 0);
				return d;
			}
		}));

		// 34. 三十年镇窖老酒
		list.add(new CatalogEntry("cellar_vintage30", "三十年镇窖老酒", true, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NATURAL, 35,
						26.0F, 98.0F, 0x9C4418, 0xFFD966, false, 36, 16, 18, 14);
				d.cellarDays = 30;
				d.cellarFlags = BrewData.CELLAR_BIT_MILESTONE_7 | BrewData.CELLAR_BIT_MILESTONE_15
						| BrewData.CELLAR_BIT_MILESTONE_30;
				d.antiDizzy = true;
				d.xpBonus = 70;
				addTags(d, "地窖老熟", "橡木醇香", "庄园橡木");
				addEff(d, Potion.regeneration.id, 20 * 210, 1);
				addEff(d, Potion.resistance.id, 20 * 260, 0);
				return d;
			}
		}));

		// ==================== 五、国内外知名名酒（18 大系列 · 含茅台品质分级与假酒） ====================

		// 35. 飞天茅台（顶配酱香）
		list.add(new CatalogEntry("maotai_feitian", "飞天茅台", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_STONE, 18,
						53.0F, 97.5F, 0xF7F1DE, 0xFFCC22, false, 18, 12, 16, 36);
				d.antiDizzy = true;
				addTags(d, "★ 传说秘酿", "53度酱香", "空杯留香");
				addEff(d, Potion.resistance.id, 20 * 240, 1);
				addEff(d, Potion.regeneration.id, 20 * 150, 1);
				addEff(d, Potion.damageBoost.id, 20 * 240, 0);
				addEff(d, Potion.field_76443_y.id, 80, 0);
				return d;
			}
		}));

		// 36. 茅台王子酒
		list.add(new CatalogEntry("maotai_prince", "茅台王子酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_STONE, 10,
						53.0F, 84.5F, 0xF0E9D2, 0xE6B84C, false, 16, 12, 18, 38);
				addTags(d, "★ 名酒传承", "酱香醇厚", "回味悠长");
				addEff(d, Potion.regeneration.id, 20 * 180, 0);
				addEff(d, Potion.resistance.id, 20 * 210, 0);
				addEff(d, Potion.damageBoost.id, 20 * 180, 0);
				return d;
			}
		}));

		// 37. 茅台迎宾酒
		list.add(new CatalogEntry("maotai_yingbin", "茅台迎宾酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_STONE, 5,
						53.0F, 74.5F, 0xEAE3CC, 0xCFA554, false, 14, 12, 20, 40);
				addTags(d, "★ 名酒传承", "入门酱香", "绵柔顺口");
				addEff(d, Potion.regeneration.id, 20 * 120, 0);
				addEff(d, Potion.resistance.id, 20 * 150, 0);
				return d;
			}
		}));

		// 38. 茅台镇老酒
		list.add(new CatalogEntry("maotai_town", "茅台镇老酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NONE, 2,
						52.0F, 65.0F, 0xE0D9C4, 0xB0925C, false, 12, 14, 22, 42);
				addTags(d, "★ 名酒传承", "镇产酱香", "微焦粮香");
				addEff(d, Potion.damageBoost.id, 20 * 120, 0);
				addEff(d, Potion.resistance.id, 20 * 120, 0);
				return d;
			}
		}));

		// 39. 飞大茅台（假茅台代表图鉴）
		list.add(new CatalogEntry("maotai_fake", "飞大茅台", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NONE, 0,
						52.0F, 34.0F, 0xDFDEC6, 0x9E8E72, false, 8, 16, 32, 54);
				addTags(d, "高仿假酒", "酒精勾兑", "入口辣喉");
				addEff(d, Potion.confusion.id, 20 * 8, 0);
				addEff(d, Potion.moveSlowdown.id, 20 * 10, 0);
				return d;
			}
		}));

		// 40. 五粮液
		list.add(new CatalogEntry("wuliangye", "五粮液", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_STONE, 10,
						52.0F, 94.0F, 0xF2EFE4, 0xFFD24D, false, 22, 10, 14, 34);
				addTags(d, "★ 名酒传承", "浓香典范", "五谷谐调");
				addEff(d, Potion.damageBoost.id, 20 * 210, 0);
				addEff(d, Potion.digSpeed.id, 20 * 210, 0);
				addEff(d, Potion.resistance.id, 20 * 180, 0);
				return d;
			}
		}));

		// 41. 汾酒
		list.add(new CatalogEntry("fenjiu", "汾酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_COPPER, 8,
						48.0F, 91.5F, 0xEDF5F7, 0x78D4E6, false, 16, 10, 10, 28);
				d.antiDizzy = true;
				addTags(d, "★ 名酒传承", "清香纯正", "一清到底");
				addEff(d, Potion.moveSpeed.id, 20 * 210, 0);
				addEff(d, Potion.nightVision.id, 20 * 240, 0);
				return d;
			}
		}));

		// 42. 绍兴女儿红
		list.add(new CatalogEntry("nuerhong", "绍兴女儿红", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_STONE, 18,
						16.0F, 93.0F, 0xB86A24, 0xD93B3B, false, 32, 14, 12, 10);
				d.restoreFood = 5;
				d.cleanseRad = 25.0F;
				addTags(d, "★ 名酒传承", "坛藏黄酒", "温润醇厚");
				addEff(d, Potion.regeneration.id, 20 * 180, 0);
				return d;
			}
		}));

		// 43. 桂花陈酒
		list.add(new CatalogEntry("osmanthus_wine", "桂花陈酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_STONE, 6,
						18.0F, 90.0F, 0xE8B938, 0xFFE066, false, 42, 14, 6, 6);
				addTags(d, "★ 名酒传承", "金桂幽香", "清甜绵柔");
				addEff(d, Potion.moveSpeed.id, 20 * 180, 0);
				addEff(d, Potion.jump.id, 20 * 180, 0);
				addEff(d, Potion.regeneration.id, 20 * 120, 0);
				return d;
			}
		}));

		// 44. 草原奶酒
		list.add(new CatalogEntry("milk_spirit", "草原奶酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NONE, 3,
						38.0F, 89.5F, 0xF4EFE2, 0x8FD4E8, false, 30, 8, 8, 22);
				d.cureDebuffs = true;
				addTags(d, "★ 名酒传承", "奶香凛冽", "草原豪情");
				addEff(d, Potion.resistance.id, 20 * 210, 0);
				addEff(d, Potion.fireResistance.id, 20 * 180, 0);
				return d;
			}
		}));

		// 45. 日本清酒
		list.add(new CatalogEntry("sake", "日本清酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_CRYO, 4,
						16.0F, 91.0F, 0xEFF3F5, 0xC8E4F0, false, 20, 12, 8, 8);
				d.antiDizzy = true;
				addTags(d, "★ 名酒传承", "淡丽辛口", "冰泉米酿");
				addEff(d, Potion.moveSpeed.id, 20 * 180, 0);
				addEff(d, Potion.digSpeed.id, 20 * 180, 0);
				return d;
			}
		}));

		// 46. 梅酒
		list.add(new CatalogEntry("umeshu", "梅酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NONE, 3,
						14.0F, 90.5F, 0xD99A32, 0xF0C05A, false, 44, 24, 4, 4);
				d.restoreFood = 4;
				addTags(d, "★ 名酒传承", "青梅酸甜", "果韵清雅");
				addEff(d, Potion.regeneration.id, 20 * 150, 0);
				addEff(d, Potion.moveSpeed.id, 20 * 150, 0);
				return d;
			}
		}));

		// 47. 真露烧酒
		list.add(new CatalogEntry("soju", "真露烧酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NATURAL, 2,
						20.0F, 88.0F, 0xE8F6FA, 0x4CC98A, false, 18, 6, 8, 12);
				d.antiDizzy = true;
				d.cleanseRad = 20.0F;
				addTags(d, "★ 名酒传承", "竹炭净滤", "清爽易饮");
				addEff(d, Potion.moveSpeed.id, 20 * 180, 0);
				return d;
			}
		}));

		// 48. 俄罗斯伏特加
		list.add(new CatalogEntry("russian_vodka", "俄罗斯伏特加", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_CRYO, 4,
						40.0F, 92.0F, 0xE2F2FA, 0x8CD4F5, false, 8, 6, 10, 34);
				d.cleanseRad = 30.0F;
				addTags(d, "★ 名酒传承", "极寒冽净", "战斗民族");
				addEff(d, Potion.resistance.id, 20 * 180, 1);
				addEff(d, Potion.damageBoost.id, 20 * 180, 0);
				return d;
			}
		}));

		// 49. 干邑白兰地
		list.add(new CatalogEntry("cognac", "干邑白兰地", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NATURAL, 15,
						42.0F, 94.5F, 0xA8531E, 0xE6B84C, false, 24, 14, 16, 26);
				addTags(d, "★ 名酒传承", "生命之水", "橡木果香");
				addEff(d, Potion.regeneration.id, 20 * 150, 1);
				addEff(d, Potion.resistance.id, 20 * 240, 0);
				return d;
			}
		}));

		// 50. 伦敦干金酒
		list.add(new CatalogEntry("london_gin", "伦敦干金酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_COPPER, 3,
						45.0F, 90.5F, 0xE3F2EC, 0x78C8A8, false, 8, 12, 22, 28);
				d.antiDizzy = true;
				addTags(d, "★ 名酒传承", "杜松清香", "干冽通透");
				addEff(d, Potion.nightVision.id, 20 * 240, 0);
				addEff(d, Potion.moveSpeed.id, 20 * 210, 0);
				return d;
			}
		}));

		// 51. 野格利口酒
		list.add(new CatalogEntry("jagermeister", "野格利口酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_PHARMA, BrewData.AGING_STONE, 6,
						35.0F, 92.0F, 0x3E2314, 0xE87A24, false, 28, 10, 28, 22);
				addTags(d, "★ 名酒传承", "56味草本", "冰饮绝配");
				addEff(d, Potion.damageBoost.id, 20 * 180, 0);
				addEff(d, Potion.resistance.id, 20 * 210, 0);
				addEff(d, Potion.regeneration.id, 20 * 120, 0);
				return d;
			}
		}));

		// 52. 慕尼黑黑啤
		list.add(new CatalogEntry("munich_dunkel", "慕尼黑黑啤", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NONE, 1,
						6.0F, 89.0F, 0x4A2A16, 0xD49B38, false, 24, 8, 28, 4);
				d.restoreFood = 6;
				addTags(d, "★ 名酒传承", "焦香麦芽", "绵密黑泡");
				addEff(d, Potion.digSpeed.id, 20 * 210, 0);
				addEff(d, Potion.resistance.id, 20 * 180, 0);
				return d;
			}
		}));

		// 53. 百利甜酒
		list.add(new CatalogEntry("baileys", "百利甜酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NONE, 2,
						17.0F, 91.5F, 0xC7A27A, 0xE8C89E, false, 46, 4, 14, 6);
				d.restoreFood = 4;
				d.cureDebuffs = true;
				addTags(d, "★ 名酒传承", "丝绒奶香", "可可甜润");
				addEff(d, Potion.regeneration.id, 20 * 150, 0);
				return d;
			}
		}));

		// 54. 龙舌兰酒
		list.add(new CatalogEntry("tequila", "龙舌兰酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NATURAL, 5,
						40.0F, 91.0F, 0xE3C45B, 0xF2B830, false, 16, 14, 16, 32);
				addTags(d, "★ 名酒传承", "荒漠烈焰", "盐柠绝配");
				addEff(d, Potion.moveSpeed.id, 20 * 150, 1);
				addEff(d, Potion.damageBoost.id, 20 * 180, 0);
				addEff(d, Potion.fireResistance.id, 20 * 180, 0);
				return d;
			}
		}));

		// 55. 黑朗姆酒
		list.add(new CatalogEntry("dark_rum", "黑朗姆酒", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NATURAL, 8,
						43.0F, 92.0F, 0x6E3514, 0xD9963B, false, 34, 6, 12, 28);
				addTags(d, "★ 名酒传承", "加勒比焦糖", "航海烈魂");
				addEff(d, Potion.waterBreathing.id, 20 * 300, 0);
				addEff(d, Potion.damageBoost.id, 20 * 180, 0);
				addEff(d, Potion.moveSpeed.id, 20 * 180, 0);
				return d;
			}
		}));

		// 56. 波本威士忌
		list.add(new CatalogEntry("bourbon", "波本威士忌", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NATURAL, 10,
						45.0F, 93.0F, 0xBA661E, 0xE09C3B, false, 20, 8, 18, 30);
				addTags(d, "★ 名酒传承", "焦炭橡木", "美式醇烈");
				addEff(d, Potion.damageBoost.id, 20 * 150, 1);
				addEff(d, Potion.fireResistance.id, 20 * 180, 0);
				addEff(d, Potion.resistance.id, 20 * 180, 0);
				return d;
			}
		}));

		// 57. 扎啤（雌二醇溶液/红色药丸 + 糖类物质 + 紫色染料 + 低温发酵）
		list.add(new CatalogEntry("zhapi", "扎啤", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_CRYO, 1,
						5.5F, 91.5F, 0x6E2C9E, 0xD4B65E, false, 42, 16, 6, 4);
				d.restoreFood = 5;
				d.antiDizzy = true;
				addTags(d, "★ 名酒传承", "紫韵扎啤", "绵密冰泡");
				addEff(d, Potion.moveSpeed.id, 20 * 180, 0);
				addEff(d, Potion.jump.id, 20 * 180, 0);
				addEff(d, Potion.regeneration.id, 20 * 120, 0);
				Potion estradiol = getHbmPotionSafe("estradiol");
				if(estradiol != null) {
					addEff(d, estradiol.id, 20 * 300, 0);
				}
				return d;
			}
		}));

		// 58. 9号套餐（Big Smoke：热原油 + 熟鸡肉 + 鸡块 + 炸鸡罐头 + 糖）
		list.add(new CatalogEntry("big_smoke", "9号套餐", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NONE, 1,
						9.0F, 94.0F, 0x2C150A, 0x1E8C2E, false, 78, 8, 6, 12);
				d.antiDizzy = true;
				addTags(d, "Big Smoke", "两份九号", "可乐炸鸡");
				addEff(d, Potion.field_76443_y.id, 20 * 1800, 0);
				addEff(d, Potion.moveSlowdown.id, 20 * 60, 0);
				addEff(d, Potion.weakness.id, 20 * 60, 0);
				return d;
			}
		}));

		// 59. 铀子厨特调（洗矿废水/采矿废液 + 铀坯料 + 电离粒子 + 铁剑）
		list.add(new CatalogEntry("yuzusoft", "铀子厨特调", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_CRAFT, BrewData.AGING_NONE, 1,
						18.0F, 92.0F, 0x8CE88C, 0x5AD268, false, 36, 14, 16, 18);
				d.residualRad = 0.721F;
				addTags(d, "柚子厨", "Ciallo～", "0.721 rad");
				addEff(d, Potion.moveSpeed.id, 20 * 180, 1);
				addEff(d, Potion.weakness.id, 20 * 180, 0);
				addEff(d, Potion.digSlowdown.id, 20 * 180, 0);
				return d;
			}
		}));

		// 60. 无水乙醇（仅乙醇基底，可加任意固体物品，不可混入其他流体）
		list.add(new CatalogEntry("anhydrous_ethanol", "无水乙醇", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_DISTILL, BrewData.AGING_NONE, 1,
						99.5F, 88.0F, 0xE6F7FF, 0x62E88A, false, 8, 6, 12, 68);
				d.igniteBurp = true;
				addTags(d, "99.5°纯醇", "高纯脱水");
				addEff(d, Potion.damageBoost.id, 20 * 90, 0);
				return d;
			}
		}));

		// 61. 快速衰变（超重核废混液/衰变μ子气 任一或多种 + Tx-388/镅-241/镭-226/枯竭铅靶丸/快子胶囊 任一或多种）
		list.add(new CatalogEntry("rapid_decay", "快速衰变", false, new DataBuilder() {
			@Override
			public BrewData build() {
				BrewData d = baseBrew(BrewData.ROUTE_NUCLEAR, BrewData.AGING_NONE, 1,
						38.8F, 95.0F, 0x39FF4A, 0x26E645, true, 10, 34, 42, 58);
				d.antiDizzy = true;
				d.residualRad = 200.0F;
				addTags(d, "★ 传说秘酿", "荧光绿衰变", "乌鸦封标");
				addEff(d, Potion.moveSpeed.id, 20 * 60 * 30, 2);
				addEff(d, Potion.digSpeed.id, 20 * 60 * 30, 5);
				return d;
			}
		}));

		entries = Collections.unmodifiableList(list);
		Map<String, CatalogEntry> map = new HashMap<String, CatalogEntry>(64);
		for(int i = 0; i < list.size(); i++) {
			CatalogEntry e = list.get(i);
			map.put(e.autoName, e);
		}
		byName = Collections.unmodifiableMap(map);
	}

	private static BrewData baseBrew(int routeId, int agingMode, int agingYears,
			float abv, float score, int color, int sealColor, boolean cherenkov,
			int sweet, int sour, int bitter, int spicy) {
		BrewData d = new BrewData();
		d.routeId = routeId;
		d.agingMode = agingMode;
		d.agingYears = agingYears;
		d.abv = abv;
		d.score = score;
		d.color = color;
		d.sealColor = sealColor;
		d.cherenkovGlow = cherenkov;
		d.sweet = sweet;
		d.sour = sour;
		d.bitter = bitter;
		d.spicy = spicy;
		return d;
	}

	private static BrewData baseCellarBrew(int agingMode, int cellarDays,
			float abv, float score, int color, int sealColor, boolean cherenkov,
			int secretBit, String tag1, String tag2) {
		BrewData d = baseBrew(BrewData.ROUTE_CRAFT, agingMode, cellarDays,
				abv, score, color, sealColor, cherenkov, 30, 16, 18, 12);
		d.cellarDays = cellarDays;
		d.cellarFlags = BrewData.CELLAR_BIT_MILESTONE_7;
		d.addCellarSecret(secretBit);
		addTags(d, tag1, tag2);
		return d;
	}

	private static void addTags(BrewData d, String... tags) {
		for(int i = 0; i < tags.length; i++) {
			if(tags[i] != null && tags[i].length() > 0) d.flavorTags.add(tags[i]);
		}
	}

	private static void addEff(BrewData d, int potionId, int durTicks, int amp) {
		if(potionId < 0 || potionId >= Potion.potionTypes.length || Potion.potionTypes[potionId] == null) return;
		d.effects.add(new BrewEffect(potionId, durTicks, amp));
	}

	private static void addRadX(BrewData d, int durTicks) {
		try {
			if(HbmPotion.radx != null) {
				addEff(d, HbmPotion.radx.id, durTicks, 0);
			}
		} catch(Throwable ignored) {}
	}

	private static Potion getHbmPotionSafe(String fieldName) {
		try {
			java.lang.reflect.Field f = HbmPotion.class.getField(fieldName);
			Object val = f.get(null);
			return (val instanceof Potion) ? (Potion) val : null;
		} catch(Throwable ignored) {
			return null;
		}
	}

	/** 供创造标签页图标使用的成品金标酒瓶。 */
	public static ItemStack createTabIconBottle() {
		if(cachedTabIcon != null) return cachedTabIcon;
		ensureInit();
		if(ModItems.industrial_bottle == null) return null;
		CatalogEntry first = entries.isEmpty() ? null : entries.get(0);
		cachedTabIcon = first != null
				? first.createStack(ModItems.industrial_bottle)
				: new ItemStack(ModItems.industrial_bottle, 1, ItemIndustrialBottle.META_EMPTY);
		return cachedTabIcon;
	}

	/** 向创造模式「酿造与藏酒」标签页填入全部 35 个酒瓶条目（1 空瓶 + 34 成品藏酒）。 */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static void populateCreativeTab(Item bottleItem, List list) {
		if(bottleItem == null || list == null) return;
		ensureInit();
		list.add(new ItemStack(bottleItem, 1, ItemIndustrialBottle.META_EMPTY));
		for(int i = 0; i < entries.size(); i++) {
			ItemStack st = entries.get(i).createStack(bottleItem);
			if(st != null) list.add(st);
		}
	}

	/** 获取全部 34 款成品藏酒目录定义。 */
	public static List<CatalogEntry> getAllEntries() {
		ensureInit();
		return entries;
	}

	/** 按酒名精确查找目录条目（用于 Tooltip 酿法提示与 NEI R 键反查）。 */
	public static CatalogEntry findByAutoName(String autoName) {
		if(autoName == null || autoName.length() == 0) return null;
		ensureInit();
		return byName.get(autoName);
	}

	/** 判断是否为创造标签页 / NEI 展示用的典藏样酒（正常酿造出的酒不显示酿法提示）。 */
	public static boolean isCatalogSample(BrewData d) {
		if(d == null) return false;
		return "名庄典藏".equals(d.brewerName) || "暗窖典藏".equals(d.brewerName);
	}

	/** 返回该酒瓶对应的简明酿法/窖藏提示语言键，非目录名酒返回 null。 */
	public static String getGuideLangKey(BrewData d) {
		if(d == null || d.autoName == null || d.autoName.length() == 0) return null;
		CatalogEntry e = findByAutoName(d.autoName);
		if(e != null) return e.guideLangKey;
		if("茅台内供特供酒".equals(d.autoName) || "茅台镇散装假酒".equals(d.autoName) || "勾兑酱香酒精水".equals(d.autoName)) {
			return "mnga.brew.guide.maotai_fake";
		}
		return null;
	}
}
