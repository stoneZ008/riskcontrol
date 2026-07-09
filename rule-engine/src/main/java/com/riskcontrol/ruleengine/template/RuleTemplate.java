package com.riskcontrol.ruleengine.template;

import com.riskcontrol.ruleengine.model.ActionType;
import com.riskcontrol.ruleengine.model.RuleScene;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleTemplate {

    private String templateId;
    private String name;
    private String description;
    private RuleScene scene;
    private String expressionTemplate;
    private ActionType actionType;
    private int priority;
    private List<String> features;
    private List<String> placeholders;
}
