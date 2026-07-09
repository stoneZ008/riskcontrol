package com.riskcontrol.ruleengine.template;

import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.model.RuleScene;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TemplateRegistryTest {

    private TemplateRegistry registry;

    @BeforeEach
    void setup() {
        registry = new TemplateRegistry();
        registry.init();
    }

    @Nested
    @DisplayName("内置模板")
    class BuiltinTemplateTest {

        @Test
        @DisplayName("注册了5个内置模板")
        void testBuiltinTemplateCount() {
            assertEquals(5, registry.list().size());
        }

        @Test
        @DisplayName("薅羊毛检测模板存在")
        void testWoolTemplate() {
            RuleTemplate tpl = registry.get("TPL_WOOL");
            assertNotNull(tpl);
            assertEquals("薅羊毛检测模板", tpl.getName());
            assertEquals(RuleScene.MARKETING, tpl.getScene());
            assertEquals(ActionType.BLOCK, tpl.getActionType());
        }

        @Test
        @DisplayName("大额异常交易模板存在")
        void testLargeAmountTemplate() {
            RuleTemplate tpl = registry.get("TPL_LARGE_AMOUNT");
            assertNotNull(tpl);
            assertEquals(RuleScene.TRADE, tpl.getScene());
            assertEquals(ActionType.REVIEW, tpl.getActionType());
        }

        @Test
        @DisplayName("退款欺诈模板存在")
        void testRefundFraudTemplate() {
            RuleTemplate tpl = registry.get("TPL_REFUND_FRAUD");
            assertNotNull(tpl);
            assertEquals(ActionType.BLOCK, tpl.getActionType());
        }
    }

    @Nested
    @DisplayName("instantiate()")
    class InstantiateTest {

        @Test
        @DisplayName("正常实例化 - 占位符全部替换")
        void testInstantiateWithAllPlaceholders() {
            Map<String, String> values = Map.of(
                    "coupon_threshold", "5",
                    "register_days_threshold", "7",
                    "ip_risk_threshold", "80"
            );

            RuleTemplate instance = registry.instantiate("TPL_WOOL", values);

            assertEquals("coupon_count_today > 5 && user.register_days < 7 && real_time.ip_risk_score > 80",
                    instance.getExpressionTemplate());
        }

        @Test
        @DisplayName("部分占位符替换 - 未替换的占位符保留")
        void testInstantiateWithPartialPlaceholders() {
            Map<String, String> values = Map.of("coupon_threshold", "10");

            RuleTemplate instance = registry.instantiate("TPL_WOOL", values);

            assertTrue(instance.getExpressionTemplate().contains("coupon_count_today > 10"));
            assertTrue(instance.getExpressionTemplate().contains("${register_days_threshold}"));
            assertTrue(instance.getExpressionTemplate().contains("${ip_risk_threshold}"));
        }

        @Test
        @DisplayName("模板不存在 - 抛出异常")
        void testInstantiateNonExistentTemplate() {
            assertThrows(IllegalArgumentException.class,
                    () -> registry.instantiate("NOT_EXIST", Map.of()));
        }

        @Test
        @DisplayName("空占位符Map - 原样返回")
        void testInstantiateWithEmptyMap() {
            RuleTemplate instance = registry.instantiate("TPL_NEW_DEVICE", Map.of());

            assertEquals(registry.get("TPL_NEW_DEVICE").getExpressionTemplate(),
                    instance.getExpressionTemplate());
        }

        @Test
        @DisplayName("实例化不修改原模板")
        void testInstantiateDoesNotModifyOriginal() {
            String original = registry.get("TPL_WOOL").getExpressionTemplate();

            registry.instantiate("TPL_WOOL", Map.of("coupon_threshold", "999"));

            assertEquals(original, registry.get("TPL_WOOL").getExpressionTemplate());
        }
    }

    @Nested
    @DisplayName("register() & list()")
    class RegisterAndListTest {

        @Test
        @DisplayName("注册自定义模板")
        void testRegisterCustomTemplate() {
            RuleTemplate custom = RuleTemplate.builder()
                    .templateId("TPL_CUSTOM")
                    .name("自定义模板")
                    .scene(RuleScene.CONTENT)
                    .expressionTemplate("content.length > ${len}")
                    .actionType(ActionType.REVIEW)
                    .priority(50)
                    .placeholders(java.util.List.of("len"))
                    .build();

            registry.register(custom);

            assertEquals(6, registry.list().size());
            assertNotNull(registry.get("TPL_CUSTOM"));
        }

        @Test
        @DisplayName("list()返回可变列表")
        void testListReturnsMutableList() {
            java.util.List<RuleTemplate> list = registry.list();
            assertEquals(5, list.size());

            list.clear();
            assertEquals(5, registry.list().size());
        }
    }
}
