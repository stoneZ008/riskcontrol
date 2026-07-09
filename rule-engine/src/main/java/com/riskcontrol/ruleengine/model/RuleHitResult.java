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
public class RuleHitResult {

    private String ruleId;
    private boolean hit;
    private ActionType action;
    private String reason;
    private String errorMessage;
    private long executionTimeMs;

    public static RuleHitResult hit(String ruleId, ActionType action, String reason) {
        return RuleHitResult.builder()
                .ruleId(ruleId)
                .hit(true)
                .action(action)
                .reason(reason)
                .build();
    }

    public static RuleHitResult miss(String ruleId) {
        return RuleHitResult.builder()
                .ruleId(ruleId)
                .hit(false)
                .build();
    }

    public static RuleHitResult error(String ruleId, String errorMessage) {
        return RuleHitResult.builder()
                .ruleId(ruleId)
                .hit(false)
                .errorMessage(errorMessage)
                .build();
    }

    public boolean isBlock() {
        return hit && action == ActionType.BLOCK;
    }

    public boolean isLimit() {
        return hit && action == ActionType.LIMIT;
    }

    public boolean isReview() {
        return hit && action == ActionType.REVIEW;
    }

    public static RuleHitResult merge(List<RuleHitResult> results) {
        List<RuleHitResult> hitResults = results.stream()
                .filter(RuleHitResult::isHit)
                .toList();

        if (hitResults.isEmpty()) {
            return RuleHitResult.builder().hit(false).build();
        }

        for (RuleHitResult r : hitResults) {
            if (r.isBlock()) return r;
        }
        for (RuleHitResult r : hitResults) {
            if (r.isLimit()) return r;
        }
        for (RuleHitResult r : hitResults) {
            if (r.isReview()) return r;
        }

        return hitResults.get(0);
    }

    public boolean isHit() {
        return hit;
    }
}
