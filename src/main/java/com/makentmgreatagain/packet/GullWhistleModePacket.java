package com.makentmgreatagain.packet;

import com.makentmgreatagain.europa.ItemGullWhistle;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * 海鸥口哨 Shift+滚轮 切换模式包（C→S），严格入队服务端主线程执行。
 */
public class GullWhistleModePacket implements IMessage {

	public byte delta;

	public GullWhistleModePacket() {
	}

	public GullWhistleModePacket(int delta) {
		this.delta = (byte) (delta < 0 ? -1 : 1);
	}

	@Override
	public void fromBytes(ByteBuf buf) {
		this.delta = buf.readByte();
	}

	@Override
	public void toBytes(ByteBuf buf) {
		buf.writeByte(this.delta);
	}

	public static class Handler implements IMessageHandler<GullWhistleModePacket, IMessage> {

		@Override
		public IMessage onMessage(final GullWhistleModePacket msg, final MessageContext ctx) {
			if(ctx.side != Side.SERVER || ctx.getServerHandler() == null) return null;
			final EntityPlayer player = ctx.getServerHandler().playerEntity;
			if(player == null) return null;
			final int step = msg.delta < 0 ? -1 : 1;

			ExtractorSwitchPacket.schedule(new Runnable() {
				@Override
				public void run() {
					World world = player.worldObj;
					if(world == null || !player.isEntityAlive()) return;
					ItemStack held = player.getHeldItem();
					if(held == null || !(held.getItem() instanceof ItemGullWhistle)) return;
					ItemGullWhistle.cycleMode(world, player, held, step);
					if(player.inventoryContainer != null) {
						player.inventoryContainer.detectAndSendChanges();
					}
				}
			});
			return null;
		}
	}
}
