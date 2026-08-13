package com.riskcontrol.feature.template.config;

import com.riskcontrol.feature.model.RiskEvent;
import com.riskcontrol.feature.template.TemplateConfig;

import java.util.List;
import java.util.Map;

public class CountAccumulationConfig extends TemplateConfig {

    private AttributeMapping primaryKey;
    private List<AttributeMapping> secondaryKeys;
    private List<FilterCondition> filterConditions;
    private long timeWindowSeconds;
    private WindowType windowType;
    private long bucketGranularitySeconds;
    private String outputKeyPattern;

    public enum WindowType {
        SLIDING, TUMBLING
    }

    public static class AttributeMapping {
        private String field;
        private String type;

        public AttributeMapping() {
        }

        public AttributeMapping(String field, String type) {
            this.field = field;
            this.type = type;
        }

        public String extract(RiskEvent event) {
            Object value = event.getPayload().get(field);
            return value == null ? "NULL" : value.toString();
        }

        public String getField() {
            return field;
        }

        public void setField(String field) {
            this.field = field;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }
    }

    public static class FilterCondition {
        private String expr;
        private String logic;

        public FilterCondition() {
        }

        public FilterCondition(String expr, String logic) {
            this.expr = expr;
            this.logic = logic;
        }

        public boolean evaluate(Map<String, Object> payload) {
            try {
                Map<String, Object> env = new java.util.HashMap<>(payload);
                Object result = com.googlecode.aviator.AviatorEvaluator.execute(expr, env);
                return Boolean.TRUE.equals(result);
            } catch (Exception e) {
                return false;
            }
        }

        public String getExpr() {
            return expr;
        }

        public void setExpr(String expr) {
            this.expr = expr;
        }

        public String getLogic() {
            return logic;
        }

        public void setLogic(String logic) {
            this.logic = logic;
        }
    }

    public AttributeMapping getPrimaryKey() {
        return primaryKey;
    }

    public void setPrimaryKey(AttributeMapping primaryKey) {
        this.primaryKey = primaryKey;
    }

    public List<AttributeMapping> getSecondaryKeys() {
        return secondaryKeys;
    }

    public void setSecondaryKeys(List<AttributeMapping> secondaryKeys) {
        this.secondaryKeys = secondaryKeys;
    }

    public List<FilterCondition> getFilterConditions() {
        return filterConditions;
    }

    public void setFilterConditions(List<FilterCondition> filterConditions) {
        this.filterConditions = filterConditions;
    }

    public long getTimeWindowSeconds() {
        return timeWindowSeconds;
    }

    public void setTimeWindowSeconds(long timeWindowSeconds) {
        this.timeWindowSeconds = timeWindowSeconds;
    }

    public WindowType getWindowType() {
        return windowType;
    }

    public void setWindowType(WindowType windowType) {
        this.windowType = windowType;
    }

    public long getBucketGranularitySeconds() {
        return bucketGranularitySeconds;
    }

    public void setBucketGranularitySeconds(long bucketGranularitySeconds) {
        this.bucketGranularitySeconds = bucketGranularitySeconds;
    }

    public String getOutputKeyPattern() {
        return outputKeyPattern;
    }

    public void setOutputKeyPattern(String outputKeyPattern) {
        this.outputKeyPattern = outputKeyPattern;
    }
}
