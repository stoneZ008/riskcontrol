package com.riskcontrol.feature.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.flink.api.common.serialization.DeserializationSchema;
import org.apache.flink.api.common.typeinfo.TypeInformation;

import java.io.IOException;

public class RiskEventDeserializationSchema implements DeserializationSchema<RiskEvent> {

    private static final long serialVersionUID = 1L;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(RiskEventDeserializationSchema.class);

    private transient ObjectMapper objectMapper;

    private void ensureObjectMapper() {
        if (objectMapper == null) {
            objectMapper = new ObjectMapper();
            objectMapper.registerModule(new JavaTimeModule());
            objectMapper.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        }
    }

    @Override
    public RiskEvent deserialize(byte[] message) throws IOException {
        ensureObjectMapper();
        try {
            return objectMapper.readValue(message, RiskEvent.class);
        } catch (Exception e) {
            log.error("Failed to deserialize RiskEvent: {}", new String(message), e);
            return null;
        }
    }

    @Override
    public boolean isEndOfStream(RiskEvent nextElement) {
        return false;
    }

    @Override
    public TypeInformation<RiskEvent> getProducedType() {
        return TypeInformation.of(RiskEvent.class);
    }
}
