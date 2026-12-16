package com.huisong.workflow.engine;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 会签收敛器（all / any / ratio · 纯逻辑）。
 *
 * 冻结签名（契约 §五.2）：
 * <pre>
 *   ConvergenceResult converged(String mode, BigDecimal ratio, int totalSigners, List&lt;Boolean&gt; decisions);
 * </pre>
 *
 * {@code decisions} **仅含已决布尔**（待决数 = {@code totalSigners - decisions.size()}）。
 * 收敛语义见 {@link #converged} 文档；拒签**不无脑短路**（除 {@code all}）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
public interface CounterSignConverger {

    /** 会签模式白名单（冻结常量，M2 meta 端点单一来源）。 */
    Set<String> MODES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("all", "any", "ratio")));

    /**
     * 判定会签是否收敛。
     *
     * <ul>
     *   <li>{@code all}：任一拒 → {@link ConvergenceResult#REJECT}；全同意（已决数==totalSigners）→ PASS；否则 PENDING（可短路）。</li>
     *   <li>{@code any}：任一同意 → PASS；全已决且无同意 → REJECT；否则 PENDING。</li>
     *   <li>{@code ratio}：通过数 ≥ ceil(totalSigners*ratio) → PASS；剩余待决已无法凑够通过门槛 → REJECT（提前判死）；否则 PENDING。</li>
     * </ul>
     *
     * @param mode         all / any / ratio
     * @param ratio        比例阈值（mode=ratio 时必填，取值 (0,1]）
     * @param totalSigners 应签总人数（&gt;0）
     * @param decisions    已决布尔列表（可能少于应签数；null 视作空）
     * @return 收敛结果
     */
    ConvergenceResult converged(String mode, BigDecimal ratio, int totalSigners, List<Boolean> decisions);
}
