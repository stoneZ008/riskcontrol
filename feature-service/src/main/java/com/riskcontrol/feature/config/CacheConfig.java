package com.riskcontrol.feature.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class CacheConfig {

    @Bean
    public Cache<String, Map<String, Object>> offlineFeatureCache(FeatureServiceProperties props) {
        return Caffeine.newBuilder()
                .maximumSize(props.getCache().getMaxSize())
                .expireAfterWrite(props.getCache().getOfflineTtlSeconds(), TimeUnit.SECONDS)
                .recordStats()
                .build();
    }

    @Bean
    public Cache<String, Map<String, Object>> realtimeSnapshotCache(FeatureServiceProperties props) {
        return Caffeine.newBuilder()
                .maximumSize(props.getCache().getMaxSize())
                .expireAfterWrite(props.getCache().getRealtimeSnapshotTtlSeconds(), TimeUnit.SECONDS)
                .recordStats()
                .build();
    }

    @Bean
    public ExecutorService featureFetchExecutor(FeatureServiceProperties props) {
        FeatureServiceProperties.ThreadPoolConfig tp = props.getThreadPool();
        return new ThreadPoolExecutor(
                tp.getCorePoolSize(),
                tp.getMaxPoolSize(),
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(tp.getQueueCapacity()),
                r -> {
                    Thread t = new Thread(r, tp.getThreadNamePrefix() + System.nanoTime());
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    @Bean
    @ConditionalOnBean(MeterRegistry.class)
    public Object cacheMetricsRegistrar(
            Cache<String, Map<String, Object>> offlineFeatureCache,
            Cache<String, Map<String, Object>> realtimeSnapshotCache,
            MeterRegistry meterRegistry) {
        CaffeineCacheMetrics.monitor(meterRegistry, offlineFeatureCache, "offlineFeatureCache");
        CaffeineCacheMetrics.monitor(meterRegistry, realtimeSnapshotCache, "realtimeSnapshotCache");
        return new Object();
    }
}
