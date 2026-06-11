package com.loop.dfs.rdas.application;

import com.loop.dfs.rdas.api.error.SoapServiceUnavailableException;
import com.loop.dfs.rdas.application.port.DistributedLock;
import com.loop.dfs.rdas.application.port.SnapshotStore;
import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;
import com.loop.dfs.rdas.soap.client.CountryInfoSoapClient;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.cache.CacheManager;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Orchestrates materialisation of the reference dataset and is the <em>only</em>
 * component that talks to the upstream SOAP service.
 *
 * <p>Refresh strategy:
 * <ol>
 *   <li>Acquire a distributed lock so exactly one instance calls the upstream.</li>
 *   <li>The leader fetches (3 bulk SOAP calls), assembles a snapshot, persists it
 *       to the shared L2 store, and swaps it into the local L1 read model.</li>
 *   <li>Non-leaders adopt the shared snapshot instead of calling the upstream.</li>
 * </ol>
 *
 * <p>Failure is non-fatal: if the upstream is down, the previously-built snapshot
 * keeps serving traffic (stale) and the failure is recorded for alerting.
 */
@Slf4j
@Service
public class ReferenceDataRefreshService {

    private static final String LOCK_KEY = "rdas:refresh:lock";
    private static final String METRIC = "rdas.soap.refresh";

    private final CountryInfoSoapClient soapClient;
    private final CountryAssembler assembler;
    private final SnapshotStore snapshotStore;
    private final DistributedLock distributedLock;
    private final ReferenceDataService referenceDataService;
    private final CacheManager cacheManager;
    private final MeterRegistry meterRegistry;
    private final Duration lockTtl;

    public ReferenceDataRefreshService(CountryInfoSoapClient soapClient,
                                       CountryAssembler assembler,
                                       SnapshotStore snapshotStore,
                                       DistributedLock distributedLock,
                                       ReferenceDataService referenceDataService,
                                       CacheManager cacheManager,
                                       MeterRegistry meterRegistry,
                                       @org.springframework.beans.factory.annotation.Value("${rdas.refresh.lock-ttl:PT2M}")
                                       Duration lockTtl) {
        this.soapClient = soapClient;
        this.assembler = assembler;
        this.snapshotStore = snapshotStore;
        this.distributedLock = distributedLock;
        this.referenceDataService = referenceDataService;
        this.cacheManager = cacheManager;
        this.meterRegistry = meterRegistry;
        this.lockTtl = lockTtl;
    }

    /** Warm the read model on startup: adopt any shared snapshot immediately, then refresh. */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUpOnStartup() {
        log.info("Warming reference data on startup");
        snapshotStore.load().ifPresent(snapshot -> {
            apply(snapshot);
            log.info("Adopted shared snapshot from L2 store ({} countries, generated {})",
                    snapshot.countries().size(), snapshot.generatedAt());
        });
        RefreshResult result = refresh();
        log.info("Startup refresh result: {}", result);
    }

    /** Scheduled refresh; interval is configured via {@code rdas.refresh.interval}. */
    @Scheduled(fixedDelayString = "${rdas.refresh.interval-ms:86400000}",
            initialDelayString = "${rdas.refresh.interval-ms:86400000}")
    public void scheduledRefresh() {
        RefreshResult result = refresh();
        log.info("Scheduled refresh result: {}", result);
    }

    /**
     * Refresh the dataset. Safe to call concurrently across instances thanks to the
     * distributed lock. Never throws on upstream failure.
     */
    public RefreshResult refresh() {
        try {
            ReferenceDataSnapshot built = distributedLock.runIfAcquired(LOCK_KEY, lockTtl, this::fetchAndBuild);
            if (built != null) {
                snapshotStore.save(built);
                apply(built);
                meterRegistry.counter(METRIC, "result", "refreshed").increment();
                return RefreshResult.of(RefreshResult.Status.REFRESHED, built);
            }
            // Did not lead the refresh; adopt a newer shared snapshot if one exists.
            Optional<ReferenceDataSnapshot> shared = snapshotStore.load();
            if (shared.isPresent() && shared.get().generatedAt().isAfter(referenceDataService.dataAsOf())) {
                apply(shared.get());
                meterRegistry.counter(METRIC, "result", "adopted").increment();
                return RefreshResult.of(RefreshResult.Status.ADOPTED, shared.get());
            }
            meterRegistry.counter(METRIC, "result", "skipped").increment();
            return RefreshResult.skipped();
        } catch (SoapServiceUnavailableException e) {
            meterRegistry.counter(METRIC, "result", "failure").increment();
            log.error("Reference data refresh failed (upstream unavailable). Serving existing snapshot. Cause: {}",
                    e.getMessage());
            return adoptSharedOrFail();
        }
    }

    private ReferenceDataSnapshot fetchAndBuild() {
        log.info("Acquired refresh lock; fetching reference data from upstream SOAP service");
        var countries = soapClient.fetchAllCountries();
        var continents = soapClient.fetchContinents();
        var currencies = soapClient.fetchCurrencies();
        ReferenceDataSnapshot snapshot = assembler.assemble(countries, continents, currencies);
        log.info("Built snapshot with {} countries, {} continents, {} currencies",
                snapshot.countries().size(), snapshot.continents().size(), snapshot.currencies().size());
        return snapshot;
    }

    private RefreshResult adoptSharedOrFail() {
        Optional<ReferenceDataSnapshot> shared = snapshotStore.load();
        if (shared.isPresent() && !shared.get().isEmpty()) {
            apply(shared.get());
            return RefreshResult.of(RefreshResult.Status.ADOPTED, shared.get());
        }
        return RefreshResult.failed();
    }

    private void apply(ReferenceDataSnapshot snapshot) {
        referenceDataService.update(snapshot);
        evictDerivedCaches();
    }

    private void evictDerivedCaches() {
        cacheManager.getCacheNames().forEach(name -> {
            var cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        });
    }
}
