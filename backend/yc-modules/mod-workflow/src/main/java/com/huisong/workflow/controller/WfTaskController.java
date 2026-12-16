package com.huisong.workflow.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.workflow.dto.TodoQuery;
import com.huisong.workflow.dto.WfTaskVO;
import com.huisong.workflow.entity.WfRecord;
import com.huisong.workflow.service.WorkflowService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.huisong.framework.log.OperLog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 待办/审批接口。PC 端和移动端共用这一套。
 *
 * @author 老周
 * @since 2026-10-15
 */
@RestController
@RequestMapping("/api/v1/wf/tasks")
public class WfTaskController {

    private final WorkflowService workflowService;

    public WfTaskController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping("/todo")
    @PreAuthorize("@ss.hasPermi('wf:task:todo')")
    public R<PageResult<WfTaskVO>> todo(TodoQuery query) {
        return R.ok(workflowService.pageTodo(query, currentUserId()));
    }

    @GetMapping("/todo/counts")
    @PreAuthorize("@ss.hasPermi('wf:task:todo')")
    public R<Map<String, Long>> todoCounts() {
        return R.ok(workflowService.todoCounts(currentUserId()));
    }

    @GetMapping("/done")
    @PreAuthorize("@ss.hasPermi('wf:task:done')")
    public R<PageResult<WfTaskVO>> done(TodoQuery query) {
        return R.ok(workflowService.pageDone(query, currentUserId()));
    }

    @GetMapping("/instances/{instanceId}/records")
    @PreAuthorize("@ss.hasPermi('wf:instance:query')")
    public R<List<WfRecord>> records(@PathVariable Long instanceId) {
        return R.ok(workflowService.listRecords(instanceId));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@ss.hasPermi('wf:task:approve')")
    @OperLog(title = "审批中心", businessType = "审批同意")
    public R<Void> approve(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        workflowService.handle(id, "agree", body == null ? null : body.get("opinion"));
        return R.ok();
    }

    /**
     * 批量审批（同意/驳回）。
     *
     * <p>请求体：{ "action": "agree|reject", "opinion": "…", "ids": [1,2,3] }。
     * 每条独立事务：一条失败不影响其余，返回成功数与失败明细。</p>
     */
    @PostMapping("/batch")
    @PreAuthorize("@ss.hasPermi('wf:task:approve')")
    @OperLog(title = "审批中心", businessType = "批量审批")
    public R<Map<String, Object>> batch(@RequestBody Map<String, Object> body) {
        Object rawIds = body == null ? null : body.get("ids");
        if (!(rawIds instanceof List<?> list) || list.isEmpty()) {
            return R.fail(400, "请选择要处理的任务");
        }
        String action = body.get("action") == null ? "agree" : String.valueOf(body.get("action"));
        if (!"agree".equals(action) && !"reject".equals(action)) {
            return R.fail(400, "动作只能是 agree 或 reject");
        }
        String opinion = body.get("opinion") == null ? null : String.valueOf(body.get("opinion"));
        List<Long> success = new java.util.ArrayList<>();
        List<Map<String, Object>> failed = new java.util.ArrayList<>();
        for (Object o : list) {
            Long id = null;
            try {
                id = Long.valueOf(String.valueOf(o));
                workflowService.handle(id, action, opinion);
                success.add(id);
            } catch (Exception e) {
                failed.add(Map.of("id", id == null ? 0L : id,
                        "reason", e.getMessage() == null ? "处理失败" : e.getMessage()));
            }
        }
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("success", success.size());
        result.put("failed", failed);
        return R.ok(result);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@ss.hasPermi('wf:task:reject')")
    @OperLog(title = "审批中心", businessType = "审批驳回")
    public R<Void> reject(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        workflowService.handle(id, "reject", body == null ? null : body.get("opinion"));
        return R.ok();
    }

    /**
     * 转办。请求体：{ "assigneeId": 12, "opinion": "我不在，请老王处理" }
     */
    /**
     * 退回。请求体：{ "opinion": "材料不全，请补充" }
     *
     * <p>权限复用 {@code wf:task:approve}：U3 窗口不新增权限种子、不跑迁移；
     * 退回按钮是否可见仍由服务端 {@code canReturn} 单一真源判定。</p>
     */
    @PostMapping("/{id}/return")
    @PreAuthorize("@ss.hasPermi('wf:task:approve')")
    public R<Void> returnTask(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        workflowService.returnTask(id, body == null ? null : body.get("opinion"));
        return R.ok();
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("@ss.hasPermi('wf:task:transfer')")
    public R<Void> transfer(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long assigneeId = body.get("assigneeId") == null ? null
                : Long.valueOf(String.valueOf(body.get("assigneeId")));
        String opinion = body.get("opinion") == null ? null : String.valueOf(body.get("opinion"));
        workflowService.transfer(id, assigneeId, opinion);
        return R.ok();
    }

    @PostMapping("/instances/{instanceId}/revoke")
    @PreAuthorize("@ss.hasPermi('wf:instance:revoke')")
    public R<Void> revoke(@PathVariable Long instanceId) {
        workflowService.revoke(instanceId, currentUserId());
        return R.ok();
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
