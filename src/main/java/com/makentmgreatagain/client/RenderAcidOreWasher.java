package com.makentmgreatagain.client;

import org.lwjgl.opengl.GL11;

import com.hbm.blocks.BlockDummyable;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.render.item.ItemRenderBase;
import com.hbm.render.tileentity.IItemRendererProvider;
import com.hbm.render.util.RenderDecoItem;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.tileentity.TileEntityAcidOreWasher;
import com.makentmgreatagain.tileentity.TileEntityAcidOreWasher.WasherAnimation;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.model.IModelCustom;

/**
 * 工业酸洗洗矿机 V2 TESR 渲染器：
 * <ul>
 *   <li>完整复刻 HBM 原版洗矿机流畅三段式动画：门架滑移 ({@code Slider})、液压伸缩 ({@code Hydraulics})、
 *       抓斗升降 ({@code Bucket})、双轴粉碎刀对转 ({@code BladesLeft}/{@code BladesRight}) 与侧排风扇 ({@code Fan})；</li>
 *   <li><b>实时矿块渲染</b>：抓起、平移与倾倒阶段自动在抓斗内渲染当前输入槽中的真实矿岩（如 {@code Eeloo岩石}，后续扩展任意矿石自动生效）；</li>
 *   <li><b>实时动态酸液着色与液位</b>：酸洗釜内 {@code AcidLiquid} 随输入储罐的任意流体自动着色，并随液位上下浮动。</li>
 * </ul>
 */
public class RenderAcidOreWasher extends TileEntitySpecialRenderer implements IItemRendererProvider {

	private final RenderItem itemRenderer = new RenderDecoItem(this);

