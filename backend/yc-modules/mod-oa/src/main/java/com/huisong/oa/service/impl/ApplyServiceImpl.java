package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.framework.datascope.DataScopeProvider;
import com.huisong.oa.dto.ApplyQuery;
import com.huisong.oa.entity.OaApply;
import com.huisong.oa.mapper.OaApplyMapper;
import com.huisong.oa.service.ApplyService;
import com.huisong.workflow.dto.StartFlowCmd;
import com.huisong.workflow.service.WorkflowService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * OA 申请单业务实现。
 *
 * @author 小林
 * @since 2026-10-19
 */
@Service
public class ApplyServiceImpl implements ApplyService {

    private static final Logger log = LoggerFactory.getLogger(ApplyServiceImpl.class);

    private static final int STATUS_DRAFT = 0;
    private static final int STATUS_APPROVING = 1;
    private static final int STATUS_PASSED = 2;
    private static final int STATUS_REJECTED = 3;
    private static final int STATUS_REVOKED = 4;

    /** 单号里的月份段，如 202610 */
    private static final DateTimeFormatter NO_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final OaApplyMapper applyMapper;
    private final WorkflowService workflowService;
    private final ObjectProvider<DataScopeProvider> dataScopeProviderHolder;

    public ApplyServiceImpl(OaApplyMapper applyMapper, WorkflowService workflowService,
                            ObjectProvider<DataScopeProvider> dataScopeProviderHolder) {
        this.applyMapper = applyMapper;
        this.workflowService = workflowService;
        this.dataScopeProviderHolder = dataScopeProviderHolder;
    }

    @Override
    public PageResult<OaApply> pageApplies(ApplyQuery query) {
        LambdaQueryWrapper<OaApply> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(OaApply::getApplyNo, query.getKeyword())
                    .or().like(OaApply::getTitle, query.getKeyword()));
        }
        if (StringUtils.hasText(query.getBizType())) {
            wrapper.eq(OaApply::getBizType, query.getBizType());
        }
        if (query.getStatus() != null) {
            wrapper.eq(OaApply::getStatus, query.getStatus());
        }
        if (query.getApplicantId() != null) {
            wrapper.eq(OaApply::getApplicantId, query.getApplicantId());
        }
        // 归属过滤：非超管只看自己建的（与详情/写口径一致，防列表看不到、按 id 能改）
        if (!isAdmin()) {
            wrapper.eq(OaApply::getCreateBy, currentUserId());
        }
        wrapper.orderByDesc(OaApply::getCreateTime);
        Page<OaApply> page = applyMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    public OaApply getDetail(Long id) {
        OaApply apply = mustExist(id);
        // 读取类越权一律 404：不泄露“这条数据存在”
        if (!isAdmin() && !ownedByMe(apply)) {
            throw new BizException(404, "申请单不存在或无权访问");
        }
        return apply;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(OaApply apply) {
        apply.setApplyNo(nextApplyNo());
        apply.setStatus(STATUS_DRAFT);
        apply.setApplyTime(LocalDateTime.now());
        applyMapper.insert(apply);
        log.info("新建{}申请单 id={} no={}", apply.getBizType(), apply.getId(), apply.getApplyNo());
        return apply.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(OaApply apply) {
        OaApply db = loadForWrite(apply.getId());
        if (db.getStatus() != STATUS_DRAFT) {
            throw new BizException(409, "申请单已提交，不能修改");
        }
        applyMapper.updateById(apply);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id, String flowKey) {
        OaApply db = loadForWrite(id);
        if (db.getStatus() != STATUS_DRAFT) {
            throw new BizException(409, "仅草稿状态可提交审批");
        }
        StartFlowCmd cmd = new StartFlowCmd();
        cmd.setFlowKey(flowKey);
        cmd.setBizType("oa_apply");
        cmd.setBizId(id);
        cmd.setTitle(db.getTitle());
        // 类型塞进流程变量，流程定义里按 bizType 走不同审批人
        cmd.getVariables().put("bizType", db.getBizType());
        Long instanceId = workflowService.start(cmd);
        db.setStatus(STATUS_APPROVING);
        db.setInstanceId(instanceId);
        applyMapper.updateById(db);
        log.info("申请单提交审批 no={} flow={} instance={}", db.getApplyNo(), flowKey, instanceId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long id) {
        OaApply db = loadForWrite(id);
        if (db.getStatus() != STATUS_APPROVING) {
            throw new BizException(409, "仅审批中的申请可撤销");
        }
        // 撤销业务单的同时把流程实例一并撤了，免得流程还挂在审批人待办里
        if (db.getInstanceId() != null) {
            workflowService.revoke(db.getInstanceId(), null);
        }
        db.setStatus(STATUS_REVOKED);
        applyMapper.updateById(db);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        OaApply db = loadForWrite(id);
        if (db.getStatus() != STATUS_DRAFT) {
            throw new BizException(409, "仅草稿可删除");
        }
        applyMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleFlowResult(Long bizId, boolean pass) {
        OaApply db = applyMapper.selectById(bizId);
        if (db == null) {
            log.warn("流程回调找不到申请单 bizId={}", bizId);
            return;
        }
        // 流程已经在走了，这里只认结果；重复回调按幂等处理
        if (db.getStatus() != STATUS_APPROVING) {
            return;
        }
        db.setStatus(pass ? STATUS_PASSED : STATUS_REJECTED);
        applyMapper.updateById(db);
        log.info("申请单流程结束 no={} 结果={}", db.getApplyNo(), pass ? "通过" : "驳回");
    }

    /**
     * 单号生成：OA + 年月 + 4 位流水。流水按当月已有单数递增，
     * 并发下靠唯一索引兜底（重号会插入失败，由前端重试）。
     */
    private String nextApplyNo() {
        String month = LocalDateTime.now().format(NO_MONTH);
        Long count = applyMapper.selectCount(
                new LambdaQueryWrapper<OaApply>().likeRight(OaApply::getApplyNo, "OA" + month));
        long seq = (count == null ? 0L : count) + 1;
        return String.format("OA%s-%04d", month, seq);
    }

    /** 只校存在性（404），不带归属——供本类内部拼接用 */
    private OaApply mustExist(Long id) {
        OaApply apply = applyMapper.selectById(id);
        if (apply == null) {
            throw new BizException(404, "申请单不存在或已删除");
        }
        return apply;
    }

    /** 动作类（改/提交/撤回/删）加载：非归属越权一律 403，且不执行写 SQL */
    private OaApply loadForWrite(Long id) {
        OaApply apply = mustExist(id);
        if (!isAdmin() && !ownedByMe(apply)) {
            throw new BizException(403, "无权操作他人申请单");
        }
        return apply;
    }

    private boolean ownedByMe(OaApply apply) {
        return Objects.equals(apply.getCreateBy(), currentUserId());
    }

    /** 是否超管（role_key=admin）；数据源未装配时按非超管处理（保守） */
    private boolean isAdmin() {
        DataScopeProvider provider = dataScopeProviderHolder == null ? null : dataScopeProviderHolder.getIfAvailable();
        return provider != null && provider.isAdmin(currentUserId());
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
