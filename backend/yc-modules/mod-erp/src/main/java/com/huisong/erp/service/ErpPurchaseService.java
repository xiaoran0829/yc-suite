package com.huisong.erp.service;

import com.huisong.common.core.PageResult;
import com.huisong.erp.dto.PurchaseForm;
import com.huisong.erp.dto.PurchaseReceiveForm;
import com.huisong.erp.entity.ErpPurchase;
import com.huisong.erp.entity.ErpPurchaseItem;

import java.util.List;

/**
 * 采购业务接口。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public interface ErpPurchaseService {

    PageResult<ErpPurchase> page(String keyword, Integer status, int pageNum, int pageSize);

    /** 采购单明细 */
    List<ErpPurchaseItem> items(Long purchaseId);

    /** 新建采购单（submit=true 直接待收货，否则草稿） */
    Long create(PurchaseForm form, Long operatorId);

    /** 下达（草稿 → 待收货） */
    void submit(Long id);

    /** 取消（草稿/待收货可取消；已收货的不允许） */
    void cancel(Long id);

    /**
     * 收货入库：更新已收数量 + 加库存 + 写流水，同一事务。
     *
     * @return 本次收货后单据状态
     */
    int receive(Long id, PurchaseReceiveForm form, Long operatorId);
}
