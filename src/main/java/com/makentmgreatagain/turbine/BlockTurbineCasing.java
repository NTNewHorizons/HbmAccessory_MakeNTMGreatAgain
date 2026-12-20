package com.makentmgreatagain.turbine;

import java.util.List;

import com.hbm.blocks.ILookOverlay;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.render.block.ISBRHUniversal;
import com.hbm.render.block.ct.CTContext;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.hbm.render.block.ct.RenderBlocksCT;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;

/**
 * 模块化蒸汽涡轮外壳（metadata 0 = 钢机壳 / 1 = 高速钢机壳 / 2 = 锆钛合金机壳）。
 *
 * <p>采用 HBM 原生 CT 无缝拼接（水平加强筋 + 螺栓法兰，非装饰钢 X 纹），
 * 并在涡轮成型后自动切换为强化冷钢成型纹理。</p>
 */
public class BlockTurbineCasing extends Block implements IBlockCT, ISBRHUniversal, ILookOverlay, ITooltipProvider {

	public static final String[] NAMES = { "steel", "durasteel", "zircaloy_ti" };

	public static class ItemBlockCasing extends ItemBlockTurbineMeta {
		public ItemBlockCasing(Block block) { super(block, NAMES); }
	}

	@SideOnly(Side.CLIENT) private IIcon[] iconsNormal;
	@SideOnly(Side.CLIENT) private IIcon[] iconsFormed;
	@SideOnly(Side.CLIENT) public CTStitchReceiver[] recNormal;
	@SideOnly(Side.CLIENT) public CTStitchReceiver[] recFormed;

	public BlockTurbineCasing() {
		super(Material.iron);
		setBlockName("mturbine_casing");
		setHardness(5.5F);
		setResistance(18.0F);
		setStepSound(soundTypeMetal);
		setHarvestLevel("pickaxe", 2);
		setLightOpacity(0);
		setCreativeTab(ModCreativeTabs.TAB_MACHINES);
	}

	@Override
	public boolean isOpaqueCube() {
		return false;
	}

	@Override
	public boolean renderAsNormalBlock() {
		return false;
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
	public int damageDropped(int meta) {
		return (meta >= 0 && meta < NAMES.length) ? meta : 0;
	}

	@Override
	public float getExplosionResistance(net.minecraft.entity.Entity exploder, World world, int x, int y, int z,
			double explosionX, double explosionY, double explosionZ) {
		int meta = world.getBlockMetadata(x, y, z);
		if(meta == 1) return 45.0F;
		if(meta == 2) return 30.0F;
		return 18.0F;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void getSubBlocks(Item item, CreativeTabs tab, List list) {
		for(int i = 0; i < NAMES.length; i++) {
			list.add(new ItemStack(item, 1, i));
		}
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
	public void registerBlockIcons(IIconRegister reg) {
		this.iconsNormal = new IIcon[NAMES.length];
		this.iconsFormed = new IIcon[NAMES.length];
		this.recNormal = new CTStitchReceiver[NAMES.length];
		this.recFormed = new CTStitchReceiver[NAMES.length];
		for(int i = 0; i < NAMES.length; i++) {
			String base = "makentmgreatagain:mturbine_casing_" + NAMES[i];
			String formed = base + "_formed";
			this.iconsNormal[i] = reg.registerIcon(base);
			this.iconsFormed[i] = reg.registerIcon(formed);
			this.recNormal[i] = IBlockCT.primeReceiver(reg, base, this.iconsNormal[i]);
			this.recFormed[i] = IBlockCT.primeReceiver(reg, formed, this.iconsFormed[i]);
		}
		this.blockIcon = this.iconsNormal[0];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		if(this.iconsNormal == null) return this.blockIcon;
		int idx = (meta >= 0 && meta < NAMES.length) ? meta : 0;
		return this.iconsNormal[idx];
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		if(this.recNormal == null) return null;
		int idx = world.getBlockMetadata(x, y, z);
		if(idx < 0 || idx >= NAMES.length) idx = 0;
		if(TileEntityModularTurbineCore.findClientCoreForRender(world, x, y, z) != null) {
			return this.recFormed[idx] != null ? this.recFormed[idx].fragCache : this.recNormal[idx].fragCache;
		}
		return this.recNormal[idx] != null ? this.recNormal[idx].fragCache : null;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block == this
				|| block instanceof BlockTurbinePort
				|| block instanceof BlockTurbineStator
				|| block instanceof BlockTurbineWindow;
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
		int m = stack.getItemDamage();
		if(m == 1) {
			list.add(EnumChatFormatting.AQUA + I18nUtil.resolveKey("tile.mturbine_casing.durasteel.desc"));
		} else if(m == 2) {
			list.add(EnumChatFormatting.GREEN + I18nUtil.resolveKey("tile.mturbine_casing.zircaloy_ti.desc"));
		} else {
			list.add(EnumChatFormatting.GRAY + I18nUtil.resolveKey("tile.mturbine_casing.steel.desc"));
		}
	}
}
