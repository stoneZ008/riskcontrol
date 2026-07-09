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
public class FeatureQueryRequest {

    private String traceId;

    private String userId;

    private String deviceId;

    private String ip;

    private String scene;

    private Map<String, Object> requestParams;

    private boolean includeSource;
}
