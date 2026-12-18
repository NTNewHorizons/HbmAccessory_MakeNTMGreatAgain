package com.makentmgreatagain.brew;

import java.util.HashMap;
import java.util.Map;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

/**
 * 工业酿造机动态文本双语本地化表：
 * <ul>
 *   <li>将 {@link BrewData#autoName}（含结构化 {@code |} 分词与旧存档中文名）、{@link BrewData#flavorTags}
 *       及内置酿造师名按当前客户端语言实时译为英文（中文环境下原样展示）。</li>
 *   <li>玩家自行在铁砧输入的 {@code customName} 或玩家真实 ID 保持原样不翻译。</li>
 * </ul>
 */
public final class BrewLocalization {

	private static final Map<String, String> ZH_TO_EN = new HashMap<String, String>(600);
	private static int maxKeyLen = 1;

	private BrewLocalization() {}

	private static void reg(String zh, String en) {
		ZH_TO_EN.put(zh, en);
		if(zh.length() > maxKeyLen) maxKeyLen = zh.length();
	}

	static {
		// ---- 默认酒名与复合词缀 ----
		reg("工业酿造液", "Industrial Brew");
		reg("工业自动线", "Auto Line");
		reg("标准工艺", "Standard Process");
		reg("名庄典藏", "Estate Reserve");
		reg("暗窖典藏", "Cellar Reserve");
		reg("自由混酿参考", "Free-Mix Preview");
		reg("伽马速陈参考", "Gamma Aging Preview");
		reg("特色器皿参考", "Vessel Aging Preview");

		reg("半衰期", "Half-Life");
		reg("伽马陈酿", "Gamma-Aged");
		reg("蓝光", "Cherenkov");
		reg("生命之水", "Spirytus");
		reg("烈酒", "Spirits");
		reg("药酒", "Tonic");
		reg("核子特调", "Nuka-Mix");
		reg("精酿", "Craft");
		reg("佳酿", "Vintage");
		reg("变质废液", "Spoiled Slop");
		reg("混合生醪", "Mixed Mash");
		reg("混合原液", "Mixed Fluid");
		reg("生醪", "Mash");
		reg("混合液", "Mix");
		reg("牛奶", "Milk");
		reg("牛奶生醪", "Milk Mash");

		// ---- 复酿 / 暗黑变质名 ----
		reg("奇迹复馏陈酿", "Miracle Redistilled Reserve");
		reg("生化废液混合物", "Bio-Waste Concoction");
		reg("高危发酵残渣", "Hazardous Ferment Residue");
		reg("失控釜底焦浆", "Runaway Still Scorch");
		reg("不明工业废酒", "Unidentified Industrial Slop");
		reg("劣质勾兑原液", "Substandard Blend");
		reg("变质工业杂酒", "Spoiled Industrial Mix");
		reg("混浊酒糟原浆", "Turbid Mash Slurry");
		reg("废料复馏杂液", "Redistilled Waste Liquor");

		// ---- 14 款传奇 / 隐藏秘酿 ----
		reg("切尔诺贝利之泪", "Chernobyl Tears");
		reg("量子香槟", "Quantum Champagne");
		reg("野火生命之水", "Balefire Spirytus");
		reg("曼巴特调 · 24号", "Mamba #24");
		reg("波尔多传世红酒", "Bordeaux Vintage");
		reg("高地单麦威士忌", "Highland Single Malt");
		reg("废土战地圣水", "Wasteland Field Tonic");
		reg("异星暮光甘露", "Xen Nectar Reserve");
		reg("诺文斯克月光私酒", "Norvinsk Moonshine");
		reg("古法百草陶瓮酒", "Stoneware Herbal Wine");
		reg("镉柳净辐青酿", "Cadmium-Willow Tonic");
		reg("翡翠飞叶苦艾酒", "Green Fairy Absinthe");
		reg("废土烟枪重泥煤", "Smoked Peat Whiskey");
		reg("切伦科夫临界鸡尾酒", "Cherenkov Criticality");

		// ---- 18 大国内外知名名酒（含茅台分级与假酒） ----
		reg("飞天茅台", "Flying Fairy Moutai");
		reg("茅台王子酒", "Moutai Prince");
		reg("茅台迎宾酒", "Moutai Yingbin");
		reg("茅台镇老酒", "Maotai Town Old Liquor");
		reg("飞大茅台", "Fake \"Feida\" Moutai");
		reg("茅台内供特供酒", "Fake \"Internal Supply\" Moutai");
		reg("茅台镇散装假酒", "Bootleg Maotai Town Liquor");
		reg("勾兑酱香酒精水", "Blended \"Moutai\" Alcohol");
		reg("五粮液", "Wuliangye");
		reg("汾酒", "Fenjiu");
		reg("绍兴女儿红", "Shaoxing Nü'er Hong");
		reg("桂花陈酒", "Osmanthus Wine");
		reg("草原奶酒", "Steppe Milk Spirit");
		reg("日本清酒", "Japanese Sake");
		reg("梅酒", "Umeshu");
		reg("真露烧酒", "Jinro Soju");
		reg("俄罗斯伏特加", "Russian Vodka");
		reg("干邑白兰地", "Cognac");
		reg("伦敦干金酒", "London Dry Gin");
		reg("野格利口酒", "Jägermeister");
		reg("慕尼黑黑啤", "Munich Dunkel");
		reg("百利甜酒", "Baileys Irish Cream");
		reg("龙舌兰酒", "Tequila");
		reg("黑朗姆酒", "Dark Rum");
		reg("波本威士忌", "Bourbon Whiskey");

		// ---- 创造目录特色工艺酒 & 暗窖自然陈化酒 ----
		reg("木桶精酿果酒", "Oak-Aged Cider");
		reg("铜釜脱硫烈酒", "Copper-Still Spirit");
		reg("石瓮草本药酒", "Stone-Cask Tonic");
		reg("铅盾净酿酒", "Lead-Shielded Brew");
		reg("冰窖冷萃酒", "Cryo-Chilled Brew");
		reg("深水工程酒", "Diver's Cellar Brew");
		reg("压窖保命酒", "Bedrock Reserve");
		reg("稳态隔绝酒", "Stasis Cellar Brew");
		reg("金窖保养酒", "Vault Reserve");
		reg("催产菌酿", "Mycelium Brew");
		reg("核池冷酿", "Cooling-Pool Brew");
		reg("工坊催产酒", "Foundry Brew");
		reg("机房充能酒", "Substation Brew");
		reg("清肺排毒酒", "Hazmat Cellar Brew");
		reg("拆迁工兵酒", "Sapper's Brew");
		reg("高空施工酒", "Sky-Loft Brew");
		reg("防爆工兵酒", "Ordnance Bunker Brew");
		reg("天然起泡酒", "Sparkling Cellar Wine");
		reg("陈年老醋", "Cellar Vinegar");
		reg("三十年镇窖老酒", "30-Year Cellar Reserve");

		// ---- 流体前缀（namePrefix） ----
		reg("清泉", "Spring");
		reg("精馏", "Rectified");
		reg("重水", "Heavy Water");
		reg("沸重水", "Boiling Heavy Water");
		reg("灵韵", "Arcane");
		reg("炭焙", "Dark Roast");
		reg("热焙", "Hot Roast");
		reg("谷醪", "Grain Mash");
		reg("脂香", "Oil-Rich");
		reg("猩红", "Crimson");
		reg("胶质", "Colloid");
		reg("铯蓝奇点", "Schrabidic");
		reg("野火", "Balefire");
		reg("石油", "Crude Oil");
		reg("酸蚀", "Acidic");
		reg("核子", "Nuka");
		reg("单麦", "Single Malt");
		reg("果酿", "Orchard");
		reg("异星", "Xen");
		reg("杂醇", "Fusel");
		reg("冰魄", "Cryo");
		reg("水银", "Mercury");
		reg("熔岩", "Lava");
		reg("末影", "Ender");
		reg("生理盐", "Saline");
		reg("蒸汽", "Steam");
		reg("过热汽", "Superheated Steam");
		reg("超临汽", "Supercritical Steam");
		reg("氢氧", "Peroxide");
		reg("冷媒", "Coolant");
		reg("热冷媒", "Hot Coolant");
		reg("重氢", "Deuterium");
		reg("超重氢", "Tritium");
		reg("氦三", "Helium-3");
		reg("反物质", "Antimatter");
		reg("离子胶", "Ionized Gel");
		reg("等离子", "Plasma");
		reg("生质", "Biomass");
		reg("木馏油", "Creosote");
		reg("陈醋", "Aged Vinegar");
		reg("氟冷", "Fluorocryo");
		reg("超冷氟", "Supercryo");
		reg("焦油烟韵", "Tarred Smoke");
		reg("极寒氟韵", "Cryo-Fluoride");
		reg("重馏油香", "Heavy Distillate");
		reg("特异基底", "Exotic Base");
		reg("秘酿", "Reserve");
		reg("工业假酒", "Bootleg");
		reg("核菌", "Glowing Shroom");
		reg("同位素", "Isotope");
		reg("永冻", "Permafrost");
		reg("异液", "Exotic");

		// ---- 原料词根（namePart） ----
		reg("麦芽", "Malt");
		reg("黑麦", "Rye");
		reg("焦薯", "Potato");
		reg("毒薯", "Blighted Potato");
		reg("蜜糖", "Sugar");
		reg("朗姆", "Rum");
		reg("苹果", "Apple");
		reg("金苹", "Golden Apple");
		reg("翠瓜", "Melon");
		reg("星瓜", "Glistering Melon");
		reg("胡萝", "Carrot");
		reg("明眸", "Golden Carrot");
		reg("南瓜", "Pumpkin");
		reg("可可", "Cocoa");
		reg("曲奇", "Cookie");
		reg("奶昔", "Cream");
		reg("棕菇", "Brown Shroom");
		reg("红菇", "Red Shroom");
		reg("地狱", "Nether");
		reg("药露", "Herbal");
		reg("烈焰", "Blaze");
		reg("幽泪", "Ghast Tear");
		reg("蛛毒", "Spider Eye");
		reg("冰镇", "Iced");
		reg("火药", "Gunpowder");
		reg("红石", "Redstone");
		reg("辉光", "Glowstone");
		reg("橡木", "Oak");
		reg("炭滤", "Charcoal");
		reg("肉酿", "Savory");
		reg("河豚", "Pufferfish");
		reg("腐朽", "Rotten");
		reg("辐射可乐", "Rad-Cola");
		reg("量子", "Quantum");
		reg("星耀", "Sparkle");
		reg("樱桃核子", "Nuka-Cherry");
		reg("抗辐", "RadAway");
		reg("强净辐", "Strong RadAway");
		reg("超净辐", "RadFlush");
		reg("净辐", "Rad-X");
		reg("碘护", "Iodine");
		reg("硅氧净", "SiOx");
		reg("镇静", "Calming");
		reg("安神", "Sedative");
		reg("血清素", "Serotonin");
		reg("医疗包", "Medkit");
		reg("治疗针", "Stimpak");
		reg("超治疗针", "Super Stimpak");
		reg("止痛针", "Painkiller");
		reg("赛柯", "Psycho");
		reg("解毒针", "Antidote");
		reg("全能针", "Awesome");
		reg("虹光针", "Taint");
		reg("吐根剂", "Ipecac");
		reg("浓缩咖啡", "Espresso");
		reg("镭光咖啡", "Radium Coffee");
		reg("黑巧", "Dark Choco");
		reg("可可奶", "Choco-Milk");
		reg("铅苹", "Lead Apple");
		reg("Sa蓝", "Schrabidium");
		reg("粉红奇点", "Euphemium");
		reg("野火煎蛋", "Balefire Egg");
		reg("野火火腿", "Balefire Ham");
		reg("飞叶", "Hemp");
		reg("烟草", "Tobacco");
		reg("毛地黄", "Foxglove");
		reg("颠茄", "Nightshade");
		reg("镉柳", "Mustard Willow");
		reg("百草膏", "Herbal");
		reg("烟叶", "Cured Leaf");
		reg("老烟枪", "Smoker's");
		reg("鲜柠", "Lemon");
		reg("云糖", "Cotton Candy");
		reg("虫肉", "Glyphid");
		reg("费洛蒙", "Pheromone");
		reg("铀光", "Uranium");
		reg("钚焰", "Plutonium");
		reg("钴蓝", "Cobalt");
		reg("硫火", "Sulfur");
		reg("硝霜", "Niter");
		reg("矿冽", "Mineral");
		reg("晶萃", "Crystal");
		reg("牢大", "Mamba");
		reg("曼巴", "Mamba");
		reg("海盐", "Sea Salt");
		reg("白砷", "White Arsenic");
		reg("炼乳", "Condensed Milk");
		reg("方糖", "Sugar Cube");
		reg("阿廖卡", "Alyonka");
		reg("法棍", "Baguette");
		reg("月光私酒", "Moonshine");
		reg("伏特加", "Vodka");
		reg("军壶伏特加", "Dan Jackiel");
		reg("塔科夫伏特加", "Tarkovskaya");
		reg("街区精酿", "Pevko");
		reg("陈酿", "Aged");
		reg("奇酿", "Exotic");
		reg("田园", "Farmhouse");
		reg("花草", "Floral");
		reg("鲜酿", "Fresh");
		reg("碳酸", "Fizzy");
		reg("圣辉", "Radiant");
		reg("翡翠", "Emerald");
		reg("甘润", "Smooth");
		reg("木桶", "Barrel");
		reg("镉霜", "Cadmium");
		reg("战地药香", "Field Tonic");
		reg("窖泥", "Pit Clay");
		reg("陶曲", "Red Qu");
		reg("龙舌兰", "Agave");
		reg("花露", "Blossom");
		reg("赤花", "Poppy");
		reg("桂金", "Osmanthus");
		reg("杜松", "Juniper");
		reg("蕨草", "Wild Fern");

		// ---- 风味标签（flavorTags） ----
		reg("★ 传说秘酿", "Signature Brew");
		reg("★ 名酒传承", "Classic Spirit");
		reg("泥窖曲香", "Clay-Pit Qu");
		reg("红砖曲香", "Brick-Kiln Qu");
		reg("荒漠清辛", "Desert Agave");
		reg("清雅花香", "Floral Note");
		reg("草本辛芳", "Spiced Floral");
		reg("金蕊甜香", "Sweet Osmanthus");
		reg("松柏清辛", "Pine & Juniper");
		reg("林野百草", "Forest Botanicals");
		reg("53度酱香", "53° Sauce-Aroma");
		reg("空杯留香", "Lingering Empty-Cup");
		reg("酱香醇厚", "Rich Sauce-Aroma");
		reg("回味悠长", "Long Finish");
		reg("入门酱香", "Classic Sauce-Aroma");
		reg("绵柔顺口", "Smooth Palate");
		reg("镇产酱香", "Township Baijiu");
		reg("微焦粮香", "Toasted Grain");
		reg("高仿假酒", "Counterfeit");
		reg("酒精勾兑", "Blended Ethanol");
		reg("入口辣喉", "Harsh Throat-Burn");
		reg("浓香典范", "Strong-Aroma");
		reg("五谷谐调", "Five-Grain Harmony");
		reg("清香纯正", "Light-Aroma");
		reg("一清到底", "Crystal Clean");
		reg("坛藏黄酒", "Jar-Aged Huangjiu");
		reg("温润醇厚", "Warm & Mellow");
		reg("金桂幽香", "Osmanthus Aroma");
		reg("清甜绵柔", "Silky Sweet");
		reg("奶香凛冽", "Crisp Milk Spirit");
		reg("草原豪情", "Steppe Boldness");
		reg("淡丽辛口", "Crisp Dry Sake");
		reg("冰泉米酿", "Cold-Brewed");
		reg("青梅酸甜", "Sweet-Tart Plum");
		reg("果韵清雅", "Clean Fruit");
		reg("竹炭净滤", "Bamboo-Charcoal");
		reg("清爽易饮", "Easy Drinking");
		reg("极寒冽净", "Sub-Zero Pure");
		reg("战斗民族", "Winter Proof");
		reg("橡木果香", "Oaked Fruit");
		reg("杜松清香", "Juniper Crisp");
		reg("干冽通透", "Dry & Botanical");
		reg("56味草本", "56 Herbs");
		reg("冰饮绝配", "Best Ice-Cold");
		reg("焦香麦芽", "Roasted Malt");
		reg("绵密黑泡", "Dark Creamy Head");
		reg("丝绒奶香", "Velvet Cream");
		reg("可可甜润", "Sweet Cocoa");
		reg("荒漠烈焰", "Desert Fire");
		reg("盐柠绝配", "Salt & Lime");
		reg("加勒比焦糖", "Caribbean Molasses");
		reg("航海烈魂", "Sailor's Spirit");
		reg("焦炭橡木", "Charred Oak");
		reg("美式醇烈", "Kentucky Bold");
		reg("清冽顺口", "Crisp");
		reg("发酵原浆", "Fermented Mash");
		reg("精馏酒心", "Distilled Heart");
		reg("果香酒心", "Fruit Heart");
		reg("焦糖酒心", "Caramel Heart");
		reg("异星精粹", "Xen Essence");
		reg("精馏曲糟", "Distilled Lees");
		reg("真空凝香", "Vacuum Aroma");
		reg("匠心偶得", "Craftsman's Stroke");
		reg("精馏提纯", "Column Rectified");
		reg("切伦科夫微光", "Cherenkov Glow");
		reg("重水电离", "Ionized");
		reg("翡翠回甘", "Sweet Finish");
		reg("焦香提神", "Dark Roast");
		reg("浓焙醇苦", "Rich Roast");
		reg("浓郁麦醪", "Rich Grain Mash");
		reg("绵滑厚重", "Velvety Body");
		reg("铁锈腥烈", "Iron-Rich Tang");
		reg("黏稠挂杯", "Thick Legs");
		reg("超重核悸动", "Schrabidic Pulse");
		reg("绿焰灼喉", "Balefire Burn");
		reg("工业废液", "Industrial Waste");
		reg("蚀喉强酸", "Throat-Etching Acid");
		reg("强酸蚀喉", "Corrosive Bite");
		reg("强酸蚀骨", "Bone-Dissolving Acid");
		reg("酸蚀刺激", "Caustic Sting");
		reg("毒剂灼肺", "Lung-Searing Toxin");
		reg("剧毒辛烈", "Venomous Bite");
		reg("剧毒呛肺", "Choking Nerve Agent");
		reg("工业毒液", "Industrial Poison");
		reg("工业杂液", "Industrial Sludge");
		reg("重金属毒", "Heavy Metal Toxicity");
		reg("窒息气闷", "Asphyxiating Vapor");
		reg("熔融炽灼", "Molten Scald");
		reg("冰冰冰", "Ice Ice Ice");
		reg("扎啤", "Draft Beer");
		reg("紫韵扎啤", "Violet Draft");
		reg("9号套餐", "Number 9 Meal (Big Smoke)");
		reg("两份九号", "Two Number 9s");
		reg("可乐炸鸡", "Cola & Fried Chicken");
		reg("铀子厨特调", "Yuzusoft Special Brew");
		reg("柚子厨", "Yuzusoft Fan");
		reg("Ciallo～", "Ciallo~");
		reg("0.721 rad", "0.721 rad");
		reg("无水乙醇", "Anhydrous Ethanol");
		reg("99.5°纯醇", "99.5% Pure Alcohol");
		reg("高纯脱水", "Dehydrated");
		reg("快速衰变", "Rapid Decay");
		reg("荧光绿衰变", "Fluorescent Green Decay");
		reg("乌鸦封标", "Raven Seal");
		reg("绵密冰泡", "Frosty Foam");
		reg("柔润微甜", "Silky Sweet");
		reg("紫罗兰香", "Violet Aroma");
		reg("丝柔甜韵", "Velvet Sweet");
		reg("99.1%纯度", "99.1% Pure");
		reg("透心凉", "Brain-Freeze Cold");
		reg("上头极速", "Hyper-Wired");
		reg("经典核子味", "Classic Nuka");
		reg("醇厚麦汁", "Rich Malt Wort");
		reg("田园鲜果", "Orchard Fresh");
		reg("异星晶韵", "Xen Crystal Note");
		reg("刺鼻假酒", "Harsh Bootleg");
		reg("万年冰封", "Permafrost Chill");
		reg("液态重金属", "Liquid Heavy Metal");
		reg("熔岩灼喉", "Molten Burn");
		reg("虚空幽韵", "Void Whisper");
		reg("清盐回春", "Saline Refresh");
		reg("清蒸轻雾", "Steam Mist");
		reg("高压炙雾", "Superheated Vapor");
		reg("超临界沸腾", "Supercritical Boil");
		reg("爆燃气泡", "Explosive Fizz");
		reg("工业冰爽", "Industrial Chill");
		reg("温热循环", "Warm Loop");
		reg("氘气泡", "Deuterium Fizz");
		reg("氚光微泡", "Tritium Sparkle");
		reg("恒星聚变", "Stellar Fusion");
		reg("反物质湮灭", "Antimatter Annihilation");
		reg("电离凝胶", "Ionized Gel");
		reg("星辰电离", "Stellar Ionization");
		reg("粗犷草青", "Raw Grassy");
		reg("焦木烟油", "Creosote Smoke");
		reg("酸爽醒神", "Sharp Vinegar Zing");
		reg("极寒清冽", "Cryo Crisp");
		reg("死神王水", "Aqua Regia");
		reg("锇铱王水", "Osmiridium Acid");
		reg("荧光溶剂", "Fluorescent Solvent");
		reg("辐照溶剂", "Irradiated Solvent");
		reg("重金属冷冽", "Cold Heavy Metal");
		reg("烈性干涩", "Dry & Fiery");
		reg("百倍辛烷", "High-Octane Kick");
		reg("极速爆燃", "Hyper-Combustive");
		reg("生物烈油", "Bio-Fuel Punch");
		reg("矿物醇冽", "Crisp Mineral");
		reg("轻盈气韵", "Airy Aroma");
		reg("高能烈燃", "High-Energy Burn");
		reg("熔融炽烈", "Molten Intensity");
		reg("高压气泡", "Pressurized Fizz");
		reg("甘甜易饮", "Easy Drinking");

		// ---- 工艺 / 温度 / 陈酿 / 复酿 / 随机标签 ----
		reg("风味单一", "Monotone");
		reg("欠熟微生", "Under-Fermented");
		reg("焦糊杂味", "Scorched Off-Notes");
		reg("电离回甘", "Ionized Aftertaste");
		reg("半衰期变异", "Half-Life Mutation");
		reg("玄武地窖", "Obsidian Cellar");
		reg("石桶窖香", "Stone Cask Aroma");
		reg("铜釜脱硫", "Copper-Still Pure");
		reg("铅盾净酿", "Lead-Shielded");
		reg("冰窖冷萃", "Cryo Cold-Brew");
		reg("橡木醇香", "Oak Cask Smooth");
		reg("静置醇熟", "Rested Smooth");
		reg("重度变质", "Severely Spoiled");
		reg("劣质勾兑", "Poorly Blended");
		reg("成分不明", "Unknown Contents");
		reg("饮用自负", "Drink at Own Risk");
		reg("奇迹澄清", "Miracle Clarity");
		reg("釜底回甘", "Still-Bottom Finish");
		reg("胃部警报", "Stomach Alert");
		reg("浑浊沉淀", "Cloudy Sediment");
		reg("意外澄清", "Lucky Clarity");
		reg("五味杂陈", "Clashing Notes");
		reg("风味打架", "Muddled Palate");
		reg("层次驳杂", "Chaotic Layers");
		reg("灵魂调和", "Soulful Harmony");
		reg("发酵失衡", "Off-Balance Ferment");
		reg("微酸走味", "Slightly Soured");
		reg("神来之笔", "Masterstroke");
		reg("烈焰回冲", "Fiery Kickback");
		reg("神秘余韵", "Mystic Aftertaste");
		reg("意外起泡", "Surprise Fizz");
		reg("烈性呛喉", "Throat-Scorching");
		reg("微醺甘醇", "Gentle & Sweet");
		reg("复酿勾兑", "Re-Blended");

		// ---- 原料风味标签 ----
		reg("麦芽芬芳", "Malted Aroma");
		reg("烘烤谷香", "Toasted Grain");
		reg("烘焙麦香", "Baked Wheat");
		reg("厚重挂杯", "Full-Bodied");
		reg("腐败怪味", "Rotten Funk");
		reg("蔗糖醇香", "Cane Sweetness");
		reg("蜜露沁心", "Honeyed");
		reg("清甜果酸", "Crisp Fruit Tart");
		reg("鎏金琼浆", "Gilded Nectar");
		reg("清爽多汁", "Juicy & Fresh");
		reg("宝石果醪", "Glistering Mash");
		reg("明目回甘", "Bright Finish");
		reg("肉桂秋韵", "Autumn Spice");
		reg("丝绒可可", "Velvet Cocoa");
		reg("甜脆饼香", "Biscuit Crisp");
		reg("丝滑奶香", "Silky Cream");
		reg("林间菌韵", "Woodland Earthy");
		reg("醇厚菌香", "Deep Mushroom");
		reg("草药秘辛", "Herbal");
		reg("炽火灼喉", "Fiery");
		reg("神圣传世", "Ghast Tear");
		reg("辛毒刺喉", "Venomous");
		reg("冰爽沁喉", "Chilled");
		reg("冰晶极寒", "Freezing");
		reg("硝烟爆裂", "Smoky");
		reg("电脉冲感", "Redstone Spark");
		reg("高能电离", "Luminous");
		reg("虚空幽香", "Ender");
		reg("橡木桶香", "Oaky");
		reg("木质温润", "Woody");
		reg("木炭柔滤", "Charcoal-Filtered");
		reg("醇厚肉香", "Savory");
		reg("海鲜微麻", "Briny Tingle");
		reg("深海咸香", "Oceanic Umami");
		reg("深海鱼油", "Fish Oil");
		reg("野性腥膻", "Gamey Tang");
		reg("焦糖核子香", "Caramel Nuka");
		reg("樱桃核子香", "Nuka-Cherry");
		reg("量子气泡", "Quantum Fizz");
		reg("星耀气泡", "Starlight Fizz");
		reg("绿光气泡", "Rad-Cola Fizz");
		reg("清辐回春", "Rad-Cleansing");
		reg("强效清辐", "Strong Rad-Cleanse");
		reg("超级净辐", "Ultra Rad-Flush");
		reg("防辐微苦", "Rad-X Bitters");
		reg("碘片护盾", "Iodine Shield");
		reg("解毒澄清", "Detox Clarified");
		reg("安神顺喉", "Soothing Calm");
		reg("麻痹减伤", "Numbing Relief");
		reg("愉悦提神", "Mood Uplift");
		reg("战地急救", "Field Medkit");
		reg("战地回血", "Combat Heal");
		reg("强效疗伤", "Super Heal");
		reg("麻痹苦涩", "Analgesic Bitter");
		reg("狂暴肾上腺", "Adrenaline Rush");
		reg("战地解毒", "Field Antidote");
		reg("全能激发", "All-Round Surge");
		reg("虹光涌动", "Prismatic Surge");
		reg("强力催吐", "Violent Emetic");
		reg("剧毒砒霜", "Lethal Arsenic");
		reg("浓焙提神", "Strong Espresso");
		reg("夜光咖啡因", "Radium Caffeine");
		reg("醇苦巧克力", "Dark Chocolate");
		reg("浓醇牛奶巧", "Rich Milk Choco");
		reg("铅盾果香", "Lead-Shielded");
		reg("超重核辉光", "Schrabidium");
		reg("不可名状甘美", "Euphemium");
		reg("绿焰焦蛋", "Balefire Egg");
		reg("绿焰炙肉", "Balefire Roast");
		reg("飞叶松弛", "Mellow Leaf");
		reg("草本烟熏", "Herbal Smoke");
		reg("强心花露", "Foxglove Heart");
		reg("暗影迷幻", "Nightshade Haze");
		reg("富镉抑辐", "Cadmium Anti-Rad");
		reg("清润草本", "Soothing Herb");
		reg("焦烤烟叶", "Cured Tobacco");
		reg("植物燃香", "Smoky Leaf");
		reg("鲜柠柑香", "Zesty Lemon");
		reg("绵甜云雾", "Fluffy Sweet");
		reg("虫群狂躁", "Glyphid Fury");
		reg("生物费洛蒙", "Bio-Pheromone");
		reg("异化费洛蒙", "Mutant Pheromone");
		reg("荧光铀韵", "Uranium Glow");
		reg("裂变烈息", "Fission Heat");
		reg("钴蓝电离", "Cobalt Ionized");
		reg("荧光菌香", "Glowing Mycelium");
		reg("荧光微麻", "Fluorescent Tingle");
		reg("硫磺焦辛", "Sulfur Tang");
		reg("冰凉硝感", "Niter Chill");
		reg("矿物余韵", "Mineral Finish");
		reg("宝石清韵", "Gemstone Crisp");
		reg("暮光灵韵", "Twilight Resonance");
		reg("不稳态跃迁", "Unstable Warp");
		reg("紫金回响", "Purple & Gold");
		reg("海盐提鲜", "Sea Salt Savory");
		reg("苏维埃奶香", "Sweet Condensed Milk");
		reg("诺文斯克甘甜", "Norvinsk Sweet");
		reg("丝滑可可奶", "Silky Cocoa");
		reg("法式烘焙麦香", "French Baguette");
		reg("六次精馏", "6x Distilled");
		reg("藏身处私酿", "Hideout Reserve");
		reg("火焰之水", "Fire Water");
		reg("战壕烈酒", "Trench Spirits");
		reg("白桦炭滤", "Birch-Filtered");
		reg("桦炭威士忌", "Birch Whiskey");
		reg("绵密麦泡", "Creamy Head");
		reg("醒酒护肝", "Sober Guard");
		reg("丝滑甘润", "Silky Smooth");
		reg("劲爽气泡", "Crisp Fizz");
		reg("清冽甘露", "Clear Nectar");
		reg("草木幽香", "Botanical");
		reg("清甜食韵", "Sweet Bite");
		reg("饱满佳肴", "Hearty Meal");
		reg("佳肴原液", "Savory Broth");
		reg("微辐辛香", "Mild Rad Spice");
		reg("放射同位素", "Radioisotope");
		reg("药剂融合", "Alchemical Blend");
		reg("神秘奇味", "Mysterious Note");
		reg("工业辛香", "Industrial Spice");
		reg("异质微苦", "Exotic Bitter");
		reg("温热流心", "Warm Center");
		reg("中子慢化", "Neutron-Moderated");
		reg("镉韵清冷", "Cool Cadmium");
		reg("富镉柳叶", "Cadmium Willow");
		reg("异化狂潮", "Mutant Surge");
		reg("狂躁X", "Frenzy-X");
		reg("稳态X", "Stable-X");
		reg("Sa圣果", "Schrabidium Fruit");
		reg("超重圣果", "Superheavy Fruit");
		reg("粉红圣果", "Pink Singularity");
		reg("翠焰灼心", "Emerald Flame");

		// ---- 协同 & 传奇专属标签 ----
		reg("丝绒奶巧", "Milk Chocolate");
		reg("冰火交融", "Fire & Ice");
		reg("海盐果韵", "Salted Fruit");
		reg("爱尔兰咖香", "Irish Coffee");
		reg("重泥煤烟熏", "Heavy Peat");
		reg("草本飞云", "Mellow Herb");
		reg("镉铅净滤", "Cd-Pb Filtered");
		reg("冰柠冷萃", "Iced Lemon");
		reg("古法草药瓮", "Stoneware Herb");
		reg("冰蓝绝唱", "Cherenkov Blue");
		reg("电离悲歌", "Ionized");
		reg("量子微醺", "Quantum Fizz");
		reg("绿焰生命水", "Balefire Spirit");
		reg("96度烈魂", "192-Proof");
		reg("紫金荣光", "Purple & Gold");
		reg("曼巴精神", "No. 24");
		reg("红宝石挂杯", "Ruby Body");
		reg("庄园橡木", "Estate Oak");
		reg("泥煤烟熏", "Peat Smoke");
		reg("单桶麦芽", "Single Cask");
		reg("战地灵药", "Field Tonic");
		reg("异界极光", "Xen Glow");
		reg("星尘回甘", "Crisp Finish");
		reg("石瓮百草", "Stone-Cask Herb");
		reg("强心回春", "Restorative");
		reg("富镉柳韵", "Cadmium Willow");
		reg("铅盾清辐", "Lead-Filtered");
		reg("绿精灵", "Green Fairy");
		reg("飘逸隐踪", "Light-Footed");
		reg("焦烟核菌", "Smoked Shroom");
		reg("老兵烈魂", "Old Reserve");
		reg("临界蓝闪", "Blue Flash");
		reg("狂暴超频", "Overclocked");
		reg("百草凝露", "Herbal");
		reg("超低温冷萃", "Cryo-Chilled");
		reg("毒雾辛烈", "Toxic Bite");
		reg("晶萃清韵", "Crystal Clear");
		reg("冷冽回甘", "Crisp & Cold");
		reg("凛冽净爽", "Clean Finish");
		reg("发酵翻车", "Ruined Batch");
		reg("工业垃圾", "Industrial Slop");
		reg("无心插柳", "Lucky Batch");
		reg("意外珍酿", "Happy Accident");
		reg("醉翁之意", "Sobering");
		reg("不在酒中", "Clear-Headed");
		reg("清露", "Dew");
		reg("工业废渣液", "Industrial Waste Slop");
		reg("污染发酵废液", "Contaminated Mash");
		reg("焦釜工业垃圾", "Scorched Vat Slop");
		reg("发酵事故废液", "Ruined Ferment");
		reg("醒神清露", "Sobering Dew");
		reg("烈酿", "Reserve");
		reg("原浆", "Cask Strength");
		reg("药酿", "Elixir");
		reg("核调", "Nuka-Mix");
		reg("伽马", "Gamma");
		reg("铁酿", "Iron-Scrap");
		reg("淬铁腥味", "Quenched-Iron Tang");
		reg("冷钢涩韵", "Cold-Steel Astringency");
		reg("兵刃铁锈", "Rusty Blade");
		reg("机油铁锈", "Machine-Oil Rust");
		reg("焊锡焦味", "Burnt Solder");
		reg("工业异物", "Industrial Scrap");
		reg("怪异杂料", "Odd Scrap");
		reg("重金属涩", "Metallic");
		reg("古怪残渣", "Strange Residue");
		reg("异物挂喉", "Gritty");
		reg("达洛夫", "Dyatlov");
		reg("燃料棒", "Fuel Rod");
		reg("3.6伦琴", "3.6 Roentgen");
		reg("堆芯正空泡", "Positive Void Coeff");
		reg("临界裂变", "Critical Fission");
		reg("乏料强辐", "Spent-Fuel Rad");
		reg("堆芯炽热", "Core Superheat");
		reg("高浓裂变", "Enriched Fission");
		reg("核芯裂变", "Nuclear Fission");
		reg("堆芯燃料", "Reactor Fuel");
		reg("带电麻舌", "Live-Wire Zing");
		reg("漏液酸苦", "Dead-Cell Acid");
		reg("纸墨附魔", "Runic Ink");
		reg("焦油烈气", "Tar-Smoke Bite");
		reg("煤焦呛口", "Coal-Char Throat");
		reg("金箔挂杯", "Gold-Leaf Sheen");
		reg("铅质沉底", "Leaded Finish");
		reg("铜釜清冽", "Copper-Still Crisp");
		reg("冰渣冻牙", "Ice-Chip Chill");
		reg("余烬焦香", "Ember Scorch");
		reg("电弧酥麻", "Arc Tingle");
		reg("虚空发飘", "Void Lightness");
		reg("酸腐刺鼻", "Sour Rot");
		reg("铁腥浓稠", "Iron-Thick");
		reg("地窖老熟", "Cellar-Aged");
		reg("火药试度", "Gunpowder Proof");
		reg("试度烈酒", "Gunpowder Proof");
		reg("电解酒", "Live-Wire");
		reg("电解", "Live-Wire");
		reg("废电", "Dead-Cell");
		reg("附魔", "Runic");
		reg("焦炭", "Coke");
		reg("金箔", "Gold-Leaf");
		reg("铅沉", "Leaded");
		reg("铜韵", "Copper");
		reg("硬钢", "Steel");
		reg("熔金", "Alloy");
		reg("霜酿", "Frost");
		reg("焰酿", "Ember");
		reg("电酿", "Arc");
		reg("星酿", "Void");
		reg("酸毒", "Acid");
		reg("猩酿", "Crimson");
		// ---- 暗窖自然陈化 & 隐藏地窖词条 ----
		reg("天然起泡", "Sparkling");
		reg("陈年老醋", "Aged Vinegar");
		reg("老醋引香", "Vinegar Base");
		reg("串味污染", "Tainted");
		reg("半衰期窖变", "Irradiated");
		reg("核变废浆", "Rad Slop");
		reg("深水工程", "Underwater Work");
		reg("压窖保命", "Last Stand");
		reg("稳态隔绝", "Decay Stasis");
		reg("金窖保养", "Gear Upkeep");
		reg("催产菌酿", "Spore Growth");
		reg("核池冷酿", "Rad Scrubbing");
		reg("工坊催产", "Workshop Haste");
		reg("机房充能", "HE Recharge");
		reg("清肺排毒", "Lung Flush");
		reg("拆迁工兵", "Heavy Mining");
		reg("高空施工", "Skywork");
		reg("防爆工兵", "Blast Ward");
	}

