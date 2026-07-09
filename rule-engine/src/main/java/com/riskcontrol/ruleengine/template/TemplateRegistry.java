package com.riskcontrol.ruleengine.template;

import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.model.RuleScene;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class TemplateRegistry {

    private final Map<String, RuleTemplate> templates = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        register(RuleTemplate.builder()
                .templateId("TPL_WOOL")
                .name("薅羊毛检测模板")
                .description("新用户+高频领券+高风险IP")
                .scene(RuleScene.MARKETING)
                .expressionTemplate("coupon_count_today > ${coupon_threshold} && user.register_days < ${register_days_threshold} && real_time.ip_risk_score > ${ip_risk_threshold}")
                .actionType(ActionType.BLOCK)
                .priority(20)
                .features(List.of("user.register_days", "real_time.ip_risk_score"))
                .placeholders(List.of("coupon_threshold", "register_days_threshold", "ip_risk_threshold"))
                .build());

        register(RuleTemplate.builder()
                .templateId("TPL_LARGE_AMOUNT")
                .name("大额异常交易模板")
                .description("高额交易+高风险用户+多设备关联")
                .scene(RuleScene.TRADE)
                .expressionTemplate("amount > ${amount_threshold} && user.risk_level >= ${risk_level_threshold} && real_time.device_accounts_1h > ${device_accounts_threshold}")
                .actionType(ActionType.REVIEW)
                .priority(10)
                .features(List.of("user.risk_level", "real_time.device_accounts_1h"))
                .placeholders(List.of("amount_threshold", "risk_level_threshold", "device_accounts_threshold"))
                .build());

        register(RuleTemplate.builder()
                .templateId("TPL_NEW_USER")
                .name("新用户风险模板")
                .description("新注册+大额下单+异常设备")
                .scene(RuleScene.TRADE)
                .expressionTemplate("user.register_days < ${register_days} && amount > ${amount_threshold} && device.is_new == true")
                .actionType(ActionType.REVIEW)
                .priority(30)
                .features(List.of("user.register_days", "device.is_new"))
                .placeholders(List.of("register_days", "amount_threshold"))
                .build());

        register(RuleTemplate.builder()
                .templateId("TPL_NEW_DEVICE")
                .name("新设备登录模板")
                .description("新设备+异地登录+高风险时段")
                .scene(RuleScene.ACCOUNT)
                .expressionTemplate("device.is_new == true && geo_distance(ip_lat, ip_lng, addr_lat, addr_lng) > ${distance_threshold}")
                .actionType(ActionType.REVIEW)
                .priority(30)
                .features(List.of("device.is_new"))
                .placeholders(List.of("distance_threshold"))
                .build());

        register(RuleTemplate.builder()
                .templateId("TPL_REFUND_FRAUD")
                .name("退款欺诈模板")
                .description("高频退款+高退款率+新用户")
                .scene(RuleScene.TRADE)
                .expressionTemplate("real_time.refund_count_1h > ${refund_count_threshold} && offline.refund_rate_30d > ${refund_rate_threshold} && user.register_days < ${register_days}")
                .actionType(ActionType.BLOCK)
                .priority(15)
                .features(List.of("real_time.refund_count_1h", "offline.refund_rate_30d", "user.register_days"))
                .placeholders(List.of("refund_count_threshold", "refund_rate_threshold", "register_days"))
                .build());

        log.info("Template registry initialized with {} templates", templates.size());
    }

    public void register(RuleTemplate template) {
        templates.put(template.getTemplateId(), template);
    }

    public RuleTemplate get(String templateId) {
        return templates.get(templateId);
    }

    public List<RuleTemplate> list() {
        return new ArrayList<>(templates.values());
    }

    public RuleTemplate instantiate(String templateId, Map<String, String> placeholderValues) {
        RuleTemplate template = templates.get(templateId);
        if (template == null) {
            throw new IllegalArgumentException("Template not found: " + templateId);
        }

        String expression = template.getExpressionTemplate();
        for (Map.Entry<String, String> entry : placeholderValues.entrySet()) {
            expression = expression.replace("${" + entry.getKey() + "}", entry.getValue());
        }

        return RuleTemplate.builder()
                .templateId(templateId)
                .name(template.getName())
                .description(template.getDescription())
                .scene(template.getScene())
                .expressionTemplate(expression)
                .actionType(template.getActionType())
                .priority(template.getPriority())
                .features(template.getFeatures())
                .placeholders(template.getPlaceholders())
                .build();
    }
}
