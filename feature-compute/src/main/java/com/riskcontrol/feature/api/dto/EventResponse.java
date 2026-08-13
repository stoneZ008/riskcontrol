package com.riskcontrol.feature.api.dto;

import java.util.List;

public class EventResponse {
    private String eventId;
    private String eventType;
    private List<String> matchedFeatures;
    private int processedCount;
    private long latencyMs;

    public EventResponse() {
    }

    public EventResponse(String eventId, String eventType, List<String> matchedFeatures,
                         int processedCount, long latencyMs) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.matchedFeatures = matchedFeatures;
        this.processedCount = processedCount;
        this.latencyMs = latencyMs;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public List<String> getMatchedFeatures() {
        return matchedFeatures;
    }

    public void setMatchedFeatures(List<String> matchedFeatures) {
        this.matchedFeatures = matchedFeatures;
    }

    public int getProcessedCount() {
        return processedCount;
    }

    public void setProcessedCount(int processedCount) {
        this.processedCount = processedCount;
    }

    public long getLatencyMs() {
        return latencyMs;
    }

    public void setLatencyMs(long latencyMs) {
        this.latencyMs = latencyMs;
    }
}
