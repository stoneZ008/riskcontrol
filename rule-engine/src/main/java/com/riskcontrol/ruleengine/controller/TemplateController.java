package com.riskcontrol.ruleengine.controller;

import com.riskcontrol.ruleengine.common.ApiResponse;
import com.riskcontrol.ruleengine.template.RuleTemplate;
import com.riskcontrol.ruleengine.template.TemplateRegistry;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateRegistry templateRegistry;

    @GetMapping
    public ApiResponse<List<RuleTemplate>> list() {
        return ApiResponse.success(templateRegistry.list());
    }

    @GetMapping("/{templateId}")
    public ApiResponse<RuleTemplate> get(@PathVariable String templateId) {
        return ApiResponse.success(templateRegistry.get(templateId));
    }

    @PostMapping("/{templateId}/instantiate")
    public ApiResponse<RuleTemplate> instantiate(@PathVariable String templateId,
                                                   @RequestBody InstantiateRequest request) {
        return ApiResponse.success(templateRegistry.instantiate(templateId, request.getPlaceholders()));
    }

    @Data
    public static class InstantiateRequest {
        private Map<String, String> placeholders;
    }
}
