package com.huisong.common.exception;

/**
 * 业务异常。
 *
 * 只用于"可预期的业务失败"（比如合同编号重复、状态不允许提交），
 * 别拿它接系统异常——系统异常交给全局处理器记 error 日志。
 *
 * @author 老周
 * @since 2026-10-06
 */
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 错误码，见 API-CONTRACT.md 第 6 节分段 */
    private final int code;

    /** 可选：随异常携带的业务数据（如 429 的 `retryAfter`），由全局处理器透传到 body.data。 */
    private final Object data;

    public BizException(String message) {
        this(500, message, null);
    }

    public BizException(int code, String message) {
        this(code, message, null);
    }

    public BizException(int code, String message, Object data) {
        super(message);
        this.code = code;
        this.data = data;
    }

    public BizException(String message, Throwable cause) {
        super(message, cause);
        this.code = 500;
        this.data = null;
    }

    public int getCode() {
        return code;
    }

    public Object getData() {
        return data;
    }
}
