package com.riskcontrol.feature.model;

import jakarta.persistence.*;

@Entity
@Table(name = "feature_definition")
public class FeatureDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feature_code", nullable = false, unique = true)
    private String featureCode;

    @Column(name = "feature_name", nullable = false)
    private String featureName;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "scene", nullable = false)
    private String scene;

    @Column(name = "primary_key_mapping", nullable = false)
    private String primaryKeyMapping;

    @Column(name = "secondary_key_mappings", columnDefinition = "TEXT")
    private String secondaryKeyMappings;

    @Column(name = "filter_conditions", columnDefinition = "TEXT")
    private String filterConditions;

    @Column(name = "time_window", nullable = false)
    private Integer timeWindow;

    @Column(name = "window_type")
    private String windowType = "SLIDING";

    @Column(name = "bucket_granularity", nullable = false)
    private Integer bucketGranularity;

    @Column(name = "output_key_pattern", nullable = false)
    private String outputKeyPattern;

    @Column(name = "status")
    private Integer status = 1;

    @Column(name = "version")
    private Integer version = 1;

    @Column(name = "created_by")
    private String createdBy;

    public FeatureDefinition() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getScene() {
        return scene;
    }

    public void setScene(String scene) {
        this.scene = scene;
    }

    public String getPrimaryKeyMapping() {
        return primaryKeyMapping;
    }

    public void setPrimaryKeyMapping(String primaryKeyMapping) {
        this.primaryKeyMapping = primaryKeyMapping;
    }

    public String getSecondaryKeyMappings() {
        return secondaryKeyMappings;
    }

    public void setSecondaryKeyMappings(String secondaryKeyMappings) {
        this.secondaryKeyMappings = secondaryKeyMappings;
    }

    public String getFilterConditions() {
        return filterConditions;
    }

    public void setFilterConditions(String filterConditions) {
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

    public String getOutputKeyPattern() {
        return outputKeyPattern;
    }

    public void setOutputKeyPattern(String outputKeyPattern) {
        this.outputKeyPattern = outputKeyPattern;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }
}
