package com.huisong.erp.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.erp.entity.ErpPayment;
import com.huisong.common.exception.BizException;
import com.huisong.erp.service.ErpPaymentService;
import com.huisong.framework.security.PermissionService;
import com.huisong.framework.security.SecurityUtils;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 收付款登记接口。
 *
 * @author 技术线
 * @since 2026-12-11
 */
@RestController
@RequestMapping("/api/v1/erp/payments")
public class ErpPaymentController {

    private final ErpPaymentService paymentService;
    private final PermissionService permissionService;

    public ErpPaymentController(ErpPaymentService paymentService, PermissionService permissionService) {
        this.paymentService = paymentService;
        this.permissionService = permissionService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('erp:report:view')")
    public R<PageResult<ErpPayment>> page(
            @RequestParam(required = false) String payType,
            @RequestParam(required = false) Long partyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(paymentService.page(payType, partyId, from, to, pageNum, pageSize));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('erp:payment:receive') or @ss.hasPermi('erp:payment:pay')")
    public R<Long> create(@RequestBody ErpPayment payment) {
        // 收款与付款分开授权：只给登记收款权限的账号不能登记付款
        String type = payment.getPayType() == null ? "RECEIVE" : payment.getPayType().trim().toUpperCase();
        String required = "PAY".equals(type) ? "erp:payment:pay" : "erp:payment:receive";
        if (!permissionService.hasPermi(required)) {
            throw new BizException(403, "没有登记该类型收付款的权限");
        }
        return R.ok(paymentService.create(payment, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('erp:report:view')")
    public R<Void> remove(@PathVariable Long id) {
        paymentService.remove(id);
        return R.ok();
    }
}
