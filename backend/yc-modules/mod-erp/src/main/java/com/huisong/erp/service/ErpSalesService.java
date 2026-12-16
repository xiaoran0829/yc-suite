package com.huisong.erp.service;

import com.huisong.common.core.PageResult;
import com.huisong.erp.dto.PurchaseForm;
import com.huisong.erp.dto.SalesShipForm;
import com.huisong.erp.entity.ErpSales;
import com.huisong.erp.entity.ErpSalesItem;

import java.util.List;

/**
 * 销售业务接口（V1.2）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public interface ErpSalesService {

    PageResult<ErpSales> page(String keyword, Integer status, int pageNum, int pageSize);

    List<ErpSalesItem> items(Long salesId);

    /** 新建销售单（submit=true 直接待出库） */
    Long create(PurchaseForm form, Long operatorId);

    /** 下达（草稿 → 待出库） */
    void submit(Long id);

    /** 取消（已有出库记录不允许） */
    void cancel(Long id);

    /**
     * 出库发货：校验库存 → 扣减 + 写 SALES 流水，同一事务。
     *
     * @return 发货后订单状态
     */
    int ship(Long id, SalesShipForm form, Long operatorId);
}
