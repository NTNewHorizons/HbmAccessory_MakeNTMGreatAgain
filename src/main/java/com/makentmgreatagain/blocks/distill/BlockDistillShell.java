package com.makentmgreatagain.blocks.distill;

import java.util.Random;

import com.hbm.render.block.ct.CT;
import com.hbm.render.block.ct.CTStitchReceiver;
import com.hbm.render.block.ct.IBlockCT;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.init.ModBlocks;
import com.makentmgreatagain.tileentity.TileEntityDistillShell;
import com.makentmgreatagain.tileentity.TileEntityDistillTower;

import api.hbm.energymk2.IEnergyConnectorBlock;
import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 模块化精馏塔成型后的无缝连接纹理金属外壳（参考 HBM 催化重整 & 电池矩阵）：
 * <ul>
 *   <li>{@code meta = 0}：无缝 CT 铆接外壳；</li>
 *   <li>{@code meta = 1}：无缝 CT 工业端口（仅此 meta 对外接入 HBM 电缆与流体管道）。</li>
 * </ul>
 */
public class BlockDistillShell extends BlockContainer implements IBlockCT, IEnergyConnectorBlock {

	static final String[] CORE_SHELL_TEX = new String[] {
		"makentmgreatagain:distill_shell_reboiler",
		"makentmgreatagain:distill_shell_tray",
		"makentmgreatagain:distill_shell_copper",
		"makentmgreatagain:distill_shell_lead",
		"makentmgreatagain:distill_shell_condenser",
		"makentmgreatagain:distill_shell_vacuum"
	};

	@SideOnly(Side.CLIENT) private IIcon iconPort;
	@SideOnly(Side.CLIENT) private IIcon iconBase;
	@SideOnly(Side.CLIENT) private IIcon iconBasePort;
	@SideOnly(Side.CLIENT) public CTStitchReceiver rec;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recPort;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recBase;
	@SideOnly(Side.CLIENT) public CTStitchReceiver recBasePort;
	@SideOnly(Side.CLIENT) public CTStitchReceiver[] recCores;
	@SideOnly(Side.CLIENT) public CTStitchReceiver[] recCorePorts;

	public BlockDistillShell() {
		super(Material.iron);
		this.setHardness(12.0F);
		this.setResistance(15.0F);
		this.setBlockTextureName("makentmgreatagain:distill_shell");
	}

	@Override
	public int getRenderType() {
		return CT.renderID;
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityDistillShell();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister reg) {
		super.registerBlockIcons(reg);
		this.iconPort = reg.registerIcon("makentmgreatagain:distill_shell_port");
		this.iconBase = reg.registerIcon("makentmgreatagain:distill_shell_base");
		this.iconBasePort = reg.registerIcon("makentmgreatagain:distill_shell_base_port");
		this.rec = IBlockCT.primeReceiver(reg, this.blockIcon.getIconName(), this.blockIcon);
		this.recPort = IBlockCT.primeReceiver(reg, this.iconPort.getIconName(), this.iconPort);
		this.recBase = IBlockCT.primeReceiver(reg, this.iconBase.getIconName(), this.iconBase);
		this.recBasePort = IBlockCT.primeReceiver(reg, this.iconBasePort.getIconName(), this.iconBasePort);

		this.recCores = new CTStitchReceiver[CORE_SHELL_TEX.length];
		this.recCorePorts = new CTStitchReceiver[CORE_SHELL_TEX.length];
		for(int i = 0; i < CORE_SHELL_TEX.length; i++) {
			IIcon wall = reg.registerIcon(CORE_SHELL_TEX[i]);
			IIcon port = reg.registerIcon(CORE_SHELL_TEX[i] + "_port");
			this.recCores[i] = IBlockCT.primeReceiver(reg, wall.getIconName(), wall);
			this.recCorePorts[i] = IBlockCT.primeReceiver(reg, port.getIconName(), port);
		}
	}

