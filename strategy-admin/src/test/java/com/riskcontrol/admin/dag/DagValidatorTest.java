package com.riskcontrol.admin.dag;

import com.riskcontrol.admin.model.NodeType;
import com.riskcontrol.admin.model.StrategyEdge;
import com.riskcontrol.admin.model.StrategyNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DagValidator - DAG 校验器")
class DagValidatorTest {

    private final DagValidator validator = new DagValidator();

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

    @Nested
    @DisplayName("validate() - 合法性校验")
    class ValidateTest {

        @Test
        @DisplayName("合法线性DAG - 校验通过")
        void testValidLinearDag() {
            var nodes = List.of(node("A", NodeType.FEATURE_QUERY), node("B", NodeType.ACTION));
            var edges = List.of(edge("A", "B"));

            var result = validator.validate(nodes, edges);

            assertTrue(result.valid());
            assertTrue(result.errors().isEmpty());
        }

        @Test
        @DisplayName("合法分支DAG - 校验通过")
        void testValidBranchDag() {
            var nodes = List.of(
                    node("start", NodeType.FEATURE_QUERY),
                    node("cond", NodeType.CONDITION),
                    node("branchA", NodeType.RULE_SET),
                    node("branchB", NodeType.RULE_SET),
                    node("merge", NodeType.MERGE),
                    node("end", NodeType.ACTION)
            );
            var edges = List.of(
                    edge("start", "cond"),
                    edge("cond", "branchA"),
                    edge("cond", "branchB"),
                    edge("branchA", "merge"),
                    edge("branchB", "merge"),
                    edge("merge", "end")
            );

            var result = validator.validate(nodes, edges);

            assertTrue(result.valid());
        }

        @Test
        @DisplayName("空节点列表 - 校验失败")
        void testEmptyNodes() {
            var result = validator.validate(List.of(), List.of());

            assertFalse(result.valid());
            assertFalse(result.errors().isEmpty());
        }

        @Test
        @DisplayName("null节点列表 - 校验失败")
        void testNullNodes() {
            var result = validator.validate(null, null);

            assertFalse(result.valid());
        }

        @Test
        @DisplayName("环路检测 - A->B->C->A 校验失败")
        void testCycleDetection() {
            var nodes = List.of(node("A", NodeType.RULE_SET), node("B", NodeType.RULE_SET), node("C", NodeType.RULE_SET));
            var edges = List.of(edge("A", "B"), edge("B", "C"), edge("C", "A"));

            var result = validator.validate(nodes, edges);

            assertFalse(result.valid());
            assertTrue(result.errors().stream().anyMatch(e -> e.contains("cycle")));
        }

        @Test
        @DisplayName("多入口节点 - 校验失败")
        void testMultipleEntryNodes() {
            var nodes = List.of(node("A", NodeType.RULE_SET), node("B", NodeType.RULE_SET), node("C", NodeType.ACTION));
            var edges = List.of(edge("A", "C"));

            var result = validator.validate(nodes, edges);

            assertFalse(result.valid());
            assertTrue(result.errors().stream().anyMatch(e -> e.contains("entry")));
        }

        @Test
        @DisplayName("多出口节点 - 校验失败")
        void testMultipleExitNodes() {
            var nodes = List.of(node("A", NodeType.FEATURE_QUERY), node("B", NodeType.RULE_SET), node("C", NodeType.RULE_SET));
            var edges = List.of(edge("A", "B"));

            var result = validator.validate(nodes, edges);

            assertFalse(result.valid());
            assertTrue(result.errors().stream().anyMatch(e -> e.contains("exit")));
        }

        @Test
        @DisplayName("边引用不存在的源节点 - 校验失败")
        void testEdgeSourceNotFound() {
            var nodes = List.of(node("A", NodeType.ACTION));
            var edges = List.of(edge("X", "A"));

            var result = validator.validate(nodes, edges);

            assertFalse(result.valid());
            assertTrue(result.errors().stream().anyMatch(e -> e.contains("source")));
        }

        @Test
        @DisplayName("边引用不存在的目标节点 - 校验失败")
        void testEdgeTargetNotFound() {
            var nodes = List.of(node("A", NodeType.FEATURE_QUERY));
            var edges = List.of(edge("A", "X"));

            var result = validator.validate(nodes, edges);

            assertFalse(result.valid());
            assertTrue(result.errors().stream().anyMatch(e -> e.contains("target")));
        }

        @Test
        @DisplayName("节点config为空 - 校验失败")
        void testEmptyConfig() {
            var nodes = List.of(
                    StrategyNode.builder().nodeId("A").nodeType(NodeType.FEATURE_QUERY).label("A").config("").build(),
                    StrategyNode.builder().nodeId("B").nodeType(NodeType.ACTION).label("B").config("{}").build()
            );
            var edges = List.of(edge("A", "B"));

            var result = validator.validate(nodes, edges);

            assertFalse(result.valid());
            assertTrue(result.errors().stream().anyMatch(e -> e.contains("config")));
        }

        @Test
        @DisplayName("单节点无边 - 校验通过（既是入口又是出口）")
        void testSingleNode() {
            var nodes = List.of(node("A", NodeType.ACTION));
            var edges = List.<StrategyEdge>of();

            var result = validator.validate(nodes, edges);

            assertTrue(result.valid());
        }
    }
}
