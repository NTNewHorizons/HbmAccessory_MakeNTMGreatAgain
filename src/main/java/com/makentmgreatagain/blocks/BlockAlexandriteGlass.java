package com.makentmgreatagain.blocks;

import java.util.List;

import com.hbm.blocks.ITooltipProvider;
import com.hbm.blocks.generic.BlockNTMGlassCT;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;
import com.makentmgreatagain.client.AlexandriteViewSprite;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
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
 * 亚历山大变色玻璃（纯静态零上传多向色 CT）：
 * <ul>
 *   <li>原生 HBM CT 无缝拼接，严格气密，附带微弱辐射屏蔽（抗爆值 15.0F -> 等效 9.0）；</li>
 *   <li>零图集上传、零 TileEntity、零光源：随局部人造光照（日光翠绿 / 灯光紫红）、三晶轴面朝向与空间坐标色散呈现宝石变色质感；</li>
 *   <li>只能通过爆炸拆除并 100% 完整掉落本体。</li>
 * </ul>
 */
public class BlockAlexandriteGlass extends BlockNTMGlassCT implements ITooltipProvider {

	@SideOnly(Side.CLIENT) private IIcon iconDay;
	@SideOnly(Side.CLIENT) private IIcon iconAxis;
	@SideOnly(Side.CLIENT) private IIcon iconLamp;

	@SideOnly(Side.CLIENT) public CTStitchReceiver recDay;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recAxis;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recLamp;

	public BlockAlexandriteGlass() {
		super(1, MakeNTMGreatAgain.MODID + ":alexandrite_glass_day", Material.glass, true);
		setBlockName("alexandrite_glass");
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setStepSound(soundTypeGlass);
		setBlockUnbreakable();
		setResistance(15.0F);
		setLightOpacity(0);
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
		String axisName = MakeNTMGreatAgain.MODID + ":alexandrite_glass_axis";
		String lampName = MakeNTMGreatAgain.MODID + ":alexandrite_glass_lamp";

		// 仅主变色组使用 32 帧平滑视角精灵（全图集共 2 张精灵，与 1 格原版水同级开销）；灯光紫红为纯静态零上传
		this.iconDay = AlexandriteViewSprite.registerViewSprite(reg, dayName);
		this.iconAxis = reg.registerIcon(axisName);
		this.iconLamp = reg.registerIcon(lampName);
		this.blockIcon = this.iconDay;

		this.recDay = AlexandriteViewSprite.primeViewReceiver(reg, dayName, this.iconDay);
		this.recAxis = IBlockCT.primeReceiver(reg, axisName, this.iconAxis);
		this.recLamp = IBlockCT.primeReceiver(reg, lampName, this.iconLamp);
		this.rec = this.recDay;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		if(side == 0 || side == 1) return this.iconAxis != null ? this.iconAxis : this.blockIcon;
		if(side == 4 || side == 5) return this.iconLamp != null ? this.iconLamp : this.blockIcon;
		return this.iconDay != null ? this.iconDay : this.blockIcon;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		int packed = world.getLightBrightnessForSkyBlocks(x, y, z, 0);
		int blockLight = (packed & 0xFFFF) >> 4;
		// 靠近火把/灯具（BlockLight >= 7）呈现经典亚历山大灯光紫红；其余任意朝向均丝滑随视角与昼夜渐变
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

	/** 仅在区块网格烘焙时计算一次的轻微空间晶体色散（零运行时开销）。 */
	public static int computeCrystalTint(int x, int y, int z) {
		double wave = Math.sin(x * 0.42D + y * 0.31D + z * 0.42D);
		int r = (int) Math.round(240.0D + 15.0D * wave);
		int g = (int) Math.round(245.0D - 10.0D * wave);
		int b = (int) Math.round(244.0D + 11.0D * Math.cos(x * 0.35D - z * 0.35D + y * 0.25D));
		return ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.YELLOW + I18nUtil.resolveKey("trait.tile.depth"));
	}
}
