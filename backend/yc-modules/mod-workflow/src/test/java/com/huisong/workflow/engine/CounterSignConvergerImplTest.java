package com.huisong.workflow.engine;

import com.huisong.common.exception.BizException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 会签收敛器单测（all / any / ratio · 三态）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
class CounterSignConvergerImplTest {

    private final CounterSignConverger converger = new CounterSignConvergerImpl();

    @Test
    @DisplayName("all：全同意→PASS；有拒→REJECT；未决→PENDING")
    void modeAll() {
        assertEquals(ConvergenceResult.PASS, converger.converged("all", null, 2, Arrays.asList(true, true)));
        assertEquals(ConvergenceResult.REJECT, converger.converged("all", null, 2, Arrays.asList(true, false)));
        assertEquals(ConvergenceResult.PENDING, converger.converged("all", null, 3, Arrays.asList(true, true)));
    }

    @Test
    @DisplayName("any：任一同意→PASS；全已决且无同意→REJECT；否则 PENDING")
    void modeAny() {
        assertEquals(ConvergenceResult.PASS, converger.converged("any", null, 3, Arrays.asList(false, true)));
        assertEquals(ConvergenceResult.REJECT, converger.converged("any", null, 2, Arrays.asList(false, false)));
        assertEquals(ConvergenceResult.PENDING, converger.converged("any", null, 3, Collections.singletonList(false)));
        assertEquals(ConvergenceResult.PENDING, converger.converged("any", null, 3, Collections.emptyList()));
    }

    @Test
    @DisplayName("ratio：达到门槛→PASS；剩余判死→REJECT；否则 PENDING")
    void modeRatio() {
        BigDecimal r = new BigDecimal("0.66"); // total3 -> 门槛 ceil(1.98)=2
        assertEquals(ConvergenceResult.PASS, converger.converged("ratio", r, 3, Arrays.asList(true, true)));
        assertEquals(ConvergenceResult.PENDING, converger.converged("ratio", r, 3, Arrays.asList(true, false)));
        assertEquals(ConvergenceResult.PENDING, converger.converged("ratio", r, 3, Collections.singletonList(true)));
        // passes0 + pending1 < 2 -> 判死
        assertEquals(ConvergenceResult.REJECT, converger.converged("ratio", r, 3, Arrays.asList(false, false)));
        // passes1 + pending0 =1 <2 -> 判死
        assertEquals(ConvergenceResult.REJECT, converger.converged("ratio", r, 3, Arrays.asList(true, false, false)));
    }

    @Test
    @DisplayName("ratio=0.5 半数通过即可 PASS")
    void modeRatioHalf() {
        BigDecimal r = new BigDecimal("0.5");
        assertEquals(ConvergenceResult.PASS, converger.converged("ratio", r, 4, Arrays.asList(true, true)));
        assertEquals(ConvergenceResult.PENDING, converger.converged("ratio", r, 4, Arrays.asList(true, false, false)));
    }

    @Test
    @DisplayName("非法模式/入参显式报错")
    void invalid() {
        assertThrows(BizException.class, () -> converger.converged("allx", null, 2, Collections.emptyList()));
        assertThrows(BizException.class, () -> converger.converged("all", null, 0, Collections.emptyList()));
        assertThrows(BizException.class, () -> converger.converged("ratio", null, 3, Collections.emptyList()));
        assertThrows(BizException.class, () -> converger.converged("ratio", new BigDecimal("1.5"), 3, Collections.emptyList()));
        assertThrows(BizException.class, () -> converger.converged("all", null, 1, Arrays.asList(true, true)));
    }
}
