package com.huisong.system.mapper;

import com.huisong.system.entity.SysUserPref;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 用户偏好读写（复合主键，手写 SQL）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Mapper
public interface SysUserPrefMapper {

    @Select("select user_id, pref_key, pref_value, update_time from yc_sys_user_pref "
            + "where user_id = #{userId} and pref_key = #{prefKey}")
    SysUserPref selectOne(@Param("userId") Long userId, @Param("prefKey") String prefKey);

    @Insert("insert into yc_sys_user_pref (user_id, pref_key, pref_value, update_time) "
            + "values (#{userId}, #{prefKey}, #{prefValue}, now()) "
            + "on duplicate key update pref_value = values(pref_value), update_time = now()")
    int upsert(@Param("userId") Long userId, @Param("prefKey") String prefKey,
               @Param("prefValue") String prefValue);
}
