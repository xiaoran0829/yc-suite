package com.huisong.crm.service;

import com.huisong.common.core.PageResult;
import com.huisong.crm.dto.FollowQuery;
import com.huisong.crm.entity.CrmFollow;

/**
 * 跟进记录业务接口。
 *
 * @author 小林
 * @since 2026-10-24
 */
public interface FollowService {

    PageResult<CrmFollow> page(FollowQuery query);

    Long add(CrmFollow follow);
}
