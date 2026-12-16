package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaSupervise;
import com.huisong.oa.entity.OaSuperviseLog;
import com.huisong.oa.mapper.OaSuperviseLogMapper;
import com.huisong.oa.mapper.OaSuperviseMapper;
import com.huisong.oa.service.SuperviseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 督查督办实现。
 *
 * <p>超期判定：未办结（状态 0/1）且 due_date &lt; 今天 → 视为超期，列表查询时动态标记，
 * 不落库（避免每天定时刷状态）。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class SuperviseServiceImpl implements SuperviseService {

    private static final int ST_WAIT = 0;
    private static final int ST_DOING = 1;
    private static final int ST_DONE = 2;
    private static final int ST_CANCELED = 4;

    private final OaSuperviseMapper spMapper;
    private final OaSuperviseLogMapper logMapper;

    public SuperviseServiceImpl(OaSuperviseMapper spMapper, OaSuperviseLogMapper logMapper) {
        this.spMapper = spMapper;
        this.logMapper = logMapper;
    }

    @Override
    public PageResult<OaSupervise> page(String title, Integer status, Long ownerId, Boolean overdueOnly,
                                        int pageNum, int pageSize) {
        LambdaQueryWrapper<OaSupervise> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(title)) {
            w.like(OaSupervise::getTitle, title);
        }
        if (status != null) {
            w.eq(OaSupervise::getStatus, status);
        }
        if (ownerId != null) {
            w.eq(OaSupervise::getOwnerId, ownerId);
        }
        if (Boolean.TRUE.equals(overdueOnly)) {
            w.in(OaSupervise::getStatus, ST_WAIT, ST_DOING)
                    .lt(OaSupervise::getDueDate, LocalDate.now());
        }
        w.orderByAsc(OaSupervise::getStatus).orderByAsc(OaSupervise::getDueDate);
        Page<OaSupervise> p = spMapper.selectPage(new Page<>(pageNum, pageSize), w);
        markOverdue(p.getRecords());
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public OaSupervise detail(Long id) {
        OaSupervise sp = mustGet(id);
        markOverdue(List.of(sp));
        return sp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(OaSupervise sp, Long operatorId) {
        if (!StringUtils.hasText(sp.getTitle())) {
            throw new BizException(400, "督办事项不能为空");
        }
        if (sp.getOwnerId() == null) {
            throw new BizException(400, "请指定责任人");
        }
        if (sp.getDueDate() == null) {
            throw new BizException(400, "请填写要求完成时间");
        }
        sp.setSpNo(nextNo());
        sp.setIssuerId(operatorId);
        sp.setStatus(ST_WAIT);
        sp.setProgress(0);
        sp.setUrgeCount(0);
        sp.setPriority(StringUtils.hasText(sp.getPriority()) ? sp.getPriority() : "NORMAL");
        sp.setSource(StringUtils.hasText(sp.getSource()) ? sp.getSource() : "MEETING");
        sp.setStartDate(LocalDate.now());
        sp.setTenantId(0L);
        sp.setCreateBy(operatorId);
        sp.setCreateTime(LocalDateTime.now());
        sp.setUpdateTime(LocalDateTime.now());
        sp.setDelFlag(0);
        spMapper.insert(sp);
        writeLog(sp.getId(), "CREATE", "立项：" + sp.getTitle(), operatorId);
        return sp.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProgress(Long id, int progress, String note, Long operatorId) {
        OaSupervise sp = mustGet(id);
        if (Integer.valueOf(ST_DONE).equals(sp.getStatus())) {
            throw new BizException(409, "已办结的督办不能再更新进度");
        }
        if (Integer.valueOf(ST_CANCELED).equals(sp.getStatus())) {
            throw new BizException(409, "已取消的督办不能再更新进度");
        }
        if (progress < 0 || progress > 100) {
            throw new BizException(400, "进度必须在 0-100 之间");
        }
        OaSupervise upd = new OaSupervise();
        upd.setId(id);
        upd.setProgress(progress);
        upd.setStatus(progress >= 100 ? ST_DONE : ST_DOING);
        if (progress >= 100) {
            upd.setFinishDate(LocalDate.now());
        }
        upd.setUpdateTime(LocalDateTime.now());
        spMapper.updateById(upd);
        writeLog(id, progress >= 100 ? "FINISH" : "PROGRESS",
                "进度更新至 " + progress + "%" + (StringUtils.hasText(note) ? "：" + note : ""), operatorId);
    }

    @Override
    public void urge(Long id, String note, Long operatorId) {
        OaSupervise sp = mustGet(id);
        if (Integer.valueOf(ST_DONE).equals(sp.getStatus())) {
            throw new BizException(409, "已办结的督办不需要催办");
        }
        OaSupervise upd = new OaSupervise();
        upd.setId(id);
        upd.setUrgeCount((sp.getUrgeCount() == null ? 0 : sp.getUrgeCount()) + 1);
        upd.setLastUrgeAt(LocalDateTime.now());
        upd.setUpdateTime(LocalDateTime.now());
        spMapper.updateById(upd);
        writeLog(id, "URGE", StringUtils.hasText(note) ? note : "催办", operatorId);
    }

    @Override
    public void finish(Long id, String result, Long operatorId) {
        OaSupervise sp = mustGet(id);
        if (Integer.valueOf(ST_DONE).equals(sp.getStatus())) {
            throw new BizException(409, "该督办已办结");
        }
        if (!StringUtils.hasText(result)) {
            throw new BizException(400, "请填写办理结果");
        }
        OaSupervise upd = new OaSupervise();
        upd.setId(id);
        upd.setStatus(ST_DONE);
        upd.setProgress(100);
        upd.setResult(result);
        upd.setFinishDate(LocalDate.now());
        upd.setUpdateTime(LocalDateTime.now());
        spMapper.updateById(upd);
        writeLog(id, "FINISH", "办结：" + result, operatorId);
    }

    @Override
    public void cancel(Long id, String reason, Long operatorId) {
        OaSupervise sp = mustGet(id);
        if (Integer.valueOf(ST_DONE).equals(sp.getStatus())) {
            throw new BizException(409, "已办结的督办不能取消");
        }
        OaSupervise upd = new OaSupervise();
        upd.setId(id);
        upd.setStatus(ST_CANCELED);
        upd.setUpdateTime(LocalDateTime.now());
        spMapper.updateById(upd);
        writeLog(id, "CANCEL", StringUtils.hasText(reason) ? reason : "取消", operatorId);
    }

    @Override
    public List<OaSuperviseLog> logs(Long id) {
        return logMapper.selectList(new LambdaQueryWrapper<OaSuperviseLog>()
                .eq(OaSuperviseLog::getSpId, id)
                .orderByDesc(OaSuperviseLog::getCreateTime));
    }

    @Override
    public List<OaSupervise> mine(Long userId) {
        List<OaSupervise> list = spMapper.selectList(new LambdaQueryWrapper<OaSupervise>()
                .and(x -> x.eq(OaSupervise::getOwnerId, userId).or().eq(OaSupervise::getIssuerId, userId))
                .orderByAsc(OaSupervise::getStatus)
                .orderByAsc(OaSupervise::getDueDate));
        markOverdue(list);
        return list;
    }

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> m = new HashMap<>();
        m.put("total", count(null));
        m.put("waiting", count(ST_WAIT));
        m.put("doing", count(ST_DOING));
        m.put("done", count(ST_DONE));
        Long overdue = spMapper.selectCount(new LambdaQueryWrapper<OaSupervise>()
                .in(OaSupervise::getStatus, ST_WAIT, ST_DOING)
                .lt(OaSupervise::getDueDate, LocalDate.now()));
        m.put("overdue", overdue == null ? 0 : overdue);
        return m;
    }

    // ---------- 内部 ----------

    private Long count(Integer status) {
        LambdaQueryWrapper<OaSupervise> w = new LambdaQueryWrapper<>();
        if (status != null) {
            w.eq(OaSupervise::getStatus, status);
        }
        Long c = spMapper.selectCount(w);
        return c == null ? 0 : c;
    }

    private void markOverdue(List<OaSupervise> list) {
        LocalDate today = LocalDate.now();
        for (OaSupervise sp : list) {
            boolean open = Integer.valueOf(ST_WAIT).equals(sp.getStatus())
                    || Integer.valueOf(ST_DOING).equals(sp.getStatus());
            sp.setOverdue(open && sp.getDueDate() != null && sp.getDueDate().isBefore(today));
        }
    }

    private void writeLog(Long spId, String action, String content, Long operatorId) {
        OaSuperviseLog log = new OaSuperviseLog();
        log.setSpId(spId);
        log.setAction(action);
        log.setContent(content);
        log.setOperatorId(operatorId);
        log.setCreateTime(LocalDateTime.now());
        logMapper.insert(log);
    }

    private OaSupervise mustGet(Long id) {
        OaSupervise sp = spMapper.selectById(id);
        if (sp == null) {
            throw new BizException(404, "督办事项不存在");
        }
        return sp;
    }

    private String nextNo() {
        String prefix = "DB" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM")) + "-";
        Long n = spMapper.selectCount(new LambdaQueryWrapper<OaSupervise>()
                .likeRight(OaSupervise::getSpNo, prefix));
        return prefix + String.format("%04d", (n == null ? 0 : n) + 1);
    }
}
