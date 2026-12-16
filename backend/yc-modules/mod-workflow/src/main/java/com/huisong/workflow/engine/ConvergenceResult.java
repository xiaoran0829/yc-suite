package com.huisong.workflow.engine;

/**
 * 会签收敛结果（冻结 · 契约 §五.2）。
 *
 * 三态：{@link #PENDING} 尚不可判定 / {@link #PASS} 已判定通过 / {@link #REJECT} 已判定否决。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
public enum ConvergenceResult {
    PENDING,
    PASS,
    REJECT
}
