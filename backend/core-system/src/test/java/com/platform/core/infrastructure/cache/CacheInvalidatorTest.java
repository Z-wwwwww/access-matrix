package com.platform.core.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.DefaultMessage;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * A revoked permission must stop working on every instance once the revocation is
 * committed, whatever other requests were reading meanwhile.
 */
class CacheInvalidatorTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final List<Runnable> settled = new ArrayList<>();
    private final ConcurrentMapCacheManager here = new ConcurrentMapCacheManager("perms");
    private final CacheInvalidator invalidator = new CacheInvalidator(here, redis, json, settled::add);

    @AfterEach
    void endTransaction() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) TransactionSynchronizationManager.clear();
    }

    private void cached(String user) {
        here.getCache("perms").put(user, "old");
    }

    private boolean isCached(String user) {
        return here.getCache("perms").get(user) != null;
    }

    private void commit() {
        List<TransactionSynchronization> syncs = TransactionSynchronizationManager.getSynchronizations();
        syncs.forEach(TransactionSynchronization::afterCommit);
    }

    @Test
    void aReaderThatReCachesTheOldRowsBeforeCommit_isEvictedAfterIt() {
        TransactionSynchronizationManager.initSynchronization();
        cached("u1");

        invalidator.evict(List.of("u1"), "perms");
        assertThat(isCached("u1")).as("later reads in the same transaction").isFalse();
        cached("u1");   // a concurrent request: missed, read the uncommitted-over rows, cached them
        verify(redis, never()).convertAndSend(any(), any());

        commit();

        assertThat(isCached("u1")).isFalse();
        verify(redis).convertAndSend(eq(CacheInvalidator.CHANNEL), any());
    }

    @Test
    void aReaderThatCachesTheOldRowsJustAfterCommit_isEvictedOnceSettled() {
        invalidator.evict(List.of("u1"), "perms");
        cached("u1");

        settled.forEach(Runnable::run);

        assertThat(isCached("u1")).isFalse();
    }

    @Test
    void anotherInstanceAppliesTheBroadcast_andOnlyToTheNamedKeys() {
        ArgumentCaptor<Object> sent = ArgumentCaptor.forClass(Object.class);
        invalidator.evict(List.of("u1"), "perms");
        verify(redis).convertAndSend(any(), sent.capture());

        ConcurrentMapCacheManager there = new ConcurrentMapCacheManager("perms");
        there.getCache("perms").put("u1", "old");
        there.getCache("perms").put("u2", "fine");
        new CacheInvalidator(there, redis, json, Runnable::run).onMessage(message(sent.getValue()), null);

        assertThat(there.getCache("perms").get("u1")).isNull();
        assertThat(there.getCache("perms").get("u2")).isNotNull();
    }

    @Test
    void itsOwnBroadcastIsIgnored() {
        ArgumentCaptor<Object> sent = ArgumentCaptor.forClass(Object.class);
        invalidator.clear("perms");
        verify(redis).convertAndSend(any(), sent.capture());
        cached("u1");

        invalidator.onMessage(message(sent.getValue()), null);

        assertThat(isCached("u1")).isTrue();
    }

    @Test
    void registeredCaffeineCachesAreReachableByName() {
        Cache<String, String> own = Caffeine.newBuilder().build();
        own.put("a", "1");
        own.put("b", "2");
        invalidator.register("own", own);

        invalidator.evict(List.of("a"), "own");
        assertThat(own.asMap()).containsOnlyKeys("b");
        invalidator.clear("own");
        assertThat(own.asMap()).isEmpty();
    }

    @Test
    void anUnreachableRedisDoesNotFailTheWrite() {
        doThrow(new RedisConnectionFailureException("down")).when(redis).convertAndSend(any(), any());
        cached("u1");

        assertThatNoException().isThrownBy(() -> invalidator.evict(List.of("u1"), "perms"));
        assertThat(isCached("u1")).isFalse();
    }

    @Test
    void aGarbledMessageIsIgnored() {
        assertThatNoException().isThrownBy(() -> invalidator.onMessage(message("not json"), null));
    }

    private static DefaultMessage message(Object body) {
        return new DefaultMessage(CacheInvalidator.CHANNEL.getBytes(StandardCharsets.UTF_8),
                body.toString().getBytes(StandardCharsets.UTF_8));
    }
}
