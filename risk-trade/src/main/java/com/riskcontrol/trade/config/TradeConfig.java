package com.riskcontrol.trade.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Cache;
import com.riskcontrol.trade.model.FeatureContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.*;

/**
 * 交易风控服务配置
 * <p>
 * 配置线程池（规则执行 + 模型异步调用）、Caffeine 本地缓存（特征快照 + 白名单）。
 */
@Configuration
public class TradeConfig {

    @Value("${risk-trade.decision.rule-weight:0.6}")
    private double ruleWeight;

    @Value("${risk-trade.decision.model-weight:0.4}")
    private double modelWeight;

    @Value("${risk-trade.decision.block-score:95.0}")
    private double blockScore;

    @Value("${risk-trade.decision.review-score:80.0}")
    private double reviewScore;

    @Value("${risk-trade.model.timeout-ms:50}")
    private int modelTimeoutMs;

    @Value("${risk-trade.degradation.feature-cache-ttl-seconds:30}")
    private int featureCacheTtl;

    /**
     * RestTemplate（调用规则引擎服务）
     */
    @Bean
    public org.springframework.web.client.RestTemplate restTemplate() {
        return new org.springframework.web.client.RestTemplate();
    }

    /**
     * 规则执行线程池
     * <p>
     * 规则执行速度快（<3ms），使用较小的线程池即可。
     */
    @Bean("ruleExecutor")
    public ExecutorService ruleExecutor() {
        return new ThreadPoolExecutor(
                16, 32, 60, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(500),
                r -> {
                    Thread t = new Thread(r, "rule-exec-" + System.nanoTime());
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    /**
     * 模型调用线程池
     * <p>
     * 模型调用较慢（10-50ms），需要更多线程并行处理。
     */
    @Bean("modelExecutor")
    public ExecutorService modelExecutor() {
        return new ThreadPoolExecutor(
                32, 64, 60, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(1000),
                r -> {
                    Thread t = new Thread(r, "model-async-" + System.nanoTime());
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    /**
     * 特征快照缓存（降级时使用）
     * <p>
     * feature-service 超时时使用本地缓存的特征快照，容忍过期。
     */
    @Bean("featureSnapshotCache")
    public Cache<String, FeatureContext> featureSnapshotCache() {
        return Caffeine.newBuilder()
                .expireAfterWrite(featureCacheTtl, TimeUnit.SECONDS)
                .maximumSize(10000)
                .build();
    }

    /**
     * 幂等缓存：transaction_id + scene → 决策结果
     * <p>
     * 避免同一交易重复风控，TTL=5分钟。
     */
    @Bean("idempotentCache")
    public Cache<String, String> idempotentCache() {
        return Caffeine.newBuilder()
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .maximumSize(50000)
                .build();
    }

    public double getRuleWeight() { return ruleWeight; }
    public double getModelWeight() { return modelWeight; }
    public double getBlockScore() { return blockScore; }
    public double getReviewScore() { return reviewScore; }
    public int getModelTimeoutMs() { return modelTimeoutMs; }
}