	@Override
	public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float interp) {
		GL11.glPushMatrix();
		GL11.glTranslated(x + 0.5D, y, z + 0.5D);
		GL11.glEnable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_CULL_FACE);

		switch(tile.getBlockMetadata() - BlockDummyable.offset) {
		case 3: GL11.glRotatef(180, 0F, 1F, 0F); break;
		case 5: GL11.glRotatef(270, 0F, 1F, 0F); break;
		case 2: GL11.glRotatef(0, 0F, 1F, 0F); break;
		case 4: GL11.glRotatef(90, 0F, 1F, 0F); break;
		}

		TileEntityAcidOreWasher washer = (TileEntityAcidOreWasher) tile;
		IModelCustom model = AddonModels.acidOreWasherModel();

		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		bindTexture(AddonModels.acid_ore_washer_tex);
		model.renderPart("Base");

		// 1. 酸洗釜实时流体表面：按输入储罐任意流体动态着色，并随液位微微升降
		if(washer.tanks != null && washer.tanks[0] != null && washer.tanks[0].getFill() > 0) {
			FluidType ftype = washer.tanks[0].getTankType();
			if(ftype != null && ftype != Fluids.NONE) {
				int rgb = ftype.getColor();
				if(rgb == 0) rgb = 0xA8DF54;
				float r = ((rgb >> 16) & 0xFF) / 255.0F;
				float g = ((rgb >> 8) & 0xFF) / 255.0F;
				float b = (rgb & 0xFF) / 255.0F;
				float fillFrac = (float) washer.tanks[0].getFill() / (float) Math.max(1, washer.tanks[0].getMaxFill());
				// 酸洗釜全深内衬 Y=1.02..3.25，AcidLiquid 基准高度 Y=2.55 -> 随储量在 Y=1.20..2.85 间平滑升降
				double yShift = -1.35D + fillFrac * 1.65D;

				GL11.glPushMatrix();
				GL11.glTranslated(0.0D, yShift, 0.0D);
				GL11.glColor4f(r, g, b, 1.0F);
				model.renderPart("AcidLiquid");
				GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
				GL11.glPopMatrix();
			}
		}

		// 2. 门架滑车 + 两段式液压杆 + X 筋抓斗 + 实时矿块渲染
		GL11.glPushMatrix();
		double slide = washer.prevSlider + (washer.slider - washer.prevSlider) * interp;
		GL11.glTranslated(0.0D, 0.0D, slide * -3.0D);
		model.renderPart("Slider");

		GL11.glPushMatrix();
		double extend = (washer.prevBucket + (washer.bucket - washer.prevBucket) * interp) * 1.5D;
		GL11.glTranslated(0.0D, -MathHelper.clamp_double(extend - 0.25D, 0.0D, 1.25D), 0.0D);
		model.renderPart("Hydraulics");
		GL11.glTranslated(0.0D, -MathHelper.clamp_double(extend, 0.0D, 1.25D), 0.0D);
		model.renderPart("Bucket");

		// 实时渲染输入槽内的对应矿物（运行中抓起、滑行与刚抵达粉碎槽前段时清晰可见）
		ItemStack liveOre = washer.syncInputStack;
		boolean showOre = washer.processing && liveOre != null && liveOre.getItem() != null
				&& (washer.animation == WasherAnimation.LIFTING
				|| washer.animation == WasherAnimation.MOVE_SHREDDER
				|| (washer.animation == WasherAnimation.DUMPING && washer.progress < 0.72F));
		if(showOre) {
			GL11.glPushMatrix();
			GL11.glEnable(GL11.GL_LIGHTING);
			Block oreBlock = Block.getBlockFromItem(liveOre.getItem());
			boolean is3DBlock = oreBlock != null && oreBlock != Blocks.air
					&& RenderBlocks.renderItemIn3d(oreBlock.getRenderType());
			if(is3DBlock) {
				// 3D 方块（如 Eeloo岩石）：稳坐于抓斗底盘 (Y=4.1875) 内、上半截露出翻边 (Y=4.5625) 与四根吊杆之间
				GL11.glTranslated(0.0D, 4.28D, 2.0625D);
				GL11.glScaled(2.5D, 2.5D, 2.5D);
			} else {
				// 2D 物品（供后续扩展矿簇/粉矿配方）：平躺于抓斗内，与 HBM 原版洗矿机一致
				GL11.glTranslated(0.0625D, 4.3125D, 2.0625D);
				GL11.glRotatef(90F, 0F, 1F, 0F);
				GL11.glRotatef(-90F, 1F, 0F, 0F);
				GL11.glScaled(1.75D, 1.75D, 1.75D);
			}
			EntityItem dummy = new EntityItem(tile.getWorldObj(), 0.0D, 0.0D, 0.0D, liveOre.copy());
			dummy.getEntityItem().stackSize = 1;
			dummy.hoverStart = 0.0F;
			RenderItem.renderInFrame = true;
			itemRenderer.doRender(dummy, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F);
			RenderItem.renderInFrame = false;
			GL11.glPopMatrix();
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			bindTexture(AddonModels.acid_ore_washer_tex);
		}

		GL11.glPopMatrix();
		GL11.glPopMatrix();

		// 3. 双轴对转带齿粉碎刀
		double blades = washer.prevBlades + (washer.blades - washer.prevBlades) * interp;

		GL11.glPushMatrix();
		GL11.glTranslated(0.375D, 2.75D, 0.0D);
		GL11.glRotated(blades, 0.0D, 0.0D, 1.0D);
		GL11.glTranslated(-0.375D, -2.75D, 0.0D);
		model.renderPart("BladesLeft");
		GL11.glPopMatrix();

		GL11.glPushMatrix();
		GL11.glTranslated(-0.375D, 2.75D, 0.0D);
		GL11.glRotated(-blades, 0.0D, 0.0D, 1.0D);
		GL11.glTranslated(0.375D, -2.75D, 0.0D);
		model.renderPart("BladesRight");
		GL11.glPopMatrix();

		// 4. 侧排风叶轮
		double fan = washer.prevFan + (washer.fan - washer.prevFan) * interp;

		GL11.glPushMatrix();
		GL11.glTranslated(0.0D, 1.875D, -1.0D);
		GL11.glRotated(-fan, 1.0D, 0.0D, 0.0D);
		GL11.glTranslated(0.0D, -1.875D, 1.0D);
		model.renderPart("Fan");
		GL11.glPopMatrix();

		GL11.glShadeModel(GL11.GL_FLAT);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glPopMatrix();
	}

	@Override
	public Item getItemForRenderer() {
		return Item.getItemFromBlock(ModBlocks.machine_acid_ore_washer);
	}

	@Override
	public IItemRenderer getRenderer() {
		return new ItemRenderBase() {
			@Override
			public void renderInventory() {
				GL11.glTranslated(0, -3, 0);
				GL11.glScaled(3.6, 3.6, 3.6);
			}

			@Override
			public void renderCommonWithStack(ItemStack item) {
				IModelCustom model = AddonModels.acidOreWasherModel();
				GL11.glScaled(0.48, 0.48, 0.48);
				GL11.glRotatef(-90, 0F, 1F, 0F);
				GL11.glShadeModel(GL11.GL_SMOOTH);
				GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
				bindTexture(AddonModels.acid_ore_washer_tex);
				model.renderPart("Base");
				model.renderPart("Slider");
				model.renderPart("Hydraulics");
				model.renderPart("Bucket");
				model.renderPart("BladesLeft");
				model.renderPart("BladesRight");
				model.renderPart("Fan");
				GL11.glColor4f(0.68F, 0.88F, 0.34F, 1.0F);
				model.renderPart("AcidLiquid");
				GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
				GL11.glShadeModel(GL11.GL_FLAT);
			}
		};
	}
}
