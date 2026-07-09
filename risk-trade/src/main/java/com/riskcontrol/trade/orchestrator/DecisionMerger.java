package com.riskcontrol.trade.orchestrator;

import com.riskcontrol.trade.config.TradeConfig;
import com.riskcontrol.trade.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 加权决策合并器
 * <p>
 * 综合规则结果和模型评分，按权重计算加权风险评分，与阈值比较输出最终决策。
 * <p>
 * 加权公式：riskScore = ruleScore * ruleWeight + modelScore * modelWeight
 * <ul>
 *   <li>加权分 > blockScore → BLOCK</li>
 *   <li>加权分 > reviewScore → REVIEW</li>
 *   <li>否则 → PASS</li>
 * </ul>
 * 规则命中 REVIEW 时规则分按 reviewScore 计算，确保规则结果有足够权重。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DecisionMerger {

    private final TradeConfig tradeConfig;

    /**
     * 合并规则结果和模型评分，输出最终决策
     *
     * @param ruleResult  规则执行结果
     * @param modelResult 模型预测结果
     * @return 风控最终决策
     */
    public RiskDecision merge(RuleResult ruleResult, ModelResult modelResult) {
        double ruleWeight = tradeConfig.getRuleWeight();    // 规则权重，默认 0.6
        double modelWeight = tradeConfig.getModelWeight();  // 模型权重，默认 0.4
        double blockScore = tradeConfig.getBlockScore();    // 拦截阈值，默认 95.0
        double reviewScore = tradeConfig.getReviewScore();  // 人审阈值，默认 80.0

        // 计算规则得分：命中 REVIEW 时给 reviewScore（80分），命中 BLOCK 已在编排器短路返回
        // 未命中任何规则时规则得分为 0，不影响加权评分
        double ruleScore = 0;
        if (ruleResult.hasReviewHit()) {
            ruleScore = reviewScore;
        }

        // 模型降级时：模型权重归零，规则权重提升为 1.0，退化为纯规则决策
        // 保证模型不可用时风控仍可正常运行，覆盖 80% 风险场景
        double effectiveModelWeight = modelResult.isDegraded() ? 0 : modelWeight;
        double effectiveRuleWeight = modelResult.isDegraded() ? 1.0 : ruleWeight;

        // 加权综合评分 = 规则得分 * 规则权重 + 模型得分 * 模型权重
        double riskScore = ruleScore * effectiveRuleWeight
                + modelResult.getScore() * effectiveModelWeight;

        boolean degraded = modelResult.isDegraded();
        String degradationReason = degraded ? modelResult.getDegradationReason() : null;

        // 按阈值判定决策，优先级：BLOCK > REVIEW > PASS
        // 加权分 >= blockScore（95）→ 拦截
        if (riskScore >= blockScore) {
            return RiskDecision.builder()
                    .action("BLOCK")
                    .riskScore(riskScore)
                    .hitRules(ruleResult.getHitRules())
                    .modelScore(modelResult.getScore())
                    .modelUsed(!degraded)
                    .reason("加权评分超过拦截阈值: " + String.format("%.1f >= %.1f", riskScore, blockScore))
                    .degraded(degraded)
                    .degradationReason(degradationReason)
                    .build();
        }

        // 加权分 >= reviewScore（80）或规则命中 REVIEW → 转人审
        // 规则命中 REVIEW 时即使加权分不足也触发人审，确保规则结果有足够权重
        if (riskScore >= reviewScore || ruleResult.hasReviewHit()) {
            String reason = ruleResult.hasReviewHit()
                    ? "规则命中人审"
                    : "加权评分超过人审阈值: " + String.format("%.1f >= %.1f", riskScore, reviewScore);
            return RiskDecision.builder()
                    .action("REVIEW")
                    .riskScore(riskScore)
                    .hitRules(ruleResult.getHitRules())
                    .modelScore(modelResult.getScore())
                    .modelUsed(!degraded)
                    .reason(reason)
                    .degraded(degraded)
                    .degradationReason(degradationReason)
                    .build();
        }

        // 未触发任何阈值 → 放行
        return RiskDecision.builder()
                .action("PASS")
                .riskScore(riskScore)
                .hitRules(ruleResult.getHitRules())
                .modelScore(modelResult.getScore())
                .modelUsed(!degraded)
                .reason("未触发风险")
                .degraded(degraded)
                .degradationReason(degradationReason)
                .build();
    }
}
