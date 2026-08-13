package com.riskcontrol.feature.template;

public abstract class AbstractTemplateHandler<T extends TemplateConfig>
        implements TemplateHandler<T> {

    protected String resolveKeyPattern(String pattern, String featureCode,
                                       String primaryValue, String secondaryValue) {
        return pattern
                .replace("{featureCode}", featureCode)
                .replace("{primaryValue}", primaryValue)
                .replace("{secondaryValue}", secondaryValue);
    }
}
