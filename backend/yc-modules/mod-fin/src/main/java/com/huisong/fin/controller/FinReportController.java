package com.huisong.fin.controller;

import com.huisong.common.core.R;
import com.huisong.fin.service.FinReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 财务报表接口。
 *
 * @author 技术线
 * @since 2026-12-14
 */
@RestController
@RequestMapping("/api/v1/fin/reports")
public class FinReportController {

    private final FinReportService reportService;

    public FinReportController(FinReportService reportService) {
        this.reportService = reportService;
    }

    /** 科目余额表 */
    @GetMapping("/trial-balance")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<List<Map<String, Object>>> trialBalance(@RequestParam String period) {
        return R.ok(reportService.trialBalance(period));
    }

    /** 资产负债表 */
    @GetMapping("/balance-sheet")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<Map<String, Object>> balanceSheet(@RequestParam String period) {
        return R.ok(reportService.balanceSheet(period));
    }

    /** 现金流量表 */
    @GetMapping("/cash-flow")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<Map<String, Object>> cashFlow(@RequestParam String period) {
        return R.ok(reportService.cashFlow(period));
    }

    /** 科目明细账 */
    @GetMapping("/detail-ledger")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<List<Map<String, Object>>> detailLedger(@RequestParam String subjectCode,
                                                     @RequestParam String from,
                                                     @RequestParam String to) {
        return R.ok(reportService.detailLedger(subjectCode, from, to));
    }

    /** 总账 */
    @GetMapping("/general-ledger")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<List<Map<String, Object>>> generalLedger(@RequestParam String period) {
        return R.ok(reportService.generalLedger(period));
    }

    /** 利润表 */
    @GetMapping("/income-statement")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<Map<String, Object>> incomeStatement(@RequestParam String period) {
        return R.ok(reportService.incomeStatement(period));
    }
}