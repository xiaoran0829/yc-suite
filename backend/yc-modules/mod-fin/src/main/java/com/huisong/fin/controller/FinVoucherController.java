package com.huisong.fin.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.fin.entity.FinVoucher;
import com.huisong.fin.entity.FinVoucherItem;
import com.huisong.fin.service.FinVoucherService;
import com.huisong.framework.security.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 凭证接口。
 *
 * @author 技术线
 * @since 2026-12-11
 */
@RestController
@RequestMapping("/api/v1/fin/vouchers")
public class FinVoucherController {

    private final FinVoucherService voucherService;

    public FinVoucherController(FinVoucherService voucherService) {
        this.voucherService = voucherService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<PageResult<FinVoucher>> page(@RequestParam(required = false) String period,
                                          @RequestParam(required = false) Integer status,
                                          @RequestParam(required = false) String bizType,
                                          @RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(voucherService.page(period, status, bizType, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<FinVoucher> detail(@PathVariable Long id) {
        return R.ok(voucherService.detail(id));
    }

    @GetMapping("/{id}/items")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<List<FinVoucherItem>> items(@PathVariable Long id) {
        return R.ok(voucherService.items(id));
    }

    /** 新增或修改草稿凭证 */
    @PostMapping
    @PreAuthorize("@ss.hasPermi('fin:voucher:add')")
    public R<Long> save(@RequestBody FinVoucher voucher) {
        return R.ok(voucherService.save(voucher, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/audit")
    @PreAuthorize("@ss.hasPermi('fin:voucher:audit')")
    public R<Void> audit(@PathVariable Long id) {
        voucherService.audit(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/post")
    @PreAuthorize("@ss.hasPermi('fin:voucher:post')")
    public R<Void> post(@PathVariable Long id) {
        voucherService.post(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/reverse")
    @PreAuthorize("@ss.hasPermi('fin:voucher:post')")
    public R<Long> reverse(@PathVariable Long id) {
        return R.ok(voucherService.reverse(id, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('fin:voucher:add')")
    public R<Void> remove(@PathVariable Long id) {
        voucherService.remove(id);
        return R.ok();
    }

    @GetMapping("/periods")
    @PreAuthorize("@ss.hasPermi('fin:voucher:list')")
    public R<List<Map<String, Object>>> periods() {
        return R.ok(voucherService.periods());
    }

    /**
     * 期间结账：本期未记账凭证必须为 0，且上一期间已结账。
     * 权限沿用 post（记账），结账等同会计主管动作。
     */
    @PostMapping("/periods/{period}/close")
    @PreAuthorize("@ss.hasPermi('fin:voucher:post')")
    public R<Void> closePeriod(@PathVariable String period) {
        voucherService.closePeriod(period, SecurityUtils.currentUserId());
        return R.ok();
    }

    /** 期间反结账：下一期间已结账时拒绝 */
    @PostMapping("/periods/{period}/reopen")
    @PreAuthorize("@ss.hasPermi('fin:voucher:post')")
    public R<Void> reopenPeriod(@PathVariable String period) {
        voucherService.reopenPeriod(period, SecurityUtils.currentUserId());
        return R.ok();
    }
}
