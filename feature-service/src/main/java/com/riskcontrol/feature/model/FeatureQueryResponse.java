package com.riskcontrol.feature.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureQueryResponse {

    private String traceId;

    private Map<String, Object> features;

    private Map<String, String> sources;

    private boolean degraded;

    private String degradationReason;

    private long latencyMs;
}
