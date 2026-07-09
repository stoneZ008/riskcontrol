package com.riskcontrol.ruleengine.model;

import lombok.Data;

import java.util.HashMap;
import java.util.Map;

@Data
public class FeatureContext {

    private final Map<String, Object> env = new HashMap<>();

    public FeatureContext put(String key, Object value) {
        env.put(key, value);
        return this;
    }

    public FeatureContext putNested(String prefix, String key, Object value) {
        String fullKey = prefix + "." + key;
        env.put(fullKey, value);
        return this;
    }

    public FeatureContext putUser(String key, Object value) {
        return putNested("user", key, value);
    }

    public FeatureContext putRealTime(String key, Object value) {
        return putNested("real_time", key, value);
    }

    public FeatureContext putOffline(String key, Object value) {
        return putNested("offline", key, value);
    }

    public FeatureContext putDevice(String key, Object value) {
        return putNested("device", key, value);
    }

    public Map<String, Object> getEnv() {
        return env;
    }

    public Object get(String key) {
        return env.get(key);
    }

    public static FeatureContext of(Map<String, Object> data) {
        FeatureContext ctx = new FeatureContext();
        ctx.env.putAll(data);
        return ctx;
    }
}
