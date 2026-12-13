package com.makentmgreatagain.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;

/**
 * 物品栏静态 3D 机器图标离屏缓存（128×128 FBO 烘焙 → 单张 2D 四边形绘制）。
 *
 * <p>创造模式「机器」标签页第一页同时展示约 25 台大型多方块 3D 模型，若每帧都以原样
 * 3D VBO 实时渲染，总计需要提交 25 万+ 三角面与 170+ 次贴图切换，极易在切换页签时
 * 造成 GPU 指令队列阻塞与 2~4 秒卡顿。</p>
 *
 * <p>本工具仅对 {@link IItemRenderer.ItemRenderType#INVENTORY} 生效：首次渲染（或进服后
 * 每帧静默预烘 1 个）时利用共享 128×128 带深度缓冲的 {@link Framebuffer} 将该机器的精确
 * 3D 预览烘焙为一张 64KB 小纹理，此后所有 GUI/创造栏/NEI 中的绘制均退化为 1 个四边形（2 个三角面）；
 * 世界内实体、掉落物及手持第一/第三人称仍 100% 走原版 3D VBO 模型，F3+T 重载资源自动刷新缓存。</p>
 */
@SideOnly(Side.CLIENT)
public final class InventoryIconCache implements IResourceManagerReloadListener {

	private static final int ICON_SIZE = 128;
	private static final int GL_FRAMEBUFFER_BINDING = 0x8CA6;

	private static final List<CachedEntry> ALL_WRAPPED = new ArrayList<CachedEntry>();
	private static int prewarmCursor = 0;
	private static Framebuffer scratchFbo = null;
	private static boolean fboBroken = false;
	private static boolean hooksRegistered = false;

	private InventoryIconCache() { }

	/** 注册 Tick 静默预烘与资源重载监听（幂等，在 ClientProxy.init 调用）。 */
	public static void registerHooks() {
		if(hooksRegistered) return;
		hooksRegistered = true;
		InventoryIconCache listener = new InventoryIconCache();
		FMLCommonHandler.instance().bus().register(listener);
		FastObjModel.registerReloadListener(listener);
	}

	/** 包装一个静态 3D 机器物品渲染器，使其 INVENTORY 视图走 128×128 离屏纹理缓存。 */
	public static IItemRenderer wrap(IItemRenderer delegate, ItemStack sampleStack) {
		if(delegate == null) return null;
		CachedEntry entry = new CachedEntry(delegate, sampleStack);
		ALL_WRAPPED.add(entry);
		return entry;
	}

	@Override
	public void onResourceManagerReload(IResourceManager manager) {
		invalidateAll();
	}

	public static void invalidateAll() {
		for(int i = 0; i < ALL_WRAPPED.size(); i++) {
			ALL_WRAPPED.get(i).clearTextures();
		}
		prewarmCursor = 0;
		if(scratchFbo != null) {
			try { scratchFbo.deleteFramebuffer(); } catch(Throwable ignored) { }
			scratchFbo = null;
		}
	}

	/**
	 * 进入世界后，在玩家未打开机器栏前的普通帧起始阶段每帧静默预烘 1 台机器图标，
	 * 将首次切入机器栏的冷加载彻底平摊掉，做到「首次点开也零卡顿」。
	 */
	@SubscribeEvent
	public void onRenderTick(TickEvent.RenderTickEvent event) {
		if(event.phase != TickEvent.Phase.END) return;
		if(fboBroken || prewarmCursor >= ALL_WRAPPED.size()) return;
		if(!OpenGlHelper.isFramebufferEnabled()) {
			fboBroken = true;
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.theWorld == null || mc.currentScreen != null) return;
		if(!ensureDispatcherTextureManager(mc)) return;

		while(prewarmCursor < ALL_WRAPPED.size()) {
			CachedEntry entry = ALL_WRAPPED.get(prewarmCursor++);
			if(entry.sampleStack == null) continue;
			int dmg = entry.sampleStack.getItemDamage();
			if(entry.cachedTexByMeta.containsKey(Integer.valueOf(dmg))) continue;
			entry.ensureBaked(entry.sampleStack);
			break;
		}
	}

	/**
	 * 保证 {@link TileEntityRendererDispatcher#field_147553_e} 在离屏烘焙前非空：
	 * 玩家刚进世界尚未跑过 {@code RenderGlobal.renderEntities} 或刚 F3+T 重载时，该字段可能为 {@code null}，
	 * 会导致依赖 {@code TESR.bindTexture()} 的首台机器（如集成式换热加热器）静音跳过绑图而被永久烘成纯白模型。
	 */
	private static boolean ensureDispatcherTextureManager(Minecraft mc) {
		if(mc == null || mc.getTextureManager() == null) return false;
		if(TileEntityRendererDispatcher.instance.field_147553_e == null) {
			TileEntityRendererDispatcher.instance.field_147553_e = mc.getTextureManager();
		}
		return TileEntityRendererDispatcher.instance.field_147553_e != null;
	}

