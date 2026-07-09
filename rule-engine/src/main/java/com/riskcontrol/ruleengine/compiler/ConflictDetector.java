package com.riskcontrol.ruleengine.compiler;

import com.riskcontrol.ruleengine.model.RuleDefinition;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class ConflictDetector {

    public void detect(RuleDefinition rule) {
        List<String> conflicts = new ArrayList<>();

        if (rule.getExpression() == null || rule.getExpression().isBlank()) {
            conflicts.add("Expression is empty");
        }

        if (rule.getActionType() == null) {
            conflicts.add("Action type is not specified");
        }

        if (rule.getPriority() < 0) {
            conflicts.add("Priority cannot be negative: " + rule.getPriority());
        }

        if (rule.getGrayPercent() < 0 || rule.getGrayPercent() > 100) {
            conflicts.add("Gray percent must be 0-100: " + rule.getGrayPercent());
        }

        if (!conflicts.isEmpty()) {
            String msg = String.format("Rule conflict detected for %s: %s",
                    rule.getRuleId(), String.join("; ", conflicts));
            log.warn(msg);
            throw new RuleCompileException(msg);
        }

        log.debug("No conflict detected for rule: {}", rule.getRuleId());
    }
}
