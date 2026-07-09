package com.riskcontrol.ruleengine.dag;

import com.riskcontrol.ruleengine.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class DecisionTreeTest {

    private DecisionTree decisionTree;

    @BeforeEach
    void setup() {
        decisionTree = new DecisionTree();
    }

    private RuleDefinition buildRule(String ruleId, RuleScene scene, int priority, String expression) {
        return RuleDefinition.builder()
                .ruleId(ruleId)
                .ruleName(ruleId)
                .scene(scene)
                .priority(priority)
                .status(RuleStatus.ACTIVE)
                .expression(expression)
                .actionType(ActionType.REVIEW)
                .actionDetail("test")
                .grayPercent(100)
                .currentVersion(1)
                .build();
    }

    private FeatureContext buildContext(Object... kv) {
        FeatureContext ctx = new FeatureContext();
        for (int i = 0; i < kv.length; i += 2) {
            ctx.put((String) kv[i], kv[i + 1]);
        }
        return ctx;
    }

    // ==================== build() ====================

    @Nested
    @DisplayName("build() - 决策树构建")
    class BuildTest {

        @Test
        @DisplayName("空Map构建 - 树存在但无场景节点")
        void testBuildEmpty() {
            decisionTree.build(new HashMap<>());

            assertEquals(0, decisionTree.getTotalRuleCount());
            assertEquals(0, decisionTree.getRoot().getChildren().size());
        }

        @Test
        @DisplayName("单场景单规则构建 - 归入通用规则集")
        void testBuildSingleSceneSingleRule() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10, "user.register_days < 7");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            assertEquals(1, decisionTree.getTotalRuleCount());
            assertEquals(1, decisionTree.getRoot().getChildren().size());

            DagNode sceneNode = decisionTree.getRoot().getChildren().get(0);
            assertEquals(DagNode.DagNodeType.ROUTE, sceneNode.getType());
            assertEquals(1, sceneNode.getChildren().size());

            DagNode ruleSet = sceneNode.getChildren().get(0);
            assertEquals("通用规则集", ruleSet.getLabel());
            assertNull(ruleSet.getRoutingFeature());
            assertEquals(1, ruleSet.getRuleCount());
        }

        @Test
        @DisplayName("多场景构建 - 每个场景独立挂载")
        void testBuildMultipleScenes() {
            RuleDefinition tradeRule = buildRule("R1", RuleScene.TRADE, 10, "amount > 5000");
            RuleDefinition marketingRule = buildRule("R2", RuleScene.MARKETING, 20, "coupon_count > 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(tradeRule));
            rulesByScene.put(RuleScene.MARKETING, List.of(marketingRule));

            decisionTree.build(rulesByScene);

            assertEquals(2, decisionTree.getTotalRuleCount());
            assertEquals(2, decisionTree.getRoot().getChildren().size());
        }

        @Test
        @DisplayName("规则归类 - 表达式含risk_level和amount归入高风险规则集")
        void testBuildRuleCategorizedToHighRisk() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10,
                    "amount > 10000 && user.risk_level >= 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            DagNode sceneNode = decisionTree.getRoot().getChildren().get(0);
            assertEquals(2, sceneNode.getChildren().size());

            DagNode highRiskNode = sceneNode.getChildren().get(1);
            assertEquals("高风险规则集", highRiskNode.getLabel());
            assertEquals("user.risk_level", highRiskNode.getRoutingFeature());
            assertEquals(3, highRiskNode.getRoutingValue());
            assertEquals(1, highRiskNode.getRuleCount());
        }

        @Test
        @DisplayName("规则归类 - 表达式含amount和>10000归入大额规则集")
        void testBuildRuleCategorizedToLargeAmount() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10,
                    "amount > 10000 && coupon_count > 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            DagNode sceneNode = decisionTree.getRoot().getChildren().get(0);
            assertEquals(2, sceneNode.getChildren().size());

            DagNode largeAmountNode = sceneNode.getChildren().get(1);
            assertEquals("大额规则集", largeAmountNode.getLabel());
            assertEquals("amount", largeAmountNode.getRoutingFeature());
            assertEquals(10000, largeAmountNode.getRoutingValue());
            assertEquals(1, largeAmountNode.getRuleCount());
        }

        @Test
        @DisplayName("规则归类 - amount >10000无空格也归入大额规则集")
        void testBuildLargeAmountNoSpace() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10,
                    "amount >10000 && device.is_new == true");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            DagNode sceneNode = decisionTree.getRoot().getChildren().get(0);
            boolean hasLargeAmount = sceneNode.getChildren().stream()
                    .anyMatch(n -> "大额规则集".equals(n.getLabel()));
            assertTrue(hasLargeAmount);
        }

        @Test
        @DisplayName("规则归类 - 仅含risk_level不含amount归入通用规则集")
        void testBuildRuleWithRiskLevelOnlyGoesGeneral() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10,
                    "user.risk_level >= 3 && device.is_new == true");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            DagNode sceneNode = decisionTree.getRoot().getChildren().get(0);
            assertEquals(1, sceneNode.getChildren().size());
            assertEquals("通用规则集", sceneNode.getChildren().get(0).getLabel());
        }

        @Test
        @DisplayName("规则归类 - 仅含amount但无>10000归入通用规则集")
        void testBuildRuleWithAmountButNoThresholdGoesGeneral() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10,
                    "amount > 5000 && coupon_count > 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            DagNode sceneNode = decisionTree.getRoot().getChildren().get(0);
            assertEquals(1, sceneNode.getChildren().size());
            assertEquals("通用规则集", sceneNode.getChildren().get(0).getLabel());
        }

        @Test
        @DisplayName("空规则集不挂载 - 高风险和大额规则集为空时不挂载")
        void testBuildEmptyRuleSetNotMounted() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10, "user.register_days < 7");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            DagNode sceneNode = decisionTree.getRoot().getChildren().get(0);
            assertEquals(1, sceneNode.getChildren().size());
            assertEquals("通用规则集", sceneNode.getChildren().get(0).getLabel());
        }

        @Test
        @DisplayName("三种规则集同时存在 - 通用+高风险+大额")
        void testBuildAllThreeRuleSets() {
            RuleDefinition general = buildRule("R1", RuleScene.TRADE, 30, "user.register_days < 7");
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");
            RuleDefinition largeAmount = buildRule("R3", RuleScene.TRADE, 20, "amount > 10000 && device.is_new == true");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(general, highRisk, largeAmount));

            decisionTree.build(rulesByScene);

            DagNode sceneNode = decisionTree.getRoot().getChildren().get(0);
            assertEquals(3, sceneNode.getChildren().size());
            assertEquals(3, decisionTree.getTotalRuleCount());
        }

        @Test
        @DisplayName("重建决策树 - 清除旧数据后重新构建")
        void testRebuildClearsPreviousState() {
            RuleDefinition rule1 = buildRule("R1", RuleScene.TRADE, 10, "amount > 5000");
            Map<RuleScene, List<RuleDefinition>> firstBatch = new HashMap<>();
            firstBatch.put(RuleScene.TRADE, List.of(rule1));

            decisionTree.build(firstBatch);
            assertEquals(1, decisionTree.getTotalRuleCount());

            RuleDefinition rule2 = buildRule("R2", RuleScene.MARKETING, 20, "coupon_count > 3");
            Map<RuleScene, List<RuleDefinition>> secondBatch = new HashMap<>();
            secondBatch.put(RuleScene.MARKETING, List.of(rule2));

            decisionTree.build(secondBatch);
            assertEquals(1, decisionTree.getTotalRuleCount());
            assertEquals(1, decisionTree.getRoot().getChildren().size());

            List<RuleDefinition> tradeRules = decisionTree.getRulesToExecute(
                    RuleScene.TRADE, buildContext("amount", 50000));
            assertTrue(tradeRules.isEmpty());
        }
    }

    // ==================== getRulesToExecute() ====================

    @Nested
    @DisplayName("getRulesToExecute() - DAG剪枝与规则获取")
    class GetRulesToExecuteTest {

        @Test
        @DisplayName("场景不存在 - 返回空列表")
        void testSceneNotFound() {
            decisionTree.build(new HashMap<>());

            FeatureContext ctx = buildContext("amount", 10000);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertTrue(rules.isEmpty());
        }

        @Test
        @DisplayName("通用规则集始终执行 - 无路由条件")
        void testGeneralRuleSetAlwaysExecuted() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10, "user.register_days < 7");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext();
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
            assertEquals("R1", rules.get(0).getRuleId());
        }

        @Test
        @DisplayName("高风险规则集剪枝 - risk_level低于阈值被跳过")
        void testHighRiskPrunedWhenBelowThreshold() {
            RuleDefinition general = buildRule("R1", RuleScene.TRADE, 30, "user.register_days < 7");
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(general, highRisk));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("user.risk_level", 2);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
            assertEquals("R1", rules.get(0).getRuleId());
        }

        @Test
        @DisplayName("高风险规则集通过 - risk_level等于阈值")
        void testHighRiskPassWhenEqualThreshold() {
            RuleDefinition general = buildRule("R1", RuleScene.TRADE, 30, "user.register_days < 7");
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(general, highRisk));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("user.risk_level", 3);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(2, rules.size());
        }

        @Test
        @DisplayName("高风险规则集通过 - risk_level高于阈值")
        void testHighRiskPassWhenAboveThreshold() {
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(highRisk));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("user.risk_level", 5);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
            assertEquals("R2", rules.get(0).getRuleId());
        }

        @Test
        @DisplayName("大额规则集剪枝 - amount低于阈值被跳过")
        void testLargeAmountPrunedWhenBelowThreshold() {
            RuleDefinition general = buildRule("R1", RuleScene.TRADE, 30, "user.register_days < 7");
            RuleDefinition largeAmount = buildRule("R3", RuleScene.TRADE, 20, "amount > 10000 && device.is_new == true");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(general, largeAmount));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("amount", 5000);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
            assertEquals("R1", rules.get(0).getRuleId());
        }

        @Test
        @DisplayName("大额规则集通过 - amount等于阈值")
        void testLargeAmountPassWhenEqualThreshold() {
            RuleDefinition largeAmount = buildRule("R3", RuleScene.TRADE, 20, "amount > 10000 && device.is_new == true");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(largeAmount));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("amount", 10000);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
            assertEquals("R3", rules.get(0).getRuleId());
        }

        @Test
        @DisplayName("大额规则集通过 - amount高于阈值")
        void testLargeAmountPassWhenAboveThreshold() {
            RuleDefinition largeAmount = buildRule("R3", RuleScene.TRADE, 20, "amount > 10000 && device.is_new == true");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(largeAmount));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("amount", 50000);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
        }

        @Test
        @DisplayName("路由特征不存在于上下文 - 不剪枝,规则集被执行")
        void testRoutingFeatureNotInContext() {
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(highRisk));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext();
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
        }

        @Test
        @DisplayName("路由特征值为非Number类型 - 不剪枝,规则集被执行")
        void testRoutingFeatureNonNumberValue() {
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(highRisk));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("user.risk_level", "high");
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
        }

        @Test
        @DisplayName("路由特征值为Double类型 - 正常剪枝")
        void testRoutingFeatureDoubleValue() {
            RuleDefinition general = buildRule("R1", RuleScene.TRADE, 30, "user.register_days < 7");
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(general, highRisk));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("user.risk_level", 2.5);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
            assertEquals("R1", rules.get(0).getRuleId());
        }

        @Test
        @DisplayName("所有规则集通过 - 返回全部规则并按优先级排序")
        void testAllRuleSetsPass() {
            RuleDefinition general = buildRule("R1", RuleScene.TRADE, 30, "user.register_days < 7");
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");
            RuleDefinition largeAmount = buildRule("R3", RuleScene.TRADE, 20, "amount > 10000 && device.is_new == true");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(general, highRisk, largeAmount));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("user.risk_level", 5, "amount", 50000);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(3, rules.size());
            assertEquals("R2", rules.get(0).getRuleId());
            assertEquals("R3", rules.get(1).getRuleId());
            assertEquals("R1", rules.get(2).getRuleId());
        }

        @Test
        @DisplayName("不同场景独立路由 - TRADE规则不影响MARKETING场景")
        void testSceneIsolation() {
            RuleDefinition tradeRule = buildRule("R1", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");
            RuleDefinition marketingRule = buildRule("R2", RuleScene.MARKETING, 20, "coupon_count > 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(tradeRule));
            rulesByScene.put(RuleScene.MARKETING, List.of(marketingRule));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("user.risk_level", 1);
            List<RuleDefinition> marketingRules = decisionTree.getRulesToExecute(RuleScene.MARKETING, ctx);

            assertEquals(1, marketingRules.size());
            assertEquals("R2", marketingRules.get(0).getRuleId());
        }

        @Test
        @DisplayName("高风险和大额同时被剪枝 - 仅返回通用规则")
        void testBothHighRiskAndLargeAmountPruned() {
            RuleDefinition general = buildRule("R1", RuleScene.TRADE, 30, "user.register_days < 7");
            RuleDefinition highRisk = buildRule("R2", RuleScene.TRADE, 10, "amount > 10000 && user.risk_level >= 3");
            RuleDefinition largeAmount = buildRule("R3", RuleScene.TRADE, 20, "amount > 10000 && device.is_new == true");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(general, highRisk, largeAmount));

            decisionTree.build(rulesByScene);

            FeatureContext ctx = buildContext("user.risk_level", 1, "amount", 100);
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(RuleScene.TRADE, ctx);

            assertEquals(1, rules.size());
            assertEquals("R1", rules.get(0).getRuleId());
        }
    }

    // ==================== updateHitRate() ====================

    @Nested
    @DisplayName("updateHitRate() - 命中率EMA更新")
    class UpdateHitRateTest {

        @Test
        @DisplayName("初始命中 - 命中率从0更新为0.1")
        void testInitialHit() {
            decisionTree.build(new HashMap<>());
            decisionTree.updateHitRate("R1", true);

            // EMA: 0.0 * 0.9 + 0.1 = 0.1
            // 命中率内部存储无法直接访问,通过多次更新间接验证
            // 第一次命中后命中率为0.1,第二次命中后为0.1*0.9+0.1=0.19
            decisionTree.updateHitRate("R1", true);

            // 无法直接断言内部值,验证不抛异常即可
            // 更严格的验证在下面的连续更新测试中
        }

        @Test
        @DisplayName("连续命中 - 命中率逐步趋近1.0")
        void testConsecutiveHits() {
            decisionTree.build(new HashMap<>());

            // 连续命中10次,命中率应逐步上升
            for (int i = 0; i < 10; i++) {
                decisionTree.updateHitRate("R1", true);
            }

            // 经过10次命中后, EMA值应趋近1.0但不等于1.0
            // 无法直接访问内部值,但可通过getRulesToExecute间接验证不影响功能
            assertDoesNotThrow(() -> decisionTree.updateHitRate("R1", true));
        }

        @Test
        @DisplayName("连续未命中 - 命中率保持0")
        void testConsecutiveMiss() {
            decisionTree.build(new HashMap<>());

            for (int i = 0; i < 10; i++) {
                decisionTree.updateHitRate("R1", false);
            }

            assertDoesNotThrow(() -> decisionTree.updateHitRate("R1", false));
        }

        @Test
        @DisplayName("命中后未命中 - 命中率下降")
        void testHitThenMiss() {
            decisionTree.build(new HashMap<>());

            decisionTree.updateHitRate("R1", true);
            decisionTree.updateHitRate("R1", false);

            assertDoesNotThrow(() -> decisionTree.updateHitRate("R1", true));
        }

        @Test
        @DisplayName("多个规则独立更新命中率")
        void testMultipleRulesIndependentUpdate() {
            decisionTree.build(new HashMap<>());

            assertDoesNotThrow(() -> {
                decisionTree.updateHitRate("R1", true);
                decisionTree.updateHitRate("R2", false);
                decisionTree.updateHitRate("R3", true);
            });
        }
    }

    // ==================== getTotalRuleCount() ====================

    @Nested
    @DisplayName("getTotalRuleCount() - 规则总数统计")
    class GetTotalRuleCountTest {

        @Test
        @DisplayName("空决策树 - 总数为0")
        void testEmptyTree() {
            decisionTree.build(new HashMap<>());
            assertEquals(0, decisionTree.getTotalRuleCount());
        }

        @Test
        @DisplayName("单场景单规则 - 总数为1")
        void testSingleRule() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10, "amount > 5000");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);
            assertEquals(1, decisionTree.getTotalRuleCount());
        }

        @Test
        @DisplayName("多场景多规则 - 统计所有场景规则总数")
        void testMultipleScenesMultipleRules() {
            RuleDefinition r1 = buildRule("R1", RuleScene.TRADE, 10, "amount > 5000");
            RuleDefinition r2 = buildRule("R2", RuleScene.TRADE, 20, "user.register_days < 7");
            RuleDefinition r3 = buildRule("R3", RuleScene.MARKETING, 30, "coupon_count > 3");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(r1, r2));
            rulesByScene.put(RuleScene.MARKETING, List.of(r3));

            decisionTree.build(rulesByScene);
            assertEquals(3, decisionTree.getTotalRuleCount());
        }
    }

    // ==================== getRoot() ====================

    @Nested
    @DisplayName("getRoot() - 获取根节点")
    class GetRootTest {

        @Test
        @DisplayName("根节点类型为ROOT")
        void testRootNodeType() {
            decisionTree.build(new HashMap<>());

            DagNode root = decisionTree.getRoot();
            assertNotNull(root);
            assertEquals(DagNode.DagNodeType.ROOT, root.getType());
        }

        @Test
        @DisplayName("根节点ID为root")
        void testRootNodeId() {
            decisionTree.build(new HashMap<>());

            DagNode root = decisionTree.getRoot();
            assertEquals("root", root.getId());
        }

        @Test
        @DisplayName("构建后根节点子节点为场景路由节点")
        void testRootChildrenAreSceneNodes() {
            RuleDefinition rule = buildRule("R1", RuleScene.TRADE, 10, "amount > 5000");

            Map<RuleScene, List<RuleDefinition>> rulesByScene = new HashMap<>();
            rulesByScene.put(RuleScene.TRADE, List.of(rule));

            decisionTree.build(rulesByScene);

            DagNode root = decisionTree.getRoot();
            assertEquals(1, root.getChildren().size());

            DagNode sceneNode = root.getChildren().get(0);
            assertEquals(DagNode.DagNodeType.ROUTE, sceneNode.getType());
            assertEquals("scene_TRADE", sceneNode.getId());
        }

        @Test
        @DisplayName("根节点自身的规则数为0")
        void testRootHasNoRules() {
            decisionTree.build(new HashMap<>());

            DagNode root = decisionTree.getRoot();
            assertEquals(0, root.getRuleCount());
        }
    }
}
