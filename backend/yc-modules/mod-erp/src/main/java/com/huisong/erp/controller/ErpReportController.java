package com.huisong.erp.controller;

import com.huisong.common.core.R;
import com.huisong.erp.dto.PurchaseSummaryRow;
import com.huisong.erp.dto.StockTurnoverRow;
import com.huisong.erp.service.ErpReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 进销存报表接口（V1.2）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/api/v1/erp/reports")
public class ErpReportController {

    private final ErpReportService reportService;

    public ErpReportController(ErpReportService reportService) {
        this.reportService = reportService;
    }

    /** 采购对账（按供应商） */
    @GetMapping("/purchase-summary")
    @PreAuthorize("@ss.hasPermi('erp:report:view')")
    public R<List<PurchaseSummaryRow>> purchaseSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reportService.purchaseSummary(from, to));
    }

    /** 采购对账导出（CSV，带 BOM，Excel 直接打开不乱码） */
    @GetMapping("/purchase-summary/export")
    @PreAuthorize("@ss.hasPermi('erp:report:view')")
    public void exportPurchaseSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        List<PurchaseSummaryRow> rows = reportService.purchaseSummary(from, to);
        java.util.List<String> headers = java.util.List.of("供应商", "单数", "采购总额", "已收货金额", "未收金额");
        java.util.List<java.util.List<Object>> body = new java.util.ArrayList<>();
        for (PurchaseSummaryRow r : rows) {
            body.add(java.util.List.of(r.getSupplierName(), r.getDocCount(),
                    r.getTotalAmount(), r.getReceivedAmount(), r.getPendingAmount()));
        }
        com.huisong.framework.util.CsvExportUtil.write(response, "采购对账.csv", headers, body);
    }

    /** 库存周转导出 */
    @GetMapping("/stock-turnover/export")
    @PreAuthorize("@ss.hasPermi('erp:report:view')")
    public void exportStockTurnover(@RequestParam(defaultValue = "30") int days,
                                    jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        List<StockTurnoverRow> rows = reportService.stockTurnover(days);
        java.util.List<String> headers = java.util.List.of("物料编码", "物料名称", "单位", "期末库存",
                "期间入库", "期间出库", "日均出库", "周转天数", "低于安全库存");
        java.util.List<java.util.List<Object>> body = new java.util.ArrayList<>();
        for (StockTurnoverRow r : rows) {
            body.add(java.util.List.of(String.valueOf(r.getMaterialNo()), String.valueOf(r.getMaterialName()),
                    String.valueOf(r.getUnit()), r.getStockQty(), r.getInQty(), r.getOutQty(), r.getDailyOut(),
                    r.getTurnoverDays() == null ? "—" : r.getTurnoverDays(),
                    Boolean.TRUE.equals(r.getBelowSafe()) ? "是" : "否"));
        }
        com.huisong.framework.util.CsvExportUtil.write(response, "库存周转.csv", headers, body);
    }

    /** 应收（按客户） */
    @GetMapping("/receivable")
    @PreAuthorize("@ss.hasPermi('erp:report:view')")
    public R<List<com.huisong.erp.dto.FinanceRow>> receivable(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reportService.receivable(from, to));
    }

    /** 应付（按供应商） */
    @GetMapping("/payable")
    @PreAuthorize("@ss.hasPermi('erp:report:view')")
    public R<List<com.huisong.erp.dto.FinanceRow>> payable(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(reportService.payable(from, to));
    }

    /** 库存周转（按物料） */
    @GetMapping("/stock-turnover")
    @PreAuthorize("@ss.hasPermi('erp:report:view')")
    public R<List<StockTurnoverRow>> stockTurnover(@RequestParam(defaultValue = "30") int days) {
        return R.ok(reportService.stockTurnover(days));
    }
}
