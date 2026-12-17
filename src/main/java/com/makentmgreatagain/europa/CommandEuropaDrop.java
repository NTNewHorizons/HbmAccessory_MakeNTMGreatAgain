package com.makentmgreatagain.europa;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * 欧罗巴轨道高空物资投放管理/调试指令：{@code /europadrop <status|now|stage 1|2|3|reset>}。
 */
public class CommandEuropaDrop extends CommandBase {

	@Override
	public String getCommandName() {
		return "europadrop";
	}

	@Override
	public String getCommandUsage(ICommandSender sender) {
		return "/europadrop <status|now|stage 1|2|3|reset>";
	}

	@Override
	public int getRequiredPermissionLevel() {
		return 2;
	}

	@Override
	public void processCommand(ICommandSender sender, String[] args) {
		World world = sender.getEntityWorld();
		if((world == null || !EuropaLostMode.isEuropaWorld(world)) && !(sender instanceof EntityPlayer)) {
			MinecraftServer srv = MinecraftServer.getServer();
			if(srv != null && srv.worldServers != null) {
				for(int i = 0; i < srv.worldServers.length; i++) {
					WorldServer ws = srv.worldServers[i];
					if(ws != null && EuropaLostMode.isEuropaWorld(ws)) {
						world = ws;
						break;
					}
				}
			}
		}
		if(world == null || !EuropaLostMode.isEuropaWorld(world)) {
			sender.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.beacon.wrong_dim"));
			return;
		}
		if(args == null || args.length == 0 || "status".equalsIgnoreCase(args[0])) {
			if(sender instanceof EntityPlayer) {
				EuropaSupplyDropManager.sendStatusToPlayer(world, (EntityPlayer) sender);
			} else {
				EuropaSupplyDropManager.DropData d = EuropaSupplyDropManager.get(world);
				sender.addChatMessage(new ChatComponentText(
						"Stage=" + d.stage + " S1=" + d.stage1Sent + "/" + EuropaSupplyDropManager.STAGE1_MAX
						+ " S2=" + d.stage2Sent + "/" + EuropaSupplyDropManager.STAGE2_MAX
						+ " S3=" + d.stage3Sent + "/" + EuropaSupplyDropManager.STAGE3_MAX
						+ " Pending=" + (d.pendingStage1 + d.pendingStage2)
						+ " NextTicks=" + d.ticksUntilNextDrop));
			}
			return;
		}

		String sub = args[0].toLowerCase();
		if("now".equals(sub)) {
			EuropaSupplyDropManager.DropData d = EuropaSupplyDropManager.get(world);
			boolean ok = EuropaSupplyDropManager.tryExecuteDrop(world, d, true);
			if(!ok) {
				sender.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.cmd.now_failed"));
			}
		} else if("stage".equals(sub) && args.length >= 2) {
			int target = parseIntBounded(sender, args[1], 1, 3);
			EuropaSupplyDropManager.DropData d = EuropaSupplyDropManager.get(world);
			if(target > d.stage) {
				EuropaSupplyDropManager.advanceToStage(world, d, target);
			} else {
				d.stage = target;
				d.finished = false;
				d.stageCapNotified = false;
				d.markDirty();
				sender.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.cmd.stage_set",
						Integer.valueOf(target)));
			}
		} else if("reset".equals(sub)) {
			EuropaSupplyDropManager.reset(world);
			sender.addChatMessage(new ChatComponentTranslation("mnga.europa.drop.cmd.reset"));
		} else {
			sender.addChatMessage(new ChatComponentText(getCommandUsage(sender)));
		}
	}
}
