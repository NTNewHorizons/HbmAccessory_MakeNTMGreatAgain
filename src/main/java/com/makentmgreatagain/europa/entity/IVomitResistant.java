package com.makentmgreatagain.europa.entity;

/**
 * 标记欧罗巴原生生物不参与 HBM 的呕吐演出。
 * <p>
 * 通过 {@code RadiationVomitHook} 注入 HBM 的 canVomit 判断，
 * 只抑制呕吐，不改变辐射伤害或其它免疫逻辑。
 * </p>
 */
public interface IVomitResistant {
}
