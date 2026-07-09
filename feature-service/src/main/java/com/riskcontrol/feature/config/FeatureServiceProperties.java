package com.riskcontrol.feature.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Data
@Configuration
@ConfigurationProperties(prefix = "feature-service")
public class FeatureServiceProperties {

    private RedisConfig redis = new RedisConfig();
    private CacheProperties cache = new CacheProperties();
    private DegradationConfig degradation = new DegradationConfig();
    private DerivedConfig derived = new DerivedConfig();
    private ThreadPoolConfig threadPool = new ThreadPoolConfig();
    private int requestTimeoutMs = 100;
    private List<MappingDef> mappings = new ArrayList<>();

    @Data
    public static class RedisConfig {
        private String keyPrefixSeparator = ":";
        private int featureTtlSeconds = 3600;
    }

    @Data
    public static class CacheProperties {
        private int offlineTtlSeconds = 300;
        private int realtimeSnapshotTtlSeconds = 60;
        private int maxSize = 100000;
    }

    @Data
    public static class DegradationConfig {
        private boolean enabled = true;
        private int errorThreshold = 10;
        private double errorRateThreshold = 0.5;
        private int recoveryTimeSeconds = 30;
        private java.util.Map<String, Object> defaultValues = new java.util.HashMap<>();
    }

    @Data
    public static class DerivedConfig {
        private int newDeviceThresholdHours = 24;
    }

    @Data
    public static class ThreadPoolConfig {
        private int corePoolSize = 8;
        private int maxPoolSize = 32;
        private int queueCapacity = 200;
        private String threadNamePrefix = "feature-fetch-";
    }

    @Data
    public static class MappingDef {
        private String entityType;
        private String redisFeatureName;
        private String outputKey;
        private String featureType = "STRING";
        private String normalizeRule = "NONE";
    }
}
