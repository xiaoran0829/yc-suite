package com.huisong.workflow.controller;

import com.huisong.common.core.R;
import com.huisong.workflow.dto.TaskActionsVO;
import com.huisong.workflow.service.WfInstanceQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 任务可用动作（卡 §14.4 / FE BE-M3-03）。
 *
 * <p>孤儿实例（定义缺失）：{@code actions=[]} + {@code denyCode=DEF_MISSING}，
 * <b>不抛 409</b>（令单 L7-2；查询口不抛错，写口才抛）。</p>
 *
 * <p>判定唯一真源 = {@link com.huisong.workflow.service.TaskActionPolicy}，与写口 403/409 同源。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
@RestController
@RequestMapping("/api/v1/wf/tasks")
public class WfTaskActionsController {

    private final WfInstanceQueryService instanceQueryService;

    public WfTaskActionsController(WfInstanceQueryService instanceQueryService) {
        this.instanceQueryService = instanceQueryService;
    }

    /** {@code GET /api/v1/wf/tasks/{id}/actions} —— 审批台用：候选 + 布尔 + denyCode。 */
    @GetMapping("/{id}/actions")
    @PreAuthorize("@ss.hasPermi('wf:task:todo') or @ss.hasPermi('wf:instance:query')")
    public R<TaskActionsVO> actions(@PathVariable Long id) {
        return R.ok(instanceQueryService.actions(id, currentUserId()));
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
