package com.huisong.workflow.engine;

import com.huisong.common.exception.BizException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;

/**
 * 会签收敛器实现（纯逻辑，无状态）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
@Component
public class CounterSignConvergerImpl implements CounterSignConverger {

    @Override
    public ConvergenceResult converged(String mode, BigDecimal ratio, int totalSigners, List<Boolean> decisions) {
        if (mode == null || !MODES.contains(mode)) {
            throw new BizException(400, "不支持的会签模式：" + mode + "（白名单：" + MODES + "）");
        }
        if (totalSigners <= 0) {
            throw new BizException(400, "会签应签人数必须大于 0，实际：" + totalSigners);
        }
        List<Boolean> d = decisions == null ? Collections.emptyList() : decisions;
        if (d.size() > totalSigners) {
            throw new BizException(400, "已决数(" + d.size() + ")超过应签人数(" + totalSigners + ")");
        }

        int decided = 0;
        int approved = 0;
        int rejected = 0;
        for (Boolean b : d) {
            if (b == null) {
                throw new BizException(400, "会签决策列表存在 null 项");
            }
            decided++;
            if (b) {
                approved++;
            } else {
                rejected++;
            }
        }
        int pending = totalSigners - decided;

        switch (mode) {
            case "all":
                // 任一拒 → 直接否决；全同意（已决==总数）→ 通过；否则待定
                if (rejected > 0) {
                    return ConvergenceResult.REJECT;
                }
                return decided >= totalSigners ? ConvergenceResult.PASS : ConvergenceResult.PENDING;
            case "any":
                // 任一同意 → 通过；全已决且无同意 → 否决；否则待定
                if (approved > 0) {
                    return ConvergenceResult.PASS;
                }
                return decided >= totalSigners ? ConvergenceResult.REJECT : ConvergenceResult.PENDING;
            case "ratio":
                if (ratio == null) {
                    throw new BizException(400, "会签模式 ratio 必须指定 ratio 阈值");
                }
                if (ratio.compareTo(BigDecimal.ZERO) <= 0 || ratio.compareTo(BigDecimal.ONE) > 0) {
                    throw new BizException(400, "会签 ratio 必须落在 (0,1]，实际：" + ratio.toPlainString());
                }
                // 通过门槛 = ceil(totalSigners * ratio)
                int threshold = new BigDecimal(totalSigners).multiply(ratio)
                        .setScale(0, RoundingMode.CEILING).intValue();
                if (approved >= threshold) {
                    return ConvergenceResult.PASS;
                }
                // 提前判死：剩余待决全部同意也凑不够门槛
                if (approved + pending < threshold) {
                    return ConvergenceResult.REJECT;
                }
                return ConvergenceResult.PENDING;
            default:
                throw new BizException(400, "不支持的会签模式：" + mode);
        }
    }
}
