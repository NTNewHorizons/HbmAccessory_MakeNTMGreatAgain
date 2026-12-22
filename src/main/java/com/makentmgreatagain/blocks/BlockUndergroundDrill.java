package com.makentmgreatagain.blocks;

import java.util.ArrayList;
import java.util.List;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.IPersistentInfoProvider;
import com.hbm.handler.MultiblockHandlerXR;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.items.machine.IItemFluidIdentifier;
import com.hbm.main.MainRegistry;
import com.hbm.packet.PacketDispatcher;
import com.hbm.packet.toclient.PlayerInformPacket;
import com.hbm.tileentity.IPersistentNBT;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.hbm.util.BobMathUtil;
import com.hbm.util.ChatBuilder;
import com.hbm.util.i18n.I18nUtil;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.recipes.UndergroundDrillRecipes.DrillRecipe;
import com.makentmgreatagain.tileentity.TileEntityUndergroundDrill;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 地下开采钻（一体化 3×5×6 蒸汽活塞连杆重型钻采多方块）：
 * <ul>
 *   <li>完整 3×5×5 主体底盘、气液罐与蒸汽动力段：{@code X ∈ [-1, +1], Y ∈ [0, 4], Z ∈ [-4, 0]}；</li>
 *   <li>前段 3×1×2 钻塔天车顶部：{@code X ∈ [-1, +1], Y = 5, Z ∈ [-1, 0]}；</li>
 *   <li>底座共 5 个齐平能源/流体接口：{@code (±1, 0, -1)}、{@code (±1, 0, -3)} 与后置 {@code (0, 0, -4)}。</li>
 * </ul>
 */
public class BlockUndergroundDrill extends BlockDummyable implements IPersistentInfoProvider {

	private static final int[] MAST_TOP_DIM = new int[] { 5, -5, 1, 1, 0, 1 };

	public BlockUndergroundDrill() {
		super(Material.iron);
	}

	@Override
	public TileEntity createNewTileEntity(World world, int meta) {
		if(meta >= 12) return new TileEntityUndergroundDrill();
		if(meta >= 6) return new TileEntityProxyCombo(false, true, true);
		return null;
	}

	@Override
	public int[] getDimensions() {
		// U=4 (Y=0..4), D=0, N=1, S=1 (X=-1..+1), W=0, E=4 (Z=-4..0) -> 完整 3×5×5 主体底盘与机组
		return new int[] { 4, 0, 1, 1, 0, 4 };
	}

	@Override
	public int getOffset() {
		return 0;
	}

	@Override
	public int[][] getAllDimensions() {
		return new int[][] {
			getDimensions(),
			MAST_TOP_DIM
		};
	}

	@Override
	protected boolean checkRequirement(World world, int x, int y, int z, ForgeDirection dir, int o) {
		return super.checkRequirement(world, x, y, z, dir, o)
				&& MultiblockHandlerXR.checkSpace(world, x + dir.offsetX * o, y + dir.offsetY * o, z + dir.offsetZ * o, MAST_TOP_DIM, x, y, z, dir);
	}

	@Override
	public int[][] getAllPorts(ForgeDirection dir) {
		return rotatePorts(new int[][] {
			{-1, 0, 1, ForgeDirection.SOUTH.ordinal()},
			{-3, 0, 1, ForgeDirection.SOUTH.ordinal()},
			{-1, 0, -1, ForgeDirection.NORTH.ordinal()},
			{-3, 0, -1, ForgeDirection.NORTH.ordinal()},
			{-4, 0, 0, ForgeDirection.WEST.ordinal()}
		}, dir);
	}

	@Override
	public void fillSpace(World world, int x, int y, int z, ForgeDirection dir, int o) {
		super.fillSpace(world, x, y, z, dir, o);
		MultiblockHandlerXR.fillSpace(world, x + dir.offsetX * o, y + dir.offsetY * o, z + dir.offsetZ * o, MAST_TOP_DIM, this, dir);

		for(int[] offset : getAllPorts(dir)) {
			this.makeExtra(world, x + offset[0], y + offset[1], z + offset[2]);
		}
	}

	@Override
	public boolean hasComparatorInputOverride() {
		return true;
	}

