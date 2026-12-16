package com.huisong.oa.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 电子签章摘要工具单测（纯逻辑，不连库）。
 *
 * 重点覆盖「验签一致 / 不一致」两条基本路径。
 *
 * @author 小林
 * @since 2026-10-07
 */
class SealHashTest {

    private static final String ABC_SHA256 =
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test
    @DisplayName("sha256Hex：已知向量 abc")
    void sha256Hex_knownVector() {
        assertEquals(ABC_SHA256, SealHash.sha256Hex("abc"));
        assertEquals(ABC_SHA256, SealHash.sha256Hex("abc".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertNull(SealHash.sha256Hex((String) null));
        assertNull(SealHash.sha256Hex((byte[]) null));
    }

    @Test
    @DisplayName("验签一致：相同摘要 → true（含大小写/空白容忍）")
    void matches_consistent() {
        assertTrue(SealHash.matches(ABC_SHA256, ABC_SHA256));
        assertTrue(SealHash.matches(ABC_SHA256, " " + ABC_SHA256.toUpperCase() + " "));
    }

    @Test
    @DisplayName("验签不一致：不同摘要 → false")
    void matches_inconsistent() {
        assertFalse(SealHash.matches(ABC_SHA256, "deadbeef"));
        assertFalse(SealHash.matches(ABC_SHA256, SealHash.sha256Hex("abcd")));
    }

    @Test
    @DisplayName("验签边界：任一方为空/空白 → false")
    void matches_blank() {
        assertFalse(SealHash.matches(null, ABC_SHA256));
        assertFalse(SealHash.matches(ABC_SHA256, null));
        assertFalse(SealHash.matches("   ", ABC_SHA256));
        assertFalse(SealHash.matches(ABC_SHA256, ""));
    }
}
