package com.riskcontrol.feature.store;

import java.time.Duration;
import java.util.Map;

public interface FeatureStore {

    void hashIncrement(String key, String field, long delta);

    void hashIncrementFloat(String key, String field, double delta);

    Map<String, String> hashGetAll(String key);

    void expire(String key, Duration ttl);

    String hashGet(String key, String field);

    void hashPut(String key, String field, String value);

    boolean delete(String key);
}
