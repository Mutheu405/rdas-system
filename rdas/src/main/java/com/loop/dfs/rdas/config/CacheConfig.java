package com.loop.dfs.rdas.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * L1 cache configuration (Caffeine, in-process).
 *
 * <p>These caches hold derived query results (country details, currency peers,
 * reference lists). They are bounded and short-lived as a safety net, but the
 * primary correctness mechanism is explicit eviction on every snapshot refresh,
 * so stale results never outlive the data they were derived from.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    static final String[] CACHE_NAMES = {"countryByIso", "currencies", "continents", "languages"};

    @Bean
    public CacheManager cacheManager(@Value("${rdas.cache.l1-ttl:PT1H}") Duration l1Ttl,
                                     @Value("${rdas.cache.l1-max-size:10000}") long maxSize) {
        CaffeineCacheManager manager = new CaffeineCacheManager(CACHE_NAMES);
        manager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(l1Ttl)
                .maximumSize(maxSize)
                .recordStats());
        return manager;
    }
}
