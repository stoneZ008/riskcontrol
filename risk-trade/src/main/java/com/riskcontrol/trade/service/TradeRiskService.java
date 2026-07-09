package com.riskcontrol.trade.service;

import com.riskcontrol.trade.degradation.DegradationManager;
import com.riskcontrol.trade.model.*;
import com.riskcontrol.trade.orchestrator.DecisionOrchestrator;
import com.riskcontrol.trade.pipeline.Postprocessor;
import com.riskcontrol.trade.pipeline.Preprocessor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 交易风控核心服务
 * <p>
 * 管道式架构，请求依次经过五个阶段：
 * <ol>
 *   <li>预处理：幂等去重、白名单快检、场景识别</li>
 *   <li>特征编排：批量获取实时+离线特征，组装 FeatureContext</li>
 *   <li>决策编排：并行调用规则引擎和模型服务，加权决策</li>
 *   <li>处置执行：调用 action-service 执行拦截/放行/人审</li>
 *   <li>后处理：事件沉淀、链路追踪</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TradeRiskService {

    private final Preprocessor preprocessor;
    private final FeatureService featureService;
    private final DecisionOrchestrator decisionOrchestrator;
    private final Postprocessor postprocessor;
    private final DegradationManager degradationManager;

    /**
     * 执行风控决策
     * <p>
     * 业务系统在交易关键节点（下单/支付/退款/提现）同步调用此方法，
     * 100ms 内返回风控决策结果。
     *
     * @param request 风控请求
     * @return 风控响应
     */
    public TradeResponse riskCheck(TradeRequest request) {
        long startTime = System.nanoTime();

        // 构造交易上下文：从请求中提取关键字段并映射风控场景
        TradeContext ctx = TradeContext.from(request);

        // ========== 第一阶段：预处理（幂等去重 + 白名单快检） ==========
        Preprocessor.PreprocessResult preprocessResult = preprocessor.process(request, ctx);

        if (preprocessResult == Preprocessor.PreprocessResult.FAST_PASS) {
            // 白名单快检放行：VIP用户/可信商户跳过后续全链路，响应 <5ms，减少 90% 无效计算
            long elapsed = (System.nanoTime() - startTime) / 1_000_000;
            return buildResponse(request.getRequestId(), "PASS", 0,
                    List.of(), 0, false, elapsed, ctx.getTraceId(), false, null);
        }

        if (preprocessResult == Preprocessor.PreprocessResult.DUPLICATE) {
            // 幂等命中：同一 transaction_id + scene 的重复请求直接返回，避免重复风控
            long elapsed = (System.nanoTime() - startTime) / 1_000_000;
            return buildResponse(request.getRequestId(), "PASS", 0,
                    List.of(), 0, false, elapsed, ctx.getTraceId(), false, "Duplicate request");
        }

        // ========== 降级检查：熔断状态下直接放行 ==========
        // 极端情况（依赖服务全部不可用）返回放行，避免风控故障阻塞全部交易，同时触发 P0 告警
        if (degradationManager.isPassThroughMode()) {
            log.error("Pass-through mode activated! All services may be unavailable. P0 alert needed.");
            long elapsed = (System.nanoTime() - startTime) / 1_000_000;
            return buildResponse(request.getRequestId(), "PASS", 0,
                    List.of(), 0, false, elapsed, ctx.getTraceId(),
                    true, "Pass-through mode: all services unavailable");
        }

        // ========== 第二阶段：特征编排 ==========
        // 批量获取实时特征（Redis）+ 离线特征（HBase），组装 FeatureContext
        // 同一请求内多个规则依赖相同特征时，特征只查询一次
        FeatureContext features = featureService.assemble(ctx);

        // ========== 第三阶段：决策编排 ==========
        // 并行调用规则引擎和模型服务，规则先行 + 模型补充 + 加权决策
        RiskDecision decision;
        try {
            decision = decisionOrchestrator.orchestrate(ctx, features);
            degradationManager.recordSuccess();
        } catch (Exception e) {
            // 决策编排异常：记录错误并降级放行，避免风控故障阻塞交易
            log.error("Decision orchestration failed: {}", e.getMessage(), e);
            degradationManager.recordError();
            decision = RiskDecision.builder()
                    .action("PASS")
                    .riskScore(0)
                    .hitRules(List.of())
                    .modelScore(0)
                    .modelUsed(false)
                    .reason("Decision orchestration failed: " + e.getMessage())
                    .degraded(true)
                    .degradationReason("Orchestration error")
                    .build();
        }

        // ========== 第四阶段：后处理（处置执行 + 事件沉淀 + 链路追踪） ==========
        long elapsed = (System.nanoTime() - startTime) / 1_000_000;
        postprocessor.process(ctx, decision, elapsed);

        // 标记幂等完成：缓存决策结果，后续重复请求直接返回
        preprocessor.markCompleted(ctx, decision.getAction());

        // ========== 构造响应 ==========
        return buildResponse(request.getRequestId(),
                decision.getAction(),
                decision.getRiskScore(),
                toHitRules(decision),
                decision.getModelScore(),
                decision.isModelUsed(),
                elapsed,
                ctx.getTraceId(),
                decision.isDegraded(),
                decision.getDegradationReason());
    }

    /**
     * 构造响应
     */
    private TradeResponse buildResponse(String requestId, String decision, double riskScore,
                                        List<TradeResponse.HitRule> hitRules, double modelScore,
                                        boolean modelUsed, long latencyMs, String traceId,
                                        boolean degraded, String degradationReason) {
        return TradeResponse.builder()
                .requestId(requestId)
                .decision(decision)
                .riskScore(riskScore)
                .hitRules(hitRules)
                .modelScore(modelScore)
                .modelUsed(modelUsed)
                .latencyMs(latencyMs)
                .traceId(traceId)
                .degraded(degraded)
                .degradationReason(degradationReason)
                .build();
    }

    /**
     * RiskDecision.HitRuleInfo → TradeResponse.HitRule
     */
    private List<TradeResponse.HitRule> toHitRules(RiskDecision decision) {
        if (decision.getHitRules() == null || decision.getHitRules().isEmpty()) {
            return List.of();
        }
        return decision.getHitRules().stream()
                .map(r -> TradeResponse.HitRule.builder()
                        .ruleId(r.getRuleId())
                        .ruleName(r.getRuleName())
                        .action(r.getAction())
                        .reason(r.getReason())
                        .build())
                .toList();
    }
}
