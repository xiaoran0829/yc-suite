package com.huisong.framework.security;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 令牌状态存储（Redis）。
 *
 * <p>解决三件事，之前一件都没做：</p>
 * <ol>
 *   <li><b>登出即失效</b>：把 access token 的 jti 放进黑名单，TTL 取剩余有效期，
 *       到期自动清理，不用定时任务。</li>
 *   <li><b>refresh 只能用一次</b>：refresh token 的 jti 存在白名单里，
 *       刷新时校验并轮换（旧的删掉、新的写入），被复制的旧 refresh 立刻作废。</li>
 *   <li><b>按用户踢下线</b>：记一个「踢出时间戳」，签发时间早于它的 token 一律失效。
 *       员工离职、手机丢失时用这个，不用等 token 自然过期。</li>
 * </ol>
 *
 * <p>Redis 不可用时：{@link #isRevoked} 与 {@link #kickedBefore} 均按「未吊销」处理，
 * 也就是退化成原来的行为，不会因为缓存故障把所有人锁在门外。
 * 这是有意的取舍：可用性优先，吊销能力降级而不是整个系统 401。</p>
 *
 * @author 技术线
 * @since 2026-12-14
 */
@Component
public class TokenStore {

    private static final String KEY_BLACKLIST = "yc:jwt:blacklist:";
    private static final String KEY_REFRESH = "yc:jwt:refresh:";
    private static final String KEY_KICK = "yc:jwt:kick:";
    /** 踢出时间戳的保留时长：比 refresh 有效期长一点即可 */
    private static final Duration KICK_TTL = Duration.ofDays(8);

    private final StringRedisTemplate redis;

    public TokenStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 拉黑一个 access token（登出/改密后调用），ttl 取该 token 剩余有效期 */
    public void blacklist(String jti, long ttlSeconds) {
        if (jti == null || ttlSeconds <= 0) {
            return;
        }
        try {
            redis.opsForValue().set(KEY_BLACKLIST + jti, "1", Duration.ofSeconds(ttlSeconds));
        } catch (Exception ignored) {
            // 缓存故障不阻断登出流程；token 会自然过期
        }
    }

    public boolean isRevoked(String jti) {
        if (jti == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redis.hasKey(KEY_BLACKLIST + jti));
        } catch (Exception e) {
            return false;
        }
    }

    /** 登录/刷新时登记 refresh token 的 jti */
    public void registerRefresh(Long userId, String jti, long ttlSeconds) {
        if (userId == null || jti == null || ttlSeconds <= 0) {
            return;
        }
        try {
            redis.opsForValue().set(KEY_REFRESH + userId + ":" + jti, "1", Duration.ofSeconds(ttlSeconds));
        } catch (Exception ignored) {
            // 同上：降级为「刷新白名单不可用」，不影响登录
        }
    }

    /**
     * 校验 refresh 是否仍在白名单（未被轮换、未被登出清掉）。
     *
     * <p><b>已废弃</b>：这是「先查再删」的两步式，并发刷新时两个请求都能通过检查、
     * 各签一套新 token，一次性轮换形同虚设。改用 {@link #consumeRefresh}。</p>
     */
    @Deprecated
    public boolean isRefreshValid(Long userId, String jti) {
        if (userId == null || jti == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redis.hasKey(KEY_REFRESH + userId + ":" + jti));
        } catch (Exception e) {
            // 白名单不可用时不能按「有效」放行，否则 Redis 一挂所有旧 refresh 都能续命
            return false;
        }
    }

    /**
     * 原子消费一个 refresh token（白名单里取走，取到才算有效）。
     *
     * <p>用 Redis {@code GETDEL}（6.2+）一条命令完成「校验 + 删除」：
     * 同一个 refresh 并发 20 次，只有 1 次能拿到值，其余全部失败。
     * Redis 异常时返回 false（fail-closed）—— 刷新失败让用户重新登录，
     * 比「吊销失效」安全。</p>
     *
     * @return true 表示这次消费成功，调用方可以签发新 token
     */
    public boolean consumeRefresh(Long userId, String jti) {
        if (userId == null || jti == null) {
            return false;
        }
        try {
            String v = redis.opsForValue().getAndDelete(KEY_REFRESH + userId + ":" + jti);
            return v != null;
        } catch (Exception e) {
            return false;
        }
    }

    /** 轮换：旧 refresh 作废 */
    public void revokeRefresh(Long userId, String jti) {
        if (userId == null || jti == null) {
            return;
        }
        try {
            redis.delete(KEY_REFRESH + userId + ":" + jti);
        } catch (Exception ignored) {
            // ignore
        }
    }

    /** 按用户踢下线：记录当前时间，签发早于它的 token 全部失效 */
    public void kick(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            redis.opsForValue().set(KEY_KICK + userId,
                    String.valueOf(System.currentTimeMillis() / 1000L), KICK_TTL);
        } catch (Exception ignored) {
            // ignore
        }
    }

    /**
     * 该用户是否在 issuedAt 之后被踢过。
     *
     * @param issuedAtSeconds token 的签发秒级时间戳
     * @return true 表示这个 token 已被踢掉
     */
    public boolean kickedBefore(Long userId, long issuedAtSeconds) {
        if (userId == null) {
            return false;
        }
        try {
            String v = redis.opsForValue().get(KEY_KICK + userId);
            if (v == null) {
                return false;
            }
            return issuedAtSeconds < Long.parseLong(v);
        } catch (Exception e) {
            return false;
        }
    }
}
