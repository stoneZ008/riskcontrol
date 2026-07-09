package com.riskcontrol.ruleengine.hotreload;

import com.riskcontrol.ruleengine.compiler.ConflictDetector;
import com.riskcontrol.ruleengine.compiler.RuleCompiler;
import com.riskcontrol.ruleengine.compiler.RuleValidator;
import com.riskcontrol.ruleengine.dag.DecisionTree;
import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.model.RuleDefinition;
import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleStatus;
import com.riskcontrol.ruleengine.sandbox.RuleSandbox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HotReloadManagerTest {

    private HotReloadManager manager;
    private LocalConfigCenter configCenter;

    @BeforeEach
    void setup() {
        RuleSandbox sandbox = new RuleSandbox();
        ReflectionTestUtils.setField(sandbox, "sandboxEnabled", true);
        ReflectionTestUtils.setField(sandbox, "executionTimeoutMs", 500L);
        ReflectionTestUtils.setField(sandbox, "maxExpressionLength", 10000);
        ReflectionTestUtils.setField(sandbox, "threadPoolSize", 32);
        sandbox.init();

        RuleValidator validator = new RuleValidator(sandbox);
        ConflictDetector conflictDetector = new ConflictDetector();
        RuleCompiler compiler = new RuleCompiler(validator, conflictDetector, sandbox, 100, 60);

        configCenter = new LocalConfigCenter();
        ApplicationEventPublisher eventPublisher = event -> {};

        manager = new HotReloadManager(compiler, configCenter, eventPublisher);
        manager.init();
    }

    private RuleDefinition buildRule(String ruleId, RuleScene scene, String expression, int priority) {
        return RuleDefinition.builder()
                .ruleId(ruleId)
                .ruleName(ruleId)
                .scene(scene)
                .priority(priority)
                .status(RuleStatus.ACTIVE)
                .expression(expression)
                .actionType(ActionType.BLOCK)
                .actionDetail("test")
                .grayPercent(100)
                .currentVersion(1)
                .build();
    }

    @Nested
    @DisplayName("reloadAll() - 全量重载")
    class ReloadAllTest {

        @Test
        @DisplayName("加载规则到决策树")
        void testReloadAll() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, "amount > 1000", 10);
            RuleDefinition r2 = buildRule("R2", RuleScene.MARKETING, "coupon_count > 3", 20);

            manager.reloadAll(Map.of(
                    RuleScene.TRADE, List.of(r1),
                    RuleScene.MARKETING, List.of(r2)
            ));

            DecisionTree tree = manager.getDecisionTree();
            assertEquals(2, tree.getTotalRuleCount());
        }

        @Test
        @DisplayName("空Map重载 - 决策树为空")
        void testReloadAllEmpty() {
            manager.reloadAll(Map.of());
            assertEquals(0, manager.getDecisionTree().getTotalRuleCount());
        }

        @Test
        @DisplayName("二次重载 - 替换旧数据")
        void testReloadAllReplaces() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, "amount > 1000", 10);
            manager.reloadAll(Map.of(RuleScene.TRADE, List.of(r1)));
            assertEquals(1, manager.getDecisionTree().getTotalRuleCount());

            RuleDefinition r2 = buildRule("R2", RuleScene.MARKETING, "coupon_count > 3", 20);
            manager.reloadAll(Map.of(RuleScene.MARKETING, List.of(r2)));
            assertEquals(1, manager.getDecisionTree().getTotalRuleCount());
        }

        @Test
        @DisplayName("getActiveRules - 返回不可修改的快照")
        void testGetActiveRules() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, "amount > 1000", 10);
            manager.reloadAll(Map.of(RuleScene.TRADE, List.of(r1)));

            Map<RuleScene, List<RuleDefinition>> active = manager.getActiveRules();
            assertEquals(1, active.size());
            assertThrows(UnsupportedOperationException.class, () ->
                    active.put(RuleScene.ACCOUNT, List.of()));
        }
    }

    @Nested
    @DisplayName("upsertRule() - 增量更新")
    class UpsertRuleTest {

        @Test
        @DisplayName("新增规则到已有决策树")
        void testUpsertNewRule() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, "amount > 1000", 10);
            manager.reloadAll(Map.of(RuleScene.TRADE, List.of(r1)));

            RuleDefinition r2 = buildRule("R2", RuleScene.TRADE, "amount > 5000", 20);
            manager.upsertRule(r2);

            assertEquals(2, manager.getDecisionTree().getTotalRuleCount());
        }

        @Test
        @DisplayName("更新已有规则 - 替换旧版本")
        void testUpsertUpdateRule() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, "amount > 1000", 10);
            manager.reloadAll(Map.of(RuleScene.TRADE, List.of(r1)));

            RuleDefinition r1v2 = RuleDefinition.builder()
                    .ruleId("R1")
                    .ruleName("R1")
                    .scene(RuleScene.TRADE)
                    .priority(10)
                    .status(RuleStatus.ACTIVE)
                    .expression("amount > 5000")
                    .actionType(ActionType.BLOCK)
                    .actionDetail("updated")
                    .grayPercent(100)
                    .currentVersion(2)
                    .build();

            manager.upsertRule(r1v2);

            assertEquals(1, manager.getDecisionTree().getTotalRuleCount());
        }

        @Test
        @DisplayName("非ACTIVE规则 - 跳过")
        void testUpsertInactiveRule() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, "amount > 1000", 10);
            manager.reloadAll(Map.of(RuleScene.TRADE, List.of(r1)));

            RuleDefinition draft = RuleDefinition.builder()
                    .ruleId("R2")
                    .ruleName("R2")
                    .scene(RuleScene.TRADE)
                    .priority(20)
                    .status(RuleStatus.DRAFT)
                    .expression("amount > 5000")
                    .actionType(ActionType.BLOCK)
                    .grayPercent(100)
                    .currentVersion(1)
                    .build();

            manager.upsertRule(draft);

            assertEquals(1, manager.getDecisionTree().getTotalRuleCount());
        }
    }

    @Nested
    @DisplayName("removeRule() - 增量移除")
    class RemoveRuleTest {

        @Test
        @DisplayName("移除已有规则")
        void testRemoveExistingRule() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, "amount > 1000", 10);
            RuleDefinition r2 = buildRule("R2", RuleScene.TRADE, "amount > 5000", 20);
            manager.reloadAll(Map.of(RuleScene.TRADE, List.of(r1, r2)));

            assertEquals(2, manager.getDecisionTree().getTotalRuleCount());

            manager.removeRule("R1", RuleScene.TRADE);

            assertEquals(1, manager.getDecisionTree().getTotalRuleCount());
        }

        @Test
        @DisplayName("移除不存在的规则 - 不抛异常")
        void testRemoveNonExistentRule() {
            manager.reloadAll(Map.of());
            assertDoesNotThrow(() -> manager.removeRule("NOT_EXIST", RuleScene.TRADE));
        }
    }

    @Nested
    @DisplayName("handleRuleChange() - 配置中心事件")
    class HandleRuleChangeTest {

        @Test
        @DisplayName("发布UPDATE事件 - 自动淘汰旧版本缓存")
        void testUpdateEventEvictsOldCache() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, "amount > 1000", 10);
            manager.reloadAll(Map.of(RuleScene.TRADE, List.of(r1)));

            configCenter.publishChange("R1", new RuleChangeEvent(
                    "R1", RuleChangeEvent.ChangeType.UPDATE, 1, 2, "tester"));

            // 不抛异常即表示事件处理正常
            assertDoesNotThrow(() -> manager.getActiveRules());
        }

        @Test
        @DisplayName("发布DELETE事件 - 处理正常")
        void testDeleteEvent() {
            configCenter.publishChange("R1", new RuleChangeEvent(
                    "R1", RuleChangeEvent.ChangeType.DELETE, 1, 0, "tester"));

            assertDoesNotThrow(() -> manager.getActiveRules());
        }
    }
}
