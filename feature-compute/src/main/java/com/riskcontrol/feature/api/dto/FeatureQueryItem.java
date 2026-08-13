package com.riskcontrol.feature.api.dto;

public class FeatureQueryItem {
    private String featureCode;
    private String primaryValue;
    private String secondaryValue;

    public FeatureQueryItem() {
    }

    public FeatureQueryItem(String featureCode, String primaryValue) {
        this.featureCode = featureCode;
        this.primaryValue = primaryValue;
        this.secondaryValue = "ALL";
    }

    public FeatureQueryItem(String featureCode, String primaryValue, String secondaryValue) {
        this.featureCode = featureCode;
        this.primaryValue = primaryValue;
        this.secondaryValue = secondaryValue;
    }

    public String getFeatureCode() {
        return featureCode;
    }

    public void setFeatureCode(String featureCode) {
        this.featureCode = featureCode;
    }

    public String getPrimaryValue() {
        return primaryValue;
    }

    public void setPrimaryValue(String primaryValue) {
        this.primaryValue = primaryValue;
    }

    public String getSecondaryValue() {
        return secondaryValue;
    }

    public void setSecondaryValue(String secondaryValue) {
        this.secondaryValue = secondaryValue;
    }
}
