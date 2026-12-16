package com.huisong.system.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * 进程内实现（兜底）。配置 yc.security.login-limit.store=memory 时启用。
 *
 * 适用于单实例 / 无 Redis 场景；重启即丢计数（可接受，属兜底）。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Component
@ConditionalOnProperty(name = "yc.security.login-limit.store", havingValue = "memory")
public class InMemoryLoginAttemptStore implements LoginAttemptStore {

    static final String LOCK_PREFIX = "yc:login:lock:";

    /** 计数/标记条目：值 + 过期时间戳。 */
    private static final class Entry {
        long value;
        long expireAt;
    }

    private final Map<String, Entry> map = new ConcurrentHashMap<>();
    private final LongSupplier now;

    public InMemoryLoginAttemptStore() {
        this(System::currentTimeMillis);
    }

    /** 供测试注入可控时钟。 */
    InMemoryLoginAttemptStore(LongSupplier now) {
        this.now = now;
    }

    @Override
    public synchronized long increment(String key, Duration ttl) {
        long t = now.getAsLong();
        Entry e = map.get(key);
        if (e == null || e.expireAt <= t) {
            e = new Entry();
            e.expireAt = t + ttl.toMillis();
            map.put(key, e);
        }
        e.value += 1;
        return e.value;
    }

    @Override
    public synchronized void setFlag(String key, Duration ttl) {
        Entry e = new Entry();
        e.value = 1L;
        e.expireAt = now.getAsLong() + ttl.toMillis();
        map.put(key, e);
    }

    @Override
    public synchronized boolean hasFlag(String key) {
        Entry e = map.get(key);
        return e != null && e.expireAt > now.getAsLong();
    }

    @Override
    public synchronized void delete(String key) {
        map.remove(key);
    }

    @Override
    public synchronized Map<String, Long> locks() {
        long t = now.getAsLong();
        Map<String, Long> result = new HashMap<>();
        for (Map.Entry<String, Entry> e : map.entrySet()) {
            if (e.getKey().startsWith(LOCK_PREFIX) && e.getValue().expireAt > t) {
                result.put(e.getKey(), (e.getValue().expireAt - t) / 1000L);
            }
        }
        return result;
    }

    @Override
    public synchronized Long ttlSeconds(String key) {
        Entry e = map.get(key);
        if (e == null) {
            return 0L;
        }
        long remain = e.expireAt - now.getAsLong();
        return remain > 0 ? remain / 1000L : 0L;
    }
}
