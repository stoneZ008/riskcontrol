package com.riskcontrol.feature.model;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

public class FeatureResult implements Serializable {

    private String entityKey;
    private String entityType;
    private Long timestamp;
    private Map<String, String> features;

    public FeatureResult() {
    }

    public FeatureResult(String entityKey, String entityType, Long timestamp, Map<String, String> features) {
        this.entityKey = entityKey;
        this.entityType = entityType;
        this.timestamp = timestamp;
        this.features = features;
    }

    public FeatureResult(String entityKey, String entityType) {
        this.entityKey = entityKey;
        this.entityType = entityType;
        this.timestamp = System.currentTimeMillis();
        this.features = new HashMap<>();
    }

    public void addFeature(String name, Object value) {
        features.put(name, String.valueOf(value));
    }

    public void addFeature(String name, double value) {
        features.put(name, String.valueOf(value));
    }

    public void addFeature(String name, long value) {
        features.put(name, String.valueOf(value));
    }

    public String getRedisKey() {
        return entityType + ":" + entityKey;
    }

    public String getEntityKey() {
        return entityKey;
    }

    public void setEntityKey(String entityKey) {
        this.entityKey = entityKey;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }

    public Map<String, String> getFeatures() {
        return features;
    }

    public void setFeatures(Map<String, String> features) {
        this.features = features;
    }
}
