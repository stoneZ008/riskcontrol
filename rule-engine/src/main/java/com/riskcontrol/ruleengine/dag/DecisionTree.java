package com.riskcontrol.ruleengine.dag;

import com.riskcontrol.ruleengine.model.*;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * DAG 决策树
 * <p>
 * 将规则按场景（TRADE/MARKETING/ACCOUNT）和持久化规则集组织为树形结构，
 * 执行时通过规则集的路由特征值做剪枝，只执行必要的规则子集，降低计算开销。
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
     * 构建决策树（兼容重载，无规则集时仅按规则构建）
     *
     * @param rulesByScene 按场景分组的规则列表
     */
    public void build(Map<RuleScene, List<RuleDefinition>> rulesByScene) {
        build(rulesByScene, Collections.emptyMap());
    }

    /**
     * 构建决策树
     * <p>
     * 按场景分组，每个场景下根据持久化规则集创建对应的规则集节点：
     * <ul>
     *   <li>每个 ACTIVE 规则集创建一个 DagNode，使用规则集的 routingFeature/routingValue 做路由</li>
     *   <li>规则按其 ruleSetId 归类到对应规则集节点</li>
     *   <li>没有 ruleSetId 的规则归入"默认规则集"节点（无路由条件，始终执行）</li>
     * </ul>
     *
     * @param rulesByScene   按场景分组的规则列表
     * @param ruleSetsByScene 按场景分组的规则集列表
     */
    public void build(Map<RuleScene, List<RuleDefinition>> rulesByScene,
                      Map<RuleScene, List<RuleSet>> ruleSetsByScene) {
        DagNode newRoot = new DagNode("root", "ROOT", DagNode.DagNodeType.ROOT);
        Map<RuleScene, DagNode> newSceneRoots = new HashMap<>();

        for (Map.Entry<RuleScene, List<RuleDefinition>> entry : rulesByScene.entrySet()) {
            RuleScene scene = entry.getKey();

            // 创建场景路由节点
            DagNode sceneNode = new DagNode(
                    "scene_" + scene.name(),
                    scene.name(),
                    DagNode.DagNodeType.ROUTE
            );

            // 按优先级排序（priority 值越小优先级越高）
            List<RuleDefinition> sorted = entry.getValue().stream()
                    .sorted(Comparator.comparingInt(RuleDefinition::getPriority))
                    .collect(Collectors.toList());

            // 构建该场景下的规则集节点：ruleSetId -> DagNode
            Map<String, DagNode> ruleSetNodes = new LinkedHashMap<>();
            // 默认规则集节点，用于容纳没有 ruleSetId 的规则
            DagNode defaultNode = new DagNode(
                    sceneNode.getId() + "_default",
                    "默认规则集",
                    DagNode.DagNodeType.RULE_SET
            );
            ruleSetNodes.put(null, defaultNode);

            // 根据持久化规则集创建节点
            List<RuleSet> ruleSets = ruleSetsByScene.getOrDefault(scene, Collections.emptyList());
            for (RuleSet ruleSet : ruleSets) {
                if (!ruleSet.isActive()) {
                    continue;
                }
                DagNode node = new DagNode(
                        sceneNode.getId() + "_rs_" + ruleSet.getRuleSetId(),
                        ruleSet.getRuleSetName(),
                        DagNode.DagNodeType.RULE_SET
                );
                node.setRoutingFeature(ruleSet.getRoutingFeature());
                node.setRoutingValue(parseRoutingValue(ruleSet.getRoutingValue()));
                ruleSetNodes.put(ruleSet.getRuleSetId(), node);
            }

            // 按规则的 ruleSetId 归类到对应规则集节点
            for (RuleDefinition rule : sorted) {
                String rsId = rule.getRuleSetId();
                DagNode target = ruleSetNodes.get(rsId);
                if (target == null) {
                    // 规则集不存在或未激活，回退到默认规则集
                    target = defaultNode;
                }
                target.addRule(rule);
            }

            // 挂载规则集到场景节点（空规则集不挂载）
            for (DagNode node : ruleSetNodes.values()) {
                if (node.getRuleCount() > 0) {
                    sceneNode.addChild(node);
                }
            }

            newSceneRoots.put(scene, sceneNode);
            newRoot.addChild(sceneNode);

            log.info("Decision tree built for scene {}: {} rule sets, {} rules",
                    scene, ruleSetNodes.size(), sorted.size());
        }

        // 原子替换：先替换 sceneRoots，再替换 root，确保读线程看到一致的状态
        this.sceneRoots = newSceneRoots;
        this.root = newRoot;
    }

    /**
     * 获取需要执行的规则集合（兼容重载，不指定规则集）
     *
     * @param scene   风控场景
     * @param context 特征上下文
     * @return 需要执行的规则列表（按优先级排序）
     */
    public List<RuleDefinition> getRulesToExecute(RuleScene scene, FeatureContext context) {
        return getRulesToExecute(scene, null, context);
    }

    /**
     * 获取需要执行的规则集合
     * <p>
     * 若指定 ruleSetId，则只返回该规则集下的规则；
     * 否则遍历场景下的所有规则集节点，根据路由特征值做剪枝：
     * 若特征值不满足规则集的路由阈值，则跳过该规则集（DAG 剪枝），
     * 最后合并所有命中的规则集并按优先级排序返回。
     *
     * @param scene     风控场景
     * @param ruleSetId 指定规则集ID，为 null 时遍历所有规则集
     * @param context   特征上下文
     * @return 需要执行的规则列表（按优先级排序）
     */
    public List<RuleDefinition> getRulesToExecute(RuleScene scene, String ruleSetId, FeatureContext context) {
        Map<RuleScene, DagNode> sceneRootsSnapshot = this.sceneRoots;
        DagNode sceneRoot = sceneRootsSnapshot.get(scene);
        if (sceneRoot == null) {
            return Collections.emptyList();
        }

        List<RuleDefinition> rules = new ArrayList<>();

        if (ruleSetId != null) {
            // 指定规则集：仅返回该规则集的规则
            for (DagNode child : sceneRoot.getChildren()) {
                if (child.getType() == DagNode.DagNodeType.RULE_SET
                        && child.getId().endsWith("_rs_" + ruleSetId)) {
                    rules.addAll(child.getRules());
                    break;
                }
            }
        } else {
            // 遍历所有规则集，按路由条件剪枝
            for (DagNode child : sceneRoot.getChildren()) {
                if (child.getType() == DagNode.DagNodeType.RULE_SET) {
                    // 路由剪枝：若规则集有路由条件，检查特征值是否满足阈值
                    if (child.getRoutingFeature() != null && child.getRoutingValue() != null) {
                        Object value = context.get(child.getRoutingFeature());
                        if (!satisfiesRouting(value, child.getRoutingValue())) {
                            log.debug("DAG prune: skip {} ({}={} < {})",
                                    child.getLabel(), child.getRoutingFeature(), value, child.getRoutingValue());
                            continue;
                        }
                    }
                    rules.addAll(child.getRules());
                }
            }
        }

        // 合并后按优先级排序，同优先级下命中率高的规则优先执行（自适应调度）
        rules.sort(Comparator
                .comparingInt(RuleDefinition::getPriority)
                .thenComparingDouble((RuleDefinition r) -> -ruleHitRates.getOrDefault(r.getRuleId(), 0.0)));
        return rules;
    }

    /**
     * 解析路由阈值为数值类型：优先 Integer，其次 Double，最后保持字符串
     *
     * @param raw 路由阈值的字符串表示
     * @return 解析后的阈值对象
     */
    private Object parseRoutingValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            // fall through
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException ignored) {
            // fall through
        }
        return raw.trim();
    }

    /**
     * 判断特征值是否满足路由阈值（数值比较：value >= threshold）
     *
     * @param value     特征上下文中的值
     * @param threshold 规则集的路由阈值
     * @return true 表示满足路由条件
     */
    private boolean satisfiesRouting(Object value, Object threshold) {
        if (value == null) {
            return false;
        }
        if (value instanceof Number num && threshold instanceof Number t) {
            return num.doubleValue() >= t.doubleValue();
        }
        // 非数值类型，回退到字符串相等比较
        return String.valueOf(value).equals(String.valueOf(threshold));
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
