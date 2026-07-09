package com.riskcontrol.trade.model;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 特征上下文
 * <p>
 * 承载从各特征源（实时Redis/离线HBase/请求参数）获取的特征值，
 * 供规则引擎和模型服务使用。同一请求内特征只查询一次，通过此对象复用。
 */
public class FeatureContext {

    private final Map<String, Object> features = new ConcurrentHashMap<>();

    public FeatureContext put(String key, Object value) {
        features.put(key, value);
        return this;
    }

    public Object get(String key) {
        return features.get(key);
    }

    public <T> T get(String key, Class<T> type) {
        Object value = features.get(key);
        return value != null ? type.cast(value) : null;
    }

    public boolean containsKey(String key) {
        return features.containsKey(key);
    }

    public Map<String, Object> toMap() {
        return Map.copyOf(features);
    }

    /**
     * 转换为模型服务所需的特征向量（double 数组）
     */
    public double[] toVector() {
        return features.values().stream()
                .filter(v -> v instanceof Number)
                .mapToDouble(v -> ((Number) v).doubleValue())
                .toArray();
    }

    public static FeatureContext of(Map<String, Object> map) {
        FeatureContext ctx = new FeatureContext();
        if (map != null) {
            map.forEach(ctx::put);
        }
        return ctx;
    }
}
