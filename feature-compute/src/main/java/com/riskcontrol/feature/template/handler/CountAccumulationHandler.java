package com.riskcontrol.feature.template.handler;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.riskcontrol.feature.model.FeatureDefinition;
import com.riskcontrol.feature.model.FeatureValue;
import com.riskcontrol.feature.model.RiskEvent;
import com.riskcontrol.feature.model.TemplateType;
import com.riskcontrol.feature.store.FeatureStore;
import com.riskcontrol.feature.template.AbstractTemplateHandler;
import com.riskcontrol.feature.template.config.CountAccumulationConfig;
import com.riskcontrol.feature.template.config.CountAccumulationConfig.AttributeMapping;
import com.riskcontrol.feature.template.config.CountAccumulationConfig.FilterCondition;
import org.springframework.stereotype.Component;

import java.lang.reflect.Type;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class CountAccumulationHandler
        extends AbstractTemplateHandler<CountAccumulationConfig> {

    private final FeatureStore featureStore;
    private final Gson gson = new Gson();

    private static final Type MAPPING_LIST_TYPE = new TypeToken<List<AttributeMapping>>() {}.getType();
    private static final Type FILTER_LIST_TYPE = new TypeToken<List<FilterCondition>>() {}.getType();

    public CountAccumulationHandler(FeatureStore featureStore) {
        this.featureStore = featureStore;
    }

    @Override
    public TemplateType getType() {
        return TemplateType.COUNT_ACCUMULATION;
    }

    @Override
    public void accumulate(CountAccumulationConfig config, RiskEvent event) {
        String primaryValue = config.getPrimaryKey().extract(event);
        String secondaryValue = extractSecondaryValues(config, event);

        if (!evaluateFilters(config.getFilterConditions(), event)) {
            return;
        }

        long eventTs = event.getTimestamp() / 1000;
        long bucketTs = (eventTs / config.getBucketGranularitySeconds())
                * config.getBucketGranularitySeconds();

        String redisKey = buildRedisKey(config, primaryValue, secondaryValue);
        String bucketField = String.valueOf(bucketTs);

        featureStore.hashIncrement(redisKey, bucketField, 1);

        long ttl = config.getTimeWindowSeconds() + config.getBucketGranularitySeconds();
        featureStore.expire(redisKey, Duration.ofSeconds(ttl));
    }

    @Override
    public FeatureValue query(CountAccumulationConfig config,
                              String primaryValue, String secondaryValue) {
        String redisKey = buildRedisKey(config, primaryValue, secondaryValue);

        Map<String, String> buckets = featureStore.hashGetAll(redisKey);
        if (buckets.isEmpty()) {
            return FeatureValue.of(config.getFeatureCode(), primaryValue, secondaryValue, 0L);
        }

        long now = System.currentTimeMillis() / 1000;
        long windowStart = now - config.getTimeWindowSeconds();

        long totalCount = buckets.entrySet().stream()
                .filter(e -> Long.parseLong(e.getKey()) >= windowStart)
                .mapToLong(e -> Long.parseLong(e.getValue()))
                .sum();

        return FeatureValue.of(config.getFeatureCode(), primaryValue, secondaryValue, totalCount);
    }

    @Override
    public String buildRedisKey(CountAccumulationConfig config,
                                String primaryValue, String secondaryValue) {
        return resolveKeyPattern(config.getOutputKeyPattern(),
                config.getFeatureCode(), primaryValue, secondaryValue);
    }

    @Override
    public CountAccumulationConfig parseConfig(FeatureDefinition def) {
        CountAccumulationConfig config = new CountAccumulationConfig();
        config.setFeatureCode(def.getFeatureCode());

        config.setPrimaryKey(gson.fromJson(
                def.getPrimaryKeyMapping(), AttributeMapping.class));

        if (def.getSecondaryKeyMappings() != null && !def.getSecondaryKeyMappings().isBlank()) {
            config.setSecondaryKeys(gson.fromJson(
                    def.getSecondaryKeyMappings(), MAPPING_LIST_TYPE));
        }

        if (def.getFilterConditions() != null && !def.getFilterConditions().isBlank()) {
            config.setFilterConditions(gson.fromJson(
                    def.getFilterConditions(), FILTER_LIST_TYPE));
        }

        config.setTimeWindowSeconds(def.getTimeWindow());
        config.setWindowType(CountAccumulationConfig.WindowType.valueOf(def.getWindowType()));
        config.setBucketGranularitySeconds(def.getBucketGranularity());
        config.setOutputKeyPattern(def.getOutputKeyPattern());
        return config;
    }

    private boolean evaluateFilters(List<FilterCondition> conditions, RiskEvent event) {
        if (conditions == null || conditions.isEmpty()) {
            return true;
        }
        for (FilterCondition condition : conditions) {
            boolean result = condition.evaluate(event.getPayload());
            if ("OR".equalsIgnoreCase(condition.getLogic())) {
                if (result) {
                    return true;
                }
            } else {
                if (!result) {
                    return false;
                }
            }
        }
        return true;
    }

    private String extractSecondaryValues(CountAccumulationConfig config, RiskEvent event) {
        if (config.getSecondaryKeys() == null || config.getSecondaryKeys().isEmpty()) {
            return "ALL";
        }
        return config.getSecondaryKeys().stream()
                .map(key -> key.extract(event))
                .collect(Collectors.joining(":"));
    }
}
