package com.riskcontrol.feature;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class FeatureServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void testQueryOfflineFeatures() throws Exception {
        String requestBody = """
                {
                    "userId": "U1001",
                    "deviceId": "D2001",
                    "ip": "10.0.0.1",
                    "includeSource": true
                }
                """;

        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.features['user.risk_level']").value(3))
                .andExpect(jsonPath("$.data.features['user.register_days']").value(15))
                .andExpect(jsonPath("$.data.features['offline.refund_rate_30d']").value(0.12))
                .andExpect(jsonPath("$.data.features['coupon_count_today']").value(2))
                .andExpect(jsonPath("$.data.features['device.is_new']").isNotEmpty())
                .andExpect(jsonPath("$.data.sources['user.risk_level']").value("OFFLINE"))
                .andExpect(jsonPath("$.data.latencyMs").isNumber());
    }

    @Test
    void testQueryWithRequestParams() throws Exception {
        String requestBody = """
                {
                    "userId": "U1001",
                    "deviceId": "D2001",
                    "ip": "10.0.0.1",
                    "requestParams": {
                        "amount": 15000,
                        "ip_lat": 39.9,
                        "ip_lng": 116.4,
                        "addr_lat": 31.2,
                        "addr_lng": 121.5
                    },
                    "includeSource": true
                }
                """;

        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.features.amount").value(15000))
                .andExpect(jsonPath("$.data.features.ip_lat").value(39.9))
                .andExpect(jsonPath("$.data.sources.amount").value("REQUEST"));
    }

    @Test
    void testQueryNonExistentUser() throws Exception {
        String requestBody = """
                {
                    "userId": "NON_EXISTENT",
                    "includeSource": false
                }
                """;

        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.features['user.risk_level']").value(1))
                .andExpect(jsonPath("$.data.features['user.register_days']").value(0))
                .andExpect(jsonPath("$.data.features['offline.refund_rate_30d']").value(0.0));
    }

    @Test
    void testQueryWithAllFields() throws Exception {
        String requestBody = """
                {
                    "userId": "U1003",
                    "deviceId": "D2004",
                    "ip": "10.0.0.2",
                    "requestParams": {
                        "amount": 500,
                        "now": 1720000700000
                    },
                    "includeSource": true
                }
                """;

        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.features['user.risk_level']").value(5))
                .andExpect(jsonPath("$.data.features['user.register_days']").value(3))
                .andExpect(jsonPath("$.data.features['ip.is_blacklisted']").value(true))
                .andExpect(jsonPath("$.data.features.amount").value(500))
                .andExpect(jsonPath("$.data.sources.amount").value("REQUEST"))
                .andExpect(jsonPath("$.data.sources['user.risk_level']").value("OFFLINE"))
                .andExpect(jsonPath("$.data.features['device.is_new']").isNotEmpty());
    }

    @Test
    void testDerivedFeatures() throws Exception {
        String requestBody = """
                {
                    "userId": "U1003",
                    "deviceId": "D2004",
                    "includeSource": true
                }
                """;

        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.features['device.is_new']").isNotEmpty())
                .andExpect(jsonPath("$.data.features.now").isNumber())
                .andExpect(jsonPath("$.data.features['user.is_new']").value(true))
                .andExpect(jsonPath("$.data.sources['device.is_new']").value("DERIVED"))
                .andExpect(jsonPath("$.data.sources['user.is_new']").value("DERIVED"));
    }

    @Test
    void testVipUser() throws Exception {
        String requestBody = """
                {
                    "userId": "vip_001",
                    "includeSource": true
                }
                """;

        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.features['user.vip_level']").value(5))
                .andExpect(jsonPath("$.data.features['user.risk_level']").value(1))
                .andExpect(jsonPath("$.data.features['user.register_days']").value(999));
    }

    @Test
    void testEmptyRequest() throws Exception {
        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.features.now").isNumber());
    }

    @Test
    void testTraceIdAutoGenerated() throws Exception {
        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.traceId").isNotEmpty());
    }

    @Test
    void testTraceIdProvided() throws Exception {
        mockMvc.perform(post("/api/features/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"traceId\":\"test-trace-123\",\"userId\":\"U1001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.traceId").value("test-trace-123"));
    }

    @Test
    void testDegradationHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/features/health/degradation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.circuitState").isNotEmpty());
    }

    @Test
    void testRedisHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/features/health/redis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.redisConnected").isBoolean());
    }
}
