package com.riskcontrol.feature.degradation;

import com.github.benmanes.caffeine.cache.Cache;
import com.riskcontrol.feature.config.FeatureServiceProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Component
@RequiredArgsConstructor
public class FeatureDegradationManager {

    private final FeatureServiceProperties properties;
    private final Cache<String, Map<String, Object>> realtimeSnapshotCache;

    private final AtomicInteger errorCount = new AtomicInteger(0);
    private final AtomicInteger totalRequest = new AtomicInteger(0);
    private volatile long circuitOpenTime = 0;
    private volatile CircuitState state = CircuitState.CLOSED;
    private final ReentrantLock stateLock = new ReentrantLock();

    private enum CircuitState {
        CLOSED,
        OPEN,
        HALF_OPEN
    }

    public boolean isPassThroughMode() {
        if (!properties.getDegradation().isEnabled()) {
            return false;
        }

        stateLock.lock();
        try {
            if (state == CircuitState.OPEN) {
                if (System.currentTimeMillis() - circuitOpenTime >
                        properties.getDegradation().getRecoveryTimeSeconds() * 1000L) {
                    log.info("熔断器进入半开状态, 尝试恢复");
                    state = CircuitState.HALF_OPEN;
                    errorCount.set(0);
                    totalRequest.set(0);
                    return false;
                }
                return true;
            }
            return false;
        } finally {
            stateLock.unlock();
        }
    }

    public void recordError() {
        stateLock.lock();
        try {
            errorCount.incrementAndGet();
            totalRequest.incrementAndGet();

            if (state == CircuitState.HALF_OPEN) {
                state = CircuitState.OPEN;
                circuitOpenTime = System.currentTimeMillis();
                log.error("半开状态探测失败, 熔断器重新开启");
                return;
            }

            checkCircuitLocked();
        } finally {
            stateLock.unlock();
        }
    }

    public void recordSuccess() {
        stateLock.lock();
        try {
            totalRequest.incrementAndGet();

            if (state == CircuitState.HALF_OPEN) {
                state = CircuitState.CLOSED;
                errorCount.set(0);
                totalRequest.set(0);
                log.info("半开状态探测成功, 熔断器关闭");
            }
        } finally {
            stateLock.unlock();
        }
    }

    private void checkCircuitLocked() {
        int total = totalRequest.get();
        int errors = errorCount.get();
        if (total >= properties.getDegradation().getErrorThreshold()) {
            double errorRate = (double) errors / total;
            if (errorRate >= properties.getDegradation().getErrorRateThreshold()) {
                state = CircuitState.OPEN;
                circuitOpenTime = System.currentTimeMillis();
                log.error("熔断器开启! 错误率={}/{}={}", errors, total, errorRate);
            }
        }
    }

    public Map<String, Object> getDefaultValues() {
        return new HashMap<>(properties.getDegradation().getDefaultValues());
    }

    public void saveSnapshot(String entityKey, Map<String, Object> features) {
        if (features != null && !features.isEmpty()) {
            realtimeSnapshotCache.put(entityKey, new HashMap<>(features));
        }
    }

    public Map<String, Object> getSnapshot(String entityKey) {
        Map<String, Object> snapshot = realtimeSnapshotCache.getIfPresent(entityKey);
        return snapshot != null ? new HashMap<>(snapshot) : null;
    }

    public String getSnapshotKey(String userId, String deviceId, String ip) {
        StringBuilder sb = new StringBuilder();
        if (userId != null) sb.append("u:").append(userId).append("|");
        if (deviceId != null) sb.append("d:").append(deviceId).append("|");
        if (ip != null) sb.append("i:").append(ip);
        return sb.toString();
    }

    public String getState() {
        stateLock.lock();
        try {
            return state.name();
        } finally {
            stateLock.unlock();
        }
    }
}
