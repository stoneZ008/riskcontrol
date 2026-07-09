package com.riskcontrol.ruleengine.executor;

import com.riskcontrol.ruleengine.compiler.ConflictDetector;
import com.riskcontrol.ruleengine.compiler.RuleCompiler;
import com.riskcontrol.ruleengine.compiler.RuleValidator;
import com.riskcontrol.ruleengine.model.*;
import com.riskcontrol.ruleengine.sandbox.RuleSandbox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RuleExecutorTest {

    private RuleExecutor executor;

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

        executor = new RuleExecutor(compiler, sandbox);
    }

    private RuleDefinition buildRule(String ruleId, String expression, ActionType action, int priority, int grayPercent) {
        return RuleDefinition.builder()
                .ruleId(ruleId)
                .ruleName(ruleId)
                .scene(RuleScene.TRADE)
                .priority(priority)
                .status(RuleStatus.ACTIVE)
                .expression(expression)
                .actionType(action)
                .actionDetail("test")
                .grayPercent(grayPercent)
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

    @Nested
    @DisplayName("execute() - 批量执行")
    class ExecuteTest {

        @Test
        @DisplayName("命中BLOCK - 短路剩余规则")
        void testBlockShortCircuit() {
            RuleDefinition blockRule = buildRule("R1", "amount > 1000", ActionType.BLOCK, 10, 100);
            RuleDefinition reviewRule = buildRule("R2", "amount > 500", ActionType.REVIEW, 20, 100);

            List<RuleHitResult> results = executor.execute(
                    List.of(blockRule, reviewRule), buildContext("amount", 2000));

            assertEquals(1, results.size());
            assertTrue(results.get(0).isBlock());
        }

        @Test
        @DisplayName("命中REVIEW - 不短路继续执行")
        void testReviewNoShortCircuit() {
            RuleDefinition reviewRule1 = buildRule("R1", "amount > 1000", ActionType.REVIEW, 10, 100);
            RuleDefinition reviewRule2 = buildRule("R2", "amount > 500", ActionType.REVIEW, 20, 100);

            List<RuleHitResult> results = executor.execute(
                    List.of(reviewRule1, reviewRule2), buildContext("amount", 2000));

            assertEquals(2, results.size());
            assertTrue(results.get(0).isReview());
            assertTrue(results.get(1).isReview());
        }

        @Test
        @DisplayName("灰度跳过 - grayPercent=0时不执行")
        void testGrayPercentZeroSkips() {
            RuleDefinition rule = buildRule("R1", "amount > 1000", ActionType.BLOCK, 10, 0);

            List<RuleHitResult> results = executor.execute(
                    List.of(rule), buildContext("amount", 2000));

            assertTrue(results.isEmpty());
        }

        @Test
        @DisplayName("灰度100% - 始终执行")
        void testGrayPercentHundredAlwaysExecutes() {
            RuleDefinition rule = buildRule("R1", "amount > 1000", ActionType.BLOCK, 10, 100);

            List<RuleHitResult> results = executor.execute(
                    List.of(rule), buildContext("amount", 2000));

            assertEquals(1, results.size());
            assertTrue(results.get(0).isBlock());
        }

        @Test
        @DisplayName("未命中 - 返回hit=false")
        void testRuleMiss() {
            RuleDefinition rule = buildRule("R1", "amount > 10000", ActionType.BLOCK, 10, 100);

            List<RuleHitResult> results = executor.execute(
                    List.of(rule), buildContext("amount", 500));

            assertEquals(1, results.size());
            assertFalse(results.get(0).isHit());
        }

        @Test
        @DisplayName("表达式语法错误 - 返回error结果不抛异常")
        void testInvalidExpressionReturnsError() {
            RuleDefinition rule = buildRule("R1", "amount >>>> 1000", ActionType.BLOCK, 10, 100);

            List<RuleHitResult> results = executor.execute(
                    List.of(rule), buildContext("amount", 2000));

            assertEquals(1, results.size());
            assertFalse(results.get(0).isHit());
            assertNotNull(results.get(0).getErrorMessage());
        }

        @Test
        @DisplayName("空规则列表 - 返回空结果")
        void testEmptyRules() {
            List<RuleHitResult> results = executor.execute(List.of(), buildContext("amount", 2000));
            assertTrue(results.isEmpty());
        }
    }

    @Nested
    @DisplayName("executeSingle() - 单规则执行")
    class ExecuteSingleTest {

        @Test
        @DisplayName("命中 - 返回hit=true和对应action")
        void testSingleHit() {
            RuleDefinition rule = buildRule("R1", "amount > 1000", ActionType.BLOCK, 10, 100);

            RuleHitResult result = executor.executeSingle(rule, buildContext("amount", 2000));

            assertTrue(result.isHit());
            assertTrue(result.isBlock());
            assertEquals("R1", result.getRuleId());
        }

        @Test
        @DisplayName("未命中 - 返回hit=false")
        void testSingleMiss() {
            RuleDefinition rule = buildRule("R1", "amount > 10000", ActionType.BLOCK, 10, 100);

            RuleHitResult result = executor.executeSingle(rule, buildContext("amount", 500));

            assertFalse(result.isHit());
            assertEquals("R1", result.getRuleId());
        }

        @Test
        @DisplayName("执行时间大于等于0")
        void testExecutionTimeNonNegative() {
            RuleDefinition rule = buildRule("R1", "amount > 1000", ActionType.REVIEW, 10, 100);

            RuleHitResult result = executor.executeSingle(rule, buildContext("amount", 2000));

            assertTrue(result.getExecutionTimeMs() >= 0);
        }
    }
}
