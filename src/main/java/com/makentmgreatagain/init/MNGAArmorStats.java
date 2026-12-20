package com.makentmgreatagain.init;

import com.hbm.handler.HazmatRegistry;
import com.hbm.util.DamageResistanceHandler;
import com.hbm.util.DamageResistanceHandler.ResistanceStats;

import net.minecraft.util.DamageSource;

/**
 * 护甲的「数值型」属性表：单件辐射抗性 + 单件/全套 DT、DR。
 *
 * <p>这些数不能写在 {@code ItemArmorAlloyReborn} 上，统一在这里注册。
 * 辐射抗性也不要再用 {@code ArmorFSB.setRadResist()}：那条走 HazmatRegistry.external，
 * 与本类的直注册写同一批物品，实际生效值取决于 HBM postInit 与本站的先后。
 * 新增一套护甲照抄 {@link #registerCobaltTungsten()}，换物品字段与数值即可。</p>
 *
 * <h3>别把「辐射抗性」和「放射源」搞混（HBM 里是两套系统）</h3>
 * <ul>
 *   <li><b>抗性</b>：{@code HazmatRegistry.registerHazmat(item, res)}（{@code ArmorFSB.setRadResist}
 *       只是它的护甲分部位包装）。{@code res} 是指数不是百分比，
 *       受辐系数 = {@code 10^(-res)}：1 → 减 90%，2 → 减 99%，10 ≈ 全免。
 *       <b>只有四个护甲槽会累加</b>（{@code HazmatRegistry.getResistance(EntityPlayer)}
 *       遍历 {@code armorInventory}），普通物品注册了只影响 tooltip。
 *       tooltip 自动显示「辐射抗性: xxx」。</li>
 *   <li><b>放射源</b>：{@code HazardSystem.register(item, new HazardData().addEntry(RADIATION, level))}。
 *       携带时每 tick 自动辐照，tooltip 自动显示绿字 {@code [放射性]} + 黄字 {@code N RAD/s}
 *       —— 原版铀锭、钋插件就是这条。详见 {@code ItemRadioactiveConverter}。</li>
 * </ul>
 * <p>顺带：HBM 里没有 {@code Item.setResistance(...)}，那个是 {@code Block} 的抗爆值。</p>
 */
public final class MNGAArmorStats {

    private MNGAArmorStats() { }

    /**
     * 高强度碳化钨全套辐射抗性系数，减伤 = 1 - 10^(-res)：1.20 → 93.7%，跨入准动力重甲档。
     */
    public static final double CT_RAD = 1.20D;

    /**
     * 锆钛耐蚀合金全套辐射抗性系数：0.45 → 约 64.5%，介于钛甲(0.045)与黄防化服(0.60)之间。
     */
    public static final double ZIRCALOY_TI_RAD = 0.45D;

    /**
     * 高级合金全套辐射抗性系数：0.06 → 约 12.9%，略高于钢/钛护甲的 0.045 (~10%)，
     * 略低于 HBM 遗留高级合金的 0.07 (~15%)，远低于高强度碳化钨的 0.75 (82.2%)。
     */
    public static final double ALLOY_RAD = 0.06D;

    /**
     * 耐摔合金全套辐射抗性：给到 1e6，换算 mod = 10^(-1e6) 严格为 0，即"一点辐射都不进"。
     * 远超 HBM 最高档 euphemium 的 5D(99.999%)。四件按部位权重拆，合计正好 1e6。
     */
    public static final double HELI_RAD = 1_000_000D;

    /** 由 CommonProxy.postInit 调用，只调用一次。 */
    public static void register() {
        registerAlloyReborn();
        registerZircaloyTi();
        registerCobaltTungsten();
        registerHelicopter();
    }

