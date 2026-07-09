package com.riskcontrol.feature.controller;

import com.riskcontrol.feature.common.ApiResponse;
import com.riskcontrol.feature.degradation.FeatureDegradationManager;
import com.riskcontrol.feature.model.EntityType;
import com.riskcontrol.feature.model.FeatureQueryRequest;
import com.riskcontrol.feature.model.FeatureQueryResponse;
import com.riskcontrol.feature.service.FeatureAssemblyService;
import com.riskcontrol.feature.service.RealTimeFeatureService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/features")
@RequiredArgsConstructor
public class FeatureController {

    private final FeatureAssemblyService assemblyService;
    private final RealTimeFeatureService realTimeFeatureService;
    private final FeatureDegradationManager degradationManager;

    @PostMapping("/query")
    public ApiResponse<FeatureQueryResponse> query(@Valid @RequestBody FeatureQueryRequest request) {
        if (request.getTraceId() == null || request.getTraceId().isEmpty()) {
            request.setTraceId(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        }
        log.debug("[{}] 特征查询请求: userId={}, deviceId={}, ip={}",
                request.getTraceId(), request.getUserId(), request.getDeviceId(), request.getIp());
        FeatureQueryResponse response = assemblyService.assemble(request);
        return ApiResponse.success(response);
    }

    @GetMapping("/{entityType}/{entityId}")
    public ApiResponse<Map<String, Object>> getEntityFeatures(
            @PathVariable String entityType,
            @PathVariable String entityId) {
        EntityType type = EntityType.fromString(entityType);
        Map<String, Object> features = realTimeFeatureService.fetchEntityFeatures(type, entityId);
        return ApiResponse.success(features);
    }

    @GetMapping("/{entityType}/{entityId}/{featureName}")
    public ApiResponse<Map<String, Object>> getSingleFeature(
            @PathVariable String entityType,
            @PathVariable String entityId,
            @PathVariable String featureName) {
        EntityType type = EntityType.fromString(entityType);
        String redisKey = realTimeFeatureService.buildRedisKey(type, entityId, featureName);
        Object value = realTimeFeatureService.fetchSingleFeature(type, entityId, featureName);
        Map<String, Object> result = new HashMap<>();
        result.put("featureName", featureName);
        result.put("entityType", type.name());
        result.put("entityId", entityId);
        result.put("redisKey", redisKey);
        result.put("value", value);
        return ApiResponse.success(result);
    }

    @GetMapping("/health/redis")
    public ApiResponse<Map<String, Object>> redisHealth() {
        Map<String, Object> result = new HashMap<>();
        result.put("redisConnected", realTimeFeatureService.ping());
        return ApiResponse.success(result);
    }

    @GetMapping("/health/degradation")
    public ApiResponse<Map<String, Object>> degradationHealth() {
        Map<String, Object> result = new HashMap<>();
        result.put("circuitState", degradationManager.getState());
        return ApiResponse.success(result);
    }
}
