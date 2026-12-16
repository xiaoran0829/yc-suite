package com.huisong.mes.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.mes.dto.MesOrderQuery;
import com.huisong.mes.entity.MesWorkorder;
import com.huisong.mes.service.MesOrderService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 生产工单接口。
 *
 * <p>V1.2 开放写入口与报工：报工单独走 /report，完成数只能累加，
 * 编辑接口刻意忽略 doneQty/ngQty，避免绕过累计校验。</p>
 *
 * @author 阿强
 * @since 2026-10-07
 */
@RestController
@RequestMapping("/api/v1/mes/orders")
public class MesOrderController {

    private final MesOrderService mesOrderService;

    public MesOrderController(MesOrderService mesOrderService) {
        this.mesOrderService = mesOrderService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('mes:order:list')")
    public R<PageResult<MesWorkorder>> page(MesOrderQuery query) {
        return R.ok(mesOrderService.page(query));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('mes:order:add')")
    public R<Long> create(@RequestBody MesWorkorder order) {
        return R.ok(mesOrderService.create(order));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('mes:order:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody MesWorkorder order) {
        mesOrderService.update(id, order);
        return R.ok();
    }

    /** 报工：{ "doneQty": 10, "ngQty": 1 } */
    @PostMapping("/{id}/report")
    @PreAuthorize("@ss.hasPermi('mes:order:report')")
    public R<Void> report(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        BigDecimal done = toDecimal(body.get("doneQty"));
        BigDecimal ng = toDecimal(body.get("ngQty"));
        mesOrderService.report(id, done, ng);
        return R.ok();
    }

    /**
     * 完工入库：把已完工未入库的数量入到指定仓库。
     *
     * <p>body：{ "warehouseId": 1, "batchNo": "可选" }</p>
     */
    @PostMapping("/{id}/stock-in")
    @PreAuthorize("@ss.hasPermi('mes:order:stockin')")
    public R<java.math.BigDecimal> stockIn(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long wid = body.get("warehouseId") == null ? null : Long.valueOf(String.valueOf(body.get("warehouseId")));
        String batchNo = body.get("batchNo") == null ? null : String.valueOf(body.get("batchNo"));
        return R.ok(mesOrderService.stockIn(id, wid, batchNo,
                com.huisong.framework.security.SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('mes:order:remove')")
    public R<Void> remove(@PathVariable Long id) {
        mesOrderService.remove(id);
        return R.ok();
    }

    private BigDecimal toDecimal(Object v) {
        if (v == null || String.valueOf(v).isBlank()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(String.valueOf(v));
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
