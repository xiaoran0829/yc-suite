package com.huisong.erp.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.erp.dto.StockInForm;
import com.huisong.erp.dto.StockRow;
import com.huisong.erp.entity.ErpStockTxn;
import com.huisong.erp.entity.ErpWarehouse;
import com.huisong.erp.service.ErpStockService;
import com.huisong.framework.security.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import com.huisong.framework.log.OperLog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 库存接口（V1.2）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/api/v1/erp")
public class ErpStockController {

    private final ErpStockService stockService;

    public ErpStockController(ErpStockService stockService) {
        this.stockService = stockService;
    }

    /** 仓库下拉 */
    @GetMapping("/warehouses")
    @PreAuthorize("@ss.hasPermi('erp:stock:list')")
    public R<List<ErpWarehouse>> warehouses() {
        return R.ok(stockService.warehouses());
    }

    /** 库存余额 */
    @GetMapping("/stock")
    @PreAuthorize("@ss.hasPermi('erp:stock:list')")
    public R<PageResult<StockRow>> page(@RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) Long warehouseId,
                                        @RequestParam(required = false) Boolean belowSafe,
                                        @RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(stockService.page(keyword, warehouseId, belowSafe, pageNum, pageSize));
    }

    /** 手工入库 */
    @PostMapping("/stock/in")
    @PreAuthorize("@ss.hasPermi('erp:stock:in')")
    @OperLog(title = "库存管理", businessType = "入库")
    public R<Long> stockIn(@RequestBody StockInForm form) {
        Long uid = SecurityUtils.currentUserId();
        return R.ok(stockService.stockIn(form, uid));
    }

    /** 手工出库 */
    @PostMapping("/stock/out")
    @PreAuthorize("@ss.hasPermi('erp:stock:out')")
    @OperLog(title = "库存管理", businessType = "出库")
    public R<Long> stockOut(@RequestBody StockInForm form) {
        Long uid = com.huisong.framework.security.SecurityUtils.currentUserId();
        return R.ok(stockService.stockOut(form, uid));
    }

    /** 手工触发一次库存预警扫描（运维/验证用，与每天 07:40 的定时任务同一逻辑） */
    @PostMapping("/stock/alert-scan")
    @PreAuthorize("@ss.hasPermi('erp:stock:list')")
    public R<Integer> alertScan() {
        return R.ok(stockService.scanAlert());
    }

    /** 库存流水 */
    @GetMapping("/stock/txns")
    @PreAuthorize("@ss.hasPermi('erp:stock:list')")
    public R<List<ErpStockTxn>> txns(@RequestParam(required = false) Long materialId,
                                     @RequestParam(defaultValue = "50") int limit) {
        return R.ok(stockService.txns(materialId, limit));
    }
}
