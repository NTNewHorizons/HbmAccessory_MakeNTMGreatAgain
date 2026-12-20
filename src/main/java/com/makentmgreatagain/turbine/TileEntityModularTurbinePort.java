package com.makentmgreatagain.turbine;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.tileentity.TileEntityProxyCombo;
import com.hbm.util.fauxpointtwelve.BlockPos;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * 模块化蒸汽涡轮端口代理（零每 tick 开销，同步 {@code cachedPosition} 至客户端确保管道/电线视觉严丝合缝）：
 * metadata 0 = 进汽口（流体输入）、1 = 排汽口（流体输出）、2 = 供电口（电力输出）。
 */
public class TileEntityModularTurbinePort extends TileEntityProxyCombo {

	public TileEntityModularTurbinePort() {
		super();
		this.fluid().power();
	}

	@Override
	public void readFromNBT(NBTTagCompound nbt) {
		super.readFromNBT(nbt);
		this.fluid().power();
	}

	@Override
	public Packet getDescriptionPacket() {
		NBTTagCompound tag = new NBTTagCompound();
		if(this.cachedPosition != null) {
			tag.setInteger("cx", this.cachedPosition.getX());
			tag.setInteger("cy", this.cachedPosition.getY());
			tag.setInteger("cz", this.cachedPosition.getZ());
		}
		return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 0, tag);
	}

	@Override
	public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
		NBTTagCompound tag = pkt.func_148857_g();
		if(tag != null && tag.hasKey("cx")) {
			this.cachedPosition = new BlockPos(tag.getInteger("cx"), tag.getInteger("cy"), tag.getInteger("cz"));
		} else {
			this.cachedPosition = null;
		}
		if(this.worldObj != null) {
			if(this.worldObj.isRemote) {
				this.worldObj.markBlockRangeForRenderUpdate(
						this.xCoord - 1, this.yCoord - 1, this.zCoord - 1,
						this.xCoord + 1, this.yCoord + 1, this.zCoord + 1);
			}
			this.worldObj.notifyBlocksOfNeighborChange(this.xCoord, this.yCoord, this.zCoord, this.getBlockType());
		}
	}

	public TileEntityModularTurbineCore getTurbineCore() {
		TileEntity te = this.getTile();
		if(te instanceof TileEntityModularTurbineCore) {
			return (TileEntityModularTurbineCore) te;
		}
		if(this.worldObj != null && this.worldObj.isRemote) {
			return TileEntityModularTurbineCore.findClientCoreContaining(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
		}
		return null;
	}

	@Override
	public boolean canConnect(ForgeDirection dir) {
		if(worldObj == null || dir == ForgeDirection.UNKNOWN) return false;
		int meta = worldObj.getBlockMetadata(xCoord, yCoord, zCoord);
		return meta == 2; // 供电口在双端均允许电缆直观贴合
	}

	@Override
	public boolean canConnect(FluidType type, ForgeDirection dir) {
		if(worldObj == null || dir == ForgeDirection.UNKNOWN) return false;
		int meta = worldObj.getBlockMetadata(xCoord, yCoord, zCoord);
		if(meta == 0) {
			TileEntityModularTurbineCore core = getTurbineCore();
			return core != null && type == core.tanks[0].getTankType();
		}
		if(meta == 1) {
			TileEntityModularTurbineCore core = getTurbineCore();
			return core != null && type == core.tanks[1].getTankType();
		}
		return false;
	}
}
