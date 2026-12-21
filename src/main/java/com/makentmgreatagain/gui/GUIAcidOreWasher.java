package com.makentmgreatagain.gui;

import org.lwjgl.opengl.GL11;

import com.hbm.inventory.gui.GuiInfoContainer;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.container.ContainerAcidOreWasher;
import com.makentmgreatagain.tileentity.TileEntityAcidOreWasher;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.ResourceLocation;

/**
 * 工业酸洗洗矿机 GUI：直接复用 HBM 原版 {@code gui_ore_slopper.png} 贴图与布局，
 * 保证与 HBM 界面风格 100% 统一。
 */
public class GUIAcidOreWasher extends GuiInfoContainer {

	private static final ResourceLocation TEXTURE =
			new ResourceLocation(MakeNTMGreatAgain.MODID, "textures/gui/gui_ore_slopper.png");
	private final TileEntityAcidOreWasher washer;

	public GUIAcidOreWasher(InventoryPlayer player, TileEntityAcidOreWasher washer) {
		super(new ContainerAcidOreWasher(player, washer));
		this.washer = washer;
		this.xSize = 176;
		this.ySize = 204;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float f) {
		super.drawScreen(mouseX, mouseY, f);

		washer.tanks[0].renderTankInfo(this, mouseX, mouseY, guiLeft + 26, guiTop + 18, 16, 52);
		washer.tanks[1].renderTankInfo(this, mouseX, mouseY, guiLeft + 116, guiTop + 18, 16, 52);
		this.drawElectricityInfo(this, mouseX, mouseY, guiLeft + 8, guiTop + 18, 16, 52, washer.power, TileEntityAcidOreWasher.maxPower);
	}

	@Override
	protected void drawGuiContainerForegroundLayer(int i, int j) {
		String name = this.washer.hasCustomInventoryName() ? this.washer.getInventoryName() : I18n.format(this.washer.getInventoryName());
		this.fontRendererObj.drawString(name, this.xSize / 2 - this.fontRendererObj.getStringWidth(name) / 2 - 9, 6, 4210752);
		this.fontRendererObj.drawString(I18n.format("container.inventory"), 8, this.ySize - 96 + 2, 4210752);
	}

	@Override
	protected void drawGuiContainerBackgroundLayer(float interp, int x, int y) {
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);
		drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);

		int prog = (int) (Math.min(1.0F, washer.progress) * 35);
		drawTexturedModalRect(guiLeft + 62, guiTop + 52 - prog, 176, 34 - prog, 34, prog);

		int pwr = (int) (washer.power * 52L / TileEntityAcidOreWasher.maxPower);
		drawTexturedModalRect(guiLeft + 8, guiTop + 70 - pwr, 176, 86 - pwr, 16, pwr);

		if(washer.power >= washer.consumption) {
			drawTexturedModalRect(guiLeft + 12, guiTop + 4, 202, 34, 9, 12);
		}

		washer.tanks[0].renderTank(guiLeft + 26, guiTop + 70, this.zLevel, 16, 52);
		washer.tanks[1].renderTank(guiLeft + 116, guiTop + 70, this.zLevel, 16, 52);
	}
}
