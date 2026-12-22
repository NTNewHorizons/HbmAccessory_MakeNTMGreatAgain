package com.makentmgreatagain.packet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.hbm.config.GeneralConfig;
import com.makentmgreatagain.MakeNTMGreatAgain;
import com.makentmgreatagain.config.GlobalConfig;
import com.makentmgreatagain.hook.RecipeSyncFallbackHook;
import com.makentmgreatagain.recipes.RecipeLedger;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

/**
 * 服务端 → 客户端：同步服务器权威配方/全局配置开关与 {@code recipe_ledger.json} 规则。
 *
 * <p>仅对远端多人联机客户端（非集成单人房主）生效：在内存中覆盖客户端的
 * {@link GlobalConfig}、影响配方的 {@link GeneralConfig} 开关以及 {@link RecipeLedger} 的
 * {@code forceUpgrade}/{@code disabled}，同时强制忽略客户端本地的 {@code config/hbmRecipes/*.json}，
 * 断线时自动无损还原本地配置。</p>
 */
public class ServerAuthoritySyncPacket implements IMessage {

	private static final int MAX_DISABLED_ENTRIES = 2048;

	// MNGA GlobalConfig
	public boolean longProcessMode;
	public boolean structureSunsetSixTestMode;
	public int structureSunsetSixTestBaseY;
	public double hotGasResistanceKappa;
	public double hotGasTurbineRatedBackpressureKPa;
	public double hotGasTurbineCutoffBackpressureKPa;
	public double hotGasHrsgZetaHx;

	// HBM GeneralConfig（影响配方的关键开关）
	public boolean enable528;
	public boolean enable528PressurizedRecipes;
	public boolean enableExpensiveMode;

	// MNGA RecipeLedger
	public boolean ledgerForceUpgrade;
	public List<String> ledgerDisabled = new ArrayList<String>();

	public ServerAuthoritySyncPacket() {}

	public static ServerAuthoritySyncPacket captureFromServer() {
		ServerAuthoritySyncPacket pkt = new ServerAuthoritySyncPacket();
		pkt.longProcessMode = GlobalConfig.longProcessMode;
		pkt.structureSunsetSixTestMode = GlobalConfig.structureSunsetSixTestMode;
		pkt.structureSunsetSixTestBaseY = GlobalConfig.structureSunsetSixTestBaseY;
		pkt.hotGasResistanceKappa = GlobalConfig.hotGasResistanceKappa;
		pkt.hotGasTurbineRatedBackpressureKPa = GlobalConfig.hotGasTurbineRatedBackpressureKPa;
		pkt.hotGasTurbineCutoffBackpressureKPa = GlobalConfig.hotGasTurbineCutoffBackpressureKPa;
		pkt.hotGasHrsgZetaHx = GlobalConfig.hotGasHrsgZetaHx;

		pkt.enable528 = GeneralConfig.enable528;
		pkt.enable528PressurizedRecipes = GeneralConfig.enable528PressurizedRecipes;
		pkt.enableExpensiveMode = GeneralConfig.enableExpensiveMode;

		pkt.ledgerForceUpgrade = RecipeLedger.get().isForceUpgrade();
		Collection<String> disabled = RecipeLedger.get().getDisabledSnapshot();
		int count = 0;
		for(String s : disabled) {
			if(s == null || s.isEmpty()) continue;
			pkt.ledgerDisabled.add(s);
			if(++count >= MAX_DISABLED_ENTRIES) break;
		}
		return pkt;
	}

