package com.riskcontrol.trade.service;

import com.riskcontrol.trade.model.FeatureContext;
import com.riskcontrol.trade.model.ModelResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Random;

/**
 * 模型服务客户端
 * <p>
 * 调用模型服务获取风险评分。当前为 Mock 实现，模拟模型推理延迟和评分。
 * 后续替换为真实模型服务（gRPC/HTTP）调用。
 */
@Slf4j
@Component
public class ModelServiceClient {

    @Value("${risk-trade.model.enabled:true}")
    private boolean modelEnabled;

    private final Random random = new Random();

    /**
     * 调用模型服务预测风险评分
     *
     * @param scene    风控场景
     * @param features 特征上下文
     * @return 模型预测结果
     */
    public ModelResult predict(String scene, FeatureContext features) {
        // 模型服务未启用时直接降级，走纯规则决策
        if (!modelEnabled) {
            return ModelResult.degraded();
        }

        long start = System.nanoTime();

        try {
            // 模拟模型推理延迟（10-30ms），真实场景为 gRPC/HTTP 调用模型服务
            Thread.sleep(10 + random.nextInt(20));

            // 基于特征向量计算风险评分（Mock），真实场景由模型服务返回
            double score = calculateMockScore(features);

            long elapsed = (System.nanoTime() - start) / 1_000_000;
            return ModelResult.builder()
                    .score(score)
                    .modelName("risk-model-v1")
                    .degraded(false)
                    .latencyMs(elapsed)
                    .build();

        } catch (InterruptedException e) {
            // 线程被中断（如规则短路后取消模型 future），返回降级结果
            Thread.currentThread().interrupt();
            return ModelResult.degraded();
        } catch (Exception e) {
            // 模型推理异常：降级为纯规则决策，保证风控不阻塞交易
            log.error("Model service call failed: {}", e.getMessage());
            return ModelResult.degraded();
        }
    }

    /**
     * Mock 评分逻辑：基于特征值模拟风险评分
     * <p>
     * 大额交易 + 高风险用户 → 高分，否则 → 低分
     */
    private double calculateMockScore(FeatureContext features) {
        // 基础分 10 分，模拟模型从多个维度累计风险评分
        double score = 10.0;

        // 维度一：大额交易风险，金额 >10000 加 30 分
        Object amount = features.get("amount");
        if (amount instanceof Number n && n.doubleValue() > 10000) {
            score += 30;
        }

        // 维度二：用户风险等级，>=3 级加 40 分（高风险用户）
        Object riskLevel = features.get("user.risk_level");
        if (riskLevel instanceof Number n && n.doubleValue() >= 3) {
            score += 40;
        }

        // 维度三：设备多账号关联，>3 个账号加 20 分（疑似设备农场）
        Object deviceAccounts = features.get("real_time.device_accounts_1h");
        if (deviceAccounts instanceof Number n && n.doubleValue() > 3) {
            score += 20;
        }

        // 评分上限 100 分
        return Math.min(score, 100.0);
    }
}
