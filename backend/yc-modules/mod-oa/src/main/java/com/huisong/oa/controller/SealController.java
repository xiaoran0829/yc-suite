package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.oa.dto.SealQuery;
import com.huisong.oa.dto.SealSignCmd;
import com.huisong.oa.dto.SealVerifyResult;
import com.huisong.oa.entity.OaSeal;
import com.huisong.oa.service.SealService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 电子签章接口（演示级）。
 *
 * 前缀 /api/v1/oa/seals，统一返回 {@link R}。能力：
 * ① 发起签章；② 签署（写入 sha256 摘要）；③ 详情；④ 分页；⑤ 按 sha256 验签。
 * 权限串与迁移 V20261007200000__oa_seal.sql 的菜单种子逐一对齐。
 *
 * @author 小林
 * @since 2026-10-07
 */
@RestController
@RequestMapping("/api/v1/oa/seals")
public class SealController {

    private final SealService sealService;

    public SealController(SealService sealService) {
        this.sealService = sealService;
    }

    /** 发起签章。 */
    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:seal:add')")
    public R<Long> initiate(@RequestBody OaSeal seal) {
        return R.ok(sealService.initiate(seal));
    }

    /** 签署：请求体 { "signer": "...", "sealSha256": "..." }。 */
    @PostMapping("/{id}/sign")
    @PreAuthorize("@ss.hasPermi('oa:seal:sign')")
    public R<Void> sign(@PathVariable Long id, @RequestBody SealSignCmd cmd) {
        sealService.sign(id, cmd);
        return R.ok();
    }

    /** 详情。 */
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:seal:query')")
    public R<OaSeal> detail(@PathVariable Long id) {
        return R.ok(sealService.getDetail(id));
    }

    /** 分页查询。 */
    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:seal:list')")
    public R<PageResult<OaSeal>> page(SealQuery query) {
        return R.ok(sealService.page(query));
    }

    /** 验签：?sha256=... 与库内摘要比对。 */
    @GetMapping("/{id}/verify")
    @PreAuthorize("@ss.hasPermi('oa:seal:verify')")
    public R<SealVerifyResult> verify(@PathVariable Long id,
                                      @RequestParam("sha256") String sha256) {
        return R.ok(sealService.verify(id, sha256));
    }
}
