package com.huisong.erp.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.erp.dto.ErpItemQuery;
import com.huisong.erp.entity.ErpMaterial;
import com.huisong.erp.service.ErpItemService;
import org.springframework.security.access.prepost.PreAuthorize;
import com.huisong.framework.log.OperLog;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 物料（基础资料）接口。
 *
 * <p>V1.2 开放写入口：查询用 erp:material:list，增改用 add/edit/remove 三个独立权限点，
 * 演示账号只绑 list，天然只读。</p>
 *
 * @author 阿强
 * @since 2026-10-07
 */
@RestController
@RequestMapping("/api/v1/erp/items")
public class ErpItemController {

    private final ErpItemService erpItemService;

    public ErpItemController(ErpItemService erpItemService) {
        this.erpItemService = erpItemService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('erp:material:list')")
    public R<PageResult<ErpMaterial>> page(ErpItemQuery query) {
        return R.ok(erpItemService.page(query));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('erp:material:add')")
    @OperLog(title = "物料资料", businessType = "新增")
    public R<Long> create(@RequestBody ErpMaterial material) {
        return R.ok(erpItemService.create(material));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('erp:material:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody ErpMaterial material) {
        erpItemService.update(id, material);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('erp:material:remove')")
    public R<Void> remove(@PathVariable Long id) {
        erpItemService.remove(id);
        return R.ok();
    }
}
