package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaSchedule;
import com.huisong.oa.mapper.OaScheduleMapper;
import com.huisong.oa.service.ScheduleService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 日程服务实现。
 *
 * <p>可见性：自己的全部；DEPT 范围的本部门；PUBLIC 全员。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class ScheduleServiceImpl implements ScheduleService {

    private final OaScheduleMapper mapper;

    public ScheduleServiceImpl(OaScheduleMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<OaSchedule> range(LocalDate from, LocalDate to, Long userId, Long deptId) {
        return mapper.selectList(new LambdaQueryWrapper<OaSchedule>()
                .ge(OaSchedule::getStartTime, from.atStartOfDay())
                .lt(OaSchedule::getStartTime, to.plusDays(1).atStartOfDay())
                .and(x -> {
                    x.eq(OaSchedule::getOwnerId, userId).or().eq(OaSchedule::getScope, "PUBLIC");
                    if (deptId != null) {
                        x.or(y -> y.eq(OaSchedule::getScope, "DEPT").eq(OaSchedule::getDeptId, deptId));
                    }
                })
                .orderByAsc(OaSchedule::getStartTime));
    }

    @Override
    public List<OaSchedule> day(LocalDate date, Long userId, Long deptId) {
        return range(date, date, userId, deptId);
    }

    @Override
    public Long save(OaSchedule s, Long operatorId) {
        if (!StringUtils.hasText(s.getTitle())) {
            throw new BizException(400, "日程标题不能为空");
        }
        if (s.getStartTime() == null) {
            throw new BizException(400, "请选择开始时间");
        }
        if (s.getEndTime() == null) {
            s.setEndTime(s.getStartTime().plusHours(1));
        }
        if (!s.getEndTime().isAfter(s.getStartTime())) {
            throw new BizException(400, "结束时间必须晚于开始时间");
        }
        s.setScope(StringUtils.hasText(s.getScope()) ? s.getScope() : "PRIVATE");
        s.setAllDay(s.getAllDay() == null ? 0 : s.getAllDay());
        if (s.getId() == null) {
            s.setOwnerId(operatorId);
            s.setTenantId(0L);
            s.setCreateTime(LocalDateTime.now());
            s.setUpdateTime(LocalDateTime.now());
            s.setDelFlag(0);
            mapper.insert(s);
            return s.getId();
        }
        OaSchedule old = mapper.selectById(s.getId());
        if (old == null) {
            throw new BizException(404, "日程不存在");
        }
        if (!operatorId.equals(old.getOwnerId())) {
            throw new BizException(403, "只有创建人可以修改");
        }
        OaSchedule upd = new OaSchedule();
        upd.setId(old.getId());
        upd.setTitle(s.getTitle());
        upd.setContent(s.getContent());
        upd.setStartTime(s.getStartTime());
        upd.setEndTime(s.getEndTime());
        upd.setAllDay(s.getAllDay());
        upd.setLocation(s.getLocation());
        upd.setScope(s.getScope());
        upd.setRemindMin(s.getRemindMin());
        upd.setColor(s.getColor());
        upd.setUpdateTime(LocalDateTime.now());
        mapper.updateById(upd);
        return old.getId();
    }

    @Override
    public void remove(Long id, Long operatorId) {
        OaSchedule s = mapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "日程不存在");
        }
        if (!operatorId.equals(s.getOwnerId())) {
            throw new BizException(403, "只有创建人可以删除");
        }
        mapper.deleteById(id);
    }
}