	/** 返回当前是否处于中文语言环境（服务端安全，无需引用客户端类）。 */
	public static boolean isChinese() {
		return "zh".equals(StatCollector.translateToLocal("mnga.brew.lang_mode"));
	}

	/** 翻译风味词条（中文环境原样返回，其他语言查英译表）。 */
	public static String localizeTag(String raw) {
		if(raw == null || raw.length() == 0) return "";
		if(isChinese()) return raw;
		String hit = ZH_TO_EN.get(raw);
		return hit != null ? hit : raw;
	}

	/** 翻译内置酿造师名（玩家真实 ID 保持原样）。 */
	public static String localizeBrewer(String raw) {
		if(raw == null || raw.length() == 0 || "工业自动线".equals(raw)) {
			return StatCollector.translateToLocal("mnga.brew.brewer.auto");
		}
		if(isChinese()) return raw;
		String hit = ZH_TO_EN.get(raw);
		return hit != null ? hit : raw;
	}

	/**
	 * 将文本中由服务端写入的 {@code hbmfluid.xxx} 流体翻译键实时替换为当前客户端语言名称，
	 * 同时兜底清洗早期专服误写入的 {@code I18N CALL SERVERSIDE} 占位符。
	 */
	public static String resolveFluidTokens(String text) {
		if(text == null || text.length() == 0) return text;
		if(text.contains("I18N CALL SERVERSIDE")) {
			return isChinese() ? "工业原液" : "Industrial Fluid";
		}
		if(text.startsWith("「@auto:") && text.endsWith("」") && text.length() > 8) {
			if(!FMLCommonHandler.instance().getEffectiveSide().isClient()) {
				return text;
			}
			String inner = text.substring(7, text.length() - 1);
			return "「" + localizeAutoName(inner) + "」";
		}
		String out = text;
		if(out.indexOf("hbmfluid.") >= 0) {
			out = resolveRawFluidKeys(out);
		}
		if(out.indexOf("[[b") >= 0 && FMLCommonHandler.instance().getEffectiveSide().isClient()) {
			out = resolveItemTokensClient(out);
		}
		return out;
	}

