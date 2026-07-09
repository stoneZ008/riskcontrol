package com.riskcontrol.feature.service;

import com.riskcontrol.feature.config.FeatureServiceProperties;
import com.riskcontrol.feature.model.EntityType;
import com.riskcontrol.feature.model.FeatureMapping;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RealTimeFeatureService {

    private final StringRedisTemplate redisTemplate;
    private final FeatureMappingService mappingService;
    private final FeatureServiceProperties properties;

    public Map<String, Object> fetchRealTimeFeatures(String userId, String deviceId, String ip) {
        List<EntityType> entityTypes = new ArrayList<>(3);
        List<String> entityKeys = new ArrayList<>(3);
        List<FeatureMapping> allMappings = new ArrayList<>(22);
        List<String> allRedisKeys = new ArrayList<>(22);

        collectEntityKeys(EntityType.USER, userId, entityTypes, entityKeys, allMappings, allRedisKeys);
        collectEntityKeys(EntityType.DEVICE, deviceId, entityTypes, entityKeys, allMappings, allRedisKeys);
        collectEntityKeys(EntityType.IP, ip, entityTypes, entityKeys, allMappings, allRedisKeys);

        if (allRedisKeys.isEmpty()) {
            return Map.of();
        }

        Map<String, Object> result = new HashMap<>();
        try {
            List<String> values = batchGet(allRedisKeys);
            for (int i = 0; i < allMappings.size(); i++) {
                String rawValue = values.get(i);
                if (rawValue != null) {
                    FeatureMapping mapping = allMappings.get(i);
                    Object converted = mappingService.convertAndNormalize(mapping, rawValue);
                    result.put(mapping.getOutputKey(), converted);
                }
            }
        } catch (Exception e) {
            log.error("Redis批量获取特征失败, keys={}", allRedisKeys.size(), e);
        }

        return result;
    }

    private void collectEntityKeys(EntityType entityType, String entityKey,
                                    List<EntityType> entityTypes, List<String> entityKeys,
                                    List<FeatureMapping> allMappings, List<String> allRedisKeys) {
        if (entityKey == null || entityKey.isEmpty()) {
            return;
        }
        List<FeatureMapping> mappings = mappingService.getMappingsByEntityType(entityType);
        for (FeatureMapping mapping : mappings) {
            allMappings.add(mapping);
            allRedisKeys.add(buildRedisKey(entityType, entityKey, mapping.getRedisFeatureName()));
        }
    }

    public Map<String, Object> fetchEntityFeatures(EntityType entityType, String entityKey) {
        List<FeatureMapping> mappings = mappingService.getMappingsByEntityType(entityType);
        if (mappings.isEmpty()) {
            return Map.of();
        }

        List<String> redisKeys = new ArrayList<>(mappings.size());
        for (FeatureMapping m : mappings) {
            redisKeys.add(buildRedisKey(entityType, entityKey, m.getRedisFeatureName()));
        }

        Map<String, Object> result = new HashMap<>();
        try {
            List<String> values = batchGet(redisKeys);
            for (int i = 0; i < mappings.size(); i++) {
                String rawValue = values.get(i);
                if (rawValue != null) {
                    FeatureMapping mapping = mappings.get(i);
                    Object converted = mappingService.convertAndNormalize(mapping, rawValue);
                    result.put(mapping.getOutputKey(), converted);
                }
            }
        } catch (Exception e) {
            log.error("Redis批量获取特征失败, entityType={}, entityKey={}", entityType, entityKey, e);
        }

        return result;
    }

    public Object fetchSingleFeature(EntityType entityType, String entityKey, String featureName) {
        String redisKey = buildRedisKey(entityType, entityKey, featureName);
        try {
            String rawValue = redisTemplate.opsForValue().get(redisKey);
            if (rawValue == null) {
                return null;
            }
            FeatureMapping mapping = mappingService.getMapping(featureName);
            if (mapping != null) {
                return mappingService.convertAndNormalize(mapping, rawValue);
            }
            return rawValue;
        } catch (Exception e) {
            log.error("Redis获取单特征失败, key={}", redisKey, e);
            return null;
        }
    }

    private List<String> batchGet(List<String> keys) {
        if (keys.isEmpty()) {
            return List.of();
        }
        if (keys.size() == 1) {
            String value = redisTemplate.opsForValue().get(keys.get(0));
            return value != null ? List.of(value) : List.of((String) null);
        }
        List<String> values = redisTemplate.opsForValue().multiGet(keys);
        if (values == null) {
            values = new ArrayList<>(keys.size());
            for (int i = 0; i < keys.size(); i++) {
                values.add(null);
            }
        }
        return values;
    }

    public String buildRedisKey(EntityType entityType, String entityKey, String featureName) {
        String separator = properties.getRedis().getKeyPrefixSeparator();
        return entityType.getRedisPrefix() + separator + entityKey + separator + featureName;
    }

    public boolean ping() {
        RedisConnection connection = null;
        try {
            connection = redisTemplate.getConnectionFactory().getConnection();
            return Boolean.TRUE.equals(connection.ping());
        } catch (Exception e) {
            return false;
        } finally {
            if (connection != null) {
                try {
                    connection.close();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
