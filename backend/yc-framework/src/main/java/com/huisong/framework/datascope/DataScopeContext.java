package com.huisong.framework.datascope;

/**
 * 本次请求的数据权限 SQL 片段（ThreadLocal）。
 *
 * 切面在进入被标注 service 方法前写入，方法结束后清掉；service 内通过
 * {@link DataScopeHelper#apply} 读取并注入查询条件。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public final class DataScopeContext {

    private static final ThreadLocal<String> SQL = new ThreadLocal<>();

    private DataScopeContext() {
    }

    public static void set(String sql) {
        SQL.set(sql);
    }

    /** @return 片段；{@code null} 表示不限（超管/档位1） */
    public static String get() {
        return SQL.get();
    }

    public static void clear() {
        SQL.remove();
    }
}