	private static String resolveRawFluidKeys(String text) {
		int idx = text.indexOf("hbmfluid.");
		if(idx < 0) return text;

		StringBuilder sb = new StringBuilder(text.length());
		int pos = 0;
		int len = text.length();
		while(idx >= 0) {
			sb.append(text, pos, idx);
			int end = idx + 9; // "hbmfluid.".length()
			while(end < len) {
				char c = text.charAt(end);
				if((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
						|| (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.') {
					end++;
				} else {
					break;
				}
			}
			String key = text.substring(idx, end);
			String tr = StatCollector.translateToLocal(key);
			if(tr == null || tr.length() == 0 || tr.equals(key)) {
				if(FMLCommonHandler.instance().getEffectiveSide().isClient()) {
					try {
						String alt = com.hbm.util.i18n.I18nUtil.resolveKey(key);
						if(alt != null && alt.length() > 0 && !alt.equals(key)
								&& !alt.contains("I18N CALL SERVERSIDE")) {
							tr = alt;
						}
					} catch(Throwable ignored) {}
				}
			}
			if(tr == null || tr.length() == 0 || tr.equals(key)) {
				tr = key.substring(9);
			}
			sb.append(tr);
			pos = end;
			idx = text.indexOf("hbmfluid.", pos);
		}
		sb.append(text, pos, len);
		return sb.toString();
	}

	/**
	 * 将文本中服务端写入的固体物品标记实时按当前客户端语言展开：
	 * <ul>
	 *   <li>{@code [[bi:modid:name@meta]]}：物品完整本地化名称；</li>
	 *   <li>{@code [[bs:modid:name@meta~fallback]]}：智能短名；</li>
	 *   <li>{@code [[bf:modid:name@meta~fallback]]}：燃料棒同位素短名。</li>
	 * </ul>
	 */
	private static String resolveItemTokensClient(String text) {
		int idx = text.indexOf("[[b");
		if(idx < 0) return text;
		StringBuilder sb = new StringBuilder(text.length());
		int pos = 0;
		int len = text.length();
		while(idx >= 0) {
			int end = text.indexOf("]]", idx + 3);
			if(end < 0) break;
			if(idx + 5 <= end && text.charAt(idx + 4) == ':'
					&& (text.charAt(idx + 3) == 'i' || text.charAt(idx + 3) == 's' || text.charAt(idx + 3) == 'f')) {
				sb.append(text, pos, idx);
				char kind = text.charAt(idx + 3);
				String body = text.substring(idx + 5, end);
				sb.append(decodeSingleItemToken(kind, body));
				pos = end + 2;
				idx = text.indexOf("[[b", pos);
			} else {
				sb.append(text, pos, idx + 3);
				pos = idx + 3;
				idx = text.indexOf("[[b", pos);
			}
		}
		sb.append(text, pos, len);
		return sb.toString();
	}

	private static String decodeSingleItemToken(char kind, String body) {
		String idAndMeta = body;
		String fallback = "";
		int tilde = body.indexOf('~');
		if(tilde >= 0) {
			idAndMeta = body.substring(0, tilde);
			fallback = body.substring(tilde + 1);
		}
		int at = idAndMeta.lastIndexOf('@');
		String modAndName = (at > 0) ? idAndMeta.substring(0, at) : idAndMeta;
		int meta = 0;
		if(at > 0 && at + 1 < idAndMeta.length()) {
			try {
				meta = Integer.parseInt(idAndMeta.substring(at + 1));
			} catch(Throwable ignored) {}
		}
		int colon = modAndName.indexOf(':');
		if(colon <= 0 || colon + 1 >= modAndName.length()) {
			return fallback.length() > 0 ? fallback : idAndMeta;
		}
		String modId = modAndName.substring(0, colon);
		String itemName = modAndName.substring(colon + 1);
		Item item = null;
		try {
			item = GameRegistry.findItem(modId, itemName);
			if(item == null) {
				Block b = GameRegistry.findBlock(modId, itemName);
				if(b != null) item = Item.getItemFromBlock(b);
			}
		} catch(Throwable ignored) {}
		if(item == null) {
			return fallback.length() > 0 ? fallback : itemName;
		}
		String disp = null;
		try {
			disp = new ItemStack(item, 1, meta).getDisplayName();
		} catch(Throwable ignored) {}
		if(disp == null || disp.length() == 0) {
			return fallback.length() > 0 ? fallback : itemName;
		}
		disp = disp.replaceAll("§.", "").trim();
		if(kind == 's') {
			return BrewRegistry.smartShortName(disp, fallback.length() > 0 ? fallback : disp);
		}
		if(kind == 'f') {
			return BrewRegistry.extractFuelRodShortNameFromText(disp, fallback.length() > 0 ? fallback : disp);
		}
		return disp;
	}

	/**
	 * 翻译自动生成的酒名（支持新格式 {@code |part1|part2|...} 与旧存档连续中文名）。
	 * 玩家在铁砧输入的 {@code customName} 不经此方法。
	 */
	public static String localizeAutoName(String raw) {
		if(raw == null || raw.trim().length() == 0) {
			return StatCollector.translateToLocal("mnga.brew.default_name");
		}
		String s = resolveFluidTokens(raw.trim());
		boolean zh = isChinese();

		// 1. 结构化自动酒名：|前缀|词根1|词根2|后缀（支持 |·| 中点分隔）
		if(s.charAt(0) == '|') {
			String[] parts = s.split("\\|");
			StringBuilder sb = new StringBuilder();
			String lastToken = null;
			for(int i = 0; i < parts.length; i++) {
				String p = parts[i];
				if(p == null || p.length() == 0) continue;
				if("·".equals(p)) {
					if(sb.length() > 0) sb.append(" · ");
					lastToken = "·";
					continue;
				}
				String tok = zh ? p : translatePart(p);
				if(tok.length() == 0) continue;
				if(!zh && tok.equalsIgnoreCase(lastToken)) continue;
				if(!zh && sb.length() > 0 && !"·".equals(lastToken)) sb.append(' ');
				sb.append(tok);
				lastToken = tok;
			}
			return sb.length() > 0 ? sb.toString() : StatCollector.translateToLocal("mnga.brew.default_name");
		}

		// 2. 中文环境直接展示原文
		if(zh) return s;

		// 3. 精确匹配（14 款传奇酒、暗黑/变质酒名等）
		String exact = ZH_TO_EN.get(s);
		if(exact != null) return exact;

		// 4. 兼容旧存档连续中文酒名（如 "单麦烈酒"、"蓝光苹果佳酿"）：最长前缀贪心分词翻译
		StringBuilder sb = new StringBuilder();
		String lastToken = null;
		int idx = 0;
		int n = s.length();
		while(idx < n) {
			String matched = null;
			int matchLen = 0;
			int maxTry = Math.min(maxKeyLen, n - idx);
			for(int len = maxTry; len >= 1; len--) {
				String sub = s.substring(idx, idx + len);
				String tr = ZH_TO_EN.get(sub);
				if(tr != null) {
					matched = tr;
					matchLen = len;
					break;
				}
			}
			if(matched != null) {
				if(!matched.equalsIgnoreCase(lastToken)) {
					if(sb.length() > 0) sb.append(' ');
					sb.append(matched);
					lastToken = matched;
				}
				idx += matchLen;
			} else {
				// 非中文字符片段原样保留
				int start = idx;
				idx++;
				while(idx < n && !isCjk(s.charAt(idx))) idx++;
				String lit = s.substring(start, idx).trim();
				if(lit.length() > 0) {
					if(sb.length() > 0) sb.append(' ');
					sb.append(lit);
					lastToken = lit;
				}
			}
		}
		return sb.length() > 0 ? sb.toString() : s;
	}

	private static String translatePart(String p) {
		String hit = ZH_TO_EN.get(p);
		return hit != null ? hit : p;
	}

	private static boolean isCjk(char c) {
		return c >= '\u4e00' && c <= '\u9fff';
	}
}
