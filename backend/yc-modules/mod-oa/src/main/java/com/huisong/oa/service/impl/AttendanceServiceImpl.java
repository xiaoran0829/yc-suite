package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaAttendance;
import com.huisong.oa.mapper.OaAttendanceMapper;
import com.huisong.oa.service.AttendanceService;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 考勤服务实现。
 *
 * <p>口径：班次 09:00–18:00，午休 12:00–13:30 不计工时。
 * 一天一条记录，重复签到直接返回已有记录（幂等）。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class AttendanceServiceImpl implements AttendanceService {

    private static final LocalTime WORK_START = LocalTime.of(9, 0);
    private static final LocalTime WORK_END = LocalTime.of(18, 0);
    private static final LocalTime LUNCH_START = LocalTime.of(12, 0);
    private static final LocalTime LUNCH_END = LocalTime.of(13, 30);

    private final OaAttendanceMapper attMapper;

    public AttendanceServiceImpl(OaAttendanceMapper attMapper) {
        this.attMapper = attMapper;
    }

    @Override
    public OaAttendance today(Long userId) {
        OaAttendance r = attMapper.selectOne(new LambdaQueryWrapper<OaAttendance>()
                .eq(OaAttendance::getUserId, userId)
                .eq(OaAttendance::getWorkDate, LocalDate.now())
                .last("LIMIT 1"));
        return r == null ? new OaAttendance() : r;
    }

    @Override
    public OaAttendance checkIn(Long userId, Long deptId) {
        LocalDate today = LocalDate.now();
        OaAttendance exists = attMapper.selectOne(new LambdaQueryWrapper<OaAttendance>()
                .eq(OaAttendance::getUserId, userId)
                .eq(OaAttendance::getWorkDate, today)
                .last("LIMIT 1"));
        if (exists != null && exists.getCheckIn() != null) {
            throw new BizException(409, "今天已经签到过了");
        }
        LocalDateTime now = LocalDateTime.now();
        String status = now.toLocalTime().isAfter(WORK_START) ? "LATE" : "NORMAL";
        if (exists == null) {
            OaAttendance r = new OaAttendance();
            r.setUserId(userId);
            r.setDeptId(deptId);
            r.setWorkDate(today);
            r.setCheckIn(now);
            r.setWorkMinutes(0);
            r.setStatus(status);
            r.setTenantId(0L);
            r.setCreateTime(now);
            attMapper.insert(r);
            return r;
        }
        OaAttendance upd = new OaAttendance();
        upd.setId(exists.getId());
        upd.setCheckIn(now);
        upd.setStatus(status);
        upd.setUpdateTime(now);
        attMapper.updateById(upd);
        return attMapper.selectById(exists.getId());
    }

    @Override
    public OaAttendance checkOut(Long userId) {
        LocalDate today = LocalDate.now();
        OaAttendance r = attMapper.selectOne(new LambdaQueryWrapper<OaAttendance>()
                .eq(OaAttendance::getUserId, userId)
                .eq(OaAttendance::getWorkDate, today)
                .last("LIMIT 1"));
        if (r == null || r.getCheckIn() == null) {
            throw new BizException(409, "还没签到，不能签退");
        }
        if (r.getCheckOut() != null) {
            throw new BizException(409, "今天已经签退过了");
        }
        LocalDateTime now = LocalDateTime.now();
        int minutes = workMinutes(r.getCheckIn(), now);
        String status = r.getStatus();
        if (now.toLocalTime().isBefore(WORK_END)) {
            status = "EARLY";
        }
        OaAttendance upd = new OaAttendance();
        upd.setId(r.getId());
        upd.setCheckOut(now);
        upd.setWorkMinutes(minutes);
        upd.setStatus(status);
        upd.setUpdateTime(now);
        attMapper.updateById(upd);
        return attMapper.selectById(r.getId());
    }

    @Override
    public PageResult<OaAttendance> page(Long userId, Long deptId, LocalDate from, LocalDate to,
                                         int pageNum, int pageSize) {
        LambdaQueryWrapper<OaAttendance> w = new LambdaQueryWrapper<>();
        if (userId != null) {
            w.eq(OaAttendance::getUserId, userId);
        }
        if (deptId != null) {
            w.eq(OaAttendance::getDeptId, deptId);
        }
        if (from != null) {
            w.ge(OaAttendance::getWorkDate, from);
        }
        if (to != null) {
            w.le(OaAttendance::getWorkDate, to);
        }
        w.orderByDesc(OaAttendance::getWorkDate);
        Page<OaAttendance> p = attMapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public List<Map<String, Object>> stat(LocalDate from, LocalDate to, Long deptId) {
        LambdaQueryWrapper<OaAttendance> w = new LambdaQueryWrapper<OaAttendance>()
                .ge(OaAttendance::getWorkDate, from)
                .le(OaAttendance::getWorkDate, to);
        if (deptId != null) {
            w.eq(OaAttendance::getDeptId, deptId);
        }
        List<OaAttendance> list = attMapper.selectList(w);

        Map<Long, Map<String, Object>> byUser = new HashMap<>();
        for (OaAttendance r : list) {
            Map<String, Object> row = byUser.computeIfAbsent(r.getUserId(), k -> {
                Map<String, Object> m = new HashMap<>();
                m.put("userId", k);
                m.put("days", 0);
                m.put("workMinutes", 0);
                m.put("late", 0);
                m.put("early", 0);
                m.put("absent", 0);
                return m;
            });
            row.put("days", (int) row.get("days") + 1);
            row.put("workMinutes", (int) row.get("workMinutes")
                    + (r.getWorkMinutes() == null ? 0 : r.getWorkMinutes()));
            switch (r.getStatus() == null ? "" : r.getStatus()) {
                case "LATE": row.put("late", (int) row.get("late") + 1); break;
                case "EARLY": row.put("early", (int) row.get("early") + 1); break;
                case "ABSENT": row.put("absent", (int) row.get("absent") + 1); break;
                default: break;
            }
        }
        List<Map<String, Object>> out = new ArrayList<>(byUser.values());
        for (Map<String, Object> m : out) {
            int mins = (int) m.get("workMinutes");
            m.put("hours", Math.round(mins / 6.0) / 10.0);
        }
        out.sort((a, b) -> Integer.compare((int) b.get("workMinutes"), (int) a.get("workMinutes")));
        return out;
    }

    @Override
    public void fix(Long id, String status, String remark, Long operatorId) {
        OaAttendance r = attMapper.selectById(id);
        if (r == null) {
            throw new BizException(404, "考勤记录不存在");
        }
        OaAttendance upd = new OaAttendance();
        upd.setId(id);
        upd.setStatus(status);
        upd.setRemark(remark);
        upd.setUpdateTime(LocalDateTime.now());
        attMapper.updateById(upd);
    }

    /** 扣掉午休的有效工时（分钟） */
    private int workMinutes(LocalDateTime in, LocalDateTime out) {
        if (out.isBefore(in)) {
            return 0;
        }
        long total = Duration.between(in, out).toMinutes();
        // 与午休重叠的部分扣掉
        LocalDate d = in.toLocalDate();
        LocalDateTime ls = d.atTime(LUNCH_START);
        LocalDateTime le = d.atTime(LUNCH_END);
        LocalDateTime s = in.isAfter(ls) ? in : ls;
        LocalDateTime e = out.isBefore(le) ? out : le;
        if (e.isAfter(s)) {
            total -= Duration.between(s, e).toMinutes();
        }
        return (int) Math.max(0, total);
    }
}
