package com.riskcontrol.ruleengine.version;

import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.repository.AuditLogEntity;
import com.riskcontrol.ruleengine.repository.AuditLogRepository;
import com.riskcontrol.ruleengine.repository.RuleVersionEntity;
import com.riskcontrol.ruleengine.repository.VersionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class VersionManager {

    private final VersionRepository versionRepository;
    private final AuditLogRepository auditLogRepository;

    public RuleVersionEntity createVersion(String ruleId, int version, String ruleName,
                                           String expression, String features,
                                           ActionType actionType, String actionDetail,
                                           int priority, int grayPercent,
                                           String changeDescription, String operator) {
        RuleVersionEntity entity = RuleVersionEntity.builder()
                .ruleId(ruleId)
                .version(version)
                .ruleName(ruleName)
                .expression(expression)
                .features(features)
                .actionType(actionType)
                .actionDetail(actionDetail)
                .priority(priority)
                .grayPercent(grayPercent)
                .status(com.riskcontrol.ruleengine.model.RuleStatus.ARCHIVED)
                .changeDescription(changeDescription)
                .createdBy(operator)
                .createdAt(LocalDateTime.now())
                .build();

        RuleVersionEntity saved = versionRepository.save(entity);
        log.info("Version created: {} v{}", ruleId, version);

        audit(ruleId, "VERSION_CREATE", operator, null, version, changeDescription);

        return saved;
    }

    public List<RuleVersionEntity> getVersions(String ruleId) {
        return versionRepository.findByRuleIdOrderByVersionDesc(ruleId);
    }

    public RuleVersionEntity getVersion(String ruleId, int version) {
        return versionRepository.findByRuleIdAndVersion(ruleId, version)
                .orElseThrow(() -> new IllegalArgumentException("Version not found: " + ruleId + " v" + version));
    }

    public VersionDiff diff(String ruleId, int v1, int v2) {
        RuleVersionEntity old = getVersion(ruleId, v1);
        RuleVersionEntity newVer = getVersion(ruleId, v2);

        VersionDiff diff = new VersionDiff();
        diff.setRuleId(ruleId);
        diff.setFromVersion(v1);
        diff.setToVersion(v2);

        if (!old.getExpression().equals(newVer.getExpression())) {
            diff.addChange("expression", old.getExpression(), newVer.getExpression());
        }
        if (old.getPriority() != newVer.getPriority()) {
            diff.addChange("priority", String.valueOf(old.getPriority()), String.valueOf(newVer.getPriority()));
        }
        if (old.getActionType() != newVer.getActionType()) {
            diff.addChange("action_type", old.getActionType().name(), newVer.getActionType().name());
        }
        if (old.getGrayPercent() != newVer.getGrayPercent()) {
            diff.addChange("gray_percent", String.valueOf(old.getGrayPercent()), String.valueOf(newVer.getGrayPercent()));
        }

        return diff;
    }

    public void audit(String ruleId, String action, String operator,
                      Integer fromVersion, Integer toVersion, String detail) {
        AuditLogEntity log = AuditLogEntity.builder()
                .ruleId(ruleId)
                .action(action)
                .operator(operator)
                .fromVersion(fromVersion)
                .toVersion(toVersion)
                .detail(detail)
                .createdAt(LocalDateTime.now())
                .build();
        auditLogRepository.save(log);
    }

    public List<AuditLogEntity> getAuditLogs(String ruleId) {
        return auditLogRepository.findByRuleIdOrderByCreatedAtDesc(ruleId);
    }

    public int getLatestVersion(String ruleId) {
        List<RuleVersionEntity> versions = versionRepository.findByRuleIdOrderByVersionDesc(ruleId);
        if (versions.isEmpty()) return 0;
        return versions.get(0).getVersion();
    }
}
