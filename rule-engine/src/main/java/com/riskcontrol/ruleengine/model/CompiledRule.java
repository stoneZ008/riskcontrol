package com.riskcontrol.ruleengine.model;

import com.googlecode.aviator.Expression;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CompiledRule {

    private final RuleDefinition definition;
    private final Expression expression;

    public String getRuleId() {
        return definition.getRuleId();
    }

    public String getCacheKey() {
        return definition.getRuleId() + ":" + definition.getCurrentVersion();
    }
}
