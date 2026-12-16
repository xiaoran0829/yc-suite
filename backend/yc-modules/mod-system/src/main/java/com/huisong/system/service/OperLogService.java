package com.huisong.system.service;

import com.huisong.common.core.PageResult;
import com.huisong.system.dto.OperLogQuery;
import com.huisong.system.entity.SysOperLog;

/**
 * 操作日志业务。
 *
 * @author 老周
 * @since 2026-10-06
 */
public interface OperLogService {

    /** 分页查询操作日志 */
    PageResult<SysOperLog> page(OperLogQuery query);

    /** 日志概览：今日条数、失败数、最活跃模块 TOP5、近 7 天每日条数 */
    java.util.Map<String, Object> stat();

    /** 清理 beforeDays 天之前的日志，返回删除条数（beforeDays 最小 1，防误删） */
    int cleanBefore(int beforeDays);
}
