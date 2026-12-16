package com.huisong.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限查询（用户 → 角色 → 菜单）。
 *
 * 只做只读聚合查询，不建实体：鉴权是热路径，越简单越好。
 *
 * @author 老周
 * @since 2026-10-05
 */
@Mapper
public interface SysPermissionMapper {

    /**
     * 用户是否持有启用的超管角色。
     */
    @Select("""
            SELECT COUNT(1)
              FROM yc_sys_user_role ur
              JOIN yc_sys_role r ON r.id = ur.role_id
             WHERE ur.user_id = #{userId}
               AND r.role_key = 'admin'
               AND r.status = 1
               AND r.del_flag = 0
            """)
    int countAdminRole(@Param("userId") Long userId);

    /**
     * 用户拥有的权限标识（其启用角色所绑菜单的 perms）。
     */
    @Select("""
            SELECT DISTINCT m.perms
              FROM yc_sys_user_role ur
              JOIN yc_sys_role r ON r.id = ur.role_id AND r.status = 1 AND r.del_flag = 0
              JOIN yc_sys_role_menu rm ON rm.role_id = r.id
              JOIN yc_sys_menu m ON m.id = rm.menu_id
             WHERE ur.user_id = #{userId}
               AND m.perms IS NOT NULL
               AND m.perms <> ''
            """)
    List<String> selectPermsByUserId(@Param("userId") Long userId);
}
