package com.riskcontrol.ruleengine.repository;

import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleSetStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "rule_set")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleSetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_set_id", unique = true, nullable = false)
    private String ruleSetId;

    @Column(name = "rule_set_name", nullable = false)
    private String ruleSetName;

    @Enumerated(EnumType.STRING)
    @Column(name = "scene", nullable = false)
    private RuleScene scene;

    @Column(name = "description")
    private String description;

    @Column(name = "routing_feature")
    private String routingFeature;

    @Column(name = "routing_value")
    private String routingValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private RuleSetStatus status;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
