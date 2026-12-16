package com.makentmgreatagain.europa;

import java.util.List;
import java.util.Random;

import com.hbm.blocks.ITooltipProvider;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * 欧罗巴失联「轨道投放信标」(Orbital Drop Beacon)：
 * <ul>
 *   <li>初始预装于南侧 17×17 着陆坪中心 (9, 67, 50)，可自由挖掘并重新部署至任意露天停机坪/空地；</li>
 *   <li>放置后自动绑定为全图高空降落伞补给箱的落点中心，右键可查询当前科技阶段、已投/待补发批次与倒计时；</li>
 *   <li>无 TileEntity 开销，且天然免疫强风酸雨机器风蚀损毁。</li>
 * </ul>
 */
public class BlockOrbitalDropBeacon extends Block implements ITooltipProvider {

	public static int renderID = -1;

	@SideOnly(Side.CLIENT)
	private IIcon iconTop;
	@SideOnly(Side.CLIENT)
	private IIcon iconBottom;
	@SideOnly(Side.CLIENT)
	private IIcon iconSide;

	public BlockOrbitalDropBeacon() {
		super(Material.iron);
		setBlockName("orbital_drop_beacon");
		setBlockTextureName(MakeNTMGreatAgain.MODID + ":orbital_drop_beacon_side");
		setCreativeTab(ModCreativeTabs.TAB_BLOCKS);
		setHardness(3.0F);
		setResistance(25.0F);
		setStepSound(soundTypeMetal);
		setLightLevel(0.6F);
		setHarvestLevel("pickaxe", 0);
		setBlockBounds(0.0625F, 0.0F, 0.0625F, 0.9375F, 0.95F, 0.9375F);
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
	public int getRenderType() {
		return renderID >= 0 ? renderID : 0;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		this.iconTop = reg.registerIcon(MakeNTMGreatAgain.MODID + ":orbital_drop_beacon_top");
		this.iconBottom = reg.registerIcon(MakeNTMGreatAgain.MODID + ":orbital_drop_beacon_bottom");
		this.iconSide = reg.registerIcon(MakeNTMGreatAgain.MODID + ":orbital_drop_beacon_side");
		this.blockIcon = this.iconSide;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta) {
		if(side == 1) return this.iconTop != null ? this.iconTop : this.blockIcon;
		if(side == 0) return this.iconBottom != null ? this.iconBottom : this.blockIcon;
		return this.iconSide != null ? this.iconSide : this.blockIcon;
	}

	@Override
	public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
		super.onBlockPlacedBy(world, x, y, z, placer, stack);
		if(world.isRemote) return;
		if(!EuropaLostMode.isEuropaWorld(world)) {
			if(placer instanceof EntityPlayer) {
				((EntityPlayer) placer).addChatMessage(
						new ChatComponentTranslation("mnga.europa.drop.beacon.wrong_dim"));
			}
			return;
		}
		EuropaSupplyDropManager.setBeacon(world, x, y, z);
		if(placer instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer) placer;
			p.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.beacon.bound",
					Integer.valueOf(x), Integer.valueOf(y), Integer.valueOf(z)));
			if(!world.canBlockSeeTheSky(x, y + 1, z)) {
				p.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.beacon.sky_blocked"));
			}
		}
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		if(!world.isRemote && EuropaLostMode.isEuropaWorld(world)) {
			EuropaSupplyDropManager.clearBeaconIfMatch(world, x, y, z);
		}
		super.breakBlock(world, x, y, z, block, meta);
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) return true;
		if(!EuropaLostMode.isEuropaWorld(world)) {
			player.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.beacon.wrong_dim"));
			return true;
		}
		// 若该信标尚未绑定为当前坐标，右键直接激活接管
		EuropaSupplyDropManager.ensureBeaconBound(world, x, y, z);
		EuropaSupplyDropManager.sendStatusToPlayer(world, player);
		return true;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
		if(rand.nextInt(3) == 0) {
			double px = x + 0.35D + rand.nextDouble() * 0.30D;
			double py = y + 1.05D;
			double pz = z + 0.35D + rand.nextDouble() * 0.30D;
			world.spawnParticle("reddust", px, py, pz, 1.0D, 0.45D, 0.08D);
		}
		if(rand.nextInt(6) == 0) {
			world.spawnParticle("smoke", x + 0.5D, y + 1.15D, z + 0.5D, 0.0D, 0.06D, 0.0D);
		}
	}

	@Override
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GOLD + StatCollector.translateToLocal("tile.orbital_drop_beacon.desc1"));
	}
}
