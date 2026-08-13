package com.riskcontrol.admin.dag;

import com.riskcontrol.admin.model.NodeType;
import com.riskcontrol.admin.model.StrategyEdge;
import com.riskcontrol.admin.model.StrategyNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DagCompiler - DAG 编译器")
class DagCompilerTest {

    private final DagCompiler compiler = new DagCompiler();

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

    private StrategyEdge edgeWithCondition(String source, String target, String condition) {
        return StrategyEdge.builder()
                .edgeId(source + "->" + target)
                .sourceNodeId(source).targetNodeId(target)
                .condition(condition)
                .build();
    }

    @Nested
    @DisplayName("compile() - 编译执行计划")
    class CompileTest {

        @Test
        @DisplayName("线性DAG(A->B->C) - 3层每层1节点")
        void testLinearDag() {
            var nodes = List.of(node("A", NodeType.FEATURE_QUERY), node("B", NodeType.RULE_SET), node("C", NodeType.ACTION));
            var edges = List.of(edge("A", "B"), edge("B", "C"));

            var plan = compiler.compile(nodes, edges);

            assertEquals(3, plan.getLayers().size());
            assertEquals(1, plan.getLayers().get(0).size());
            assertEquals("A", plan.getLayers().get(0).get(0).getNodeId());
            assertEquals("C", plan.getLayers().get(2).get(0).getNodeId());
        }

        @Test
        @DisplayName("分支DAG(A->B,A->C,B->D,C->D) - 3层第2层2节点")
        void testBranchDag() {
            var nodes = List.of(
                    node("A", NodeType.FEATURE_QUERY),
                    node("B", NodeType.RULE_SET),
                    node("C", NodeType.RULE_SET),
                    node("D", NodeType.MERGE)
            );
            var edges = List.of(edge("A", "B"), edge("A", "C"), edge("B", "D"), edge("C", "D"));

            var plan = compiler.compile(nodes, edges);

            assertEquals(3, plan.getLayers().size());
            assertEquals(1, plan.getLayers().get(0).size());
            assertEquals(2, plan.getLayers().get(1).size());
            assertEquals(1, plan.getLayers().get(2).size());
        }

        @Test
        @DisplayName("单节点DAG - 1层")
        void testSingleNode() {
            var nodes = List.of(node("A", NodeType.ACTION));

            var plan = compiler.compile(nodes, List.of());

            assertEquals(1, plan.getLayers().size());
            assertEquals(1, plan.getLayers().get(0).size());
        }

        @Test
        @DisplayName("边条件映射 - 正确提取condition")
        void testEdgeConditions() {
            var nodes = List.of(
                    node("A", NodeType.CONDITION),
                    node("B", NodeType.RULE_SET),
                    node("C", NodeType.RULE_SET)
            );
            var edges = List.of(
                    edgeWithCondition("A", "B", "amount > 10000"),
                    edgeWithCondition("A", "C", "amount <= 10000")
            );

            var plan = compiler.compile(nodes, edges);

            assertEquals(2, plan.getEdgeConditions().size());
            assertEquals("amount > 10000", plan.getEdgeConditions().get("A->B"));
            assertEquals("amount <= 10000", plan.getEdgeConditions().get("A->C"));
        }

        @Test
        @DisplayName("无条件的边 - condition为null")
        void testNullCondition() {
            var nodes = List.of(node("A", NodeType.FEATURE_QUERY), node("B", NodeType.ACTION));
            var edges = List.of(edge("A", "B"));

            var plan = compiler.compile(nodes, edges);

            assertEquals(1, plan.getEdgeConditions().size());
            assertNull(plan.getEdgeConditions().get("A->B"));
        }

        @Test
        @DisplayName("菱形DAG - 4层结构")
        void testDiamondDag() {
            var nodes = List.of(
                    node("A", NodeType.FEATURE_QUERY),
                    node("B", NodeType.CONDITION),
                    node("C", NodeType.RULE_SET),
                    node("D", NodeType.ACTION)
            );
            var edges = List.of(edge("A", "B"), edge("B", "C"), edge("C", "D"));

            var plan = compiler.compile(nodes, edges);

            assertEquals(4, plan.getLayers().size());
        }
    }
}
