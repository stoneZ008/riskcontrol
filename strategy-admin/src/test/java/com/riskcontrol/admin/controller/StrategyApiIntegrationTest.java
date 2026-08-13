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

import java.util.List;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Strategy API - 策略接口集成测试")
class StrategyApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private StrategyRepository strategyRepository;
    @Autowired
    private StrategyNodeRepository nodeRepository;
    @Autowired
    private StrategyEdgeRepository edgeRepository;
    @Autowired
    private StrategyVersionRepository versionRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;

    @BeforeEach
    void cleanUp() {
        edgeRepository.deleteAll();
        nodeRepository.deleteAll();
        versionRepository.deleteAll();
        auditLogRepository.deleteAll();
        strategyRepository.deleteAll();
    }

    private String createBody(String strategyId) throws Exception {
        var dto = StrategyDTO.builder()
                .strategy(Strategy.builder().strategyId(strategyId).name("API Test").scene("TRADE").description("test").build())
                .nodes(List.of(
                        StrategyNode.builder().nodeId("n1").nodeType(NodeType.FEATURE_QUERY).label("start").config("{}").positionX(0.0).positionY(0.0).build(),
                        StrategyNode.builder().nodeId("n2").nodeType(NodeType.ACTION).label("end").config("{}").positionX(100.0).positionY(0.0).build()
                ))
                .edges(List.of(
                        StrategyEdge.builder().edgeId("e1").sourceNodeId("n1").targetNodeId("n2").build()
                ))
                .build();
        return objectMapper.writeValueAsString(dto);
    }

    @Nested
    @DisplayName("POST /api/strategies - 创建策略")
    class CreateApiTest {

        @Test
        @DisplayName("创建策略 - 返回200和策略详情")
        void testCreateStrategy() throws Exception {
            mockMvc.perform(post("/api/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-Operator", "admin")
                            .content(createBody("STR_API_001")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.strategy.strategyId").value("STR_API_001"))
                    .andExpect(jsonPath("$.data.nodes[0].nodeId").value("n1"));
        }
    }

    @Nested
    @DisplayName("GET /api/strategies - 查询策略")
    class GetApiTest {

        @Test
        @DisplayName("查询策略列表 - 返回200")
        void testListStrategies() throws Exception {
            mockMvc.perform(post("/api/strategies")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(createBody("STR_API_L1"))).andReturn();

            mockMvc.perform(get("/api/strategies"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data").isArray());
        }

        @Test
        @DisplayName("查询策略详情 - 返回nodes和edges")
        void testGetStrategyDetail() throws Exception {
            mockMvc.perform(post("/api/strategies")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(createBody("STR_API_D1"))).andReturn();

            mockMvc.perform(get("/api/strategies/STR_API_D1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.strategy.strategyId").value("STR_API_D1"))
                    .andExpect(jsonPath("$.data.nodes").isArray())
                    .andExpect(jsonPath("$.data.edges").isArray());
        }

        @Test
        @DisplayName("按场景筛选 - 返回200")
        void testFilterByScene() throws Exception {
            mockMvc.perform(post("/api/strategies")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(createBody("STR_API_S1"))).andReturn();

            mockMvc.perform(get("/api/strategies").param("scene", "TRADE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("PUT /api/strategies/{id} - 更新策略")
    class UpdateApiTest {

        @Test
        @DisplayName("更新策略 - 返回200, 节点已更新")
        void testUpdateStrategy() throws Exception {
            mockMvc.perform(post("/api/strategies")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(createBody("STR_API_U1"))).andReturn();

            var updateBody = """
                    {
                        "strategy": {"strategyId":"STR_API_U1","name":"Updated","scene":"TRADE"},
                        "nodes": [
                            {"nodeId":"x1","nodeType":"FEATURE_QUERY","label":"start","config":"{}","positionX":0,"positionY":0},
                            {"nodeId":"x2","nodeType":"RULE_SET","label":"rules","config":"{}","positionX":100,"positionY":0},
                            {"nodeId":"x3","nodeType":"ACTION","label":"end","config":"{}","positionX":200,"positionY":0}
                        ],
                        "edges": [
                            {"edgeId":"e1","sourceNodeId":"x1","targetNodeId":"x2"},
                            {"edgeId":"e2","sourceNodeId":"x2","targetNodeId":"x3"}
                        ]
                    }
                    """;

            mockMvc.perform(put("/api/strategies/STR_API_U1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-Operator", "admin")
                            .content(updateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.nodes.length()").value(3));
        }
    }

    @Nested
    @DisplayName("POST /api/strategies/{id}/publish - 发布策略")
    class PublishApiTest {

        @Test
        @DisplayName("发布策略 - 返回200和版本号")
        void testPublishStrategy() throws Exception {
            mockMvc.perform(post("/api/strategies")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(createBody("STR_API_P1"))).andReturn();

            mockMvc.perform(post("/api/strategies/STR_API_P1/publish")
                            .header("X-Operator", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.version").value(2));
        }
    }

    @Nested
    @DisplayName("DELETE /api/strategies/{id} - 归档策略")
    class ArchiveApiTest {

        @Test
        @DisplayName("归档策略 - 返回200")
        void testArchiveStrategy() throws Exception {
            mockMvc.perform(post("/api/strategies")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(createBody("STR_API_A1"))).andReturn();

            mockMvc.perform(delete("/api/strategies/STR_API_A1")
                            .header("X-Operator", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("POST /api/strategies/{id}/rollback/{version} - 回滚策略")
    class RollbackApiTest {

        @Test
        @DisplayName("回滚到指定版本 - 返回200")
        void testRollbackStrategy() throws Exception {
            mockMvc.perform(post("/api/strategies")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Operator", "admin")
                    .content(createBody("STR_API_RB1"))).andReturn();

            mockMvc.perform(post("/api/strategies/STR_API_RB1/publish")
                    .header("X-Operator", "admin")).andReturn();

            mockMvc.perform(post("/api/strategies/STR_API_RB1/rollback/2")
                            .header("X-Operator", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }
}
