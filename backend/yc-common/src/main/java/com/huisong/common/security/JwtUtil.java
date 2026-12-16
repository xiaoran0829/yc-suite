package com.huisong.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * JWT 工具。
 *
 * access token 短（2h），refresh token 长（7d，放 Redis 白名单可主动失效）。
 * 密钥从配置读取，严禁写死——之前 dev 环境图省事写死过，被审计点过。
 *
 * <p><b>令牌类型与吊销</b>（2026-12-14 补）：
 * 每个 token 都带 {@code typ} 与标准 {@code jti}。过滤器只接受 {@code typ=access}，
 * 这样拿 refresh token 当 access 用会被直接拒；{@code jti} 供 TokenStore 做黑名单。
 * 之前这两样都没有 —— 意味着签出去的 token 在过期前永远有效，员工离职、手机丢失
 * 都无法强制下线。</p>
 *
 * @author 老周
 * @since 2026-10-06
 */
@Component
public class JwtUtil {

    /** access token 类型标识 */
    public static final String TYP_ACCESS = "access";
    /** refresh token 类型标识 */
    public static final String TYP_REFRESH = "refresh";

    private final SecretKey key;

    /** access token 有效期（毫秒），默认 2 小时 */
    private final long accessTtl;

    /** refresh token 有效期（毫秒），默认 7 天 */
    private final long refreshTtl;

    public JwtUtil(@Value("${yc.jwt.secret}") String secret,
                   @Value("${yc.jwt.access-ttl:7200000}") long accessTtl,
                   @Value("${yc.jwt.refresh-ttl:604800000}") long refreshTtl) {
        // HS256 要求密钥至少 32 字节，短了这里会直接抛，早暴露好过线上才炸
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
    }

    /**
     * 签发 access token。
     *
     * @param userId   用户ID
     * @param username 登录账号
     * @param tenantId 租户ID（暂固定 0）
     */
    public String createAccessToken(Long userId, String username, Long tenantId) {
        return build(userId, username, tenantId, accessTtl, TYP_ACCESS, false);
    }

    public String createAccessToken(Long userId, String username, Long tenantId, boolean platformAdmin) {
        return build(userId, username, tenantId, accessTtl, TYP_ACCESS, platformAdmin);
    }

    public String createRefreshToken(Long userId, String username, Long tenantId) {
        return build(userId, username, tenantId, refreshTtl, TYP_REFRESH, false);
    }

    public String createRefreshToken(Long userId, String username, Long tenantId, boolean platformAdmin) {
        return build(userId, username, tenantId, refreshTtl, TYP_REFRESH, platformAdmin);
    }

    private String build(Long userId, String username, Long tenantId, long ttl, String typ, boolean platformAdmin) {
        Date now = new Date();
        Map<String, Object> claims = new HashMap<>(6);
        claims.put("uid", userId);
        claims.put("uname", username);
        claims.put("tid", tenantId == null ? 0L : tenantId);
        if (platformAdmin) {
            claims.put("pa", true);
        }
        claims.put("typ", typ);
        return Jwts.builder()
                .claims(claims)
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(userId))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttl))
                .signWith(key)
                .compact();
    }

    /**
     * 解析并校验 token；过期/篡改返回 null，由调用方转 401。
     */
    public Claims parse(String token) {
        try {
            return Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();
        } catch (Exception e) {
            // 过期和非法签名都走到这，统一当"未认证"处理即可，不打 error 日志免得刷屏
            return null;
        }
    }

    public Long getUserId(Claims claims) {
        Object uid = claims.get("uid");
        return uid == null ? null : Long.valueOf(uid.toString());
    }

    /** token 类型：access / refresh。老 token 没有该 claim，返回 null。 */
    /** 是否平台超级管理员令牌（可跨租户切换视角） */
    public boolean isPlatformAdmin(Claims claims) {
        if (claims == null) {
            return false;
        }
        Object v = claims.get("pa");
        return Boolean.TRUE.equals(v) || "true".equals(String.valueOf(v));
    }

    /** 从令牌取租户 ID，缺失按默认租户 0 处理 */
    public Long getTenantId(Claims claims) {
        if (claims == null) {
            return 0L;
        }
        Object v = claims.get("tid");
        return v instanceof Number ? ((Number) v).longValue() : 0L;
    }

    public String getType(Claims claims) {
        Object typ = claims.get("typ");
        return typ == null ? null : typ.toString();
    }

    /** 令牌唯一 id（黑名单用）。 */
    public String getJti(Claims claims) {
        return claims.getId();
    }

    /** 签发时间（秒）—— 按用户踢人时与 kick 时间戳比较。 */
    public long getIssuedAtSeconds(Claims claims) {
        Date issued = claims.getIssuedAt();
        return issued == null ? 0L : issued.getTime() / 1000L;
    }

    /** 剩余有效期（秒），已过期返回 0 —— 用于给黑名单设 TTL。 */
    public long getRemainingSeconds(Claims claims) {
        Date exp = claims.getExpiration();
        if (exp == null) {
            return 0L;
        }
        long left = (exp.getTime() - System.currentTimeMillis()) / 1000L;
        return Math.max(left, 0L);
    }

    public long getAccessTtl() {
        return accessTtl;
    }

    public long getRefreshTtl() {
        return refreshTtl;
    }
}
