package com.riskcontrol.ruleengine.repository;

import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.model.RuleStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "rule_version")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false)
    private String ruleId;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "rule_name", nullable = false)
    private String ruleName;

    @Column(name = "expression", nullable = false, columnDefinition = "TEXT")
    private String expression;

    @Column(name = "features", columnDefinition = "TEXT")
    private String features;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false)
    private ActionType actionType;

    @Column(name = "action_detail")
    private String actionDetail;

    @Column(name = "priority")
    private int priority;

    @Column(name = "gray_percent")
    private int grayPercent;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private RuleStatus status;

    @Column(name = "change_description")
    private String changeDescription;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
