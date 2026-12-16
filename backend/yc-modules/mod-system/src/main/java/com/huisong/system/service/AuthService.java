package com.huisong.system.service;

import java.util.Map;

/**
 * 认证业务接口。
 *
 * @author 老周
 * @since 2026-10-07
 */
public interface AuthService {

    /**
     * 账号密码登录。
     *
     * @return 含 accessToken/refreshToken/userId/nickname 的结果
     */
    Map<String, Object> login(String username, String rawPassword);

    /**
     * 按租户编码登录。tenantCode 为空或 default 时使用默认租户（兼容存量单租户账号）。
     */
    Map<String, Object> login(String username, String rawPassword, String tenantCode);

    /**
     * 登出：把当前 access token 拉黑、清掉该 refresh token。
     * 之前没有这个接口，意味着员工离职后 token 在过期前一直能用。
     *
     * @param accessToken  当前请求带的 access token（可为空，为空则只清 refresh）
     * @param refreshToken 当前会话的 refresh token（可为空）
     */
    void logout(String accessToken, String refreshToken);

    /**
     * 刷新：校验 refresh 白名单 → 签发新的 access + 轮换 refresh。
     * 旧 refresh 立即作废，被复制的旧 token 无法二次使用。
     *
     * @return 同 login 的结构
     */
    Map<String, Object> refresh(String refreshToken);

    /**
     * 按用户强制下线（管理员用）：签发时间早于此刻的 token 全部失效。
     */
    void kickUser(Long userId);
}
