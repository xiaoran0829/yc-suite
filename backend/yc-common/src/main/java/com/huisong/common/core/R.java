package com.huisong.common.core;

import java.io.Serializable;

/**
 * 统一接口返回体。
 *
 * 全站所有接口都返回它，前端只认 code==200 判断成功，
 * 别再各写各的 { success: true }（历史项目踩过这个坑，前端要写一堆兼容）。
 *
 * @author 老周
 * @since 2026-10-06
 */
public class R<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 业务状态码，200 成功 */
    private int code;

    /** 提示信息 */
    private String msg;

    /** 业务数据 */
    private T data;

    /** 链路追踪号，排查问题时让前端带上 */
    private String traceId;

    public R() {
    }

    public R(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    public static <T> R<T> ok() {
        return new R<>(200, "操作成功", null);
    }

    public static <T> R<T> ok(T data) {
        return new R<>(200, "操作成功", data);
    }

    public static <T> R<T> ok(String msg, T data) {
        return new R<>(200, msg, data);
    }

    public static <T> R<T> fail(String msg) {
        return new R<>(500, msg, null);
    }

    public static <T> R<T> fail(int code, String msg) {
        return new R<>(code, msg, null);
    }

    /** 业务失败 + 附带 data（如 429 的 `data.retryAfter`）。 */
    public static <T> R<T> fail(int code, String msg, T data) {
        return new R<>(code, msg, data);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }
}
