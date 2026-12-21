package com.makentmgreatagain.blocks;

import java.util.Random;

import com.hbm.render.block.ct.CT;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.tileentity.TileEntityBatteryArray;
import com.makentmgreatagain.tileentity.TileEntityBatteryArrayShell;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 电池组成型后的统一外壳（连接纹理）。meta 0=外壳、1=端口。
 *
 * <p>CT 贴图：{@code battery_array_shell} / {@code battery_array_shell_port}，
 * 各带 {@code _ct} 大图。canConnect 只认同壳与控制器，保证整片无缝。</p>
 *
 * <p>拆解：打掉任意壳→还原原零件并把控制器标未成型；其余壳每 20 tick 自检，
 * 控制器没了就自动还原（照 PWR）。</p>
 */
public class BlockBatteryArrayShell extends BlockContainer implements IBlockCT, api.hbm.energymk2.IEnergyConnectorBlock {

	@SideOnly(Side.CLIENT) private IIcon iconPort;
	@SideOnly(Side.CLIENT) public CTStitchReceiver rec;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recPort;

	public BlockBatteryArrayShell() {
		super(Material.iron);
		this.setHardness(15.0F);
		this.setResistance(10.0F);
		this.setBlockTextureName("makentmgreatagain:battery_array_shell");
	}

	@Override
	public int getRenderType() {
		return CT.renderID;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityBatteryArrayShell();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		super.registerBlockIcons(reg);
		this.iconPort = reg.registerIcon("makentmgreatagain:battery_array_shell_port");
		this.rec = IBlockCT.primeReceiver(reg, this.blockIcon.getIconName(), this.blockIcon);
		this.recPort = IBlockCT.primeReceiver(reg, this.iconPort.getIconName(), this.iconPort);
	}

	@Override
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		return world.getBlockMetadata(x, y, z) == 1 ? recPort.fragCache : rec.fragCache;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block == ModBlocks.battery_array_shell || block == ModBlocks.battery_array_controller;
	}

	/**
	 * 线缆连接判定（{@code Library.canConnect} 先看 Block 这个接口）。
	 *
	 * <p>只有<b>端口</b>（meta=1）允许连电缆；普通外壳不连，避免整面外壳都被线缆吸住。
	 * 不实现这个接口时线缆完全认不出成型壳，这就是「端口接不上 HBM 线缆」的原因。</p>
	 */
	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, net.minecraftforge.common.util.ForgeDirection dir) {
		return world.getBlockMetadata(x, y, z) == 1;
	}

	/** 成型壳自身永不掉落，防止挖掘或爆炸刷出非法外壳物品 */
	@Override
	public Item getItemDropped(int meta, Random rand, int fortune) {
		return null;
	}

	@Override
	public int quantityDropped(Random rand) {
		return 0;
	}

	@Override
	public boolean canDropFromExplosion(Explosion explosion) {
		return false;
	}

	@Override
	public ItemStack getPickBlock(MovingObjectPosition target, World world, int x, int y, int z) {
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityBatteryArrayShell && ((TileEntityBatteryArrayShell) t).orig != null) {
			return new ItemStack(((TileEntityBatteryArrayShell) t).orig);
		}
		return new ItemStack(ModBlocks.battery_array_casing);
	}

	/**
	 * 爆炸摧毁：真正炸毁该格（不再在 breakBlock 中把原方块放回原地），
	 * 按原方块概率掉落（不掉成型壳），并解体控制器使剩余结构还原为原零件。
	 */
	@Override
	public void onBlockExploded(World world, int x, int y, int z, Explosion explosion) {
		if(!world.isRemote) {
			TileEntity t = world.getTileEntity(x, y, z);
			if(t instanceof TileEntityBatteryArrayShell) {
				TileEntityBatteryArrayShell shell = (TileEntityBatteryArrayShell) t;
				shell.destroyedByExplosion = true;
				Block orig = shell.orig;
				if(world.blockExists(shell.coreX, shell.coreY, shell.coreZ)) {
					TileEntity core = world.getTileEntity(shell.coreX, shell.coreY, shell.coreZ);
					if(core instanceof TileEntityBatteryArray) {
						((TileEntityBatteryArray) core).disassemble();
					}
				}
				if(orig != null && orig.canDropFromExplosion(explosion)) {
					float chance = explosion != null && explosion.explosionSize > 0F ? (1.0F / explosion.explosionSize) : 1.0F;
					orig.dropBlockAsItemWithChance(world, x, y, z, 0, chance, 0);
				}
			}
		}
		super.onBlockExploded(world, x, y, z, explosion);
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		if(world.getBlockMetadata(x, y, z) != 1) return 0;
		TileEntity t = world.getTileEntity(x, y, z);
		if(!(t instanceof TileEntityBatteryArrayShell)) return 0;
		TileEntityBatteryArray core = ((TileEntityBatteryArrayShell) t).getCore();
		return core != null ? core.getComparatorPower() : 0;
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityBatteryArrayShell) {
			TileEntityBatteryArrayShell shell = (TileEntityBatteryArrayShell) t;
			boolean exploded = shell.destroyedByExplosion;
			Block orig = shell.orig;
			int cx = shell.coreX, cy = shell.coreY, cz = shell.coreZ;
			world.removeTileEntity(x, y, z);
			if(!exploded && orig != null) {
				world.setBlock(x, y, z, orig);
				if(world.blockExists(cx, cy, cz)) {
					TileEntity core = world.getTileEntity(cx, cy, cz);
					if(core instanceof TileEntityBatteryArray) ((TileEntityBatteryArray) core).disassemble();
				}
			}
		} else {
			world.removeTileEntity(x, y, z);
		}
		super.breakBlock(world, x, y, z, block, meta);
	}
}