package com.riskcontrol.ruleengine.repository;

import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Entity
@Table(name = "rule_definition")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleDefinitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", unique = true, nullable = false)
    private String ruleId;

    @Column(name = "rule_name", nullable = false)
    private String ruleName;

    @Enumerated(EnumType.STRING)
    @Column(name = "scene", nullable = false)
    private RuleScene scene;

    @Column(name = "description")
    private String description;

    @Column(name = "priority")
    private int priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private RuleStatus status;

    @Column(name = "expression", nullable = false, columnDefinition = "TEXT")
    private String expression;

    @Column(name = "features", columnDefinition = "TEXT")
    private String features;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false)
    private com.riskcontrol.ruleengine.model.ActionType actionType;

    @Column(name = "action_detail")
    private String actionDetail;

    @Column(name = "action_expire_hours")
    private int actionExpireHours;

    @Column(name = "gray_percent")
    private int grayPercent;

    @Column(name = "rule_set_id")
    private String ruleSetId;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "current_version")
    private int currentVersion;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public List<String> getFeatureList() {
        if (features == null || features.isBlank()) return List.of();
        return Arrays.stream(features.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
