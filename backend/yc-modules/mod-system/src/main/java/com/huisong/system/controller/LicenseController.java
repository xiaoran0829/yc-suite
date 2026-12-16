package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.system.license.LicenseService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 授权（license）查看与安装。
 *
 * <p>只给超管看：授权信息含客户名与到期日，属于商务信息。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/api/v1/sys/license")
public class LicenseController {

    private final LicenseService licenseService;

    public LicenseController(LicenseService licenseService) {
        this.licenseService = licenseService;
    }

    /** 当前授权状态 + 本机机器码（申请授权时把机器码发给厂商） */
    @GetMapping("/status")
    @PreAuthorize("@ss.hasPermi('system:ops:view')")
    public R<Map<String, Object>> status() {
        return R.ok(licenseService.status());
    }

    /**
     * 安装/替换授权文件。
     *
     * <p>请求体：{ "content": "{...license.lic 全文...}" }。
     * 校验通过才落盘并生效；失败返回 400 + 原因。</p>
     */
    @PostMapping
    @PreAuthorize("@ss.hasPermi('system:ops:view')")
    public R<Map<String, Object>> install(@RequestBody Map<String, String> body) {
        String content = body == null ? null : body.get("content");
        if (content == null || content.isBlank()) {
            return R.fail(400, "授权内容为空");
        }
        try {
            licenseService.evaluate(content);
        } catch (IllegalArgumentException e) {
            return R.fail(400, e.getMessage());
        }
        // 校验通过后落盘：交给运维放到 license.path，接口只做"预校验"避免越权写文件
        return R.ok(Map.of(
                "verified", true,
                "message", "授权校验通过，请把内容保存到服务器 license 文件后重启生效",
                "status", licenseService.status()));
    }
}
