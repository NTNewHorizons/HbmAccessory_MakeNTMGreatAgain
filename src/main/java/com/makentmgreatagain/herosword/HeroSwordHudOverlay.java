package com.makentmgreatagain.herosword;

import org.lwjgl.opengl.GL11;

import com.hbm.util.i18n.I18nUtil;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

/**
 * 英雄剑极简 HUD 反馈：
 * <ul>
 *   <li>Shift+右键切换技能时，在快捷栏上方弹出 2 秒浮字提示（零聊天刷屏、服务端 NBT 自动触发）；</li>
 *   <li>14 阶+「对撞居合突刺」长按蓄力时，在准星下方显示一条细长蓄力距离条（15m → 35m）。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class HeroSwordHudOverlay {

	private Item lastHeldItem = null;
	private int lastSelectedSkill = -1;
	private String toastText = null;
	private long toastExpireMs = 0L;

	@SubscribeEvent
	public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
		if(event.type != RenderGameOverlayEvent.ElementType.ALL) return;
		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.thePlayer == null || mc.theWorld == null) return;

		ItemStack held = mc.thePlayer.getHeldItem();
		ItemHeroSword sword = (held != null && held.getItem() instanceof ItemHeroSword)
				? (ItemHeroSword) held.getItem() : null;

		if(sword != null && sword.getAvailableSkills().length > 1) {
			int curSkill = sword.getSelectedSkill(held);
			if(this.lastHeldItem == sword && this.lastSelectedSkill != -1 && this.lastSelectedSkill != curSkill) {
				int[] skills = sword.getAvailableSkills();
				int idx = 1;
				for(int i = 0; i < skills.length; i++) {
					if(skills[i] == curSkill) {
						idx = i + 1;
						break;
					}
				}
				String name = I18nUtil.resolveKey(ItemHeroSword.getSkillShortNameKey(curSkill));
				this.toastText = I18nUtil.resolveKey("mnga.herosword.hud.switch",
						name, Integer.toString(idx), Integer.toString(skills.length));
				this.toastExpireMs = System.currentTimeMillis() + 2000L;
			}
			this.lastHeldItem = sword;
			this.lastSelectedSkill = curSkill;
		} else {
			this.lastHeldItem = null;
			this.lastSelectedSkill = -1;
		}

		ScaledResolution res = event.resolution;
		int sw = res.getScaledWidth();
		int sh = res.getScaledHeight();
		FontRenderer fr = mc.fontRenderer;

		// 1. 2 秒切技能浮字（位于快捷栏正上方）
		long nowMs = System.currentTimeMillis();
		if(this.toastText != null && nowMs < this.toastExpireMs) {
			long remain = this.toastExpireMs - nowMs;
			float alpha = remain < 400L ? (remain / 400.0F) : 1.0F;
			int aInt = Math.max(8, Math.min(255, (int) (alpha * 255.0F)));
			int color = (aInt << 24) | 0x66EEFF;
			int tw = fr.getStringWidth(this.toastText);
			GL11.glPushMatrix();
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			fr.drawStringWithShadow(this.toastText, (sw - tw) / 2, sh - 59, color);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glPopMatrix();
		} else if(this.toastText != null) {
			this.toastText = null;
		}

		// 2. 14 阶+ 对撞居合突刺长按蓄力条（准星下方极简进度条）
		if(sword != null && mc.thePlayer.isUsingItem()
				&& sword.getSelectedSkill(held) == ItemHeroSword.SKILL_IAI) {
			int used = sword.getMaxItemUseDuration(held) - mc.thePlayer.getItemInUseCount();
			float charge = Math.max(0.0F, Math.min(1.0F, used / (float) ItemHeroSword.IAI_FULL_CHARGE_TICKS));
			int dist = (int) Math.round(15.0D + 20.0D * charge);

			int barW = 54;
			int barH = 3;
			int bx = (sw - barW) / 2;
			int by = (sh / 2) + 12;
			int fillW = (int) (barW * charge);
			int barCol = (charge >= 0.99F) ? 0xFF55FFFF : 0xFFFF8833;

			Gui.drawRect(bx - 1, by - 1, bx + barW + 1, by + barH + 1, 0xAA000000);
			if(fillW > 0) {
				Gui.drawRect(bx, by, bx + fillW, by + barH, barCol);
			}
			String distStr = dist + "m";
			fr.drawStringWithShadow(distStr, (sw - fr.getStringWidth(distStr)) / 2, by + 5, barCol);
		}
	}
}
