package com.riskcontrol.feature.model;

public class FeatureValue {

    private String featureCode;
    private String primaryValue;
    private String secondaryValue;
    private Object value;
    private long queryTimestamp;

    public FeatureValue() {
    }

    public FeatureValue(String featureCode, String primaryValue, String secondaryValue,
                        Object value, long queryTimestamp) {
        this.featureCode = featureCode;
        this.primaryValue = primaryValue;
        this.secondaryValue = secondaryValue;
        this.value = value;
        this.queryTimestamp = queryTimestamp;
    }

    public static FeatureValue of(String featureCode, String primaryValue, Object value) {
        return new FeatureValue(featureCode, primaryValue, "ALL", value, System.currentTimeMillis());
    }

    public static FeatureValue of(String featureCode, String primaryValue, String secondaryValue, Object value) {
        return new FeatureValue(featureCode, primaryValue, secondaryValue, value, System.currentTimeMillis());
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

    public Object getValue() {
        return value;
    }

    public void setValue(Object value) {
        this.value = value;
    }

    public long getQueryTimestamp() {
        return queryTimestamp;
    }

    public void setQueryTimestamp(long queryTimestamp) {
        this.queryTimestamp = queryTimestamp;
    }
}
