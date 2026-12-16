package com.huisong.common.constant;

/**
 * 全局常量。
 *
 * 只放跨模块通用的；单一业务域的常量放各自模块的 constant 里，别都堆这。
 *
 * @author 老周
 * @since 2026-10-06
 */
public final class CommonConstants {

    private CommonConstants() {
    }

    /** 逻辑删除：未删除 */
    public static final int NOT_DELETED = 0;

    /** 逻辑删除：已删除 */
    public static final int DELETED = 1;

    /** 通用启用状态 */
    public static final int STATUS_ENABLED = 1;

    /** 通用停用状态 */
    public static final int STATUS_DISABLED = 0;

    /** 分页上限，超过按上限走，防止前端传个大数把库拖垮 */
    public static final int MAX_PAGE_SIZE = 200;

    /** 默认租户（V1.0 单租户，字段预留） */
    public static final long DEFAULT_TENANT = 0L;

    /** 请求头：认证令牌 */
    public static final String HEADER_AUTHORIZATION = "Authorization";

    /** 令牌前缀 */
    public static final String TOKEN_PREFIX = "Bearer ";

    /** 请求头：链路追踪 */
    public static final String HEADER_TRACE_ID = "X-Trace-Id";
}
