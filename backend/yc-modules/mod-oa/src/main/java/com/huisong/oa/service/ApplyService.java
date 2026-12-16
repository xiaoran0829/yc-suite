package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.dto.ApplyQuery;
import com.huisong.oa.entity.OaApply;

/**
 * OA 申请单业务接口（审批中心）。
 *
 * @author 小林
 * @since 2026-10-19
 */
public interface ApplyService {

    PageResult<OaApply> pageApplies(ApplyQuery query);

    OaApply getDetail(Long id);

    /** 新增（草稿），返回主键 */
    Long create(OaApply apply);

    /** 修改，仅草稿可改 */
    void update(OaApply apply);

    /** 提交审批：发起流程实例，状态转「审批中」 */
    void submit(Long id, String flowKey);

    /** 撤销：仅审批中可撤 */
    void revoke(Long id);

    /** 删除，仅草稿可删 */
    void delete(Long id);

    /**
     * 流程结果回调（由 workflow 在流程结束时调用）。
     *
     * @param bizId 申请单ID
     * @param pass  true=通过 false=驳回
     */
    void handleFlowResult(Long bizId, boolean pass);
}
