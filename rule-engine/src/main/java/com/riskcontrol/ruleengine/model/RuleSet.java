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
public class RuleSet {

    private Long id;
    private String ruleSetId;
    private String ruleSetName;
    private RuleScene scene;
    private String description;
    private String routingFeature;
    private String routingValue;
    private RuleSetStatus status;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<RuleDefinition> rules;

    public boolean isActive() {
        return status == RuleSetStatus.ACTIVE;
    }
}
