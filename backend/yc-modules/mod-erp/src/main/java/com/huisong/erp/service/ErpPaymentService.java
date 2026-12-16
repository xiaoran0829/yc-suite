package com.huisong.erp.service;

import com.huisong.common.core.PageResult;
import com.huisong.erp.entity.ErpPayment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * 收付款登记。
 *
 * @author 技术线
 * @since 2026-12-11
 */
public interface ErpPaymentService {

    /** 分页（type 为空查全部） */
    PageResult<ErpPayment> page(String payType, Long partyId, LocalDate from, LocalDate to,
                                int pageNum, int pageSize);

    /** 登记一笔收/付款 */
    Long create(ErpPayment payment, Long operatorId);

    /** 撤销（逻辑删除，金额随之从汇总里消失） */
    void remove(Long id);

    /** 按往来单位汇总已收/已付金额：key = partyId，value = 金额合计 */
    Map<Long, BigDecimal> sumByParty(String payType, LocalDate from, LocalDate to);
}
