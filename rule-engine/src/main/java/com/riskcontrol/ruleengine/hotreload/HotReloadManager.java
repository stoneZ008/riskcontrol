package com.riskcontrol.ruleengine.hotreload;

import com.riskcontrol.ruleengine.compiler.RuleCompiler;
import com.riskcontrol.ruleengine.dag.DecisionTree;
import com.riskcontrol.ruleengine.model.RuleDefinition;
import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleSet;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class HotReloadManager {

    private final RuleCompiler ruleCompiler;
    private final ConfigCenterInterface configCenter;
    private final ApplicationEventPublisher eventPublisher;

    private final AtomicReference<Map<RuleScene, List<RuleDefinition>>> activeRulesRef = new AtomicReference<>(new HashMap<>());
    private final AtomicReference<Map<RuleScene, List<RuleSet>>> activeRuleSetsRef = new AtomicReference<>(new HashMap<>());
    private final DecisionTree decisionTree = new DecisionTree();

    @PostConstruct
    public void init() {
        configCenter.subscribe(this::handleRuleChange);
        log.info("HotReloadManager initialized with config center: {}", configCenter.getName());
    }

    /**
     * 全量重载 - 兼容重载，无规则集时仅重载规则。
     */
    public void reloadAll(Map<RuleScene, List<RuleDefinition>> rulesByScene) {
        reloadAll(rulesByScene, Collections.emptyMap());
    }

    /**
     * 全量重载 - 从 DB 加载所有 ACTIVE 规则与规则集，重建决策树并预编译所有规则。
     * 用于应用启动初始化和兜底场景。
     */
    public void reloadAll(Map<RuleScene, List<RuleDefinition>> rulesByScene,
                          Map<RuleScene, List<RuleSet>> ruleSetsByScene) {
        Map<RuleScene, List<RuleDefinition>> rulesSnapshot = deepCopy(rulesByScene);
        Map<RuleScene, List<RuleSet>> ruleSetsSnapshot = deepCopyRuleSets(ruleSetsByScene);
        activeRulesRef.set(rulesSnapshot);
        activeRuleSetsRef.set(ruleSetsSnapshot);

        decisionTree.build(rulesSnapshot, ruleSetsSnapshot);

        Set<String> activeRuleIds = new HashSet<>();
        for (List<RuleDefinition> rules : rulesSnapshot.values()) {
            for (RuleDefinition rule : rules) {
                activeRuleIds.add(rule.getRuleId());
                try {
                    ruleCompiler.compile(rule);
                } catch (Exception e) {
                    log.error("Failed to compile rule on reload: {}", rule.getRuleId(), e);
                }
            }
        }
        decisionTree.cleanStaleHitRates(activeRuleIds);

        log.info("All rules reloaded, decision tree built with {} total rules, {} rule sets",
                decisionTree.getTotalRuleCount(), countRuleSets(ruleSetsSnapshot));
    }

    /**
     * 增量更新单条规则 - 更新内存快照中的单条规则，仅编译该规则，然后重建决策树。
     * 避免全量 DB 查询和全量编译，适用于规则更新/发布/回滚场景。
     */
    public void upsertRule(RuleDefinition rule) {
        if (!rule.isActive()) {
            log.warn("Upsert skipped, rule not active: {}", rule.getRuleId());
            return;
        }

        // CAS 循环：原子更新内存快照
        while (true) {
            Map<RuleScene, List<RuleDefinition>> current = activeRulesRef.get();
            Map<RuleScene, List<RuleDefinition>> updated = deepCopy(current);

            List<RuleDefinition> sceneRules = updated.computeIfAbsent(
                    rule.getScene(), k -> new ArrayList<>());

            // 移除同 ruleId 的旧版本（可能在不同 scene 下）
            for (Map.Entry<RuleScene, List<RuleDefinition>> entry : updated.entrySet()) {
                entry.getValue().removeIf(r -> r.getRuleId().equals(rule.getRuleId()));
            }

            // 确保规则在正确的 scene 下
            if (!sceneRules.contains(rule)) {
                sceneRules = updated.get(rule.getScene());
                sceneRules.add(rule);
            }

            if (activeRulesRef.compareAndSet(current, updated)) {
                break;
            }
        }

        // 编译单条规则
        try {
            ruleCompiler.compile(rule);
        } catch (Exception e) {
            log.error("Failed to compile rule on upsert: {}", rule.getRuleId(), e);
        }

        // 重建决策树（内存操作，开销低）
        decisionTree.build(activeRulesRef.get(), activeRuleSetsRef.get());

        log.info("Rule upserted: {} v{}", rule.getRuleId(), rule.getCurrentVersion());
    }

    /**
     * 增量移除单条规则 - 从内存快照中移除规则，重建决策树。
     * 适用于规则下线/删除场景。
     */
    public void removeRule(String ruleId, RuleScene scene) {
        while (true) {
            Map<RuleScene, List<RuleDefinition>> current = activeRulesRef.get();
            Map<RuleScene, List<RuleDefinition>> updated = deepCopy(current);

            List<RuleDefinition> sceneRules = updated.get(scene);
            if (sceneRules != null) {
                sceneRules.removeIf(r -> r.getRuleId().equals(ruleId));
            }

            if (activeRulesRef.compareAndSet(current, updated)) {
                break;
            }
        }

        decisionTree.build(activeRulesRef.get(), activeRuleSetsRef.get());

        log.info("Rule removed from memory: {}", ruleId);
    }

    private void handleRuleChange(RuleChangeEvent event) {
        log.info("Handling rule change: {} {} (v{} -> v{})",
                event.getRuleId(), event.getChangeType(), event.getFromVersion(), event.getToVersion());

        // 淘汰旧版本的编译缓存，避免命中过期表达式
        if (event.getFromVersion() > 0) {
            ruleCompiler.evict(event.getRuleId(), event.getFromVersion());
        }

        eventPublisher.publishEvent(event);
    }

    public DecisionTree getDecisionTree() {
        return decisionTree;
    }

    public Map<RuleScene, List<RuleDefinition>> getActiveRules() {
        return Collections.unmodifiableMap(activeRulesRef.get());
    }

    public Map<RuleScene, List<RuleSet>> getActiveRuleSets() {
        return Collections.unmodifiableMap(activeRuleSetsRef.get());
    }

    private Map<RuleScene, List<RuleDefinition>> deepCopy(Map<RuleScene, List<RuleDefinition>> original) {
        Map<RuleScene, List<RuleDefinition>> copy = new HashMap<>();
        for (Map.Entry<RuleScene, List<RuleDefinition>> entry : original.entrySet()) {
            copy.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }
        return copy;
    }

    private Map<RuleScene, List<RuleSet>> deepCopyRuleSets(Map<RuleScene, List<RuleSet>> original) {
        Map<RuleScene, List<RuleSet>> copy = new HashMap<>();
        for (Map.Entry<RuleScene, List<RuleSet>> entry : original.entrySet()) {
            copy.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }
        return copy;
    }

    private int countRuleSets(Map<RuleScene, List<RuleSet>> ruleSetsByScene) {
        return ruleSetsByScene.values().stream()
                .mapToInt(List::size)
                .sum();
    }
}
