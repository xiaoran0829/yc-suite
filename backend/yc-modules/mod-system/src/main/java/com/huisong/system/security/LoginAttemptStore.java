package com.huisong.system.security;

import java.time.Duration;
import java.util.Map;

/**
 * 登录尝试计数 / 锁定的存取抽象。
 *
 * 约定：各实现**不吞异常**（存储异常由 {@link LoginAttemptLimiter} 统一 fail-open 处理）；
 * 计数键首次出现时设置 TTL（窗口从首次失败起算）。
 *
 * @author 老周
 * @since 2026-10-06
 */
public interface LoginAttemptStore {

    /** 自增计数；键不存在时从 1 开始并设置 TTL。 */
    long increment(String key, Duration ttl);

    /** 写一个带 TTL 的标记（用于锁定）。 */
    void setFlag(String key, Duration ttl);

    /** 标记是否存在且未过期。 */
    boolean hasFlag(String key);

    /** 删除键（用于成功后清零 / 人工解锁）。 */
    void delete(String key);

    /** 当前所有锁定项：key → 剩余秒数（用于管理口观察）。 */
    Map<String, Long> locks();

    /** 单个键的剩余 TTL 秒（无/已过期 → 0），用于 429 的 Retry-After。 */
    Long ttlSeconds(String key);
}
