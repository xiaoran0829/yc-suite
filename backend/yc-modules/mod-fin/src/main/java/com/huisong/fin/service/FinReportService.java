package com.huisong.fin.service;

import java.util.List;
import java.util.Map;

/**
 * 财务报表服务。
 *
 * <p>数据来源：已记账凭证（status=2）。期间累计口径为「期初至当前期末」。</p>
 *
 * @author 技术线
 * @since 2026-12-14
 */
public interface FinReportService {

    /**
     * 科目余额表。
     *
     * @param period 会计期间 yyyy-MM，取该期末余额
     * @return 每行含 code / name / category / direction / opening / debit / credit / closing
     */
    List<Map<String, Object>> trialBalance(String period);

    /**
     * 资产负债表。
     *
     * @param period 期末期间
     * @return { assets: [...], liabilities: [...], equity: [...], totals: {...} }
     */
    Map<String, Object> balanceSheet(String period);

    /**
     * 利润表。
     *
     * @param period 本期期间
     * @return { items: [...], totals: {...} }
     */
    Map<String, Object> incomeStatement(String period);

    /**
     * 现金流量表（直接法，按对方科目归类到经营/投资/筹资活动）。
     *
     * @param period 期间 yyyy-MM
     */
    Map<String, Object> cashFlow(String period);

    /**
     * 科目明细账。
     *
     * @param subjectCode 科目编码
     * @param from 起始期间 yyyy-MM
     * @param to 截止期间 yyyy-MM
     */
    List<Map<String, Object>> detailLedger(String subjectCode, String from, String to);

    /**
     * 总账：按一级科目汇总（期初/本期借/本期贷/期末）。
     */
    List<Map<String, Object>> generalLedger(String period);
}