package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaDoc;

/**
 * 公文服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface DocService {

    PageResult<OaDoc> page(String title, String docType, Integer status, int pageNum, int pageSize);

    OaDoc detail(Long id);

    /** 拟稿（新建）或修改草稿 */
    Long save(OaDoc doc, Long operatorId);

    /** 提交核稿（0 → 1） */
    void submit(Long id, Long operatorId);

    /** 核稿通过（1 → 2） */
    void check(Long id, Long operatorId);

    /** 签发（2 → 3） */
    void sign(Long id, Long operatorId);

    /** 分发（3 → 4） */
    void issue(Long id, Long operatorId);

    /** 归档（4 → 5） */
    void archive(Long id, Long operatorId);

    /** 退回（任意 → 6） */
    void back(Long id, String reason, Long operatorId);

    /** 我的公文（我拟稿/核稿/签发） */
    java.util.List<OaDoc> mine(Long userId);
}