	/** 判断指定坐标是否属于精馏塔外墙（成型壳 / 观察窗 / 控制器），用于底座与层位判定。 */
	static boolean isTowerWall(IBlockAccess world, int x, int y, int z) {
		Block b = world.getBlock(x, y, z);
		return b == ModBlocks.distill_shell
				|| b == ModBlocks.distill_shell_glass
				|| b == ModBlocks.distill_controller;
	}

	/**
	 * 沿当前外墙面的内侧法向探测本层对应的内部核心构件类型（meta 0..5）。
	 * <ul>
	 *   <li>直墙：优先读取正后方 1~2 格内的 {@code distill_shell_core}；</li>
	 *   <li>转角柱：正后方为侧壁时，读取内侧斜对角 1 格的内部构件，使整圈外立面连贯；</li>
	 *   <li>观察窗内壁（法向朝塔腔内）：内侧为塔外空气，返回 -1，保持干净光滑的拉丝钢内壁。</li>
	 * </ul>
	 */
	static int detectLayerCoreMeta(IBlockAccess world, int x, int y, int z, int side) {
		if(side < 2 || side > 5) return -1;
		ForgeDirection in = ForgeDirection.getOrientation(side).getOpposite();
		int dx = in.offsetX;
		int dz = in.offsetZ;

		// 1) 正后方 1 格
		int nx = x + dx;
		int nz = z + dz;
		Block b1 = world.getBlock(nx, y, nz);
		if(b1 == ModBlocks.distill_shell_core) {
			return world.getBlockMetadata(nx, y, nz);
		}

		// 2) 转角柱（正后方是垂直侧墙）：探测内侧左右斜对角 1 格
		int px = dz;  // 垂直于 in 的水平切向
		int pz = -dx;
		if(isTowerWall(world, nx, y, nz)) {
			Block dA = world.getBlock(nx + px, y, nz + pz);
			if(dA == ModBlocks.distill_shell_core) return world.getBlockMetadata(nx + px, y, nz + pz);
			Block dB = world.getBlock(nx - px, y, nz - pz);
			if(dB == ModBlocks.distill_shell_core) return world.getBlockMetadata(nx - px, y, nz - pz);
		}

		// 3) 宽塔体（正后方留有 1 格空腔蒸汽层）：向内再探 1 格
		if(b1.isAir(world, nx, y, nz)) {
			Block b2 = world.getBlock(x + dx * 2, y, z + dz * 2);
			if(b2 == ModBlocks.distill_shell_core) {
				return world.getBlockMetadata(x + dx * 2, y, z + dz * 2);
			}
		}

		return -1;
	}

	@Override
	public IIcon[] getFragments(IBlockAccess world, int x, int y, int z, int side) {
		int meta = world.getBlockMetadata(x, y, z);
		boolean isPort = (meta & 1) == 1;
		boolean isBase = (meta & 2) != 0;

		// 1. 真正的整塔最底层（组装时按 y == minY 写入 bit 1，悬挑或收分台阶不会误变底座）
		if(isBase) {
			return isPort ? recBasePort.fragCache : recBase.fragCache;
		}

		// 2. 外立面随本层内部构件自动切换对应的 HBM 原生风格护板（再沸器/塔盘/铜网/铅炭/冷凝器/真空泵）
		if(side >= 2 && recCores != null) {
			int coreMeta = detectLayerCoreMeta(world, x, y, z, side);
			if(coreMeta >= 0 && coreMeta < recCores.length) {
				return isPort ? recCorePorts[coreMeta].fragCache : recCores[coreMeta].fragCache;
			}
		}

		// 3. 顶盖 / 纯蒸汽空腔 / 观察窗内壁：统一 HBM platemetal.light_gray 光滑整面
		return isPort ? recPort.fragCache : rec.fragCache;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, Block block) {
		return block == ModBlocks.distill_shell || block == ModBlocks.distill_controller;
	}

	@Override
	public boolean canConnect(IBlockAccess world, int x, int y, int z, ForgeDirection dir) {
		return (world.getBlockMetadata(x, y, z) & 1) == 1;
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
			int side, float hx, float hy, float hz) {
		return openControllerGui(world, x, y, z, player);
	}

