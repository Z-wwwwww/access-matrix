package com.platform.core.infrastructure.cache;

import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.Mockito.mock;

/** An invalidator for unit tests: evicts registered caches for real, talks to no Redis. */
public final class CacheInvalidators {

    private CacheInvalidators() {}

    public static CacheInvalidator local() {
        return new CacheInvalidator(new NoOpCacheManager(), mock(StringRedisTemplate.class),
                JsonMapper.builder().build(), Runnable::run);
    }
}
