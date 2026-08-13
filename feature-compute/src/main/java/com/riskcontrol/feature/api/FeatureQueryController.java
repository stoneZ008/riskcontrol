package com.riskcontrol.feature.api;

import com.riskcontrol.feature.api.dto.ApiResponse;
import com.riskcontrol.feature.api.dto.FeatureBatchQueryRequest;
import com.riskcontrol.feature.api.dto.FeatureQueryItem;
import com.riskcontrol.feature.engine.FeatureEngine;
import com.riskcontrol.feature.model.FeatureValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/features")
public class FeatureQueryController {

    private final FeatureEngine featureEngine;

    public FeatureQueryController(FeatureEngine featureEngine) {
        this.featureEngine = featureEngine;
    }

    @GetMapping("/{featureCode}")
    public ApiResponse<FeatureValue> queryFeature(
            @PathVariable String featureCode,
            @RequestParam String primaryValue,
            @RequestParam(required = false, defaultValue = "ALL") String secondaryValue) {

        FeatureValue value = featureEngine.query(featureCode, primaryValue, secondaryValue);
        return ApiResponse.success(value);
    }

    @PostMapping("/batch")
    public ApiResponse<List<FeatureValue>> batchQuery(@RequestBody FeatureBatchQueryRequest request) {
        List<FeatureValue> results = request.getQueries().stream()
                .map(q -> featureEngine.query(
                        q.getFeatureCode(),
                        q.getPrimaryValue(),
                        q.getSecondaryValue() != null ? q.getSecondaryValue() : "ALL"))
                .toList();
        return ApiResponse.success(results);
    }
}
