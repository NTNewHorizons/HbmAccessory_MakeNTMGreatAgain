package com.makentmgreatagain.europa;

import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * 欧罗巴渊潮（Europa Centipede Tide）管理与调试指令：
 * {@code /europatide <start [1|2|3]|stop|status>}。
 */
public class CommandEuropaTide extends CommandBase {

	@Override
	public String getCommandName() {
		return "europatide";
	}

	@Override
	public String getCommandUsage(ICommandSender sender) {
		return "/europatide <start [1|2|3]|stop|status>";
	}

	@Override
	public int getRequiredPermissionLevel() {
		return 2;
	}

	@Override
	@SuppressWarnings("rawtypes")
	public List addTabCompletionOptions(ICommandSender sender, String[] args) {
		if(args == null || args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "start", "stop", "status" });
		}
		if(args.length == 2 && "start".equalsIgnoreCase(args[0])) {
			return getListOfStringsMatchingLastWord(args, new String[] { "1", "2", "3" });
		}
		return null;
	}

	@Override
	public void processCommand(ICommandSender sender, String[] args) {
		World world = resolveEuropaWorld(sender);
		if(world == null) {
			sender.addChatMessage(new ChatComponentTranslation("mnga.europa.tide.cmd.wrong_dim"));
			return;
		}

		if(args == null || args.length == 0 || "status".equalsIgnoreCase(args[0])) {
			sendStatus(sender, world);
			return;
		}

		String sub = args[0].toLowerCase();
		if("start".equals(sub)) {
			int tierOverride = 0;
			if(args.length >= 2) {
				tierOverride = parseIntBounded(sender, args[1], 1, 3);
			}
			EntityPlayer preferred = (sender instanceof EntityPlayer) ? (EntityPlayer) sender : null;
			int waves = EuropaCentipedeTideManager.forceStartTide(world, tierOverride, preferred);
			if(waves == -1) {
				sender.addChatMessage(new ChatComponentTranslation("mnga.europa.tide.cmd.already_active"));
			} else if(waves <= 0) {
				sender.addChatMessage(new ChatComponentTranslation("mnga.europa.tide.cmd.no_target"));
			} else {
				EuropaCentipedeTideManager.TideData data = EuropaCentipedeTideManager.get(world);
				sender.addChatMessage(new ChatComponentTranslation(
						"mnga.europa.tide.cmd.started",
						Integer.valueOf(data.activeTier),
						Integer.valueOf(waves),
						Integer.valueOf(data.lastWaveSpawnedCount)));
			}
		} else if("stop".equals(sub)) {
			int cleared = EuropaCentipedeTideManager.forceStopTide(world);
			if(cleared < 0) {
				sender.addChatMessage(new ChatComponentTranslation("mnga.europa.tide.cmd.not_active"));
			} else {
				sender.addChatMessage(new ChatComponentTranslation(
						"mnga.europa.tide.cmd.stopped",
						Integer.valueOf(cleared)));
			}
		} else {
			sender.addChatMessage(new ChatComponentText(getCommandUsage(sender)));
		}
	}

	private static World resolveEuropaWorld(ICommandSender sender) {
		World world = sender.getEntityWorld();
		if(world != null && EuropaLostMode.isEuropaWorld(world)) {
			return world;
		}
		if(!(sender instanceof EntityPlayer)) {
			MinecraftServer srv = MinecraftServer.getServer();
			if(srv != null && srv.worldServers != null) {
				for(int i = 0; i < srv.worldServers.length; i++) {
					WorldServer ws = srv.worldServers[i];
					if(ws != null && EuropaLostMode.isEuropaWorld(ws)) {
						return ws;
					}
				}
			}
		}
		return null;
	}

	private static void sendStatus(ICommandSender sender, World world) {
		EuropaCentipedeTideManager.TideData d = EuropaCentipedeTideManager.get(world);
		if(d.tideActive) {
			int alive = EuropaCentipedeTideManager.countAndPruneAliveTracked(world, d);
			sender.addChatMessage(new ChatComponentTranslation(
					"mnga.europa.tide.cmd.status_active",
					Integer.valueOf(d.activeTier),
					Integer.valueOf(d.currentWave),
					Integer.valueOf(d.totalWaves),
					Integer.valueOf(alive),
					Integer.valueOf(d.lastWaveSpawnedCount),
					Integer.valueOf(d.completedTides)));
		} else if(d.ticksUntilNextTide <= 0) {
			sender.addChatMessage(new ChatComponentTranslation(
					"mnga.europa.tide.cmd.status_wait",
					Integer.valueOf(d.completedTides),
					Integer.valueOf(d.waitingForAcidRainTicks),
					Integer.valueOf(EuropaCentipedeTideManager.MAX_WAIT_FOR_RAIN_TICKS)));
		} else {
			sender.addChatMessage(new ChatComponentTranslation(
					"mnga.europa.tide.cmd.status_cd",
					Integer.valueOf(d.completedTides),
					Integer.valueOf(d.ticksUntilNextTide)));
		}
	}
}
