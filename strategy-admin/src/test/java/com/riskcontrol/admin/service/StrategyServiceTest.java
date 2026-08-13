package com.riskcontrol.admin.service;

import com.riskcontrol.admin.dag.DagValidator;
import com.riskcontrol.admin.model.*;
import com.riskcontrol.admin.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("StrategyService - 策略管理")
class StrategyServiceTest {

    @Autowired
    private StrategyService strategyService;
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

    private StrategyNode node(String id, NodeType type) {
        return StrategyNode.builder()
                .nodeId(id).nodeType(type).label(id)
                .config("{}").positionX(0.0).positionY(0.0)
                .build();
    }

    private StrategyEdge edge(String source, String target) {
        return StrategyEdge.builder()
                .edgeId(source + "->" + target)
                .sourceNodeId(source).targetNodeId(target)
                .build();
    }

    private StrategyDTO buildSimpleStrategy(String strategyId) {
        return StrategyDTO.builder()
                .strategy(Strategy.builder()
                        .strategyId(strategyId).name("Test Strategy")
                        .scene("TRADE").description("test")
                        .build())
                .nodes(List.of(node("A", NodeType.FEATURE_QUERY), node("B", NodeType.ACTION)))
                .edges(List.of(edge("A", "B")))
                .build();
    }

    @Nested
    @DisplayName("createStrategy() - 创建策略")
    class CreateTest {

        @Test
        @DisplayName("创建策略(含节点和边) - 正确持久化")
        void testCreateStrategy() {
            var dto = buildSimpleStrategy("STR_TEST_001");

            var result = strategyService.createStrategy(dto, "admin");

            assertNotNull(result);
            assertEquals("STR_TEST_001", result.getStrategy().getStrategyId());
            assertEquals(StrategyStatus.DRAFT, result.getStrategy().getStatus());
            assertEquals(2, result.getNodes().size());
            assertEquals(1, result.getEdges().size());
        }

        @Test
        @DisplayName("创建重复strategyId - 抛异常")
        void testDuplicateId() {
            var dto = buildSimpleStrategy("STR_DUP_001");
            strategyService.createStrategy(dto, "admin");

            assertThrows(IllegalArgumentException.class,
                    () -> strategyService.createStrategy(dto, "admin"));
        }

        @Test
        @DisplayName("创建非法DAG(有环) - 抛异常")
        void testInvalidDag() {
            var dto = StrategyDTO.builder()
                    .strategy(Strategy.builder().strategyId("STR_BAD_001").name("bad").scene("TRADE").build())
                    .nodes(List.of(node("A", NodeType.RULE_SET), node("B", NodeType.RULE_SET), node("C", NodeType.RULE_SET)))
                    .edges(List.of(edge("A", "B"), edge("B", "C"), edge("C", "A")))
                    .build();

            assertThrows(IllegalArgumentException.class,
                    () -> strategyService.createStrategy(dto, "admin"));
        }
    }

    @Nested
    @DisplayName("updateStrategy() - 更新策略")
    class UpdateTest {

        @Test
        @DisplayName("更新策略 - 旧节点边被替换")
        void testUpdateReplacesNodes() {
            var dto = buildSimpleStrategy("STR_UPD_001");
            strategyService.createStrategy(dto, "admin");

            var updateDto = StrategyDTO.builder()
                    .strategy(Strategy.builder().strategyId("STR_UPD_001").name("Updated").scene("TRADE").build())
                    .nodes(List.of(node("X", NodeType.FEATURE_QUERY), node("Y", NodeType.RULE_SET), node("Z", NodeType.ACTION)))
                    .edges(List.of(edge("X", "Y"), edge("Y", "Z")))
                    .build();

            var result = strategyService.updateStrategy("STR_UPD_001", updateDto, "admin");

            assertEquals(3, result.getNodes().size());
            assertTrue(result.getNodes().stream().anyMatch(n -> n.getNodeId().equals("X")));
            assertFalse(result.getNodes().stream().anyMatch(n -> n.getNodeId().equals("A")));
        }
    }

