package com.riskcontrol.feature.engine;

import com.riskcontrol.feature.model.FeatureDefinition;
import com.riskcontrol.feature.model.FeatureValue;
import com.riskcontrol.feature.model.RiskEvent;
import com.riskcontrol.feature.model.TemplateType;
import com.riskcontrol.feature.template.TemplateConfig;
import com.riskcontrol.feature.template.TemplateHandler;
import com.riskcontrol.feature.template.TemplateRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class FeatureEngine {

    private static final Logger log = LoggerFactory.getLogger(FeatureEngine.class);

    private final TemplateRegistry templateRegistry;
    private final ConfigManager configManager;

    public FeatureEngine(TemplateRegistry templateRegistry, ConfigManager configManager) {
        this.templateRegistry = templateRegistry;
        this.configManager = configManager;
    }

    public ProcessResult process(RiskEvent event) {
        long start = System.currentTimeMillis();
        List<FeatureDefinition> definitions =
                configManager.getActiveDefinitionsByEventType(event.getEventType());

        List<String> matchedFeatures = new ArrayList<>();
        for (FeatureDefinition def : definitions) {
            try {
                processFeature(def, event);
                matchedFeatures.add(def.getFeatureCode());
            } catch (Exception e) {
                log.error("特征计算失败 featureCode={} eventId={}",
                        def.getFeatureCode(), event.getEventId(), e);
            }
        }

        return new ProcessResult(matchedFeatures, matchedFeatures.size(),
                System.currentTimeMillis() - start);
    }

    @SuppressWarnings("unchecked")
    private void processFeature(FeatureDefinition def, RiskEvent event) {
        TemplateType templateType = configManager.getTemplateType(def.getTemplateId());
        TemplateHandler<TemplateConfig> handler = templateRegistry.getHandler(templateType);
        TemplateConfig config = handler.parseConfig(def);
        handler.accumulate(config, event);
    }

    public FeatureValue query(String featureCode, String primaryValue, String secondaryValue) {
        FeatureDefinition def = configManager.getDefinition(featureCode);
        TemplateType templateType = configManager.getTemplateType(def.getTemplateId());
        TemplateHandler<TemplateConfig> handler = templateRegistry.getHandler(templateType);
        TemplateConfig config = handler.parseConfig(def);
        return handler.query(config, primaryValue, secondaryValue);
    }

    public record ProcessResult(
            List<String> matchedFeatures,
            int processedCount,
            long latencyMs
    ) {
    }
}
