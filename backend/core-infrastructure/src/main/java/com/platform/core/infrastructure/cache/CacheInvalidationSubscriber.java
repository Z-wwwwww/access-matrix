package com.platform.core.infrastructure.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Subscribes this instance to the invalidations the other instances publish.
 *
 * <p>Not started with the context: the container throws when Redis is unreachable,
 * and that must not stop the application from booting. Nor does it recover from a
 * failed first attempt by itself, so {@link #ensureSubscribed} keeps trying. Once
 * subscribed, the Redis client restores the subscription after a dropped connection.
 */
@Component
public class CacheInvalidationSubscriber extends RedisMessageListenerContainer {

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationSubscriber.class);

    private boolean failing;

    public CacheInvalidationSubscriber(RedisConnectionFactory connectionFactory, CacheInvalidator invalidator) {
        setConnectionFactory(connectionFactory);
        addMessageListener(invalidator, new ChannelTopic(CacheInvalidator.CHANNEL));
    }

    @Override
    public boolean isAutoStartup() {
        return false;
    }

    @Scheduled(fixedDelay = 5, timeUnit = TimeUnit.SECONDS)
    public void ensureSubscribed() {
        if (isListening()) return;
        try {
            stop();   // after a failed attempt it still counts as started, and start() would do nothing
            start();
            if (failing) log.info("Subscribed to cache invalidations");
            failing = false;
        } catch (RuntimeException e) {
            if (!failing) log.warn("Not subscribed to cache invalidations, retrying every 5s: {}", e.toString());
            failing = true;
        }
    }
}
