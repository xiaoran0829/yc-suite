package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.entity.SysApp;
import com.huisong.system.service.SysAppService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 应用市场接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/sys/apps")
public class SysAppController {

    private final SysAppService appService;

    public SysAppController(SysAppService appService) {
        this.appService = appService;
    }

    @GetMapping
    public R<List<SysApp>> list(@RequestParam(required = false) String category,
                                @RequestParam(required = false) String keyword,
                                @RequestParam(required = false) Boolean installedOnly) {
        return R.ok(appService.list(category, keyword, installedOnly));
    }

    /** 已安装应用：工作台宫格用 */
    /**
     * 工作台应用库：已装应用 + 各自可见入口。
     * 与 {@code /installed} 的区别：这里按「应用 × 菜单」组装，能直接渲染宫格。
     */
    @GetMapping("/mine")
    public R<List<Map<String, Object>>> mine() {
        return R.ok(appService.mine());
    }

    @GetMapping("/installed")
    public R<List<SysApp>> installed() {
        return R.ok(appService.installed());
    }

    @GetMapping("/{appKey}")
    public R<SysApp> detail(@PathVariable String appKey) {
        return R.ok(appService.detail(appKey));
    }

    @PostMapping("/{appKey}/install")
    @PreAuthorize("@ss.hasPermi('sys:app:install')")
    public R<Void> install(@PathVariable String appKey) {
        appService.install(appKey, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{appKey}/uninstall")
    @PreAuthorize("@ss.hasPermi('sys:app:install')")
    public R<Void> uninstall(@PathVariable String appKey) {
        appService.uninstall(appKey, SecurityUtils.currentUserId());
        return R.ok();
    }
}