    /**
     * 高级合金护甲四件：采用与碳化钨同结构的全套多维抗性，但整体强度严格落在钢护甲与钛护甲之间。
     *
     * <p>对照 HBM 基准：钢全套 PHYS 2.0/10%（辐抗 0.045），钛全套 PHYS 3.0/10%（辐抗 0.045）。
     * 本套不叠加单件物理 DT/DR（避免累计反超钛护甲），全套给 PHYS 2.5/10% 以及轻度防爆/隔热/摔落缓冲。</p>
     */
    private static void registerAlloyReborn() {
        HazmatRegistry.registerHazmat(ModItems.alloy_helmet_reborn, ALLOY_RAD * HazmatRegistry.helmet);
        HazmatRegistry.registerHazmat(ModItems.alloy_plate_reborn, ALLOY_RAD * HazmatRegistry.chest);
        HazmatRegistry.registerHazmat(ModItems.alloy_legs_reborn, ALLOY_RAD * HazmatRegistry.legs);
        HazmatRegistry.registerHazmat(ModItems.alloy_boots_reborn, ALLOY_RAD * HazmatRegistry.boots);

        DamageResistanceHandler.registerSet(
                ModItems.alloy_helmet_reborn,
                ModItems.alloy_plate_reborn,
                ModItems.alloy_legs_reborn,
                ModItems.alloy_boots_reborn,
                new ResistanceStats()
                        .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 2.5F, 0.10F)
                        .addCategory(DamageResistanceHandler.CATEGORY_EXPLOSION, 0.5F, 0.05F)
                        .addCategory(DamageResistanceHandler.CATEGORY_FIRE, 0.5F, 0.08F)
                        .addExact(DamageSource.fall.damageType, 1.0F, 0.05F)
                        .setOther(0F, 0.03F));
    }

    /**
     * 锆钛耐蚀合金护甲四件：轻量化防火耐酸中甲（高于高级合金/钛甲，低于高强度碳化钨）。
     * 全套辐射抗性 0.45（约 64.5% 减免），擅长防火耐蚀与中阶防爆。
     */
    private static void registerZircaloyTi() {
        HazmatRegistry.registerHazmat(ModItems.zircaloy_ti_helmet, ZIRCALOY_TI_RAD * HazmatRegistry.helmet);
        HazmatRegistry.registerHazmat(ModItems.zircaloy_ti_plate, ZIRCALOY_TI_RAD * HazmatRegistry.chest);
        HazmatRegistry.registerHazmat(ModItems.zircaloy_ti_legs, ZIRCALOY_TI_RAD * HazmatRegistry.legs);
        HazmatRegistry.registerHazmat(ModItems.zircaloy_ti_boots, ZIRCALOY_TI_RAD * HazmatRegistry.boots);

        DamageResistanceHandler.itemStats.put(ModItems.zircaloy_ti_helmet, new ResistanceStats()
                .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 0.5F, 0.03F)
                .addCategory(DamageResistanceHandler.CATEGORY_FIRE, 0.5F, 0.05F));
        DamageResistanceHandler.itemStats.put(ModItems.zircaloy_ti_plate, new ResistanceStats()
                .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 1.0F, 0.06F)
                .addCategory(DamageResistanceHandler.CATEGORY_FIRE, 1.0F, 0.10F));
        DamageResistanceHandler.itemStats.put(ModItems.zircaloy_ti_legs, new ResistanceStats()
                .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 0.75F, 0.05F)
                .addCategory(DamageResistanceHandler.CATEGORY_FIRE, 0.75F, 0.08F));
        DamageResistanceHandler.itemStats.put(ModItems.zircaloy_ti_boots, new ResistanceStats()
                .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 0.5F, 0.03F)
                .addCategory(DamageResistanceHandler.CATEGORY_FIRE, 0.5F, 0.05F));

        DamageResistanceHandler.registerSet(
                ModItems.zircaloy_ti_helmet,
                ModItems.zircaloy_ti_plate,
                ModItems.zircaloy_ti_legs,
                ModItems.zircaloy_ti_boots,
                new ResistanceStats()
                        .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 2.5F, 0.25F)
                        .addCategory(DamageResistanceHandler.CATEGORY_EXPLOSION, 2.0F, 0.18F)
                        .addCategory(DamageResistanceHandler.CATEGORY_FIRE, 3.0F, 0.40F)
                        .addExact(DamageSource.fall.damageType, 2.0F, 0.12F)
                        .setOther(0.5F, 0.08F));
    }

    /**
     * 耐摔合金全套：只灌辐射全免。
     *
     * <p>不注册任何 DT/DR —— 本套的免伤是在 {@code HelicopterArmorHandler} 里
     * 对 LivingAttackEvent 全源取消实现的，比减伤更彻底；这里若再叠 DamageResistanceHandler
     * 的 other/exact 减伤，会给"摔落照常结算"错误地加上减免，与需求（摔落减免为 0）冲突。</p>
     *
     * <p>辐射走本类直灌 {@code registerHazmat}，与碳化钨同一条路；
     * 别在 ModItems 上用 {@code ArmorFSB.setRadResist}，那条走 external，
     * 会被玩家版 hbmRadResist.json 的 entries.clear() 清掉（见类头注释）。</p>
     */
    private static void registerHelicopter() {

        HazmatRegistry.registerHazmat(ModItems.helicopter_helmet, HELI_RAD * HazmatRegistry.helmet);
        HazmatRegistry.registerHazmat(ModItems.helicopter_plate, HELI_RAD * HazmatRegistry.chest);
        HazmatRegistry.registerHazmat(ModItems.helicopter_legs, HELI_RAD * HazmatRegistry.legs);
        HazmatRegistry.registerHazmat(ModItems.helicopter_boots, HELI_RAD * HazmatRegistry.boots);
    }

    private static void registerCobaltTungsten() {

        // 单件：辐射抗性。按 HBM 部位权重 头.2 / 胸.4 / 腿.3 / 靴.1 拆分，四件齐全合计 = CT_RAD
        HazmatRegistry.registerHazmat(ModItems.cobalt_tungsten_helmet, CT_RAD * HazmatRegistry.helmet);
        HazmatRegistry.registerHazmat(ModItems.cobalt_tungsten_plate, CT_RAD * HazmatRegistry.chest);
        HazmatRegistry.registerHazmat(ModItems.cobalt_tungsten_legs, CT_RAD * HazmatRegistry.legs);
        HazmatRegistry.registerHazmat(ModItems.cobalt_tungsten_boots, CT_RAD * HazmatRegistry.boots);

        // 单件：DT / DR（准动力工程重甲档）
        DamageResistanceHandler.itemStats.put(ModItems.cobalt_tungsten_helmet, new ResistanceStats()
                .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 1.5F, 0.06F));
        DamageResistanceHandler.itemStats.put(ModItems.cobalt_tungsten_plate, new ResistanceStats()
                .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 3.0F, 0.12F));
        DamageResistanceHandler.itemStats.put(ModItems.cobalt_tungsten_legs, new ResistanceStats()
                .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 2.0F, 0.10F));
        DamageResistanceHandler.itemStats.put(ModItems.cobalt_tungsten_boots, new ResistanceStats()
                .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 1.5F, 0.06F));

        // 全套：DT / DR（准动力工程重甲档：强物理 + 强防爆 + 高耐热 + 重甲防摔）
        DamageResistanceHandler.registerSet(
                ModItems.cobalt_tungsten_helmet,
                ModItems.cobalt_tungsten_plate,
                ModItems.cobalt_tungsten_legs,
                ModItems.cobalt_tungsten_boots,
                new ResistanceStats()
                        .addCategory(DamageResistanceHandler.CATEGORY_PHYSICAL, 6.0F, 0.55F)
                        .addCategory(DamageResistanceHandler.CATEGORY_EXPLOSION, 4.0F, 0.35F)
                        .addCategory(DamageResistanceHandler.CATEGORY_FIRE, 3.0F, 0.40F)
                        .addExact(DamageSource.fall.damageType, 5.0F, 0.30F)
                        .setOther(2.0F, 0.15F));
    }
}
