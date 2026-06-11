package com.loop.dfs.rdas.infrastructure.store;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.loop.dfs.rdas.application.port.SnapshotStore;
import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Redis-backed L2 snapshot cache.
 *
 * <p>The snapshot is stored as a single JSON document under one key with a TTL
 * comfortably longer than the refresh interval, so the shared copy survives a
 * missed refresh window. Redis is treated as a best-effort accelerator: any Redis
 * error is logged and swallowed so that a Redis outage degrades gracefully to
 * per-instance in-memory operation rather than taking the API down.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "rdas.redis.enabled", havingValue = "true")
public class RedisSnapshotStore implements SnapshotStore {

    private static final String KEY = "rdas:snapshot:v1";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public RedisSnapshotStore(StringRedisTemplate redis,
                              ObjectMapper objectMapper,
                              @Value("${rdas.cache.l2-ttl:PT24H}") Duration ttl) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.ttl = ttl;
    }

    @Override
    public Optional<ReferenceDataSnapshot> load() {
        try {
            String json = redis.opsForValue().get(KEY);
            if (json == null || json.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(json, ReferenceDataSnapshot.class));
        } catch (Exception e) {
            log.warn("Failed to load snapshot from Redis; falling back to local refresh: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void save(ReferenceDataSnapshot snapshot) {
        try {
            redis.opsForValue().set(KEY, objectMapper.writeValueAsString(snapshot), ttl);
            log.debug("Persisted snapshot ({} countries) to Redis with TTL {}", snapshot.countries().size(), ttl);
        } catch (Exception e) {
            log.warn("Failed to persist snapshot to Redis (non-fatal): {}", e.getMessage());
        }
    }

    @Override
    public boolean isShared() {
        return true;
    }
}
