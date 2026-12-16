package com.huisong.erp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.core.R;
import com.huisong.erp.entity.ErpSupplier;
import com.huisong.erp.mapper.ErpSupplierMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 供应商接口（下拉用，V1.2 只读）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/api/v1/erp/suppliers")
public class ErpSupplierController {

    private final ErpSupplierMapper supplierMapper;

    public ErpSupplierController(ErpSupplierMapper supplierMapper) {
        this.supplierMapper = supplierMapper;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('erp:purchase:list')")
    public R<List<ErpSupplier>> list(@RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<ErpSupplier> w = new LambdaQueryWrapper<ErpSupplier>()
                .eq(ErpSupplier::getStatus, 1);
        if (keyword != null && !keyword.isBlank()) {
            w.like(ErpSupplier::getSupplierName, keyword);
        }
        w.orderByAsc(ErpSupplier::getId);
        return R.ok(supplierMapper.selectList(w));
    }
}
