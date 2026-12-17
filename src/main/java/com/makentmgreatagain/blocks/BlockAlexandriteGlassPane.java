package com.makentmgreatagain.blocks;

import java.util.List;

import com.hbm.blocks.ITooltipProvider;
import com.hbm.blocks.generic.BlockNTMGlassPane;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.client.AlexandriteViewSprite;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 亚历山大变色玻璃板（纯静态零上传多向色 CT）：
 * 与 {@link BlockAlexandriteGlass} 共享 3 组静态 CT 贴图与空间色散，无缝拼接同类玻璃板与亚历山大变色玻璃，
 * 严格气密，微弱抗辐射，只能被爆炸拆除并 100% 完整回收。
 */
public class BlockAlexandriteGlassPane extends BlockNTMGlassPane implements IBlockCT, ITooltipProvider {

	@SideOnly(Side.CLIENT) private IIcon iconDay;
	@SideOnly(Side.CLIENT) private IIcon iconAxis;
	@SideOnly(Side.CLIENT) private IIcon iconLamp;

	@SideOnly(Side.CLIENT) public CTStitchReceiver recDay;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recAxis;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recLamp;

	public BlockAlexandriteGlassPane() {
		super(1,
				MakeNTMGreatAgain.MODID + ":alexandrite_glass_day",
				MakeNTMGreatAgain.MODID + ":alexandrite_glass_pane_top",
				Material.glass, true);
		setBlockName("alexandrite_glass_pane");
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setStepSound(soundTypeGlass);
		setBlockUnbreakable();
		setResistance(15.0F);
		setLightOpacity(0);
	}

	@Override
	public int getRenderType() {
		return BlockErbiumGlassPane.PANE_CT_RENDER_ID;
	}

	@Override
	public boolean canDropFromExplosion(Explosion explosion) {
		return false;
	}

	@Override
	public void onBlockExploded(World world, int x, int y, int z, Explosion explosion) {
		super.onBlockExploded(world, x, y, z, explosion);
		if(!world.isRemote) {
			dropBlockAsItem(world, x, y, z, new ItemStack(this, 1, 0));
		}
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		String dayName = MakeNTMGreatAgain.MODID + ":alexandrite_glass_day";
		String lampName = MakeNTMGreatAgain.MODID + ":alexandrite_glass_lamp";

		// 优先注册/复用 32 帧视角精灵，再调 super 注册边条贴图，避免被 BlockPane 抢先注册静态贴图
		this.iconDay = AlexandriteViewSprite.registerViewSprite(reg, dayName);
		this.recDay = AlexandriteViewSprite.primeViewReceiver(reg, dayName, this.iconDay);

		super.registerBlockIcons(reg);
		this.blockIcon = this.iconDay;
		this.iconLamp = reg.registerIcon(lampName);
		this.recLamp = IBlockCT.primeReceiver(reg, lampName, this.iconLamp);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		int packed = world.getLightBrightnessForSkyBlocks(x, y, z, 0);
		int blockLight = (packed & 0xFFFF) >> 4;
		if(blockLight >= 7 && this.recLamp != null) {
			return this.recLamp.fragCache;
		}
		return this.recDay != null ? this.recDay.fragCache : null;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
		return 0xFFFFFF;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block instanceof BlockAlexandriteGlassPane || block instanceof BlockAlexandriteGlass;
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("trait.tile.depth"));
	}
}
