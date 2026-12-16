package com.huisong.erp.service;

import com.huisong.erp.dto.PurchaseSummaryRow;
import com.huisong.erp.dto.StockTurnoverRow;

import java.time.LocalDate;
import java.util.List;

/**
 * 进销存报表。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public interface ErpReportService {

    /** 采购对账：按供应商汇总（不含已取消单据） */
    List<PurchaseSummaryRow> purchaseSummary(LocalDate from, LocalDate to);

    /** 库存周转：按物料，统计近 N 天出入库 */
    List<StockTurnoverRow> stockTurnover(int days);

    /** 应收：按客户汇总销售单（不含已取消） */
    List<com.huisong.erp.dto.FinanceRow> receivable(java.time.LocalDate from, java.time.LocalDate to);

    /** 应付：按供应商汇总采购单（不含已取消） */
    List<com.huisong.erp.dto.FinanceRow> payable(java.time.LocalDate from, java.time.LocalDate to);
}
