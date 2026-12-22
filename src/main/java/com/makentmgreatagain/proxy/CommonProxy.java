package com.makentmgreatagain.proxy;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.compat.NTMCompat;
import com.makentmgreatagain.hook.CigaretteKillHandler;
import com.makentmgreatagain.hook.ShredderBladeHandler;
import com.makentmgreatagain.init.ModRecipes;
import com.makentmgreatagain.recipes.AnvilAssemblyTemplates;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

/**
 * 服务端代理（CommonProxy）。
 *
 * Forge 把「客户端和服务端都要跑」的逻辑放在这里；客户端独有的逻辑
 * （贴图、渲染器、音效）放在 ClientProxy 里覆盖对应方法。
 * 专用服务端启动时只加载这个类，所以这里不能出现客户端专属代码，否则开服会崩。
 *
 * 四个生命周期方法的执行顺序固定：preInit - init - postInit - serverStarting。
 */
public class CommonProxy {

    /** 最早执行：读配置、创建物品和方块、注册到 GameRegistry。 */
    public void preInit(FMLPreInitializationEvent event) {
        MakeNTMGreatAgain.LOG.info("MakeNTMGreatAgain preInit, version " + MakeNTMGreatAgain.VERSION);
        registerEntities();
    }

    /**
     * 实体注册。
     *
     * <p>目前只有一个：耐摔合金系列的掉落物 {@code EntityItemHelicopter}
     * （自旋 + 120 转/分后升空，行为见 {@code entity/EntityItemHelicopter}）。
     * 物品侧通过 {@code Item.createEntity} 换成本实体，所以必须先在这里注册，
     * 否则客户端收到 spawn 包时找不到对应的类，物品会直接不显示。</p>
     *
     * <p>{@code updateFrequency} 给 2 而不是默认的 3：下落段最快 1.5 格/tick，
     * 同步间隔再大就能看出位置一跳一跳。</p>
     */
    private static void registerEntities() {
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.entity.EntityItemHelicopter.class,
                "mnga_helicopter_item", 0, MakeNTMGreatAgain.instance, 64, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.entity.EntityThrownBottle.class,
                "mnga_thrown_bottle", 1, MakeNTMGreatAgain.instance, 64, 5, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.EntityAcidHoverboat.class,
                "mnga_acid_hoverboat", 2, MakeNTMGreatAgain.instance, 80, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityFluorofin.class,
                "mnga_fluorofin", 3, MakeNTMGreatAgain.instance, 64, 3, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntitySulfurRay.class,
                "mnga_sulfur_ray", 4, MakeNTMGreatAgain.instance, 80, 3, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityNitrosylEel.class,
                "mnga_nitrosyl_eel", 5, MakeNTMGreatAgain.instance, 80, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityVentChimera.class,
                "mnga_vent_chimera", 6, MakeNTMGreatAgain.instance, 80, 3, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityAcidPetrel.class,
                "mnga_acid_petrel", 7, MakeNTMGreatAgain.instance, 80, 1, false);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityCorroShrike.class,
                "mnga_corro_shrike", 8, MakeNTMGreatAgain.instance, 160, 1, false);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntitySeabedCentipede.class,
                "mnga_seabed_centipede", 9, MakeNTMGreatAgain.instance, 96, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityBoneSpider.class,
                "mnga_bone_spider", 10, MakeNTMGreatAgain.instance, 96, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityFluoriteGolem.class,
                "mnga_fluorite_golem", 11, MakeNTMGreatAgain.instance, 96, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityEuropaSpike.class,
                "mnga_europa_spike", 12, MakeNTMGreatAgain.instance, 80, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntitySilicaWheel.class,
                "mnga_silica_wheel", 13, MakeNTMGreatAgain.instance, 112, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityAcidPitcher.class,
                "mnga_acid_pitcher", 14, MakeNTMGreatAgain.instance, 80, 3, false);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.herosword.EntityItemHeroSword.class,
                "mnga_hero_sword_item", 15, MakeNTMGreatAgain.instance, 64, 5, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.herosword.EntityHeroSlashWave.class,
                "mnga_hero_slash_wave", 16, MakeNTMGreatAgain.instance, 96, 20, false);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.herosword.EntityHeroHomingOrb.class,
                "mnga_hero_homing_orb", 17, MakeNTMGreatAgain.instance, 96, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.herosword.EntityHeroIaiBeam.class,
                "mnga_hero_iai_beam", 18, MakeNTMGreatAgain.instance, 128, 20, false);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.herosword.EntityHeroPhantomSword.class,
                "mnga_hero_phantom_sword", 19, MakeNTMGreatAgain.instance, 96, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.europa.entity.EntityCentipedeAcidSpit.class,
                "mnga_centipede_acid_spit", 20, MakeNTMGreatAgain.instance, 80, 2, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.entity.EntityFertilizerBomb.class,
                "mnga_fertilizer_bomb", 21, MakeNTMGreatAgain.instance, 64, 5, true);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.entity.EntityFertilizerMist.class,
                "mnga_fertilizer_mist", 22, MakeNTMGreatAgain.instance, 64, 10, false);
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                com.makentmgreatagain.entity.EntityFlammableSnowball.class,
                "mnga_flammable_snowball", 23, MakeNTMGreatAgain.instance, 64, 10, true);
    }

    /** 主初始化：注册本模组自己的合成配方（原版工作台配方，不依赖 HBM）。 */
    public void init(FMLInitializationEvent event) {
        // 航天版 HBM 自带一份锌粉（powder_zinc）。附属所有吃锌的配方按矿辞 dustZinc 匹配，
        // 这里把它也并进 dustZinc，两种锌粉通用（已登记则什么都不做）。
        // 放在 init 而不是 preInit：此时所有模组的 preInit 矿物词典登记都已完成，不会重复登记。
        com.makentmgreatagain.init.HBMCompat.ensureZincDust();
        ModRecipes.init();
        com.makentmgreatagain.herosword.HeroSwordRecipes.registerStaticRecipes();
        com.makentmgreatagain.herosword.HeroSwordWorldEvents heroSwordEvents =
                new com.makentmgreatagain.herosword.HeroSwordWorldEvents();
        MinecraftForge.EVENT_BUS.register(heroSwordEvents);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(heroSwordEvents);
        com.makentmgreatagain.forgesword.ForgeSwordRecipes.registerStaticRecipes();
        com.makentmgreatagain.forgesword.ForgeSwordEventHandler forgeSwordHandler =
                new com.makentmgreatagain.forgesword.ForgeSwordEventHandler();
        MinecraftForge.EVENT_BUS.register(forgeSwordHandler);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(forgeSwordHandler);
        cpw.mods.fml.common.registry.GameRegistry.addRecipe(new com.makentmgreatagain.brew.RecipeBlindBottle());
        net.minecraftforge.oredict.RecipeSorter.register(
                "makentmgreatagain:blind_bottle",
                com.makentmgreatagain.brew.RecipeBlindBottle.class,
                net.minecraftforge.oredict.RecipeSorter.Category.SHAPELESS,
                "after:minecraft:shapeless");
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.tileentity.DeliveryRelayNetwork.ChunkListener());
        // 挖掘红石矿概率伴生朱砂（基础 20%，时运每级 +5%，上限 35%）
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.hook.RedstoneCinnabarDropHandler());
        // DRX 香烟特效后的延迟击杀（ServerTickEvent 走 FML 总线）
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new CigaretteKillHandler());
        // 高级合金刀片磨满自动变损坏刀片（ServerTickEvent 走 FML 总线）
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new ShredderBladeHandler());
        // 白砷粉尘暴露计时与药水结算（PlayerTickEvent 走 FML 总线）
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(com.makentmgreatagain.hazard.HazardTypeArsenic.INSTANCE);
        // Hover jetpack: drive flight logic when worn standalone in the chest slot
        // PlayerTickEvent 是 FML 事件总线，注册到 Forge 总线会永远收不到（导致单穿不工作）
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new com.makentmgreatagain.hook.HoverJetpackStandaloneHandler());

        // 悬浮背包模式切换包：1.7.10 的包处理跑在 netty 线程，NBT 写入经此泵搬回服务端主线程
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new com.makentmgreatagain.packet.HoverJetpackModePacket.ServerTaskPump());
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new com.makentmgreatagain.packet.ExtractorSwitchPacket.ServerTaskPump());
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new com.makentmgreatagain.packet.NukeRunPacket.ServerTaskPump());

        // 全套移动速度（加速/减速）：必须走 PlayerTick，才能做到脱甲/死亡后自动摘掉修饰符
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new com.makentmgreatagain.hook.ArmorSpeedHandler());
        // 欧罗巴失联原生海洋鱼类生态生成器（仅欧罗巴维度生效）
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new com.makentmgreatagain.europa.entity.EuropaFishSpawner());

        // 耐摔合金全套：免伤（摔落除外）、摔死 manout 音效、空手攻击震撼走 Forge 总线；
        // 防火是 PlayerTickEvent，属 FML 总线 —— 同一个实例要挂两处，缺一条对应规则就永远收不到
        com.makentmgreatagain.hook.HelicopterArmorHandler heliArmorHandler = new com.makentmgreatagain.hook.HelicopterArmorHandler();
        MinecraftForge.EVENT_BUS.register(heliArmorHandler);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(heliArmorHandler);

        // 酿酒微醺度与痛觉麻木缓伤池：LivingHurt/饮奶醒酒走 Forge 总线，PlayerTick 代谢走 FML 总线
        com.makentmgreatagain.brew.BrewDrunkHandler drunkHandler = new com.makentmgreatagain.brew.BrewDrunkHandler();
        MinecraftForge.EVENT_BUS.register(drunkHandler);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(drunkHandler);

        // 「欧罗巴失联」第 1 期事件（铁桶舀酸腐核海水销毁惩罚、世界出生点与临时落脚台）
        com.makentmgreatagain.europa.EuropaLostMode.registerEvents();

        // 发射器支持直接掷出成品酒瓶
        if(com.makentmgreatagain.init.ModItems.industrial_bottle != null) {
            net.minecraft.block.BlockDispenser.dispenseBehaviorRegistry.putObject(
                    com.makentmgreatagain.init.ModItems.industrial_bottle,
                    new net.minecraft.dispenser.BehaviorDefaultDispenseItem() {
                        @Override
                        protected net.minecraft.item.ItemStack dispenseStack(
                                net.minecraft.dispenser.IBlockSource source, net.minecraft.item.ItemStack stack) {
                            if(!com.makentmgreatagain.items.ItemIndustrialBottle.isFilled(stack)) {
                                return super.dispenseStack(source, stack);
                            }
                            net.minecraft.world.World w = source.getWorld();
                            net.minecraft.dispenser.IPosition pos = net.minecraft.block.BlockDispenser.func_149939_a(source);
                            net.minecraft.util.EnumFacing face = net.minecraft.block.BlockDispenser.func_149937_b(source.getBlockMetadata());
                            com.makentmgreatagain.entity.EntityThrownBottle bottle =
                                    new com.makentmgreatagain.entity.EntityThrownBottle(w, pos.getX(), pos.getY(), pos.getZ(), stack);
                            bottle.setThrowableHeading(face.getFrontOffsetX(), face.getFrontOffsetY() + 0.12F, face.getFrontOffsetZ(), 1.05F, 5.0F);
                            w.spawnEntityInWorld(bottle);
                            stack.splitStack(1);
                            return stack;
                        }
                    });
        }

        // 耐摔合金的字节码守卫（拦直接改血量 / onDeath / setDead）到这里才启用：
        // 护甲材质与处理器都已就绪，早于此时 setHealth 就可能被调用，会撞上类加载时序
        com.makentmgreatagain.hook.HelicopterGuardHook.armed = true;

        registerAchievements();
    }

    /**
     * 成就触发器的双总线注册。
     *
     * 同一个实例要挂两处：PlayerInteractEvent / BlockEvent 在 Forge 总线，
     * PlayerTickEvent 在 FML 总线。只注册其一会有触发点永远收不到。
     */
    private static void registerAchievements() {
        com.makentmgreatagain.achievement.AchHandler handler = new com.makentmgreatagain.achievement.AchHandler();
        MinecraftForge.EVENT_BUS.register(handler);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(handler);
    }

    /**
     * 最后初始化：其他模组此时已全部加载完毕。
     * 「接入 HBM 机器配方」必须放在这里，放早了会拿到 HBM 还没注册好的 null 对象。
     */
    public boolean isLocalPlayerChargingBottle(net.minecraft.item.ItemStack stack) {
        return false;
    }

    /** 按当前运行端语言本地化键名（客户端随玩家语言切换，专用服回退服务端翻译）。 */
    public String localize(String key) {
        return net.minecraft.util.StatCollector.translateToLocal(key);
    }

    public void postInit(FMLPostInitializationEvent event) {
        // ===== Threx 的辐射隔绝：切到 PRISM 3D 系统 =====
        // 默认的 ChunkRadiationHandlerSimple 按区块存一个标量，没有方向也没有空间结构，
        // 物理上不存在「挡住辐射」这回事，只能靠方块去扣减区块的值（吸收）。
        // PRISM 把世界切成 16^3 子区块，按方块的爆炸抗性给三个轴各算一组阻力，扩散时
        // 按 e^(-阻力/10000) 衰减 —— 这是 HBM 里唯一能让「围起来就隔住」成立的系统。
        //
        // 必须放 postInit：HBM 的 RadiationConfig.loadFromConfig 已在 config 阶段跑过，
        // 在这里覆盖才不会被它改回 Simple；而且此时世界还没加载，换掉不丢运行中的数据。
        // 副作用：PRISM 没有实现 handleWorldDestruction，切过去后「辐射让草变废土、
        // 树叶枯萎」那套世界侵蚀会停；旧存档里 Simple 的辐射值也不会被读取。
        if(!(com.hbm.handler.radiation.ChunkRadiationManager.proxy
                instanceof com.hbm.handler.radiation.ChunkRadiationHandlerPRISM)) {
            com.hbm.handler.radiation.ChunkRadiationManager.proxy =
                    new com.hbm.handler.radiation.ChunkRadiationHandlerPRISM();
            MakeNTMGreatAgain.LOG.info("[Threx] 已切换到 PRISM 3D 辐射系统：方块按爆炸抗性提供辐射阻力");
        }

        // PRISM 把每格阻力截断在 100，黑曜石/加固 CMB/Threx 会算成同一个数。
        // 这里把 Threx 的实例交给 ASM 补丁（core/PrismThrexResistanceTransformer），
        // 让它单独拿到更高的阻力值，其余方块保持 HBM 原样。
        com.makentmgreatagain.hook.ThrexRadResistance.threxBlock =
                com.makentmgreatagain.init.ModBlocks.block_threx;
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldBrickBlock =
                com.makentmgreatagain.init.ModBlocks.threx_shield_brick;
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldGlassBlock =
                com.makentmgreatagain.init.ModBlocks.threx_shield_glass;
        com.makentmgreatagain.hook.ThrexRadResistance.erbiumGlassBlock =
                com.makentmgreatagain.init.ModBlocks.glass_erbium;
        com.makentmgreatagain.hook.ThrexRadResistance.erbiumGlassPaneBlock =
                com.makentmgreatagain.init.ModBlocks.glass_erbium_pane;
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldVariantBlocks.clear();
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldVariantBlocks.add(com.makentmgreatagain.init.ModBlocks.threx_slab);
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldVariantBlocks.add(com.makentmgreatagain.init.ModBlocks.threx_double_slab);
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldVariantBlocks.add(com.makentmgreatagain.init.ModBlocks.threx_stairs);
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldVariantBlocks.add(com.makentmgreatagain.init.ModBlocks.threx_tile);
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldVariantBlocks.add(com.makentmgreatagain.init.ModBlocks.threx_deco);
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldVariantBlocks.add(com.makentmgreatagain.init.ModBlocks.threx_casing);
        com.makentmgreatagain.hook.ThrexRadResistance.threxShieldVariantBlocks.add(com.makentmgreatagain.init.ModBlocks.threx_vessel);

        // 高级合金五件套耐久 2000 → 4500。HBM 那几件是 @Deprecated 遗留物品，
        // 本体材质改不动（maxUses 在构造时就写进 Item.maxDamage），只能在这里覆写。
        com.makentmgreatagain.init.MNGAMaterials.raiseAlloyToolDurability();
        // HBM 的 DamageResistanceHandler.init() 在它自己的 init 阶段会 clearSystem() 再建表，
        // 所以 DT/DR 只能在这里注册（晚于 HBM，早于玩家进图，且每局都会重新加一遍）
        com.makentmgreatagain.init.MNGAArmorStats.register();
        // 复合材料储罐：把 HBM 的「易燃易爆 / 遇水反应 / 自燃 / 致盲」换成带护腿检查的包装类型。
        // 必须在 HBM 把所有 hazard 注册完之后做，postInit 是能拿到完整注册表的最早时机。
        com.makentmgreatagain.hazard.CompositeTankHazardGuard.install();
        com.makentmgreatagain.hazard.HazardTransformerBrewBottle.install();
        com.makentmgreatagain.init.ModItems.registerRTGHazards();
        NTMCompat.init();
        // ===== 流体冷却机配对表 =====
        // 扫描 Fluids.metaOrder，把 HBM 全部「可加热 / 可冷却」配对收录进来，再补上
        // HBM 没登记的（四氟甲烷 → 冷四氟甲烷）。必须晚于所有模组的流体注册，
        // 否则 metaOrder 里没有它们的自定义流体，槽位识别码会把那些流体判成无效。
        com.makentmgreatagain.recipes.FluidCoolerRecipes.init();
        com.makentmgreatagain.recipes.IndustrialFermenterRecipes.init();
        com.makentmgreatagain.recipes.AcidOreWasherRecipes.init();
        com.makentmgreatagain.brew.BrewRegistry.init();
        // ===== 电锅炉配方表 =====
        // 扫描 HBM + 附属全部「可加热流体」（FT_Heatable 首步），电锅炉从原版
        // 只有 石油/裂化石油 两条扩展为全部可加热流体。时机同流体冷却机配对表。
        com.makentmgreatagain.recipes.ElectricBoilerRecipes.init();
        MakeNTMGreatAgain.LOG.info("ElectricBoilerRecipes: "
                + com.makentmgreatagain.recipes.ElectricBoilerRecipes.count() + " boilable fluids registered.");
        // ===== [坩埚/铸造] ② 挂载点：熔融材质（postInit，晚于 HBM 全部配方注册）=====
        // 三材质的熔融体注册进 HBM 的 Mats。必须晚于 HBM 全部配方注册：
        // HBM 有多处遍历 Mats.orderedList 的自动注册循环，会按 mat.id 去索引
        // HBM 自己的物品 metadata，而本模组的材质在那儿没有对应物品
        com.makentmgreatagain.init.MNGAMetals.registerMaterials();
        // 兜底注入：HBM 的 onRecipeLoad 只在"无配置文件→registerDefaults"分支触发；
        // 玩家改过 config/hbmRecipes 后监听器不跑，这里在配方表建好后再幂等注入一遍。
        // 必须在 NTMCompat.init() 之后（它往高炉/化工厂注册的配方名也要参与判重）。
        // ==== 配方账本（recipe_ledger.json）====
        // 前后夹住 injectAllFallback：begin 负责「把上次自己写的旧版本摘掉、把玩家改过的表原样留下」，
        // end 负责「回滚没重建成功的、执行禁用名单、把本次结果写成新基线」。
        // 没有它的话，玩家启用过 config/hbmRecipes 模板后，附属配方会被 json 快照冻在旧版本上，
        // 升级再多次也不会变。详见 com.makentmgreatagain.recipes.RecipeLedger 类注释。
        com.makentmgreatagain.recipes.RecipeLedger.get().begin();
        ModRecipes.injectAllFallback();
        com.makentmgreatagain.herosword.HeroSwordRecipes.registerAllMachineRecipesFallback();
        com.makentmgreatagain.forgesword.ForgeSwordRecipes.registerAnvilRecipes();
        com.makentmgreatagain.recipes.RecipeLedger.get().end();
		com.makentmgreatagain.recipes.StoneBrickRecipeCompat.patchAnvilRecipes();
		AnvilAssemblyTemplates.register();
		com.makentmgreatagain.recipes.StoneBrickRecipeCompat.patchAllGenericRecipes();
        com.makentmgreatagain.init.HBMCompat.patchSpaceZincRecipesPostInit();
        // 按航天版/非航天版初始化两级欧罗巴配方开关（非航天版默认隐藏全部欧罗巴内容，航天版开放 Tier 2 并保持 Tier 3 关闭）
        com.makentmgreatagain.europa.EuropaSaveRecipeController.syncInitialState();
        // 所有配方（本体化工厂 + 热解炉附属配方 + 独占配方 + 欧罗巴内容层）都就绪后，重建大型机的配方表。
        // NEI 插件可能更早拿过这张表，但拿到的是同一个实例，重建后内容会一起刷新。
        com.makentmgreatagain.recipes.LargeChemicalFactoryRecipes.invalidate();
        com.makentmgreatagain.recipes.LargeChemicalFactoryRecipes.get();
        // 化学喷射器（12 种特色流体）与弗里茨喷火炮塔（5 种特种燃料）双端确定性效果注册
        com.makentmgreatagain.weapon.ChemthrowerFluidEffects.init();
        // ===== [坩埚/铸造] ③ 挂载点：铸造表刷新（必须是 postInit 的最后一件事）=====
        // 铸造表是懒加载 + 一次性缓存，若在本模组注册材质之前被别处触发过，
        // 三个新材质就永远进不了铸造页。这里清缓存重建，并打印每个材质的可铸形态。
        // 日志判读：搜 "MNGAMetals: castable"，三材质的分子应为 13（氦为 2）。分母是 HBM 模具总数，
        // 会随版本变，别记死；具体清单见 MNGAMetals 类注释。分子为 0 说明矿辞或材质名没对上。
        // 改坩埚相关的东西前先看 init/MNGAMetals.java 类头的「【坩埚/铸造】速查」。
        com.makentmgreatagain.init.MNGAMetals.refreshCastingTable();
    }

    /** 服务端启动时执行，注册命令用。 */
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new com.makentmgreatagain.europa.CommandEuropaStorm());
        event.registerServerCommand(new com.makentmgreatagain.europa.CommandEuropaDrop());
        event.registerServerCommand(new com.makentmgreatagain.europa.CommandEuropaTide());
    }

    /**
     * 客户端 GUI 工厂，主类的 getClientGuiElement 一律转发到这里。
     *
     * <p>基类返回 null，因为专用服务端根本不会走这条链（Forge 只在客户端请求界面时
     * 调 getClientGuiElement）。方法留着只是为了主类能编译通过，实现见 {@link ClientProxy}。</p>
     *
     * <p>规矩：任何 {@code com.makentmgreatagain.gui.*} / {@code client.*} 的 new 都只能写在
     * ClientProxy 里。主类一旦直接 new GUI，专用服务端做类校验时就会去加载 GuiContainer，
     * 直接 NoClassDefFoundError 开服崩溃。</p>
     *
     * <p>本方法**不能**标 {@code @SideOnly(Side.CLIENT)}：标了以后服务端会把这个方法从类里
     * 物理删除，而主类是无条件转发的，调用时会变成 NoSuchMethodError。返回 null 才是安全的。</p>
     */
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return null;
    }

    /**
     * 悬浮背包模式切换 ACK（S→C）：仅客户端把权威模式写回本地背包，专用服务端空实现。
     * 不标 {@code @SideOnly(CLIENT)}，也不放在包类的内部类里，避免专用服务端反射触发类加载崩溃。
     */
    public void applyHoverJetpackModeAck(int mode) {
    }

    /**
     * 隐藏成就解锁状态查询：仅客户端读取本地 StatFileWriter，专用服务端一律按已解锁返回 true。
     */
    public boolean isAchievementUnlockedClient(net.minecraft.stats.Achievement ach) {
        return true;
    }

    /**
     * 大型火力发电站烟囱烟雾粒子：仅客户端生成渲染，专用服务端空实现。
     */
    public void spawnThermalSmoke(World world, double x, double y, double z) {
    }

    /**
     * 工业燃气轮机出风口/进气口空气粒子：仅客户端生成渲染，专用服务端空实现。
     */
    public void spawnGasTurbineExhaust(World world, double x, double y, double z,
            double mX, double mY, double mZ, float scale, float heatRatio, float maxAlpha, int maxAge, boolean spark, boolean intake) {
    }

    /**
     * 对本地客户端玩家施加按实际排气量定标的热气流气动力（排气量越大推力越强，但顺风速度封顶）。
     */
    public void applyGasTurbineExhaustToLocalPlayer(World world, double nx, double ny, double nz,
            int dirX, int dirZ, int sideX, int sideZ, double maxDist, double exhaustFlowKgS, double heatRatio, boolean active) {
    }

    /**
     * 对进气口 2 格内本地客户端玩家施加温和进气吸力。
     */
    public void applyGasTurbineIntakeToLocalPlayer(World world, double ix, double iy, double iz,
            int inOutX, int inOutZ, int dirX, int dirZ, double strength) {
    }

    /**
     * 判断客户端本地玩家是否处于指定坐标的一定可见距离内（用于节流管道内部流动粒子）。
     */
    public boolean isLocalPlayerWithin(World world, double x, double y, double z, double maxDist) {
        return false;
    }

    /**
     * 对处于 5×5 余热管道内部或出气口前的本地客户端玩家施加按排气质量流量定标的三维气动力（支持向上托举与终端速度封顶）。
     * {@code reach > 0} 时按距喷口 {@code (ox, oy, oz)} 的轴向距离平滑衰减；{@code reach <= 0} 表示管内均匀流。
     */
	public void applyHotGasDuctPushToLocalPlayer(World world,
			double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
			double ux, double uy, double uz, double flowKgS,
			double ox, double oy, double oz, double reach) {
	}

	/** 欧罗巴热液喷口喷前预兆粒子：仅客户端生效，专用服务端空实现。 */
	public void tickHydrothermalVentWarning(World world, int x, int y, int z, boolean playHiss) {
	}

	/** 欧罗巴热液喷口高温射流粒子：仅客户端生效，专用服务端空实现。 */
	public void tickHydrothermalVentJet(World world, int x, int y, int z, int cycleTick, int jetHeight) {
	}

	/** 欧罗巴火山大喷发蓄压前震视觉/震屏：仅客户端生效，专用服务端空实现。 */
	public void startVolcanoPreEruption(int cx, int cy, int cz) {
	}

	/** 欧罗巴火山大喷发主爆发冲天喷柱/冲击波/弹道：仅客户端生效，专用服务端空实现。 */
	public void startVolcanoMainEruption(int cx, int cy, int cz, int[] arcs) {
	}

	/** 欧罗巴强风酸雾暴状态同步至客户端：仅客户端生效，专用服务端空实现。 */
	public void syncEuropaStormClient(int state, float windAngle, float intensity, float pressureKpa, int remainingTicks) {
	}

	/** 欧罗巴大气雾霾浓度同步至客户端：仅客户端生效，专用服务端空实现。 */
	public void setEuropaTargetHaze(float hazeLevel) {
	}

	/** 欧罗巴大气雾霾与当前维度状态权威同步至客户端：仅客户端生效，专用服务端空实现。 */
	public void setEuropaAtmosphereState(float hazeLevel, boolean inEuropaWorld, int dimensionId) {
		setEuropaTargetHaze(hazeLevel);
	}

	/** 欧罗巴大气雾霾与所在舱室气池状态同步至客户端：仅客户端生效，专用服务端空实现。 */
	public void setEuropaAtmosphereState(float hazeLevel, boolean inEuropaWorld, int dimensionId,
			byte roomStatus, float roomO2Ratio, float roomCO2Ratio, float roomOtherRatio, byte roomHazardFlags) {
		setEuropaAtmosphereState(hazeLevel, inEuropaWorld, dimensionId);
	}

	/** 随身大气检测仪详细气压与全流体组分同步至客户端：仅客户端生效，专用服务端空实现。 */
	public void setEuropaDetectorDetail(float pressureKpa, int roomVolume,
			float rawRatio, float smokeRatio, float steamRatio,
			int totalOtherTypes, String[] otherNames, float[] otherRatios, byte[] otherFlags) {
	}

	/** 判断给定实体是否为当前客户端本地玩家（专用服务端恒为 false）。 */
	public boolean isLocalPlayer(net.minecraft.entity.Entity entity) {
		return false;
	}

	/** 标红显示正压空气洗涤机 48 格作用范围（仅客户端生效，专用服务端空实现）。 */
	public void highlightAirScrubberRange(int dim, int coreX, int coreY, int coreZ, int dirOrdinal, long durationMs) {
	}

	/** 穿墙标红高亮正压空气洗涤机检测到的具体漏气缺口方块（仅客户端生效，专用服务端空实现）。 */
	public void highlightAirScrubberLeaks(int dim, int coreX, int coreY, int coreZ,
			int primaryX, int primaryY, int primaryZ, int[] leakBlocks, long durationMs) {
	}

	/** 刷新客户端 NEI 配方快照缓存（专用服务端空实现，避免加载任何 NEI 客户端类）。 */
	public void refreshNEIRecipes() {
	}

	/** 当前是否为集成服务端（单人/局域网房主）；专用服务端恒为 false。 */
	public boolean isIntegratedServerRunning() {
		return false;
	}

	/**
	 * 将网络 IO 线程收到的客户端状态/配方/特效变更投递到客户端主线程执行；
	 * 专用服务端为空实现，避免任何纯客户端引用。
	 */
	public void scheduleClientTask(Runnable task) {
	}
}
