package com.huisong.erp.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.erp.dto.PurchaseForm;
import com.huisong.erp.dto.PurchaseReceiveForm;
import com.huisong.erp.entity.ErpPurchase;
import com.huisong.erp.entity.ErpPurchaseItem;
import com.huisong.erp.service.ErpPurchaseService;
import com.huisong.framework.security.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import com.huisong.framework.log.OperLog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 采购单接口（V1.2）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/api/v1/erp/purchases")
public class ErpPurchaseController {

    private final ErpPurchaseService purchaseService;

    public ErpPurchaseController(ErpPurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('erp:purchase:list')")
    public R<PageResult<ErpPurchase>> page(@RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) Integer status,
                                           @RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(purchaseService.page(keyword, status, pageNum, pageSize));
    }

    @GetMapping("/{id}/items")
    @PreAuthorize("@ss.hasPermi('erp:purchase:list')")
    public R<List<ErpPurchaseItem>> items(@PathVariable Long id) {
        return R.ok(purchaseService.items(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('erp:purchase:add')")
    public R<Long> create(@RequestBody PurchaseForm form) {
        return R.ok(purchaseService.create(form, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPermi('erp:purchase:edit')")
    public R<Void> submit(@PathVariable Long id) {
        purchaseService.submit(id);
        return R.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@ss.hasPermi('erp:purchase:edit')")
    public R<Void> cancel(@PathVariable Long id) {
        purchaseService.cancel(id);
        return R.ok();
    }

    /** 收货入库，返回收货后状态 */
    @PostMapping("/{id}/receive")
    @PreAuthorize("@ss.hasPermi('erp:purchase:receive')")
    @OperLog(title = "采购管理", businessType = "收货")
    public R<Integer> receive(@PathVariable Long id, @RequestBody PurchaseReceiveForm form) {
        return R.ok(purchaseService.receive(id, form, SecurityUtils.currentUserId()));
    }
}
