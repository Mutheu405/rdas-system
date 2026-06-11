package com.loop.dfs.rdas.application;

import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds the authoritative in-memory snapshot for this instance and exposes its
 * freshness state. This is the L1 read model: every query is served from
 * {@link #current()}, so reads never touch the network.
 *
 * <p>The reference is swapped atomically by the refresh path, so readers always
 * see a fully-built, internally-consistent snapshot — never a half-updated one.
 */
@Service
public class ReferenceDataService {

    private final AtomicReference<ReferenceDataSnapshot> current =
            new AtomicReference<>(ReferenceDataSnapshot.empty());
    private final Duration staleAfter;

    public ReferenceDataService(MeterRegistry registry,
                                @Value("${rdas.cache.stale-after:PT26H}") Duration staleAfter) {
        this.staleAfter = staleAfter;
        Gauge.builder("rdas.snapshot.countries", current, ref -> ref.get().countries().size())
                .description("Number of countries in the current in-memory snapshot")
                .register(registry);
        Gauge.builder("rdas.snapshot.age.seconds", current, ref -> ageSeconds(ref.get()))
                .description("Age of the current snapshot in seconds")
                .baseUnit("seconds")
                .register(registry);
    }

    public ReferenceDataSnapshot current() {
        return current.get();
    }

    public void update(ReferenceDataSnapshot snapshot) {
        current.set(snapshot);
    }

    public boolean isAvailable() {
        return !current.get().isEmpty();
    }

    public Instant dataAsOf() {
        return current.get().generatedAt();
    }

    /** True when the snapshot is older than the configured staleness threshold (clients are told via response metadata). */
    public boolean isStale() {
        if (current.get().isEmpty()) {
            return true;
        }
        return Duration.between(current.get().generatedAt(), Instant.now()).compareTo(staleAfter) > 0;
    }

    private static double ageSeconds(ReferenceDataSnapshot snapshot) {
        if (snapshot.isEmpty()) {
            return Double.NaN;
        }
        return Duration.between(snapshot.generatedAt(), Instant.now()).toSeconds();
    }
}