	@Override
	public void fromBytes(ByteBuf buf) {
		longProcessMode = buf.readBoolean();
		structureSunsetSixTestMode = buf.readBoolean();
		structureSunsetSixTestBaseY = buf.readInt();
		hotGasResistanceKappa = buf.readDouble();
		hotGasTurbineRatedBackpressureKPa = buf.readDouble();
		hotGasTurbineCutoffBackpressureKPa = buf.readDouble();
		hotGasHrsgZetaHx = buf.readDouble();

		enable528 = buf.readBoolean();
		enable528PressurizedRecipes = buf.readBoolean();
		enableExpensiveMode = buf.readBoolean();

		ledgerForceUpgrade = buf.readBoolean();
		int n = buf.readInt();
		if(n < 0) n = 0;
		if(n > MAX_DISABLED_ENTRIES) n = MAX_DISABLED_ENTRIES;
		ledgerDisabled = new ArrayList<String>(n);
		for(int i = 0; i < n; i++) {
			String s = ByteBufUtils.readUTF8String(buf);
			if(s != null && !s.isEmpty()) {
				ledgerDisabled.add(s);
			}
		}
	}

	@Override
	public void toBytes(ByteBuf buf) {
		buf.writeBoolean(longProcessMode);
		buf.writeBoolean(structureSunsetSixTestMode);
		buf.writeInt(structureSunsetSixTestBaseY);
		buf.writeDouble(hotGasResistanceKappa);
		buf.writeDouble(hotGasTurbineRatedBackpressureKPa);
		buf.writeDouble(hotGasTurbineCutoffBackpressureKPa);
		buf.writeDouble(hotGasHrsgZetaHx);

		buf.writeBoolean(enable528);
		buf.writeBoolean(enable528PressurizedRecipes);
		buf.writeBoolean(enableExpensiveMode);

		buf.writeBoolean(ledgerForceUpgrade);
		int n = ledgerDisabled == null ? 0 : Math.min(ledgerDisabled.size(), MAX_DISABLED_ENTRIES);
		buf.writeInt(n);
		for(int i = 0; i < n; i++) {
			ByteBufUtils.writeUTF8String(buf, ledgerDisabled.get(i));
		}
	}

	public static class Handler implements IMessageHandler<ServerAuthoritySyncPacket, IMessage> {
		@Override
		public IMessage onMessage(ServerAuthoritySyncPacket message, MessageContext ctx) {
			if(ctx.side != Side.CLIENT || message == null || MakeNTMGreatAgain.proxy == null) return null;
			final boolean longProcessMode = message.longProcessMode;
			final boolean sunsetTestMode = message.structureSunsetSixTestMode;
			final int sunsetTestBaseY = message.structureSunsetSixTestBaseY;
			final double hotGasKappa = message.hotGasResistanceKappa;
			final double hotGasRatedKPa = message.hotGasTurbineRatedBackpressureKPa;
			final double hotGasCutoffKPa = message.hotGasTurbineCutoffBackpressureKPa;
			final double hotGasZetaHx = message.hotGasHrsgZetaHx;
			final boolean enable528 = message.enable528;
			final boolean enable528Pressurized = message.enable528PressurizedRecipes;
			final boolean enableExpensive = message.enableExpensiveMode;
			final boolean ledgerForceUpgrade = message.ledgerForceUpgrade;
			final List<String> ledgerDisabledCopy = message.ledgerDisabled == null
					? null : new ArrayList<String>(message.ledgerDisabled);
			MakeNTMGreatAgain.proxy.scheduleClientTask(new Runnable() {
				@Override
				public void run() {
					// 单人/局域网房主客户端与服务端共享同一 JVM 静态配置，无需覆盖与重建
					if(MakeNTMGreatAgain.proxy.isIntegratedServerRunning()) {
						return;
					}
					RecipeSyncFallbackHook.applyRemoteAuthority(
							longProcessMode,
							sunsetTestMode,
							sunsetTestBaseY,
							hotGasKappa,
							hotGasRatedKPa,
							hotGasCutoffKPa,
							hotGasZetaHx,
							enable528,
							enable528Pressurized,
							enableExpensive,
							ledgerForceUpgrade,
							ledgerDisabledCopy);
				}
			});
			return null;
		}
	}
}
