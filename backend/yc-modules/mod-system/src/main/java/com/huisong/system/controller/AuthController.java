package com.huisong.system.controller;

import com.huisong.common.constant.CommonConstants;
import com.huisong.common.core.R;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 认证接口。
 *
 * @author 老周
 * @since 2026-10-07
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final PermissionProvider permissionProvider;

    public AuthController(AuthService authService, PermissionProvider permissionProvider) {
        this.authService = authService;
        this.permissionProvider = permissionProvider;
    }

    /**
     * 登录。
     * 请求体：{ "username": "admin", "password": "******" }
     */
    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String password = body.get("password");
        if (username == null || password == null) {
            return R.fail(400, "账号和密码不能为空");
        }
        String tenantCode = body.get("tenantCode");
        return R.ok(authService.login(username, password, tenantCode));
    }

    /**
     * 登出：拉黑当前 access token、清掉 refresh 白名单。
     * 需要带 Authorization 头（SecurityConfig 未对 /auth/logout 放行）。
     * 请求体可选：{ "refreshToken": "..." }，带上会把 refresh 一并作废。
     */
    @PostMapping("/logout")
    public R<Void> logout(HttpServletRequest request,
                          @RequestBody(required = false) Map<String, String> body) {
        String header = request.getHeader(CommonConstants.HEADER_AUTHORIZATION);
        String access = header != null && header.startsWith(CommonConstants.TOKEN_PREFIX)
                ? header.substring(CommonConstants.TOKEN_PREFIX.length()) : null;
        String refresh = body == null ? null : body.get("refreshToken");
        authService.logout(access, refresh);
        return R.ok();
    }

    /**
     * 刷新令牌：请求体 { "refreshToken": "..." }。
     * 旧 refresh 会被轮换作废，返回新的 access + refresh。
     */
    @PostMapping("/refresh")
    public R<Map<String, Object>> refresh(@RequestBody Map<String, String> body) {
        return R.ok(authService.refresh(body == null ? null : body.get("refreshToken")));
    }

    /**
     * 管理员强制某用户下线（离职、手机丢失、账号被怀疑盗用）。
     * 签发时间早于此刻的 token 全部失效，用户需重新登录。
     */
    @PostMapping("/users/{userId}/kick")
    @PreAuthorize("@ss.hasPermi('sys:user:edit')")
    public R<Void> kick(@PathVariable Long userId) {
        authService.kickUser(userId);
        return R.ok();
    }

    /**
     * 当前登录用户的权限标识集合（用于前端按钮级权限）。
     *
     * <p>之前 userStore.permissions 永远是空数组 —— hasPermi 实际不可用，
     * 页面按钮对所有人全显示，只靠后端 403 兜底。这里把权限码下发给前端，
     * 让「不同角色看到不同按钮」真正成立。</p>
     */
    @GetMapping("/permissions")
    public R<Map<String, Object>> permissions() {
        Long uid = SecurityUtils.currentUserId();
        if (uid == null) {
            return R.fail(401, "未登录");
        }
        boolean admin = permissionProvider.isAdmin(uid);
        java.util.Set<String> perms = permissionProvider.permissionsOf(uid);
        Map<String, Object> data = new java.util.HashMap<>(3);
        data.put("admin", admin);
        data.put("permissions", perms);
        return R.ok(data);
    }
}
