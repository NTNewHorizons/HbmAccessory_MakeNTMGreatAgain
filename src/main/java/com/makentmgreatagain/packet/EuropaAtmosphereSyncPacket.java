package com.makentmgreatagain.packet;

import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * 服务端 → 客户端：同步玩家所在位置的欧罗巴大气雾霾浓度 (0.0 = 完全洁净室, 1.0 = 室外全浓雾霾)。
 */
public class EuropaAtmosphereSyncPacket implements IMessage {

	public float hazeLevel;
	public boolean inEuropaWorld;
	public int dimensionId;

	public EuropaAtmosphereSyncPacket() {}

	public EuropaAtmosphereSyncPacket(float hazeLevel) {
		this(hazeLevel, false, Integer.MIN_VALUE);
	}

	public EuropaAtmosphereSyncPacket(float hazeLevel, boolean inEuropaWorld, int dimensionId) {
		this.hazeLevel = hazeLevel;
		this.inEuropaWorld = inEuropaWorld;
		this.dimensionId = dimensionId;
	}

	@Override
	public void fromBytes(ByteBuf buf) {
		this.hazeLevel = buf.readFloat();
		if(buf.isReadable()) {
			this.inEuropaWorld = buf.readBoolean();
			this.dimensionId = buf.readInt();
		} else {
			this.inEuropaWorld = false;
			this.dimensionId = Integer.MIN_VALUE;
		}
	}

	@Override
	public void toBytes(ByteBuf buf) {
		buf.writeFloat(this.hazeLevel);
		buf.writeBoolean(this.inEuropaWorld);
		buf.writeInt(this.dimensionId);
	}

	public static class Handler implements IMessageHandler<EuropaAtmosphereSyncPacket, IMessage> {
		@Override
		public IMessage onMessage(EuropaAtmosphereSyncPacket message, MessageContext ctx) {
			if(message != null && MakeNTMGreatAgain.proxy != null) {
				MakeNTMGreatAgain.proxy.setEuropaAtmosphereState(
						message.hazeLevel, message.inEuropaWorld, message.dimensionId);
			}
			return null;
		}
	}
}
