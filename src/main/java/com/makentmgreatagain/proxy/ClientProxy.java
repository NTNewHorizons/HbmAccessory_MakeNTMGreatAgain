package com.makentmgreatagain.proxy;

import com.hbm.qmaw.QMAWLoader;
import com.hbm.render.item.ItemRenderTransformer;
import com.hbm.render.tileentity.RenderMassStorage;
import com.hbm.tileentity.machine.storage.TileEntityMachineFluidTank;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.client.ItemRenderBat9000Reborn;
import com.makentmgreatagain.client.QMAWManualHook;
import com.makentmgreatagain.client.AddonModels;
import com.makentmgreatagain.client.RenderFluidCooler;
import com.makentmgreatagain.client.RenderMachineDrain;
import com.makentmgreatagain.client.RenderArcHeater;
import com.makentmgreatagain.client.RenderCoreLavaExtractor;
import com.makentmgreatagain.client.RenderExhaustTreatmentUnit;
import com.makentmgreatagain.client.RenderHeatRecoverySteamGenerator;
import com.makentmgreatagain.client.RenderHotGasDuct;
import com.makentmgreatagain.client.RenderIndustrialGasTurbine;
import com.makentmgreatagain.client.RenderLargeThermalPowerStation;
import com.makentmgreatagain.client.RenderStellarator;
import com.makentmgreatagain.client.RenderPlasmaHeater;
import com.makentmgreatagain.client.RenderLargeCentrifuge;
import com.makentmgreatagain.client.RenderBat9000Reborn;
import com.makentmgreatagain.client.RenderLargeCatalyticChemicalFactory;
import com.makentmgreatagain.client.RenderElectricBlastFurnace;
import com.makentmgreatagain.gui.GUILargeCatalyticChemicalFactory;
import com.makentmgreatagain.client.RenderPipeAnchorAdvanced;
import com.makentmgreatagain.client.RenderRiserPipe;
import com.makentmgreatagain.client.RenderRiserRig;
import com.makentmgreatagain.client.RenderElectrolyzerReborn;
import com.makentmgreatagain.client.RenderEnvironmentPump;
import com.makentmgreatagain.client.RenderHeatexReborn;
import com.makentmgreatagain.client.RenderHybridCatalyticFractionTower;
import com.makentmgreatagain.client.RenderNuclearExplosionGenerator;
import com.makentmgreatagain.client.RenderModFluidTank;
import com.makentmgreatagain.gui.GUIAlloyShredder;
import com.makentmgreatagain.gui.GUIFluidCooler;
import com.makentmgreatagain.gui.GUINuclearExplosion;
import com.makentmgreatagain.gui.GUIHeatexReborn;
import com.makentmgreatagain.gui.GUIHybridCatalyticFractionTower;
import com.makentmgreatagain.gui.GUIRiserRig;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.init.ModItems;
import com.makentmgreatagain.render.ScreenEffectManager;
import com.makentmgreatagain.tileentity.TileEntityAlloyShredder;
import com.makentmgreatagain.tileentity.TileEntityFluidCooler;
import com.makentmgreatagain.tileentity.TileEntityMachineDrain;
import com.makentmgreatagain.tileentity.TileEntityNuclearExplosionGenerator;
import com.makentmgreatagain.tileentity.TileEntityArcHeater;
import com.makentmgreatagain.tileentity.TileEntityCoreLavaExtractor;
import com.makentmgreatagain.tileentity.TileEntityExhaustTreatmentUnit;
import com.makentmgreatagain.tileentity.TileEntityHeatRecoverySteamGenerator;
import com.makentmgreatagain.tileentity.TileEntityHotGasDuct;
import com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine;
import com.makentmgreatagain.tileentity.TileEntityLargeThermalPowerStation;
import com.makentmgreatagain.tileentity.TileEntityStellarator;
import com.makentmgreatagain.tileentity.TileEntityLargeCentrifuge;
import com.makentmgreatagain.tileentity.TileEntityBat9000Reborn;
import com.makentmgreatagain.tileentity.TileEntityLargeCatalyticChemicalFactory;
import com.makentmgreatagain.tileentity.TileEntityElectricBlastFurnace;
import com.makentmgreatagain.tileentity.TileEntityElectrolyzerReborn;
import com.makentmgreatagain.tileentity.TileEntityEnvironmentPump;
import com.makentmgreatagain.tileentity.TileEntityHeatexReborn;
import com.makentmgreatagain.tileentity.TileEntityHybridCatalyticFractionTower;
import com.makentmgreatagain.tileentity.TileEntityNuclearExplosionGenerator;
import com.makentmgreatagain.tileentity.TileEntityIronMassStorage;
import com.makentmgreatagain.tileentity.TileEntityPipeAnchorAdvanced;
import com.makentmgreatagain.tileentity.TileEntityRiserRig;
import com.makentmgreatagain.tileentity.TileEntityRiserPipe;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.common.MinecraftForge;

import java.io.File;

public class ClientProxy extends CommonProxy {

    @Override
    public boolean isLocalPlayerChargingBottle(net.minecraft.item.ItemStack stack) {
        Minecraft mc = Minecraft.getMinecraft();
        if(mc == null || mc.thePlayer == null || !mc.thePlayer.isUsingItem()) return false;
        return mc.thePlayer.getItemInUse() == stack && mc.thePlayer.getItemInUseCount() > 100;
    }

    @Override
    public String localize(String key) {
        return net.minecraft.client.resources.I18n.format(key);
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        // 先执行父类逻辑，再做客户端专属的事
        super.preInit(event);

        // 这里将来放渲染器注册等客户端代码
        registerManualSource();
    }
	
    private static void registerManualSource() {

        File self = findSelfFile();

        if (self == null) {
            MakeNTMGreatAgain.LOG.warn("[QMAW] 没找到附属 jar 本身，改由 QMAWManualHook 按类路径补页");
            return;
        }

        QMAWLoader.registerModFileURL(self);
        MakeNTMGreatAgain.LOG.info("[QMAW] 已登记附属手册来源: " + self.getAbsolutePath());
    }
	
    private static File findSelfFile() {

        try {
            ModContainer container = FMLCommonHandler.instance().findContainerFor(MakeNTMGreatAgain.MODID);
            if (container != null) {
                File src = container.getSource();
                if (src != null && src.isFile()) return src;
            }
        } catch (Throwable t) {
            MakeNTMGreatAgain.LOG.warn("[QMAW] 读取 FML 容器来源失败", t);
        }

        try {
            File code = new File(MakeNTMGreatAgain.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (code.isFile()) return code;
        } catch (Throwable t) {
            MakeNTMGreatAgain.LOG.warn("[QMAW] 读取 CodeSource 失败", t);
        }

        return null;
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);

        // 客户端网络包主线程任务泵：把 Netty IO 线程收到的 S→C 状态/配方/特效更新搬回客户端主线程串行执行
        FMLCommonHandler.instance().bus().register(new ClientMainThreadTaskPump());

        // 悬浮背包：模式切换按键（默认左 Ctrl）注册 + 客户端按下事件
        com.makentmgreatagain.client.HoverJetpackKeys.register();
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new com.makentmgreatagain.client.HoverJetpackKeys());

        // DRX 香烟全屏效果渲染器：黑幕 + 屏幕文字，仅客户端注册
        MinecraftForge.EVENT_BUS.register(new ScreenEffectManager());

