package com.riskcontrol.ruleengine.controller;

import com.riskcontrol.ruleengine.common.ApiResponse;
import com.riskcontrol.ruleengine.model.DecisionResult;
import com.riskcontrol.ruleengine.model.FeatureContext;
import com.riskcontrol.ruleengine.model.RuleHitResult;
import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.service.RuleService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/rules")
@RequiredArgsConstructor
public class RuleExecuteController {

    private final RuleService ruleService;

    @PostMapping("/execute")
    public ApiResponse<DecisionResult> execute(@RequestBody ExecuteRequest request) {
        FeatureContext context = FeatureContext.of(request.getFeatures());
        DecisionResult result = ruleService.execute(request.getScene(), request.getRuleSetId(), context);
        return ApiResponse.success(result);
    }

    @PostMapping("/test")
    public ApiResponse<RuleHitResult> testRule(@RequestBody TestRequest request) {
        FeatureContext context = FeatureContext.of(request.getFeatures());
        RuleHitResult result = ruleService.testRule(request.getExpression(), context);
        return ApiResponse.success(result);
    }

    @Data
    public static class ExecuteRequest {
        private RuleScene scene;
        private String ruleSetId;
        private Map<String, Object> features;
    }

    @Data
    public static class TestRequest {
        private String expression;
        private Map<String, Object> features;
    }
}
