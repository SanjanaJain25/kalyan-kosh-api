package com.example.kalyan_kosh_api.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

/**
 * Bounded, process-local caches for public read-only data.
 * Callers must include the resolved portal in every cache key.
 */
@Configuration
@EnableCaching
public class CacheConfig {
    public static final String PUBLIC_LOCATIONS = "pmumsPublicLocations";
    public static final String PUBLIC_HOME_STATS = "pmumsPublicHomeStats";

    @Bean
    public CacheManager cacheManager(
            @Value("${app.cache.locations-ttl-seconds:1800}") long locationsTtl,
            @Value("${app.cache.home-stats-ttl-seconds:30}") long homeStatsTtl) {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                cache(PUBLIC_LOCATIONS, locationsTtl, 32),
                cache(PUBLIC_HOME_STATS, homeStatsTtl, 8)
        ));
        return manager;
    }

    private static CaffeineCache cache(String name, long ttlSeconds, long maxEntries) {
        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException("Cache TTL for " + name + " must be positive");
        }
        return new CaffeineCache(name, Caffeine.newBuilder()
                .maximumSize(maxEntries)
                .expireAfterWrite(Duration.ofSeconds(ttlSeconds))
                .build(), false);
    }
}
