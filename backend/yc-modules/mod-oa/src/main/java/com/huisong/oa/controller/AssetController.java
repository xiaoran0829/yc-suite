package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaAsset;
import com.huisong.oa.entity.OaAssetChange;
import com.huisong.oa.service.AssetService;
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
 * 固定资产接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/assets")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:asset:list')")
    public R<PageResult<OaAsset>> page(@RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String category,
                                       @RequestParam(required = false) Integer status,
                                       @RequestParam(required = false) Long deptId,
                                       @RequestParam(defaultValue = "1") int pageNum,
                                       @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(assetService.page(keyword, category, status, deptId, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:asset:list')")
    public R<OaAsset> detail(@PathVariable Long id) {
        return R.ok(assetService.detail(id));
    }

    @GetMapping("/{id}/changes")
    @PreAuthorize("@ss.hasPermi('oa:asset:list')")
    public R<List<OaAssetChange>> changes(@PathVariable Long id) {
        return R.ok(assetService.changes(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:asset:add')")
    public R<Long> save(@RequestBody OaAsset asset) {
        return R.ok(assetService.save(asset, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:asset:edit')")
    public R<Void> remove(@PathVariable Long id) {
        assetService.remove(id);
        return R.ok();
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("@ss.hasPermi('oa:asset:use')")
    public R<Void> receive(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long deptId = body.get("deptId") == null ? null : Long.valueOf(body.get("deptId").toString());
        Long userId = body.get("userId") == null ? null : Long.valueOf(body.get("userId").toString());
        String remark = body.get("remark") == null ? null : body.get("remark").toString();
        assetService.receive(id, deptId, userId, remark, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("@ss.hasPermi('oa:asset:use')")
    public R<Void> returnBack(@PathVariable Long id) {
        assetService.returnBack(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("@ss.hasPermi('oa:asset:transfer')")
    public R<Void> transfer(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long toDeptId = body.get("toDeptId") == null ? null : Long.valueOf(body.get("toDeptId").toString());
        Long toUserId = body.get("toUserId") == null ? null : Long.valueOf(body.get("toUserId").toString());
        String remark = body.get("remark") == null ? null : body.get("remark").toString();
        assetService.transfer(id, toDeptId, toUserId, remark, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/repair")
    @PreAuthorize("@ss.hasPermi('oa:asset:repair')")
    public R<Void> repair(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean start = Boolean.TRUE.equals(body.get("start"));
        BigDecimal amount = body.get("amount") == null ? null : new BigDecimal(body.get("amount").toString());
        String remark = body.get("remark") == null ? null : body.get("remark").toString();
        assetService.repair(id, start, amount, remark, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/scrap")
    @PreAuthorize("@ss.hasPermi('oa:asset:scrap')")
    public R<Void> scrap(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        BigDecimal residual = body == null || body.get("residualValue") == null
                ? null : new BigDecimal(body.get("residualValue").toString());
        String remark = body == null || body.get("remark") == null ? null : body.get("remark").toString();
        assetService.scrap(id, residual, remark, SecurityUtils.currentUserId());
        return R.ok();
    }

    @GetMapping("/overview")
    @PreAuthorize("@ss.hasPermi('oa:asset:list')")
    public R<Map<String, Object>> overview() {
        return R.ok(assetService.overview());
    }
}
