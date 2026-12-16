package com.huisong.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.system.entity.SysRoleDept;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色-自定义数据权限部门 数据访问。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Mapper
public interface SysRoleDeptMapper extends BaseMapper<SysRoleDept> {

    /** 用户所有启用角色所配置的自定义部门（档位 5 用） */
    @Select("""
            SELECT DISTINCT rd.dept_id
              FROM yc_sys_user_role ur
              JOIN yc_sys_role r ON r.id = ur.role_id AND r.status = 1 AND r.del_flag = 0
              JOIN yc_sys_role_dept rd ON rd.role_id = r.id
             WHERE ur.user_id = #{userId}
            """)
    List<Long> selectDeptIdsByUserId(@Param("userId") Long userId);
}
