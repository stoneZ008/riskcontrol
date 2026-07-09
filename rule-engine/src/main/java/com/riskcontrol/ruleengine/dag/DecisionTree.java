package com.riskcontrol.ruleengine.dag;

import com.riskcontrol.ruleengine.model.*;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * DAG 决策树
 * <p>
 * 将规则按场景（TRADE/MARKETING/ACCOUNT）和特征条件组织为树形结构，
 * 执行时通过路由特征值做剪枝，只执行必要的规则子集，降低计算开销。
 * <p>
 * 树结构：
 * <pre>
 * ROOT
 *  ├── scene_TRADE
 *  │    ├── 通用规则集（无特殊路由条件）
 *  │    ├── 高风险规则集（路由条件：user.risk_level >= 3）
 *  │    └── 大额规则集  （路由条件：amount >= 10000）
 *  ├── scene_MARKETING
 *  │    └── ...
 *  └── scene_ACCOUNT
 *       └── ...
 * </pre>
 */
@Slf4j
public class DecisionTree {

    private volatile DagNode root;                              // 根节点
    private volatile Map<RuleScene, DagNode> sceneRoots;        // 场景 -> 场景根节点映射
    private final Map<String, Double> ruleHitRates;             // 规则ID -> 滑动平均命中率

    public DecisionTree() {
        this.root = new DagNode("root", "ROOT", DagNode.DagNodeType.ROOT);
        this.sceneRoots = new HashMap<>();
        this.ruleHitRates = new ConcurrentHashMap<>();
    }

    /**
     * 构建决策树
     * <p>
     * 按场景分组，每个场景下创建三个规则集节点：
     * <ul>
     *   <li>通用规则集 — 无路由条件，始终执行</li>
     *   <li>高风险规则集 — 路由条件 user.risk_level >= 3</li>
     *   <li>大额规则集 — 路由条件 amount >= 10000</li>
     * </ul>
     * 规则按表达式内容自动归类到对应规则集。
     *
     * @param rulesByScene 按场景分组的规则列表
     */
    public void build(Map<RuleScene, List<RuleDefinition>> rulesByScene) {
        DagNode newRoot = new DagNode("root", "ROOT", DagNode.DagNodeType.ROOT);
        Map<RuleScene, DagNode> newSceneRoots = new HashMap<>();

        for (Map.Entry<RuleScene, List<RuleDefinition>> entry : rulesByScene.entrySet()) {
            // 创建场景路由节点
            DagNode sceneNode = new DagNode(
                    "scene_" + entry.getKey().name(),
                    entry.getKey().name(),
                    DagNode.DagNodeType.ROUTE
            );

            // 按优先级排序（priority 值越小优先级越高）
            List<RuleDefinition> sorted = entry.getValue().stream()
                    .sorted(Comparator.comparingInt(RuleDefinition::getPriority))
                    .collect(Collectors.toList());

            // 通用规则集：无路由条件，始终执行
            DagNode generalNode = new DagNode(
                    sceneNode.getId() + "_general",
                    "通用规则集",
                    DagNode.DagNodeType.RULE_SET
            );

            // 高风险规则集：路由条件 user.risk_level >= 3
            DagNode highRiskNode = new DagNode(
                    sceneNode.getId() + "_high_risk",
                    "高风险规则集",
                    DagNode.DagNodeType.RULE_SET
            );
            highRiskNode.setRoutingFeature("user.risk_level");
            highRiskNode.setRoutingValue(3);

            // 大额规则集：路由条件 amount >= 10000
            DagNode largeAmountNode = new DagNode(
                    sceneNode.getId() + "_large_amount",
                    "大额规则集",
                    DagNode.DagNodeType.RULE_SET
            );
            largeAmountNode.setRoutingFeature("amount");
            largeAmountNode.setRoutingValue(10000);

            // 根据规则 features 标签归类，无标签时回退到表达式内容匹配
            for (RuleDefinition rule : sorted) {
                List<String> ruleFeatures = rule.getFeatures();
                if (ruleFeatures != null && !ruleFeatures.isEmpty()) {
                    if (ruleFeatures.contains("high_risk")) {
                        highRiskNode.addRule(rule);
                        continue;
                    }
                    if (ruleFeatures.contains("large_amount")) {
                        largeAmountNode.addRule(rule);
                        continue;
                    }
                }
                // 回退：基于表达式内容的启发式分类
                String expr = rule.getExpression();
                if (expr.contains("risk_level") && expr.contains("amount")) {
                    highRiskNode.addRule(rule);
                } else if (expr.contains("amount") && (expr.contains("> 10000") || expr.contains(">10000"))) {
                    largeAmountNode.addRule(rule);
                } else {
                    generalNode.addRule(rule);
                }
            }

            // 挂载规则集到场景节点（空规则集不挂载）
            sceneNode.addChild(generalNode);
            if (!highRiskNode.getRules().isEmpty()) {
                sceneNode.addChild(highRiskNode);
            }
            if (!largeAmountNode.getRules().isEmpty()) {
                sceneNode.addChild(largeAmountNode);
            }

            newSceneRoots.put(entry.getKey(), sceneNode);
            newRoot.addChild(sceneNode);

            log.info("Decision tree built for scene {}: general={}, high_risk={}, large_amount={}",
                    entry.getKey(), generalNode.getRuleCount(),
                    highRiskNode.getRuleCount(), largeAmountNode.getRuleCount());
        }

        // 原子替换：先替换 sceneRoots，再替换 root，确保读线程看到一致的状态
        this.sceneRoots = newSceneRoots;
        this.root = newRoot;
    }

