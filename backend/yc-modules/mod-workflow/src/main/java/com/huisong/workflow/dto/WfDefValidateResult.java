package com.huisong.workflow.dto;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 流程定义校验结果。
 *
 * 校验接口不抛异常、不写库，把错误一次性列全，供前端编辑器侧边提示。
 *
 * @author 老周
 * @since 2026-10-14
 */
public class WfDefValidateResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean valid;

    private List<String> errors;

    public WfDefValidateResult() {
    }

    public WfDefValidateResult(boolean valid, List<String> errors) {
        this.valid = valid;
        this.errors = errors == null ? Collections.emptyList() : errors;
    }

    public static WfDefValidateResult of(List<String> errors) {
        boolean ok = errors == null || errors.isEmpty();
        return new WfDefValidateResult(ok, errors);
    }

    public boolean isValid() {
        return valid;
    }

    public void setValid(boolean valid) {
        this.valid = valid;
    }

    public List<String> getErrors() {
        return errors;
    }

    public void setErrors(List<String> errors) {
        this.errors = errors;
    }
}
