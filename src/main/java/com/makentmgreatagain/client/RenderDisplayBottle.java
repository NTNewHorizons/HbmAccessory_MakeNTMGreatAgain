package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.makentmgreatagain.brew.BrewData;
import com.makentmgreatagain.tileentity.TileEntityDisplayBottle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.model.IModelCustom;

/**
 * 桌面 3D 展示酒瓶 TESR：
 * <ul>
 *   <li>使用预烘焙 OBJ + VBO 模型与 HBM/MC 像素风贴图，支持 6 种经典瓶型 + 1 种统一盲盒瓶型；</li>
 *   <li>Pass 0 绘制不透明瓶体、酒液、酒标、封蜡与金属件；Pass 1 仅绘制透明玻璃瓶型的半透明玻璃外壳。</li>
 * </ul>
 */
public class RenderDisplayBottle extends TileEntitySpecialRenderer {

	/** 酒瓶等比放大至接近 1 格高（原高 <= 0.655 × 1.44 ≈ 0.94 格，视觉饱满且严格不穿模） */
	private static final float SCALE_XZ = 1.38F;
	private static final float SCALE_Y = 1.44F;

	public enum BottleStyle {
		WINE_CLASSIC(false),
		WHISKY_SQUARE(false),
		BAIJIU_PORCELAIN(true),
		CLAY_JAR(true),
		BEER_CROWN(false),
		NUCLEAR_CONTAINMENT(false),
		BLIND_WRAP(true),
		WULIANGYE_LOTUS(false),
		FENJIU_VASE(true),
		SAKE_TOKKURI(true),
		TEQUILA_AGAVE(false),
		ABSINTHE_APOTHECARY(false),
		CHAMPAGNE_FLUTE(false),
		BIG_SMOKE_MEGA(false),
		YUZUSOFT_RECT(false),
		REAGENT_BOTTLE(true),
		DRAFT_BEER_MUG(false),
		RAPID_DECAY_CAPSULE(false);

		public final boolean isOpaqueBody;

		BottleStyle(boolean isOpaqueBody) {
			this.isOpaqueBody = isOpaqueBody;
		}
	}

