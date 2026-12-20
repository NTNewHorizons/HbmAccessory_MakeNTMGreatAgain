package com.makentmgreatagain.init;

import com.makentmgreatagain.MakeNTMGreatAgain;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.stats.Achievement;
import net.minecraft.world.World;
import net.minecraftforge.common.AchievementPage;

/**
 * 成就表，走 Minecraft 原生成就系统，在成就界面里单独占一页 {@link #PAGE_NAME}（{@code MNGA}）。
 *
 * <p>加一条成就：字段区加 {@code public static Achievement mnga_xxx;} →
 * {@link #init()} 里 {@code mnga_xxx = ach("mnga_xxx", 列, 行, itemStack(...), 前置);} →
 * 加进 {@link AchievementPage} 构造参数 → 中英 lang 各补两行 →
 * 触发点调 {@link #unlock(EntityPlayer, Achievement)}。</p>
 *
 * <p>四个静默失败的坑：忘了 {@code registerStat()}（永远触发不了，无报错）、
 * 没被页面收录（掉进原版 Minecraft 页）、在客户端触发（无效）、
 * 给多来源产物挂硬前置（1.7.10 前置是硬门槛，走另一条线的玩家永远点不亮）。</p>
 *
 * <p>坐标一格 24px，列右行下，可写负数。参照 HBM 原版 2~3 格舒展步长按象限分区：
 * 中轴向右为白钨湿法主线与海水冶金区，左上为巨型工业与材料/环境泵区，正下为欧罗巴失联区，左下为核与光及彩蛋区。</p>
 */
public final class ModAchievements {

    /* ---------------------------- 成就字段（触发点引用字段，打错字编译期就报错） ---------------------------- */

    // ---- 白钨矿湿法主线 ----
    public static Achievement scheelite_mined;    // 芜！
    public static Achievement scheelite_acid;     // 这是什么能喝吗？
    public static Achievement tungsten_carbide;   // 高强度碳化钨

    // ---- 白钨矿支线 ----
    public static Achievement nothing_smelt;      // 滚木？
    public static Achievement scheelite_300;      // 这就是全部了
    public static Achievement waste_acid;         // 我应该把世界泡在酸里。

    // ---- 浸出渣处理链 ----
    public static Achievement beryllium_conc;     // 尘封的故事
    public static Achievement arsenic_cake;       // 别舔
    public static Achievement arsenic_nugget;     // 拿命换的

    // ---- 海水与冶金 ----
    public static Achievement seawater;           // 抽上来的不是水
    public static Achievement chlorine;           // 两种都要命的
    public static Achievement lithium;            // 从这锂开始
    public static Achievement zinc;               // 我的“心”都碎了！

    // ---- 彩蛋 ----
    public static Achievement hover;              // 我飞了
    public static Achievement escape_abyss;       // 逃离深渊
    public static Achievement fork_shock;         // 酥酥麻麻（电叉电到自己）

    // ---- 机制彩蛋 ----
    public static Achievement pump_overworked;    // 吃力不讨好
    public static Achievement sea_dredge;         // 海底捞
    public static Achievement big_is_good;        // 大就是好
    public static Achievement good_is_big;        // 好就是大（火电站）
    public static Achievement absolute_zero;      // 绝对零度
    public static Achievement helicopter;         // MAN！
    public static Achievement pump_strike;        // 她罢工了（隐藏：未解锁时标题与描述都是 ???）
    public static Achievement helicopter_elements; // HeLiCoPtEr
    public static Achievement ruin_estate;        // 遗迹房地产

    // ---- 欧罗巴失联 ----
    public static Achievement acid_rain_harvest;  // 老天爷赏酸吃
    public static Achievement acid_sea_dredge;    // 这也是海底捞吗？
    public static Achievement gull_fries;         // 去码头整点薯条

    // ---- 核与光 ----
    public static Achievement zero_roentgen;      // 0伦琴
    public static Achievement fluorescent;        // 日光灯
    public static Achievement glutton;            // 小馋猫
    public static Achievement greenhouse;         // 温室
    public static Achievement high_yield;         // 亩产一千八

