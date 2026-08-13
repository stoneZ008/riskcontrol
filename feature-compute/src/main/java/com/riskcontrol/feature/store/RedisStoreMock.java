package com.riskcontrol.feature.store;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
public class RedisStoreMock implements FeatureStore {

    private final ConcurrentHashMap<String, Map<String, String>> hashStore = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> expireStore = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "redis-mock-cleaner");
        t.setDaemon(true);
        return t;
    });

    public RedisStoreMock() {
        cleaner.scheduleAtFixedRate(this::cleanExpired, 1, 1, TimeUnit.SECONDS);
    }

    @Override
    public void hashIncrement(String key, String field, long delta) {
        hashStore.compute(key, (k, hash) -> {
            if (hash == null) {
                hash = new HashMap<>();
            }
            long current = 0;
            String existing = hash.get(field);
            if (existing != null) {
                current = Long.parseLong(existing);
            }
            hash.put(field, String.valueOf(current + delta));
            return hash;
        });
    }

    @Override
    public void hashIncrementFloat(String key, String field, double delta) {
        hashStore.compute(key, (k, hash) -> {
            if (hash == null) {
                hash = new HashMap<>();
            }
            double current = 0;
            String existing = hash.get(field);
            if (existing != null) {
                current = Double.parseDouble(existing);
            }
            hash.put(field, String.valueOf(current + delta));
            return hash;
        });
    }

    @Override
    public Map<String, String> hashGetAll(String key) {
        Map<String, String> hash = hashStore.get(key);
        if (hash == null) {
            return Map.of();
        }
        return new HashMap<>(hash);
    }

    @Override
    public void expire(String key, Duration ttl) {
        expireStore.put(key, System.currentTimeMillis() + ttl.toMillis());
    }

    @Override
    public String hashGet(String key, String field) {
        Map<String, String> hash = hashStore.get(key);
        if (hash == null) {
            return null;
        }
        return hash.get(field);
    }

    @Override
    public void hashPut(String key, String field, String value) {
        hashStore.compute(key, (k, hash) -> {
            if (hash == null) {
                hash = new HashMap<>();
            }
            hash.put(field, value);
            return hash;
        });
    }

    @Override
    public boolean delete(String key) {
        hashStore.remove(key);
        expireStore.remove(key);
        return true;
    }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        expireStore.entrySet().removeIf(entry -> {
            if (entry.getValue() <= now) {
                hashStore.remove(entry.getKey());
                return true;
            }
            return false;
        });
    }

    public void clear() {
        hashStore.clear();
        expireStore.clear();
    }

    public Map<String, Map<String, String>> snapshot() {
        Map<String, Map<String, String>> snap = new HashMap<>();
        hashStore.forEach((k, v) -> snap.put(k, new HashMap<>(v)));
        return snap;
    }
}
