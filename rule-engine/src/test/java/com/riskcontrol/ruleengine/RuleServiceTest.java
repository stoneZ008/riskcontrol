package com.riskcontrol.ruleengine;

import com.riskcontrol.ruleengine.compiler.RuleCompiler;
import com.riskcontrol.ruleengine.model.*;
import com.riskcontrol.ruleengine.repository.RuleDefinitionEntity;
import com.riskcontrol.ruleengine.repository.RuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class RuleServiceTest {

    @Autowired
    private com.riskcontrol.ruleengine.service.RuleService ruleService;

    @Autowired
    private RuleRepository ruleRepository;

    @Autowired
    private RuleCompiler ruleCompiler;

    @BeforeEach
    void setup() {
        ruleCompiler.evictAll();
    }

    @Test
    void testCreateRule() {
        RuleDefinition rule = RuleDefinition.builder()
                .ruleId("TEST_RULE_001")
                .ruleName("测试规则")
                .scene(RuleScene.TRADE)
                .description("测试用规则")
                .priority(50)
                .expression("amount > 1000 && user.risk_level >= 2")
                .features(List.of("user.risk_level"))
                .actionType(ActionType.REVIEW)
                .actionDetail("转人审")
                .grayPercent(100)
                .build();

        RuleDefinition created = ruleService.createRule(rule, "test_user");

        assertNotNull(created);
        assertEquals("TEST_RULE_001", created.getRuleId());
        assertEquals(RuleStatus.DRAFT, created.getStatus());
        assertEquals(1, created.getCurrentVersion());
    }

    @Test
    void testExecuteRule() {
        RuleDefinition rule = RuleDefinition.builder()
                .ruleId("TEST_EXEC_001")
                .ruleName("执行测试规则")
                .scene(RuleScene.TRADE)
                .priority(10)
                .status(RuleStatus.ACTIVE)
                .expression("amount > 5000 && user.risk_level >= 3")
                .actionType(ActionType.BLOCK)
                .actionDetail("拦截-高风险")
                .grayPercent(100)
                .currentVersion(1)
                .build();

        ruleService.createRule(rule, "test_user");
        ruleService.publishRule("TEST_EXEC_001", "test_user");

        FeatureContext context = new FeatureContext();
        context.put("amount", 10000);
        context.put("user.risk_level", 4);

        DecisionResult result = ruleService.execute(RuleScene.TRADE, context);

        assertNotNull(result);
        assertEquals(ActionType.BLOCK, result.getAction());
        assertFalse(result.getHitResults().isEmpty());
    }

    @Test
    void testRuleNotHit() {
        RuleDefinition rule = RuleDefinition.builder()
                .ruleId("TEST_MISS_001")
                .ruleName("未命中测试")
                .scene(RuleScene.TRADE)
                .priority(10)
                .status(RuleStatus.ACTIVE)
                .expression("amount > 100000")
                .actionType(ActionType.BLOCK)
                .actionDetail("拦截")
                .grayPercent(100)
                .currentVersion(1)
                .build();

        ruleService.createRule(rule, "test_user");
        ruleService.publishRule("TEST_MISS_001", "test_user");

        FeatureContext context = new FeatureContext();
        context.put("amount", 500);

        DecisionResult result = ruleService.execute(RuleScene.TRADE, context);

        assertEquals(ActionType.PASS, result.getAction());
    }

    @Test
    void testRollback() {
        RuleDefinition rule = RuleDefinition.builder()
                .ruleId("TEST_ROLLBACK_001")
                .ruleName("回滚测试")
                .scene(RuleScene.TRADE)
                .priority(10)
                .expression("amount > 1000")
                .actionType(ActionType.REVIEW)
                .actionDetail("v1")
                .grayPercent(100)
                .build();

        ruleService.createRule(rule, "test_user");

        rule.setExpression("amount > 2000");
        rule.setActionDetail("v2");
        ruleService.updateRule("TEST_ROLLBACK_001", rule, "test_user");

        ruleService.rollbackRule("TEST_ROLLBACK_001", 1, "test_user");

        RuleDefinition rolled = ruleService.getRule("TEST_ROLLBACK_001");
        assertEquals("amount > 1000", rolled.getExpression());
        assertEquals(1, rolled.getCurrentVersion());
    }

    @Test
    void testTestRule() {
        FeatureContext context = new FeatureContext();
        context.put("amount", 10000);
        context.put("user.risk_level", 5);

        RuleHitResult result = ruleService.testRule(
                "amount > 5000 && user.risk_level >= 3", context);

        assertTrue(result.isHit());
    }

    @Test
    void testCustomFunction() {
        FeatureContext context = new FeatureContext();
        context.put("phone", "13812345678");

        RuleHitResult result = ruleService.testRule(
                "regex_match(phone, \"^1[3-9]\\\\d{9}$\")", context);

        assertTrue(result.isHit());
    }
}
