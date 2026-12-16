package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.system.dto.OpsDbStats;
import com.huisong.system.dto.OpsOverview;
import com.huisong.system.service.OpsConsoleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 运维台接口（只读健康总览）。
 *
 * 契约：{@code GET /api/v1/ops/overview}、{@code GET /api/v1/ops/db-stats}。
 * 硬约束：**全只读零写库**——不做 DDL/DML、不调用 systemctl；
 * 权限 {@code system:ops:view}，无权限者 403。
 *
 * @author 技术主管
 * @since 2026-10-07
 */
@RestController
@RequestMapping("/api/v1/ops")
@PreAuthorize("@ss.hasPermi('system:ops:view')")
public class OpsConsoleController {

    private final OpsConsoleService opsConsoleService;

    public OpsConsoleController(OpsConsoleService opsConsoleService) {
        this.opsConsoleService = opsConsoleService;
    }

    /** JVM 运行时长 / 内存 / 线程 + 应用日志尾部 50 行（读不到给提示串）。 */
    @GetMapping("/overview")
    public R<OpsOverview> overview() {
        return R.ok(opsConsoleService.overview());
    }

    /** information_schema 表数量 / flyway 迁移数 / 附件数。 */
    @GetMapping("/db-stats")
    public R<OpsDbStats> dbStats() {
        return R.ok(opsConsoleService.dbStats());
    }
}
