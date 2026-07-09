package com.riskcontrol.ruleengine.sandbox;

import com.googlecode.aviator.Expression;
import com.googlecode.aviator.runtime.function.AbstractFunction;
import com.googlecode.aviator.runtime.type.AviatorObject;
import com.googlecode.aviator.runtime.type.AviatorRuntimeJavaType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RuleSandboxTest {

    private RuleSandbox sandbox;

    @BeforeEach
    void setup() {
        sandbox = new RuleSandbox();
        ReflectionTestUtils.setField(sandbox, "sandboxEnabled", true);
        ReflectionTestUtils.setField(sandbox, "executionTimeoutMs", 500L);
        ReflectionTestUtils.setField(sandbox, "maxExpressionLength", 10000);
        ReflectionTestUtils.setField(sandbox, "threadPoolSize", 32);
        sandbox.init();
    }

    @Test
    void testNormalExpressionSucceeds() {
        Map<String, Object> env = new HashMap<>();
        env.put("amount", 10000);
        env.put("user.risk_level", 4);

        Expression expr = sandbox.compile("amount > 5000 && user.risk_level >= 3", false);
        Object result = sandbox.execute(expr, env);

        assertEquals(Boolean.TRUE, result);
    }

    @Test
    void testTernaryExpressionSucceeds() {
        Map<String, Object> env = new HashMap<>();
        env.put("amount", 500);

        Expression expr = sandbox.compile("amount > 1000 ? true : false", false);
        Object result = sandbox.execute(expr, env);

        assertEquals(Boolean.FALSE, result);
    }

    @Test
    void testCustomFunctionSucceeds() {
        Map<String, Object> env = new HashMap<>();
        env.put("phone", "13812345678");

        Expression expr = sandbox.compile("regex_match(phone, \"^1[3-9]\\\\d{9}$\")", false);
        Object result = sandbox.execute(expr, env);

        assertEquals(Boolean.TRUE, result);
    }

    @Test
    void testNewInstanceBlocked() {
        assertThrows(RuleSandboxException.class, () ->
                sandbox.validate("new java.lang.ProcessBuilder(\"id\")"));
    }

    @Test
    void testForLoopBlocked() {
        assertThrows(RuleSandboxException.class, () ->
                sandbox.validate("for x in seq.list(1,2,3) { x }"));
    }

    @Test
    void testLambdaBlocked() {
        assertThrows(RuleSandboxException.class, () ->
                sandbox.validate("lambda(x) -> x + 1 end"));
    }

    @Test
    void testLetAssignmentBlocked() {
        assertThrows(RuleSandboxException.class, () ->
                sandbox.validate("let x = 42; x > 10"));
    }

    @Test
    void testStaticMethodBlocked() {
        Expression expr = sandbox.compile("System.getProperty('user.dir')", false);
        assertThrows(Exception.class, () ->
                sandbox.execute(expr, new HashMap<>()));
    }

    @Test
    void testExpressionTooLongBlocked() {
        String longExpr = "1".repeat(10001);
        assertThrows(RuleSandboxException.class, () ->
                sandbox.validate(longExpr));
    }

    @Test
    void testEmptyExpressionBlocked() {
        assertThrows(RuleSandboxException.class, () ->
                sandbox.validate(""));
        assertThrows(RuleSandboxException.class, () ->
                sandbox.validate("   "));
    }

    @Test
    void testExecutionTimeout() {
        ReflectionTestUtils.setField(sandbox, "executionTimeoutMs", 100L);
        sandbox.init();

        sandbox.getEvaluator().addFunction(new AbstractFunction() {
            @Override
            public AviatorObject call(Map<String, Object> env) {
                try { Thread.sleep(5000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                return AviatorRuntimeJavaType.valueOf(true);
            }
            @Override
            public String getName() { return "sleep_test"; }
        });

        Expression expr = sandbox.compile("sleep_test()", false);

        assertThrows(RuleSandboxException.class, () ->
                sandbox.execute(expr, new HashMap<>()));
    }

    @Test
    void testSandboxDisabledAllowsAll() {
        ReflectionTestUtils.setField(sandbox, "sandboxEnabled", false);
        sandbox.init();

        Map<String, Object> env = new HashMap<>();
        env.put("amount", 10000);

        Expression expr = sandbox.compile("amount > 5000", false);
        Object result = sandbox.execute(expr, env);

        assertEquals(Boolean.TRUE, result);
    }
}
