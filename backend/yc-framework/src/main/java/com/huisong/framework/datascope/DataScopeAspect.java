package com.huisong.framework.datascope;

import com.huisong.common.security.TenantContext;
import com.huisong.framework.security.SecurityUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 数据权限切面：把登录用户的数据范围翻译成一段 SQL 片段。
 *
 * 设计要点：
 * <ul>
 *   <li>片段由框架生成、**只含数据库里的 Long ID**，不接受任何前端入参，因此可安全拼接（同 PERMISSION-MATRIX §5 约定）。</li>
 *   <li>多角色取并集；任一角色为 1（全部）则不限制。</li>
 *   <li>取不到登录用户 / 数据源未装配 / 条件为空 → `1 = 0`（拒绝可见），并 WARN 记录。</li>
 *   <li>嵌套调用沿用外层片段（`@DataScope` 方法内部再调另一个 `@DataScope` 方法时不会重复改写）。</li>
 * </ul>
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Aspect
@Order(1)
@Component
public class DataScopeAspect {

    private static final Logger log = LoggerFactory.getLogger(DataScopeAspect.class);

    /** 档位：全部 */
    static final int SCOPE_ALL = 1;
    /** 档位：本部门 */
    static final int SCOPE_DEPT = 2;
    /** 档位：本部门及以下 */
    static final int SCOPE_DEPT_TREE = 3;
    /** 档位：仅本人 */
    static final int SCOPE_SELF = 4;
    /** 档位：自定义部门集合 */
    static final int SCOPE_CUSTOM = 5;

    private static final String DENY = " 1 = 0";

    private final ObjectProvider<DataScopeProvider> providerHolder;

    public DataScopeAspect(ObjectProvider<DataScopeProvider> providerHolder) {
        this.providerHolder = providerHolder;
    }

    @Around("@annotation(dataScope)")
    public Object around(ProceedingJoinPoint point, DataScope dataScope) throws Throwable {
        if (DataScopeContext.get() != null) {
            // 嵌套：外层已经算好，直接用
            return point.proceed();
        }
        DataScopeContext.set(build(dataScope));
        try {
            return point.proceed();
        } finally {
            DataScopeContext.clear();
        }
    }

    /**
     * 生成数据权限片段。
     *
     * @return {@code null} 表示不限；非空即注入条件（最差是 {@code 1 = 0}）
     */
    String build(DataScope dataScope) {
        if (TenantContext.isPlatformAdmin()) {
            // 平台超管跨租户视角下不受目标租户数据权限限制（仍受租户隔离条件约束）
            return null;
        }
        Long userId = SecurityUtils.currentUserId();
        if (userId == null) {
            log.warn("数据权限：请求无登录用户，拒绝可见数据");
            return DENY;
        }
        DataScopeProvider provider = providerHolder.getIfAvailable();
        if (provider == null) {
            log.warn("数据权限：数据源未装配（mod-system 未引入？）uid={}", userId);
            return DENY;
        }
        if (provider.isAdmin(userId)) {
            return null;
        }
        List<Integer> scopes = provider.dataScopesOf(userId);
        if (scopes == null || scopes.isEmpty()) {
            log.warn("数据权限：用户无可用的数据范围档位 uid={}", userId);
            return DENY;
        }
        if (scopes.contains(SCOPE_ALL)) {
            return null;
        }

        List<String> parts = new ArrayList<>();
        String deptColumn = dataScope.deptColumn();
        String userColumn = dataScope.userColumn();
        Long deptId = provider.deptIdOf(userId);

        if (StringUtils.hasText(deptColumn)) {
            if (scopes.contains(SCOPE_DEPT) && deptId != null) {
                parts.add(deptColumn + " = " + deptId);
            }
            if (scopes.contains(SCOPE_DEPT_TREE) && deptId != null) {
                addIn(parts, deptColumn, provider.deptAndDescendantIdsOf(deptId));
            }
            if (scopes.contains(SCOPE_CUSTOM)) {
                addIn(parts, deptColumn, provider.customDeptIdsOf(userId));
            }
        }
        if (StringUtils.hasText(userColumn) && scopes.contains(SCOPE_SELF)) {
            parts.add(userColumn + " = " + userId);
        }
        if (parts.isEmpty()) {
            log.warn("数据权限：无可用范围条件（部门未设置/自定义部门为空等），拒绝可见数据 uid={} scopes={}",
                    userId, scopes);
            return DENY;
        }
        return " (" + String.join(" OR ", parts) + ")";
    }

    private void addIn(List<String> parts, String column, Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        StringBuilder sb = new StringBuilder(column).append(" IN (");
        boolean first = true;
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            if (!first) {
                sb.append(',');
            }
            sb.append(id);
            first = false;
        }
        if (first) {
            return;
        }
        parts.add(sb.append(')').toString());
    }
}
