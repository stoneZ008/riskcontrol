package com.riskcontrol.ruleengine.compiler;

import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.model.CompiledRule;
import com.riskcontrol.ruleengine.model.RuleDefinition;
import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleStatus;
import com.riskcontrol.ruleengine.sandbox.RuleSandbox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class RuleCompilerTest {

    private RuleCompiler compiler;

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
        compiler = new RuleCompiler(validator, conflictDetector, sandbox, 100, 60);
    }

    private RuleDefinition buildRule(String ruleId, int version, String expression) {
        return RuleDefinition.builder()
                .ruleId(ruleId)
                .ruleName(ruleId)
                .scene(RuleScene.TRADE)
                .priority(10)
                .status(RuleStatus.ACTIVE)
                .expression(expression)
                .actionType(ActionType.BLOCK)
                .actionDetail("test")
                .grayPercent(100)
                .currentVersion(version)
                .build();
    }

    @Nested
    @DisplayName("compile() - 编译规则")
    class CompileTest {

        @Test
        @DisplayName("首次编译 - 返回CompiledRule")
        void testFirstCompile() {
            RuleDefinition rule = buildRule("R1", 1, "amount > 1000");

            CompiledRule compiled = compiler.compile(rule);

            assertNotNull(compiled);
            assertNotNull(compiled.getExpression());
            assertEquals("R1", compiled.getRuleId());
            assertEquals("R1:1", compiled.getCacheKey());
        }

        @Test
        @DisplayName("二次编译同版本 - 命中缓存")
        void testCacheHit() {
            RuleDefinition rule = buildRule("R1", 1, "amount > 1000");

            CompiledRule first = compiler.compile(rule);
            CompiledRule second = compiler.compile(rule);

            assertNotNull(second);
            assertSame(first.getExpression(), second.getExpression());
        }

        @Test
        @DisplayName("不同版本 - 不命中缓存")
        void testDifferentVersionNoCacheHit() {
            RuleDefinition v1 = buildRule("R1", 1, "amount > 1000");
            RuleDefinition v2 = buildRule("R1", 2, "amount > 5000");

            CompiledRule first = compiler.compile(v1);
            CompiledRule second = compiler.compile(v2);

            assertNotSame(first.getExpression(), second.getExpression());
        }

        @Test
        @DisplayName("表达式无效 - 抛出RuleCompileException")
        void testInvalidExpression() {
            RuleDefinition rule = buildRule("R1", 1, "amount >>>> 1000");

            assertThrows(RuleCompileException.class, () -> compiler.compile(rule));
        }

        @Test
        @DisplayName("表达式为空 - 抛出RuleCompileException")
        void testEmptyExpression() {
            RuleDefinition rule = buildRule("R1", 1, "");

            assertThrows(RuleCompileException.class, () -> compiler.compile(rule));
        }

        @Test
        @DisplayName("actionType为null - 抛出RuleCompileException")
        void testNullActionType() {
            RuleDefinition rule = RuleDefinition.builder()
                    .ruleId("R1")
                    .ruleName("test")
                    .scene(RuleScene.TRADE)
                    .priority(10)
                    .status(RuleStatus.ACTIVE)
                    .expression("amount > 1000")
                    .actionType(null)
                    .grayPercent(100)
                    .currentVersion(1)
                    .build();

            assertThrows(RuleCompileException.class, () -> compiler.compile(rule));
        }
    }

    @Nested
    @DisplayName("缓存管理")
    class CacheManagementTest {

        @Test
        @DisplayName("evict - 淘汰后重新编译")
        void testEvict() {
            RuleDefinition rule = buildRule("R1", 1, "amount > 1000");

            CompiledRule first = compiler.compile(rule);
            assertTrue(compiler.getCacheSize() >= 1);

            compiler.evict("R1", 1);
            assertEquals(0, compiler.getCacheSize());

            CompiledRule second = compiler.compile(rule);
            assertNotNull(second);
            assertTrue(compiler.getCacheSize() >= 1);
        }

        @Test
        @DisplayName("evictAll - 清空所有缓存")
        void testEvictAll() {
            RuleDefinition r1 = buildRule("R1", 1, "amount > 1000");
            RuleDefinition r2 = buildRule("R2", 1, "amount > 5000");

            compiler.compile(r1);
            compiler.compile(r2);
            assertTrue(compiler.getCacheSize() >= 2);

            compiler.evictAll();
            assertEquals(0, compiler.getCacheSize());

            CompiledRule c1Again = compiler.compile(r1);
            assertNotNull(c1Again);
            assertTrue(compiler.getCacheSize() >= 1);
        }

        @Test
        @DisplayName("getCacheSize - 返回当前缓存大小")
        void testCacheSize() {
            assertEquals(0, compiler.getCacheSize());

            compiler.compile(buildRule("R1", 1, "amount > 1000"));
            assertTrue(compiler.getCacheSize() >= 1);

            compiler.compile(buildRule("R2", 1, "amount > 5000"));
            assertTrue(compiler.getCacheSize() >= 2);
        }
    }
}
