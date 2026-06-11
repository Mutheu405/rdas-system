package com.loop.dfs.rdas.application.port;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Outbound port for cross-instance mutual exclusion.
 *
 * <p>Used so that only one pod performs the upstream SOAP refresh at a time; the
 * others reuse the shared snapshot. Backed by Redis {@code SET NX PX} in
 * production and by an always-acquire no-op for single-instance / Redis-disabled
 * deployments.
 */
public interface DistributedLock {

    /**
     * Run {@code action} only if the lock is acquired.
     *
     * @return the action result if the lock was held, otherwise {@code null}.
     */
    <T> T runIfAcquired(String key, Duration ttl, Supplier<T> action);
}
