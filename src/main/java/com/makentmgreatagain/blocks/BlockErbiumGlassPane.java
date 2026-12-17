package com.makentmgreatagain.blocks;

import com.hbm.blocks.generic.BlockNTMGlassPane;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

/**
 * 铒玻璃板：与铒玻璃共用 CT 连接纹理（glass_erbium_ct.png），
 * 相邻同平面/上下拼接的铒玻璃板（以及相邻铒玻璃）会自动去除内部接缝，呈现无缝连接窗口效果。
 */
public class BlockErbiumGlassPane extends BlockNTMGlassPane implements IBlockCT {

	/** 供所有 CT 玻璃板共用的安全渲染 ID（不触发专用服务端加载客户端渲染类）。 */
	public static final int PANE_CT_RENDER_ID = RenderingRegistry.getNextAvailableRenderId();

	@SideOnly(Side.CLIENT)
	public CTStitchReceiver rec;

	public BlockErbiumGlassPane() {
		super(0, "makentmgreatagain:glass_erbium", "makentmgreatagain:glass_erbium_pane_top", Material.glass, true);
		setStepSound(soundTypeGlass);
		setHardness(2.0F);
		// 1.7.10 中 getExplosionResistance(null) = resistance * 3 / 5，35 * 0.6 = 21.0
		setResistance(35.0F);
		setLightOpacity(0);
	}

	@Override
	public int getRenderType() {
		return PANE_CT_RENDER_ID;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		super.registerBlockIcons(reg);
		this.rec = IBlockCT.primeReceiver(reg, "makentmgreatagain:glass_erbium", this.blockIcon);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		return rec != null ? rec.fragCache : null;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block instanceof BlockErbiumGlassPane || block instanceof BlockErbiumGlass;
	}

	/** 判定目标坐标方块是否与铒玻璃板共享 CT 连接纹理（同类铒玻璃板或铒玻璃）。 */
	public static boolean isCtMatch(IBlockAccess world, int x, int y, int z) {
		Block b = world.getBlock(x, y, z);
		return b instanceof BlockErbiumGlassPane || b instanceof BlockErbiumGlass;
	}
}
