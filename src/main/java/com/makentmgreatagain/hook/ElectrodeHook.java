package com.makentmgreatagain.hook;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * 被 ASM 注入的代码在运行时调用。
 *
 * 本类不属于 coremod（不在 TransformerExclusions 范围内），
 * 由 LaunchClassLoader 加载，因此可以正常引用 Minecraft 与 HBM 的类。
 *
 * 【关键设计：参数一律用 Object】
 * 打包发布时 ForgeGradle 的 reobf 会把本类方法签名里的 Minecraft 类型
 * 换成 SRG 名：isArcElectrode(Item) 会变成 isArcElectrode(adb)，
 * 描述符从 (Lnet/minecraft/item/Item;)Z 变成 (Ladb;)Z。
 * 而 ArcFurnaceTransformer 注入指令时写的描述符是硬编码字符串，reobf 不会去改它，
 * 两边一旦对不上，进游戏就是 NoSuchMethodError。
 * 用 Object 作参数后，描述符恒为 (Ljava/lang/Object;)Z —— java.lang 不参与混淆，
 * 开发环境与发布环境完全一致，这才是能同时兼容两者的唯一稳妥写法。
 * 调用点压入的是 Item / ItemStack，作为 Object 的子类型传入，字节码校验同样通过。
 */
public class ElectrodeHook {

	/** 临时哨兵 metadata：仅用于在电弧炉 process() 内识别刚刚烧毁的锆钛电极并在方法返回前替换为专属熔化态。 */
	private static final int BURNT_ZIRCALOY_SENTINEL = 777;

	/**
	 * 替换 HBM 的 `getItem() == ModItems.arc_electrode` 判定。
	 * 传入 Object 以便描述符在混淆前后保持一致。
	 */
	public static boolean isArcElectrode(Object obj) {
		if (!(obj instanceof Item)) return false;
		Item item = (Item) obj;

		if (item == com.hbm.items.ModItems.arc_electrode) return true;

		Item cmb = com.makentmgreatagain.init.ModItems.cmb_electrode;
		if (cmb != null && item == cmb) return true;

		Item zirc = com.makentmgreatagain.init.ModItems.zircaloy_ti_electrode;
		return zirc != null && item == zirc;
	}

	/**
	 * 替换 HBM 的 `getItem() == ModItems.arc_electrode_burnt` 判定（供大电弧炉显示耗尽电极 3D 状态）。
	 */
	public static boolean isBurntArcElectrode(Object obj) {
		if (!(obj instanceof Item)) return false;
		Item item = (Item) obj;

		if (item == com.hbm.items.ModItems.arc_electrode_burnt) return true;

		Item zircBurnt = com.makentmgreatagain.init.ModItems.zircaloy_ti_electrode_burnt;
		return zircBurnt != null && item == zircBurnt;
	}

	/**
	 * 判断是否为 CMB 电极，用于短路耐久计算（CMB 电极永不磨损）。
	 */
	public static boolean isCmbElectrode(Object obj) {
		if (!(obj instanceof ItemStack)) return false;
		ItemStack stack = (ItemStack) obj;

		Item cmb = com.makentmgreatagain.init.ModItems.cmb_electrode;
		return cmb != null && stack.getItem() == cmb;
	}

	/**
	 * 统一处理附属自定义电极在 HBM 大型电弧炉中的磨损判定：
	 * <ul>
	 *   <li>{@code -1}：非本附属自定义电极，继续执行原版 {@code ItemArcElectrode.damage}；</li>
	 *   <li>{@code 0}：自定义电极未烧毁（CMB 永不磨损，或锆钛电极耐久尚未耗尽），返回 {@code false}；</li>
	 *   <li>{@code 1}：自定义电极耐久耗尽，打上哨兵 meta 后返回 {@code true}，由 {@link #convertBurntElectrodes} 替换为专属熔化态。</li>
	 * </ul>
	 */
	public static int damageCustomElectrode(Object obj) {
		if (!(obj instanceof ItemStack)) return -1;
		ItemStack stack = (ItemStack) obj;
		Item item = stack.getItem();
		if (item == null) return -1;

		Item cmb = com.makentmgreatagain.init.ModItems.cmb_electrode;
		if (cmb != null && item == cmb) return 0;

		Item zirc = com.makentmgreatagain.init.ModItems.zircaloy_ti_electrode;
		if (zirc != null && item == zirc) {
			if (com.makentmgreatagain.items.ItemZircaloyElectrode.damageElectrode(stack)) {
				stack.setItemDamage(BURNT_ZIRCALOY_SENTINEL);
				return 1;
			}
			return 0;
		}
		return -1;
	}

	/**
	 * 在 {@code TileEntityMachineArcFurnaceLarge.process()} 返回前执行：
	 * 把刚烧毁并带有哨兵 meta 的焦电极槽位立即替换为 {@code zircaloy_ti_electrode_burnt}。
	 */
	public static void convertBurntElectrodes(Object teObj) {
		if (!(teObj instanceof com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge)) return;
		Item zircBurnt = com.makentmgreatagain.init.ModItems.zircaloy_ti_electrode_burnt;
		if (zircBurnt == null) return;
		com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge te =
				(com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge) teObj;
		if (te.slots == null) return;
		for (int i = 0; i < 3 && i < te.slots.length; i++) {
			ItemStack s = te.slots[i];
			if (s != null && s.getItem() == com.hbm.items.ModItems.arc_electrode_burnt
					&& s.getItemDamage() == BURNT_ZIRCALOY_SENTINEL) {
				te.slots[i] = new ItemStack(zircBurnt, 1, 0);
			}
		}
	}

	/**
	 * 判断是否为可入炉控温加热的定制锻刀剑胚（放行电弧炉 4×5 熔炼槽位 SlotArcFurnace.isItemValid）。
	 */
	public static boolean isHeatableForgeSword(Object obj) {
		if (!(obj instanceof ItemStack)) return false;
		return com.makentmgreatagain.forgesword.ItemCustomForgeSword.isHeatable((ItemStack) obj);
	}

	public static boolean hasHeatableForgeSword(Object teObj) {
		if (!(teObj instanceof com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge)) return false;
		com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge te =
				(com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge) teObj;
		if (te.slots == null) return false;
		int max = Math.min(24, te.slots.length - 1);
		for (int i = 5; i <= max; i++) {
			if (te.slots[i] != null && com.makentmgreatagain.forgesword.ItemCustomForgeSword.isHeatable(te.slots[i])) {
				return true;
			}
		}
		return false;
	}

	/** 判断大电弧炉指定槽位是否为正在加热/待加热的定制锻刀剑胚，防止物流系统/漏斗/AE2 提前抽走。 */
	public static boolean isSlotHeatableForgeSword(Object teObj, int slot) {
		if (!(teObj instanceof com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge)) return false;
		com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge te =
				(com.hbm.tileentity.machine.TileEntityMachineArcFurnaceLarge) teObj;
		if (te.slots == null || slot < 0 || slot >= te.slots.length) return false;
		return com.makentmgreatagain.forgesword.ItemCustomForgeSword.isHeatable(te.slots[slot]);
	}
}
