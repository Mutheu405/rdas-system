package com.loop.dfs.rdas.infrastructure.lock;

import com.loop.dfs.rdas.application.port.DistributedLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Always-acquire lock for single-instance / Redis-disabled deployments. Safe
 * because without Redis there is only one instance whose refresh to coordinate.
 */
@Component
@ConditionalOnProperty(name = "rdas.redis.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpDistributedLock implements DistributedLock {

    @Override
    public <T> T runIfAcquired(String key, Duration ttl, Supplier<T> action) {
        return action.get();
    }
}
