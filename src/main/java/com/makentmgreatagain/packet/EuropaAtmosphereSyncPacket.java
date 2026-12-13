package com.makentmgreatagain.packet;

import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.common.network.ByteBufUtils;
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
	/** -1 = 室外/无舱室; 0 = 正常密闭; 1 = 泄压中; 2 = 超限未建压; 3 = 未密封。 */
	public byte roomStatus = -1;
	public float roomO2Ratio = 0.0F;
	public float roomCO2Ratio = 0.0F;
	public float roomOtherRatio = 0.0F;
	/** bit 0 = 毒气超标(>=2%); bit 1 = 腐蚀气超标(>=2%)。 */
	public byte roomHazardFlags = 0;

	/** 携带随身大气检测仪时附加的实时气压与全流体组分详情（未携带时为 false，零额外带宽开销）。 */
	public boolean hasDetectorDetail = false;
	public float pressureKpa = 101.3F;
	public int roomVolume = 0;
	public float roomRawRatio = 0.0F;
	public float roomSmokeRatio = 0.0F;
	public float roomSteamRatio = 0.0F;
	public int totalOtherGasTypes = 0;
	public String[] otherGasNames = new String[0];
	public float[] otherGasRatios = new float[0];
	/** bit 0 = toxic, bit 1 = corrosive, bit 2 = flammable */
	public byte[] otherGasFlags = new byte[0];

	public EuropaAtmosphereSyncPacket() {}

	public EuropaAtmosphereSyncPacket(float hazeLevel) {
		this(hazeLevel, false, Integer.MIN_VALUE);
	}

	public EuropaAtmosphereSyncPacket(float hazeLevel, boolean inEuropaWorld, int dimensionId) {
		this(hazeLevel, inEuropaWorld, dimensionId, (byte) -1, 0.0F, 0.0F, 0.0F, (byte) 0);
	}

	public EuropaAtmosphereSyncPacket(float hazeLevel, boolean inEuropaWorld, int dimensionId,
			byte roomStatus, float roomO2Ratio, float roomCO2Ratio, float roomOtherRatio, byte roomHazardFlags) {
		this.hazeLevel = hazeLevel;
		this.inEuropaWorld = inEuropaWorld;
		this.dimensionId = dimensionId;
		this.roomStatus = roomStatus;
		this.roomO2Ratio = roomO2Ratio;
		this.roomCO2Ratio = roomCO2Ratio;
		this.roomOtherRatio = roomOtherRatio;
		this.roomHazardFlags = roomHazardFlags;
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
		if(buf.isReadable()) {
			this.roomStatus = buf.readByte();
			this.roomO2Ratio = buf.readFloat();
			this.roomCO2Ratio = buf.readFloat();
			this.roomOtherRatio = buf.readFloat();
			this.roomHazardFlags = buf.readByte();
		} else {
			this.roomStatus = -1;
			this.roomO2Ratio = 0.0F;
			this.roomCO2Ratio = 0.0F;
			this.roomOtherRatio = 0.0F;
			this.roomHazardFlags = 0;
		}
		if(buf.isReadable() && buf.readBoolean()) {
			this.hasDetectorDetail = true;
			this.pressureKpa = buf.readFloat();
			this.roomVolume = buf.readInt();
			this.roomRawRatio = buf.readFloat();
			this.roomSmokeRatio = buf.readFloat();
			this.roomSteamRatio = buf.readFloat();
			this.totalOtherGasTypes = buf.readByte() & 0xFF;
			int count = Math.min(8, buf.readByte() & 0xFF);
			this.otherGasNames = new String[count];
			this.otherGasRatios = new float[count];
			this.otherGasFlags = new byte[count];
			for(int i = 0; i < count; i++) {
				this.otherGasNames[i] = ByteBufUtils.readUTF8String(buf);
				this.otherGasRatios[i] = buf.readFloat();
				this.otherGasFlags[i] = buf.readByte();
			}
		} else {
			this.hasDetectorDetail = false;
			this.pressureKpa = 101.3F;
			this.roomVolume = 0;
			this.roomRawRatio = 0.0F;
			this.roomSmokeRatio = 0.0F;
			this.roomSteamRatio = 0.0F;
			this.totalOtherGasTypes = 0;
			this.otherGasNames = new String[0];
			this.otherGasRatios = new float[0];
			this.otherGasFlags = new byte[0];
		}
	}

	@Override
	public void toBytes(ByteBuf buf) {
		buf.writeFloat(this.hazeLevel);
		buf.writeBoolean(this.inEuropaWorld);
		buf.writeInt(this.dimensionId);
		buf.writeByte(this.roomStatus);
		buf.writeFloat(this.roomO2Ratio);
		buf.writeFloat(this.roomCO2Ratio);
		buf.writeFloat(this.roomOtherRatio);
		buf.writeByte(this.roomHazardFlags);
		buf.writeBoolean(this.hasDetectorDetail);
		if(this.hasDetectorDetail) {
			buf.writeFloat(this.pressureKpa);
			buf.writeInt(this.roomVolume);
			buf.writeFloat(this.roomRawRatio);
			buf.writeFloat(this.roomSmokeRatio);
			buf.writeFloat(this.roomSteamRatio);
			buf.writeByte(Math.min(255, this.totalOtherGasTypes));
			int count = (this.otherGasNames != null) ? Math.min(8, this.otherGasNames.length) : 0;
			buf.writeByte(count);
			for(int i = 0; i < count; i++) {
				ByteBufUtils.writeUTF8String(buf, this.otherGasNames[i] != null ? this.otherGasNames[i] : "");
				buf.writeFloat(this.otherGasRatios != null && i < this.otherGasRatios.length ? this.otherGasRatios[i] : 0.0F);
				buf.writeByte(this.otherGasFlags != null && i < this.otherGasFlags.length ? this.otherGasFlags[i] : 0);
			}
		}
	}

	public static class Handler implements IMessageHandler<EuropaAtmosphereSyncPacket, IMessage> {
		@Override
		public IMessage onMessage(EuropaAtmosphereSyncPacket message, MessageContext ctx) {
			if(message != null && MakeNTMGreatAgain.proxy != null) {
				MakeNTMGreatAgain.proxy.setEuropaAtmosphereState(
						message.hazeLevel, message.inEuropaWorld, message.dimensionId,
						message.roomStatus, message.roomO2Ratio, message.roomCO2Ratio,
						message.roomOtherRatio, message.roomHazardFlags);
				if(message.hasDetectorDetail) {
					MakeNTMGreatAgain.proxy.setEuropaDetectorDetail(
							message.pressureKpa, message.roomVolume,
							message.roomRawRatio, message.roomSmokeRatio, message.roomSteamRatio,
							message.totalOtherGasTypes, message.otherGasNames,
							message.otherGasRatios, message.otherGasFlags);
				}
			}
			return null;
		}
	}
}
