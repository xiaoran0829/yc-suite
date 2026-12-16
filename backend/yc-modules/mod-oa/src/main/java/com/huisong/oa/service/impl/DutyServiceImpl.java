package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaDuty;
import com.huisong.oa.entity.OaDutyLog;
import com.huisong.oa.mapper.OaDutyLogMapper;
import com.huisong.oa.mapper.OaDutyMapper;
import com.huisong.oa.service.DutyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 值班服务实现。
 *
 * <p>排班规则：同一「日期 + 班次 + 值班人」唯一；同一人同一天可排白班和夜班（不同班次），
 * 但同一天同班次不能重复排。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class DutyServiceImpl implements DutyService {

    private static final int ST_WAIT = 0;
    private static final int ST_DONE = 2;
    private static final int ST_SWAPPED = 3;

    private final OaDutyMapper dutyMapper;
    private final OaDutyLogMapper logMapper;

    public DutyServiceImpl(OaDutyMapper dutyMapper, OaDutyLogMapper logMapper) {
        this.dutyMapper = dutyMapper;
        this.logMapper = logMapper;
    }

    @Override
    public PageResult<OaDuty> page(LocalDate from, LocalDate to, Long userId, Integer status,
                                   int pageNum, int pageSize) {
        LambdaQueryWrapper<OaDuty> w = new LambdaQueryWrapper<>();
        if (from != null) {
            w.ge(OaDuty::getDutyDate, from);
        }
        if (to != null) {
            w.le(OaDuty::getDutyDate, to);
        }
        if (userId != null) {
            w.eq(OaDuty::getUserId, userId);
        }
        if (status != null) {
            w.eq(OaDuty::getStatus, status);
        }
        w.orderByDesc(OaDuty::getDutyDate).orderByAsc(OaDuty::getShift);
        Page<OaDuty> p = dutyMapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public List<OaDuty> mine(Long userId) {
        return dutyMapper.selectList(new LambdaQueryWrapper<OaDuty>()
                .eq(OaDuty::getUserId, userId)
                .ge(OaDuty::getDutyDate, LocalDate.now().minusDays(7))
                .orderByAsc(OaDuty::getDutyDate));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaDuty duty, Long operatorId) {
        if (duty.getDutyDate() == null) {
            throw new BizException(400, "请选择值班日期");
        }
        if (duty.getUserId() == null) {
            throw new BizException(400, "请选择值班人");
        }
        String shift = StringUtils.hasText(duty.getShift()) ? duty.getShift() : "DAY";
        duty.setShift(shift);

        LambdaQueryWrapper<OaDuty> w = new LambdaQueryWrapper<OaDuty>()
                .eq(OaDuty::getDutyDate, duty.getDutyDate())
                .eq(OaDuty::getShift, shift)
                .eq(OaDuty::getUserId, duty.getUserId())
                .ne(OaDuty::getStatus, ST_SWAPPED);
        if (duty.getId() != null) {
            w.ne(OaDuty::getId, duty.getId());
        }
        Long dup = dutyMapper.selectCount(w);
        if (dup != null && dup > 0) {
            throw new BizException(409, "该值班人在这一天的这个班次已经排过班了");
        }

        if (duty.getId() == null) {
            duty.setStatus(ST_WAIT);
            duty.setTenantId(0L);
            duty.setCreateBy(operatorId);
            duty.setCreateTime(LocalDateTime.now());
            dutyMapper.insert(duty);
            return duty.getId();
        }
        OaDuty upd = new OaDuty();
        upd.setId(duty.getId());
        upd.setDutyDate(duty.getDutyDate());
        upd.setShift(shift);
        upd.setUserId(duty.getUserId());
        upd.setLeaderId(duty.getLeaderId());
        upd.setPhone(duty.getPhone());
        upd.setDeptId(duty.getDeptId());
        upd.setUpdateTime(LocalDateTime.now());
        dutyMapper.updateById(upd);
        return duty.getId();
    }

    @Override
    public void swap(Long id, Long newUserId, Long operatorId) {
        OaDuty d = mustGet(id);
        if (Integer.valueOf(ST_DONE).equals(d.getStatus())) {
            throw new BizException(409, "已完成的值班不能换班");
        }
        if (newUserId == null) {
            throw new BizException(400, "请选择换班人员");
        }
        if (newUserId.equals(d.getUserId())) {
            throw new BizException(400, "换班人与原值班人相同");
        }
        OaDuty upd = new OaDuty();
        upd.setId(id);
        upd.setUserId(newUserId);
        upd.setStatus(ST_WAIT);
        upd.setUpdateTime(LocalDateTime.now());
        dutyMapper.updateById(upd);
    }

    @Override
    public void handover(Long id, String handover, Long operatorId) {
        OaDuty d = mustGet(id);
        if (Integer.valueOf(ST_SWAPPED).equals(d.getStatus())) {
            throw new BizException(409, "已换班的值班不能交接");
        }
        OaDuty upd = new OaDuty();
        upd.setId(id);
        upd.setHandover(handover);
        upd.setStatus(ST_DONE);
        upd.setUpdateTime(LocalDateTime.now());
        dutyMapper.updateById(upd);

        // 交接同时写一条日志，便于追溯
        if (StringUtils.hasText(handover)) {
            OaDutyLog log = new OaDutyLog();
            log.setDutyId(id);
            log.setLogDate(d.getDutyDate());
            log.setLogTime(LocalDateTime.now());
            log.setLogType("HANDOVER");
            log.setContent(handover);
            log.setHandlerId(operatorId);
            log.setTenantId(0L);
            log.setCreateTime(LocalDateTime.now());
            logMapper.insert(log);
        }
    }

    @Override
    public void remove(Long id) {
        mustGet(id);
        dutyMapper.deleteById(id);
    }

    @Override
    public List<OaDutyLog> logs(Long dutyId, LocalDate date, int limit) {
        LambdaQueryWrapper<OaDutyLog> w = new LambdaQueryWrapper<>();
        if (dutyId != null) {
            w.eq(OaDutyLog::getDutyId, dutyId);
        }
        if (date != null) {
            w.eq(OaDutyLog::getLogDate, date);
        }
        w.orderByDesc(OaDutyLog::getLogTime).last("LIMIT " + Math.max(1, Math.min(limit, 200)));
        return logMapper.selectList(w);
    }

    @Override
    public Long addLog(OaDutyLog log, Long operatorId) {
        if (!StringUtils.hasText(log.getContent())) {
            throw new BizException(400, "日志内容不能为空");
        }
        if (log.getDutyId() != null) {
            OaDuty d = mustGet(log.getDutyId());
            log.setLogDate(d.getDutyDate());
        }
        if (log.getLogDate() == null) {
            log.setLogDate(LocalDate.now());
        }
        log.setLogTime(LocalDateTime.now());
        log.setHandlerId(operatorId);
        log.setTenantId(0L);
        log.setCreateTime(LocalDateTime.now());
        logMapper.insert(log);
        return log.getId();
    }

    @Override
    public List<Map<String, Object>> stat(LocalDate from, LocalDate to) {
        List<OaDuty> list = dutyMapper.selectList(new LambdaQueryWrapper<OaDuty>()
                .ge(OaDuty::getDutyDate, from)
                .le(OaDuty::getDutyDate, to)
                .ne(OaDuty::getStatus, ST_SWAPPED));
        Map<Long, Map<String, Object>> byUser = new HashMap<>();
        for (OaDuty d : list) {
            Map<String, Object> row = byUser.computeIfAbsent(d.getUserId(), k -> {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", k);
                m.put("count", 0);
                m.put("done", 0);
                return m;
            });
            row.put("count", (int) row.get("count") + 1);
            if (Integer.valueOf(ST_DONE).equals(d.getStatus())) {
                row.put("done", (int) row.get("done") + 1);
            }
        }
        List<Map<String, Object>> out = new ArrayList<>(byUser.values());
        out.sort((a, b) -> Integer.compare((int) b.get("count"), (int) a.get("count")));
        return out;
    }

    private OaDuty mustGet(Long id) {
        OaDuty d = dutyMapper.selectById(id);
        if (d == null) {
            throw new BizException(404, "值班安排不存在");
        }
        return d;
    }
}
