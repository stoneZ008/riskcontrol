package com.riskcontrol.admin.controller;

import com.riskcontrol.admin.client.RuleEngineClient;
import com.riskcontrol.admin.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rule-sets")
@RequiredArgsConstructor
public class RuleSetProxyController {

    private final RuleEngineClient ruleEngineClient;

    @GetMapping
    public String listRuleSets(@RequestParam(value = "scene", required = false) String scene) {
        if (scene != null && !scene.isBlank()) {
            return ruleEngineClient.listRuleSets() != null
                    ? ruleEngineClient.listRuleSets()
                    : "[]";
        }
        return ruleEngineClient.listRuleSets();
    }

    @GetMapping("/{ruleSetId}")
    public String getRuleSet(@PathVariable String ruleSetId) {
        return ruleEngineClient.getRuleSet(ruleSetId);
    }

    @PostMapping
    public String createRuleSet(@RequestBody String body,
                                 @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        return ruleEngineClient.createRuleSet(body, operator);
    }

    @PutMapping("/{ruleSetId}")
    public String updateRuleSet(@PathVariable String ruleSetId,
                                 @RequestBody String body,
                                 @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        return ruleEngineClient.updateRuleSet(ruleSetId, body, operator);
    }

    @DeleteMapping("/{ruleSetId}")
    public ApiResponse<Void> deleteRuleSet(@PathVariable String ruleSetId,
                                            @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleEngineClient.deleteRuleSet(ruleSetId, operator);
        return ApiResponse.success();
    }

    @GetMapping("/{ruleSetId}/rules")
    public String getRulesInSet(@PathVariable String ruleSetId) {
        return ruleEngineClient.getRulesInSet(ruleSetId);
    }

    @PostMapping("/{ruleSetId}/rules/{ruleId}")
    public ApiResponse<Void> assignRule(@PathVariable String ruleSetId,
                                         @PathVariable String ruleId,
                                         @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleEngineClient.assignRule(ruleSetId, ruleId, operator);
        return ApiResponse.success();
    }

    @DeleteMapping("/{ruleSetId}/rules/{ruleId}")
    public ApiResponse<Void> removeRule(@PathVariable String ruleSetId,
                                         @PathVariable String ruleId,
                                         @RequestHeader(value = "X-Operator", defaultValue = "anonymous") String operator) {
        ruleEngineClient.removeRule(ruleSetId, ruleId, operator);
        return ApiResponse.success();
    }
}
