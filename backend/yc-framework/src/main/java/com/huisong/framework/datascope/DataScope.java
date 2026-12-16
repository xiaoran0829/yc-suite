package com.huisong.framework.datascope;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 数据权限（行级）注解。
 *
 * 打在 service 查询方法上：切面按当前登录用户的角色 {@code yc_sys_role.data_scope} 生成 SQL 片段，
 * 方法内用 {@link DataScopeHelper#apply} 把它注入查询条件。支持档位：
 * 1 全部 / 2 本部门 / 3 本部门及以下 / 4 仅本人 / 5 自定义。
 *
 * 多角色取**并集**（任一角色含 1 即不限）；取不到用户或数据源时**一律拒绝可见数据**（`1 = 0`），
 * 保守策略：宁可少给，不可漏放。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DataScope {

    /**
     * 部门维度列。XML 里带别名写 {@code "d.dept_id"}；LambdaQueryWrapper 无别名写 {@code "dept_id"}。
     * 留空表示本查询不做部门维度过滤（表里没有部门列的，别硬写）。
     */
    String deptColumn() default "dept_id";

    /**
     * 归属人维度列（如 {@code "owner_id"} / {@code "u.create_by"}）。
     * 留空表示不做「仅本人」过滤。
     */
    String userColumn() default "owner_id";
}