    // ---- 工业事故、生活与脑洞彩蛋 ----
    public static Achievement safety_manual;      // 安全规范？擦屁股去了（隐藏）
    public static Achievement too_heavy;          // 太重了，真的太重了
    public static Achievement electric_law;       // 以身试“法”
    public static Achievement blind_taster;       // 盲品大师（隐藏）
    public static Achievement cellar_hunter;      // 把酒藏到世界尽头
    public static Achievement blue_ice;           // 这不是白粉，这是蓝冰
    public static Achievement michelin_minus3;    // 米其林负三星
    public static Achievement jinkela_giant;      // 肥料掺了金坷垃
    public static Achievement farm_bomber;        // 农田轰炸机
    public static Achievement physics_gone;       // 物理学不存在了
    public static Achievement capitalist_tears;   // 资本家看了都流泪（隐藏）
    public static Achievement real_mamba;         // 真正的曼巴（隐藏）

    // ---- 产线线性流程：深海结核 / 生物炼油 / 铅锌 ISP 与无氰浸金 ----
    public static Achievement anode_mud;             // 这泥巴比金子贵
    public static Achievement crude_platinum;        // 请君入王水
    public static Achievement erbium_powder;         // 为了最后那两个字母
    public static Achievement wood_pulp;             // 树：你礼貌吗？
    public static Achievement bio_crude;             // 树汁，但黑色
    public static Achievement raw_synth_oil;         // 变形记
    public static Achievement bio_oil_final;         // 门外有鹰在敲门
    public static Achievement leadzinc_sinter;       // 罗马人的最爱
    public static Achievement blue_powder;           // 不是那个蓝粉
    public static Achievement refractory_gold_smelt; // 图片仅供参考
    public static Achievement gold_thiosulfate;      // 苦杏仁味？
    public static Achievement gold_cementation;      // 不在场证明

    /** 页面名：成就界面顶上那个可切换的标签就显示这几个字。 */
    public static final String PAGE_NAME = "MNGA";

    /** 「这就是全部了」的累计挖矿门槛 */
    public static final int SCHEELITE_TARGET = 300;

    /**
     * 「吃力不讨好」的高度门槛：环境泵偏离工作高度带多少档。
     *
     * <p>每 5 格一档，10 档 = 离开区间 50 格，此时产出 -50%、输入 +50%、耗电 ×(1+2.5)×(1+0.5)=5.25。
     * 主世界的高度带是 45~75，所以要把泵架到 y≥125 才够（高空没有介质，落在兜底的抽水档）。</p>
     */
    public static final int PUMP_PENALTY_STEPS = 10;

    /**
     * 「她罢工了」的高度门槛：产出归零的那一档。
     *
     * <p>每档产出 −5%，20 档正好归零（见 {@code EnvironmentPumpMedia.penaltyOutputFactor}），
     * 此时机器直接停机。20 档 = 偏离高度带 100 格：主世界要架到 y≥175，
     * 下界 y≥160，末地 y≥180。</p>
     */
    public static final int PUMP_STRIKE_STEPS = 20;

    /** 「小馋猫」要吃遍的核心种数：{@code ModNukeCores.bindMeals()} 里正好 10 种可食用 */
    public static final int GLUTTON_TARGET = 10;

    /** 「亩产一千八」的累计小麦收获门槛 */
    public static final int WHEAT_TARGET = 1800;

    /** 「农田轰炸机」单颗化肥炸弹累计爆收掉落物门槛 */
    public static final int FARM_BOMBER_TARGET = 100;

    /** 「把酒藏到世界尽头」累计饮用的不同隐藏地窖特质数门槛 */
    public static final int CELLAR_SECRET_TARGET = 4;

    /** 玩家持久 NBT 里记录白钨矿累计挖掘数的键（见 {@link #addScheeliteMined}） */
    private static final String NBT_SCHEELITE_MINED = "mngaScheeliteMined";

    /** 玩家持久 NBT 里记录累计收获小麦数的键 */
    private static final String NBT_WHEAT_HARVESTED = "mngaWheatHarvested";

    /** 玩家持久 NBT 里记录吃过哪些核心的键（见 {@link #onCoreEaten}） */
    private static final String NBT_EATEN_CORES = "mngaEatenCores";

    /** 玩家持久 NBT 里记录喝过的隐藏地窖特质位掩码 */
    private static final String NBT_CELLAR_SECRETS = "mngaDrunkCellarMask";

