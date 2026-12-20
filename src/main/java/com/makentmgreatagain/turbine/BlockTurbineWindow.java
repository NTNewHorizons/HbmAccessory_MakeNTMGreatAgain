package com.makentmgreatagain.turbine;

import java.util.List;

import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.blocks.generic.BlockNTMGlassCT;
import com.hbm.render.block.ISBRHUniversal;
import com.hbm.render.block.ct.CTContext;
import com.hbm.render.block.ct.RenderBlocksCT;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;

/**
 * 模块化蒸汽涡轮防爆观察窗（HBM 原生 CT 无缝拼接，高防爆 120.0F，透视内部 3D 旋转叶片）。
 */
public class BlockTurbineWindow extends BlockNTMGlassCT implements ISBRHUniversal, ILookOverlay, ITooltipProvider {

	public BlockTurbineWindow() {
		super(0, "makentmgreatagain:mturbine_window", Material.glass);
		setBlockName("mturbine_window");
		setStepSound(soundTypeGlass);
		setHardness(10.0F);
		setResistance(120.0F);
		setLightOpacity(0);
		setHarvestLevel("pickaxe", 2);
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
	}

	@Override
	public int getRenderType() {
		return ISBRHUniversal.renderID;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void renderInventoryBlock(Block block, int meta, int modelId, Object renderBlocks) {
		RenderBlocksCT.instance.renderBlockAsItem(block, meta, 1F);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId, Object renderBlocks) {
		// 成型后直接返回 false，避免 pass 1 产生 0 顶点触发 PriorityQueue(0) 崩溃
		if(TileEntityModularTurbineCore.findClientCoreForRender(world, x, y, z) != null) {
			return false;
		}
		RenderBlocksCT rbct = RenderBlocksCT.instance;
		rbct.prepWorld(world);
		CTContext.loadContext(world, x, y, z, block);
		boolean rendered = rbct.renderStandardBlock(block, x, y, z);
		CTContext.dropContext();
		return rendered;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int getRenderBlockPass() {
		return 1; // 半透明层，确保透过玻璃清晰渲染内部 TESR 旋转叶片
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
		int ox = x - net.minecraft.util.Facing.offsetsXForSide[side];
		int oy = y - net.minecraft.util.Facing.offsetsYForSide[side];
		int oz = z - net.minecraft.util.Facing.offsetsZForSide[side];
		if(TileEntityModularTurbineCore.findClientCoreForRender(world, ox, oy, oz) != null) {
			return false;
		}
		return super.shouldSideBeRendered(world, x, y, z, side);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void printHook(Pre event, World world, int x, int y, int z) {
		TileEntityModularTurbineCore core = TileEntityModularTurbineCore.findClientCoreContaining(world, x, y, z);
		if(core == null) return;
		ILookOverlay.printGeneric(event, I18nUtil.resolveKey("mnga.mturbine.name"), 0xffff00, 0x404000, core.buildHudLines());
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(net.minecraft.util.EnumChatFormatting.AQUA + I18nUtil.resolveKey("tile.mturbine_window.desc"));
	}
}
