package com.huisong.crm.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.crm.dto.OpportunityQuery;
import com.huisong.crm.entity.CrmOpportunity;
import com.huisong.crm.service.OpportunityService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 商机接口。
 *
 * @author 小林
 * @since 2026-10-24
 */
@RestController
@RequestMapping("/api/v1/crm/opportunities")
public class CrmOpportunityController {

    private final OpportunityService opportunityService;

    public CrmOpportunityController(OpportunityService opportunityService) {
        this.opportunityService = opportunityService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('crm:opp:list')")
    public R<PageResult<CrmOpportunity>> page(OpportunityQuery query) {
        return R.ok(opportunityService.page(query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('crm:opp:list')")
    public R<CrmOpportunity> detail(@PathVariable Long id) {
        return R.ok(opportunityService.getDetail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('crm:opp:add')")
    public R<Long> create(@RequestBody CrmOpportunity opportunity) {
        return R.ok(opportunityService.create(opportunity));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('crm:opp:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody CrmOpportunity opportunity) {
        opportunity.setId(id);
        opportunityService.update(opportunity);
        return R.ok();
    }

    /**
     * 推进阶段。
     * 请求体：{ "stage": 3, "winRate": 60 }，赢单/输单时 winRate 由后端固定。
     */
    @PostMapping("/{id}/stage")
    @PreAuthorize("@ss.hasPermi('crm:opp:edit')")
    public R<Void> changeStage(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        opportunityService.changeStage(id, body.get("stage"), body.get("winRate"));
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('crm:opp:remove')")
    public R<Void> delete(@PathVariable Long id) {
        opportunityService.delete(id);
        return R.ok();
    }
}