    /** 玩家持久 NBT 里记录喝下「曼巴特调 · 24号」后的有效截止世界时间 */
    private static final String NBT_MAMBA_UNTIL = "mngaMambaDrinkUntil";

    private static boolean initialized = false;

    /**
     * 建表 + 注册页面。
     *
     * <p>必须在物品和方块注册<b>之后</b>调用（图标要 new ItemStack），
     * 也就是本模组 preInit 的末尾；同时必须早于任何玩家进入世界。</p>
     */
    public static void init() {

        if (initialized) return;
        initialized = true;

        // ==========================================================================
        // 1. 中轴向右：白钨矿湿法主线与浸出渣链（3 格水平 / 2 格垂直步长，对标 HBM 原版）
        // ==========================================================================
        scheelite_mined = ach("mnga_scheelite_mined", 0, 0, blockStack(ModBlocks.ore_scheelite), null);
        nothing_smelt = ach("mnga_nothing_smelt", 0, -2,
                itemStack(com.hbm.items.ModItems.nothing), scheelite_mined);
        scheelite_300 = ach("mnga_scheelite_300", 0, 2, blockStack(ModBlocks.ore_scheelite), scheelite_mined);
        scheelite_acid = ach("mnga_scheelite_acid", 3, 0, itemStack(ModItems.tungstic_acid), scheelite_mined);
        waste_acid = ach("mnga_waste_acid", 3, 2,
                fluidStack(ModFluids.WASTE_ACID.id), scheelite_acid);
        beryllium_conc = ach("mnga_beryllium_conc", 3, -2,
                itemStack(ModItems.beryllium_concentrate), scheelite_acid);
        // 独立树根：钨粉还有原版钨矿、钨晶碎裂等来源，挂硬前置会锁死别的路线。
        tungsten_carbide = ach("mnga_tungsten_carbide", 6, 0,
                itemStack(com.hbm.items.ModItems.ingot_tungsten_carbide), null).setSpecial();
        // 独立树根：白砷另有 ISP 脱砷浸出、含砷金矿渣焙烧两个来源。
        arsenic_cake = ach("mnga_arsenic_cake", 6, -2,
                itemStack(ModItems.arsenic_trioxide), null);
        // 砷粒唯一的来源是 ⑪ 砷化氢热分解，输入就有白砷，这条硬前置是真的必然。
        arsenic_nugget = ach("mnga_arsenic_nugget", 9, -2,
                itemStack(com.hbm.items.ModItems.nugget_arsenic), arsenic_cake);

        // ==========================================================================
        // 2. 右下：海水、冶金与深海采集区（菱形舒展排布，与主线留白）
        // ==========================================================================
        seawater = ach("mnga_seawater", 6, 3, blockStack(ModBlocks.environment_pump), null);
        chlorine = ach("mnga_chlorine", 8, 2, fluidStack(com.hbm.inventory.fluid.Fluids.CHLORINE.getID()), null);
        lithium = ach("mnga_lithium", 8, 4, itemStack(com.hbm.items.ModItems.powder_lithium), null);
        zinc = ach("mnga_zinc", 10, 3, itemStack(ModItems.powder_zinc_isp), null);
        sea_dredge = ach("mnga_sea_dredge", 6, 5, blockStack(ModBlocks.deep_sea_nodule), null);

        // ==========================================================================
        // 3. 左上与左中：巨型工业、奇特材料与环境泵整活区（按成对主题分组）
        // ==========================================================================
        // 巨型机器双子星：「大就是好」×「好就是大」
        big_is_good = ach("mnga_big_is_good", -4, -3,
                blockStack(ModBlocks.machine_large_catalytic_chemical_factory), null);
        good_is_big = ach("mnga_good_is_big", -4, -1,
                blockStack(ModBlocks.large_thermal_power_station), null);

        // 奇特材料：液氦 & 耐摔合金双连
        absolute_zero = ach("mnga_absolute_zero", -7, -3, itemStack(ModItems.ingot_helium), null);
        helicopter = ach("mnga_helicopter", -7, -1, itemStack(ModItems.ingot_helicopter), null);
        helicopter_elements = ach("mnga_helicopter_elements", -9, -1,
                itemStack(ModItems.ingot_helicopter), null).setSpecial();

        // 环境泵折磨双连：「吃力不讨好」×「她罢工了」（隐藏）
        pump_overworked = ach("mnga_pump_overworked", -4, 1, blockStack(ModBlocks.environment_pump), null);
        pump_strike = new HiddenAchievement("mnga_pump_strike", -4, 3,
                blockStack(ModBlocks.environment_pump), null)
                .initIndependentStat().setSpecial().registerStat();

        // ==========================================================================
        // 4. 正下方：欧罗巴失联专区（2 格步长横排，右侧与「海底捞」遥相呼应）
        // ==========================================================================
        acid_rain_harvest = ach("mnga_acid_rain_harvest", 0, 5,
                blockStack(ModBlocks.acid_rain_collector), null);
        acid_sea_dredge = ach("mnga_acid_sea_dredge", 2, 5,
                itemStack(ModItems.electric_fork), null);
        gull_fries = ach("mnga_gull_fries", 4, 5,
                itemStack(ModItems.gull_whistle), null);

        // ==========================================================================
        // 5. 左下方：核与光（y=5）及探索彩蛋（y=7）（统一 2 格步长，借鉴 HBM 底部进度条）
        // ==========================================================================
        zero_roentgen = ach("mnga_zero_roentgen", -8, 5,
                itemStack(ModNukeCores.get("u235")), null).setSpecial();
        fluorescent = ach("mnga_fluorescent", -6, 5,
                new ItemStack(net.minecraft.init.Blocks.double_plant, 1, 0), null);
        greenhouse = ach("mnga_greenhouse", -4, 5,
                itemStack(ModItems.crystal_xen), null);
        glutton = ach("mnga_glutton", -2, 5,
                itemStack(ModNukeCores.get("pu239")), null).setSpecial();

        hover = ach("mnga_hover", -8, 7, itemStack(ModItems.hover_jetpack), null);
        fork_shock = ach("mnga_fork_shock", -6, 7, itemStack(ModItems.electric_fork), null);
        escape_abyss = ach("mnga_escape_abyss", -4, 7, itemStack(ModItems.cigarette_drx), null).setSpecial();
        ruin_estate = ach("mnga_ruin_estate", -2, 7,
                itemStack(net.minecraft.init.Items.bed), null).setSpecial();
        high_yield = ach("mnga_high_yield", -6, 9,
                new ItemStack(Items.wheat), null).setSpecial();

        // ==========================================================================
        // 6. 工业事故、奇观、酿酒、欧罗巴料理与农业革命扩展区（统一 2 格舒展步长，零坐标重叠）
        // ==========================================================================
        // 奇特合金与环境泵/流体机制延伸（紧挨左上与左中已有集群）
        physics_gone = ach("mnga_physics_gone", -2, -3,
                blockStack(ModBlocks.machine_fluid_cooler), null);
        real_mamba = new HiddenAchievement("mnga_real_mamba", -9, -3,
                itemStack(ModItems.ingot_helicopter), null)
                .initIndependentStat().setSpecial().registerStat();
        capitalist_tears = new HiddenAchievement("mnga_capitalist_tears", -2, 3,
                blockStack(ModBlocks.machine_drain), null)
                .initIndependentStat().setSpecial().registerStat();

        // 正上方工业事故与硬核化学带（y = -5）
        safety_manual = new HiddenAchievement("mnga_safety_manual", -4, -5,
                blockStack(ModBlocks.machine_nuclear_explosion_generator), null)
                .initIndependentStat().setSpecial().registerStat();
        electric_law = ach("mnga_electric_law", -2, -5,
                blockStack(ModBlocks.electric_fence), null);
        too_heavy = ach("mnga_too_heavy", 0, -5,
                blockStack(ModBlocks.block_threx), null);
        blue_ice = ach("mnga_blue_ice", 2, -5,
                itemStack(ModItems.meth_pill), null);

        // 右上方酿酒彩蛋双子星（y = -5）
        blind_taster = new HiddenAchievement("mnga_blind_taster", 5, -5,
                itemStack(ModItems.industrial_bottle), null)
                .initIndependentStat().registerStat();
        cellar_hunter = ach("mnga_cellar_hunter", 7, -5,
                blockStack(ModBlocks.brew_vat_wood), null).setSpecial();

        // 正下方欧罗巴料理（欧罗巴专区第二行）
        michelin_minus3 = ach("mnga_michelin_minus3", 0, 7,
                itemStack(ModItems.seared_abyssal_eel), null);

        // 左下方金坷垃农业三连（围绕 high_yield (-6, 9) 左右展开）
        jinkela_giant = ach("mnga_jinkela_giant", -8, 9,
                itemStack(ModItems.jinkela), null);
        farm_bomber = ach("mnga_farm_bomber", -4, 9,
                itemStack(ModItems.fertilizer_bomb), null);

        // ==========================================================================
        // 7. 产线线性流程区：深海结核冶金 / 生物炼油 / 铅锌 ISP & 无氰浸金
        // ==========================================================================
        // 7a. 深海结核冶金线（紧接现有 sea_dredge (6, 5) 向右展开）
        anode_mud = ach("mnga_anode_mud", 9, 5,
                itemStack(ModItems.anode_mud), sea_dredge);
        crude_platinum = ach("mnga_crude_platinum", 12, 4,
                fluidStack(ModFluids.CRUDE_PLATINUM.id), anode_mud);
        erbium_powder = ach("mnga_erbium_powder", 12, 6,
                itemStack(ModItems.powder_erbium), sea_dredge).setSpecial();

        // 7b. 生物炼油线（正下方 y = 8 横排；生物原油可走木油直制故不强绑木浆前置，后续三段严格单向连线）
        wood_pulp = ach("mnga_wood_pulp", 2, 8,
                fluidStack(ModFluids.OAK_PULP.id), null);
        bio_crude = ach("mnga_bio_crude", 5, 8,
                fluidStack(ModFluids.BIO_CRUDE.id), null);
        raw_synth_oil = ach("mnga_raw_synth_oil", 8, 8,
                fluidStack(ModFluids.RAW_SYNTH_OIL.id), bio_crude);
        bio_oil_final = ach("mnga_bio_oil_final", 11, 8,
                fluidStack(com.hbm.inventory.fluid.Fluids.OIL.getID()), raw_synth_oil).setSpecial();

        // 7c. 铅锌 ISP 线（右中 x = 12，紧邻现有 zinc (10, 3)）
        leadzinc_sinter = ach("mnga_leadzinc_sinter", 12, 0,
                itemStack(ModItems.leadzinc_sinter), null);
        blue_powder = ach("mnga_blue_powder", 12, 2,
                itemStack(ModItems.bp_blue_powder), leadzinc_sinter);

        // 7d. 无氰浸金线（最右 x = 15，与铅锌 ISP 线并排）
        refractory_gold_smelt = ach("mnga_refractory_gold_smelt", 15, -2,
                blockStack(ModBlocks.ore_refractory_gold), null);
        gold_thiosulfate = ach("mnga_gold_thiosulfate", 15, 0,
                fluidStack(ModFluids.GOLD_THIOSULFATE.id), null);
        gold_cementation = ach("mnga_gold_cementation", 15, 2,
                itemStack(com.hbm.items.ModItems.nugget_bismuth), gold_thiosulfate).setSpecial();

        // ── 页面：漏掉的成就会掉进默认的 "Minecraft" 页，新增时务必加到这里 ──
        AchievementPage.registerAchievementPage(new AchievementPage(PAGE_NAME,
                scheelite_mined, scheelite_acid, tungsten_carbide, nothing_smelt, scheelite_300,
                waste_acid, beryllium_conc, arsenic_cake, arsenic_nugget,
                seawater, chlorine, lithium, zinc, sea_dredge,
                big_is_good, good_is_big, absolute_zero, helicopter, helicopter_elements,
                pump_overworked, pump_strike,
                acid_rain_harvest, acid_sea_dredge, gull_fries,
                zero_roentgen, fluorescent, greenhouse, glutton,
                hover, fork_shock, escape_abyss, ruin_estate, high_yield,
                safety_manual, too_heavy, electric_law, blind_taster, cellar_hunter,
                blue_ice, michelin_minus3, jinkela_giant, farm_bomber,
                physics_gone, capitalist_tears, real_mamba,
                anode_mud, crude_platinum, erbium_powder,
                wood_pulp, bio_crude, raw_synth_oil, bio_oil_final,
                leadzinc_sinter, blue_powder,
                refractory_gold_smelt, gold_thiosulfate, gold_cementation));

        MakeNTMGreatAgain.LOG.info("[MNGA] 已注册成就页 " + PAGE_NAME + "，共 57 条");
    }

