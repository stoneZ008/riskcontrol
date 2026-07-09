package com.riskcontrol.trade.pipeline;

import com.riskcontrol.trade.model.ActionRequest;
import com.riskcontrol.trade.model.RiskDecision;
import com.riskcontrol.trade.model.TradeContext;
import com.riskcontrol.trade.service.ActionServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 后处理器
 * <p>
 * 管道最后阶段，负责：
 * <ol>
 *   <li>处置执行：根据决策结果调用 action-service 执行拦截/放行/人审</li>
 *   <li>事件沉淀：将风险事件异步写入 Kafka（当前仅日志，后续对接 Kafka）</li>
 *   <li>链路追踪：记录决策全链路耗时和结果</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Postprocessor {

    private final ActionServiceClient actionServiceClient;

    /**
     * 执行后处理
     *
     * @param ctx      交易上下文
     * @param decision 风控决策
     * @param latencyMs 总耗时
     */
    public void process(TradeContext ctx, RiskDecision decision, long latencyMs) {
        // 1. 处置执行
        List<String> hitRuleIds = decision.getHitRules() != null
                ? decision.getHitRules().stream().map(r -> r.getRuleId()).toList()
                : List.of();

        ActionRequest actionRequest = ActionRequest.builder()
                .transactionId(ctx.getTransactionId())
                .action(decision.getAction())
                .reason(decision.getReason())
                .riskScore(decision.getRiskScore())
                .hitRuleIds(hitRuleIds)
                .build();

        actionServiceClient.execute(actionRequest);

        // 2. 事件沉淀（后续对接 Kafka）
        logRiskEvent(ctx, decision, latencyMs);

        // 3. 链路追踪
        log.info("Risk decision completed: transactionId={}, decision={}, riskScore={}, latency={}ms, " +
                        "modelUsed={}, degraded={}, traceId={}",
                ctx.getTransactionId(),
                decision.getAction(),
                String.format("%.1f", decision.getRiskScore()),
                latencyMs,
                decision.isModelUsed(),
                decision.isDegraded(),
                ctx.getTraceId());
    }

    /**
     * 记录风险事件（后续替换为 Kafka 发送）
     */
    private void logRiskEvent(TradeContext ctx, RiskDecision decision, long latencyMs) {
        // TODO: 后续替换为 Kafka producer 发送风险事件
        log.info("Risk event: transactionId={}, tradeType={}, userId={}, amount={}, " +
                        "decision={}, riskScore={}, latency={}ms",
                ctx.getTransactionId(),
                ctx.getTradeType(),
                ctx.getUserId(),
                ctx.getAmount(),
                decision.getAction(),
                String.format("%.1f", decision.getRiskScore()),
                latencyMs);
    }
}
