package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.system.dto.OperLogQuery;
import com.huisong.system.entity.SysOperLog;
import com.huisong.system.mapper.SysOperLogMapper;
import com.huisong.system.service.OperLogService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 操作日志业务实现。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Service
public class OperLogServiceImpl implements OperLogService {

    private final SysOperLogMapper operLogMapper;

    public OperLogServiceImpl(SysOperLogMapper operLogMapper) {
        this.operLogMapper = operLogMapper;
    }

    @Override
    public PageResult<SysOperLog> page(OperLogQuery query) {
        LambdaQueryWrapper<SysOperLog> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(SysOperLog::getTitle, query.getKeyword())
                    .or().like(SysOperLog::getOperName, query.getKeyword()));
        }
        if (StringUtils.hasText(query.getBusinessType())) {
            wrapper.eq(SysOperLog::getBusinessType, query.getBusinessType());
        }
        if (query.getStatus() != null) {
            wrapper.eq(SysOperLog::getStatus, query.getStatus());
        }
        if (StringUtils.hasText(query.getOperName())) {
            wrapper.like(SysOperLog::getOperName, query.getOperName());
        }
        // 时间范围按「天」收口：start 00:00:00 ~ end 23:59:59
        if (StringUtils.hasText(query.getStartDate())) {
            try {
                wrapper.ge(SysOperLog::getOperTime,
                        java.time.LocalDate.parse(query.getStartDate()).atStartOfDay());
            } catch (Exception ignored) {
                // 日期格式不对就当没传
            }
        }
        if (StringUtils.hasText(query.getEndDate())) {
            try {
                wrapper.le(SysOperLog::getOperTime,
                        java.time.LocalDate.parse(query.getEndDate()).atTime(23, 59, 59));
            } catch (Exception ignored) {
                // 同上
            }
        }
        wrapper.orderByDesc(SysOperLog::getOperTime).orderByDesc(SysOperLog::getId);
        Page<SysOperLog> page = operLogMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    public java.util.Map<String, Object> stat() {
        java.time.LocalDateTime todayStart = java.time.LocalDate.now().atStartOfDay();
        Long todayCount = operLogMapper.selectCount(new LambdaQueryWrapper<SysOperLog>()
                .ge(SysOperLog::getOperTime, todayStart));
        Long todayFail = operLogMapper.selectCount(new LambdaQueryWrapper<SysOperLog>()
                .ge(SysOperLog::getOperTime, todayStart)
                .eq(SysOperLog::getStatus, 0));

        // 最活跃模块 TOP5（近 7 天）
        java.time.LocalDateTime weekStart = java.time.LocalDate.now().minusDays(6).atStartOfDay();
        java.util.List<SysOperLog> recent = operLogMapper.selectList(new LambdaQueryWrapper<SysOperLog>()
                .ge(SysOperLog::getOperTime, weekStart)
                .select(SysOperLog::getTitle, SysOperLog::getOperTime));
        java.util.Map<String, Long> byTitle = recent.stream()
                .filter(r -> r.getTitle() != null)
                .collect(java.util.stream.Collectors.groupingBy(SysOperLog::getTitle,
                        java.util.stream.Collectors.counting()));
        java.util.List<java.util.Map<String, Object>> top = byTitle.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(5)
                .map(e -> {
                    java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("title", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                })
                .collect(java.util.stream.Collectors.toList());

        // 近 7 天每日条数（含 0 的日子，前端画趋势用）
        java.util.List<java.util.Map<String, Object>> daily = new java.util.ArrayList<>();
        java.util.Map<java.time.LocalDate, Long> byDay = recent.stream()
                .filter(r -> r.getOperTime() != null)
                .collect(java.util.stream.Collectors.groupingBy(
                        r -> r.getOperTime().toLocalDate(), java.util.stream.Collectors.counting()));
        for (int i = 6; i >= 0; i--) {
            java.time.LocalDate d = java.time.LocalDate.now().minusDays(i);
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("date", d.toString().substring(5));
            m.put("count", byDay.getOrDefault(d, 0L));
            daily.add(m);
        }

        java.util.Map<String, Object> res = new java.util.LinkedHashMap<>();
        res.put("today", todayCount == null ? 0 : todayCount);
        res.put("todayFail", todayFail == null ? 0 : todayFail);
        res.put("topModules", top);
        res.put("daily", daily);
        return res;
    }

    @Override
    public int cleanBefore(int beforeDays) {
        if (beforeDays < 1) {
            throw new BizException(400, "保留天数至少 1 天");
        }
        LocalDateTime before = LocalDateTime.now().minusDays(beforeDays);
        return operLogMapper.delete(new LambdaQueryWrapper<SysOperLog>()
                .lt(SysOperLog::getOperTime, before));
    }
}
