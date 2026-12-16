package com.huisong.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.system.entity.SysOperLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 操作日志数据访问。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Mapper
public interface SysOperLogMapper extends BaseMapper<SysOperLog> {
}
