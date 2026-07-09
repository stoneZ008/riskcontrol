package com.riskcontrol.trade.service;

import com.riskcontrol.trade.model.FeatureContext;
import com.riskcontrol.trade.model.RuleResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * 规则引擎客户端
 * <p>
 * 通过 HTTP 调用 rule-engine 服务执行规则决策。
 * rule-engine 地址通过配置项 risk-trade.rule-engine.base-url 指定。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RuleEngineClient {

    @Value("${risk-trade.rule-engine.base-url}")
    private String ruleEngineBaseUrl;

    private final RestTemplate restTemplate;

    /**
     * 调用规则引擎执行规则
     *
     * @param scene    风控场景
     * @param features 特征上下文
     * @return 规则执行结果
     */
    public RuleResult execute(String scene, FeatureContext features) {
        long start = System.nanoTime();

        try {
            // 构造规则执行请求，对接 rule-engine 的 POST /api/rules/execute 接口
            String url = ruleEngineBaseUrl + "/api/rules/execute";

            Map<String, Object> request = new HashMap<>();
            request.put("scene", scene);
            request.put("features", features.toMap());

            // 同步 HTTP 调用规则引擎，正常响应 <3ms
            Map<String, Object> response = restTemplate.postForObject(url, request, Map.class);

            // 空响应降级：规则引擎不可用时不阻塞交易
            if (response == null) {
                return RuleResult.degraded("Rule engine returned null");
            }

            // 解析规则引擎统一响应格式 { code, message, data }
            Map<String, Object> data = (Map<String, Object>) response.get("data");
            if (data == null) {
                return RuleResult.degraded("Rule engine returned empty data");
            }

            // 提取决策动作（PASS/REVIEW/BLOCK）和风险评分
            String action = (String) data.get("action");
            double riskScore = data.get("riskScore") != null
                    ? ((Number) data.get("riskScore")).doubleValue() : 0;
            boolean degraded = data.get("degraded") != null
                    && (Boolean) data.get("degraded");

            // 解析命中的规则明细列表，转换为本地 HitRuleInfo 模型
            List<Map<String, Object>> hitResults = (List<Map<String, Object>>) data.get("hitResults");
            List<RuleResult.HitRuleInfo> hitRules = new ArrayList<>();
            if (hitResults != null) {
                for (Map<String, Object> hr : hitResults) {
                    hitRules.add(RuleResult.HitRuleInfo.builder()
                            .ruleId((String) hr.get("ruleId"))
                            .ruleName((String) hr.getOrDefault("ruleName", ""))
                            .action((String) hr.get("action"))
                            .reason((String) hr.getOrDefault("reason", ""))
                            .build());
                }
            }

            long elapsed = (System.nanoTime() - start) / 1_000_000;
            return RuleResult.builder()
                    .action(action)
                    .riskScore(riskScore)
                    .hitRules(hitRules)
                    .executionTimeMs(elapsed)
                    .degraded(degraded)
                    .build();

        } catch (Exception e) {
            // HTTP 调用异常（连接拒绝/超时等）：降级为 PASS，避免规则引擎故障阻塞交易
            long elapsed = (System.nanoTime() - start) / 1_000_000;
            log.error("Rule engine call failed, degrading: {}", e.getMessage());
            return RuleResult.builder()
                    .action("PASS")
                    .riskScore(0)
                    .hitRules(List.of())
                    .executionTimeMs(elapsed)
                    .degraded(true)
                    .errorMessage("Rule engine unavailable: " + e.getMessage())
                    .build();
        }
    }
}
