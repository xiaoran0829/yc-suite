package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaDoc;
import com.huisong.oa.mapper.OaDocMapper;
import com.huisong.oa.service.DocService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 公文服务实现。
 *
 * <p>状态机单向推进，只允许「当前状态 → 下一状态」，跳步或回退一律拒绝；
 * 退回会产生新状态 6（已退回），拟稿人修改后重新提交回到 1。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class DocServiceImpl implements DocService {

    private static final int ST_DRAFT = 0;
    private static final int ST_CHECKING = 1;
    private static final int ST_TO_SIGN = 2;
    private static final int ST_SIGNED = 3;
    private static final int ST_ISSUED = 4;
    private static final int ST_ARCHIVED = 5;
    private static final int ST_BACK = 6;

    private final OaDocMapper docMapper;

    public DocServiceImpl(OaDocMapper docMapper) {
        this.docMapper = docMapper;
    }

    @Override
    public PageResult<OaDoc> page(String title, String docType, Integer status, int pageNum, int pageSize) {
        LambdaQueryWrapper<OaDoc> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(title)) {
            w.like(OaDoc::getTitle, title);
        }
        if (StringUtils.hasText(docType)) {
            w.eq(OaDoc::getDocType, docType);
        }
        if (status != null) {
            w.eq(OaDoc::getStatus, status);
        }
        w.orderByDesc(OaDoc::getCreateTime);
        Page<OaDoc> p = docMapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public OaDoc detail(Long id) {
        return mustGet(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaDoc doc, Long operatorId) {
        if (!StringUtils.hasText(doc.getTitle())) {
            throw new BizException(400, "公文标题不能为空");
        }
        if (!StringUtils.hasText(doc.getDocType())) {
            throw new BizException(400, "请选择文种");
        }
        if (doc.getId() == null) {
            doc.setDocNo(nextDocNo());
            doc.setDrafterId(operatorId);
            doc.setStatus(ST_DRAFT);
            doc.setSecrecy(StringUtils.hasText(doc.getSecrecy()) ? doc.getSecrecy() : "PUBLIC");
            doc.setUrgency(StringUtils.hasText(doc.getUrgency()) ? doc.getUrgency() : "NORMAL");
            doc.setTenantId(0L);
            doc.setCreateTime(LocalDateTime.now());
            doc.setUpdateTime(LocalDateTime.now());
            doc.setDelFlag(0);
            docMapper.insert(doc);
            return doc.getId();
        }
        OaDoc old = mustGet(doc.getId());
        if (old.getStatus() != ST_DRAFT && old.getStatus() != ST_BACK) {
            throw new BizException(409, "只有拟稿或退回状态可以修改");
        }
        OaDoc upd = new OaDoc();
        upd.setId(old.getId());
        upd.setDocType(doc.getDocType());
        upd.setTitle(doc.getTitle());
        upd.setSecrecy(doc.getSecrecy());
        upd.setUrgency(doc.getUrgency());
        upd.setMainTo(doc.getMainTo());
        upd.setCopyTo(doc.getCopyTo());
        upd.setContent(doc.getContent());
        upd.setAttachUrl(doc.getAttachUrl());
        upd.setDeptId(doc.getDeptId());
        upd.setUpdateTime(LocalDateTime.now());
        docMapper.updateById(upd);
        return old.getId();
    }

    @Override
    public void submit(Long id, Long operatorId) {
        OaDoc d = mustGet(id);
        if (d.getStatus() != ST_DRAFT && d.getStatus() != ST_BACK) {
            throw new BizException(409, "只有拟稿或退回状态可以提交核稿");
        }
        move(id, ST_CHECKING, null);
    }

    @Override
    public void check(Long id, Long operatorId) {
        OaDoc d = mustGet(id);
        if (d.getStatus() != ST_CHECKING) {
            throw new BizException(409, "只有核稿状态可以核稿");
        }
        OaDoc upd = new OaDoc();
        upd.setId(id);
        upd.setStatus(ST_TO_SIGN);
        upd.setCheckerId(operatorId);
        upd.setCheckTime(LocalDateTime.now());
        upd.setUpdateTime(LocalDateTime.now());
        docMapper.updateById(upd);
    }

    @Override
    public void sign(Long id, Long operatorId) {
        OaDoc d = mustGet(id);
        if (d.getStatus() != ST_TO_SIGN) {
            throw new BizException(409, "只有待签发状态可以签发");
        }
        OaDoc upd = new OaDoc();
        upd.setId(id);
        upd.setStatus(ST_SIGNED);
        upd.setSignerId(operatorId);
        upd.setSignTime(LocalDateTime.now());
        upd.setUpdateTime(LocalDateTime.now());
        docMapper.updateById(upd);
    }

    @Override
    public void issue(Long id, Long operatorId) {
        OaDoc d = mustGet(id);
        if (d.getStatus() != ST_SIGNED) {
            throw new BizException(409, "只有已签发状态可以分发");
        }
        OaDoc upd = new OaDoc();
        upd.setId(id);
        upd.setStatus(ST_ISSUED);
        upd.setIssueTime(LocalDateTime.now());
        upd.setUpdateTime(LocalDateTime.now());
        docMapper.updateById(upd);
    }

    @Override
    public void archive(Long id, Long operatorId) {
        OaDoc d = mustGet(id);
        if (d.getStatus() != ST_ISSUED) {
            throw new BizException(409, "只有已分发状态可以归档");
        }
        OaDoc upd = new OaDoc();
        upd.setId(id);
        upd.setStatus(ST_ARCHIVED);
        upd.setArchiveDate(LocalDate.now());
        upd.setUpdateTime(LocalDateTime.now());
        docMapper.updateById(upd);
    }

    @Override
    public void back(Long id, String reason, Long operatorId) {
        OaDoc d = mustGet(id);
        if (d.getStatus() == ST_ARCHIVED) {
            throw new BizException(409, "已归档的公文不能退回");
        }
        if (!StringUtils.hasText(reason)) {
            throw new BizException(400, "请填写退回原因");
        }
        OaDoc upd = new OaDoc();
        upd.setId(id);
        upd.setStatus(ST_BACK);
        upd.setBackReason(reason);
        upd.setUpdateTime(LocalDateTime.now());
        docMapper.updateById(upd);
    }

    @Override
    public List<OaDoc> mine(Long userId) {
        return docMapper.selectList(new LambdaQueryWrapper<OaDoc>()
                .and(x -> x.eq(OaDoc::getDrafterId, userId)
                        .or().eq(OaDoc::getCheckerId, userId)
                        .or().eq(OaDoc::getSignerId, userId))
                .orderByDesc(OaDoc::getCreateTime));
    }

    // ---------- 内部 ----------

    private void move(Long id, int status, Long operatorId) {
        OaDoc upd = new OaDoc();
        upd.setId(id);
        upd.setStatus(status);
        upd.setUpdateTime(LocalDateTime.now());
        docMapper.updateById(upd);
    }

    private OaDoc mustGet(Long id) {
        OaDoc d = docMapper.selectById(id);
        if (d == null) {
            throw new BizException(404, "公文不存在");
        }
        return d;
    }

    /** 发文字号：慧淞〔2026〕1号，按年自增 */
    private String nextDocNo() {
        String year = String.valueOf(LocalDate.now().getYear());
        String prefix = "慧淞〔" + year + "〕";
        Long n = docMapper.selectCount(new LambdaQueryWrapper<OaDoc>()
                .likeRight(OaDoc::getDocNo, prefix));
        return prefix + ((n == null ? 0 : n) + 1) + "号";
    }
}
