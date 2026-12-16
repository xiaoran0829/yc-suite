package com.huisong.crm.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.crm.dto.CustomerQuery;
import com.huisong.crm.entity.CrmCustomer;
import com.huisong.crm.service.CustomerService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 客户接口。
 *
 * @author 小林
 * @since 2026-10-19
 */
@RestController
@RequestMapping("/api/v1/crm/customers")
public class CrmCustomerController {

    private final CustomerService customerService;

    public CrmCustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    public R<PageResult<CrmCustomer>> page(CustomerQuery query) {
        return R.ok(customerService.page(query));
    }

    /** 客户档案导出（CSV）。条件与列表一致，上限 5000 行。 */
    @GetMapping("/export")
    @PreAuthorize("@ss.hasPermi('crm:customer:list')")
    public void export(CustomerQuery query, jakarta.servlet.http.HttpServletResponse response)
            throws java.io.IOException {
        query.setPageNum(1);
        query.setPageSize(5000);
        java.util.List<com.huisong.crm.entity.CrmCustomer> rows = customerService.page(query).getRows();
        java.util.List<String> headers = java.util.List.of("客户编号", "客户名称", "等级", "来源", "所属行业", "最后跟进");
        java.util.List<java.util.List<Object>> data = new java.util.ArrayList<>(rows.size());
        for (com.huisong.crm.entity.CrmCustomer c : rows) {
            data.add(java.util.Arrays.asList(c.getCustomerNo(), c.getCustomerName(), c.getLevel(),
                    c.getSource(), c.getIndustry(), c.getLastFollow()));
        }
        com.huisong.framework.util.CsvExportUtil.write(response,
                "客户档案-" + java.time.LocalDate.now() + ".csv", headers, data);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('crm:customer:query')")
    public R<CrmCustomer> detail(@PathVariable Long id) {
        return R.ok(customerService.getDetail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('crm:customer:add')")
    public R<Long> create(@RequestBody CrmCustomer customer) {
        return R.ok(customerService.create(customer));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('crm:customer:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody CrmCustomer customer) {
        customer.setId(id);
        customerService.update(customer);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('crm:customer:remove')")
    public R<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return R.ok();
    }

    /** 退回公海 */
    @PostMapping("/{id}/to-sea")
    @PreAuthorize("@ss.hasPermi('crm:customer:toSea')")
    public R<Void> toSea(@PathVariable Long id) {
        customerService.toSea(id);
        return R.ok();
    }

    /** 公海领取，传 assigneeId 表示替别人领（主管场景） */
    @PostMapping("/{id}/claim")
    @PreAuthorize("@ss.hasPermi('crm:customer:claim')")
    public R<Void> claim(@PathVariable Long id, @RequestBody(required = false) Map<String, Long> body) {
        Long userId = body == null ? null : body.get("assigneeId");
        customerService.claim(id, userId);
        return R.ok();
    }

    /** 主管分配 */
    @PostMapping("/{id}/assign")
    @PreAuthorize("@ss.hasPermi('crm:customer:assign')")
    public R<Void> assign(@PathVariable Long id, @RequestBody Map<String, Long> body) {
        customerService.assign(id, body.get("ownerId"));
        return R.ok();
    }
}
