package com.huisong.fin.service.impl;

import com.huisong.fin.service.FinReportService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 财务报表实现。
 *
 * <p>取数逻辑：
 * <ul>
 *   <li>期初余额：period 之前的全部已记账凭证</li>
 *   <li>本期发生：period 当期的已记账凭证</li>
 *   <li>期末余额 = 期初 + 本期借方 − 本期贷方（资产/成本类）；负债/权益/损益类反向</li>
 * </ul>
 * 只统计 is_detail=1 的末级科目，避免父子科目重复计算。</p>
 *
 * @author 技术线
 * @since 2026-12-14
 */
@Service
public class FinReportServiceImpl implements FinReportService {

    private final JdbcTemplate jdbc;

    public FinReportServiceImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Map<String, Object>> trialBalance(String period) {
        if (!StringUtils.hasText(period)) {
            throw new IllegalArgumentException("请指定会计期间，格式 yyyy-MM");
        }
        String sql = ""
                + "SELECT a.account_code AS code, a.account_name AS name, a.category AS category, "
                + "       a.direction AS direction, "
                + "       COALESCE(SUM(CASE WHEN v.period < ? THEN "
                + "         (CASE WHEN i.direction = 'DEBIT' THEN i.amount ELSE -i.amount END) ELSE 0 END), 0) AS opening, "
                + "       COALESCE(SUM(CASE WHEN v.period = ? AND i.direction = 'DEBIT' THEN i.amount ELSE 0 END), 0) AS debit, "
                + "       COALESCE(SUM(CASE WHEN v.period = ? AND i.direction = 'CREDIT' THEN i.amount ELSE 0 END), 0) AS credit, "
                + "       COALESCE(SUM(CASE WHEN v.period <= ? THEN "
                + "         (CASE WHEN i.direction = 'DEBIT' THEN i.amount ELSE -i.amount END) ELSE 0 END), 0) AS closing "
                + "FROM yc_fin_account a "
                + "LEFT JOIN yc_fin_voucher_item i ON i.subject_code = a.account_code "
                + "LEFT JOIN yc_fin_voucher v ON v.id = i.voucher_id AND v.status = 2 "
                + "WHERE a.is_detail = 1 "
                + "GROUP BY a.account_code, a.account_name, a.category, a.direction "
                + "ORDER BY a.account_code";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, period, period, period, period);
        // SQL 口径：借方为正、贷方为负；资产类正数，负债/权益类负数，报表用 abs() 取正
        return rows;
    }

    @Override
    public Map<String, Object> balanceSheet(String period) {
        List<Map<String, Object>> tb = trialBalance(period);
        Map<String, BigDecimal> bal = new LinkedHashMap<>();
        for (Map<String, Object> r : tb) {
            bal.put(String.valueOf(field(r, "code")), num(field(r, "closing")));
        }

        // ---------- 资产 ----------
        List<Map<String, Object>> assets = new ArrayList<>();
        BigDecimal money = sum(bal, "1001", "100201", "100202");
        BigDecimal receivable = sum(bal, "1122");
        BigDecimal prepay = sum(bal, "1123");
        BigDecimal otherRecv = sum(bal, "1221");
        BigDecimal inventory = sum(bal, "1403", "1405", "4001");
        BigDecimal curAssets = money.add(receivable).add(prepay).add(otherRecv).add(inventory);

        assets.add(row("货币资金", money));
        assets.add(row("应收账款", receivable));
        assets.add(row("预付账款", prepay));
        assets.add(row("其他应收款", otherRecv));
        assets.add(row("存货", inventory));
        assets.add(row("流动资产合计", curAssets, true));

        BigDecimal fixedCost = sum(bal, "1601");
        BigDecimal deprec = sum(bal, "1602");   // 贷方科目，trialBalance 已转为负数
        BigDecimal fixedNet = fixedCost.add(deprec);
        BigDecimal nonCur = fixedNet;

        assets.add(row("固定资产原价", fixedCost));
        assets.add(row("减：累计折旧", deprec.abs()));
        assets.add(row("固定资产账面价值", fixedNet));
        assets.add(row("非流动资产合计", nonCur, true));

        BigDecimal totalAssets = curAssets.add(nonCur);

        // ---------- 负债 ----------
        List<Map<String, Object>> liabilities = new ArrayList<>();
        BigDecimal payable = sum(bal, "2202").abs();
        BigDecimal advance = sum(bal, "2203").abs();
        BigDecimal payroll = sum(bal, "2211").abs();
        BigDecimal tax = sum(bal, "2221", "222101", "222102").abs();
        BigDecimal otherPay = sum(bal, "2241").abs();
        BigDecimal totalLiab = payable.add(advance).add(payroll).add(tax).add(otherPay);

        liabilities.add(row("应付账款", payable));
        liabilities.add(row("预收账款", advance));
        liabilities.add(row("应付职工薪酬", payroll));
        liabilities.add(row("应交税费", tax));
        liabilities.add(row("其他应付款", otherPay));
        liabilities.add(row("流动负债合计", totalLiab, true));
        liabilities.add(row("负债合计", totalLiab, true));

        // ---------- 权益 ----------
        List<Map<String, Object>> equity = new ArrayList<>();
        BigDecimal capital = sum(bal, "3001").abs();
        BigDecimal retained = sum(bal, "3103", "3104").abs();
        BigDecimal totalEquity = capital.add(retained);

        equity.add(row("实收资本", capital));
        equity.add(row("未分配利润", retained));
        equity.add(row("所有者权益合计", totalEquity, true));

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("totalAssets", totalAssets);
        totals.put("totalLiabilities", totalLiab);
        totals.put("totalEquity", totalEquity);
        totals.put("totalLiabAndEquity", totalLiab.add(totalEquity));
        totals.put("balanced", totalAssets.compareTo(totalLiab.add(totalEquity)) == 0);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("period", period);
        out.put("assets", assets);
        out.put("liabilities", liabilities);
        out.put("equity", equity);
        out.put("totals", totals);
        return out;
    }

    @Override
    public Map<String, Object> incomeStatement(String period) {
        if (!StringUtils.hasText(period)) {
            throw new IllegalArgumentException("请指定会计期间，格式 yyyy-MM");
        }
        String ytdStart = period.substring(0, 4) + "-01";
        Map<String, BigDecimal> cur = sumProfit(period, period);
        Map<String, BigDecimal> ytd = sumProfit(ytdStart, period);

        BigDecimal revenue = cur.get("revenue");
        BigDecimal cost = cur.get("cost");
        BigDecimal taxSur = cur.get("taxSur");
        BigDecimal sellExp = cur.get("sellExp");
        BigDecimal adminExp = cur.get("adminExp");
        BigDecimal finExp = cur.get("finExp");
        BigDecimal nonOpIn = cur.get("nonOpIn");
        BigDecimal nonOpOut = cur.get("nonOpOut");

        BigDecimal opProfit = revenue.subtract(cost).subtract(taxSur)
                .subtract(sellExp).subtract(adminExp).subtract(finExp);
        BigDecimal totalProfit = opProfit.add(nonOpIn).subtract(nonOpOut);
        BigDecimal incomeTax = totalProfit.compareTo(BigDecimal.ZERO) > 0
                ? totalProfit.multiply(new BigDecimal("0.25")).setScale(2, java.math.RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal netProfit = totalProfit.subtract(incomeTax);

        BigDecimal yRevenue = ytd.get("revenue");
        BigDecimal yCost = ytd.get("cost");
        BigDecimal yTaxSur = ytd.get("taxSur");
        BigDecimal ySellExp = ytd.get("sellExp");
        BigDecimal yAdminExp = ytd.get("adminExp");
        BigDecimal yFinExp = ytd.get("finExp");
        BigDecimal yNonOpIn = ytd.get("nonOpIn");
        BigDecimal yNonOpOut = ytd.get("nonOpOut");
        BigDecimal yOpProfit = yRevenue.subtract(yCost).subtract(yTaxSur)
                .subtract(ySellExp).subtract(yAdminExp).subtract(yFinExp);
        BigDecimal yTotalProfit = yOpProfit.add(yNonOpIn).subtract(yNonOpOut);
        BigDecimal yIncomeTax = yTotalProfit.compareTo(BigDecimal.ZERO) > 0
                ? yTotalProfit.multiply(new BigDecimal("0.25")).setScale(2, java.math.RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal yNetProfit = yTotalProfit.subtract(yIncomeTax);

        List<Map<String, Object>> items = new ArrayList<>();
        items.add(row2("一、营业收入", revenue, yRevenue, true));
        items.add(row2("减：营业成本", cost, yCost, false));
        items.add(row2("　　税金及附加", taxSur, yTaxSur, false));
        items.add(row2("　　销售费用", sellExp, ySellExp, false));
        items.add(row2("　　管理费用", adminExp, yAdminExp, false));
        items.add(row2("　　财务费用", finExp, yFinExp, false));
        items.add(row2("二、营业利润", opProfit, yOpProfit, true));
        items.add(row2("加：营业外收入", nonOpIn, yNonOpIn, false));
        items.add(row2("减：营业外支出", nonOpOut, yNonOpOut, false));
        items.add(row2("三、利润总额", totalProfit, yTotalProfit, true));
        items.add(row2("减：所得税费用", incomeTax, yIncomeTax, false));
        items.add(row2("四、净利润", netProfit, yNetProfit, true));

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("revenue", revenue);
        totals.put("cost", cost);
        totals.put("operatingProfit", opProfit);
        totals.put("totalProfit", totalProfit);
        totals.put("netProfit", netProfit);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("period", period);
        out.put("items", items);
        out.put("totals", totals);
        return out;
    }

    /** 汇总一段期间（含首尾）的损益类科目金额，返回各科目口径 */
    private Map<String, BigDecimal> sumProfit(String from, String to) {
        // 方向判断放在 SQL 里：贷方为正、借方为负
        String sql = ""
                + "SELECT i.subject_code AS code, "
                + "       SUM(CASE WHEN i.direction = 'CREDIT' THEN i.amount ELSE -i.amount END) AS amt "
                + "FROM yc_fin_voucher_item i "
                + "JOIN yc_fin_voucher v ON v.id = i.voucher_id "
                + "WHERE v.status = 2 AND v.period >= ? AND v.period <= ? "
                + "  AND (v.biz_type IS NULL OR v.biz_type <> 'TRANSFER') "
                + "GROUP BY i.subject_code";
        List<Map<String, Object>> raw = jdbc.queryForList(sql, from, to);

        BigDecimal revenue = BigDecimal.ZERO, cost = BigDecimal.ZERO, taxSur = BigDecimal.ZERO;
        BigDecimal sellExp = BigDecimal.ZERO, adminExp = BigDecimal.ZERO, finExp = BigDecimal.ZERO;
        BigDecimal nonOpIn = BigDecimal.ZERO, nonOpOut = BigDecimal.ZERO;

        for (Map<String, Object> r : raw) {
            String code = String.valueOf(field(r, "code"));
            BigDecimal amt = num(field(r, "amt"));
            // amt 口径：贷方为正、借方为负
            if (code.startsWith("5001")) {
                revenue = revenue.add(amt);
            } else if (code.startsWith("5401")) {
                cost = cost.add(amt.negate());
            } else if (code.startsWith("5403")) {
                taxSur = taxSur.add(amt.negate());
            } else if (code.startsWith("5603")) {
                sellExp = sellExp.add(amt.negate());
            } else if (code.startsWith("5602")) {
                adminExp = adminExp.add(amt.negate());
            } else if (code.startsWith("5604")) {
                finExp = finExp.add(amt.negate());
            } else if (code.startsWith("5901")) {
                nonOpIn = nonOpIn.add(amt);
            } else if (code.startsWith("5902")) {
                nonOpOut = nonOpOut.add(amt.negate());
            }
        }
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("revenue", revenue);
        m.put("cost", cost);
        m.put("taxSur", taxSur);
        m.put("sellExp", sellExp);
        m.put("adminExp", adminExp);
        m.put("finExp", finExp);
        m.put("nonOpIn", nonOpIn);
        m.put("nonOpOut", nonOpOut);
        return m;
    }

    private Map<String, Object> row2(String name, BigDecimal cur, BigDecimal ytd, boolean bold) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("amount", cur);
        m.put("ytdAmount", ytd);
        m.put("bold", bold);
        return m;
    }

    @Override
    public Map<String, Object> cashFlow(String period) {
        if (!StringUtils.hasText(period)) {
            throw new IllegalArgumentException("请指定会计期间，格式 yyyy-MM");
        }
        // 1. 找出本期含现金类科目的凭证
        String vSql = ""
                + "SELECT DISTINCT v.id AS id FROM yc_fin_voucher v "
                + "JOIN yc_fin_voucher_item i ON i.voucher_id = v.id "
                + "WHERE v.period = ? AND v.status = 2 "
                + "  AND (v.biz_type IS NULL OR v.biz_type <> 'TRANSFER') "
                + "  AND (i.subject_code LIKE '1001%' OR i.subject_code LIKE '1002%')";
        List<Long> vids = jdbc.queryForList(vSql, Long.class, period);

        BigDecimal opIn = BigDecimal.ZERO, opOut = BigDecimal.ZERO;
        BigDecimal invIn = BigDecimal.ZERO, invOut = BigDecimal.ZERO;
        BigDecimal finIn = BigDecimal.ZERO, finOut = BigDecimal.ZERO;
        java.util.List<Map<String, Object>> opRows = new java.util.ArrayList<>();
        java.util.List<Map<String, Object>> invRows = new java.util.ArrayList<>();
        java.util.List<Map<String, Object>> finRows = new java.util.ArrayList<>();

        if (!vids.isEmpty()) {
            String inClause = vids.stream().map(x -> "?").collect(java.util.stream.Collectors.joining(","));
            String itemSql = ""
                    + "SELECT i.subject_code AS code, i.subject_name AS name, i.direction AS dir, i.amount AS amt, "
                    + "       v.summary AS summary, i.voucher_id AS vid "
                    + "FROM yc_fin_voucher_item i JOIN yc_fin_voucher v ON v.id = i.voucher_id "
                    + "WHERE i.voucher_id IN (" + inClause + ")";
            Object[] args = vids.toArray();
            List<Map<String, Object>> items = jdbc.queryForList(itemSql, args);

            // 按凭证分组合计现金净流入，再按对方科目归类
            Map<Long, BigDecimal> cashByVoucher = new LinkedHashMap<>();
            Map<Long, java.util.List<Map<String, Object>>> othersByVoucher = new LinkedHashMap<>();
            for (Map<String, Object> r : items) {
                Long vid = ((Number) field(r, "vid")).longValue();
                String code = String.valueOf(field(r, "code"));
                String dir = String.valueOf(field(r, "dir"));
                BigDecimal amt = num(field(r, "amt"));
                boolean isCash = code.startsWith("1001") || code.startsWith("1002");
                if (isCash) {
                    BigDecimal delta = "DEBIT".equals(dir) ? amt : amt.negate();
                    cashByVoucher.merge(vid, delta, BigDecimal::add);
                } else {
                    othersByVoucher.computeIfAbsent(vid, k -> new java.util.ArrayList<>()).add(r);
                }
            }

            for (Map.Entry<Long, BigDecimal> e : cashByVoucher.entrySet()) {
                BigDecimal net = e.getValue();
                if (net.compareTo(BigDecimal.ZERO) == 0) {
                    continue;
                }
                java.util.List<Map<String, Object>> others = othersByVoucher.get(e.getKey());
                String firstCode = others == null || others.isEmpty() ? "" : String.valueOf(field(others.get(0), "code"));
                String summary = others == null || others.isEmpty() ? "现金收支" : String.valueOf(field(others.get(0), "summary"));

                // 归类：固定资产 <-> 投资活动；实收资本/利润分配 <-> 筹资活动；其余为经营活动
                if (firstCode.startsWith("1601") || firstCode.startsWith("1602")) {
                    if (net.signum() > 0) { invIn = invIn.add(net); invRows.add(row(summary, net)); }
                    else { invOut = invOut.add(net.abs()); invRows.add(row(summary, net)); }
                } else if (firstCode.startsWith("3001") || firstCode.startsWith("3103") || firstCode.startsWith("3104")) {
                    if (net.signum() > 0) { finIn = finIn.add(net); finRows.add(row(summary, net)); }
                    else { finOut = finOut.add(net.abs()); finRows.add(row(summary, net)); }
                } else {
                    if (net.signum() > 0) { opIn = opIn.add(net); opRows.add(row(summary, net)); }
                    else { opOut = opOut.add(net.abs()); opRows.add(row(summary, net)); }
                }
            }
        }

        BigDecimal opNet = opIn.subtract(opOut);
        BigDecimal invNet = invIn.subtract(invOut);
        BigDecimal finNet = finIn.subtract(finOut);
        BigDecimal totalNet = opNet.add(invNet).add(finNet);

        // 期初/期末现金余额
        BigDecimal openingCash = cashBalanceBefore(period);
        BigDecimal closingCash = openingCash.add(totalNet);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("period", period);
        out.put("operating", section("一、经营活动", opIn, opOut, opNet, opRows));
        out.put("investing", section("二、投资活动", invIn, invOut, invNet, invRows));
        out.put("financing", section("三、筹资活动", finIn, finOut, finNet, finRows));
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("openingCash", openingCash);
        totals.put("netIncrease", totalNet);
        totals.put("closingCash", closingCash);
        out.put("totals", totals);
        return out;
    }

    private Map<String, Object> section(String title, BigDecimal in, BigDecimal out, BigDecimal net,
                                        java.util.List<Map<String, Object>> rows) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("inflow", in);
        m.put("outflow", out);
        m.put("net", net);
        m.put("rows", rows);
        return m;
    }

    /** 指定期间之前的现金余额 */
    private BigDecimal cashBalanceBefore(String period) {
        String sql = ""
                + "SELECT COALESCE(SUM(CASE WHEN i.direction = 'DEBIT' THEN i.amount ELSE -i.amount END), 0) "
                + "FROM yc_fin_voucher_item i JOIN yc_fin_voucher v ON v.id = i.voucher_id "
                + "WHERE v.status = 2 AND v.period < ? "
                + "  AND (i.subject_code LIKE '1001%' OR i.subject_code LIKE '1002%')";
        BigDecimal v = jdbc.queryForObject(sql, BigDecimal.class, period);
        return v == null ? BigDecimal.ZERO : v;
    }

    @Override
    public List<Map<String, Object>> detailLedger(String subjectCode, String from, String to) {
        if (!StringUtils.hasText(subjectCode)) {
            throw new IllegalArgumentException("请指定科目编码");
        }
        String sql = ""
                + "SELECT v.voucher_no AS voucherNo, v.voucher_date AS voucherDate, v.period AS period, "
                + "       v.summary AS summary, i.summary AS lineSummary, i.direction AS dir, i.amount AS amt, "
                + "       i.subject_name AS subjectName "
                + "FROM yc_fin_voucher_item i JOIN yc_fin_voucher v ON v.id = i.voucher_id "
                + "WHERE v.status = 2 AND i.subject_code = ? "
                + "  AND v.period >= ? AND v.period <= ? "
                + "ORDER BY v.voucher_date, v.voucher_no, i.line_no";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, subjectCode, from, to);

        // 补累计余额
        BigDecimal running = BigDecimal.ZERO;
        // 起始余额
        String openSql = ""
                + "SELECT COALESCE(SUM(CASE WHEN i.direction = 'DEBIT' THEN i.amount ELSE -i.amount END), 0) "
                + "FROM yc_fin_voucher_item i JOIN yc_fin_voucher v ON v.id = i.voucher_id "
                + "WHERE v.status = 2 AND i.subject_code = ? AND v.period < ?";
        BigDecimal opening = jdbc.queryForObject(openSql, BigDecimal.class, subjectCode, from);
        running = opening == null ? BigDecimal.ZERO : opening;

        List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (Map<String, Object> r : rows) {
            String dir = String.valueOf(field(r, "dir"));
            BigDecimal amt = num(field(r, "amt"));
            running = running.add("DEBIT".equals(dir) ? amt : amt.negate());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("voucherNo", field(r, "voucherNo"));
            m.put("voucherDate", String.valueOf(field(r, "voucherDate")));
            m.put("summary", field(r, "lineSummary"));
            m.put("debit", "DEBIT".equals(dir) ? amt : null);
            m.put("credit", "CREDIT".equals(dir) ? amt : null);
            m.put("balance", running);
            out.add(m);
        }
        return out;
    }


    @Override
    public List<Map<String, Object>> generalLedger(String period) {
        List<Map<String, Object>> tb = trialBalance(period);
        // 按一级科目聚合：取科目编码前 4 位（1001 / 1002 / 1122 ...）
        Map<String, Map<String, Object>> agg = new LinkedHashMap<>();
        for (Map<String, Object> r : tb) {
            String code = String.valueOf(field(r, "code"));
            String top = code.length() >= 4 ? code.substring(0, 4) : code;
            Map<String, Object> row = agg.computeIfAbsent(top, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("code", k);
                m.put("name", "");
                m.put("category", field(r, "category"));
                m.put("opening", BigDecimal.ZERO);
                m.put("debit", BigDecimal.ZERO);
                m.put("credit", BigDecimal.ZERO);
                m.put("closing", BigDecimal.ZERO);
                return m;
            });
            if (String.valueOf(row.get("name")).isEmpty()) {
                String topName = null;
                try {
                    topName = jdbc.queryForObject(
                            "SELECT account_name FROM yc_fin_account WHERE account_code = ?", String.class, top);
                } catch (Exception ignore) {
                    // 没有一级科目记录时退回子科目名
                }
                row.put("name", topName != null ? topName : field(r, "name"));
            }
            row.put("opening", ((BigDecimal) row.get("opening")).add(num(field(r, "opening"))));
            row.put("debit", ((BigDecimal) row.get("debit")).add(num(field(r, "debit"))));
            row.put("credit", ((BigDecimal) row.get("credit")).add(num(field(r, "credit"))));
            row.put("closing", ((BigDecimal) row.get("closing")).add(num(field(r, "closing"))));
        }
        List<Map<String, Object>> out = new java.util.ArrayList<>(agg.values());
        out.sort((a, b) -> String.valueOf(a.get("code")).compareTo(String.valueOf(b.get("code"))));
        return out;
    }

    // ---------- 工具 ----------

    private BigDecimal sum(Map<String, BigDecimal> bal, String... codes) {
        BigDecimal s = BigDecimal.ZERO;
        for (String c : codes) {
            BigDecimal v = bal.get(c);
            if (v != null) {
                s = s.add(v);
            }
        }
        return s;
    }

    private Map<String, Object> row(String name, BigDecimal amount) {
        return row(name, amount, false);
    }

    private Map<String, Object> row(String name, BigDecimal amount, boolean bold) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("amount", amount);
        m.put("bold", bold);
        return m;
    }


    /** 大小写不敏感地取字段值（JdbcTemplate 返回的列名大小写不固定） */
    private Object field(Map<String, Object> r, String key) {
        Object v = r.get(key);
        if (v != null) {
            return v;
        }
        v = r.get(key.toUpperCase());
        if (v != null) {
            return v;
        }
        for (Map.Entry<String, Object> e : r.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    private BigDecimal num(Object o) {
        if (o == null) {
            return BigDecimal.ZERO;
        }
        if (o instanceof BigDecimal) {
            return (BigDecimal) o;
        }
        return new BigDecimal(o.toString());
    }
}