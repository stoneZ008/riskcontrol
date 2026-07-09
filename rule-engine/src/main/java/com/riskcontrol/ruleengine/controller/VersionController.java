package com.riskcontrol.ruleengine.controller;

import com.riskcontrol.ruleengine.common.ApiResponse;
import com.riskcontrol.ruleengine.repository.AuditLogEntity;
import com.riskcontrol.ruleengine.repository.RuleVersionEntity;
import com.riskcontrol.ruleengine.version.VersionDiff;
import com.riskcontrol.ruleengine.version.VersionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/versions")
@RequiredArgsConstructor
public class VersionController {

    private final VersionManager versionManager;

    @GetMapping("/{ruleId}")
    public ApiResponse<List<RuleVersionEntity>> listVersions(@PathVariable String ruleId) {
        return ApiResponse.success(versionManager.getVersions(ruleId));
    }

    @GetMapping("/{ruleId}/{version}")
    public ApiResponse<RuleVersionEntity> getVersion(@PathVariable String ruleId,
                                                      @PathVariable int version) {
        return ApiResponse.success(versionManager.getVersion(ruleId, version));
    }

    @GetMapping("/{ruleId}/diff/{v1}/{v2}")
    public ApiResponse<VersionDiff> diff(@PathVariable String ruleId,
                                          @PathVariable int v1,
                                          @PathVariable int v2) {
        return ApiResponse.success(versionManager.diff(ruleId, v1, v2));
    }

    @GetMapping("/{ruleId}/audit")
    public ApiResponse<List<AuditLogEntity>> auditLogs(@PathVariable String ruleId) {
        return ApiResponse.success(versionManager.getAuditLogs(ruleId));
    }
}