    @Nested
    @DisplayName("getStrategy() - 获取策略")
    class GetTest {

        @Test
        @DisplayName("获取策略 - 返回完整nodes+edges")
        void testGetStrategy() {
            var dto = buildSimpleStrategy("STR_GET_001");
            strategyService.createStrategy(dto, "admin");

            var result = strategyService.getStrategy("STR_GET_001");

            assertEquals("STR_GET_001", result.getStrategy().getStrategyId());
            assertEquals(2, result.getNodes().size());
            assertEquals(1, result.getEdges().size());
        }

        @Test
        @DisplayName("获取不存在的策略 - 抛异常")
        void testGetNotFound() {
            assertThrows(IllegalArgumentException.class,
                    () -> strategyService.getStrategy("NON_EXIST"));
        }
    }

    @Nested
    @DisplayName("publishStrategy() - 发布策略")
    class PublishTest {

        @Test
        @DisplayName("发布策略 - 生成版本快照,版本号递增")
        void testPublishCreatesVersion() {
            var dto = buildSimpleStrategy("STR_PUB_001");
            strategyService.createStrategy(dto, "admin");

            var version = strategyService.publishStrategy("STR_PUB_001", "admin");

            assertEquals(2, version.getVersion());
            assertNotNull(version.getSnapshot());
            assertTrue(version.getSnapshot().contains("nodes"));

            var strategy = strategyService.getStrategy("STR_PUB_001").getStrategy();
            assertEquals(StrategyStatus.PUBLISHED, strategy.getStatus());
            assertEquals(2, strategy.getCurrentVersion());
        }
    }

    @Nested
    @DisplayName("rollbackStrategy() - 回滚策略")
    class RollbackTest {

        @Test
        @DisplayName("回滚到v1 - 恢复节点和边")
        void testRollbackRestoresNodes() {
            var dto = buildSimpleStrategy("STR_RB_001");
            strategyService.createStrategy(dto, "admin");
            strategyService.publishStrategy("STR_RB_001", "admin");

            var updateDto = StrategyDTO.builder()
                    .strategy(Strategy.builder().strategyId("STR_RB_001").name("v3").scene("TRADE").build())
                    .nodes(List.of(node("A", NodeType.FEATURE_QUERY), node("B", NodeType.RULE_SET), node("C", NodeType.ACTION)))
                    .edges(List.of(edge("A", "B"), edge("B", "C")))
                    .build();
            strategyService.updateStrategy("STR_RB_001", updateDto, "admin");
            strategyService.publishStrategy("STR_RB_001", "admin");

            strategyService.rollbackStrategy("STR_RB_001", 2, "admin");

            var result = strategyService.getStrategy("STR_RB_001");
            assertEquals(2, result.getStrategy().getCurrentVersion());
            assertEquals(2, result.getNodes().size());
        }
    }

    @Nested
    @DisplayName("archiveStrategy() - 归档策略")
    class ArchiveTest {

        @Test
        @DisplayName("归档策略 - 状态变为ARCHIVED")
        void testArchive() {
            var dto = buildSimpleStrategy("STR_ARC_001");
            strategyService.createStrategy(dto, "admin");

            strategyService.archiveStrategy("STR_ARC_001", "admin");

            var strategy = strategyService.getStrategy("STR_ARC_001").getStrategy();
            assertEquals(StrategyStatus.ARCHIVED, strategy.getStatus());
        }
    }

    @Nested
    @DisplayName("listStrategies() - 列表查询")
    class ListTest {

        @Test
        @DisplayName("列出所有策略")
        void testListAll() {
            strategyService.createStrategy(buildSimpleStrategy("STR_L1"), "admin");
            strategyService.createStrategy(buildSimpleStrategy("STR_L2"), "admin");

            var list = strategyService.listStrategies();

            assertTrue(list.size() >= 2);
        }

        @Test
        @DisplayName("按场景筛选")
        void testListByScene() {
            strategyService.createStrategy(buildSimpleStrategy("STR_S1"), "admin");

            var list = strategyService.listByScene("TRADE");

            assertFalse(list.isEmpty());
        }
    }
}
