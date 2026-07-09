package com.riskcontrol.ruleengine.compiler;

import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.model.RuleDefinition;
import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConflictDetectorTest {

    private final ConflictDetector detector = new ConflictDetector();

    private RuleDefinition.RuleDefinitionBuilder validRuleBuilder() {
        return RuleDefinition.builder()
                .ruleId("R1")
                .ruleName("test")
                .scene(RuleScene.TRADE)
                .priority(10)
                .status(RuleStatus.ACTIVE)
                .expression("amount > 1000")
                .actionType(ActionType.BLOCK)
                .grayPercent(100)
                .currentVersion(1);
    }

    @Nested
    @DisplayName("无冲突场景")
    class NoConflictTest {

        @Test
        @DisplayName("合法规则 - 无异常抛出")
        void testValidRule() {
            assertDoesNotThrow(() -> detector.detect(validRuleBuilder().build()));
        }

        @Test
        @DisplayName("grayPercent为0 - 无冲突")
        void testGrayPercentZero() {
            assertDoesNotThrow(() -> detector.detect(validRuleBuilder().grayPercent(0).build()));
        }

        @Test
        @DisplayName("grayPercent为100 - 无冲突")
        void testGrayPercentHundred() {
            assertDoesNotThrow(() -> detector.detect(validRuleBuilder().grayPercent(100).build()));
        }

        @Test
        @DisplayName("priority为0 - 无冲突")
        void testPriorityZero() {
            assertDoesNotThrow(() -> detector.detect(validRuleBuilder().priority(0).build()));
        }
    }

    @Nested
    @DisplayName("冲突检测场景")
    class ConflictTest {

        @Test
        @DisplayName("表达式为空 - 抛出异常")
        void testEmptyExpression() {
            RuleCompileException ex = assertThrows(RuleCompileException.class,
                    () -> detector.detect(validRuleBuilder().expression("").build()));
            assertTrue(ex.getMessage().contains("Expression is empty"));
        }

        @Test
        @DisplayName("表达式为null - 抛出异常")
        void testNullExpression() {
            RuleCompileException ex = assertThrows(RuleCompileException.class,
                    () -> detector.detect(validRuleBuilder().expression(null).build()));
            assertTrue(ex.getMessage().contains("Expression is empty"));
        }

        @Test
        @DisplayName("actionType为null - 抛出异常")
        void testNullActionType() {
            RuleCompileException ex = assertThrows(RuleCompileException.class,
                    () -> detector.detect(validRuleBuilder().actionType(null).build()));
            assertTrue(ex.getMessage().contains("Action type is not specified"));
        }

        @Test
        @DisplayName("priority为负数 - 抛出异常")
        void testNegativePriority() {
            RuleCompileException ex = assertThrows(RuleCompileException.class,
                    () -> detector.detect(validRuleBuilder().priority(-1).build()));
            assertTrue(ex.getMessage().contains("Priority cannot be negative"));
        }

        @Test
        @DisplayName("grayPercent为负数 - 抛出异常")
        void testNegativeGrayPercent() {
            RuleCompileException ex = assertThrows(RuleCompileException.class,
                    () -> detector.detect(validRuleBuilder().grayPercent(-1).build()));
            assertTrue(ex.getMessage().contains("Gray percent must be 0-100"));
        }

        @Test
        @DisplayName("grayPercent超过100 - 抛出异常")
        void testGrayPercentOverHundred() {
            RuleCompileException ex = assertThrows(RuleCompileException.class,
                    () -> detector.detect(validRuleBuilder().grayPercent(101).build()));
            assertTrue(ex.getMessage().contains("Gray percent must be 0-100"));
        }

        @Test
        @DisplayName("多个冲突同时存在 - 异常消息包含所有冲突")
        void testMultipleConflicts() {
            RuleCompileException ex = assertThrows(RuleCompileException.class,
                    () -> detector.detect(validRuleBuilder()
                            .expression("")
                            .actionType(null)
                            .priority(-1)
                            .grayPercent(200)
                            .build()));
            String msg = ex.getMessage();
            assertTrue(msg.contains("Expression is empty"));
            assertTrue(msg.contains("Action type is not specified"));
            assertTrue(msg.contains("Priority cannot be negative"));
            assertTrue(msg.contains("Gray percent must be 0-100"));
        }
    }
}
