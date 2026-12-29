package com.platform.core.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.platform.core.common.id.IdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * The one way to invalidate an in-process cache.
 *
 * <p>Evicting a Caffeine cache directly from a {@code @Transactional} method is
 * wrong twice over, and for the RBAC caches both mean "a revoked permission keeps
 * working until the TTL":
 * <ul>
 *   <li><b>Too early.</b> The new rows are not committed yet, so a concurrent
 *       request misses, reads the OLD rows and caches them again.</li>
 *   <li><b>Too local.</b> The other backend instances never hear about it.</li>
 * </ul>
 *
 * <p>So an invalidation is applied locally at once (for later reads in the same
 * transaction), again after commit, and is then broadcast over Redis. Every
 * instance repeats it once more after {@link #SETTLE_SECONDS}: a request that read
 * its rows just before the commit may only write its cache entry just after the
 * eviction.
 *
 * <p>Broadcasting is best-effort. If Redis is unreachable the write itself still
 * succeeds, and the other instances fall back to the cache TTL.
 */
@Component
public class CacheInvalidator implements MessageListener {

    public static final String CHANNEL = "core:cache:invalidate";
    static final int SETTLE_SECONDS = 2;

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidator.class);

    /** {@code keys == null} clears the whole cache. */
    record Invalidation(String cache, List<String> keys) {}

    record Broadcast(String from, List<Invalidation> items) {}

    private final String instanceId = IdGenerator.ulid();
    private final Map<String, Cache<String, ?>> ownCaches = new ConcurrentHashMap<>();
    private final CacheManager cacheManager;
    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;
    private final Executor settled;

    @Autowired
    public CacheInvalidator(CacheManager cacheManager, StringRedisTemplate redis, JsonMapper jsonMapper) {
        this(cacheManager, redis, jsonMapper,
                CompletableFuture.delayedExecutor(SETTLE_SECONDS, TimeUnit.SECONDS));
    }

    CacheInvalidator(CacheManager cacheManager, StringRedisTemplate redis, JsonMapper jsonMapper, Executor settled) {
        this.cacheManager = cacheManager;
        this.redis = redis;
        this.jsonMapper = jsonMapper;
        this.settled = settled;
    }

    /** Make a cache that is not managed by Spring's {@link CacheManager} addressable by name. */
    public void register(String name, Cache<String, ?> cache) {
        ownCaches.put(name, cache);
    }

    /** Drop these keys from each of the named caches. */
    public void evict(Collection<String> keys, String... caches) {
        if (keys.isEmpty()) return;
        List<String> copy = List.copyOf(keys);
        invalidate(List.of(caches).stream().map(c -> new Invalidation(c, copy)).toList());
    }

    /** Drop everything from each of the named caches. */
    public void clear(String... caches) {
        invalidate(List.of(caches).stream().map(c -> new Invalidation(c, null)).toList());
    }

    private void invalidate(List<Invalidation> items) {
        apply(items);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    apply(items);
                    propagate(items);
                }
            });
        } else {
            propagate(items);
        }
    }

    private void propagate(List<Invalidation> items) {
        settled.execute(() -> apply(items));
        try {
            redis.convertAndSend(CHANNEL, jsonMapper.writeValueAsString(new Broadcast(instanceId, items)));
        } catch (RuntimeException e) {
            // Runs after commit: throwing here would report a failure for a write that succeeded.
            log.warn("Cache invalidation not broadcast; other instances keep {} until their TTL: {}",
                    items, e.toString());
        }
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            Broadcast b = jsonMapper.readValue(
                    new String(message.getBody(), StandardCharsets.UTF_8), Broadcast.class);
            if (instanceId.equals(b.from())) return;
            apply(b.items());
            settled.execute(() -> apply(b.items()));
        } catch (RuntimeException e) {
            log.warn("Ignoring unreadable cache invalidation message: {}", e.toString());
        }
    }

    private void apply(List<Invalidation> items) {
        for (Invalidation i : items) {
            Cache<String, ?> own = ownCaches.get(i.cache());
            if (own != null) {
                if (i.keys() == null) own.invalidateAll();
                else own.invalidateAll(i.keys());
                continue;
            }
            org.springframework.cache.Cache managed = cacheManager.getCache(i.cache());
            if (managed == null) continue;
            if (i.keys() == null) managed.clear();
            else i.keys().forEach(managed::evict);
        }
    }
}