	@Override
	public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float interp) {
		if(!(tile instanceof TileEntityDisplayBottle)) return;
		TileEntityDisplayBottle te = (TileEntityDisplayBottle) tile;
		int count = te.getCount();
		if(count <= 0) return;

		int pass = MinecraftForgeClient.getRenderPass();

		GL11.glPushMatrix();
		GL11.glTranslated(x + 0.5D, y, z + 0.5D);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);

		if(pass == 0) {
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDepthMask(true);
			for(int i = 0; i < count; i++) {
				GL11.glPushMatrix();
				GL11.glTranslated(te.getOffsetX(i), 0.0D, te.getOffsetZ(i));
				GL11.glRotatef(-te.getYawAt(i), 0.0F, 1.0F, 0.0F);
				GL11.glScalef(SCALE_XZ, SCALE_Y, SCALE_XZ);
				renderBottleOpaque(te.getBrewDataAt(i));
				GL11.glPopMatrix();
			}
		} else {
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthMask(false);
			for(int i = 0; i < count; i++) {
				BrewData bd = te.getBrewDataAt(i);
				if(classifyBottleStyle(bd).isOpaqueBody) continue;
				GL11.glPushMatrix();
				GL11.glTranslated(te.getOffsetX(i), 0.0D, te.getOffsetZ(i));
				GL11.glRotatef(-te.getYawAt(i), 0.0F, 1.0F, 0.0F);
				GL11.glScalef(SCALE_XZ, SCALE_Y, SCALE_XZ);
				renderBottleGlass(bd);
				GL11.glPopMatrix();
			}
			GL11.glDepthMask(true);
			GL11.glDisable(GL11.GL_BLEND);
		}

		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glPopMatrix();
	}

	public static void renderSingleBottle(BrewData data) {
		renderBottleOpaque(data);
		renderBottleGlass(data);
	}

	/** 客户端按 BrewData 确定性判定瓶型（13 种独立造型，零 NBT 改动，100% 兼容旧存档）。 */
	public static BottleStyle classifyBottleStyle(BrewData data) {
		if(data == null) return BottleStyle.WINE_CLASSIC;
		if(data.blindLabel) return BottleStyle.BLIND_WRAP;

		String name = data.autoName != null ? data.autoName : "";

		// 0. 大烟哥「9号套餐」独占超大瓶身 + 纯绿围标 + 墨镜贴纸
		if("9号套餐".equals(name)) {
			return BottleStyle.BIG_SMOKE_MEGA;
		}

		// 0B. 「铀子厨特调」独占长方形截面透明玻璃瓶（一侧柚子社 logo，一侧丛雨）
		if("铀子厨特调".equals(name)) {
			return BottleStyle.YUZUSOFT_RECT;
		}

		// 0C. 「无水乙醇」独占白色实验试剂瓶（黑盖条纹螺帽 + 蓝白化学试剂标签）
		if("无水乙醇".equals(name)) {
			return BottleStyle.REAGENT_BOTTLE;
		}

		// 0D. 「快速衰变」独占粒子胶囊造型（金属端盖支架 + 绿色荧光液芯 + 乌鸦徽记标签）
		if("快速衰变".equals(name)) {
			return BottleStyle.RAPID_DECAY_CAPSULE;
		}

		// 1. 茅台系列独占（飞天/王子/迎宾/镇老酒/假茅台）：其他任何酒均不可复用此模型
		if(name.contains("茅台") || name.contains("酒精水")) {
			return BottleStyle.BAIJIU_PORCELAIN;
		}

		// 2. 五粮液独占水晶多棱瓶
		if(name.contains("五粮液")) {
			return BottleStyle.WULIANGYE_LOTUS;
		}

		// 3. 汾酒 & 石瓮蒸馏白酒 -> 青花玉壶春瓶
		if(name.contains("汾酒") || (data.routeId == BrewData.ROUTE_DISTILL && data.agingMode == BrewData.AGING_STONE)) {
			return BottleStyle.FENJIU_VASE;
		}

		// 3B. 「扎啤」独占平滑深紫玻璃瓶 + 金顶银边皇冠盖（优先于冰窖冷萃判定）
		if("扎啤".equals(name) || name.contains("扎啤")) {
			return BottleStyle.DRAFT_BEER_MUG;
		}

		// 3C. 啤酒/畅饮皇冠盖瓶（黑啤 / 真露，优先于冰窖冷萃判定）
		if(name.contains("黑啤") || name.contains("真露")) {
			return BottleStyle.BEER_CROWN;
		}

		// 4. 日本清酒 & 冰窖低温精酿 -> 德利清酒瓷瓶
		if(name.contains("日本清酒") || (data.routeId == BrewData.ROUTE_CRAFT && data.agingMode == BrewData.AGING_CRYO)) {
			return BottleStyle.SAKE_TOKKURI;
		}

		// 5. 量子香槟 / 曼巴特调 / 天然起泡酒 -> 重型香槟郁金香瓶（带铁丝蘑菇塞）
		if(name.contains("量子香槟") || name.contains("曼巴特调")
				|| data.hasCellarFlag(BrewData.CELLAR_BIT_SPARKLING)) {
			return BottleStyle.CHAMPAGNE_FLUTE;
		}

		// 6. 翡翠飞叶苦艾酒 / 野格利口酒 -> 药剂苦艾细腰瓶
		if(name.contains("翡翠飞叶苦艾") || name.contains("野格")) {
			return BottleStyle.ABSINTHE_APOTHECARY;
		}

		// 7. 龙舌兰酒 -> 龙舌兰宽木塞圆肩瓶
		if(name.contains("龙舌兰")) {
			return BottleStyle.TEQUILA_AGAVE;
		}

		// 8. 经典葡萄酒/果酒（波尔多 / 梅酒 / 百利甜）
		if(name.contains("波尔多") || name.contains("梅酒") || name.contains("百利甜")) {
			return BottleStyle.WINE_CLASSIC;
		}

		// 9. 明确归属威士忌/烈酒宽肩厚底瓶的经典名酒
		if(name.contains("威士忌") || name.contains("白兰地") || name.contains("朗姆") || name.contains("伏特加")
				|| name.contains("金酒") || name.contains("月光私酒")
				|| name.contains("烟枪重泥煤") || name.contains("野火生命之水") || name.contains("草原奶酒")) {
			return BottleStyle.WHISKY_SQUARE;
		}

		// 10. HBM 核子/工业防辐射加强瓶
		if(data.routeId == BrewData.ROUTE_NUCLEAR || data.agingMode == BrewData.AGING_LEAD
				|| data.cherenkovGlow || data.residualRad >= 1.0F || data.hazRadiation > 0.05F
				|| data.nukeCoreYield > 0 || name.contains("切尔诺贝利") || name.contains("异星暮光")
				|| name.contains("镉柳") || name.contains("废土战地圣水")) {
			return BottleStyle.NUCLEAR_CONTAINMENT;
		}

		// 11. 传统圆肚陶坛（女儿红 / 百草陶瓮 / 桂花陈酒 / 石瓮陈酿）
		if(name.contains("女儿红") || name.contains("陶瓮") || name.contains("桂花陈酒")
				|| data.agingMode == BrewData.AGING_STONE) {
			return BottleStyle.CLAY_JAR;
		}

		// 12. 药理萃取定制酒（非石瓮/非核危）-> 药剂细腰瓶
		if(data.routeId == BrewData.ROUTE_PHARMA) {
			return BottleStyle.ABSINTHE_APOTHECARY;
		}

		// 13. 啤酒/畅饮皇冠盖瓶（黑啤 / 扎啤 / 真露 / 低度低温精酿）
		if(name.contains("黑啤") || name.contains("扎啤") || name.contains("真露")
				|| (data.routeId == BrewData.ROUTE_CRAFT && data.abv <= 10.5F)) {
			return BottleStyle.BEER_CROWN;
		}

		// 14. 常规高温精馏定制烈酒（高辣度偏龙舌兰风味瓶 / 其余宽肩威士忌瓶）
		if(data.routeId == BrewData.ROUTE_DISTILL) {
			return (data.spicy >= 40) ? BottleStyle.TEQUILA_AGAVE : BottleStyle.WHISKY_SQUARE;
		}

		// 15. 其余常规低温精酿与果酒 -> 经典葡萄酒细颈瓶
		return BottleStyle.WINE_CLASSIC;
	}

	private static IModelCustom getModel(BottleStyle style) {
		switch(style) {
		case WHISKY_SQUARE:       return AddonModels.bottleWhiskyModel();
		case BAIJIU_PORCELAIN:    return AddonModels.bottleBaijiuModel();
		case CLAY_JAR:            return AddonModels.bottleClayModel();
		case BEER_CROWN:          return AddonModels.bottleBeerModel();
		case NUCLEAR_CONTAINMENT: return AddonModels.bottleNuclearModel();
		case BLIND_WRAP:          return AddonModels.bottleBlindModel();
		case WULIANGYE_LOTUS:     return AddonModels.bottleWuliangyeModel();
		case FENJIU_VASE:         return AddonModels.bottleFenjiuModel();
		case SAKE_TOKKURI:        return AddonModels.bottleSakeModel();
		case TEQUILA_AGAVE:       return AddonModels.bottleTequilaModel();
		case ABSINTHE_APOTHECARY: return AddonModels.bottleAbsintheModel();
		case CHAMPAGNE_FLUTE:     return AddonModels.bottleChampagneModel();
		case BIG_SMOKE_MEGA:      return AddonModels.bottleBigSmokeModel();
		case YUZUSOFT_RECT:       return AddonModels.bottleYuzusoftModel();
		case REAGENT_BOTTLE:      return AddonModels.bottleReagentModel();
		case DRAFT_BEER_MUG:      return AddonModels.bottleBeerMugModel();
		case RAPID_DECAY_CAPSULE: return AddonModels.bottleRapidDecayModel();
		default:                  return AddonModels.bottleWineModel();
		}
	}

	private static ResourceLocation getTexture(BottleStyle style) {
		switch(style) {
		case WHISKY_SQUARE:       return AddonModels.bottle_whisky_tex;
		case BAIJIU_PORCELAIN:    return AddonModels.bottle_baijiu_tex;
		case CLAY_JAR:            return AddonModels.bottle_clay_tex;
		case BEER_CROWN:          return AddonModels.bottle_beer_tex;
		case NUCLEAR_CONTAINMENT: return AddonModels.bottle_nuclear_tex;
		case BLIND_WRAP:          return AddonModels.bottle_blind_tex;
		case WULIANGYE_LOTUS:     return AddonModels.bottle_wuliangye_tex;
		case FENJIU_VASE:         return AddonModels.bottle_fenjiu_tex;
		case SAKE_TOKKURI:        return AddonModels.bottle_sake_tex;
		case TEQUILA_AGAVE:       return AddonModels.bottle_tequila_tex;
		case ABSINTHE_APOTHECARY: return AddonModels.bottle_absinthe_tex;
		case CHAMPAGNE_FLUTE:     return AddonModels.bottle_champagne_tex;
		case BIG_SMOKE_MEGA:      return AddonModels.bottle_big_smoke_tex;
		case YUZUSOFT_RECT:       return AddonModels.bottle_yuzusoft_tex;
		case REAGENT_BOTTLE:      return AddonModels.bottle_reagent_tex;
		case DRAFT_BEER_MUG:      return AddonModels.bottle_beer_mug_tex;
		case RAPID_DECAY_CAPSULE: return AddonModels.bottle_rapid_decay_tex;
		default:                  return AddonModels.bottle_wine_tex;
		}
	}

	/** Pass 0：绘制酒瓶全部不透明部分（不透明瓶身 / 酒液 / 酒标 / 封蜡 / 金属件 / 木塞），严格写入深度缓冲。 */
	public static void renderBottleOpaque(BrewData data) {
		BottleStyle style = classifyBottleStyle(data);
		IModelCustom model = getModel(style);
		Minecraft.getMinecraft().getTextureManager().bindTexture(getTexture(style));

		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glShadeModel(GL11.GL_SMOOTH);

		if(style == BottleStyle.BLIND_WRAP) {
			// 无标盲盒瓶：统一牛皮纸包裹 + 麻绳 + 中性木塞，绝不泄露任何酒液、辉光或评级颜色
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			model.renderPart("BodyOpaque");
			model.renderPart("Label");
			model.renderPart("Ribbon");
			model.renderPart("Cork");
			GL11.glShadeModel(GL11.GL_FLAT);
			return;
		}

		if(style.isOpaqueBody) {
			// 不透明瓷瓶 / 陶坛
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			model.renderPart("BodyOpaque");
			model.renderPart("Label");

			if(style == BottleStyle.BAIJIU_PORCELAIN) {
				String name = (data != null && data.autoName != null) ? data.autoName : "";
				boolean fakeMaotai = name.contains("假酒") || name.contains("酒精水")
						|| name.contains("飞大") || name.contains("内供");
				if(fakeMaotai) {
					GL11.glColor4f(0.58F, 0.28F, 0.24F, 1.0F);
					model.renderPart("Cork");
					GL11.glColor4f(0.62F, 0.46F, 0.42F, 1.0F);
					model.renderPart("Ribbon");
				} else {
					GL11.glColor4f(0.84F, 0.14F, 0.14F, 1.0F);
					model.renderPart("Cork");
					GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
					model.renderPart("Ribbon");
				}
			} else {
				// 陶坛 / 德利清酒：麻绳/木塞保持自然本色
				GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
				model.renderPart("Ribbon");
				model.renderPart("Cork");
			}

			applySealTint(data);
			model.renderPart("Trim");
			model.renderPart("Seal");
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			GL11.glShadeModel(GL11.GL_FLAT);
			return;
		}

		// 透明玻璃瓶型：先画内部酒液（空瓶跳过），再画外部酒标、封口与金属件
		if(data != null) {
			float r = ((data.color >> 16) & 0xFF) / 255.0F;
			float g = ((data.color >> 8) & 0xFF) / 255.0F;
			float b = (data.color & 0xFF) / 255.0F;

			if(data.cherenkovGlow) {
				float prevX = OpenGlHelper.lastBrightnessX;
				float prevY = OpenGlHelper.lastBrightnessY;
				GL11.glDisable(GL11.GL_LIGHTING);
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
				if(style == BottleStyle.RAPID_DECAY_CAPSULE) {
					// 保持纯净高饱和绿色荧光，不被额外蓝偏移冲淡
					GL11.glColor4f(Math.min(1.0F, r * 0.85F + 0.12F), Math.min(1.0F, g * 0.95F + 0.15F), Math.min(1.0F, b * 0.80F + 0.08F), 1.0F);
				} else {
					GL11.glColor4f(Math.min(1.0F, r * 0.85F + 0.15F), Math.min(1.0F, g * 0.90F + 0.20F), Math.min(1.0F, b * 0.90F + 0.25F), 1.0F);
				}
				model.renderPart("Liquid");
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
				GL11.glEnable(GL11.GL_LIGHTING);
			} else {
				GL11.glColor4f(r, g, b, 1.0F);
				model.renderPart("Liquid");
			}

			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			model.renderPart("Label");
			model.renderPart("Cork");
			if(style == BottleStyle.BIG_SMOKE_MEGA) {
				GL11.glEnable(GL11.GL_ALPHA_TEST);
				GL11.glAlphaFunc(GL11.GL_GREATER, 0.5F);
				model.renderPart("Ribbon");
				GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
			} else {
				model.renderPart("Ribbon");
			}

			applySealTint(data);
			model.renderPart("Trim");
			model.renderPart("Seal");
		} else {
			// 空瓶：仅绘制普通木塞
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			model.renderPart("Cork");
		}

		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glShadeModel(GL11.GL_FLAT);
	}

	/** Pass 1：仅绘制透明玻璃瓶型的半透明玻璃外壳，彻底杜绝穿模/被邻格木板覆盖截断。 */
	public static void renderBottleGlass(BrewData data) {
		BottleStyle style = classifyBottleStyle(data);
		if(style.isOpaqueBody) return;

		IModelCustom model = getModel(style);
		Minecraft.getMinecraft().getTextureManager().bindTexture(getTexture(style));

		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		applyGlassTint(data, style);
		model.renderPart("Glass");
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glShadeModel(GL11.GL_FLAT);
	}

	/** 兼容无参调用的重载。 */
	public static void renderBottleGlass() {
		renderBottleGlass(null);
	}

	private static void applySealTint(BrewData data) {
		if(data == null) {
			GL11.glColor4f(0.75F, 0.65F, 0.45F, 1.0F);
			return;
		}
		float sr = ((data.sealColor >> 16) & 0xFF) / 255.0F;
		float sg = ((data.sealColor >> 8) & 0xFF) / 255.0F;
		float sb = (data.sealColor & 0xFF) / 255.0F;
		GL11.glColor4f(sr, sg, sb, 1.0F);
	}

	private static void applyGlassTint(BrewData data, BottleStyle style) {
		if(data == null) {
			GL11.glColor4f(0.88F, 0.94F, 0.96F, 0.32F);
			return;
		}
		String name = data.autoName != null ? data.autoName : "";
		// 翠绿玻璃（红酒 / 苦艾 / 真露 / 梅酒 / 常规起泡酒）
		if(name.contains("波尔多") || name.contains("翡翠飞叶苦艾") || name.contains("真露") || name.contains("梅酒")
				|| (style == BottleStyle.CHAMPAGNE_FLUTE && !name.contains("量子香槟") && !name.contains("曼巴"))) {
			GL11.glColor4f(0.42F, 0.78F, 0.48F, 0.42F);
			return;
		}
		// 琥珀棕玻璃（黑啤 / 黑朗姆 / 野格 / 重泥煤 / 深色啤酒 / 药理萃取）
		if(name.contains("黑啤") || name.contains("黑朗姆") || name.contains("野格") || name.contains("重泥煤")
				|| (style == BottleStyle.BEER_CROWN && isDarkColor(data.color))
				|| (style == BottleStyle.ABSINTHE_APOTHECARY && !name.contains("苦艾"))) {
			GL11.glColor4f(0.68F, 0.44F, 0.20F, 0.44F);
			return;
		}
		// 硼硅冷青玻璃（核子收容瓶 / 量子香槟 / 伏特加 / 月光私酒）
		if(style == BottleStyle.NUCLEAR_CONTAINMENT || name.contains("量子香槟")
				|| name.contains("伏特加") || name.contains("月光私酒")) {
			GL11.glColor4f(0.76F, 0.91F, 0.97F, 0.36F);
			return;
		}
		// 大烟哥「9号套餐」清透玻璃外壳，清晰透出可乐棕黑酒液、纯绿围标与墨镜贴纸
		if(style == BottleStyle.BIG_SMOKE_MEGA) {
			GL11.glColor4f(0.90F, 0.94F, 0.96F, 0.30F);
			return;
		}
		// 铀子厨特调方形清透玻璃外壳，清晰透出浅绿酒液、丛雨与柚子社标志
		if(style == BottleStyle.YUZUSOFT_RECT) {
			GL11.glColor4f(0.90F, 0.96F, 0.92F, 0.28F);
			return;
		}
		// 「快速衰变」粒子胶囊清透微绿硼硅收容玻璃外壳
		if(style == BottleStyle.RAPID_DECAY_CAPSULE) {
			GL11.glColor4f(0.78F, 1.0F, 0.82F, 0.30F);
			return;
		}
		// 扎啤：平滑深紫透明玻璃瓶（贴图自带深紫渐变与淡紫高光，避免二次压暗）+ 金顶银边皇冠盖
		if(style == BottleStyle.DRAFT_BEER_MUG) {
			GL11.glColor4f(1.0F, 0.94F, 1.0F, 0.56F);
			return;
		}
		// 五粮液水晶玻璃 / 龙舌兰透明玻璃 / 常规透明玻璃
		if(style == BottleStyle.WULIANGYE_LOTUS) {
			GL11.glColor4f(0.92F, 0.96F, 0.99F, 0.28F);
			return;
		}
		GL11.glColor4f(0.88F, 0.94F, 0.96F, 0.32F);
	}

	private static boolean isDarkColor(int rgb) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		return (r * 299 + g * 587 + b * 114) < 110000;
	}
}
