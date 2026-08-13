package com.riskcontrol.feature.api.dto;

import com.riskcontrol.feature.model.FeatureDefinition;
import com.riskcontrol.feature.model.FeatureTemplate;
import com.riskcontrol.feature.model.TemplateType;

import java.util.List;

public class FeatureDefinitionRequest {
    private String featureCode;
    private String featureName;
    private String templateCode;
    private String scene;
    private AttributeMappingDto primaryKeyMapping;
    private List<AttributeMappingDto> secondaryKeyMappings;
    private List<FilterConditionDto> filterConditions;
    private Integer timeWindow;
    private String windowType;
    private Integer bucketGranularity;

    public static class AttributeMappingDto {
        private String field;
        private String type;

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

    public static class FilterConditionDto {
        private String expr;
        private String logic;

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

    public String getFeatureCode() {
        return featureCode;
    }

    public void setFeatureCode(String featureCode) {
        this.featureCode = featureCode;
    }

    public String getFeatureName() {
        return featureName;
    }

    public void setFeatureName(String featureName) {
        this.featureName = featureName;
    }

    public String getTemplateCode() {
        return templateCode;
    }

    public void setTemplateCode(String templateCode) {
        this.templateCode = templateCode;
    }

    public String getScene() {
        return scene;
    }

    public void setScene(String scene) {
        this.scene = scene;
    }

    public AttributeMappingDto getPrimaryKeyMapping() {
        return primaryKeyMapping;
    }

    public void setPrimaryKeyMapping(AttributeMappingDto primaryKeyMapping) {
        this.primaryKeyMapping = primaryKeyMapping;
    }

    public List<AttributeMappingDto> getSecondaryKeyMappings() {
        return secondaryKeyMappings;
    }

    public void setSecondaryKeyMappings(List<AttributeMappingDto> secondaryKeyMappings) {
        this.secondaryKeyMappings = secondaryKeyMappings;
    }

    public List<FilterConditionDto> getFilterConditions() {
        return filterConditions;
    }

    public void setFilterConditions(List<FilterConditionDto> filterConditions) {
        this.filterConditions = filterConditions;
    }

    public Integer getTimeWindow() {
        return timeWindow;
    }

    public void setTimeWindow(Integer timeWindow) {
        this.timeWindow = timeWindow;
    }

    public String getWindowType() {
        return windowType;
    }

    public void setWindowType(String windowType) {
        this.windowType = windowType;
    }

    public Integer getBucketGranularity() {
        return bucketGranularity;
    }

    public void setBucketGranularity(Integer bucketGranularity) {
        this.bucketGranularity = bucketGranularity;
    }
}
