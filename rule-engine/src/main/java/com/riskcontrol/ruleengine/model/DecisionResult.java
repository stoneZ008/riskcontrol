package com.riskcontrol.ruleengine.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecisionResult {

    private ActionType action;
    private double riskScore;
    private List<RuleHitResult> hitResults;
    private long totalExecutionTimeMs;
    private boolean degraded;
    private String degradationReason;
    private String traceId;

    public static DecisionResult pass(List<RuleHitResult> results, long executionTime) {
        return DecisionResult.builder()
                .action(ActionType.PASS)
                .riskScore(0)
                .hitResults(results)
                .totalExecutionTimeMs(executionTime)
                .build();
    }

    public static DecisionResult block(List<RuleHitResult> results, long executionTime) {
        return DecisionResult.builder()
                .action(ActionType.BLOCK)
                .riskScore(100)
                .hitResults(results)
                .totalExecutionTimeMs(executionTime)
                .build();
    }

    public static DecisionResult review(List<RuleHitResult> results, long executionTime) {
        return DecisionResult.builder()
                .action(ActionType.REVIEW)
                .riskScore(50)
                .hitResults(results)
                .totalExecutionTimeMs(executionTime)
                .build();
    }

    public static DecisionResult limit(List<RuleHitResult> results, long executionTime) {
        return DecisionResult.builder()
                .action(ActionType.LIMIT)
                .riskScore(75)
                .hitResults(results)
                .totalExecutionTimeMs(executionTime)
                .build();
    }

    public static DecisionResult degraded(String reason) {
        return DecisionResult.builder()
                .action(ActionType.PASS)
                .degraded(true)
                .degradationReason(reason)
                .hitResults(new ArrayList<>())
                .build();
    }

    public List<String> getHitRuleIds() {
        if (hitResults == null) return List.of();
        return hitResults.stream()
                .filter(RuleHitResult::isHit)
                .map(RuleHitResult::getRuleId)
                .toList();
    }
}
