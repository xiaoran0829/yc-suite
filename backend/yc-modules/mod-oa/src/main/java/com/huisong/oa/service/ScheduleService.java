package com.huisong.oa.service;

import com.huisong.oa.entity.OaSchedule;

import java.time.LocalDate;
import java.util.List;

/**
 * 日程服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface ScheduleService {

    /** 按日期区间查询（含自己的 + 本部门 + 全员） */
    List<OaSchedule> range(LocalDate from, LocalDate to, Long userId, Long deptId);

    /** 某天的日程 */
    List<OaSchedule> day(LocalDate date, Long userId, Long deptId);

    Long save(OaSchedule s, Long operatorId);

    void remove(Long id, Long operatorId);
}
