package com.riskcontrol.trade.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 规则引擎执行结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleResult {

    /** 决策动作：PASS/REVIEW/BLOCK */
    private String action;

    /** 风险评分 */
    private double riskScore;

    /** 命中的规则列表 */
    private List<HitRuleInfo> hitRules;

    /** 执行耗时（毫秒） */
    private long executionTimeMs;

    /** 是否降级 */
    private boolean degraded;

    /** 错误信息 */
    private String errorMessage;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HitRuleInfo {
        private String ruleId;
        private String ruleName;
        private String action;
        private String reason;
    }

    public boolean hasBlockHit() {
        if (hitRules == null) return false;
        return hitRules.stream().anyMatch(r -> "BLOCK".equals(r.action));
    }

    public boolean hasReviewHit() {
        if (hitRules == null) return false;
        return hitRules.stream().anyMatch(r -> "REVIEW".equals(r.action));
    }

    public String getBlockReason() {
        if (hitRules == null) return "";
        return hitRules.stream()
                .filter(r -> "BLOCK".equals(r.action))
                .map(HitRuleInfo::getReason)
                .findFirst()
                .orElse("");
    }

    public static RuleResult degraded(String reason) {
        return RuleResult.builder()
                .action("PASS")
                .riskScore(0)
                .hitRules(List.of())
                .degraded(true)
                .errorMessage(reason)
                .executionTimeMs(0)
                .build();
    }
}
