package com.riskcontrol.ruleengine.hotreload;

public interface ConfigCenterInterface {
    void publishChange(String ruleId, RuleChangeEvent event);
    void subscribe(java.util.function.Consumer<RuleChangeEvent> listener);
    String getName();
}
