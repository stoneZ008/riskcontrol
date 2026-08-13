package com.riskcontrol.feature.ingest;

import com.riskcontrol.feature.api.dto.ApiResponse;
import com.riskcontrol.feature.api.dto.EventRequest;
import com.riskcontrol.feature.api.dto.EventResponse;
import com.riskcontrol.feature.engine.FeatureEngine;
import com.riskcontrol.feature.model.RiskEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final FeatureEngine featureEngine;

    public EventController(FeatureEngine featureEngine) {
        this.featureEngine = featureEngine;
    }

    @PostMapping
    public ApiResponse<EventResponse> submitEvent(
            @RequestBody EventRequest request,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId) {

        RiskEvent event = new RiskEvent();
        event.setEventId(requestId != null ? requestId : "evt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        event.setEventType(request.getEventType());
        event.setTimestamp(request.getTimestamp() != null ? request.getTimestamp() : System.currentTimeMillis());
        event.setPayload(request.getPayload());

        FeatureEngine.ProcessResult result = featureEngine.process(event);

        EventResponse response = new EventResponse(
                event.getEventId(),
                event.getEventType(),
                result.matchedFeatures(),
                result.processedCount(),
                result.latencyMs()
        );

        return ApiResponse.success(response);
    }

    @PostMapping("/batch")
    public ApiResponse<List<EventResponse>> submitBatch(@RequestBody List<EventRequest> requests) {
        List<EventResponse> responses = requests.stream()
                .map(req -> {
                    RiskEvent event = new RiskEvent();
                    event.setEventId("evt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
                    event.setEventType(req.getEventType());
                    event.setTimestamp(req.getTimestamp() != null ? req.getTimestamp() : System.currentTimeMillis());
                    event.setPayload(req.getPayload());

                    FeatureEngine.ProcessResult result = featureEngine.process(event);
                    return new EventResponse(
                            event.getEventId(),
                            event.getEventType(),
                            result.matchedFeatures(),
                            result.processedCount(),
                            result.latencyMs()
                    );
                })
                .toList();

        return ApiResponse.success(responses);
    }
}
