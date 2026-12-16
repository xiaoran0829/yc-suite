package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.system.entity.SysConfig;
import com.huisong.system.service.MessagePushService;
import com.huisong.system.service.SysConfigService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 系统配置接口。
 *
 * @author 技术线
 * @since 2026-12-11
 */
@RestController
@RequestMapping("/api/v1/sys/config")
public class SysConfigController {

    private final SysConfigService configService;

    private final MessagePushService pushService;

    public SysConfigController(SysConfigService configService, MessagePushService pushService) {
        this.configService = configService;
        this.pushService = pushService;
    }

    /** 公开配置：登录前即可读（站点名/主题/登录页文案） */
    @GetMapping("/public")
    public R<Map<String, String>> publicConfig() {
        return R.ok(configService.publicMap());
    }

    /** 管理端：全部分组配置（敏感值打码） */
    @GetMapping
    @PreAuthorize("@ss.hasPermi('sys:config:list')")
    public R<List<SysConfig>> list(@RequestParam(required = false) String group) {
        return R.ok(configService.listAll(group));
    }

    /** 批量保存 */
    @PostMapping
    @PreAuthorize("@ss.hasPermi('sys:config:edit')")
    public R<Void> save(@RequestBody Map<String, String> values) {
        configService.saveBatch(values);
        return R.ok();
    }

    /** 测试企微推送：用页面填的 webhook 发一条测试消息 */
    @PostMapping("/push/test")
    @PreAuthorize("@ss.hasPermi('sys:config:edit')")
    public R<String> testPush(@RequestBody Map<String, String> body) {
        return R.ok(pushService.test(body.get("webhook")));
    }
}
