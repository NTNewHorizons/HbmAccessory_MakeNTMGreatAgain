package com.makentmgreatagain.packet;

import com.makentmgreatagain.MakeNTMGreatAgain;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

/**
 * 服务端 → 客户端：欧罗巴火山口满凝大喷发特效与弹道同步包。
 * <ul>
 *   <li>{@link #PHASE_PRE}：蓄压前震阶段（3 秒地震、屏幕微震、裂缝喷汽轰鸣）；</li>
 *   <li>{@link #PHASE_BLAST}：主爆发阶段（多层 HBM 重型爆炸/雷暴音效、剧烈震屏、40 格火山喷柱与冲击波环，
 *       以及每块被炸飞至火山口岩壁的火山凝晶矿炽热弹道轨迹）。</li>
 * </ul>
 */
public class VolcanoEruptionPacket implements IMessage {

	public static final int PHASE_PRE = 0;
	public static final int PHASE_BLAST = 1;

	public int phase;
	public int cx;
	public int cy;
	public int cz;
	/** 扁平化抛射弹道数组：每 7 个 int 为一条轨迹 [sx, sy, sz, tx, ty, tz, flightTicks]。 */
	public int[] arcs;

	public VolcanoEruptionPacket() {
		this.arcs = new int[0];
	}

	public VolcanoEruptionPacket(int phase, int cx, int cy, int cz, int[] arcs) {
		this.phase = phase;
		this.cx = cx;
		this.cy = cy;
		this.cz = cz;
		this.arcs = (arcs != null) ? arcs : new int[0];
	}

	@Override
	public void fromBytes(ByteBuf buf) {
		this.phase = buf.readByte();
		this.cx = buf.readInt();
		this.cy = buf.readInt();
		this.cz = buf.readInt();
		int count = buf.readShort();
		if(count < 0) count = 0;
		if(count > 200) count = 200;
		this.arcs = new int[count * 7];
		for(int i = 0; i < this.arcs.length; i++) {
			this.arcs[i] = buf.readInt();
		}
	}

	@Override
	public void toBytes(ByteBuf buf) {
		buf.writeByte(this.phase);
		buf.writeInt(this.cx);
		buf.writeInt(this.cy);
		buf.writeInt(this.cz);
		int count = (this.arcs != null) ? Math.min(200, this.arcs.length / 7) : 0;
		buf.writeShort(count);
		for(int i = 0; i < count * 7; i++) {
			buf.writeInt(this.arcs[i]);
		}
	}

	public static class Handler implements IMessageHandler<VolcanoEruptionPacket, IMessage> {
		@Override
		public IMessage onMessage(VolcanoEruptionPacket msg, MessageContext ctx) {
			if(ctx.side == Side.CLIENT && msg != null && MakeNTMGreatAgain.proxy != null) {
				final int phase = msg.phase;
				final int cx = msg.cx;
				final int cy = msg.cy;
				final int cz = msg.cz;
				final int[] arcsCopy = (msg.arcs != null) ? msg.arcs.clone() : null;
				MakeNTMGreatAgain.proxy.scheduleClientTask(new Runnable() {
					@Override
					public void run() {
						if(phase == PHASE_PRE) {
							MakeNTMGreatAgain.proxy.startVolcanoPreEruption(cx, cy, cz);
						} else if(phase == PHASE_BLAST) {
							MakeNTMGreatAgain.proxy.startVolcanoMainEruption(cx, cy, cz, arcsCopy);
						}
					}
				});
			}
			return null;
		}
	}
}
