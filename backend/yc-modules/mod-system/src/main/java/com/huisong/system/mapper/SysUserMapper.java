package com.huisong.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.system.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 用户数据访问。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 按账号查 id（**含已逻辑删除的行**）。
     *
     * 为什么需要：yc_sys_user 有 uk_username 唯一键，逻辑删除只把 del_flag 置 1、行还在，
     * 于是「删了再建同名账号」会撞唯一键报 500。先用这条把历史行找出来，走还原而不是硬插。
     */
    @Select("SELECT id FROM yc_sys_user WHERE username = #{username} LIMIT 1")
    Long selectIdByUsernameIncludingDeleted(@Param("username") String username);

    /** 还原被逻辑删除的账号（唯一键把名字占着，复用比新插干净） */
    @Update("UPDATE yc_sys_user SET del_flag = 0 WHERE id = #{id}")
    int restoreById(@Param("id") Long id);
}
