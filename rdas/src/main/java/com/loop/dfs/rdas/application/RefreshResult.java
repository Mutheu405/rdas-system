package com.loop.dfs.rdas.application;

import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;

import java.time.Instant;

/**
 * Outcome of a refresh attempt, used for logging, metrics and the admin endpoint response.
 */
public record RefreshResult(Status status, int countries, Instant dataAsOf) {

    public enum Status {
        /** This instance acquired the lock and refreshed from the upstream. */
        REFRESHED,
        /** Another instance refreshed; this instance adopted the shared snapshot. */
        ADOPTED,
        /** Upstream failed and no usable snapshot was found; previous snapshot retained. */
        FAILED,
        /** Nothing to do (no lock, no newer shared snapshot). */
        SKIPPED
    }

    public static RefreshResult of(Status status, ReferenceDataSnapshot snapshot) {
        return new RefreshResult(status, snapshot.countries().size(), snapshot.generatedAt());
    }

    public static RefreshResult failed() {
        return new RefreshResult(Status.FAILED, 0, Instant.EPOCH);
    }

    public static RefreshResult skipped() {
        return new RefreshResult(Status.SKIPPED, 0, Instant.EPOCH);
    }
}