    /**
     * 解锁一条成就（服务端调用）。
     *
     * <p>只触发目标这一条，不补祖先链。曾经会沿 {@code parentAchievement} 倒序补全整条链，
     * 结果是跳步拿到砷粒就把前面五条一起点亮，等于白送整条科技线。</p>
     */
    public static void unlock(EntityPlayer player, Achievement achievement) {

        if(player == null || achievement == null) return;
        if(player.worldObj == null || player.worldObj.isRemote) return;
        if(!(player instanceof EntityPlayerMP)) return;

        // 只触发这一条。已解锁的重复触发无副作用：存档里的值一直是 1，不会重复弹提示。
        player.triggerAchievement(achievement);
    }

    /**
     * 给机器附近的玩家解锁。
     *
     * <p>机器产出没有玩家上下文（方块实体不知道自己是谁的），只能按「谁站在旁边」算。
     * 已解锁的重复触发由原生成就系统吃掉，不需要额外判重。</p>
     */
    public static void unlockNearby(net.minecraft.world.World world, double x, double y, double z,
                                    double range, Achievement achievement) {

        if(world == null || world.isRemote || achievement == null) return;

        double rangeSq = range * range;

        for(Object entry : world.playerEntities) {

            EntityPlayer player = (EntityPlayer) entry;

            if(player != null && player.getDistanceSq(x, y, z) <= rangeSq) {
                unlock(player, achievement);
            }
        }
    }

