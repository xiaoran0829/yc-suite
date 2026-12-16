package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.system.security.LoginAttemptLimiter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 登录锁定 管理口：观察当前锁定项 + 人工解锁。
 *
 * 权限复用「用户管理-修改」{@code sys:user:edit}（已存在，避免新增菜单/权限种子）。
 *
 * @author 老周
 * @since 2026-10-06
 */
@RestController
@RequestMapping("/api/v1/system/login-lock")
public class LoginLockController {

    private final LoginAttemptLimiter limiter;

    public LoginLockController(LoginAttemptLimiter limiter) {
        this.limiter = limiter;
    }

    /** 观察：当前所有锁定项（key → 剩余秒）。 */
    @GetMapping
    @PreAuthorize("@ss.hasPermi('sys:user:edit')")
    public R<Map<String, Long>> list() {
        return R.ok(limiter.listLocks());
    }

    /** 人工解锁账号。 */
    @DeleteMapping("/user/{username}")
    @PreAuthorize("@ss.hasPermi('sys:user:edit')")
    public R<Void> unlockUser(@PathVariable String username) {
        limiter.unlockUser(username);
        return R.ok();
    }

    /** 人工解锁 IP。 */
    @DeleteMapping("/ip/{ip}")
    @PreAuthorize("@ss.hasPermi('sys:user:edit')")
    public R<Void> unlockIp(@PathVariable String ip) {
        limiter.unlockIp(ip);
        return R.ok();
    }
}
