package com.loop.dfs.rdas.infrastructure.lock;

import com.loop.dfs.rdas.application.port.DistributedLock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Redis {@code SET NX PX} based distributed lock with a safe, token-guarded release
 * (Lua compare-and-delete) so an instance can only release a lock it actually owns.
 *
 * <p>Used to make the SOAP refresh single-flight across a horizontally-scaled
 * deployment: only the lock holder calls the upstream; everyone else reuses the
 * shared snapshot. If Redis is unreachable, acquisition fails closed (returns
 * "not acquired") so we never call the upstream from every pod at once on a Redis
 * blip — the existing snapshot keeps serving.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "rdas.redis.enabled", havingValue = "true")
public class RedisDistributedLock implements DistributedLock {

    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redis;

    public RedisDistributedLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public <T> T runIfAcquired(String key, Duration ttl, Supplier<T> action) {
        String token = UUID.randomUUID().toString();
        Boolean acquired;
        try {
            acquired = redis.opsForValue().setIfAbsent(key, token, ttl);
        } catch (Exception e) {
            log.warn("Could not acquire distributed lock '{}' (Redis error): {}", key, e.getMessage());
            return null;
        }
        if (!Boolean.TRUE.equals(acquired)) {
            log.debug("Lock '{}' already held by another instance; skipping action", key);
            return null;
        }
        try {
            return action.get();
        } finally {
            try {
                redis.execute(RELEASE_SCRIPT, List.of(key), token);
            } catch (Exception e) {
                log.warn("Failed to release lock '{}' (will expire via TTL): {}", key, e.getMessage());
            }
        }
    }
}
