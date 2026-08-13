package com.riskcontrol.feature.model;

import jakarta.persistence.*;

@Entity
@Table(name = "feature_template")
public class FeatureTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_code", nullable = false, unique = true)
    private String templateCode;

    @Column(name = "template_name", nullable = false)
    private String templateName;

    @Enumerated(EnumType.STRING)
    @Column(name = "template_type", nullable = false)
    private TemplateType templateType;

    @Column(name = "description")
    private String description;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "attribute_schema", columnDefinition = "TEXT")
    private String attributeSchema;

    @Column(name = "filter_schema", columnDefinition = "TEXT")
    private String filterSchema;

    @Column(name = "window_schema", columnDefinition = "TEXT")
    private String windowSchema;

    @Column(name = "config_template", columnDefinition = "TEXT")
    private String configTemplate;

    @Column(name = "status")
    private Integer status = 1;

    public FeatureTemplate() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTemplateCode() {
        return templateCode;
    }

    public void setTemplateCode(String templateCode) {
        this.templateCode = templateCode;
    }

    public String getTemplateName() {
        return templateName;
    }

    public void setTemplateName(String templateName) {
        this.templateName = templateName;
    }

    public TemplateType getTemplateType() {
        return templateType;
    }

    public void setTemplateType(TemplateType templateType) {
        this.templateType = templateType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getAttributeSchema() {
        return attributeSchema;
    }

    public void setAttributeSchema(String attributeSchema) {
        this.attributeSchema = attributeSchema;
    }

    public String getFilterSchema() {
        return filterSchema;
    }

    public void setFilterSchema(String filterSchema) {
        this.filterSchema = filterSchema;
    }

    public String getWindowSchema() {
        return windowSchema;
    }

    public void setWindowSchema(String windowSchema) {
        this.windowSchema = windowSchema;
    }

    public String getConfigTemplate() {
        return configTemplate;
    }

    public void setConfigTemplate(String configTemplate) {
        this.configTemplate = configTemplate;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
