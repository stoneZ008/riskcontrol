package com.riskcontrol.admin.controller;

import com.riskcontrol.admin.model.*;
import com.riskcontrol.admin.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("GrayRelease API - 灰度发布接口集成测试")
class GrayReleaseApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private StrategyRepository strategyRepository;
    @Autowired
    private GrayReleaseRepository grayReleaseRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;

    @BeforeEach
    void cleanUp() {
        grayReleaseRepository.deleteAll();
        auditLogRepository.deleteAll();
        strategyRepository.deleteAll();

        strategyRepository.save(StrategyEntity.builder()
                .strategyId("STR_GAPI_001").name("Gray API Test").scene("TRADE")
                .status(StrategyStatus.PUBLISHED).currentVersion(2)
                .createdBy("admin").updatedBy("admin")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build());
    }

    @Nested
    @DisplayName("POST /api/gray/start - 启动灰度")
    class StartApiTest {

        @Test
        @DisplayName("启动灰度 - 返回200和灰度详情")
        void testStartGray() throws Exception {
            var body = """
                    {
                        "strategyId": "STR_GAPI_001",
                        "fromVersion": 2,
                        "toVersion": 3,
                        "grayType": "PERCENTAGE",
                        "grayPercent": 10
                    }
                    """;

            mockMvc.perform(post("/api/gray/start")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-Operator", "admin")
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.strategyId").value("STR_GAPI_001"))
                    .andExpect(jsonPath("$.data.status").value("RUNNING"))
                    .andExpect(jsonPath("$.data.grayPercent").value(10));
        }
    }

    @Nested
    @DisplayName("PUT /api/gray/{grayId}/adjust - 调整比例")
    class AdjustApiTest {

        @Test
        @DisplayName("调整灰度比例 - 返回200")
        void testAdjustPercent() throws Exception {
            var startBody = """
                    {
                        "strategyId": "STR_GAPI_001",
                        "fromVersion": 2,
                        "toVersion": 3,
                        "grayType": "PERCENTAGE",
                        "grayPercent": 10
                    }
                    """;
            var result = mockMvc.perform(post("/api/gray/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(startBody)).andReturn().getResponse().getContentAsString();
            var grayId = objectMapper.readTree(result).at("/data/grayId").asText();

            mockMvc.perform(put("/api/gray/" + grayId + "/adjust")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"grayPercent\": 50}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.grayPercent").value(50));
        }
    }

    @Nested
    @DisplayName("GET /api/gray/{grayId} - 灰度详情")
    class GetApiTest {

        @Test
        @DisplayName("获取灰度详情 - 返回200")
        void testGetGray() throws Exception {
            var startBody = """
                    {
                        "strategyId": "STR_GAPI_001",
                        "fromVersion": 2,
                        "toVersion": 3,
                        "grayType": "PERCENTAGE",
                        "grayPercent": 30
                    }
                    """;
            var result = mockMvc.perform(post("/api/gray/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(startBody)).andReturn().getResponse().getContentAsString();
            var grayId = objectMapper.readTree(result).at("/data/grayId").asText();

            mockMvc.perform(get("/api/gray/" + grayId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.grayId").value(grayId));
        }
    }

    @Nested
    @DisplayName("POST /api/gray/{grayId}/complete - 完成灰度")
    class CompleteApiTest {

        @Test
        @DisplayName("完成灰度 - 返回200")
        void testCompleteGray() throws Exception {
            var startBody = """
                    {
                        "strategyId": "STR_GAPI_001",
                        "fromVersion": 2,
                        "toVersion": 3,
                        "grayType": "PERCENTAGE",
                        "grayPercent": 100
                    }
                    """;
            var result = mockMvc.perform(post("/api/gray/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(startBody)).andReturn().getResponse().getContentAsString();
            var grayId = objectMapper.readTree(result).at("/data/grayId").asText();

            mockMvc.perform(post("/api/gray/" + grayId + "/complete")
                            .header("X-Operator", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("POST /api/gray/{grayId}/rollback - 灰度回滚")
    class RollbackApiTest {

        @Test
        @DisplayName("灰度回滚 - 返回200")
        void testRollbackGray() throws Exception {
            var startBody = """
                    {
                        "strategyId": "STR_GAPI_001",
                        "fromVersion": 2,
                        "toVersion": 3,
                        "grayType": "PERCENTAGE",
                        "grayPercent": 50
                    }
                    """;
            var result = mockMvc.perform(post("/api/gray/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(startBody)).andReturn().getResponse().getContentAsString();
            var grayId = objectMapper.readTree(result).at("/data/grayId").asText();

            mockMvc.perform(post("/api/gray/" + grayId + "/rollback")
                            .header("X-Operator", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("GET /api/gray?strategyId=xxx - 灰度列表")
    class ListApiTest {

        @Test
        @DisplayName("查询策略灰度列表 - 返回200")
        void testListGray() throws Exception {
            var startBody = """
                    {
                        "strategyId": "STR_GAPI_001",
                        "fromVersion": 2,
                        "toVersion": 3,
                        "grayType": "PERCENTAGE",
                        "grayPercent": 10
                    }
                    """;
            mockMvc.perform(post("/api/gray/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(startBody)).andReturn();

            mockMvc.perform(get("/api/gray").param("strategyId", "STR_GAPI_001"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data").isArray());
        }
    }
}
