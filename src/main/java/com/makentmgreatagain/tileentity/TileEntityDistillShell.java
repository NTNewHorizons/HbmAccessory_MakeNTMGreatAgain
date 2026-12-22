package com.makentmgreatagain.tileentity;

import api.hbm.redstoneoverradio.IRORInteractive;
import api.hbm.redstoneoverradio.IRORValueProvider;

import com.hbm.inventory.fluid.FluidType;
import com.makentmgreatagain.init.ModBlocks;

import api.hbm.energymk2.IEnergyConnectorMK2;
import api.hbm.fluidmk2.IFluidConnectorMK2;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 模块化精馏塔成型壳/观察窗/核心占位 TE：
 * 记录被替换前的原方块与控制器坐标，实现与 PWR / 电池矩阵一致的 20-tick 自检还原与无损解体；
 * 仅外壳端口（{@code distill_shell} meta=1）对外开放 HBM 电缆、流体管道与物品传输（{@link ISidedInventory}）。
 */
public class TileEntityDistillShell extends TileEntity implements IEnergyConnectorMK2, IFluidConnectorMK2, ISidedInventory, IRORValueProvider, IRORInteractive {

	private static final int[] EMPTY_SLOTS = new int[0];

	public Block orig;
	public int coreX, coreY, coreZ;
	public transient boolean destroyedByExplosion = false;

	public boolean isPortShell() {
		return this.getBlockType() == ModBlocks.distill_shell && (this.getBlockMetadata() & 1) == 1;
	}

	private TileEntityDistillTower getAssembledTower() {
		if(!isPortShell() || worldObj == null) return null;
		if(!worldObj.blockExists(coreX, coreY, coreZ)) return null;
		TileEntity t = worldObj.getTileEntity(coreX, coreY, coreZ);
		if(t instanceof TileEntityDistillTower && ((TileEntityDistillTower) t).assembled) {
			return (TileEntityDistillTower) t;
		}
		return null;
	}

	@Override
	public boolean canConnect(ForgeDirection dir) {
		return dir != ForgeDirection.UNKNOWN && isPortShell();
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		return dir != ForgeDirection.UNKNOWN && isPortShell();
	}

	@Override
	public void updateEntity() {
		if(worldObj == null || worldObj.isRemote) return;
		if(worldObj.getTotalWorldTime() % 20 != 0 || orig == null) return;
		if(!worldObj.blockExists(coreX, coreY, coreZ)) return;

		TileEntity core = worldObj.getTileEntity(coreX, coreY, coreZ);
		boolean gone = !(core instanceof TileEntityDistillTower) || !((TileEntityDistillTower) core).assembled;
		if(gone) {
			this.getBlockType().breakBlock(worldObj, xCoord, yCoord, zCoord, this.getBlockType(), this.getBlockMetadata());
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		orig = null;
		if(nbt.hasKey("origName")) {
			orig = Block.getBlockFromName(nbt.getString("origName"));
		}
		if(orig == null && nbt.hasKey("orig")) {
			orig = Block.getBlockById(nbt.getInteger("orig"));
		}
		if(orig == Blocks.air) orig = null;
		coreX = nbt.getInteger("cX");
		coreY = nbt.getInteger("cY");
		coreZ = nbt.getInteger("cZ");
	}

	@Override
	public void writeToNBT(NBTTagCompound nbt) {
		super.writeToNBT(nbt);
		if(orig != null) {
			String regName = Block.blockRegistry.getNameForObject(orig);
			if(regName != null && !regName.isEmpty()) {
				nbt.setString("origName", regName);
			}
			nbt.setInteger("orig", Block.getIdFromBlock(orig));
		}
		nbt.setInteger("cX", coreX);
		nbt.setInteger("cY", coreY);
		nbt.setInteger("cZ", coreZ);
	}

	@Override
	public Packet getDescriptionPacket() {
		NBTTagCompound nbt = new NBTTagCompound();
		writeToNBT(nbt);
		return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 0, nbt);
	}

	@Override
	public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
		if(pkt != null && pkt.func_148857_g() != null) {
			readFromNBT(pkt.func_148857_g());
		}
	}

	// ==================== ISidedInventory（仅成型端口代理到主控制器物品槽） ====================

	@Override
	public int[] getAccessibleSlotsFromSide(int side) {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null ? tower.getAccessibleSlotsFromSide(side) : EMPTY_SLOTS;
	}

	@Override
	public boolean canInsertItem(int slot, ItemStack stack, int side) {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null && tower.canInsertItem(slot, stack, side);
	}

	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side) {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null && tower.canExtractItem(slot, stack, side);
	}

	@Override
	public int getSizeInventory() {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null ? tower.getSizeInventory() : 0;
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null ? tower.getStackInSlot(slot) : null;
	}

	@Override
	public ItemStack decrStackSize(int slot, int amount) {
		TileEntityDistillTower tower = getAssembledTower();
		if(tower == null) return null;
		ItemStack res = tower.decrStackSize(slot, amount);
		if(res != null) tower.markDirty();
		return res;
	}

	@Override
	public ItemStack getStackInSlotOnClosing(int slot) {
		return null;
	}

	@Override
	public void setInventorySlotContents(int slot, ItemStack stack) {
		TileEntityDistillTower tower = getAssembledTower();
		if(tower != null) {
			tower.setInventorySlotContents(slot, stack);
			tower.markDirty();
		}
	}

	@Override
	public String getInventoryName() {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null ? tower.getInventoryName() : "container.mnga_distill_tower";
	}

	@Override
	public boolean hasCustomInventoryName() {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null && tower.hasCustomInventoryName();
	}

	@Override
	public int getInventoryStackLimit() {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null ? tower.getInventoryStackLimit() : 64;
	}

	@Override
	public boolean isUseableByPlayer(EntityPlayer player) {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null && tower.isUseableByPlayer(player);
	}

	@Override
	public void openInventory() {}

	@Override
	public void closeInventory() {}

	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack) {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null && tower.isItemValidForSlot(slot, stack);
	}

	@Override
	public void markDirty() {
		if(worldObj != null) worldObj.markTileEntityChunkModified(xCoord, yCoord, zCoord, this);
		TileEntityDistillTower tower = getAssembledTower();
		if(tower != null) tower.markDirty();
	}

	@Override
	public String[] getFunctionInfo() {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null ? tower.getFunctionInfo() : new String[0];
	}

	@Override
	public String provideRORValue(String name) {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null ? tower.provideRORValue(name) : null;
	}

	@Override
	public String runRORFunction(String name, String[] params) {
		TileEntityDistillTower tower = getAssembledTower();
		return tower != null ? tower.runRORFunction(name, params) : null;
	}
}
