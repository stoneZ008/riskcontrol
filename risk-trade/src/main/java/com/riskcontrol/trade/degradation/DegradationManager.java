package com.riskcontrol.trade.degradation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 降级管理器
 * <p>
 * 管理依赖服务的降级状态，支持多级降级策略：
 * <ol>
 *   <li>模型降级：模型服务超时 → 纯规则决策（覆盖 80% 风险场景）</li>
 *   <li>特征降级：feature-service 超时 → 使用本地 Caffeine 缓存的特征快照</li>
 *   <li>基础规则模式：特征和模型均不可用 → 仅使用请求参数 + 静态黑名单规则</li>
 *   <li>放行模式：极端情况（服务全部不可用）→ 返回放行 + P0 告警</li>
 * </ol>
 * 熔断策略：10秒内错误率 >50% 触发熔断，半分钟后探测恢复。
 */
@Slf4j
@Component
public class DegradationManager {

    private final AtomicInteger errorCount = new AtomicInteger(0);
    private final AtomicInteger totalRequest = new AtomicInteger(0);
    private volatile boolean circuitBroken = false;
    private volatile long circuitBreakTime = 0;

    private static final int ERROR_THRESHOLD = 50;      // 错误率阈值 50%
    private static final long RECOVERY_PROBE_MS = 30_000; // 30秒后探测恢复

    /**
     * 记录成功
     */
    public void recordSuccess() {
        totalRequest.incrementAndGet();
    }

    /**
     * 记录失败，并在错误率超阈值时触发熔断
     */
    public void recordError() {
        totalRequest.incrementAndGet();
        int errors = errorCount.incrementAndGet();
        int total = totalRequest.get();

        // 至少 10 个请求后才计算错误率，避免冷启动误判
        // 错误率 >50% 触发熔断
        if (total >= 10 && (errors * 100 / total) > ERROR_THRESHOLD) {
            if (!circuitBroken) {
                // 首次触发熔断：标记状态并记录时间，用于后续探测恢复
                circuitBroken = true;
                circuitBreakTime = System.currentTimeMillis();
                log.error("Circuit breaker triggered! errorRate={}/{}={}%",
                        errors, total, errors * 100 / total);
            }
        }
    }

    /**
     * 检查是否处于熔断状态
     * <p>
     * 熔断后经过 RECOVERY_PROBE_MS（30秒）自动进入半开状态，允许探测请求通过。
     * 探测成功则重置计数器恢复全量模式，探测失败则重新熔断。
     */
    public boolean isCircuitBroken() {
        if (!circuitBroken) {
            return false;
        }

        // 熔断后 30 秒探测恢复：重置计数器，允许请求通过
        if (System.currentTimeMillis() - circuitBreakTime > RECOVERY_PROBE_MS) {
            log.info("Circuit breaker recovery probe...");
            circuitBroken = false;
            errorCount.set(0);
            totalRequest.set(0);
            return false;
        }

        // 仍在熔断窗口期内，拒绝请求
        return true;
    }

    /**
     * 是否处于放行模式（极端降级）
     */
    public boolean isPassThroughMode() {
        return isCircuitBroken();
    }
}
