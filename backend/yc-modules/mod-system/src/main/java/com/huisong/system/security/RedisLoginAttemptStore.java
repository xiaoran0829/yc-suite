package com.huisong.system.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis 实现（默认）。键：yc:login:fail:* / yc:login:lock:*。
 *
 * 生产 Redis 已启用（spring.data.redis），零新增中间件。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Component
@ConditionalOnProperty(name = "yc.security.login-limit.store", havingValue = "redis", matchIfMissing = true)
public class RedisLoginAttemptStore implements LoginAttemptStore {

    /** 锁定键前缀（观察/人工解锁用）。 */
    static final String LOCK_PREFIX = "yc:login:lock:";

    private final StringRedisTemplate redis;

    public RedisLoginAttemptStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public long increment(String key, Duration ttl) {
        Long value = redis.opsForValue().increment(key);
        if (value != null && value == 1L) {
            // 仅在首次出现时设置 TTL，窗口从首次失败起算
            redis.expire(key, ttl);
        }
        return value == null ? 1L : value;
    }

    @Override
    public void setFlag(String key, Duration ttl) {
        redis.opsForValue().set(key, "1", ttl);
    }

    @Override
    public boolean hasFlag(String key) {
        return Boolean.TRUE.equals(redis.hasKey(key));
    }

    @Override
    public void delete(String key) {
        redis.delete(key);
    }

    @Override
    public Map<String, Long> locks() {
        Map<String, Long> result = new HashMap<>();
        Set<String> keys = redis.keys(LOCK_PREFIX + "*");
        if (keys == null) {
            return result;
        }
        for (String key : keys) {
            Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
            result.put(key, ttl == null ? -1L : ttl);
        }
        return result;
    }

    @Override
    public Long ttlSeconds(String key) {
        Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
        return (ttl == null || ttl < 0) ? 0L : ttl;
    }
}
