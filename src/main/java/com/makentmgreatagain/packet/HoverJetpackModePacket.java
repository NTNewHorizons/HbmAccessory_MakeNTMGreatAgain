package com.makentmgreatagain.packet;

import com.hbm.handler.ArmorModHandler;
import com.makentmgreatagain.items.ItemHoverJetPack;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

/**
 * 悬浮作业背包模式切换协议（一对包）。
 *
 * Request（客户端→服务端）：玩家按下了模式键，请求翻转。
 * Ack（服务端→客户端）：服务端定位并写入权威模式后回发，客户端据此刷新显示。
 * 客户端不预改值，以服务端结果为准，避免双端不一致。
 *
 * 线程模型：1.7.10 的 SimpleNetworkWrapper handler 跑在 netty 线程，而本版本 Forge
 * 没有 addScheduledTask / getWorldThread 可用，所以服务端工作体入队，
 * 由 {@link ServerTaskPump} 在每个服务端 tick 里搬回主线程执行。
 */
public class HoverJetpackModePacket {

	/** netty 线程投递、服务端主线程执行的任务队列 */
	private static final int MAX_PENDING_TASKS = 256;
	private static final int MAX_TASKS_PER_TICK = 32;
	private static final BlockingQueue<Runnable> MAIN_THREAD_TASKS =
			new ArrayBlockingQueue<Runnable>(MAX_PENDING_TASKS);

	private static boolean schedule(Runnable task) {
		return task != null && MAIN_THREAD_TASKS.offer(task);
	}

	/** 服务端 tick 泵：把队列里的任务搬回主线程执行。由 CommonProxy 注册到 FML 总线。 */
	public static class ServerTaskPump {
		@cpw.mods.fml.common.eventhandler.SubscribeEvent
		public void onServerTick(TickEvent.ServerTickEvent event) {
			if(event.phase != TickEvent.Phase.END) return;
			Runnable task;
			for(int i = 0; i < MAX_TASKS_PER_TICK && (task = MAIN_THREAD_TASKS.poll()) != null; i++) {
				try {
					task.run();
				} catch(Throwable t) {
					com.makentmgreatagain.MakeNTMGreatAgain.LOG.error("Queued jetpack packet task failed", t);
				}
			}
		}
	}

	/** C → S：请求切换 */
	public static class Request implements IMessage {
		public Request() { }
		@Override public void fromBytes(ByteBuf buf) { }
		@Override public void toBytes(ByteBuf buf) { }
	}

	/** S → C：回发权威模式（0 矢量 / 1 悬浮） */
	public static class Ack implements IMessage {

		public int mode;

		public Ack() { }
		public Ack(int mode) { this.mode = mode; }

		@Override
		public void fromBytes(ByteBuf buf) { this.mode = buf.readByte(); }
		@Override
		public void toBytes(ByteBuf buf) { buf.writeByte(this.mode); }
	}

	/** 服务端处理：定位玩家身上的悬浮背包，翻转模式并回发 */
	public static class HandlerServer implements IMessageHandler<Request, IMessage> {

		@Override
		public IMessage onMessage(Request msg, final MessageContext ctx) {

			if (ctx.side != Side.SERVER) return null;

			final EntityPlayer player = ctx.getServerHandler().playerEntity;
			if (player == null) return null;

			// 包体工作体：入队，由 ServerTaskPump 在服务端主线程执行
			schedule(new Runnable() {
				@Override
				public void run() {
					int mode = applyToggle(player);
					if(mode < 0) return;

					inform(player, mode);
					if(player instanceof net.minecraft.entity.player.EntityPlayerMP) {
						com.makentmgreatagain.init.ModNetwork.NETWORK.sendTo(new Ack(mode),
								(net.minecraft.entity.player.EntityPlayerMP) player);
					}
				}
			});

			return null;
		}

		/** 定位背包并翻转模式；返回新模式，没找到返回 -1。只在主线程调用。 */
		private static int applyToggle(EntityPlayer player) {

			ItemStack chest = player.getCurrentArmor(2);     // 2 = 胸甲槽

			if (chest != null && chest.getItem() instanceof ItemHoverJetPack) {
				// 单穿
				int mode = toggle(chest);
				player.inventoryContainer.detectAndSendChanges();
				return mode;
			}
			if (chest != null && ArmorModHandler.hasMods(chest)) {
				// 装在胸甲里：pryMods 得到的是副本，改完必须 applyMod 写回
				ItemStack[] mods = ArmorModHandler.pryMods(chest);
				ItemStack jet = mods == null ? null : mods[ArmorModHandler.plate_only];
				if (jet == null || !(jet.getItem() instanceof ItemHoverJetPack)) return -1;
				int mode = toggle(jet);
				ArmorModHandler.applyMod(chest, jet);
				player.inventoryContainer.detectAndSendChanges();
				return mode;
			}
			// 没穿在身上：允许改揣在物品栏里的那件
			ItemStack held = findInInventory(player);
			if (held == null) return -1;
			int mode = toggle(held);
			player.inventoryContainer.detectAndSendChanges();
			return mode;
		}

		/** 切换成功后在左上角提示（复用 HBM 的背包提示槽 ID_JETPACK，与 C 键开关同位置） */
		private static void inform(EntityPlayer player, int mode) {

			if (!(player instanceof net.minecraft.entity.player.EntityPlayerMP)) return;

			net.minecraft.util.IChatComponent msg = new net.minecraft.util.ChatComponentTranslation(
					mode == ItemHoverJetPack.MODE_HOVER
							? "mnga.hover_jetpack.hud.hover"
							: "mnga.hover_jetpack.hud.vector");

			com.hbm.packet.PacketDispatcher.wrapper.sendTo(
					new com.hbm.packet.toclient.PlayerInformPacket(msg, com.hbm.main.MainRegistry.proxy.ID_JETPACK, 2000),
					(net.minecraft.entity.player.EntityPlayerMP) player);
		}

		private static int toggle(ItemStack stack) {
			int next = ItemHoverJetPack.getMode(stack) == ItemHoverJetPack.MODE_HOVER
					? ItemHoverJetPack.MODE_VECTORIZED : ItemHoverJetPack.MODE_HOVER;
			ItemHoverJetPack.setMode(stack, next);
			return next;
		}

		private static ItemStack findInInventory(EntityPlayer player) {
			for (ItemStack s : player.inventory.mainInventory) {
				if (s != null && s.getItem() instanceof ItemHoverJetPack) return s;
			}
			return null;
		}
	}

	/** 客户端处理：把权威模式写回本地那份背包（tooltip 下一帧即正确） */
	public static class HandlerClient implements IMessageHandler<Ack, IMessage> {

		@Override
		public IMessage onMessage(Ack msg, MessageContext ctx) {
			if (ctx.side == Side.CLIENT && msg != null) {
				final int mode = msg.mode;
				// 经 SidedProxy 投递回客户端主线程执行，既避免 Netty IO 线程并发改背包 NBT，
				// 也避免在本类放 @SideOnly(CLIENT) 内部类触发专用服务端校验失败
				com.makentmgreatagain.MakeNTMGreatAgain.proxy.scheduleClientTask(new Runnable() {
					@Override
					public void run() {
						com.makentmgreatagain.MakeNTMGreatAgain.proxy.applyHoverJetpackModeAck(mode);
					}
				});
			}
			return null;
		}
	}
}
