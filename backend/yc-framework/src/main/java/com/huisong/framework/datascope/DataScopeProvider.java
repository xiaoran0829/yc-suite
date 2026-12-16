package com.huisong.framework.datascope;

import java.util.List;
import java.util.Set;

/**
 * 数据权限数据源（SPI）。
 *
 * 与 {@code PermissionProvider} 同理：拼片段的逻辑在框架层，而「用户属于哪个部门、角色数据范围是几档」
 * 属于平台域数据，由 mod-system 实现本接口注入，框架不反向依赖业务模块。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public interface DataScopeProvider {

    /** 是否超级管理员——超管不受数据范围限制 */
    boolean isAdmin(Long userId);

    /** 用户所有启用角色的数据范围档位（去重；空表示无任何范围，等价于看不到数据） */
    List<Integer> dataScopesOf(Long userId);

    /** 用户所属部门；未设置部门返回 {@code null} */
    Long deptIdOf(Long userId);

    /** 某部门及其全部下级部门 ID（含自己）；部门不存在返回空集合 */
    Set<Long> deptAndDescendantIdsOf(Long deptId);

    /** 档位 5「自定义」：用户角色所配置的部门集合（`yc_sys_role_dept`） */
    Set<Long> customDeptIdsOf(Long userId);
}
