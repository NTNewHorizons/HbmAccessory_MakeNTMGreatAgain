package com.makentmgreatagain.blocks;

import com.makentmgreatagain.util.AddonRedstoneHelper;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ITooltipProvider;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.tileentity.TileEntityIndustrialFermenter;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 工业发酵器（Industrial Fermenter，5×3×4 多方块机器）。
 *
 * <p>尺寸 {@code {3, 0, 1, 1, 2, 2}}、核心偏移 {@code 1}：长 5 格（左右各 2）、宽 3 格（前后各 1）、高 4 格。</p>
 * <p>共 6 个地面齐平接口（全部位于 {@code y = 0} 底座外沿）：</p>
 * <ul>
 *   <li>长边（前后两面）：各 2 个接口（X = -1, +1；Z = ±1）；</li>
 *   <li>短边（左右两端面）：各 1 个接口（X = ±2；Z = 0）。</li>
 * </ul>
 */
public class BlockIndustrialFermenter extends BlockDummyable implements ITooltipProvider {

	public BlockIndustrialFermenter() {
		super(Material.iron);
		setHardness(5.0F);
		setResistance(15.0F);
		setStepSound(soundTypeMetal);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntityIndustrialFermenter();
		if(meta >= 6) return new TileEntityProxyCombo().inventory().power().fluid();
		return null;
	}

	/** {上, 下, 朝向+, 朝向-, 左, 右} → 长5 × 宽3 × 高5 */
	@Override
	public int[] getDimensions() {
		return new int[] { 4, 0, 1, 1, 2, 2 };
	}

	@Override
	public int getOffset() {
		return 1;
	}

	/**
	 * 返回相对核心的 6 个齐平地面接口偏移：{dx, dy, dz, 连接方向 ordinal}。
	 * 长边（前/后）各 2 个（X = -1, +1；Z = ±1），短边（左/右）各 1 个（X = ±2；Z = 0），全部 y = 0。
	 */
	public static List<int[]> getPortOffsets(ForgeDirection dir) {
		ForgeDirection rot = dir.getRotation(ForgeDirection.DOWN);
		List<int[]> ports = new ArrayList<int[]>();

		// 前后长边（dir- / dir+）：各 2 个齐平接口（X = -1, +1；Z = ±1；y = 0）
		for(int sideX : new int[] { -1, 1 }) {
			int sx = rot.offsetX * sideX;
			int sz = rot.offsetZ * sideX;
			ports.add(new int[] { sx - dir.offsetX, 0, sz - dir.offsetZ, dir.getOpposite().ordinal() });
			ports.add(new int[] { sx + dir.offsetX, 0, sz + dir.offsetZ, dir.ordinal() });
		}

		// 左右短边（rot+ / rot-）：各 1 个齐平接口（X = ±2；Z = 0；y = 0）
		ports.add(new int[] { rot.offsetX * 2, 0, rot.offsetZ * 2, rot.ordinal() });
		ports.add(new int[] { -rot.offsetX * 2, 0, -rot.offsetZ * 2, rot.getOpposite().ordinal() });

		return ports;
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		List<int[]> offsets = getPortOffsets(dir);
		int[][] ports = new int[offsets.size()][4];
		for(int i = 0; i < offsets.size(); i++) {
			int[] p = offsets.get(i);
			ports[i][0] = p[0] - dir.offsetX * getOffset();
			ports[i][1] = p[1];
			ports[i][2] = p[2] - dir.offsetZ * getOffset();
			ports[i][3] = p[3];
		}
		return ports;
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);
		for(int[] port : getAllPorts(dir)) {
			this.makeExtra(world, x + port[0], y + port[1], z + port[2]);
		}
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
		if(world.isRemote) return true;
		if(player.isSneaking()) return false;

		int[] pos = this.findCore(world, x, y, z);
		if(pos == null) return false;
		if(!(world.getTileEntity(pos[0], pos[1], pos[2]) instanceof TileEntityIndustrialFermenter)) return false;

		FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance,
				MakeNTMGreatAgain.GUI_INDUSTRIAL_FERMENTER, world, pos[0], pos[1], pos[2]);
		return true;
	}

	@Override
	@SuppressWarnings("rawtypes")
	public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean ext) {
		this.addStandardInfo(stack, player, list, ext);
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityIndustrialFermenter.class, new AddonRedstoneHelper.ComparatorReader() {
			@Override
			public int read(TileEntity core) {
				return ((TileEntityIndustrialFermenter) core).getComparatorValue();
			}
		});
	}
}
