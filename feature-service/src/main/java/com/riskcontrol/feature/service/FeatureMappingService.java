package com.riskcontrol.feature.service;

import com.riskcontrol.feature.model.EntityType;
import com.riskcontrol.feature.model.FeatureMapping;
import com.riskcontrol.feature.model.FeatureMapping.FeatureType;
import com.riskcontrol.feature.model.FeatureMapping.NormalizeRule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class FeatureMappingService {

    private final List<FeatureMapping> featureMappings;
    private final Map<String, FeatureMapping> mappingByRedisName;
    private final Map<EntityType, List<FeatureMapping>> mappingByEntityType;

    public FeatureMappingService(List<FeatureMapping> featureMappings,
                                  Map<String, FeatureMapping> mappingByRedisName,
                                  Map<EntityType, List<FeatureMapping>> mappingByEntityType) {
        this.featureMappings = featureMappings;
        this.mappingByRedisName = mappingByRedisName;
        this.mappingByEntityType = mappingByEntityType;
    }

    public FeatureMapping getMapping(String redisFeatureName) {
        return mappingByRedisName.get(redisFeatureName);
    }

    public Object convertAndNormalize(FeatureMapping mapping, String rawValue) {
        if (rawValue == null) {
            return null;
        }
        Object converted = convertType(rawValue, mapping.getFeatureType());
        return applyNormalization(converted, mapping.getNormalizeRule());
    }

    private Object convertType(String rawValue, FeatureType featureType) {
        if (rawValue == null || rawValue.isEmpty()) {
            return null;
        }
        try {
            return switch (featureType) {
                case LONG -> Long.parseLong(rawValue);
                case DOUBLE -> Double.parseDouble(rawValue);
                case INT -> Integer.parseInt(rawValue);
                case BOOLEAN -> parseBoolean(rawValue);
                case STRING -> rawValue;
            };
        } catch (NumberFormatException e) {
            log.warn("特征值类型转换失败, value={}, type={}", rawValue, featureType);
            return rawValue;
        }
    }

    private Object applyNormalization(Object value, NormalizeRule rule) {
        if (value == null || rule == null || rule == NormalizeRule.NONE) {
            return value;
        }
        return switch (rule) {
            case DIVIDE_100 -> {
                if (value instanceof Number n) {
                    yield n.doubleValue() / 100.0;
                }
                yield value;
            }
            case TO_BOOLEAN -> {
                if (value instanceof Number n) {
                    yield n.intValue() != 0;
                }
                if (value instanceof String s) {
                    yield parseBoolean(s);
                }
                yield value;
            }
            case NONE -> value;
        };
    }

    private boolean parseBoolean(String value) {
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    public List<FeatureMapping> getMappingsByEntityType(EntityType entityType) {
        return mappingByEntityType.getOrDefault(entityType, List.of());
    }

    public Map<String, FeatureMapping> getMappingMap() {
        return mappingByRedisName;
    }
}
