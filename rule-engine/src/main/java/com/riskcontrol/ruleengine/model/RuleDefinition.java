package com.riskcontrol.ruleengine.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleDefinition {

    private Long id;
    private String ruleId;
    private String ruleName;
    private RuleScene scene;
    private String description;
    private int priority;
    private RuleStatus status;
    private String expression;
    private List<String> features;
    private ActionType actionType;
    private String actionDetail;
    private int actionExpireHours;
    private int grayPercent;
    private String ruleSetId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private int currentVersion;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public boolean isActive() {
        return status == RuleStatus.ACTIVE;
    }

    public boolean shouldExecute(int grayRoll) {
        if (!isActive()) return false;
        if (grayPercent >= 100) return true;
        return grayRoll < grayPercent;
    }
}
