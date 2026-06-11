package com.loop.dfs.rdas.application.port;

import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;

import java.util.Optional;

/**
 * Outbound port for the shared L2 snapshot cache.
 *
 * <p>Backed by Redis in production (snapshot shared across all pods and surviving
 * restarts) and by a no-op implementation when Redis is disabled, in which case
 * each instance simply rebuilds its own in-memory snapshot from the upstream.
 */
public interface SnapshotStore {

    /** @return the most recently persisted snapshot, if any. */
    Optional<ReferenceDataSnapshot> load();

    /** Persist the snapshot so other instances and future restarts can reuse it. */
    void save(ReferenceDataSnapshot snapshot);

    /** @return whether a durable shared store is actually wired (false for the no-op). */
    boolean isShared();
}
