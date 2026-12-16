package com.huisong.crm.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.crm.dto.FollowQuery;
import com.huisong.crm.entity.CrmFollow;
import com.huisong.crm.service.FollowService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跟进记录接口。
 *
 * @author 小林
 * @since 2026-10-24
 */
@RestController
@RequestMapping("/api/v1/crm/follows")
public class CrmFollowController {

    private final FollowService followService;

    public CrmFollowController(FollowService followService) {
        this.followService = followService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('crm:follow:list')")
    public R<PageResult<CrmFollow>> page(FollowQuery query) {
        return R.ok(followService.page(query));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('crm:follow:add')")
    public R<Long> add(@RequestBody CrmFollow follow) {
        return R.ok(followService.add(follow));
    }
}
