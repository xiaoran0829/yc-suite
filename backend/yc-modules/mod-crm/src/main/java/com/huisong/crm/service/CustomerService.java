package com.huisong.crm.service;

import com.huisong.common.core.PageResult;
import com.huisong.crm.dto.CustomerQuery;
import com.huisong.crm.entity.CrmCustomer;

/**
 * 客户业务接口。
 *
 * @author 小林
 * @since 2026-10-19
 */
public interface CustomerService {

    PageResult<CrmCustomer> page(CustomerQuery query);

    CrmCustomer getDetail(Long id);

    Long create(CrmCustomer customer);

    void update(CrmCustomer customer);

    void delete(Long id);

    /** 退回公海 */
    void toSea(Long id);

    /** 公海领取，userId 为空时取当前登录人 */
    void claim(Long id, Long userId);

    /** 主管把客户分给某个销售 */
    void assign(Long id, Long ownerId);
}
