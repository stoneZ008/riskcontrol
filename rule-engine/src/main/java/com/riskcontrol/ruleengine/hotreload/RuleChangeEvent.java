package com.riskcontrol.ruleengine.hotreload;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class RuleChangeEvent {
    public enum ChangeType {
        CREATE,
        UPDATE,
        DELETE,
        PUBLISH,
        ROLLBACK,
        GRAY_UPDATE
    }

    private final String ruleId;
    private final ChangeType changeType;
    private final int fromVersion;
    private final int toVersion;
    private final String operator;
}
