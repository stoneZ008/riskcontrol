package com.riskcontrol.feature.template;

import com.riskcontrol.feature.model.FeatureDefinition;
import com.riskcontrol.feature.model.FeatureValue;
import com.riskcontrol.feature.model.RiskEvent;
import com.riskcontrol.feature.model.TemplateType;

public interface TemplateHandler<T extends TemplateConfig> {

    TemplateType getType();

    void accumulate(T config, RiskEvent event);

    FeatureValue query(T config, String primaryValue, String secondaryValue);

    T parseConfig(FeatureDefinition definition);

    String buildRedisKey(T config, String primaryValue, String secondaryValue);
}
