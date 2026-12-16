package com.huisong.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.system.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户-角色数据访问。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {

    /** 查用户已绑角色 id */
    @Select("SELECT role_id FROM yc_sys_user_role WHERE user_id = #{userId}")
    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId);
}
