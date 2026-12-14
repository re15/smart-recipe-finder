package com.recipefinder.mealdb;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.List;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** In-memory caches with their own size limits and lifetimes (Caffeine). */
@Configuration
public class CacheConfig {

    public static final String RECIPES = "mealdb-recipes";
    public static final String FILTERS = "mealdb-filters";
    public static final String SEARCHES = "mealdb-searches";
    public static final String LISTS = "mealdb-lists";

    @Bean
    CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                cache(RECIPES, 3000, Duration.ofHours(24)),
                cache(FILTERS, 1000, Duration.ofHours(6)),
                cache(SEARCHES, 500, Duration.ofHours(1)),
                cache(LISTS, 10, Duration.ofHours(24))));
        return manager;
    }

    private static CaffeineCache cache(String name, long size, Duration ttl) {
        return new CaffeineCache(name, Caffeine.newBuilder().maximumSize(size).expireAfterWrite(ttl).recordStats().build());
    }
}
