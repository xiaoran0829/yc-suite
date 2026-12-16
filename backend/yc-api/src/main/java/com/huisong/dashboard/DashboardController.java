package com.huisong.dashboard;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.huisong.common.core.R;
import com.huisong.contract.entity.CtContract;
import com.huisong.contract.mapper.CtContractMapper;
import com.huisong.crm.entity.CrmCustomer;
import com.huisong.crm.entity.CrmOpportunity;
import com.huisong.crm.mapper.CrmCustomerMapper;
import com.huisong.crm.mapper.CrmOpportunityMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作台经营概览（今日 vs 昨日）。
 *
 * 单一聚合接口，避免工作台打开时发 8 个请求；所有统计自动带上当前租户条件。
 * 时间口径：create_time ∈ [起始日 00:00, 次日 00:00)。
 */
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final CrmCustomerMapper customerMapper;
    private final CrmOpportunityMapper opportunityMapper;
    private final CtContractMapper contractMapper;

    public DashboardController(CrmCustomerMapper customerMapper, CrmOpportunityMapper opportunityMapper,
                               CtContractMapper contractMapper) {
        this.customerMapper = customerMapper;
        this.opportunityMapper = opportunityMapper;
        this.contractMapper = contractMapper;
    }

    @GetMapping("/overview")
    public R<Map<String, Object>> overview() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrowStart = todayStart.plusDays(1);
        LocalDateTime yesterdayStart = todayStart.minusDays(1);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", LocalDate.now().toString());
        List<Map<String, Object>> cards = new ArrayList<>();
        cards.add(card("customers", "新增客户", "位", "/crm/customer",
                customerMapper.selectCount(cw(CrmCustomer.class, "del_flag", yesterdayStart, todayStart)),
                customerMapper.selectCount(cw(CrmCustomer.class, "del_flag", todayStart, tomorrowStart))));
        cards.add(card("opportunities", "新增商机", "个", "/crm/opportunity",
                opportunityMapper.selectCount(cw(CrmOpportunity.class, "del_flag", yesterdayStart, todayStart)),
                opportunityMapper.selectCount(cw(CrmOpportunity.class, "del_flag", todayStart, tomorrowStart))));
        cards.add(card("contracts", "新增合同", "份", "/ct/contract",
                contractMapper.selectCount(cw(CtContract.class, "del_flag", yesterdayStart, todayStart)),
                contractMapper.selectCount(cw(CtContract.class, "del_flag", todayStart, tomorrowStart))));
        cards.add(card("contractAmount", "合同金额", "元", "/ct/contract",
                sumContract(yesterdayStart, todayStart), sumContract(todayStart, tomorrowStart)));
        result.put("cards", cards);
        return R.ok(result);
    }

    private <T> QueryWrapper<T> cw(Class<T> clazz, String delColumn, LocalDateTime from, LocalDateTime to) {
        QueryWrapper<T> w = new QueryWrapper<>();
        if (delColumn != null) {
            w.eq(delColumn, 0);
        }
        w.ge("create_time", from).lt("create_time", to);
        return w;
    }

    private long count(Long v) {
        return v == null ? 0L : v;
    }

    private Map<String, Object> card(String key, String label, String unit, String link, Long yesterday, Long today) {
        long y = count(yesterday);
        long t = count(today);
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("key", key);
        c.put("label", label);
        c.put("unit", unit);
        c.put("link", link);
        c.put("today", t);
        c.put("yesterday", y);
        c.put("diff", t - y);
        return c;
    }

    private Map<String, Object> card(String key, String label, String unit, String link, BigDecimal yesterday, BigDecimal today) {
        BigDecimal y = yesterday == null ? BigDecimal.ZERO : yesterday;
        BigDecimal t = today == null ? BigDecimal.ZERO : today;
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("key", key);
        c.put("label", label);
        c.put("unit", unit);
        c.put("link", link);
        c.put("today", t);
        c.put("yesterday", y);
        c.put("diff", t.subtract(y));
        return c;
    }

    private BigDecimal sumContract(LocalDateTime from, LocalDateTime to) {
        List<Object> objs = contractMapper.selectObjs(new QueryWrapper<CtContract>()
                .select("COALESCE(SUM(amount),0)").eq("del_flag", 0)
                .ge("create_time", from).lt("create_time", to));
        return toBigDecimal(objs);
    }


    private BigDecimal toBigDecimal(List<Object> objs) {
        if (objs == null || objs.isEmpty() || objs.get(0) == null) {
            return BigDecimal.ZERO;
        }
        Object v = objs.get(0);
        return v instanceof BigDecimal ? (BigDecimal) v : new BigDecimal(v.toString());
    }
}
