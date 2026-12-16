package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.oa.dto.ApplyQuery;
import com.huisong.oa.entity.OaApply;
import com.huisong.oa.service.ApplyService;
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
 * OA 申请单（审批中心）接口。
 *
 * @author 小林
 * @since 2026-10-19
 */
@RestController
@RequestMapping("/api/v1/oa/applies")
public class ApplyController {

    private final ApplyService applyService;

    public ApplyController(ApplyService applyService) {
        this.applyService = applyService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:apply:list')")
    public R<PageResult<OaApply>> page(ApplyQuery query) {
        return R.ok(applyService.pageApplies(query));
    }

    /** 申请单导出（CSV）。条件与列表一致，上限 5000 行。 */
    @GetMapping("/export")
    @PreAuthorize("@ss.hasPermi('oa:apply:list')")
    public void export(ApplyQuery query, jakarta.servlet.http.HttpServletResponse response)
            throws java.io.IOException {
        query.setPageNum(1);
        query.setPageSize(5000);
        java.util.List<com.huisong.oa.entity.OaApply> rows = applyService.pageApplies(query).getRows();
        java.util.List<String> headers = java.util.List.of("单号", "类型", "标题", "状态", "申请时间");
        java.util.List<java.util.List<Object>> data = new java.util.ArrayList<>(rows.size());
        for (com.huisong.oa.entity.OaApply a : rows) {
            data.add(java.util.Arrays.asList(a.getApplyNo(), a.getBizType(), a.getTitle(),
                    a.getStatus(), a.getApplyTime()));
        }
        com.huisong.framework.util.CsvExportUtil.write(response,
                "审批单据-" + java.time.LocalDate.now() + ".csv", headers, data);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:apply:query')")
    public R<OaApply> detail(@PathVariable Long id) {
        return R.ok(applyService.getDetail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:apply:add')")
    public R<Long> create(@RequestBody OaApply apply) {
        return R.ok(applyService.create(apply));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:apply:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody OaApply apply) {
        apply.setId(id);
        applyService.update(apply);
        return R.ok();
    }

    /**
     * 提交审批。
     * 请求体：{ "flowKey": "oa_apply_leave" }，不传按类型给默认流程。
     */
    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPermi('oa:apply:submit')")
    public R<Void> submit(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String flowKey = body.getOrDefault("flowKey", "oa_apply_common");
        applyService.submit(id, flowKey);
        return R.ok();
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("@ss.hasPermi('oa:apply:edit')")
    public R<Void> revoke(@PathVariable Long id) {
        applyService.revoke(id);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:apply:remove')")
    public R<Void> delete(@PathVariable Long id) {
        applyService.delete(id);
        return R.ok();
    }
}