	private static Framebuffer getScratchFbo() {
		if(fboBroken || !OpenGlHelper.isFramebufferEnabled()) return null;
		if(scratchFbo == null) {
			try {
				scratchFbo = new Framebuffer(ICON_SIZE, ICON_SIZE, true);
				scratchFbo.setFramebufferFilter(GL11.GL_LINEAR);
			} catch(Throwable t) {
				fboBroken = true;
				MakeNTMGreatAgain.LOG.warn("[IconCache] 离屏 FBO 初始化失败，回退直绘模式", t);
				return null;
			}
		}
		return scratchFbo;
	}

	private static int bakeIcon(IItemRenderer delegate, ItemStack item, Object... data) {
		Framebuffer fbo = getScratchFbo();
		if(fbo == null) return 0;

		Minecraft mc = Minecraft.getMinecraft();
		if(!ensureDispatcherTextureManager(mc)) return 0;
		int prevFbo = 0;
		try {
			prevFbo = GL11.glGetInteger(GL_FRAMEBUFFER_BINDING);
		} catch(Throwable ignored) { }
		float prevBx = OpenGlHelper.lastBrightnessX;
		float prevBy = OpenGlHelper.lastBrightnessY;

		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
		GL11.glMatrixMode(GL11.GL_PROJECTION);
		GL11.glPushMatrix();
		GL11.glLoadIdentity();
		// 与 MC EntityRenderer.setupOverlayRendering() 完全一致的投影与 Z 偏移
		GL11.glOrtho(0.0D, 16.0D, 16.0D, 0.0D, 1000.0D, 3000.0D);
		GL11.glMatrixMode(GL11.GL_MODELVIEW);
		GL11.glPushMatrix();
		GL11.glLoadIdentity();
		GL11.glTranslated(0.0D, 0.0D, -2000.0D);

		int bakedTexId = 0;
		try {
			fbo.bindFramebuffer(true);
			GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
			GL11.glClearDepth(1.0D);
			GL11.glDepthMask(true);
			GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);

			// 隔离 3D 世界帧可能残留的雾效与光照贴图状态，精确复现 GuiContainer 的物品栏光照环境
			GL11.glDisable(GL11.GL_FOG);
			OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);

			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthFunc(GL11.GL_LEQUAL);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			GL11.glAlphaFunc(GL11.GL_GREATER, 0.01F);
			// 烘焙期启用预乘 Alpha 输出，兼顾半透明部件(玻璃/晶体)与抗锯齿边缘，不发黑不发暗
			GL11.glEnable(GL11.GL_BLEND);
			OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
			// 关键修复：启用法线缩放补偿与归一化，否则 ItemRenderBase 的非单位缩放会导致光照法线缩短、机器整体发暗
			GL11.glEnable(GL12.GL_RESCALE_NORMAL);
			GL11.glEnable(GL11.GL_NORMALIZE);
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

			RenderHelper.enableGUIStandardItemLighting();

			// 关键修复：若底层渲染器依赖 Forge 的 INVENTORY_BLOCK 等轴变换（如原子/流体投送探头、中继节点），
			// 在烘焙期主动补全与 ForgeHooksClient.renderInventoryItem 完全一致的 3D 方块变换
			boolean useBlockHelper = delegate.shouldUseRenderHelper(
					IItemRenderer.ItemRenderType.INVENTORY, item, IItemRenderer.ItemRendererHelper.INVENTORY_BLOCK);
			if(useBlockHelper) {
				GL11.glPushMatrix();
				GL11.glTranslatef(-2.0F, 3.0F, -3.0F);
				GL11.glScalef(10.0F, 10.0F, 10.0F);
				GL11.glTranslatef(1.0F, 0.5F, 1.0F);
				GL11.glScalef(1.0F, 1.0F, -1.0F);
				GL11.glRotatef(210.0F, 1.0F, 0.0F, 0.0F);
				GL11.glRotatef(45.0F, 0.0F, 1.0F, 0.0F);
				GL11.glRotatef(-90.0F, 0.0F, 1.0F, 0.0F);
			}

			delegate.renderItem(IItemRenderer.ItemRenderType.INVENTORY, item, data);

			if(useBlockHelper) {
				GL11.glPopMatrix();
			}

