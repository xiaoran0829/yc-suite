package com.huisong.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.system.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 角色数据访问。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    /** 按权限字符查 id（**含已逻辑删除的行**），理由同 SysUserMapper */
    @Select("SELECT id FROM yc_sys_role WHERE role_key = #{roleKey} LIMIT 1")
    Long selectIdByRoleKeyIncludingDeleted(@Param("roleKey") String roleKey);

    /** 还原被逻辑删除的角色 */
    @Update("UPDATE yc_sys_role SET del_flag = 0 WHERE id = #{id}")
    int restoreById(@Param("id") Long id);

    /** 用户所有启用角色的数据范围档位（数据权限切面用，去重） */
    @Select("""
            SELECT DISTINCT r.data_scope
              FROM yc_sys_user_role ur
              JOIN yc_sys_role r ON r.id = ur.role_id AND r.status = 1 AND r.del_flag = 0
             WHERE ur.user_id = #{userId}
            """)
    List<Integer> selectDataScopesByUserId(@Param("userId") Long userId);
}
