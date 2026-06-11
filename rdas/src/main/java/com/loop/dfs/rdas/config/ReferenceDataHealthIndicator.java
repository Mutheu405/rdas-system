package com.loop.dfs.rdas.config;

import com.loop.dfs.rdas.application.ReferenceDataService;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Reports reference-data availability to Actuator.
 *
 * <p>DOWN until the first snapshot is loaded — included in the readiness group so
 * Kubernetes does not route traffic to a pod that has no data yet. Once data is
 * present it reports UP, annotated with a {@code stale} flag and the snapshot age
 * so that staleness is observable without failing readiness (a stale-but-present
 * service is still useful and must keep serving).
 */
@Component("referenceData")
public class ReferenceDataHealthIndicator implements HealthIndicator {

    private final ReferenceDataService referenceDataService;

    public ReferenceDataHealthIndicator(ReferenceDataService referenceDataService) {
        this.referenceDataService = referenceDataService;
    }

    @Override
    public Health health() {
        if (!referenceDataService.isAvailable()) {
            return Health.down()
                    .withDetail("reason", "No reference data snapshot loaded yet")
                    .build();
        }
        return Health.up()
                .withDetail("dataAsOf", referenceDataService.dataAsOf().toString())
                .withDetail("stale", referenceDataService.isStale())
                .build();
    }
}
