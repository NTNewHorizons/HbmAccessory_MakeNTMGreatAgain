package com.makentmgreatagain.hook;

import com.makentmgreatagain.europa.entity.IVomitResistant;

/**
 * 供 coremod 注入 HBM 呕吐判断的桥接方法。
 */
public final class RadiationVomitHook {

	private RadiationVomitHook() {
	}

	public static boolean suppressVomit(Object entity) {
		return entity instanceof IVomitResistant;
	}
}