	static boolean openControllerGui(World world, int x, int y, int z, EntityPlayer player) {
		if(player.isSneaking()) return false;
		if(world.isRemote) return true;
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityDistillShell) {
			TileEntityDistillShell shell = (TileEntityDistillShell) t;
			if(world.blockExists(shell.coreX, shell.coreY, shell.coreZ)) {
				TileEntity core = world.getTileEntity(shell.coreX, shell.coreY, shell.coreZ);
				if(core instanceof TileEntityDistillTower && ((TileEntityDistillTower) core).assembled) {
					FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance,
							MakeNTMGreatAgain.GUI_DISTILL_TOWER, world, shell.coreX, shell.coreY, shell.coreZ);
					return true;
				}
			}
		}
		return false;
	}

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
		return pickOriginalBlock(world, x, y, z, ModBlocks.distill_casing);
	}

	@Override
	public void onBlockExploded(World world, int x, int y, int z, Explosion explosion) {
		handleShellExploded(world, x, y, z, explosion);
		super.onBlockExploded(world, x, y, z, explosion);
	}

	@Override
	public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
		handleShellBroken(world, x, y, z);
		super.breakBlock(world, x, y, z, block, meta);
	}

	/* ---- 成型壳 / 观察窗 / 核心占位共用的无损拆解与防刷物品工具 ---- */

	static ItemStack pickOriginalBlock(World world, int x, int y, int z, Block fallback) {
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityDistillShell && ((TileEntityDistillShell) t).orig != null) {
			return new ItemStack(((TileEntityDistillShell) t).orig);
		}
		return new ItemStack(fallback);
	}

	static void handleShellExploded(World world, int x, int y, int z, Explosion explosion) {
		if(world.isRemote) return;
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityDistillShell) {
			TileEntityDistillShell shell = (TileEntityDistillShell) t;
			shell.destroyedByExplosion = true;
			Block orig = shell.orig;
			if(world.blockExists(shell.coreX, shell.coreY, shell.coreZ)) {
				TileEntity core = world.getTileEntity(shell.coreX, shell.coreY, shell.coreZ);
				if(core instanceof TileEntityDistillTower) {
					((TileEntityDistillTower) core).disassemble();
				}
			}
			if(orig != null && orig.canDropFromExplosion(explosion)) {
				float chance = explosion != null && explosion.explosionSize > 0.0F ? (1.0F / explosion.explosionSize) : 1.0F;
				orig.dropBlockAsItemWithChance(world, x, y, z, 0, chance, 0);
			}
		}
	}

	static void handleShellBroken(World world, int x, int y, int z) {
		TileEntity t = world.getTileEntity(x, y, z);
		if(t instanceof TileEntityDistillShell) {
			TileEntityDistillShell shell = (TileEntityDistillShell) t;
			boolean exploded = shell.destroyedByExplosion;
			Block orig = shell.orig;
			int cx = shell.coreX, cy = shell.coreY, cz = shell.coreZ;
			world.removeTileEntity(x, y, z);
			if(!exploded && orig != null) {
				world.setBlock(x, y, z, orig);
				if(world.blockExists(cx, cy, cz)) {
					TileEntity core = world.getTileEntity(cx, cy, cz);
					if(core instanceof TileEntityDistillTower) {
						((TileEntityDistillTower) core).disassemble();
					}
				}
			}
		} else {
			world.removeTileEntity(x, y, z);
		}
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		if((world.getBlockMetadata(x, y, z) & 1) == 0) return 0;
		TileEntity t = world.getTileEntity(x, y, z);
		if(!(t instanceof TileEntityDistillShell)) return 0;
		TileEntityDistillShell shell = (TileEntityDistillShell) t;
		if(!world.blockExists(shell.coreX, shell.coreY, shell.coreZ)) return 0;
		TileEntity core = world.getTileEntity(shell.coreX, shell.coreY, shell.coreZ);
		return core instanceof TileEntityDistillTower ? ((TileEntityDistillTower) core).getComparatorValue() : 0;
	}
}
