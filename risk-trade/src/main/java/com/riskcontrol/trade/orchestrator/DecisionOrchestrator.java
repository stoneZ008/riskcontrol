package com.riskcontrol.trade.orchestrator;

import com.riskcontrol.trade.config.TradeConfig;
import com.riskcontrol.trade.model.*;
import com.riskcontrol.trade.service.RuleEngineClient;
import com.riskcontrol.trade.service.ModelServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.*;

/**
 * 决策编排引擎
 * <p>
 * risk-trade 的核心组件，负责协调规则引擎和模型服务，
 * 采用「规则先行 + 模型补充 + 加权决策」策略：
 * <ol>
 *   <li>规则和模型通过 CompletableFuture 并行执行</li>
 *   <li>规则命中 BLOCK 时立即返回，不等模型（规则短路）</li>
 *   <li>规则未拦截时合并模型评分，加权决策</li>
 *   <li>模型超时或异常时降级为纯规则决策</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DecisionOrchestrator {

    private final RuleEngineClient ruleEngineClient;
    private final ModelServiceClient modelServiceClient;
    private final DecisionMerger decisionMerger;
    private final TradeConfig tradeConfig;

    @Qualifier("ruleExecutor")
    private final ExecutorService ruleExecutor;

    @Qualifier("modelExecutor")
    private final ExecutorService modelExecutor;

    /**
     * 执行风控决策
     * <p>
     * 规则同步执行（快，<3ms），模型异步调用（慢，10-50ms），两者并行。
     *
     * @param ctx      交易上下文
     * @param features 特征上下文
     * @return 风控最终决策
     */
    public RiskDecision orchestrate(TradeContext ctx, FeatureContext features) {

        // ========== 第一阶段：规则执行 + 模型异步调用并行 ==========
        // 规则执行快（<3ms），提交到 ruleExecutor 线程池同步等待
        CompletableFuture<RuleResult> ruleFuture =
                CompletableFuture.supplyAsync(() ->
                        ruleEngineClient.execute(ctx.getScene(), features), ruleExecutor);

        // 模型调用慢（10-50ms），提交到 modelExecutor 线程池与规则并行执行
        // 设置 orTimeout 防止模型超时阻塞决策，超时后 exceptionally 降级为纯规则结果
        CompletableFuture<ModelResult> modelFuture =
                CompletableFuture.supplyAsync(() ->
                        modelServiceClient.predict(ctx.getScene(), features), modelExecutor)
                        .orTimeout(tradeConfig.getModelTimeoutMs(), TimeUnit.MILLISECONDS)
                        .exceptionally(ex -> {
                            log.warn("Model service timeout or error, degrading to pure rule decision: {}",
                                    ex.getMessage());
                            return ModelResult.degraded();
                        });

        // ========== 第二阶段：规则结果快检 ==========
        // 等待规则执行完成（通常 <3ms，模型此时可能仍在执行）
        RuleResult ruleResult = ruleFuture.join();

        // 规则短路：命中 BLOCK 类规则立即返回，不等模型结果
        // 平均减少 40ms 响应时间，同时取消模型 future 避免资源浪费
        if (ruleResult.hasBlockHit()) {
            log.info("Rule BLOCK hit, short-circuit: transactionId={}, rules={}",
                    ctx.getTransactionId(), ruleResult.getHitRules());
            modelFuture.cancel(true);
            return RiskDecision.block(ruleResult.getHitRules(),
                    "规则拦截: " + ruleResult.getBlockReason());
        }

        // ========== 第三阶段：合并模型结果 ==========
        // 规则未拦截，等待模型结果（此时模型可能已完成或已降级）
        ModelResult modelResult = modelFuture.join();

        // 加权决策：规则权重 0.6 + 模型权重 0.4，综合评分超阈值触发人审或拦截
        return decisionMerger.merge(ruleResult, modelResult);
    }
}
