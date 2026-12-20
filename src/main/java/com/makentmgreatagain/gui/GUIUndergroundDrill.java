package com.makentmgreatagain.gui;

import org.lwjgl.opengl.GL11;

import com.hbm.inventory.gui.GuiInfoContainer;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.container.ContainerUndergroundDrill;
import com.makentmgreatagain.tileentity.TileEntityUndergroundDrill;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * 地下开采钻界面（完整复刻 HBM 原版 GUIMachineOilWell，使用独立附属贴图 gui_underground_drill.png）。
 */
public class GUIUndergroundDrill extends GuiInfoContainer {

	private static final ResourceLocation texture = new ResourceLocation(
			MakeNTMGreatAgain.MODID, "textures/gui/gui_underground_drill.png");
	private final TileEntityUndergroundDrill drill;

	public GUIUndergroundDrill(InventoryPlayer invPlayer, TileEntityUndergroundDrill te) {
		super(new ContainerUndergroundDrill(invPlayer, te));
		this.drill = te;

		this.xSize = 184;
		this.ySize = 190;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float f) {
		super.drawScreen(mouseX, mouseY, f);

		drill.tanks[0].renderTankInfo(this, mouseX, mouseY, guiLeft + 76, guiTop + 74 - 52, 16, 52);
		drill.tanks[1].renderTankInfo(this, mouseX, mouseY, guiLeft + 112, guiTop + 74 - 52, 16, 52);

		if(drill.tanks.length >= 3) {
			drill.tanks[2].renderTankInfo(this, mouseX, mouseY, guiLeft + 54, guiTop + 45, 6, 32);
		}

		String[] upgradeText = new String[5];
		upgradeText[0] = I18nUtil.resolveKey("desc.gui.upgrade");
		upgradeText[1] = I18nUtil.resolveKey("desc.gui.upgrade.speed");
		upgradeText[2] = I18nUtil.resolveKey("desc.gui.upgrade.power");
		upgradeText[3] = I18nUtil.resolveKey("desc.gui.upgrade.afterburner");
		upgradeText[4] = I18nUtil.resolveKey("desc.gui.upgrade.overdrive");
		this.drawCustomInfoStat(mouseX, mouseY, guiLeft + 160, guiTop + 21, 8, 8, mouseX, mouseY, upgradeText);

		this.drawElectricityInfo(this, mouseX, mouseY, guiLeft + 8, guiTop + 22, 16, 34, drill.power, drill.getMaxPower());
	}

	@Override
	protected void drawGuiContainerForegroundLayer(int i, int j) {
		String name = this.drill.hasCustomInventoryName() ? this.drill.getInventoryName() : I18n.format(this.drill.getInventoryName());

		this.fontRendererObj.drawString(name, 126 - this.fontRendererObj.getStringWidth(name) / 2, 10, 4210752);
		this.fontRendererObj.drawString(I18n.format("container.inventory"), 12, this.ySize - 96 + 2, 4210752);
	}

	@Override
	protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
		drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);

		int powerBar = (int) (drill.getPower() * 34 / drill.getMaxPower());
		drawTexturedModalRect(guiLeft + 8, guiTop + 56 - powerBar, 184, 34 - powerBar, 16, powerBar);

		int k = drill.indicator;
		if(k != 0) {
			drawTexturedModalRect(guiLeft + 50, guiTop + 19, 184 + (k - 1) * 14, 34, 14, 14);
		}

		if(drill.tanks.length < 3) {
			drawTexturedModalRect(guiLeft + 48, guiTop + 44, 200, 0, 18, 34);
		}

		drill.tanks[0].renderTank(guiLeft + 76, guiTop + 74, this.zLevel, 16, 52);
		drill.tanks[1].renderTank(guiLeft + 112, guiTop + 74, this.zLevel, 16, 52);

		if(drill.tanks.length > 2) {
			drill.tanks[2].renderTank(guiLeft + 54, guiTop + 77, this.zLevel, 6, 32);
		}

		this.drawInfoPanel(guiLeft + 160, guiTop + 21, 8, 8, 8);
	}
}
