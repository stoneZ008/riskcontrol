package com.riskcontrol.feature;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.riskcontrol.feature.api.dto.ApiResponse;
import com.riskcontrol.feature.api.dto.EventResponse;
import com.riskcontrol.feature.model.FeatureValue;
import com.riskcontrol.feature.repository.FeatureDefinitionRepository;
import com.riskcontrol.feature.store.RedisStoreMock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FeatureComputeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RedisStoreMock redisStoreMock;

    @Autowired
    private FeatureDefinitionRepository definitionRepo;

    @BeforeEach
    void setUp() {
        redisStoreMock.clear();
        definitionRepo.deleteAll();
    }

    @Test
    void testCreateFeatureAndComputeViaHttp() throws Exception {
        // Step 1: 创建特征定义
        String createFeatureJson = """
                {
                  "featureCode": "user_trade_count_1h",
                  "featureName": "用户过去1小时交易次数",
                  "templateCode": "COUNT_ACCUMULATION",
                  "scene": "TRADE",
                  "primaryKeyMapping": {"field": "userId", "type": "STRING"},
                  "secondaryKeyMappings": [],
                  "filterConditions": [
                    {"expr": "amount > 0", "logic": "AND"},
                    {"expr": "status == 'SUCCESS'", "logic": "AND"}
                  ],
                  "timeWindow": 3600,
                  "windowType": "SLIDING",
                  "bucketGranularity": 60
                }
                """;

        mockMvc.perform(post("/api/admin/features")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Operator", "test")
                        .content(createFeatureJson))
                .andExpect(status().isOk());

        // Step 2: 通过 HTTP 提交事件
        long now = System.currentTimeMillis();
        for (int i = 0; i < 5; i++) {
            String eventJson = """
                    {
                      "eventType": "TRADE",
                      "timestamp": %d,
                      "payload": {
                        "userId": "U1001",
                        "amount": 500,
                        "status": "SUCCESS"
                      }
                    }
                    """.formatted(now);

            MvcResult result = mockMvc.perform(post("/api/events")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(eventJson))
                    .andExpect(status().isOk())
                    .andReturn();

            ApiResponse response = objectMapper.readValue(
                    result.getResponse().getContentAsString(),
                    objectMapper.getTypeFactory().constructParametricType(
                            ApiResponse.class, EventResponse.class));
            EventResponse eventResp = objectMapper.convertValue(
                    response.getData(), EventResponse.class);

            assertEquals(1, eventResp.getProcessedCount());
            assertTrue(eventResp.getMatchedFeatures().contains("user_trade_count_1h"));
        }

        // Step 3: 提交一个被过滤掉的事件 (amount=0)
        String filteredEventJson = """
                {
                  "eventType": "TRADE",
                  "timestamp": %d,
                  "payload": {
                    "userId": "U1001",
                    "amount": 0,
                    "status": "SUCCESS"
                  }
                }
                """.formatted(now);

        MvcResult filteredResult = mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(filteredEventJson))
                .andExpect(status().isOk())
                .andReturn();

        // Step 4: 查询特征值
        MvcResult queryResult = mockMvc.perform(get("/api/features/user_trade_count_1h")
                        .param("primaryValue", "U1001"))
                .andExpect(status().isOk())
                .andReturn();

        ApiResponse queryResponse = objectMapper.readValue(
                queryResult.getResponse().getContentAsString(),
                objectMapper.getTypeFactory().constructParametricType(
                        ApiResponse.class, FeatureValue.class));
        FeatureValue featureValue = objectMapper.convertValue(
                queryResponse.getData(), FeatureValue.class);

        assertEquals("user_trade_count_1h", featureValue.getFeatureCode());
        assertEquals("U1001", featureValue.getPrimaryValue());
        assertEquals(5L, ((Number) featureValue.getValue()).longValue(), "应为5次(1条被过滤)");
    }

    @Test
    void testFeatureWithSecondaryKey() throws Exception {
        // 创建带从属性的特征
        String createFeatureJson = """
                {
                  "featureCode": "user_merchant_trade_count_1h",
                  "featureName": "用户过去1小时在同一商户交易次数",
                  "templateCode": "COUNT_ACCUMULATION",
                  "scene": "TRADE",
                  "primaryKeyMapping": {"field": "userId", "type": "STRING"},
                  "secondaryKeyMappings": [{"field": "merchantId", "type": "STRING"}],
                  "filterConditions": [
                    {"expr": "amount > 100", "logic": "AND"}
                  ],
                  "timeWindow": 3600,
                  "windowType": "SLIDING",
                  "bucketGranularity": 60
                }
                """;

        mockMvc.perform(post("/api/admin/features")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createFeatureJson))
                .andExpect(status().isOk());

        long now = System.currentTimeMillis();

        // 提交事件: U1001 在 M2001 交易 3 次, M2002 交易 2 次
        submitEvent("U1001", "M2001", 200, now);
        submitEvent("U1001", "M2001", 300, now);
        submitEvent("U1001", "M2001", 150, now);
        submitEvent("U1001", "M2002", 500, now);
        submitEvent("U1001", "M2002", 200, now);

        // 提交被过滤的事件: amount=50
        submitEvent("U1001", "M2001", 50, now);

        // 查询 U1001 在 M2001 的交易次数
        MvcResult result = mockMvc.perform(get("/api/features/user_merchant_trade_count_1h")
                        .param("primaryValue", "U1001")
                        .param("secondaryValue", "M2001"))
                .andExpect(status().isOk())
                .andReturn();

        ApiResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                objectMapper.getTypeFactory().constructParametricType(
                        ApiResponse.class, FeatureValue.class));
        FeatureValue value = objectMapper.convertValue(response.getData(), FeatureValue.class);

        assertEquals(3L, ((Number) value.getValue()).longValue(), "M2001 应为3次(1条被过滤)");
    }

    @Test
    void testBatchQuery() throws Exception {
        // 创建两个特征
        createSimpleFeature("user_trade_count_1h", "userId");
        createSimpleFeature("device_trade_count_1h", "deviceId");

        long now = System.currentTimeMillis();
        submitEventWithPayload(Map.of("userId", "U1001", "deviceId", "D5001", "amount", 200, "status", "SUCCESS"), now);
        submitEventWithPayload(Map.of("userId", "U1001", "deviceId", "D5001", "amount", 300, "status", "SUCCESS"), now);
        submitEventWithPayload(Map.of("userId", "U1001", "deviceId", "D5002", "amount", 100, "status", "SUCCESS"), now);

        // 批量查询
        String batchJson = """
                {
                  "queries": [
                    {"featureCode": "user_trade_count_1h", "primaryValue": "U1001"},
                    {"featureCode": "device_trade_count_1h", "primaryValue": "D5001"}
                  ]
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/features/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchJson))
                .andExpect(status().isOk())
                .andReturn();

        String content = result.getResponse().getContentAsString();
        ApiResponse response = objectMapper.readValue(content,
                objectMapper.getTypeFactory().constructParametricType(
                        ApiResponse.class,
                        objectMapper.getTypeFactory().constructParametricType(
                                List.class, FeatureValue.class)));

        List<FeatureValue> values = objectMapper.convertValue(response.getData(),
                objectMapper.getTypeFactory().constructParametricType(
                        List.class, FeatureValue.class));

        assertEquals(2, values.size());
        assertTrue(values.stream().anyMatch(v ->
                v.getFeatureCode().equals("user_trade_count_1h")
                        && ((Number) v.getValue()).longValue() == 3L));
        assertTrue(values.stream().anyMatch(v ->
                v.getFeatureCode().equals("device_trade_count_1h")
                        && ((Number) v.getValue()).longValue() == 2L));
    }

    private void createSimpleFeature(String code, String primaryKeyField) throws Exception {
        String json = """
                {
                  "featureCode": "%s",
                  "featureName": "%s",
                  "templateCode": "COUNT_ACCUMULATION",
                  "scene": "TRADE",
                  "primaryKeyMapping": {"field": "%s", "type": "STRING"},
                  "filterConditions": [{"expr": "amount > 0", "logic": "AND"}],
                  "timeWindow": 3600,
                  "windowType": "SLIDING",
                  "bucketGranularity": 60
                }
                """.formatted(code, code, primaryKeyField);

        mockMvc.perform(post("/api/admin/features")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }

    private void submitEvent(String userId, String merchantId, double amount, long timestamp) throws Exception {
        String json = """
                {
                  "eventType": "TRADE",
                  "timestamp": %d,
                  "payload": {
                    "userId": "%s",
                    "merchantId": "%s",
                    "amount": %s,
                    "status": "SUCCESS"
                  }
                }
                """.formatted(timestamp, userId, merchantId, amount == (long) amount ? String.valueOf((long) amount) : String.valueOf(amount));

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }

    private void submitEventWithPayload(Map<String, Object> payload, long timestamp) throws Exception {
        String json = objectMapper.writeValueAsString(Map.of(
                "eventType", "TRADE",
                "timestamp", timestamp,
                "payload", payload
        ));

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }
}
