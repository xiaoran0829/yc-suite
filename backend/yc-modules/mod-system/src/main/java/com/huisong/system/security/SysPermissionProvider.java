package com.huisong.system.security;

import com.huisong.framework.security.PermissionProvider;
import com.huisong.system.mapper.SysPermissionMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 平台域权限数据源实现。
 *
 * 每次鉴权都打两次库太亏（一次请求可能触发多个 @PreAuthorize），这里按用户做短 TTL 缓存。
 *
 * 变更生效：管理端改角色授权/用户角色/菜单 perms 时，写路径会调 {@link #evictCache()} 即时清缓存
 * （evict-on-write），改完立即生效；TTL(60s) 只作为兜底（例如运维直接改库、跨实例场景）。
 *
 * @author 老周
 * @since 2026-10-05
 */
@Service
public class SysPermissionProvider implements PermissionProvider {

    private static final Logger log = LoggerFactory.getLogger(SysPermissionProvider.class);

    /** 缓存有效期：改权限后最多 60 秒生效 */
    private static final Duration TTL = Duration.ofSeconds(60);

    private final SysPermissionMapper mapper;
    private final Map<Long, CachedPerms> cache = new ConcurrentHashMap<>();

    public SysPermissionProvider(SysPermissionMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public boolean isAdmin(Long userId) {
        if (userId == null) {
            return false;
        }
        return load(userId).admin;
    }

    /**
     * 清空权限缓存。授权数据一变就调，保证「改完即生效」；TTL 仅兜底。
     */
    @Override
    public void evictCache() {
        int size = cache.size();
        cache.clear();
        log.info("权限缓存已清空 size={}（授权数据变更）", size);
    }

    @Override
    public Set<String> permissionsOf(Long userId) {
        if (userId == null) {
            return Collections.emptySet();
        }
        return load(userId).perms;
    }

    private CachedPerms load(Long userId) {
        long now = System.currentTimeMillis();
        CachedPerms hit = cache.get(userId);
        if (hit != null && !hit.expired(now)) {
            return hit;
        }
        // 一个用户同时打进来会重复查库，这里不做加锁：代价是多查一次，比锁竞争划算
        boolean admin = mapper.countAdminRole(userId) > 0;
        Set<String> perms = admin ? Set.of() : new java.util.HashSet<>(mapper.selectPermsByUserId(userId));
        CachedPerms fresh = new CachedPerms(admin, perms, now + TTL.toMillis());
        cache.put(userId, fresh);
        log.debug("权限数据加载 uid={} admin={} perms={}", userId, admin, perms.size());
        return fresh;
    }

    /** 权限缓存条目 */
    private static final class CachedPerms {
        private final boolean admin;
        private final Set<String> perms;
        private final long expireAt;

        private CachedPerms(boolean admin, Set<String> perms, long expireAt) {
            this.admin = admin;
            this.perms = perms;
            this.expireAt = expireAt;
        }

        private boolean expired(long now) {
            return now > expireAt;
        }
    }
}
