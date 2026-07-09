package com.riskcontrol.feature.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureMapping {

    private EntityType entityType;

    private String redisFeatureName;

    private String outputKey;

    private FeatureType featureType;

    private NormalizeRule normalizeRule;

    public enum FeatureType {
        LONG,
        DOUBLE,
        INT,
        BOOLEAN,
        STRING
    }

    public enum NormalizeRule {
        NONE,
        DIVIDE_100,
        TO_BOOLEAN
    }

    public static FeatureMapping of(EntityType entityType, String redisFeatureName, String outputKey,
                                     FeatureType featureType, NormalizeRule normalizeRule) {
        return new FeatureMapping(entityType, redisFeatureName, outputKey, featureType, normalizeRule);
    }

    public static FeatureMapping of(EntityType entityType, String redisFeatureName, String outputKey,
                                     FeatureType featureType) {
        return new FeatureMapping(entityType, redisFeatureName, outputKey, featureType, NormalizeRule.NONE);
    }
}
