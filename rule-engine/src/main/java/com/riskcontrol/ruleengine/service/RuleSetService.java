package com.riskcontrol.ruleengine.service;

import com.riskcontrol.ruleengine.dag.DecisionTree;
import com.riskcontrol.ruleengine.hotreload.HotReloadManager;
import com.riskcontrol.ruleengine.model.*;
import com.riskcontrol.ruleengine.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RuleSetService {

    private final RuleSetRepository ruleSetRepository;
    private final RuleRepository ruleRepository;
    private final HotReloadManager hotReloadManager;

    @Transactional
    public RuleSet createRuleSet(RuleSet ruleSet, String operator) {
        if (ruleSetRepository.existsByRuleSetId(ruleSet.getRuleSetId())) {
            throw new IllegalArgumentException("Rule Set ID already exists: " + ruleSet.getRuleSetId());
        }

        ruleSet.setStatus(RuleSetStatus.DRAFT);
        ruleSet.setCreatedBy(operator);
        ruleSet.setUpdatedBy(operator);
        ruleSet.setCreatedAt(LocalDateTime.now());
        ruleSet.setUpdatedAt(LocalDateTime.now());

        RuleSetEntity entity = toEntity(ruleSet);
        entity = ruleSetRepository.save(entity);

        log.info("Rule set created: {} by {}", ruleSet.getRuleSetId(), operator);
        return toModel(entity);
    }

    @Transactional
    public RuleSet updateRuleSet(String ruleSetId, RuleSet update, String operator) {
        RuleSetEntity entity = ruleSetRepository.findByRuleSetId(ruleSetId)
                .orElseThrow(() -> new IllegalArgumentException("Rule set not found: " + ruleSetId));

        entity.setRuleSetName(update.getRuleSetName());
        entity.setDescription(update.getDescription());
        entity.setRoutingFeature(update.getRoutingFeature());
        entity.setRoutingValue(update.getRoutingValue());
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(LocalDateTime.now());

        entity = ruleSetRepository.save(entity);

        reloadDecisionTree();

        log.info("Rule set updated: {} by {}", ruleSetId, operator);
        return toModel(entity);
    }

    @Transactional
    public void deleteRuleSet(String ruleSetId, String operator) {
        RuleSetEntity entity = ruleSetRepository.findByRuleSetId(ruleSetId)
                .orElseThrow(() -> new IllegalArgumentException("Rule set not found: " + ruleSetId));

        entity.setStatus(RuleSetStatus.DISABLED);
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(LocalDateTime.now());
        ruleSetRepository.save(entity);

        reloadDecisionTree();

        log.info("Rule set disabled: {} by {}", ruleSetId, operator);
    }

    @Transactional
    public void activateRuleSet(String ruleSetId, String operator) {
        RuleSetEntity entity = ruleSetRepository.findByRuleSetId(ruleSetId)
                .orElseThrow(() -> new IllegalArgumentException("Rule set not found: " + ruleSetId));

        entity.setStatus(RuleSetStatus.ACTIVE);
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(LocalDateTime.now());
        ruleSetRepository.save(entity);

        reloadDecisionTree();

        log.info("Rule set activated: {} by {}", ruleSetId, operator);
    }

    public List<RuleSet> listRuleSets() {
        return ruleSetRepository.findAll().stream()
                .map(this::toModel)
                .collect(Collectors.toList());
    }

    public List<RuleSet> listByScene(RuleScene scene) {
        return ruleSetRepository.findByScene(scene).stream()
                .map(this::toModel)
                .collect(Collectors.toList());
    }

    public RuleSet getRuleSet(String ruleSetId) {
        RuleSetEntity entity = ruleSetRepository.findByRuleSetId(ruleSetId)
                .orElseThrow(() -> new IllegalArgumentException("Rule set not found: " + ruleSetId));
        return toModel(entity);
    }

    public List<RuleDefinition> getRulesInSet(String ruleSetId) {
        if (!ruleSetRepository.existsByRuleSetId(ruleSetId)) {
            throw new IllegalArgumentException("Rule set not found: " + ruleSetId);
        }
        return ruleRepository.findByRuleSetId(ruleSetId).stream()
                .map(this::toRuleModel)
                .collect(Collectors.toList());
    }

    @Transactional
    public void assignRule(String ruleSetId, String ruleId, String operator) {
        RuleSetEntity ruleSetEntity = ruleSetRepository.findByRuleSetId(ruleSetId)
                .orElseThrow(() -> new IllegalArgumentException("Rule set not found: " + ruleSetId));

        RuleDefinitionEntity ruleEntity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));

        if (ruleEntity.getScene() != ruleSetEntity.getScene()) {
            throw new IllegalArgumentException(
                    "Scene mismatch: rule scene=" + ruleEntity.getScene()
                            + ", rule set scene=" + ruleSetEntity.getScene());
        }

        ruleEntity.setRuleSetId(ruleSetId);
        ruleEntity.setUpdatedBy(operator);
        ruleEntity.setUpdatedAt(LocalDateTime.now());
        ruleRepository.save(ruleEntity);

        reloadDecisionTree();

        log.info("Rule {} assigned to rule set {} by {}", ruleId, ruleSetId, operator);
    }

    @Transactional
    public void removeRule(String ruleSetId, String ruleId, String operator) {
        RuleDefinitionEntity ruleEntity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));

        if (!ruleSetId.equals(ruleEntity.getRuleSetId())) {
            throw new IllegalArgumentException(
                    "Rule " + ruleId + " is not in rule set " + ruleSetId);
        }

        ruleEntity.setRuleSetId(null);
        ruleEntity.setUpdatedBy(operator);
        ruleEntity.setUpdatedAt(LocalDateTime.now());
        ruleRepository.save(ruleEntity);

        reloadDecisionTree();

        log.info("Rule {} removed from rule set {} by {}", ruleId, ruleSetId, operator);
    }

    private void reloadDecisionTree() {
        List<RuleDefinitionEntity> activeRules = ruleRepository.findByStatus(RuleStatus.ACTIVE);
        java.util.Map<RuleScene, List<RuleDefinition>> rulesByScene = activeRules.stream()
                .map(this::toRuleModel)
                .collect(Collectors.groupingBy(RuleDefinition::getScene));

        List<RuleSetEntity> activeRuleSets = ruleSetRepository.findByStatus(RuleSetStatus.ACTIVE);
        java.util.Map<RuleScene, List<RuleSet>> ruleSetsByScene = activeRuleSets.stream()
                .map(this::toModel)
                .collect(Collectors.groupingBy(RuleSet::getScene));

        hotReloadManager.reloadAll(rulesByScene, ruleSetsByScene);
    }

    private RuleSet toModel(RuleSetEntity entity) {
        return RuleSet.builder()
                .id(entity.getId())
                .ruleSetId(entity.getRuleSetId())
                .ruleSetName(entity.getRuleSetName())
                .scene(entity.getScene())
                .description(entity.getDescription())
                .routingFeature(entity.getRoutingFeature())
                .routingValue(entity.getRoutingValue())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private RuleSetEntity toEntity(RuleSet model) {
        return RuleSetEntity.builder()
                .ruleSetId(model.getRuleSetId())
                .ruleSetName(model.getRuleSetName())
                .scene(model.getScene())
                .description(model.getDescription())
                .routingFeature(model.getRoutingFeature())
                .routingValue(model.getRoutingValue())
                .status(model.getStatus())
                .createdBy(model.getCreatedBy())
                .updatedBy(model.getUpdatedBy())
                .createdAt(model.getCreatedAt())
                .updatedAt(model.getUpdatedAt())
                .build();
    }

    private RuleDefinition toRuleModel(RuleDefinitionEntity entity) {
        return RuleDefinition.builder()
                .id(entity.getId())
                .ruleId(entity.getRuleId())
                .ruleName(entity.getRuleName())
                .scene(entity.getScene())
                .description(entity.getDescription())
                .priority(entity.getPriority())
                .status(entity.getStatus())
                .expression(entity.getExpression())
                .features(entity.getFeatureList())
                .actionType(entity.getActionType())
                .actionDetail(entity.getActionDetail())
                .actionExpireHours(entity.getActionExpireHours())
                .grayPercent(entity.getGrayPercent())
                .ruleSetId(entity.getRuleSetId())
                .startTime(entity.getStartTime())
                .endTime(entity.getEndTime())
                .currentVersion(entity.getCurrentVersion())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