	@Override
	public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
		return com.makentmgreatagain.util.AddonRedstoneHelper.readDummyableComparator(world, x, y, z, TileEntityUndergroundDrill.class,
				new com.makentmgreatagain.util.AddonRedstoneHelper.ComparatorReader() {
					@Override public int read(TileEntity core) { return ((TileEntityUndergroundDrill) core).getComparatorValue(); }
				});
	}

	@Override
	public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
		ItemStack held = player != null ? player.getHeldItem() : null;
		if(held != null && held.getItem() instanceof IItemFluidIdentifier) {
			if(world.isRemote) return true;
			int[] pos = this.findCore(world, x, y, z);
			if(pos == null) return false;
			TileEntity te = world.getTileEntity(pos[0], pos[1], pos[2]);
			if(!(te instanceof TileEntityUndergroundDrill)) return false;

			TileEntityUndergroundDrill drill = (TileEntityUndergroundDrill) te;
			FluidType selected = ((IItemFluidIdentifier) held.getItem()).getType(world, pos[0], pos[1], pos[2], held);
			if(selected == null || selected == Fluids.NONE) {
				drill.unlockFluidMode();
				world.playSoundAtEntity(player, "random.orb", 0.25F, 1.0F);
				if(player instanceof EntityPlayerMP) {
					PacketDispatcher.wrapper.sendTo(new PlayerInformPacket(
							ChatBuilder.start("").nextTranslation("mnga.underground_drill.mode_auto").color(EnumChatFormatting.AQUA).flush(),
							MainRegistry.proxy.ID_DETONATOR, 4000), (EntityPlayerMP) player);
				}
				return true;
			}

			DrillRecipe rec = drill.trySetInputFluid(selected);
			if(rec != null) {
				world.playSoundAtEntity(player, "random.orb", 0.25F, 1.25F);
				if(player instanceof EntityPlayerMP) {
					String targetKey = rec.displayTargets.length > 0
							? rec.displayTargets[0].getUnlocalizedName() + ".name"
							: rec.id;
					ChatBuilder chat = ChatBuilder.start("")
							.nextTranslation("mnga.underground_drill.mode_set").color(EnumChatFormatting.GREEN)
							.nextTranslation(selected.getUnlocalizedName()).color(EnumChatFormatting.AQUA)
							.next(" -> ").color(EnumChatFormatting.GRAY)
							.nextTranslation(targetKey).color(EnumChatFormatting.YELLOW);
					PacketDispatcher.wrapper.sendTo(
							new PlayerInformPacket(chat.flush(), MainRegistry.proxy.ID_DETONATOR, 4000),
							(EntityPlayerMP) player);
				}
			} else {
				if(player instanceof EntityPlayerMP) {
					ChatBuilder chat = ChatBuilder.start("")
							.nextTranslation("mnga.underground_drill.mode_invalid").color(EnumChatFormatting.RED)
							.nextTranslation(selected.getUnlocalizedName()).color(EnumChatFormatting.GOLD);
					PacketDispatcher.wrapper.sendTo(
							new PlayerInformPacket(chat.flush(), MainRegistry.proxy.ID_DETONATOR, 4000),
							(EntityPlayerMP) player);
				}
			}
			return true;
		}

		if(player != null && player.isSneaking()) {
			return false;
		}
		if(world.isRemote) {
			return true;
		}
		int[] pos = this.findCore(world, x, y, z);
		if(pos == null) return false;
		FMLNetworkHandler.openGui(player, MakeNTMGreatAgain.instance, MakeNTMGreatAgain.GUI_UNDERGROUND_DRILL, world, pos[0], pos[1], pos[2]);
		return true;
	}

	@Override
	public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
		return IPersistentNBT.getDrops(world, x, y, z, this);
	}

	@Override
	public void addInformation(ItemStack stack, NBTTagCompound persistentTag, EntityPlayer player, List list, boolean ext) {
		list.add(EnumChatFormatting.GREEN + BobMathUtil.getShortNumber(persistentTag.getLong("power")) + "HE");
		for(int i = 0; i < 3; i++) {
			FluidTank tank = new FluidTank(Fluids.NONE, 0);
			tank.readFromNBT(persistentTag, "t" + i);
			if(tank.getTankType() != Fluids.NONE) {
				list.add(EnumChatFormatting.YELLOW + "" + tank.getFill() + "/" + tank.getMaxFill() + "mB " + I18nUtil.resolveKey(tank.getTankType().getUnlocalizedName()));
			}
		}
	}
}
