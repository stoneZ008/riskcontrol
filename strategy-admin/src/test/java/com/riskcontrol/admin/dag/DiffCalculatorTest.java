package com.riskcontrol.admin.dag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.riskcontrol.admin.model.StrategyDiff;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DiffCalculator - 版本对比")
class DiffCalculatorTest {

    private DiffCalculator diffCalculator;

    @BeforeEach
    void setup() {
        diffCalculator = new DiffCalculator(new ObjectMapper());
    }

    private String snapshot(List<Map<String, Object>> nodes, List<Map<String, Object>> edges) {
        return """
                {"nodes":%s,"edges":%s}""".formatted(
                new ObjectMapper().valueToTree(nodes).toString(),
                new ObjectMapper().valueToTree(edges).toString()
        );
    }

    private Map<String, Object> nodeMap(String nodeId, String type, String label, String config) {
        return Map.of("nodeId", nodeId, "nodeType", type, "label", label, "config", config);
    }

    private Map<String, Object> edgeMap(String source, String target) {
        return Map.of("edgeId", source + "->" + target, "sourceNodeId", source, "targetNodeId", target);
    }

    @Nested
    @DisplayName("diff() - 版本差异计算")
    class DiffTest {

        @Test
        @DisplayName("新增节点 - 检测到NODE_ADDED")
        void testNodeAdded() {
            var v1 = snapshot(List.of(nodeMap("A", "ACTION", "A", "{}")), List.of());
            var v2 = snapshot(List.of(nodeMap("A", "ACTION", "A", "{}"), nodeMap("B", "RULE_SET", "B", "{}")), List.of());

            var result = diffCalculator.diff(v1, v2, "STR001", 1, 2);

            assertEquals("STR001", result.getStrategyId());
            assertEquals(1, result.getFromVersion());
            assertEquals(2, result.getToVersion());
            assertTrue(result.getChanges().stream().anyMatch(c -> c.getType().equals("NODE_ADDED")));
        }

        @Test
        @DisplayName("删除节点 - 检测到NODE_REMOVED")
        void testNodeRemoved() {
            var v1 = snapshot(List.of(nodeMap("A", "ACTION", "A", "{}"), nodeMap("B", "RULE_SET", "B", "{}")), List.of());
            var v2 = snapshot(List.of(nodeMap("A", "ACTION", "A", "{}")), List.of());

            var result = diffCalculator.diff(v1, v2, "STR001", 1, 2);

            assertTrue(result.getChanges().stream().anyMatch(c -> c.getType().equals("NODE_REMOVED")));
        }

        @Test
        @DisplayName("修改节点配置 - 检测到NODE_CONFIG_CHANGED")
        void testNodeConfigChanged() {
            var v1 = snapshot(List.of(nodeMap("A", "RULE_SET", "A", "{\"ruleIds\":[\"R1\"]}")), List.of());
            var v2 = snapshot(List.of(nodeMap("A", "RULE_SET", "A", "{\"ruleIds\":[\"R1\",\"R2\"]}")), List.of());

            var result = diffCalculator.diff(v1, v2, "STR001", 1, 2);

            var change = result.getChanges().stream()
                    .filter(c -> c.getType().equals("NODE_CONFIG_CHANGED"))
                    .findFirst().orElseThrow();
            assertEquals("{\"ruleIds\":[\"R1\"]}", change.getOldConfig());
            assertEquals("{\"ruleIds\":[\"R1\",\"R2\"]}", change.getNewConfig());
        }

        @Test
        @DisplayName("修改节点类型 - 检测到NODE_TYPE_CHANGED")
        void testNodeTypeChanged() {
            var v1 = snapshot(List.of(nodeMap("A", "RULE_SET", "A", "{}")), List.of());
            var v2 = snapshot(List.of(nodeMap("A", "CONDITION", "A", "{}")), List.of());

            var result = diffCalculator.diff(v1, v2, "STR001", 1, 2);

            assertTrue(result.getChanges().stream().anyMatch(c -> c.getType().equals("NODE_TYPE_CHANGED")));
        }

        @Test
        @DisplayName("新增边 - 检测到EDGE_ADDED")
        void testEdgeAdded() {
            var v1 = snapshot(List.of(nodeMap("A", "FEATURE_QUERY", "A", "{}"), nodeMap("B", "ACTION", "B", "{}")), List.of());
            var v2 = snapshot(List.of(nodeMap("A", "FEATURE_QUERY", "A", "{}"), nodeMap("B", "ACTION", "B", "{}")),
                    List.of(edgeMap("A", "B")));

            var result = diffCalculator.diff(v1, v2, "STR001", 1, 2);

            assertTrue(result.getChanges().stream().anyMatch(c -> c.getType().equals("EDGE_ADDED")));
        }

        @Test
        @DisplayName("删除边 - 检测到EDGE_REMOVED")
        void testEdgeRemoved() {
            var v1 = snapshot(List.of(nodeMap("A", "FEATURE_QUERY", "A", "{}"), nodeMap("B", "ACTION", "B", "{}")),
                    List.of(edgeMap("A", "B")));
            var v2 = snapshot(List.of(nodeMap("A", "FEATURE_QUERY", "A", "{}"), nodeMap("B", "ACTION", "B", "{}")), List.of());

            var result = diffCalculator.diff(v1, v2, "STR001", 1, 2);

            assertTrue(result.getChanges().stream().anyMatch(c -> c.getType().equals("EDGE_REMOVED")));
        }

        @Test
        @DisplayName("无变更 - changes为空")
        void testNoChanges() {
            var v1 = snapshot(List.of(nodeMap("A", "ACTION", "A", "{}")), List.of());
            var v2 = snapshot(List.of(nodeMap("A", "ACTION", "A", "{}")), List.of());

            var result = diffCalculator.diff(v1, v2, "STR001", 1, 2);

            assertTrue(result.getChanges().isEmpty());
        }
    }
}
