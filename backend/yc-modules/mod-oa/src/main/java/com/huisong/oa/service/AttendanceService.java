package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaAttendance;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 考勤服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface AttendanceService {

    /** 今日打卡状态（未打卡时返回 null 字段的空对象） */
    OaAttendance today(Long userId);

    /** 签到 */
    OaAttendance checkIn(Long userId, Long deptId);

    /** 签退 */
    OaAttendance checkOut(Long userId);

    PageResult<OaAttendance> page(Long userId, Long deptId, LocalDate from, LocalDate to,
                                  int pageNum, int pageSize);

    /** 部门/全员考勤统计 */
    List<Map<String, Object>> stat(LocalDate from, LocalDate to, Long deptId);

    /**
     * 补卡（管理员或本人补录）。
     *
     * @param status NORMAL/LATE/EARLY/ABSENT/LEAVE/TRAVEL
     */
    void fix(Long id, String status, String remark, Long operatorId);
}
