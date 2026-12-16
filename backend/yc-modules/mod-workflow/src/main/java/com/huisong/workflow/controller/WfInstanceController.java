package com.huisong.workflow.controller;

import com.huisong.common.core.R;
import com.huisong.workflow.dto.WfInstanceDetailVO;
import com.huisong.workflow.service.WfInstanceQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 实例详情（卡 §14.1 / FE BE-M3-04 的读取口）。
 *
 * <p>M3 批一 U2 #1 只落令单 L7 的孤儿口径：{@code GET /api/v1/wf/instances/{id}} 对
 * {@code def_id IS NULL}（或按版本锁取不到定义行）的实例仍回 <b>200</b>——
 * {@code graph=null}、{@code nodes=[]}、{@code defMissing=true}，{@code tasks[]}/{@code records[]} 照常。</p>
 *
 * <p>刻意单独建文件（不改 {@code WfTaskController}）：U3 在并行窗改详情聚合时冲突面最小。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
@RestController
@RequestMapping("/api/v1/wf/instances")
public class WfInstanceController {

    private final WfInstanceQueryService instanceQueryService;

    public WfInstanceController(WfInstanceQueryService instanceQueryService) {
        this.instanceQueryService = instanceQueryService;
    }

    /** {@code GET /api/v1/wf/instances/{id}} —— 未知/非干系人 404；孤儿 200 + defMissing。 */
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('wf:instance:query')")
    public R<WfInstanceDetailVO> detail(@PathVariable Long id) {
        return R.ok(instanceQueryService.detail(id, currentUserId()));
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