        // 中微子眼镜：第一人称没入岩浆时减弱浓雾和火焰遮挡
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.client.NeutrinoLavaVision());
        com.makentmgreatagain.client.NeutrinoLocatorClient.register();

        // 「欧罗巴失联」水下视野 + 淡橄榄酸绿大气雾霾渲染 + PLSS 氧气条 HUD（需同时挂双总线驱动 ClientTick）
        com.makentmgreatagain.europa.EuropaClientHandler europaClient = new com.makentmgreatagain.europa.EuropaClientHandler();
        MinecraftForge.EVENT_BUS.register(europaClient);
        FMLCommonHandler.instance().bus().register(europaClient);

        // 核爆屏幕抖动：监听 FML 的 ClientTickEvent，必须注册到 FML 总线
        FMLCommonHandler.instance().bus().register(new com.makentmgreatagain.render.ClientScreenShake());

        // 投送探头目标格标红闪烁高亮 + 绑定器调试模式穿墙折线 + 预览模式准星 HUD
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.client.ProbeHighlightRenderer());
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.client.ProbePreviewHudRenderer());

        // 无标酒瓶提示净化：清除 HBM 危险词条与外部模组追加行，仅保留基础酒瓶说明（挂在英文折行前）
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.client.BlindBottleTooltipFilter());

        // 英文语言环境下自动将本附属物品提示中超过 40 字符的行按词折行
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.client.EnglishTooltipWrapHandler());

        // 酿酒与精馏相关物品/方块提示自动按像素折行，并在行数过多时支持 Shift+Z / Shift+X 翻页
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.client.BrewTooltipHelper());

        // 核装药核心的 hover 数据：按住 Shift 显示中子通量 / 耗电量 / 液态钠
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.client.NukeCoreTooltip());

        // 大型火力发电站燃料简介：16 种燃料物品提示行「热值: XXX」
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.client.ThermalFuelTooltip());

        // 高强度碳化钨锭：物品栏图标放大 20%（替换 GUI/HUD 渲染实例，失败回退原尺寸）
        com.makentmgreatagain.client.BigIconRender.install();

        // 乱码X晶体：SILEX NEI 配方页不显示它（机器分离照常），替换 HBM 的 SILEX handler（仅在安装 NEI 时加载）
        if(cpw.mods.fml.common.Loader.isModLoaded("NotEnoughItems")) {
            try {
                Class.forName("com.makentmgreatagain.compat.nei.SILEXHiddenHandler")
                        .getMethod("install")
                        .invoke(null);
            } catch(Throwable t) {
                MakeNTMGreatAgain.LOG.warn("[NEI] 跳过 SILEXHiddenHandler 安装（未安装 NEI 或版本不兼容）", t);
            }
        }

        // 耐摔合金掉落物：原版 RenderItem 会对掉落物做 billboard 旋转，绕 Y 轴转多少都被
        // 抵消，所以必须自己画 quad 才能看出「顺时针自旋」，见 client/RenderItemHelicopter
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.entity.EntityItemHelicopter.class,
                new com.makentmgreatagain.client.RenderItemHelicopter());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.entity.EntityThrownBottle.class,
                new com.makentmgreatagain.client.RenderThrownBottle());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.entity.EntityFertilizerBomb.class,
                new com.makentmgreatagain.client.RenderFertilizerBomb());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.entity.EntityFlammableSnowball.class,
                new net.minecraft.client.renderer.entity.RenderSnowball(ModItems.flammable_snowball));
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.entity.EntityFertilizerMist.class,
                new net.minecraft.client.renderer.entity.Render() {
                    @Override public void doRender(net.minecraft.entity.Entity e, double x, double y, double z, float yaw, float pt) { }
                    @Override protected net.minecraft.util.ResourceLocation getEntityTexture(net.minecraft.entity.Entity e) { return null; }
                });
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.EntityAcidHoverboat.class,
                new com.makentmgreatagain.client.RenderAcidHoverboat());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityFluorofin.class,
                new com.makentmgreatagain.client.RenderEuropaFish(
                        new com.makentmgreatagain.client.ModelFluorofin(), "fluorofin", 0.25F, 0.90F));
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntitySulfurRay.class,
                new com.makentmgreatagain.client.RenderEuropaFish(
                        new com.makentmgreatagain.client.ModelSulfurRay(), "sulfur_ray", 0.75F, 1.15F));
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityNitrosylEel.class,
                new com.makentmgreatagain.client.RenderEuropaFish(
                        new com.makentmgreatagain.client.ModelNitrosylEel(), "nitrosyl_eel", 0.45F, 1.05F));
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityVentChimera.class,
                new com.makentmgreatagain.client.RenderEuropaFish(
                        new com.makentmgreatagain.client.ModelVentChimera(), "vent_chimera", 0.55F, 1.05F));
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityAcidPetrel.class,
                new com.makentmgreatagain.client.RenderAcidPetrel());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityCorroShrike.class,
                new com.makentmgreatagain.client.RenderEuropaFlier(
                        new com.makentmgreatagain.client.ModelCorroShrike(), "corro_shrike", 0.36F, 0.88F));
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntitySeabedCentipede.class,
                new com.makentmgreatagain.client.RenderSeabedCentipede());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityBoneSpider.class,
                new com.makentmgreatagain.client.RenderBoneSpider());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityFluoriteGolem.class,
                new com.makentmgreatagain.client.RenderFluoriteGolem());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityEuropaSpike.class,
                new com.makentmgreatagain.client.RenderEuropaSpike());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityCentipedeAcidSpit.class,
                new com.makentmgreatagain.client.RenderCentipedeAcidSpit());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntitySilicaWheel.class,
                new com.makentmgreatagain.client.RenderSilicaWheel());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.europa.entity.EntityAcidPitcher.class,
                new com.makentmgreatagain.client.RenderAcidPitcher());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.herosword.EntityHeroSlashWave.class,
                new com.makentmgreatagain.herosword.RenderHeroSlashWave());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.herosword.EntityHeroHomingOrb.class,
                new com.makentmgreatagain.herosword.RenderHeroHomingOrb());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.herosword.EntityHeroIaiBeam.class,
                new com.makentmgreatagain.herosword.RenderHeroIaiBeam());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                com.makentmgreatagain.herosword.EntityHeroPhantomSword.class,
                new com.makentmgreatagain.herosword.RenderHeroPhantomSword());
        MinecraftForge.EVENT_BUS.register(new com.makentmgreatagain.herosword.HeroSwordHudOverlay());

        // 弃用单方块电容：用附属自己的 OBJ 模型与五面贴图渲染，不依赖原版 RenderCapacitor
        com.makentmgreatagain.blocks.BlockAddonCapacitor.renderID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(
                new com.makentmgreatagain.client.RenderAddonCapacitor());

        // 无线充电站：标准立方体 + 灯条自发光 overlay
        com.makentmgreatagain.blocks.BlockWirelessStation.RENDER_ID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(
                new com.makentmgreatagain.client.RenderWirelessStation());

        // 模块化精馏塔内部 6 种核心构件 3D 镂空工业模型渲染器
        com.makentmgreatagain.blocks.distill.BlockDistillShellCore.RENDER_ID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(
                new com.makentmgreatagain.client.RenderDistillCore());

        // 欧罗巴玄武岩热液喷口阶梯火山烟囱渲染器
        com.makentmgreatagain.europa.BlockHydrothermalVent.renderID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(
                new com.makentmgreatagain.client.RenderHydrothermalVent());

        // 欧罗巴大面积石灰石地表正立石灰石笋渲染器
        com.makentmgreatagain.europa.BlockLimestoneStalagmite.renderID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(
                new com.makentmgreatagain.client.RenderLimestoneStalagmite());

        // 欧罗巴硅酸盐钟乳柱倒悬阶梯锥渲染器
        com.makentmgreatagain.europa.BlockSilicateStalactite.renderID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(
                new com.makentmgreatagain.client.RenderSilicateStalactite());

        // 晶体簇走原版 renderType 1（交叉平面），不需要自定义方块渲染器

        // 手册兜底通道：挂得比 HBM 的 QMAWLoader 晚，每次资源重载都在它之后补页
        IReloadableResourceManager resMan = (IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager();
        QMAWManualHook hook = new QMAWManualHook();
        resMan.registerReloadListener(hook);
        MinecraftForge.EVENT_BUS.register(hook);
        hook.injectMissingPages();

        // NEI 页签的「属于哪个模组」：不发这条 IMC，悬浮提示里 mod 名会显示 Unknown，
        // 并且把 HandlerName/HandlerID/HandlerOrder 三行调试信息一并常驻出来。
        // 原理与字段坑见 compat/nei/NEIHandlerInfos 的类注释。仅在安装 NEI 时发送并反射加载。
        if(cpw.mods.fml.common.Loader.isModLoaded("NotEnoughItems")) {
            try {
                Class.forName("com.makentmgreatagain.compat.nei.NEIHandlerInfos")
                        .getMethod("send")
                        .invoke(null);
            } catch(Throwable t) {
                MakeNTMGreatAgain.LOG.warn("[NEI] 跳过 NEIHandlerInfos 注册", t);
            }
        }
    }

    /**
     * 接管储罐渲染，让盐水用自己的 tank_WATER.png
     */
    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);

        // 注册 3D 物品图标离屏缓存与快速 OBJ 解析监听，并后台预解析重型机器模型
        com.makentmgreatagain.client.InventoryIconCache.registerHooks();
        AddonModels.preparseHeavyModelsCpu();

        ClientRegistry.bindTileEntitySpecialRenderer(
                TileEntityMachineFluidTank.class,
                new RenderModFluidTank());

        // 铁质大规模存储单元：正面悬浮显示存储物 + 存量，直接复用本体 RenderMassStorage
        // （它的朝向计算依赖 metadata / 4，本方块沿用 0/4/8/12 的布局）
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityIronMassStorage.class, new RenderMassStorage());

        // 「巨尻-9000」储罐（重生版）：世界里的 3D 罐体 + 四角危险品标志 + 液量条
        ClientRegistry.bindTileEntitySpecialRenderer(
                TileEntityBat9000Reborn.class,
                new RenderBat9000Reborn());

        // 物品形态（手持/物品栏/掉落物）也画同一套模型，替代方块图标
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.block_bat9000_reborn),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        new ItemRenderBat9000Reborn(),
                        new net.minecraft.item.ItemStack(ModBlocks.block_bat9000_reborn)));

        // 环境地下泵：贴图随当前产出流体切换，只能由 TESR 决定
        RenderEnvironmentPump pumpRenderer = new RenderEnvironmentPump();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityEnvironmentPump.class, pumpRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.environment_pump),
                pumpRenderer.getRenderer());

        // 重生版换热器：5×3×1 机体 + 顶部 3×3 热面
        RenderHeatexReborn heatexRenderer = new RenderHeatexReborn();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityHeatexReborn.class, heatexRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.heatex_reborn),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        heatexRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.heatex_reborn)));

        // 流体冷却机：3×3×7 机体，模型沿用本体紧凑型压缩机的 obj
        RenderFluidCooler fluidCoolerRenderer = new RenderFluidCooler();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityFluidCooler.class, fluidCoolerRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_fluid_cooler),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        fluidCoolerRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_fluid_cooler)));

        // 排液管：1×1×1 底座，底部内凹 2px 排口，UV 沿用原版 drain.obj
        RenderMachineDrain drainRenderer = new RenderMachineDrain();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityMachineDrain.class, drainRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_drain),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        drainRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_drain)));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_drain_tungsten),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        drainRenderer.itemRenderer(AddonModels.drain_tungsten_tex),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_drain_tungsten)));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_drain_adjustable_steel),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        drainRenderer.itemRenderer(AddonModels.drain_adjustable_tex),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_drain_adjustable_steel)));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_drain_adjustable_tungsten),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        drainRenderer.itemRenderer(AddonModels.drain_adjustable_tungsten_tex),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_drain_adjustable_tungsten)));

        // 流体传送器 / 物品传送器：1×1×1 EIO 风格外框 + 悬浮旋转 X 晶体
        com.makentmgreatagain.client.RenderXenTransceiver xenTransceiverRenderer = new com.makentmgreatagain.client.RenderXenTransceiver();
        ClientRegistry.bindTileEntitySpecialRenderer(com.makentmgreatagain.tileentity.TileEntityXenFluidTransceiver.class, xenTransceiverRenderer);
        ClientRegistry.bindTileEntitySpecialRenderer(com.makentmgreatagain.tileentity.TileEntityXenItemTransceiver.class, xenTransceiverRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.xen_fluid_transceiver),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        xenTransceiverRenderer.itemRenderer(AddonModels.xen_fluid_transceiver_tex),
                        new net.minecraft.item.ItemStack(ModBlocks.xen_fluid_transceiver)));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.xen_item_transceiver),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        xenTransceiverRenderer.itemRenderer(AddonModels.xen_item_transceiver_tex),
                        new net.minecraft.item.ItemStack(ModBlocks.xen_item_transceiver)));

        // 物品投送探头：6方向贴面云台 + 短脉冲原子光束
        com.makentmgreatagain.client.RenderAtomicProbe atomicProbeRenderer = new com.makentmgreatagain.client.RenderAtomicProbe();
        ClientRegistry.bindTileEntitySpecialRenderer(com.makentmgreatagain.tileentity.TileEntityAtomicProbe.class, atomicProbeRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.atomic_probe),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        atomicProbeRenderer.getItemRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.atomic_probe)));

        // 流体投送探头：冷蓝云台 + 深海青蓝光束
        com.makentmgreatagain.client.RenderFluidProbe fluidProbeRenderer = new com.makentmgreatagain.client.RenderFluidProbe();
        ClientRegistry.bindTileEntitySpecialRenderer(com.makentmgreatagain.tileentity.TileEntityFluidProbe.class, fluidProbeRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.fluid_probe),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        fluidProbeRenderer.getItemRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.fluid_probe)));

        // 铒玻璃板 CT 连接纹理渲染器
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(new com.makentmgreatagain.client.RenderErbiumGlassPaneCT());
        // 附属侧无侵入接管 HBM CT.renderID：补齐 setRenderBoundsFromBlock，修复精馏塔与原版 PWR 顶面全黑（不改动 com.hbm 源码）
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(new com.makentmgreatagain.client.RenderAddonCTFixed());
        // 高压电铁丝网 & 端点供电柱
        com.makentmgreatagain.blocks.BlockElectricFence.renderID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        com.makentmgreatagain.blocks.BlockElectricFencePost.renderID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(new com.makentmgreatagain.client.RenderElectricFence());
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(new com.makentmgreatagain.client.RenderElectricFencePost());
        // 酸雨核心集液器 & 导流集雨网板：顶面 HBM CTM + 非 CTM 侧面与底部接口
        com.makentmgreatagain.europa.BlockAcidRainCollector.renderID =
                cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(new com.makentmgreatagain.client.RenderRainCollectorBlock());
        // 锆钛合金流体桶：复用 HBM 桶模型，绑定锆钛专属贴图
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityZircaloyBarrel.class,
                new com.makentmgreatagain.client.RenderZircaloyBarrel());
        // 模块化蒸汽涡轮：成型后绘制内部 3D 旋转多级叶片与主轴
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.turbine.TileEntityModularTurbineCore.class,
                new com.makentmgreatagain.turbine.RenderModularTurbine());

        // 投送中继节点（普通 32 格 + 高级 128 格）：6方向贴面全向光学中继器
        com.makentmgreatagain.client.RenderDeliveryRelay deliveryRelayRenderer = new com.makentmgreatagain.client.RenderDeliveryRelay();
        ClientRegistry.bindTileEntitySpecialRenderer(com.makentmgreatagain.tileentity.TileEntityDeliveryRelay.class, deliveryRelayRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.delivery_relay),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        deliveryRelayRenderer.getItemRenderer(false),
                        new net.minecraft.item.ItemStack(ModBlocks.delivery_relay)));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.delivery_relay_adv),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        deliveryRelayRenderer.getItemRenderer(true),
                        new net.minecraft.item.ItemStack(ModBlocks.delivery_relay_adv)));

        // 混合催化分馏塔：5×5×6 八棱柱，底部 8 个检修口
        RenderHybridCatalyticFractionTower fractionTowerRenderer = new RenderHybridCatalyticFractionTower();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityHybridCatalyticFractionTower.class, fractionTowerRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_hybrid_catalytic_fraction_tower),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        fractionTowerRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_hybrid_catalytic_fraction_tower)));

        // 可控核爆炸发生器：13×13×17，模型按材质拆成 6 个 OBJ 逐个换贴图
        RenderNuclearExplosionGenerator nukeGeneratorRenderer = new RenderNuclearExplosionGenerator();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityNuclearExplosionGenerator.class, nukeGeneratorRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_nuclear_explosion_generator),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        nukeGeneratorRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_nuclear_explosion_generator)));

        // 大型催化化工厂：8×4×8 机体 + 顶部两个风扇
        RenderLargeCatalyticChemicalFactory chemfacRenderer = new RenderLargeCatalyticChemicalFactory();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityLargeCatalyticChemicalFactory.class, chemfacRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_large_catalytic_chemical_factory),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        chemfacRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_large_catalytic_chemical_factory)));

        // 快子诱导核跃迁系统：5×3×3 机体 + 自发光快子视窗与靶丸
        com.makentmgreatagain.client.RenderTachyonTransitionSystem tachyonRenderer = new com.makentmgreatagain.client.RenderTachyonTransitionSystem();
        ClientRegistry.bindTileEntitySpecialRenderer(com.makentmgreatagain.tileentity.TileEntityTachyonTransitionSystem.class, tachyonRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_tachyon_transition_system),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        tachyonRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_tachyon_transition_system)));

        // 电力高炉：5×5×7 机体
        RenderElectricBlastFurnace ebfRenderer = new RenderElectricBlastFurnace();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityElectricBlastFurnace.class, ebfRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_electric_blast_furnace),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        ebfRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_electric_blast_furnace)));

        // 小型电解机：2×2×3 机体，模型原点在足迹中心，渲染时额外平移半格
        RenderElectrolyzerReborn electrolyzerRenderer = new RenderElectrolyzerReborn();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityElectrolyzerReborn.class, electrolyzerRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.electrolyzer_reborn),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        electrolyzerRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.electrolyzer_reborn)));

        // 电弧加热器：3×2×3 机体，模型 3.5 格高，背部接线柱伸出半格
        RenderArcHeater arcHeaterRenderer = new RenderArcHeater();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityArcHeater.class, arcHeaterRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.arc_heater),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        arcHeaterRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.arc_heater)));

        // 大型离心机：旧版回旋加速器模型，5×5×3
        RenderLargeCentrifuge centrifugeRenderer = new RenderLargeCentrifuge();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityLargeCentrifuge.class, centrifugeRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.large_centrifuge),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        centrifugeRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.large_centrifuge)));

        // 地核熔岩开采机（旧版 AMS发射极）：5×5×6，熔毁换烧毁模型 + 效率>0 时向下画光束
        RenderCoreLavaExtractor coreLavaExtractorRenderer = new RenderCoreLavaExtractor();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityCoreLavaExtractor.class, coreLavaExtractorRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.core_lava_extractor),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        coreLavaExtractorRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.core_lava_extractor)));

        // 工业燃气轮机：4×13×4 外观多方块，模型原点在核心格底面中心，仅按 metadata 旋转
        RenderIndustrialGasTurbine gasTurbineRenderer = new RenderIndustrialGasTurbine();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityIndustrialGasTurbine.class, gasTurbineRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.industrial_gas_turbine),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        gasTurbineRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.industrial_gas_turbine)));

        // 余热锅炉（HRSG）：7×11×20 无 GUI 多方块
        RenderHeatRecoverySteamGenerator hrsgRenderer = new RenderHeatRecoverySteamGenerator();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityHeatRecoverySteamGenerator.class, hrsgRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.heat_recovery_steam_generator),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        hrsgRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.heat_recovery_steam_generator)));

        // 5×5×5 全连接余热管道（11 种连接形态自动切换）
        RenderHotGasDuct hotGasDuctRenderer = new RenderHotGasDuct();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityHotGasDuct.class, hotGasDuctRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.hot_gas_duct),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        hotGasDuctRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.hot_gas_duct)));

        // 尾气处理装置（11×12×12 无 GUI 多方块，5×5 烟道 + 东侧 4 通用流体法兰）
        RenderExhaustTreatmentUnit exhaustTreatmentRenderer = new RenderExhaustTreatmentUnit();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityExhaustTreatmentUnit.class, exhaustTreatmentRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.exhaust_treatment_unit),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        exhaustTreatmentRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.exhaust_treatment_unit)));

        // 大型火力发电站：6×4×5 外观多方块，模型原点在核心格底面中心，仅按 metadata 旋转
        RenderLargeThermalPowerStation thermalPowerStationRenderer = new RenderLargeThermalPowerStation();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityLargeThermalPowerStation.class, thermalPowerStationRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.large_thermal_power_station),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        thermalPowerStationRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.large_thermal_power_station)));

        // 仿星器：31×29×9 外观多方块，模型原点在核心格底面中心，仅按 metadata 旋转
        RenderStellarator stellaratorRenderer = new RenderStellarator();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityStellarator.class, stellaratorRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.stellarator),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        stellaratorRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.stellarator)));

        // 等离子加热器：21×7×8 长条机器，模型原点在核心格底面中心
        RenderPlasmaHeater plasmaHeaterRenderer = new RenderPlasmaHeater();
        ClientRegistry.bindTileEntitySpecialRenderer(com.makentmgreatagain.tileentity.TileEntityPlasmaHeater.class, plasmaHeaterRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.plasma_heater),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        plasmaHeaterRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.plasma_heater)));

        // 超临界磁流体膨胀发电机：11×5×5 无 GUI 多方块
        com.makentmgreatagain.client.RenderSupercriticalMHDGenerator mhdRenderer = new com.makentmgreatagain.client.RenderSupercriticalMHDGenerator();
        ClientRegistry.bindTileEntitySpecialRenderer(com.makentmgreatagain.tileentity.TileEntitySupercriticalMHDGenerator.class, mhdRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.supercritical_mhd_generator),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        mhdRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.supercritical_mhd_generator)));

        // 工业种植站：7×7×5 多方块
        com.makentmgreatagain.client.RenderIndustrialCultivationStation cultRenderer =
                new com.makentmgreatagain.client.RenderIndustrialCultivationStation();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityIndustrialCultivationStation.class, cultRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.industrial_cultivation_station),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        cultRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.industrial_cultivation_station)));

        // 工业酿造机：沿用旧版催化重整装置 OBJ 模型与贴图
        com.makentmgreatagain.client.RenderIndustrialBrewer brewerRenderer =
                new com.makentmgreatagain.client.RenderIndustrialBrewer();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer.class, brewerRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_industrial_brewer),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        brewerRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_industrial_brewer)));

        // 正压空气洗涤机：2×3×2 欧罗巴气密洁净室核心（参考航天版大气排放器 + 旋转风叶）
        com.makentmgreatagain.europa.RenderPositiveAirScrubber scrubberRenderer =
                new com.makentmgreatagain.europa.RenderPositiveAirScrubber();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.europa.TileEntityPositiveAirScrubber.class, scrubberRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.positive_air_scrubber),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        scrubberRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.positive_air_scrubber)));

        // 多用途大气采集机：2×1×2 独立换色进气机（无需 ASM，支持流体识别码选气与 1:1 气池抽取）
        com.makentmgreatagain.render.tileentity.RenderSelectiveIntake selectiveIntakeRenderer =
                new com.makentmgreatagain.render.tileentity.RenderSelectiveIntake();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntitySelectiveIntake.class, selectiveIntakeRenderer);
        MinecraftForgeClient.registerItemRenderer(
                selectiveIntakeRenderer.getItemForRenderer(),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        selectiveIntakeRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_selective_intake)));

        // 桌面 3D 展示酒瓶 TESR
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityDisplayBottle.class,
                new com.makentmgreatagain.client.RenderDisplayBottle());

        // 5 种材质敞口酿酒大桶 TESR + 物品栏 3D 渲染
        com.makentmgreatagain.client.RenderBrewVat vatRenderer =
                new com.makentmgreatagain.client.RenderBrewVat();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityBrewVat.class,
                vatRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.brew_vat_wood),
                vatRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.WOOD));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.brew_vat_brick),
                vatRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.BRICK));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.brew_vat_lead),
                vatRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.LEAD));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.brew_vat_ice),
                vatRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.ICE));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.brew_vat_netherrack),
                vatRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockBrewVat.VatMaterial.NETHERRACK));

        // 6 种原版木板藏酒柜 TESR + 物品栏 3D 渲染
        com.makentmgreatagain.client.RenderWineCabinet cabinetRenderer =
                new com.makentmgreatagain.client.RenderWineCabinet();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityWineCabinet.class,
                cabinetRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.wine_cabinet_oak),
                cabinetRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.OAK));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.wine_cabinet_spruce),
                cabinetRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.SPRUCE));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.wine_cabinet_birch),
                cabinetRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.BIRCH));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.wine_cabinet_jungle),
                cabinetRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.JUNGLE));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.wine_cabinet_acacia),
                cabinetRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.ACACIA));
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.wine_cabinet_dark_oak),
                cabinetRenderer.getItemRenderer(com.makentmgreatagain.blocks.BlockWineCabinet.WoodType.DARK_OAK));

        // 海面立管钻机：7×7×16 平台井架
        RenderRiserRig riserRigRenderer = new RenderRiserRig();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityRiserRig.class, riserRigRenderer);

        // 锆钛合金大剑 / 铋式重型镐斧：对齐 HBM 原版 cobalt_decorated_sword 与 bismuth_pickaxe/axe 的手持缩放
        double[] ztRtp = new double[] { 0, 180, -90 };
        double[] ztTtpHigh = new double[] { 0.125, 0.625, 0 };
        double[] ztStp = new double[] { 1.7, 1.7, 0.85 };
        double[] ztRfp = new double[] { 0, 180, -90 };
        double[] ztTfp = new double[] { 1.13, 5.2, -0.26 };
        double[] ztSfp = new double[] { 1.36, 1.36, 0.68 };
        double[] ztZero = new double[] { 0, 0, 0 };
        double[] ztOne = new double[] { 1, 1, 1 };
        if(ModItems.zircaloy_ti_sword != null) {
            MinecraftForgeClient.registerItemRenderer(ModItems.zircaloy_ti_sword,
                    new com.hbm.render.item.ItemRenderTransformer(ztRtp, ztTtpHigh, ztStp, ztRfp, ztTfp, ztSfp, ztZero, ztZero, ztOne));
        }
        if(ModItems.zircaloy_ti_pickaxe != null) {
            MinecraftForgeClient.registerItemRenderer(ModItems.zircaloy_ti_pickaxe,
                    new com.hbm.render.item.ItemRenderTransformer(ztRtp, ztTtpHigh, ztStp, ztRfp, ztZero, ztOne, ztZero, ztZero, ztOne));
        }
        if(ModItems.zircaloy_ti_axe != null) {
            MinecraftForgeClient.registerItemRenderer(ModItems.zircaloy_ti_axe,
                    new com.hbm.render.item.ItemRenderTransformer(ztRtp, ztTtpHigh, ztStp, ztRfp, ztZero, ztOne, ztZero, ztZero, ztOne));
        }
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.riser_rig),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        riserRigRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.riser_rig)));

        // 泵送时落下的输送管道方块
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityRiserPipe.class, new RenderRiserPipe());

        // 碳化钨剑：32×32 贴图在手里的面片是固定尺寸，显得小。
        // 复用本体大剑（steel_sword/cobalt_sword 等）同款变换参数：
        // 第一人称 1.36×、第三人称 1.7×，物品栏图标与掉落物不受影响。
        double[] rtp = new double[] {0, 180, -90};
        double[] ttp_high = new double[] {0.125, 0.625, 0};
        double[] stp = new double[] {1.7, 1.7, 0.85};
        double[] rfp = new double[] {0, 180, -90};
        double[] tfp = new double[] {1.13, 5.2, -0.26};
        double[] sfp = new double[] {1.36, 1.36, 0.68};
        double[] rir = new double[] {0, 0, 0};
        double[] tir = new double[] {0, 0, 0};
        double[] sir = new double[] {1, 1, 1};
        MinecraftForgeClient.registerItemRenderer(ModItems.cobalt_tungsten_sword,
				
                new ItemRenderTransformer(rtp, ttp_high, stp, rfp, tfp, sfp, rir, tir, sir));
		
		MinecraftForgeClient.registerItemRenderer(ModItems.alloy_sword_reborn,

			new ItemRenderTransformer(rtp, ttp_high, stp, rfp, tfp, sfp, rir, tir, sir));
		
		MinecraftForgeClient.registerItemRenderer(ModItems.helicopter_pickaxe,

			new ItemRenderTransformer(rtp, ttp_high, stp, rfp, tfp, sfp, rir, tir, sir));

		MinecraftForgeClient.registerItemRenderer(ModItems.helicopter_axe,

			new ItemRenderTransformer(rtp, ttp_high, stp, rfp, tfp, sfp, rir, tir, sir));

        // 英雄剑 16 阶成长武器 + 7 款中间剑坯：原版星辉剑同款 32×32 像素挤出渲染
        com.makentmgreatagain.herosword.ItemRendererHeroSword heroSwordRenderer =
                new com.makentmgreatagain.herosword.ItemRendererHeroSword();
        if(com.makentmgreatagain.forgesword.ForgeSwordItems.custom_forge_sword != null) {
            MinecraftForgeClient.registerItemRenderer(
                    com.makentmgreatagain.forgesword.ForgeSwordItems.custom_forge_sword,
                    new com.makentmgreatagain.forgesword.ItemRendererCustomForgeSword());
        }
        if(com.makentmgreatagain.forgesword.ForgeSwordItems.forge_anvil_steel != null) {
            int forgeAnvilRenderId = cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
            com.makentmgreatagain.forgesword.BlockForgeAnvil.renderID = forgeAnvilRenderId;
            cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(
                    new com.makentmgreatagain.forgesword.RenderForgeAnvilBlock(forgeAnvilRenderId));
            ClientRegistry.bindTileEntitySpecialRenderer(
                    com.makentmgreatagain.forgesword.TileEntityForgeAnvil.class,
                    new com.makentmgreatagain.forgesword.RenderForgeAnvil());
        }
        if(ModBlocks.orbital_drop_beacon != null) {
            int dropBeaconRenderId = cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
            com.makentmgreatagain.europa.BlockOrbitalDropBeacon.renderID = dropBeaconRenderId;
            cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(
                    new com.makentmgreatagain.europa.RenderOrbitalDropBeacon(dropBeaconRenderId));
        }
        for(com.makentmgreatagain.herosword.ItemHeroSword sw : com.makentmgreatagain.herosword.HeroSwordItems.getAllSwords()) {
            MinecraftForgeClient.registerItemRenderer(sw, heroSwordRenderer);
        }
        for(com.makentmgreatagain.herosword.ItemHeroSwordBlank bl : com.makentmgreatagain.herosword.HeroSwordItems.getAllBlanks()) {
            MinecraftForgeClient.registerItemRenderer(bl, heroSwordRenderer);
        }

        // 高级管锚（25m）：
        RenderPipeAnchorAdvanced advancedAnchorRenderer = new RenderPipeAnchorAdvanced(
                Item.getItemFromBlock(ModBlocks.pipe_anchor_advanced),
                new ResourceLocation("makentmgreatagain", "textures/models/network/pipe_anchor_advanced.png"));
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityPipeAnchorAdvanced.class, advancedAnchorRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.pipe_anchor_advanced),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        advancedAnchorRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.pipe_anchor_advanced)));

        // 工业发酵器：5×3×4 多方块（含动态液体视窗渲染）
        com.makentmgreatagain.client.RenderIndustrialFermenter fermenterRenderer =
                new com.makentmgreatagain.client.RenderIndustrialFermenter();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityIndustrialFermenter.class, fermenterRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_industrial_fermenter),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        fermenterRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_industrial_fermenter)));

        // 地下开采钻（复刻原版石油磕头机模型与连杆磕头动画）
        com.makentmgreatagain.client.RenderUndergroundDrill undergroundDrillRenderer =
                new com.makentmgreatagain.client.RenderUndergroundDrill();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityUndergroundDrill.class, undergroundDrillRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.underground_drill),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        undergroundDrillRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.underground_drill)));

        // 过渡级电池/电容包（磷酸铁锂电池、锆钛电容器）：3D 物品渲染 + 电池座 TESR 包装
        if(ModItems.addon_battery_pack != null) {
            MinecraftForgeClient.registerItemRenderer(
                    ModItems.addon_battery_pack,
                    new com.makentmgreatagain.client.ItemRenderAddonBatteryPack());
            ClientRegistry.bindTileEntitySpecialRenderer(
                    com.hbm.tileentity.machine.storage.TileEntityBatterySocket.class,
                    new com.makentmgreatagain.client.RenderAddonBatterySocket());
        }

        // 工业酸洗洗矿机（7×3×4 重工业酸洗选矿多方块 + 实时矿块/动态酸液着色）
        com.makentmgreatagain.client.RenderAcidOreWasher acidWasherRenderer =
                new com.makentmgreatagain.client.RenderAcidOreWasher();
        ClientRegistry.bindTileEntitySpecialRenderer(
                com.makentmgreatagain.tileentity.TileEntityAcidOreWasher.class, acidWasherRenderer);
        MinecraftForgeClient.registerItemRenderer(
                Item.getItemFromBlock(ModBlocks.machine_acid_ore_washer),
                com.makentmgreatagain.client.InventoryIconCache.wrap(
                        acidWasherRenderer.getRenderer(),
                        new net.minecraft.item.ItemStack(ModBlocks.machine_acid_ore_washer)));
    }

    /**
     * 客户端 GUI 工厂：GUI 类只在这里 new。
     */
    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {

        if(id == MakeNTMGreatAgain.GUI_ALLOY_SHREDDER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof TileEntityAlloyShredder) {
                return new GUIAlloyShredder(player.inventory, (TileEntityAlloyShredder) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_HEATEX_REBORN) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof TileEntityHeatexReborn) {
                return new GUIHeatexReborn(player.inventory, (TileEntityHeatexReborn) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_RISER_RIG) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof TileEntityRiserRig) {
                return new GUIRiserRig(player.inventory, (TileEntityRiserRig) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_HYBRID_CATALYTIC_FRACTION_TOWER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof TileEntityHybridCatalyticFractionTower) {
                return new GUIHybridCatalyticFractionTower(player.inventory, (TileEntityHybridCatalyticFractionTower) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_FLUID_COOLER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof TileEntityFluidCooler) {
                return new GUIFluidCooler(player.inventory, (TileEntityFluidCooler) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_NUCLEAR_EXPLOSION_GENERATOR) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof TileEntityNuclearExplosionGenerator) {
                return new GUINuclearExplosion(player.inventory, (TileEntityNuclearExplosionGenerator) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_LARGE_CATALYTIC_CHEMICAL_FACTORY) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof TileEntityLargeCatalyticChemicalFactory) {
                return new GUILargeCatalyticChemicalFactory(player.inventory, (TileEntityLargeCatalyticChemicalFactory) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_LARGE_CENTRIFUGE) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof TileEntityLargeCentrifuge) {
                return new com.makentmgreatagain.gui.GUILargeCentrifuge(player.inventory, (TileEntityLargeCentrifuge) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_BATTERY_ARRAY) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityBatteryArray) {
                return new com.makentmgreatagain.gui.GUIBatteryArray(player.inventory, (com.makentmgreatagain.tileentity.TileEntityBatteryArray) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_CORE_LAVA_EXTRACTOR) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityCoreLavaExtractor) {
                return new com.makentmgreatagain.gui.GUICoreLavaExtractor(player.inventory, (com.makentmgreatagain.tileentity.TileEntityCoreLavaExtractor) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_ELECTRIC_BLAST_FURNACE) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityElectricBlastFurnace) {
                return new com.makentmgreatagain.gui.GUIElectricBlastFurnace(player.inventory, (com.makentmgreatagain.tileentity.TileEntityElectricBlastFurnace) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_ELECTRIC_BOILER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityElectricBoiler) {
                return new com.makentmgreatagain.gui.GUIElectricBoiler(player.inventory, (com.makentmgreatagain.tileentity.TileEntityElectricBoiler) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_INDUSTRIAL_GAS_TURBINE) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine) {
                return new com.makentmgreatagain.gui.GUIIndustrialGasTurbine(player.inventory, (com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_LARGE_THERMAL_POWER_STATION) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityLargeThermalPowerStation)
                return new com.makentmgreatagain.gui.GUILargeThermalPowerStation(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityLargeThermalPowerStation) te);
        }

        if(id == MakeNTMGreatAgain.GUI_STELLARATOR) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityStellarator) {
                return new com.makentmgreatagain.gui.GUIStellarator(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityStellarator) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_PLASMA_HEATER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityPlasmaHeater) {
                return new com.makentmgreatagain.gui.GUIPlasmaHeater(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityPlasmaHeater) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_MACHINE_DRAIN) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityMachineDrain) {
                return new com.makentmgreatagain.gui.GUIMachineDrain(
                        (com.makentmgreatagain.tileentity.TileEntityMachineDrain) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_XEN_FLUID_TRANSCEIVER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityXenFluidTransceiver) {
                return new com.makentmgreatagain.gui.GUIXenFluidTransceiver(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityXenFluidTransceiver) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_XEN_ITEM_TRANSCEIVER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityXenItemTransceiver) {
                return new com.makentmgreatagain.gui.GUIXenItemTransceiver(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityXenItemTransceiver) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_INDUSTRIAL_CULTIVATION_STATION) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityIndustrialCultivationStation) {
                return new com.makentmgreatagain.gui.GUIIndustrialCultivationStation(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityIndustrialCultivationStation) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_ATOMIC_PROBE) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityAtomicProbe) {
                return new com.makentmgreatagain.gui.GUIAtomicProbe(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityAtomicProbe) te);
            }
        }

        if(id == MakeNTMGreatAgain.GUI_FLUID_PROBE) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityFluidProbe) {
                return new com.makentmgreatagain.gui.GUIFluidProbe(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityFluidProbe) te);
            }
        }
        if(id == MakeNTMGreatAgain.GUI_ADVANCED_AUTOCRAFTER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityAdvancedAutocrafter) {
                return new com.makentmgreatagain.gui.GUIAdvancedAutocrafter(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityAdvancedAutocrafter) te);
            }
        }
        if(id == MakeNTMGreatAgain.GUI_TACHYON_TRANSITION_SYSTEM) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityTachyonTransitionSystem) {
                return new com.makentmgreatagain.gui.GUITachyonTransitionSystem(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityTachyonTransitionSystem) te);
            }
        }
        if(id == MakeNTMGreatAgain.GUI_INDUSTRIAL_FERMENTER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityIndustrialFermenter) {
                return new com.makentmgreatagain.gui.GUIIndustrialFermenter(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityIndustrialFermenter) te);
            }
        }
        if(id == MakeNTMGreatAgain.GUI_INDUSTRIAL_BREWER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer) {
                return new com.makentmgreatagain.gui.GUIIndustrialBrewer(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer) te);
            }
        }
        if(id == MakeNTMGreatAgain.GUI_DISTILL_TOWER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityDistillTower) {
                return new com.makentmgreatagain.gui.GUIDistillTower(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityDistillTower) te);
            }
        }
        if(id == MakeNTMGreatAgain.GUI_UNDERGROUND_DRILL) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityUndergroundDrill) {
                return new com.makentmgreatagain.gui.GUIUndergroundDrill(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityUndergroundDrill) te);
            }
        }
        if(id == MakeNTMGreatAgain.GUI_ACID_ORE_WASHER) {
            TileEntity te = world.getTileEntity(x, y, z);
            if(te instanceof com.makentmgreatagain.tileentity.TileEntityAcidOreWasher) {
                return new com.makentmgreatagain.gui.GUIAcidOreWasher(player.inventory,
                        (com.makentmgreatagain.tileentity.TileEntityAcidOreWasher) te);
            }
        }

        return null;
    }

    @Override
    public void applyHoverJetpackModeAck(int mode) {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null) return;

        net.minecraft.item.ItemStack chest = player.getCurrentArmor(2);

        if (chest != null && chest.getItem() instanceof com.makentmgreatagain.items.ItemHoverJetPack) {
            com.makentmgreatagain.items.ItemHoverJetPack.setMode(chest, mode);
            return;
        }
        if (chest != null && com.hbm.handler.ArmorModHandler.hasMods(chest)) {
            net.minecraft.item.ItemStack[] mods = com.hbm.handler.ArmorModHandler.pryMods(chest);
            net.minecraft.item.ItemStack jet = mods == null ? null : mods[com.hbm.handler.ArmorModHandler.plate_only];
            if (jet != null && jet.getItem() instanceof com.makentmgreatagain.items.ItemHoverJetPack) {
                com.makentmgreatagain.items.ItemHoverJetPack.setMode(jet, mode);
                com.hbm.handler.ArmorModHandler.applyMod(chest, jet);
                return;
            }
        }
        for (net.minecraft.item.ItemStack s : player.inventory.mainInventory) {
            if (s != null && s.getItem() instanceof com.makentmgreatagain.items.ItemHoverJetPack) {
                com.makentmgreatagain.items.ItemHoverJetPack.setMode(s, mode);
                break;
            }
        }
    }

    @Override
    public boolean isAchievementUnlockedClient(net.minecraft.stats.Achievement ach) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return true;
        net.minecraft.client.entity.EntityClientPlayerMP player = mc.thePlayer;
        if (player == null) return true;
        net.minecraft.stats.StatFileWriter stats = player.getStatFileWriter();
        if (stats == null) return true;
        return stats.hasAchievementUnlocked(ach);
    }

    @Override
    public void spawnThermalSmoke(World world, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.effectRenderer == null || world == null) return;
        double mX = world.rand.nextGaussian() * 0.12D;
        double mY = 0.11D + world.rand.nextDouble() * 0.025D;
        double mZ = world.rand.nextGaussian() * 0.12D;
        float scale = 6.5F + world.rand.nextFloat() * 1.5F;
        mc.effectRenderer.addEffect(new com.makentmgreatagain.client.ParticleThermalSmoke(
                world, x, y, z, mX, mY, mZ, scale));
    }

    @Override
    public void spawnGasTurbineExhaust(World world, double x, double y, double z,
            double mX, double mY, double mZ, float scale, float heatRatio, float maxAlpha, int maxAge, boolean spark, boolean intake) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.effectRenderer == null || world == null) return;
        mc.effectRenderer.addEffect(new com.makentmgreatagain.client.ParticleGasTurbineExhaust(
                world, x, y, z, mX, mY, mZ, scale, heatRatio, maxAlpha, maxAge, intake));
        if (spark && !intake) {
            world.spawnParticle("flame", x, y, z, mX * 0.55D, mY * 0.4D + 0.01D, mZ * 0.55D);
        }
    }

    @Override
    public void applyGasTurbineExhaustToLocalPlayer(World world, double nx, double ny, double nz,
            int dirX, int dirZ, int sideX, int sideZ, double maxDist, double exhaustFlowKgS, double heatRatio, boolean active) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.thePlayer.worldObj != world) return;
        net.minecraft.entity.player.EntityPlayer player = mc.thePlayer;
        if (player.isDead) return;

        double minY = ny - 2.5D;
        double maxY = ny + 2.5D;
        if (player.posY + player.height < minY || player.posY > maxY) return;

        double dist = (player.posX - nx) * dirX + (player.posZ - nz) * dirZ;
        double lat = Math.abs((player.posX - nx) * sideX + (player.posZ - nz) * sideZ);
        if (dist < -0.8D || dist > maxDist || lat > 2.5D) return;

        double effFlow = exhaustFlowKgS * com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine.computeExhaustFalloff(dist, maxDist);
        double scale = player.capabilities.isFlying ? 0.30D : 1.0D;
        com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine.applyExhaustAirflowForce(
                player, dirX, 0.0D, dirZ, effFlow, scale);
    }

    @Override
    public void applyGasTurbineIntakeToLocalPlayer(World world, double ix, double iy, double iz,
            int inOutX, int inOutZ, int dirX, int dirZ, double strength) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.thePlayer.worldObj != world) return;
        net.minecraft.entity.player.EntityPlayer player = mc.thePlayer;
        if (player.isDead) return;

        if (player.posY + player.height < iy - 2.0D || player.posY > iy + 1.2D) return;

        double distOut = (player.posX - ix) * inOutX + (player.posZ - iz) * inOutZ;
        double lat = Math.abs((player.posX - ix) * dirX + (player.posZ - iz) * dirZ);
        if (distOut < 0.0D || distOut > 2.0D || lat > 1.25D) return;

        double suck = (0.010D + 0.030D * strength) * (1.0D - 0.50D * distOut / 2.0D);
        double scale = player.capabilities.isFlying ? 0.35D : 1.0D;
        player.motionX -= inOutX * suck * scale;
        player.motionZ -= inOutZ * suck * scale;
    }

    @Override
    public boolean isLocalPlayerWithin(World world, double x, double y, double z, double maxDist) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.thePlayer.worldObj != world) return false;
        double dx = mc.thePlayer.posX - x;
        double dy = mc.thePlayer.posY - y;
        double dz = mc.thePlayer.posZ - z;
        return (dx * dx + dy * dy + dz * dz) <= (maxDist * maxDist);
    }

    @Override
    public void applyHotGasDuctPushToLocalPlayer(World world,
            double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
            double ux, double uy, double uz, double flowKgS,
            double ox, double oy, double oz, double reach) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.thePlayer.worldObj != world) return;
        net.minecraft.entity.player.EntityPlayer player = mc.thePlayer;
        if (player.isDead) return;
        if (player.posX < minX || player.posX > maxX || player.posZ < minZ || player.posZ > maxZ) return;
        if (player.posY + player.height < minY || player.posY > maxY) return;

        double effFlow = flowKgS;
        if (reach > 0.05D) {
            double dist = (player.posX - ox) * ux + (player.posY - oy) * uy + (player.posZ - oz) * uz;
            effFlow *= com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine.computeExhaustFalloff(dist, reach);
        }
        double scale = player.capabilities.isFlying ? 0.25D : 1.0D;
        com.makentmgreatagain.tileentity.TileEntityIndustrialGasTurbine.applyExhaustAirflowForce(
                player, ux, uy, uz, effFlow, scale);
    }

    @Override
    public void tickHydrothermalVentWarning(World world, int x, int y, int z, boolean playHiss) {
        com.makentmgreatagain.europa.VolcanoEruptionFX.tickVentWarning(world, x, y, z, playHiss);
    }

    @Override
    public void tickHydrothermalVentJet(World world, int x, int y, int z, int cycleTick, int jetHeight) {
        com.makentmgreatagain.europa.VolcanoEruptionFX.tickVentJet(world, x, y, z, cycleTick, jetHeight);
    }

    @Override
    public void startVolcanoPreEruption(int cx, int cy, int cz) {
        com.makentmgreatagain.europa.VolcanoEruptionFX.startPreEruption(cx, cy, cz);
    }

    @Override
    public void startVolcanoMainEruption(int cx, int cy, int cz, int[] arcs) {
        com.makentmgreatagain.europa.VolcanoEruptionFX.startMainEruption(cx, cy, cz, arcs);
    }

    @Override
    public void syncEuropaStormClient(int state, float windAngle, float intensity, float pressureKpa, int remainingTicks) {
        com.makentmgreatagain.europa.EuropaClientHandler.setStormState(state, windAngle, intensity, pressureKpa, remainingTicks);
    }

    @Override
    public void setEuropaTargetHaze(float hazeLevel) {
        com.makentmgreatagain.europa.EuropaClientHandler.setServerTargetHaze(hazeLevel);
    }

    @Override
    public void setEuropaAtmosphereState(float hazeLevel, boolean inEuropaWorld, int dimensionId) {
        com.makentmgreatagain.europa.EuropaLostMode.setClientSyncedEuropaDim(inEuropaWorld, dimensionId);
        com.makentmgreatagain.europa.EuropaClientHandler.setServerAtmosphereState(hazeLevel, inEuropaWorld, dimensionId);
    }

    @Override
    public void setEuropaAtmosphereState(float hazeLevel, boolean inEuropaWorld, int dimensionId,
            byte roomStatus, float roomO2Ratio, float roomCO2Ratio, float roomOtherRatio, byte roomHazardFlags) {
        com.makentmgreatagain.europa.EuropaLostMode.setClientSyncedEuropaDim(inEuropaWorld, dimensionId);
        com.makentmgreatagain.europa.EuropaClientHandler.setServerAtmosphereState(
                hazeLevel, inEuropaWorld, dimensionId, roomStatus, roomO2Ratio, roomCO2Ratio, roomOtherRatio, roomHazardFlags);
    }

    @Override
    public void setEuropaDetectorDetail(float pressureKpa, int roomVolume,
            float rawRatio, float smokeRatio, float steamRatio,
            int totalOtherTypes, String[] otherNames, float[] otherRatios, byte[] otherFlags) {
        com.makentmgreatagain.europa.EuropaClientHandler.setServerDetectorDetail(
                pressureKpa, roomVolume, rawRatio, smokeRatio, steamRatio,
                totalOtherTypes, otherNames, otherRatios, otherFlags);
    }

    @Override
    public boolean isLocalPlayer(net.minecraft.entity.Entity entity) {
        if(entity == null) return false;
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && mc.thePlayer != null && entity == mc.thePlayer;
    }

    @Override
    public void highlightAirScrubberRange(int dim, int coreX, int coreY, int coreZ, int dirOrdinal, long durationMs) {
        com.makentmgreatagain.europa.ScrubberRangeRenderer.highlight(dim, coreX, coreY, coreZ, dirOrdinal, durationMs);
    }

    @Override
    public void highlightAirScrubberLeaks(int dim, int coreX, int coreY, int coreZ,
            int primaryX, int primaryY, int primaryZ, int[] leakBlocks, long durationMs) {
        com.makentmgreatagain.europa.ScrubberRangeRenderer.highlightLeakBlocks(
                dim, coreX, coreY, coreZ, primaryX, primaryY, primaryZ, leakBlocks, durationMs);
    }

    @Override
    public void refreshNEIRecipes() {
        if(cpw.mods.fml.common.Loader.isModLoaded("NotEnoughItems")) {
            try {
                Class.forName("com.makentmgreatagain.compat.nei.NEIRecipeRefresher")
                        .getMethod("refreshAll")
                        .invoke(null);
            } catch(Throwable t) {
                MakeNTMGreatAgain.LOG.warn("[NEI] 刷新动态配方快照失败", t);
            }
        }
    }

    private static final int MAX_PENDING_CLIENT_TASKS = 1024;
    private static final java.util.concurrent.ConcurrentLinkedQueue<Runnable> CLIENT_MAIN_TASKS =
            new java.util.concurrent.ConcurrentLinkedQueue<Runnable>();
    private static final java.util.concurrent.atomic.AtomicInteger CLIENT_MAIN_TASK_COUNT =
            new java.util.concurrent.atomic.AtomicInteger(0);

    @Override
    public void scheduleClientTask(Runnable task) {
        if(task == null) return;
        if(CLIENT_MAIN_TASK_COUNT.incrementAndGet() > MAX_PENDING_CLIENT_TASKS) {
            CLIENT_MAIN_TASK_COUNT.decrementAndGet();
            return;
        }
        CLIENT_MAIN_TASKS.offer(task);
    }

    /** 客户端主线程任务泵（无论在游戏内还是退回主菜单，ClientTick START 均每 tick 触发）。 */
    public static final class ClientMainThreadTaskPump {
        @cpw.mods.fml.common.eventhandler.SubscribeEvent
        public void onClientTick(cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent event) {
            if(event.phase != cpw.mods.fml.common.gameevent.TickEvent.Phase.START) return;
            Runnable task;
            while((task = CLIENT_MAIN_TASKS.poll()) != null) {
                CLIENT_MAIN_TASK_COUNT.decrementAndGet();
                try {
                    task.run();
                } catch(Throwable t) {
                    MakeNTMGreatAgain.LOG.error("[ClientTaskPump] 执行客户端主线程队列任务失败", t);
                }
            }
        }
    }

    @Override
    public boolean isIntegratedServerRunning() {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
        return mc != null && mc.isIntegratedServerRunning();
    }
}