			// 直接在 GPU 侧将 FBO 颜色缓冲拷贝到独立的 128×128 纹理（零 CPU 回读）
			OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
			bakedTexId = GL11.glGenTextures();
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, bakedTexId);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
			GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 0, 0, ICON_SIZE, ICON_SIZE, 0);
		} catch(Throwable t) {
			if(bakedTexId > 0) {
				GL11.glDeleteTextures(bakedTexId);
				bakedTexId = 0;
			}
			fboBroken = true;
			MakeNTMGreatAgain.LOG.warn("[IconCache] 图标烘焙异常，回退直绘模式", t);
		} finally {
			restoreFramebuffer(fbo, mc, prevFbo);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevBx, prevBy);
			OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
			GL11.glMatrixMode(GL11.GL_MODELVIEW);
			GL11.glPopMatrix();
			GL11.glMatrixMode(GL11.GL_PROJECTION);
			GL11.glPopMatrix();
			GL11.glMatrixMode(GL11.GL_MODELVIEW);
			GL11.glPopAttrib();
		}

		return bakedTexId;
	}

	private static void restoreFramebuffer(Framebuffer scratch, Minecraft mc, int prevFbo) {
		if(mc != null && mc.getFramebuffer() != null && prevFbo == mc.getFramebuffer().framebufferObject) {
			mc.getFramebuffer().bindFramebuffer(false);
			return;
		}
		if(prevFbo == 0) {
			scratch.unbindFramebuffer();
			return;
		}
		try {
			if(GLContext.getCapabilities().OpenGL30) {
				GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevFbo);
				return;
			}
			if(GLContext.getCapabilities().GL_EXT_framebuffer_object) {
				EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, prevFbo);
				return;
			}
			if(GLContext.getCapabilities().GL_ARB_framebuffer_object) {
				ARBFramebufferObject.glBindFramebuffer(ARBFramebufferObject.GL_FRAMEBUFFER, prevFbo);
				return;
			}
		} catch(Throwable ignored) { }
		if(mc != null && mc.getFramebuffer() != null) {
			mc.getFramebuffer().bindFramebuffer(false);
		} else {
			scratch.unbindFramebuffer();
		}
	}

	private static void drawCachedQuad(int texId) {
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		// 关键修复：关闭深度写入，防止 2D 图标的透明区域向 GUI 深度缓冲写入前景值从而裁切后续槽位与标题文字
		GL11.glDepthMask(false);
		OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_BLEND);
		OpenGlHelper.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);

		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		tess.addVertexWithUV(0.0D, 16.0D, 0.0D, 0.0D, 0.0D);
		tess.addVertexWithUV(16.0D, 16.0D, 0.0D, 1.0D, 0.0D);
		tess.addVertexWithUV(16.0D, 0.0D, 0.0D, 1.0D, 1.0D);
		tess.addVertexWithUV(0.0D, 0.0D, 0.0D, 0.0D, 1.0D);
		tess.draw();

		GL11.glPopAttrib();
		GL11.glPopMatrix();
	}

	private static final class CachedEntry implements IItemRenderer {
		private final IItemRenderer delegate;
		private final ItemStack sampleStack;
		private final Map<Integer, Integer> cachedTexByMeta = new HashMap<Integer, Integer>();

		CachedEntry(IItemRenderer delegate, ItemStack sampleStack) {
			this.delegate = delegate;
			this.sampleStack = sampleStack;
		}

		void clearTextures() {
			for(Integer tex : cachedTexByMeta.values()) {
				if(tex != null && tex.intValue() > 0) {
					GL11.glDeleteTextures(tex.intValue());
				}
			}
			cachedTexByMeta.clear();
		}

		int ensureBaked(ItemStack stack, Object... data) {
			int key = stack != null ? stack.getItemDamage() : 0;
			Integer existing = cachedTexByMeta.get(Integer.valueOf(key));
			if(existing != null) return existing.intValue();
			int texId = bakeIcon(delegate, stack, data);
			if(texId > 0) {
				cachedTexByMeta.put(Integer.valueOf(key), Integer.valueOf(texId));
			}
			return texId;
		}

		@Override
		public boolean handleRenderType(ItemStack item, ItemRenderType type) {
			return delegate.handleRenderType(item, type);
		}

		@Override
		public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
			// 缓存生效时 INVENTORY 视图输出的是 2D 平面贴图四边形，禁止 Forge 外层套用 10× 3D 等轴旋转矩阵
			// （否则 16×16 四边形会被拉成 160×160 斜切巨墙，裁切整个创造栏后续物品与文字）
			if(type == ItemRenderType.INVENTORY && !fboBroken && OpenGlHelper.isFramebufferEnabled()) {
				return false;
			}
			return delegate.shouldUseRenderHelper(type, item, helper);
		}

		@Override
		public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
			if(type == ItemRenderType.INVENTORY && !fboBroken && OpenGlHelper.isFramebufferEnabled()) {
				int texId = ensureBaked(item, data);
				if(texId > 0) {
					drawCachedQuad(texId);
					return;
				}
			}
			delegate.renderItem(type, item, data);
		}
	}
}
