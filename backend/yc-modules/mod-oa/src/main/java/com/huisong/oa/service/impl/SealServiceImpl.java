package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.dto.SealQuery;
import com.huisong.oa.dto.SealSignCmd;
import com.huisong.oa.dto.SealVerifyResult;
import com.huisong.oa.entity.OaSeal;
import com.huisong.oa.mapper.OaSealMapper;
import com.huisong.oa.service.SealService;
import com.huisong.oa.util.SealHash;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 电子签章业务实现（演示级）。
 *
 * @author 小林
 * @since 2026-10-07
 */
@Service
public class SealServiceImpl implements SealService {

    private static final Logger log = LoggerFactory.getLogger(SealServiceImpl.class);

    private static final int STATUS_PENDING = 0;
    private static final int STATUS_SIGNED = 1;

    private final OaSealMapper sealMapper;

    public SealServiceImpl(OaSealMapper sealMapper) {
        this.sealMapper = sealMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long initiate(OaSeal seal) {
        if (!StringUtils.hasText(seal.getBizNo())) {
            throw new BizException(400, "业务单号不能为空");
        }
        seal.setStatus(STATUS_PENDING);
        if (seal.getInitiatorId() == null) {
            seal.setInitiatorId(currentUserId());
        }
        sealMapper.insert(seal);
        log.info("发起电子签章 id={} bizNo={} attachment={}",
                seal.getId(), seal.getBizNo(), seal.getContractAttachmentId());
        return seal.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sign(Long id, SealSignCmd cmd) {
        OaSeal db = mustExist(id);
        if (!StringUtils.hasText(cmd.getSealSha256())) {
            throw new BizException(400, "签章摘要(sha256)不能为空");
        }
        db.setSigner(cmd.getSigner());
        db.setSealSha256(cmd.getSealSha256().trim());
        db.setStatus(STATUS_SIGNED);
        db.setSignTime(LocalDateTime.now());
        sealMapper.updateById(db);
        log.info("电子签章签署完成 id={} signer={}", id, cmd.getSigner());
    }

    @Override
    public OaSeal getDetail(Long id) {
        return mustExist(id);
    }

    @Override
    public PageResult<OaSeal> page(SealQuery query) {
        LambdaQueryWrapper<OaSeal> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(OaSeal::getBizNo, query.getKeyword())
                    .or().like(OaSeal::getSigner, query.getKeyword()));
        }
        if (query.getStatus() != null) {
            wrapper.eq(OaSeal::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(OaSeal::getCreateTime);
        Page<OaSeal> page = sealMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    public SealVerifyResult verify(Long id, String provided) {
        OaSeal db = mustExist(id);
        boolean matched = SealHash.matches(db.getSealSha256(), provided);
        log.info("电子签章验签 id={} matched={}", id, matched);
        return new SealVerifyResult(id, matched, db.getSealSha256(), provided);
    }

    private OaSeal mustExist(Long id) {
        OaSeal seal = sealMapper.selectById(id);
        if (seal == null) {
            throw new BizException(404, "签章记录不存在或已删除");
        }
        return seal;
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
