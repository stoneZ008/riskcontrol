package com.riskcontrol.ruleengine.controller;

import com.riskcontrol.ruleengine.common.ApiResponse;
import com.riskcontrol.ruleengine.model.RuleDefinition;
import com.riskcontrol.ruleengine.model.RuleScene;
import com.riskcontrol.ruleengine.model.RuleSet;
import com.riskcontrol.ruleengine.service.RuleSetService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rule-sets")
@RequiredArgsConstructor
public class RuleSetController {

    private final RuleSetService ruleSetService;

    @GetMapping
    public ApiResponse<List<RuleSet>> listRuleSets(
            @RequestParam(value = "scene", required = false) RuleScene scene) {
        List<RuleSet> result = scene != null
                ? ruleSetService.listByScene(scene)
                : ruleSetService.listRuleSets();
        return ApiResponse.success(result);
    }

    @GetMapping("/{ruleSetId}")
    public ApiResponse<RuleSet> getRuleSet(@PathVariable String ruleSetId) {
        return ApiResponse.success(ruleSetService.getRuleSet(ruleSetId));
    }

    @PostMapping
    public ApiResponse<RuleSet> createRuleSet(@RequestBody RuleSet ruleSet,
                                               @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        return ApiResponse.success(ruleSetService.createRuleSet(ruleSet, operator));
    }

    @PutMapping("/{ruleSetId}")
    public ApiResponse<RuleSet> updateRuleSet(@PathVariable String ruleSetId,
                                               @RequestBody RuleSet ruleSet,
                                               @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        return ApiResponse.success(ruleSetService.updateRuleSet(ruleSetId, ruleSet, operator));
    }

    @DeleteMapping("/{ruleSetId}")
    public ApiResponse<Void> deleteRuleSet(@PathVariable String ruleSetId,
                                            @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleSetService.deleteRuleSet(ruleSetId, operator);
        return ApiResponse.success();
    }

    @PostMapping("/{ruleSetId}/activate")
    public ApiResponse<Void> activateRuleSet(@PathVariable String ruleSetId,
                                              @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleSetService.activateRuleSet(ruleSetId, operator);
        return ApiResponse.success();
    }

    @GetMapping("/{ruleSetId}/rules")
    public ApiResponse<List<RuleDefinition>> getRulesInSet(@PathVariable String ruleSetId) {
        return ApiResponse.success(ruleSetService.getRulesInSet(ruleSetId));
    }

    @PostMapping("/{ruleSetId}/rules/{ruleId}")
    public ApiResponse<Void> assignRule(@PathVariable String ruleSetId,
                                         @PathVariable String ruleId,
                                         @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleSetService.assignRule(ruleSetId, ruleId, operator);
        return ApiResponse.success();
    }

    @DeleteMapping("/{ruleSetId}/rules/{ruleId}")
    public ApiResponse<Void> removeRule(@PathVariable String ruleSetId,
                                         @PathVariable String ruleId,
                                         @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleSetService.removeRule(ruleSetId, ruleId, operator);
        return ApiResponse.success();
    }
}
