package com.makentmgreatagain.packet;

import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.europa.EuropaSaveRecipeController;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

/**
 * 服务端 → 客户端：同步当前存档是否为「欧罗巴失联」模式，
 * 以便客户端与多人联机环境精准挂载/卸载欧罗巴专属配方（确保普通存档零污染）。
 */
public class EuropaModeSyncPacket implements IMessage {

	public boolean europaSave;

	public EuropaModeSyncPacket() {}

	public EuropaModeSyncPacket(boolean europaSave) {
		this.europaSave = europaSave;
	}

	@Override
	public void fromBytes(ByteBuf buf) {
		this.europaSave = buf.readBoolean();
	}

	@Override
	public void toBytes(ByteBuf buf) {
		buf.writeBoolean(this.europaSave);
	}

	public static class Handler implements IMessageHandler<EuropaModeSyncPacket, IMessage> {
		@Override
		public IMessage onMessage(EuropaModeSyncPacket message, MessageContext ctx) {
			if(ctx.side == Side.CLIENT && message != null && MakeNTMGreatAgain.proxy != null) {
				final boolean europaSave = message.europaSave;
				MakeNTMGreatAgain.proxy.scheduleClientTask(new Runnable() {
					@Override
					public void run() {
						EuropaSaveRecipeController.setActive(europaSave);
					}
				});
			}
			return null;
		}
	}
}
