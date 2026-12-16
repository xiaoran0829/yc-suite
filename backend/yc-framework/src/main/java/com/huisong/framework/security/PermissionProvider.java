package com.huisong.framework.security;

import java.util.Set;

/**
 * 权限数据源（SPI）。
 *
 * 鉴权逻辑放框架层，但「用户有哪些角色/权限」属于平台域数据（yc_sys_user_role →
 * yc_sys_role_menu → yc_sys_menu），由 mod-system 实现本接口注入，框架不反向依赖业务模块。
 *
 * @author 老周
 * @since 2026-10-05
 */
public interface PermissionProvider {

    /**
     * 是否超级管理员（role_key = admin）——超管不受权限串限制。
     */
    boolean isAdmin(Long userId);

    /**
     * 用户拥有的权限标识集合（来自其启用角色所绑菜单的 perms，已去重去空）。
     */
    Set<String> permissionsOf(Long userId);

    /**
     * 授权数据变更后清空权限缓存（evict-on-write）。
     *
     * 读路径照旧走缓存；写路径（角色授权 / 用户角色 / 菜单 perms 变更）改完调用本方法，
     * 变更**立即生效**，不必再等 TTL。默认空实现，未做缓存的实现方不用管。
     */
    default void evictCache() {
    }
}
