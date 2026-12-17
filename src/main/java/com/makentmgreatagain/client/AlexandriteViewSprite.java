package com.makentmgreatagain.client;

import com.hbm.render.block.ct.CTStitchReceiver;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.IIcon;

/**
 * 轻量级 32 帧循环多向色精灵（全图集仅 1 组 2 张：16×16 主面 + 32×32 CT 拼接，与原版 1 格水相同带宽）：
 * <ul>
 *   <li>根据玩家视角偏航/俯仰与昼夜光照偏移计算 32 帧循环色相目标；</li>
 *   <li>采用逐 tick 最多步进 ±1 帧的最短环形路径缓动（20 FPS 丝滑过渡，无跳变）；</li>
 *   <li>静止不动抵达目标帧后零 GPU 上传。</li>
 * </ul>
 */
@SideOnly(Side.CLIENT)
public class AlexandriteViewSprite extends TextureAtlasSprite {

	private int currentFrame = -1;

	public AlexandriteViewSprite(String iconName) {
		super(iconName);
	}

	@Override
	public void updateAnimation() {
		if(this.framesTextureData == null || this.framesTextureData.isEmpty()) return;
		int count = this.framesTextureData.size();
		if(count <= 1) return;

		Minecraft mc = Minecraft.getMinecraft();
		if(mc == null || mc.theWorld == null) return;
		EntityLivingBase view = mc.renderViewEntity != null ? mc.renderViewEntity : mc.thePlayer;
		if(view == null) return;

		// 视角旋转 + 昼夜偏移（白天偏翠绿/孔雀青，夜晚偏蓝紫/红宝石）
		double angleCycle = (view.rotationYaw * 0.65D + view.rotationPitch * 0.85D) / 360.0D;
		double nightShift = (mc.theWorld.skylightSubtracted / 11.0D) * 0.45D;
		double phase = angleCycle + nightShift;
		phase = phase - Math.floor(phase);
		int target = (int) Math.floor(phase * count);
		if(target >= count) target = 0;

		int next;
		if(this.currentFrame < 0) {
			next = target;
		} else if(this.currentFrame == target) {
			return;
		} else {
			// 32 帧环形最短路径每次步进 1 帧，彻底消除跨帧跳变
			int diff = (target - this.currentFrame + count) % count;
			if(diff <= count / 2) {
				next = (this.currentFrame + 1) % count;
			} else {
				next = (this.currentFrame - 1 + count) % count;
			}
		}

		this.currentFrame = next;
		this.frameCounter = next;
		TextureUtil.uploadTextureMipmap(
				(int[][]) this.framesTextureData.get(this.frameCounter),
				this.width, this.height, this.originX, this.originY, false, false);
	}

	public static IIcon registerViewSprite(IIconRegister reg, String name) {
		if(reg instanceof TextureMap) {
			TextureMap map = (TextureMap) reg;
			AlexandriteViewSprite sprite = new AlexandriteViewSprite(name);
			if(map.setTextureEntry(name, sprite)) {
				return sprite;
			}
			return map.registerIcon(name);
		}
		return reg.registerIcon(name);
	}

	public static CTStitchReceiver primeViewReceiver(IIconRegister reg, String baseName, IIcon fullIcon) {
		IIcon ctIcon = registerViewSprite(reg, baseName + "_ct");
		return new CTStitchReceiver(fullIcon, ctIcon);
	}
}
