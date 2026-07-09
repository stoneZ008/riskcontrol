package com.riskcontrol.ruleengine.dag;

import com.riskcontrol.ruleengine.model.*;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

@Data
@Slf4j
public class DagNode {

    private final String id;
    private final String label;
    private final List<RuleDefinition> rules;
    private final List<DagNode> children;
    private DagNodeType type;
    private String routingFeature;
    private Object routingValue;

    public enum DagNodeType {
        ROOT,
        ROUTE,
        RULE_SET
    }

    public DagNode(String id, String label, DagNodeType type) {
        this.id = id;
        this.label = label;
        this.type = type;
        this.rules = new ArrayList<>();
        this.children = new ArrayList<>();
    }

    public void addRule(RuleDefinition rule) {
        this.rules.add(rule);
    }

    public void addChild(DagNode child) {
        this.children.add(child);
    }

    public int getRuleCount() {
        return rules.size();
    }

    public int getTotalRuleCount() {
        int count = rules.size();
        for (DagNode child : children) {
            count += child.getTotalRuleCount();
        }
        return count;
    }
}
