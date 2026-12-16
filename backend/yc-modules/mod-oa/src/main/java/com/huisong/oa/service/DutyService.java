package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaDuty;
import com.huisong.oa.entity.OaDutyLog;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 值班服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface DutyService {

    PageResult<OaDuty> page(LocalDate from, LocalDate to, Long userId, Integer status,
                            int pageNum, int pageSize);

    /** 我的值班 */
    List<OaDuty> mine(Long userId);

    /** 排班（同一天同班次同一人不能重复） */
    Long save(OaDuty duty, Long operatorId);

    /** 换班：改值班人 */
    void swap(Long id, Long newUserId, Long operatorId);

    /** 交接班：写交接说明并把状态置为已完成 */
    void handover(Long id, String handover, Long operatorId);

    void remove(Long id);

    /** 值班日志列表（按日期或值班 id） */
    List<OaDutyLog> logs(Long dutyId, LocalDate date, int limit);

    Long addLog(OaDutyLog log, Long operatorId);

    /** 本月值班统计：每人班次数 */
    List<Map<String, Object>> stat(LocalDate from, LocalDate to);
}
