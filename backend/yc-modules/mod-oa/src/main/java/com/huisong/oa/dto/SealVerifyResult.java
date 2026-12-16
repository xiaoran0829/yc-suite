package com.huisong.oa.dto;

import java.io.Serializable;

/**
 * 电子签章-验签结果。
 *
 * @author 小林
 * @since 2026-10-07
 */
public class SealVerifyResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long sealId;

    /** 是否一致 */
    private boolean matched;

    /** 库里存留的摘要（验签基准），未签署时为 null */
    private String expected;

    /** 本次比对的摘要 */
    private String provided;

    public SealVerifyResult() {
    }

    public SealVerifyResult(Long sealId, boolean matched, String expected, String provided) {
        this.sealId = sealId;
        this.matched = matched;
        this.expected = expected;
        this.provided = provided;
    }

    public Long getSealId() {
        return sealId;
    }

    public void setSealId(Long sealId) {
        this.sealId = sealId;
    }

    public boolean isMatched() {
        return matched;
    }

    public void setMatched(boolean matched) {
        this.matched = matched;
    }

    public String getExpected() {
        return expected;
    }

    public void setExpected(String expected) {
        this.expected = expected;
    }

    public String getProvided() {
        return provided;
    }

    public void setProvided(String provided) {
        this.provided = provided;
    }
}
