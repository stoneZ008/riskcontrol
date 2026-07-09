package com.riskcontrol.ruleengine.executor;

import com.riskcontrol.ruleengine.compiler.RuleCompiler;
import com.riskcontrol.ruleengine.model.*;
import com.riskcontrol.ruleengine.sandbox.RuleSandbox;
import com.riskcontrol.ruleengine.sandbox.RuleSandboxException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Component
@RequiredArgsConstructor
public class RuleExecutor {

    private final RuleCompiler ruleCompiler;
    private final RuleSandbox ruleSandbox;

    public List<RuleHitResult> execute(List<RuleDefinition> rules, FeatureContext context) {
        List<RuleHitResult> results = new ArrayList<>();

        for (RuleDefinition rule : rules) {
            int grayRoll = ThreadLocalRandom.current().nextInt(100);
            if (!rule.shouldExecute(grayRoll)) {
                continue;
            }

            RuleHitResult result = executeSingle(rule, context);
            results.add(result);

            if (result.isBlock()) {
                log.info("Rule {} hit BLOCK, short-circuit remaining rules", rule.getRuleId());
                break;
            }
        }

        return results;
    }

    public RuleHitResult executeSingle(RuleDefinition rule, FeatureContext context) {
        long start = System.nanoTime();
        try {
            CompiledRule compiled = ruleCompiler.compile(rule);

            Boolean hit = (Boolean) ruleSandbox.execute(
                    compiled.getExpression(), context.getEnv());

            long elapsed = (System.nanoTime() - start) / 1_000_000;

            if (Boolean.TRUE.equals(hit)) {
                log.debug("Rule {} HIT, action={}", rule.getRuleId(), rule.getActionType());
                return RuleHitResult.builder()
                        .ruleId(rule.getRuleId())
                        .hit(true)
                        .action(rule.getActionType())
                        .reason(rule.getActionDetail())
                        .executionTimeMs(elapsed)
                        .build();
            }

            return RuleHitResult.builder()
                    .ruleId(rule.getRuleId())
                    .hit(false)
                    .executionTimeMs(elapsed)
                    .build();

        } catch (RuleSandboxException e) {
            long elapsed = (System.nanoTime() - start) / 1_000_000;
            log.error("Rule sandbox violation: {} - {}", rule.getRuleId(), e.getMessage());
            return RuleHitResult.builder()
                    .ruleId(rule.getRuleId())
                    .hit(false)
                    .errorMessage(e.getMessage())
                    .executionTimeMs(elapsed)
                    .build();
        } catch (Exception e) {
            long elapsed = (System.nanoTime() - start) / 1_000_000;
            log.error("Rule execution failed: {}", rule.getRuleId(), e);
            return RuleHitResult.builder()
                    .ruleId(rule.getRuleId())
                    .hit(false)
                    .errorMessage(e.getMessage())
                    .executionTimeMs(elapsed)
                    .build();
        }
    }
}
