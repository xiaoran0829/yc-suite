package com.huisong.crm.service;

import com.huisong.common.core.PageResult;
import com.huisong.crm.dto.OpportunityQuery;
import com.huisong.crm.entity.CrmOpportunity;

/**
 * 商机业务接口。
 *
 * @author 小林
 * @since 2026-10-24
 */
public interface OpportunityService {

    PageResult<CrmOpportunity> page(OpportunityQuery query);

    CrmOpportunity getDetail(Long id);

    Long create(CrmOpportunity opportunity);

    void update(CrmOpportunity opportunity);

    void changeStage(Long id, Integer stage, Integer winRate);

    void delete(Long id);
}
