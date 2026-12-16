package com.huisong.erp.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.erp.dto.PurchaseForm;
import com.huisong.erp.dto.SalesShipForm;
import com.huisong.erp.entity.ErpSales;
import com.huisong.erp.entity.ErpSalesItem;
import com.huisong.erp.service.ErpSalesService;
import com.huisong.framework.security.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 销售订单接口（V1.2）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/api/v1/erp/sales")
public class ErpSalesController {

    private final ErpSalesService salesService;

    public ErpSalesController(ErpSalesService salesService) {
        this.salesService = salesService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('erp:sales:list')")
    public R<PageResult<ErpSales>> page(@RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) Integer status,
                                        @RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(salesService.page(keyword, status, pageNum, pageSize));
    }

    @GetMapping("/{id}/items")
    @PreAuthorize("@ss.hasPermi('erp:sales:list')")
    public R<List<ErpSalesItem>> items(@PathVariable Long id) {
        return R.ok(salesService.items(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('erp:sales:add')")
    public R<Long> create(@RequestBody PurchaseForm form) {
        return R.ok(salesService.create(form, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPermi('erp:sales:edit')")
    public R<Void> submit(@PathVariable Long id) {
        salesService.submit(id);
        return R.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@ss.hasPermi('erp:sales:edit')")
    public R<Void> cancel(@PathVariable Long id) {
        salesService.cancel(id);
        return R.ok();
    }

    /** 发货出库，返回发货后状态 */
    @PostMapping("/{id}/ship")
    @PreAuthorize("@ss.hasPermi('erp:sales:ship')")
    public R<Integer> ship(@PathVariable Long id, @RequestBody SalesShipForm form) {
        return R.ok(salesService.ship(id, form, SecurityUtils.currentUserId()));
    }
}