    /**
     * 白钨矿累计挖掘数 +1，返回累加后的值。
     * 存在 {@code PlayerPersisted} 子标签里，死亡、换维度都不会丢。
     */
    public static int addScheeliteMined(EntityPlayer player) {

        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        int count = persisted.getInteger(NBT_SCHEELITE_MINED) + 1;
        persisted.setInteger(NBT_SCHEELITE_MINED, count);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        return count;
    }

    /** 只读查询：当前玩家挖了多少块白钨矿 */
    public static int getScheeliteMined(EntityPlayer player) {
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG)
                .getInteger(NBT_SCHEELITE_MINED);
    }

    /**
     * 记录累计收获的小麦数量（玩家手动、炸弹爆收与附近种植站收获共用）。
     * 达到 {@link #WHEAT_TARGET} 时解锁「亩产一千八」。
     */
    public static int addWheatHarvested(EntityPlayer player, int count) {
        if(player == null || count <= 0) return 0;

        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        int total = persisted.getInteger(NBT_WHEAT_HARVESTED) + count;
        persisted.setInteger(NBT_WHEAT_HARVESTED, total);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);

        if(total >= WHEAT_TARGET) unlock(player, high_yield);
        return total;
    }

    /** 把一次小麦收获计入附近玩家（种植站收获时使用）。 */
    public static void addWheatHarvestedNearby(World world, double x, double y, double z, double range, int count) {
        if(world == null || world.isRemote || count <= 0) return;

        double rangeSq = range * range;
        for(Object obj : world.playerEntities) {
            if(!(obj instanceof EntityPlayer)) continue;
            EntityPlayer player = (EntityPlayer) obj;
            if(player.getDistanceSq(x, y, z) <= rangeSq) {
                addWheatHarvested(player, count);
            }
        }
    }

    /**
     * 记录"吃掉了一个可食用核心"，吃满 {@link #GLUTTON_TARGET} 种就解锁「小馋猫」。
     *
     * <p>调用点在 {@code ItemEdibleCore#onFoodEaten} 的「啃不动」分支之后，
     * 所以曼巴那类不可食用、也没有配方的核心不会混进计数。</p>
     *
     * <p>{@code mngaEatenCores} 是一个以核心 id 为键的布尔表，外加一个 {@code kinds} 计数；
     * 同一种吃第二遍直接返回，不会重复累加。存在 PlayerPersisted 里，死亡、换维度都不丢。</p>
     */
    public static void onCoreEaten(EntityPlayer player, String coreId) {

        if(player == null || coreId == null || coreId.isEmpty()) return;

        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagCompound eaten = persisted.getCompoundTag(NBT_EATEN_CORES);

        if(eaten.getBoolean(coreId)) return;

        eaten.setBoolean(coreId, true);
        int kinds = eaten.getInteger("kinds") + 1;
        eaten.setInteger("kinds", kinds);

        persisted.setTag(NBT_EATEN_CORES, eaten);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);

        if(kinds >= GLUTTON_TARGET) unlock(player, glutton);
    }

    /** 只读查询：当前玩家已经吃过几种可食用核心 */
    public static int getEatenCoreKinds(EntityPlayer player) {
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG)
                .getCompoundTag(NBT_EATEN_CORES).getInteger("kinds");
    }

    /**
     * 记录玩家喝过的隐藏地窖特质位掩码（持久保存，死亡换维不丢）。
     * 累计喝过 ≥ 4 种不同隐藏地窖特质且包含基岩压窖或末地暗窖之一（或任意集齐 ≥ 5 种）即解锁「把酒藏到世界尽头」。
     */
    public static void recordCellarSecretsDrunk(EntityPlayer player, int secretMask) {
        if(player == null || secretMask == 0) return;

        int validBits = secretMask & ((1 << com.makentmgreatagain.brew.BrewData.SECRET_COUNT) - 1);
        if(validBits == 0) return;

        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        int merged = persisted.getInteger(NBT_CELLAR_SECRETS) | validBits;
        persisted.setInteger(NBT_CELLAR_SECRETS, merged);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);

        int count = Integer.bitCount(merged);
        int bedrockOrEnd = (1 << com.makentmgreatagain.brew.BrewData.SECRET_BIT_BEDROCK)
                | (1 << com.makentmgreatagain.brew.BrewData.SECRET_BIT_END_VOID);
        if((count >= CELLAR_SECRET_TARGET && (merged & bedrockOrEnd) != 0) || count >= CELLAR_SECRET_TARGET + 1) {
            unlock(player, cellar_hunter);
        }
    }

    /** 记录玩家喝下「曼巴特调 · 24号」的有效窗口截止时间（世界 tick）。 */
    public static void markMambaDrink(EntityPlayer player, long durationTicks) {
        if(player == null || player.worldObj == null || player.worldObj.isRemote || durationTicks <= 0L) return;
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        long until = player.worldObj.getTotalWorldTime() + durationTicks;
        if(until > persisted.getLong(NBT_MAMBA_UNTIL)) {
            persisted.setLong(NBT_MAMBA_UNTIL, until);
            player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        }
    }

    /** 当前玩家是否仍处于「曼巴特调 · 24号」有效期内。 */
    public static boolean isMambaDrinkActive(EntityPlayer player) {
        if(player == null || player.worldObj == null) return false;
        long until = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getLong(NBT_MAMBA_UNTIL);
        return until > 0L && player.worldObj.getTotalWorldTime() <= until;
    }

    /* ---------------------------- 构造小工具 ---------------------------- */

    /** 建一条成就并注册；parent 为 null 时按根成就处理。 */
    private static Achievement ach(String name, int col, int row, ItemStack icon, Achievement parent) {

        Achievement achievement = new Achievement("achievement." + name, name, col, row, icon, parent);

        if(parent == null) achievement.initIndependentStat();

        return achievement.registerStat();
    }

    private static ItemStack itemStack(Item item) {
        if(item == null) {
            MakeNTMGreatAgain.LOG.warn("[MNGA] 成就图标引用的物品是 null，先用纸代替");
            return new ItemStack(Items.paper);
        }
        return new ItemStack(item);
    }

    private static ItemStack blockStack(net.minecraft.block.Block block) {
        if(block == null) {
            MakeNTMGreatAgain.LOG.warn("[MNGA] 成就图标引用的方块是 null，先用纸代替");
            return new ItemStack(Items.paper);
        }
        return new ItemStack(block);
    }

    /** 流体罐图标：HBM 的 fluid_tank_full 用 meta 存流体 id */
    private static ItemStack fluidStack(int fluidId) {
        if(com.hbm.items.ModItems.fluid_tank_full == null) {
            MakeNTMGreatAgain.LOG.warn("[MNGA] fluid_tank_full 不存在，流体成就先用纸代替");
            return new ItemStack(Items.paper);
        }
        return new ItemStack(com.hbm.items.ModItems.fluid_tank_full, 1, fluidId);
    }

    private ModAchievements() { }
}
