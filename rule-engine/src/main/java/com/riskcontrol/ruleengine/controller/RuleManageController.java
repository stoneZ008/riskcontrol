package com.riskcontrol.ruleengine.controller;

import com.riskcontrol.ruleengine.common.ApiResponse;
import com.riskcontrol.ruleengine.model.*;
import com.riskcontrol.ruleengine.service.RuleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rules")
@RequiredArgsConstructor
public class RuleManageController {

    private final RuleService ruleService;

    @PostMapping
    public ApiResponse<RuleDefinition> createRule(@RequestBody RuleDefinition rule,
                                                   @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        return ApiResponse.success(ruleService.createRule(rule, operator));
    }

    @PutMapping("/{ruleId}")
    public ApiResponse<RuleDefinition> updateRule(@PathVariable String ruleId,
                                                   @RequestBody RuleDefinition rule,
                                                   @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        return ApiResponse.success(ruleService.updateRule(ruleId, rule, operator));
    }

    @PostMapping("/{ruleId}/publish")
    public ApiResponse<Void> publishRule(@PathVariable String ruleId,
                                          @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleService.publishRule(ruleId, operator);
        return ApiResponse.success();
    }

    @PostMapping("/{ruleId}/rollback/{version}")
    public ApiResponse<Void> rollbackRule(@PathVariable String ruleId,
                                           @PathVariable int version,
                                           @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleService.rollbackRule(ruleId, version, operator);
        return ApiResponse.success();
    }

    @DeleteMapping("/{ruleId}")
    public ApiResponse<Void> deleteRule(@PathVariable String ruleId,
                                         @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleService.deleteRule(ruleId, operator);
        return ApiResponse.success();
    }

    @GetMapping
    public ApiResponse<List<RuleDefinition>> listRules() {
        return ApiResponse.success(ruleService.listRules());
    }

    @GetMapping("/scene/{scene}")
    public ApiResponse<List<RuleDefinition>> listByScene(@PathVariable RuleScene scene) {
        return ApiResponse.success(ruleService.listRulesByScene(scene));
    }

    @GetMapping("/{ruleId}")
    public ApiResponse<RuleDefinition> getRule(@PathVariable String ruleId) {
        return ApiResponse.success(ruleService.getRule(ruleId));
    }

    @PostMapping("/reload")
    public ApiResponse<Void> reloadAll() {
        ruleService.reloadAllRules();
        return ApiResponse.success();
    }
}
