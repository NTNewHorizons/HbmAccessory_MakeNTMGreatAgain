package com.makentmgreatagain.hook;

import com.makentmgreatagain.europa.EuropaLostMode;
import com.makentmgreatagain.init.ModBlocks;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * 拦截 HBM {@code ArmorEnvsuit}（M1TTY 环境套装）在欧罗巴世界或「酸腐核海水」中触发的原版水下加成：
 * <ul>
 *   <li>身处欧罗巴维度（含普通版 {@code europa_lost} 与航天版 Eeloo）时，无论浸入酸腐核海水还是普通水，
 *       一律禁止触发环境套装水下夜视、免费回氧与水下推进；</li>
 *   <li>在非欧罗巴维度中，扫描玩家完整碰撞箱（而不仅是中心单点）是否擦到「酸腐核海水」，
 *       擦到酸海同样禁止触发，普通淡水则完全放行原版逻辑。</li>
 * </ul>
 */
public final class EuropaEnvsuitHook {

	private EuropaEnvsuitHook() {}

	/**
	 * 过滤 {@code ArmorEnvsuit.onArmorTick} 内的 {@code player.isInWater()} 判定。
	 * 参数使用 {@code Object} 以兼容跨混淆（MCP / SRG / Notch）字节码调用。
	 */
	public static boolean filterWaterBonus(boolean vanillaInWater, Object playerObj) {
		if(!vanillaInWater || !(playerObj instanceof EntityPlayer)) {
			return vanillaInWater;
		}
		EntityPlayer player = (EntityPlayer) playerObj;
		World world = player.worldObj;
		if(world == null) return vanillaInWater;

		// 1. 欧罗巴世界（含普通版与航天版 Eeloo）内全面禁止环境套装水下夜视与免费回氧（无论酸海还是普通水）
		if(EuropaLostMode.isEuropaWorld(world)) {
			return false;
		}

		// 2. 其他维度：按玩家完整碰撞箱扫描是否接触酸腐核海水（修补仅查中心单点导致岸边/浅水漏网的问题）
		Block acidSea = ModBlocks.acid_nuclear_seawater;
		if(acidSea == null || player.boundingBox == null) {
			return true;
		}
		AxisAlignedBB bb = player.boundingBox;
		int minX = MathHelper.floor_double(bb.minX);
		int maxX = MathHelper.floor_double(bb.maxX);
		int minY = MathHelper.floor_double(bb.minY);
		int maxY = MathHelper.floor_double(bb.maxY);
		int minZ = MathHelper.floor_double(bb.minZ);
		int maxZ = MathHelper.floor_double(bb.maxZ);
		for(int x = minX; x <= maxX; x++) {
			for(int y = minY; y <= maxY; y++) {
				for(int z = minZ; z <= maxZ; z++) {
					if(world.getBlock(x, y, z) == acidSea) {
						return false;
					}
				}
			}
		}
		return true;
	}
}
