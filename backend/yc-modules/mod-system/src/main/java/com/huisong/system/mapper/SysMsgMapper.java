package com.huisong.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.system.entity.SysMsg;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 站内消息 Mapper。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Mapper
public interface SysMsgMapper extends BaseMapper<SysMsg> {

    /** 全部已读（只影响自己的消息，条件里带 user_id） */
    @Update("update yc_msg set read_flag = 1 where user_id = #{userId} and read_flag = 0")
    int readAll(@Param("userId") Long userId);
}
