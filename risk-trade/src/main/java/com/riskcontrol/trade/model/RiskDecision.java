package com.riskcontrol.trade.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 风控最终决策结果
 * <p>
 * 由决策编排引擎综合规则结果和模型评分后输出。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskDecision {

    /** 决策动作：PASS/BLOCK/REVIEW */
    private String action;

    /** 综合风险评分 0-100 */
    private double riskScore;

    /** 命中的规则列表 */
    private List<RuleResult.HitRuleInfo> hitRules;

    /** 模型评分 */
    private double modelScore;

    /** 是否使用了模型 */
    private boolean modelUsed;

    /** 决策原因 */
    private String reason;

    /** 是否降级 */
    private boolean degraded;

    /** 降级原因 */
    private String degradationReason;

    public static RiskDecision block(List<RuleResult.HitRuleInfo> hitRules, String reason) {
        return RiskDecision.builder()
                .action("BLOCK")
                .riskScore(100.0)
                .hitRules(hitRules)
                .modelScore(0)
                .modelUsed(false)
                .reason(reason)
                .build();
    }

    public static RiskDecision review(List<RuleResult.HitRuleInfo> hitRules, double riskScore,
                                      double modelScore, boolean modelUsed, String reason) {
        return RiskDecision.builder()
                .action("REVIEW")
                .riskScore(riskScore)
                .hitRules(hitRules)
                .modelScore(modelScore)
                .modelUsed(modelUsed)
                .reason(reason)
                .build();
    }

    public static RiskDecision pass(List<RuleResult.HitRuleInfo> hitRules, double riskScore,
                                    double modelScore, boolean modelUsed) {
        return RiskDecision.builder()
                .action("PASS")
                .riskScore(riskScore)
                .hitRules(hitRules)
                .modelScore(modelScore)
                .modelUsed(modelUsed)
                .reason("No risk triggered")
                .build();
    }
}
