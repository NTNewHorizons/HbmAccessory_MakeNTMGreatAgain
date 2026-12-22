package com.makentmgreatagain.packet;

import com.makentmgreatagain.tileentity.TileEntityIndustrialBrewer;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * 工业酿造机三联 4 挡指针旋钮控制包（C→S）：
 * dial=0 酿造路线 (0..3)，dial=1 温控挡位 (0..3)，dial=2 陈酿/辐照深度 (0..3)。
 */
public class BrewerControlPacket implements IMessage {

	public int x, y, z;
	public int dial;
	public int state;

	public BrewerControlPacket() { }

	public BrewerControlPacket(int x, int y, int z, int dial, int state) {
		this.x = x;
		this.y = y;
		this.z = z;
		this.dial = dial;
		this.state = state;
	}

	@Override
	public void fromBytes(ByteBuf buf) {
		x = buf.readInt();
		y = buf.readInt();
		z = buf.readInt();
		dial = buf.readByte() & 0xFF;
		state = buf.readByte() & 0xFF;
	}

	@Override
	public void toBytes(ByteBuf buf) {
		buf.writeInt(x);
		buf.writeInt(y);
		buf.writeInt(z);
		buf.writeByte(dial);
		buf.writeByte(state);
	}

	public static class Handler implements IMessageHandler<BrewerControlPacket, IMessage> {
		@Override
		public IMessage onMessage(final BrewerControlPacket msg, final MessageContext ctx) {
			if(ctx.side != Side.SERVER) return null;
			final EntityPlayer player = ctx.getServerHandler().playerEntity;
			if(player == null) return null;

			ExtractorSwitchPacket.schedule(new Runnable() {
				@Override
				public void run() {
					World world = player.worldObj;
					if(world == null) return;
					TileEntityIndustrialBrewer te = MachinePacketSecurity.getOperableTileEntity(
							player, world, msg.x, msg.y, msg.z, TileEntityIndustrialBrewer.class);
					if(te != null) {
						te.setDial(msg.dial, msg.state, player.getCommandSenderName());
					}
				}
			});
			return null;
		}
	}
}
