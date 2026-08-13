package com.riskcontrol.feature.api.dto;

import java.util.List;

public class FeatureBatchQueryRequest {
    private List<FeatureQueryItem> queries;

    public List<FeatureQueryItem> getQueries() {
        return queries;
    }

    public void setQueries(List<FeatureQueryItem> queries) {
        this.queries = queries;
    }
}
