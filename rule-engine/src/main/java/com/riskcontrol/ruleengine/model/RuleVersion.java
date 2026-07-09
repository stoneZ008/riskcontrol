package com.riskcontrol.ruleengine.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleVersion {

    private Long id;
    private String ruleId;
    private int version;
    private String ruleName;
    private String expression;
    private String features;
    private ActionType actionType;
    private String actionDetail;
    private int priority;
    private int grayPercent;
    private RuleStatus status;
    private String changeDescription;
    private String createdBy;
    private LocalDateTime createdAt;
}