    /**
     * 获取需要执行的规则集合
     * <p>
     * 遍历场景下的规则集节点，根据路由特征值做剪枝：
     * 若特征值不满足规则集的路由阈值，则跳过该规则集（DAG 剪枝），
     * 最后合并所有命中的规则集并按优先级排序返回。
     *
     * @param scene   风控场景
     * @param context 特征上下文
     * @return 需要执行的规则列表（按优先级排序）
     */
    public List<RuleDefinition> getRulesToExecute(RuleScene scene, FeatureContext context) {
        Map<RuleScene, DagNode> sceneRootsSnapshot = this.sceneRoots;
        DagNode sceneRoot = sceneRootsSnapshot.get(scene);
        if (sceneRoot == null) {
            return Collections.emptyList();
        }

        List<RuleDefinition> rules = new ArrayList<>();

        for (DagNode child : sceneRoot.getChildren()) {
            if (child.getType() == DagNode.DagNodeType.RULE_SET) {
                // 路由剪枝：若规则集有路由条件，检查特征值是否满足阈值
                if (child.getRoutingFeature() != null) {
                    Object value = context.get(child.getRoutingFeature());
                    if (value instanceof Number num && child.getRoutingValue() instanceof Integer threshold) {
                        if (num.doubleValue() < threshold) {
                            log.debug("DAG prune: skip {} ({}={} < {})",
                                    child.getLabel(), child.getRoutingFeature(), value, threshold);
                            continue;
                        }
                    }
                }
                rules.addAll(child.getRules());
            }
        }

        // 合并后按优先级排序，同优先级下命中率高的规则优先执行（自适应调度）
        rules.sort(Comparator
                .comparingInt(RuleDefinition::getPriority)
                .thenComparingDouble((RuleDefinition r) -> -ruleHitRates.getOrDefault(r.getRuleId(), 0.0)));
        return rules;
    }

    /**
     * 更新规则命中率（指数滑动平均）
     * <p>
     * 使用 EMA（Exponential Moving Average）平滑更新：新命中率 = 旧命中率 * 0.9 + 本次结果 * 0.1。
     * 命率越高的规则在后续调度中可获得更高优先级，用于自适应优化决策路径。
     *
     * @param ruleId 规则ID
     * @param hit    本次是否命中
     */
    public void updateHitRate(String ruleId, boolean hit) {
        ruleHitRates.compute(ruleId, (k, current) -> {
            double v = (current == null) ? 0.0 : current;
            return v * 0.9 + (hit ? 0.1 : 0.0);
        });
    }

    public double getHitRate(String ruleId) {
        return ruleHitRates.getOrDefault(ruleId, 0.0);
    }

    /**
     * 清理不在指定规则ID集合中的过期命中率记录
     */
    public void cleanStaleHitRates(Set<String> activeRuleIds) {
        ruleHitRates.keySet().retainAll(activeRuleIds);
    }

    public int getTotalRuleCount() {
        return root.getTotalRuleCount();
    }

    public DagNode getRoot() {
        return root;
    }
}
