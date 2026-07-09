package com.riskcontrol.feature.service;

import com.riskcontrol.feature.config.FeatureServiceProperties;
import com.riskcontrol.feature.degradation.FeatureDegradationManager;
import com.riskcontrol.feature.model.FeatureQueryRequest;
import com.riskcontrol.feature.model.FeatureQueryResponse;
import com.riskcontrol.feature.model.FeatureSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureAssemblyService {

    private final RealTimeFeatureService realTimeFeatureService;
    private final OfflineFeatureService offlineFeatureService;
    private final DerivedFeatureService derivedFeatureService;
    private final FeatureDegradationManager degradationManager;
    private final FeatureServiceProperties properties;
    private final ExecutorService featureFetchExecutor;

    public FeatureQueryResponse assemble(FeatureQueryRequest request) {
        long startTime = System.currentTimeMillis();
        String traceId = request.getTraceId() != null ? request.getTraceId() : "";
        Map<String, Object> features = new HashMap<>();
        Map<String, String> sources = new HashMap<>();
        AtomicBoolean degraded = new AtomicBoolean(false);
        AtomicReference<String> degradationReason = new AtomicReference<>(null);

        String snapshotKey = degradationManager.getSnapshotKey(
                request.getUserId(), request.getDeviceId(), request.getIp());

        if (degradationManager.isPassThroughMode()) {
            degraded.set(true);
            degradationReason.set("熔断降级: Redis不可用, 返回缓存快照或默认值");
            Map<String, Object> snapshot = degradationManager.getSnapshot(snapshotKey);
            if (snapshot != null) {
                features.putAll(snapshot);
                markSources(sources, snapshot, "SNAPSHOT");
                log.info("[{}] 降级: 使用特征快照", traceId);
            } else {
                features.putAll(degradationManager.getDefaultValues());
                markSources(sources, features, "DEFAULT");
                log.info("[{}] 降级: 使用默认值", traceId);
            }
        } else {
            CompletableFuture<Map<String, Object>> realtimeFuture = CompletableFuture
                    .supplyAsync(() -> fetchRealTimeWithDegradation(request), featureFetchExecutor)
                    .exceptionally(e -> {
                        degraded.set(true);
                        degradationReason.set("Redis异常: " + e.getMessage());
                        degradationManager.recordError();
                        Map<String, Object> snapshot = degradationManager.getSnapshot(snapshotKey);
                        log.error("[{}] 实时特征获取降级", traceId, e);
                        return snapshot != null ? snapshot : Map.<String, Object>of();
                    });

            CompletableFuture<Map<String, Object>> offlineFuture = CompletableFuture
                    .supplyAsync(() -> offlineFeatureService.fetchOfflineFeatures(
                            request.getUserId(), request.getDeviceId(), request.getIp()),
                            featureFetchExecutor)
                    .exceptionally(e -> {
                        log.error("[{}] 离线特征获取异常", traceId, e);
                        return Map.<String, Object>of();
                    });

            try {
                CompletableFuture.allOf(realtimeFuture, offlineFuture)
                        .orTimeout(properties.getRequestTimeoutMs(), TimeUnit.MILLISECONDS)
                        .join();
            } catch (CompletionException e) {
                if (!degraded.get()) {
                    degraded.set(true);
                    degradationReason.set("请求超时(" + properties.getRequestTimeoutMs() + "ms)");
                }
                log.warn("[{}] 特征获取超时, 使用部分结果", traceId);
            }

            Map<String, Object> realTimeFeatures = safeGetNow(realtimeFuture);
            if (!realTimeFeatures.isEmpty()) {
                degradationManager.recordSuccess();
            }
            features.putAll(realTimeFeatures);
            markSources(sources, realTimeFeatures, FeatureSource.REAL_TIME.name());

            if (!degraded.get()) {
                degradationManager.saveSnapshot(snapshotKey, realTimeFeatures);
            }

            Map<String, Object> offlineFeatures = safeGetNow(offlineFuture);
            for (Map.Entry<String, Object> entry : offlineFeatures.entrySet()) {
                features.putIfAbsent(entry.getKey(), entry.getValue());
                sources.putIfAbsent(entry.getKey(), FeatureSource.OFFLINE.name());
            }

            if (request.getRequestParams() != null) {
                for (Map.Entry<String, Object> entry : request.getRequestParams().entrySet()) {
                    features.put(entry.getKey(), entry.getValue());
                    sources.put(entry.getKey(), FeatureSource.REQUEST.name());
                }
            }

            Map<String, Object> derivedFeatures = derivedFeatureService.deriveFeatures(features);
            for (Map.Entry<String, Object> entry : derivedFeatures.entrySet()) {
                features.putIfAbsent(entry.getKey(), entry.getValue());
                sources.putIfAbsent(entry.getKey(), FeatureSource.DERIVED.name());
            }
        }

        long latencyMs = System.currentTimeMillis() - startTime;
        log.debug("[{}] 特征组装完成, featureCount={}, latencyMs={}, degraded={}",
                traceId, features.size(), latencyMs, degraded.get());

        return FeatureQueryResponse.builder()
                .traceId(traceId)
                .features(features)
                .sources(request.isIncludeSource() ? sources : null)
                .degraded(degraded.get())
                .degradationReason(degradationReason.get())
                .latencyMs(latencyMs)
                .build();
    }

    private Map<String, Object> fetchRealTimeWithDegradation(FeatureQueryRequest request) {
        return realTimeFeatureService.fetchRealTimeFeatures(
                request.getUserId(), request.getDeviceId(), request.getIp());
    }

    private void markSources(Map<String, String> sources, Map<String, Object> features, String source) {
        for (String key : features.keySet()) {
            sources.put(key, source);
        }
    }

    private Map<String, Object> safeGetNow(CompletableFuture<Map<String, Object>> future) {
        try {
            return future.getNow(Map.of());
        } catch (Exception e) {
            log.warn("获取Future结果异常, 使用空Map", e);
            return Map.of();
        }
    }
}
