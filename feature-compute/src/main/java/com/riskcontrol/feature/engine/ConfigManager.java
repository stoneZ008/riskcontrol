package com.riskcontrol.feature.engine;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.riskcontrol.feature.model.FeatureDefinition;
import com.riskcontrol.feature.model.FeatureTemplate;
import com.riskcontrol.feature.model.TemplateType;
import com.riskcontrol.feature.repository.FeatureDefinitionRepository;
import com.riskcontrol.feature.repository.FeatureTemplateRepository;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Component
public class ConfigManager {

    private final FeatureDefinitionRepository definitionRepo;
    private final FeatureTemplateRepository templateRepo;

    private final Cache<String, List<FeatureDefinition>> defCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(Duration.ofMinutes(5))
                    .maximumSize(100)
                    .build();

    private final Cache<Long, TemplateType> templateCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(Duration.ofMinutes(5))
                    .maximumSize(200)
                    .build();

    private final Cache<String, FeatureDefinition> codeCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(Duration.ofMinutes(5))
                    .maximumSize(5000)
                    .build();

    public ConfigManager(FeatureDefinitionRepository definitionRepo,
                         FeatureTemplateRepository templateRepo) {
        this.definitionRepo = definitionRepo;
        this.templateRepo = templateRepo;
    }

    public List<FeatureDefinition> getActiveDefinitionsByEventType(String eventType) {
        return defCache.get(eventType, key ->
                definitionRepo.findByEventTypeAndStatus(eventType, 1)
        );
    }

    public TemplateType getTemplateType(Long templateId) {
        return templateCache.get(templateId, key -> {
            FeatureTemplate template = templateRepo.findById(key)
                    .orElseThrow(() -> new IllegalStateException("模板不存在: " + key));
            return template.getTemplateType();
        });
    }

    public FeatureDefinition getDefinition(String featureCode) {
        return codeCache.get(featureCode, key ->
                definitionRepo.findByFeatureCode(key)
                        .orElseThrow(() -> new IllegalStateException("特征定义不存在: " + key))
        );
    }

    public void invalidate(String eventType) {
        defCache.invalidate(eventType);
        codeCache.invalidateAll();
    }

    public void invalidateAll() {
        defCache.invalidateAll();
        codeCache.invalidateAll();
        templateCache.invalidateAll();
    }
}
