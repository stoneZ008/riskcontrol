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
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Experiment API - A/B实验接口集成测试")
class ExperimentApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ExperimentRepository experimentRepository;
    @Autowired
    private ExperimentVariantRepository variantRepository;
    @Autowired
    private ExperimentMetricRepository metricRepository;
    @Autowired
    private StrategyRepository strategyRepository;

    @BeforeEach
    void cleanUp() {
        metricRepository.deleteAll();
        variantRepository.deleteAll();
        experimentRepository.deleteAll();
        strategyRepository.deleteAll();

        strategyRepository.save(StrategyEntity.builder()
                .strategyId("STR_EAPI_001").name("Exp API Test").scene("TRADE")
                .status(StrategyStatus.PUBLISHED).currentVersion(2)
                .createdBy("admin").updatedBy("admin")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build());
    }

    private String buildCreateBody(String expId) {
        return """
                {
                    "experimentId": "%s",
                    "name": "API Test Experiment",
                    "strategyId": "STR_EAPI_001",
                    "trafficPercentage": 20,
                    "description": "api test",
                    "variants": [
                        {"name": "control", "strategyVersion": 1, "trafficSplit": 50, "isControl": true},
                        {"name": "variant_a", "strategyVersion": 2, "trafficSplit": 50, "isControl": false}
                    ]
                }
                """.formatted(expId);
    }

    @Nested
    @DisplayName("POST /api/experiments - 创建实验")
    class CreateApiTest {

        @Test
        @DisplayName("创建实验 - 返回200和实验详情")
        void testCreateExperiment() throws Exception {
            mockMvc.perform(post("/api/experiments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-Operator", "admin")
                            .content(buildCreateBody("EXP_API_001")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.experimentId").value("EXP_API_001"))
                    .andExpect(jsonPath("$.data.status").value("DRAFT"))
                    .andExpect(jsonPath("$.data.variants.length()").value(2));
        }
    }

    @Nested
    @DisplayName("GET /api/experiments - 查询实验")
    class GetApiTest {

        @Test
        @DisplayName("查询实验列表 - 返回200")
        void testListExperiments() throws Exception {
            mockMvc.perform(post("/api/experiments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(buildCreateBody("EXP_API_L1"))).andReturn();

            mockMvc.perform(get("/api/experiments"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data").isArray());
        }

        @Test
        @DisplayName("查询实验详情 - 返回200含变体")
        void testGetExperimentDetail() throws Exception {
            mockMvc.perform(post("/api/experiments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(buildCreateBody("EXP_API_D1"))).andReturn();

            mockMvc.perform(get("/api/experiments/EXP_API_D1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.experimentId").value("EXP_API_D1"))
                    .andExpect(jsonPath("$.data.variants").isArray());
        }

        @Test
        @DisplayName("按策略筛选 - 返回200")
        void testFilterByStrategy() throws Exception {
            mockMvc.perform(post("/api/experiments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(buildCreateBody("EXP_API_S1"))).andReturn();

            mockMvc.perform(get("/api/experiments").param("strategyId", "STR_EAPI_001"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("POST /api/experiments/{id}/start - 启动实验")
    class StartApiTest {

        @Test
        @DisplayName("启动实验 - 返回200")
        void testStartExperiment() throws Exception {
            mockMvc.perform(post("/api/experiments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(buildCreateBody("EXP_API_ST"))).andReturn();

            mockMvc.perform(post("/api/experiments/EXP_API_ST/start")
                            .header("X-Operator", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("POST /api/experiments/{id}/pause - 暂停实验")
    class PauseApiTest {

        @Test
        @DisplayName("暂停实验 - 返回200")
        void testPauseExperiment() throws Exception {
            mockMvc.perform(post("/api/experiments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(buildCreateBody("EXP_API_P"))).andReturn();
            mockMvc.perform(post("/api/experiments/EXP_API_P/start")
                    .header("X-Operator", "admin")).andReturn();

            mockMvc.perform(post("/api/experiments/EXP_API_P/pause")
                            .header("X-Operator", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("POST /api/experiments/{id}/complete - 完成实验")
    class CompleteApiTest {

        @Test
        @DisplayName("完成实验 - 返回200")
        void testCompleteExperiment() throws Exception {
            mockMvc.perform(post("/api/experiments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(buildCreateBody("EXP_API_C"))).andReturn();
            mockMvc.perform(post("/api/experiments/EXP_API_C/start")
                    .header("X-Operator", "admin")).andReturn();

            mockMvc.perform(post("/api/experiments/EXP_API_C/complete")
                            .header("X-Operator", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("GET /api/experiments/{id}/report - 实验报告")
    class ReportApiTest {

        @Test
        @DisplayName("获取实验报告 - 返回200")
        void testGetReport() throws Exception {
            mockMvc.perform(post("/api/experiments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(buildCreateBody("EXP_API_R"))).andReturn();

            mockMvc.perform(get("/api/experiments/EXP_API_R/report"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.experimentId").value("EXP_API_R"))
                    .andExpect(jsonPath("$.data.variants").isArray());
        }
    }
}
