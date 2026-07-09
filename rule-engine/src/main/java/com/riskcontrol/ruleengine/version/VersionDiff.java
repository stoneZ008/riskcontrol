package com.riskcontrol.ruleengine.version;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class VersionDiff {

    private String ruleId;
    private int fromVersion;
    private int toVersion;
    private List<FieldChange> changes = new ArrayList<>();

    public void addChange(String field, String oldValue, String newValue) {
        changes.add(new FieldChange(field, oldValue, newValue));
    }

    public boolean hasChanges() {
        return !changes.isEmpty();
    }

    public record FieldChange(String field, String oldValue, String newValue) {}
}
