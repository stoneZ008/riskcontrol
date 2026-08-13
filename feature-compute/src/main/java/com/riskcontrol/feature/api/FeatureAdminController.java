package com.riskcontrol.feature.api;

import com.google.gson.Gson;
import com.riskcontrol.feature.api.dto.ApiResponse;
import com.riskcontrol.feature.api.dto.FeatureDefinitionRequest;
import com.riskcontrol.feature.engine.ConfigManager;
import com.riskcontrol.feature.model.FeatureDefinition;
import com.riskcontrol.feature.model.FeatureTemplate;
import com.riskcontrol.feature.repository.FeatureDefinitionRepository;
import com.riskcontrol.feature.repository.FeatureTemplateRepository;
import com.riskcontrol.feature.store.RedisStoreMock;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class FeatureAdminController {

    private final FeatureTemplateRepository templateRepo;
    private final FeatureDefinitionRepository definitionRepo;
    private final ConfigManager configManager;
    private final RedisStoreMock redisStoreMock;
    private final Gson gson = new Gson();

    public FeatureAdminController(FeatureTemplateRepository templateRepo,
                                  FeatureDefinitionRepository definitionRepo,
                                  ConfigManager configManager,
                                  RedisStoreMock redisStoreMock) {
        this.templateRepo = templateRepo;
        this.definitionRepo = definitionRepo;
        this.configManager = configManager;
        this.redisStoreMock = redisStoreMock;
    }

    @GetMapping("/templates")
    public ApiResponse<List<FeatureTemplate>> listTemplates() {
        return ApiResponse.success(templateRepo.findAll());
    }

    @GetMapping("/templates/{templateCode}")
    public ApiResponse<FeatureTemplate> getTemplate(@PathVariable String templateCode) {
        return ApiResponse.success(
                templateRepo.findByTemplateCode(templateCode)
                        .orElseThrow(() -> new IllegalStateException("模板不存在: " + templateCode)));
    }

    @GetMapping("/features")
    public ApiResponse<List<FeatureDefinition>> listFeatures() {
        return ApiResponse.success(definitionRepo.findAll());
    }

    @GetMapping("/features/{featureCode}")
    public ApiResponse<FeatureDefinition> getFeature(@PathVariable String featureCode) {
        return ApiResponse.success(
                definitionRepo.findByFeatureCode(featureCode)
                        .orElseThrow(() -> new IllegalStateException("特征定义不存在: " + featureCode)));
    }

    @PostMapping("/features")
    public ApiResponse<FeatureDefinition> createFeature(
            @RequestBody FeatureDefinitionRequest request,
            @RequestHeader(value = "X-Operator", required = false) String operator) {

        FeatureTemplate template = templateRepo.findByTemplateCode(request.getTemplateCode())
                .orElseThrow(() -> new IllegalStateException("模板不存在: " + request.getTemplateCode()));

        FeatureDefinition def = new FeatureDefinition();
        def.setFeatureCode(request.getFeatureCode());
        def.setFeatureName(request.getFeatureName());
        def.setTemplateId(template.getId());
        def.setEventType(template.getEventType());
        def.setScene(request.getScene());
        def.setPrimaryKeyMapping(gson.toJson(request.getPrimaryKeyMapping()));
        def.setSecondaryKeyMappings(request.getSecondaryKeyMappings() != null
                ? gson.toJson(request.getSecondaryKeyMappings()) : null);
        def.setFilterConditions(request.getFilterConditions() != null
                ? gson.toJson(request.getFilterConditions()) : null);
        def.setTimeWindow(request.getTimeWindow());
        def.setWindowType(request.getWindowType() != null ? request.getWindowType() : "SLIDING");
        def.setBucketGranularity(request.getBucketGranularity());
        def.setOutputKeyPattern("feat:count:{featureCode}:{primaryValue}:{secondaryValue}");
        def.setStatus(1);
        def.setVersion(1);
        def.setCreatedBy(operator);

        def = definitionRepo.save(def);
        configManager.invalidate(def.getEventType());
        return ApiResponse.success(def);
    }

    @PutMapping("/features/{featureCode}")
    public ApiResponse<FeatureDefinition> updateFeature(
            @PathVariable String featureCode,
            @RequestBody FeatureDefinitionRequest request) {

        FeatureDefinition def = definitionRepo.findByFeatureCode(featureCode)
                .orElseThrow(() -> new IllegalStateException("特征定义不存在: " + featureCode));

        def.setFeatureName(request.getFeatureName());
        def.setPrimaryKeyMapping(gson.toJson(request.getPrimaryKeyMapping()));
        def.setSecondaryKeyMappings(request.getSecondaryKeyMappings() != null
                ? gson.toJson(request.getSecondaryKeyMappings()) : null);
        def.setFilterConditions(request.getFilterConditions() != null
                ? gson.toJson(request.getFilterConditions()) : null);
        def.setTimeWindow(request.getTimeWindow());
        def.setWindowType(request.getWindowType() != null ? request.getWindowType() : "SLIDING");
        def.setBucketGranularity(request.getBucketGranularity());
        def.setVersion(def.getVersion() + 1);

        def = definitionRepo.save(def);
        configManager.invalidate(def.getEventType());
        return ApiResponse.success(def);
    }

    @DeleteMapping("/features/{featureCode}")
    public ApiResponse<Void> deleteFeature(@PathVariable String featureCode) {
        FeatureDefinition def = definitionRepo.findByFeatureCode(featureCode)
                .orElseThrow(() -> new IllegalStateException("特征定义不存在: " + featureCode));
        String eventType = def.getEventType();
        definitionRepo.delete(def);
        configManager.invalidate(eventType);
        return ApiResponse.success(null);
    }

    @PostMapping("/features/{featureCode}/enable")
    public ApiResponse<FeatureDefinition> enableFeature(@PathVariable String featureCode) {
        FeatureDefinition def = definitionRepo.findByFeatureCode(featureCode)
                .orElseThrow(() -> new IllegalStateException("特征定义不存在: " + featureCode));
        def.setStatus(1);
        def = definitionRepo.save(def);
        configManager.invalidate(def.getEventType());
        return ApiResponse.success(def);
    }

    @PostMapping("/features/{featureCode}/disable")
    public ApiResponse<FeatureDefinition> disableFeature(@PathVariable String featureCode) {
        FeatureDefinition def = definitionRepo.findByFeatureCode(featureCode)
                .orElseThrow(() -> new IllegalStateException("特征定义不存在: " + featureCode));
        def.setStatus(0);
        def = definitionRepo.save(def);
        configManager.invalidate(def.getEventType());
        return ApiResponse.success(def);
    }

    @GetMapping("/debug/features/{featureCode}/inspect")
    public ApiResponse<Map<String, Map<String, String>>> inspect(
            @PathVariable String featureCode) {
        Map<String, Map<String, String>> snapshot = redisStoreMock.snapshot();
        Map<String, Map<String, String>> filtered = new java.util.HashMap<>();
        snapshot.forEach((k, v) -> {
            if (k.contains(featureCode)) {
                filtered.put(k, v);
            }
        });
        return ApiResponse.success(filtered);
    }

    @GetMapping("/debug/store")
    public ApiResponse<Map<String, Map<String, String>>> inspectAll() {
        return ApiResponse.success(redisStoreMock.snapshot());
    }
}
