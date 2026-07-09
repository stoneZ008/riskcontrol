package com.riskcontrol.ruleengine.compiler;

import com.riskcontrol.ruleengine.sandbox.RuleSandbox;
import com.riskcontrol.ruleengine.sandbox.RuleSandboxException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RuleValidator {

    private final RuleSandbox ruleSandbox;

    public void validate(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new RuleCompileException("Expression cannot be empty");
        }

        try {
            ruleSandbox.validate(expression);
        } catch (RuleSandboxException e) {
            throw new RuleCompileException("Expression validation failed: " + e.getMessage(), e);
        }

        log.debug("Expression validated: {}", expression);
    }

    public ValidationResult validateWithDetail(String expression) {
        try {
            validate(expression);
            return ValidationResult.valid();
        } catch (RuleCompileException e) {
            return ValidationResult.invalid(e.getMessage());
        }
    }

    public record ValidationResult(boolean isValid, String errorMessage) {
        public static ValidationResult valid() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult invalid(String errorMessage) {
            return new ValidationResult(false, errorMessage);
        }
    }
}
