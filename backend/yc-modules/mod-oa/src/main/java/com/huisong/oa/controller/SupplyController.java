package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaSupply;
import com.huisong.oa.entity.OaSupplyRecord;
import com.huisong.oa.service.SupplyService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 办公用品接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/supplies")
public class SupplyController {

    private final SupplyService supplyService;

    public SupplyController(SupplyService supplyService) {
        this.supplyService = supplyService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:sup:list')")
    public R<PageResult<OaSupply>> page(@RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) String category,
                                        @RequestParam(required = false) Boolean lowStockOnly,
                                        @RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(supplyService.page(keyword, category, lowStockOnly, pageNum, pageSize));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:sup:add')")
    public R<Long> save(@RequestBody OaSupply supply) {
        return R.ok(supplyService.save(supply));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:sup:add')")
    public R<Void> remove(@PathVariable Long id) {
        supplyService.remove(id);
        return R.ok();
    }

    @PostMapping("/{id}/in")
    @PreAuthorize("@ss.hasPermi('oa:sup:in')")
    public R<Void> stockIn(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        BigDecimal qty = new BigDecimal(body.get("qty").toString());
        String remark = body.get("remark") == null ? null : body.get("remark").toString();
        supplyService.stockIn(id, qty, remark, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/out")
    @PreAuthorize("@ss.hasPermi('oa:sup:out')")
    public R<Void> stockOut(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        BigDecimal qty = new BigDecimal(body.get("qty").toString());
        Long userId = body.get("userId") == null ? null : Long.valueOf(body.get("userId").toString());
        Long deptId = body.get("deptId") == null ? null : Long.valueOf(body.get("deptId").toString());
        String remark = body.get("remark") == null ? null : body.get("remark").toString();
        supplyService.stockOut(id, qty, userId, deptId, remark, SecurityUtils.currentUserId());
        return R.ok();
    }

    @GetMapping("/records")
    @PreAuthorize("@ss.hasPermi('oa:sup:list')")
    public R<List<OaSupplyRecord>> records(@RequestParam(required = false) Long supplyId,
                                           @RequestParam(defaultValue = "50") int limit) {
        return R.ok(supplyService.records(supplyId, limit));
    }

    @GetMapping("/low-stock")
    @PreAuthorize("@ss.hasPermi('oa:sup:list')")
    public R<List<OaSupply>> lowStock() {
        return R.ok(supplyService.lowStock());
    }

    @GetMapping("/overview")
    @PreAuthorize("@ss.hasPermi('oa:sup:list')")
    public R<Map<String, Object>> overview() {
        return R.ok(supplyService.overview());
    }
}
