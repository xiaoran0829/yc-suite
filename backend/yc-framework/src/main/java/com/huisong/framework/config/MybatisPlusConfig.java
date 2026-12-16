package com.huisong.framework.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import com.huisong.common.security.TenantContext;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * MyBatis-Plus 配置。
 *
 * 分页插件 + 公共字段自动填充（create_by/create_time/update_by/update_time）。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Configuration
public class MybatisPlusConfig {

    /** 平台共享表（不属于某个租户）：不追加 tenant_id 条件 */
    private static final Set<String> TENANT_IGNORE_TABLES = Set.of(
            "yc_app", "yc_sys_menu", "yc_sys_tenant", "yc_sys_dict_type",
            "yc_sys_dict_data", "yc_sys_config", "flyway_schema_history");

    @Value("${yc.tenant.enabled:false}")
    private boolean tenantEnabled;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        if (tenantEnabled) {
            // 顺序要求：租户拦截必须在分页之前
            interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
                @Override
                public Expression getTenantId() {
                    return new LongValue(TenantContext.getTenantId());
                }

                @Override
                public String getTenantIdColumn() {
                    return "tenant_id";
                }

                @Override
                public boolean ignoreTable(String tableName) {
                    if (tableName == null) {
                        return true;
                    }
                    String t = tableName.replace("`", "").toLowerCase();
                    // 只处理 yc_ 业务表；information_schema 等系统表与平台共享表不处理
                    return !t.startsWith("yc_") || TENANT_IGNORE_TABLES.contains(t);
                }
            }));
        }
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }

    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new MetaObjectHandler() {
            @Override
            public void insertFill(MetaObject metaObject) {
                LocalDateTime now = LocalDateTime.now();
                Long uid = currentUserId();
                strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
                strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
                strictInsertFill(metaObject, "createBy", Long.class, uid);
                strictInsertFill(metaObject, "updateBy", Long.class, uid);
                strictInsertFill(metaObject, "tenantId", Long.class, TenantContext.getTenantId());
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
                strictUpdateFill(metaObject, "updateBy", Long.class, currentUserId());
            }

            private Long currentUserId() {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                // 定时任务/异步线程里没有登录态，落 0 表示"系统"
                return (auth == null || !(auth.getPrincipal() instanceof Long)) ? 0L : (Long) auth.getPrincipal();
            }
        };
    }
}
