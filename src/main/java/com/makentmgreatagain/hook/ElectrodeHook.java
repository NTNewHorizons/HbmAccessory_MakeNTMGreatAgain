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

	/**
	 * 替换 HBM 的 `getItem() == ModItems.arc_electrode` 判定。
	 * 传入 Object 以便描述符在混淆前后保持一致。
	 */
	public static boolean isArcElectrode(Object obj) {
		if (!(obj instanceof Item)) return false;
		Item item = (Item) obj;

		if (item == com.hbm.items.ModItems.arc_electrode) return true;

		Item cmb = com.makentmgreatagain.init.ModItems.cmb_electrode;
		return cmb != null && item == cmb;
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
