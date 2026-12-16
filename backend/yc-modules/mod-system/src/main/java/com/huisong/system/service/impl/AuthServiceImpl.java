package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.constant.CommonConstants;
import com.huisong.common.exception.BizException;
import com.huisong.common.security.JwtUtil;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.framework.security.TokenStore;
import io.jsonwebtoken.Claims;
import com.huisong.system.entity.SysUser;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.security.LoginAttemptLimiter;
import com.huisong.system.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证业务实现。
 *
 * 登录失败不区分"账号不存在/密码错"，统一提示，避免账号枚举。
 *
 * @author 老周
 * @since 2026-10-07
 */
@Service
public class AuthServiceImpl implements AuthService {


    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    /** 哑哈希：用于账号不存在时也走一次 BCrypt，抵消时间侧信道。 */
    private static final String DUMMY_HASH =
            "$2a$10$invalidinvalidinvalidinvalidinvalidinvalidinvalidinva";

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final TokenStore tokenStore;
    private final PermissionProvider permissionProvider;

    public AuthServiceImpl(SysUserMapper userMapper, PasswordEncoder passwordEncoder, JwtUtil jwtUtil,
                           LoginAttemptLimiter loginAttemptLimiter, TokenStore tokenStore,
                           PermissionProvider permissionProvider) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.tokenStore = tokenStore;
        this.permissionProvider = permissionProvider;
    }

    /** 设置 429 的 Retry-After 头（无请求上下文 / 非正数时静默跳过，不抛）。 */
    private void setRetryAfterHeader(long seconds) {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null && attrs.getResponse() != null && seconds > 0) {
                attrs.getResponse().setHeader("Retry-After", String.valueOf(seconds));
            }
        } catch (Exception ignored) {
            // 头设置失败不影响限流判定
        }
    }

    @Override
    public Map<String, Object> login(String username, String rawPassword) {
        return login(username, rawPassword, null);
    }

    @Override
    public Map<String, Object> login(String username, String rawPassword, String tenantCode) {
        // 登录前置：账号/IP 处于锁定期 → 429 + Retry-After（既有安全基线）
        // 防枚举：失败计数按「提交的 username 字符串」计（账号不存在同样会锁）→ 真/假账号表现一致
        if (loginAttemptLimiter.isLocked(username)) {
            long retryAfter = loginAttemptLimiter.lockRemainingSeconds(username);
            setRetryAfterHeader(retryAfter);   // 可选：HTTP200 载具上该头不标准但无害
            // 传输口径（产品负责人约定）：HTTP200 + body.code=429，剩余秒落 body.data.retryAfter（为准）
            throw new BizException(429, "请求过于频繁，请稍后再试", Map.of("retryAfter", retryAfter));
        }
        Long tenantId = 0L; // 社区版：单租户
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username)
                .eq(SysUser::getTenantId, tenantId)
                .eq(SysUser::getDelFlag, CommonConstants.NOT_DELETED));
        // 账号不存在时也走一次密码比对，避免时间侧信道（安全要求）
        String hash = user == null ? DUMMY_HASH : user.getPassword();
        boolean match = passwordEncoder.matches(rawPassword, hash);
        if (user == null || !match) {
            loginAttemptLimiter.onFailure(username);
            log.warn("登录失败 username={}", username);
            throw new BizException(401, "账号或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == CommonConstants.STATUS_DISABLED) {
            throw new BizException(401, "账号已停用，请联系管理员");
        }
        boolean pa = permissionProvider != null && permissionProvider.isAdmin(user.getId());
        String access = pa ? jwtUtil.createAccessToken(user.getId(), user.getUsername(), tenantId, true)
                : jwtUtil.createAccessToken(user.getId(), user.getUsername(), tenantId);
        String refresh = pa ? jwtUtil.createRefreshToken(user.getId(), user.getUsername(), tenantId, true)
                : jwtUtil.createRefreshToken(user.getId(), user.getUsername(), tenantId);
        // refresh 进白名单，才能被登出/轮换主动作废
        Claims refreshClaims = jwtUtil.parse(refresh);
        if (refreshClaims != null) {
            tokenStore.registerRefresh(user.getId(), jwtUtil.getJti(refreshClaims),
                    jwtUtil.getRemainingSeconds(refreshClaims));
        }
        Map<String, Object> result = new HashMap<>(4);
        result.put("accessToken", access);
        result.put("refreshToken", refresh);
        result.put("userId", user.getId());
        result.put("nickname", user.getNickname());
        result.put("tenantId", tenantId);
        log.info("用户登录 uid={} username={} tenant={}", user.getId(), username, tenantId);
        loginAttemptLimiter.onSuccess(username);
        return result;
    }


    @Override
    public void logout(String accessToken, String refreshToken) {
        // 1) access 拉黑（TTL = 该 token 剩余有效期，到期自动清理）
        if (accessToken != null && !accessToken.isEmpty()) {
            Claims c = jwtUtil.parse(accessToken);
            if (c != null) {
                tokenStore.blacklist(jwtUtil.getJti(c), jwtUtil.getRemainingSeconds(c));
            }
        }
        // 2) refresh 从白名单摘掉（清得掉才能保证刷新不再续命）
        if (refreshToken != null && !refreshToken.isEmpty()) {
            Claims c = jwtUtil.parse(refreshToken);
            if (c != null) {
                tokenStore.revokeRefresh(jwtUtil.getUserId(c), jwtUtil.getJti(c));
            }
        }
    }

    @Override
    public Map<String, Object> refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isEmpty()) {
            throw new BizException(401, "缺少刷新令牌");
        }
        Claims claims = jwtUtil.parse(refreshToken);
        if (claims == null || !JwtUtil.TYP_REFRESH.equals(jwtUtil.getType(claims))) {
            throw new BizException(401, "刷新令牌无效或已过期");
        }
        Long userId = jwtUtil.getUserId(claims);
        String jti = jwtUtil.getJti(claims);
        // 原子消费：校验 + 删除一步完成。并发刷新只有第一个请求能拿到，其余直接拒绝
        if (!tokenStore.consumeRefresh(userId, jti)) {
            throw new BizException(401, "刷新令牌已失效，请重新登录");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(401, "账号不存在");
        }
        if (user.getStatus() != null && user.getStatus() == CommonConstants.STATUS_DISABLED) {
            throw new BizException(401, "账号已停用，请联系管理员");
        }
        if (tokenStore.kickedBefore(userId, jwtUtil.getIssuedAtSeconds(claims))) {
            throw new BizException(401, "账号已被强制下线，请重新登录");
        }

        // 旧 refresh 已在 consumeRefresh 里删除，这里直接签新的一套
        Long tid = user.getTenantId() != null ? user.getTenantId() : jwtUtil.getTenantId(claims);
        boolean pa = jwtUtil.isPlatformAdmin(claims);
        String access = pa ? jwtUtil.createAccessToken(user.getId(), user.getUsername(), tid, true)
                : jwtUtil.createAccessToken(user.getId(), user.getUsername(), tid);
        String newRefresh = pa ? jwtUtil.createRefreshToken(user.getId(), user.getUsername(), tid, true)
                : jwtUtil.createRefreshToken(user.getId(), user.getUsername(), tid);
        Claims newClaims = jwtUtil.parse(newRefresh);
        if (newClaims != null) {
            tokenStore.registerRefresh(userId, jwtUtil.getJti(newClaims),
                    jwtUtil.getRemainingSeconds(newClaims));
        }
        Map<String, Object> result = new HashMap<>(4);
        result.put("accessToken", access);
        result.put("refreshToken", newRefresh);
        result.put("userId", user.getId());
        result.put("nickname", user.getNickname());
        log.info("刷新令牌 uid={}", userId);
        return result;
    }

    @Override
    public void kickUser(Long userId) {
        if (userId == null) {
            throw new BizException(400, "用户不能为空");
        }
        tokenStore.kick(userId);
        log.warn("强制下线 uid={}", userId);
    }
}
