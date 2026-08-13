package com.riskcontrol.ruleengine.service;

import com.riskcontrol.ruleengine.compiler.RuleCompiler;
import com.riskcontrol.ruleengine.compiler.RuleValidator;
import com.riskcontrol.ruleengine.dag.DecisionTree;
import com.riskcontrol.ruleengine.executor.RuleExecutor;
import com.riskcontrol.ruleengine.hotreload.HotReloadManager;
import com.riskcontrol.ruleengine.hotreload.LocalConfigCenter;
import com.riskcontrol.ruleengine.hotreload.RuleChangeEvent;
import com.riskcontrol.ruleengine.model.*;
import com.riskcontrol.ruleengine.repository.*;
import com.riskcontrol.ruleengine.version.VersionManager;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 规则核心服务
 * <p>
 * 负责规则的完整生命周期管理：创建 → 编辑 → 发布 → 回滚 → 下线，
 * 以及在线规则执行与试运行。是规则引擎对外的业务入口。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RuleService {

    private final RuleRepository ruleRepository;           // 规则持久化
    private final VersionRepository versionRepository;     // 版本记录持久化
    private final RuleSetRepository ruleSetRepository;     // 规则集持久化
    private final RuleCompiler ruleCompiler;               // Aviator 表达式编译
    private final RuleValidator ruleValidator;             // 表达式语法校验
    private final RuleExecutor ruleExecutor;               // 规则执行引擎
    private final HotReloadManager hotReloadManager;       // 热更新管理（内存决策树）
    private final LocalConfigCenter configCenter;          // 配置中心（本地实现，可扩展 Nacos）
    private final VersionManager versionManager;           // 版本与审计日志管理

    /**
     * 应用启动时加载所有 ACTIVE 规则到内存，构建决策树
     */
    @PostConstruct
    public void init() {
        reloadAllRules();
    }

    /**
     * 从数据库全量加载 ACTIVE 规则，按场景分组后重建内存决策树
     */
    public void reloadAllRules() {
        List<RuleDefinitionEntity> entities = ruleRepository.findByStatus(RuleStatus.ACTIVE);
        Map<RuleScene, List<RuleDefinition>> rulesByScene = entities.stream()
                .map(this::toModel)
                .collect(Collectors.groupingBy(RuleDefinition::getScene));

        List<RuleSetEntity> ruleSetEntities = ruleSetRepository.findByStatus(RuleSetStatus.ACTIVE);
        Map<RuleScene, List<RuleSet>> ruleSetsByScene = ruleSetEntities.stream()
                .map(this::toRuleSetModel)
                .collect(Collectors.groupingBy(RuleSet::getScene));

        hotReloadManager.reloadAll(rulesByScene, ruleSetsByScene);
        log.info("Loaded {} active rules and {} active rule sets into memory", entities.size(), ruleSetEntities.size());
    }

    /**
     * 创建规则
     * <p>
     * 流程：规则ID去重 → 表达式语法校验 → 初始化为 DRAFT 状态(v1) → 持久化 → 记录初始版本
     *
     * @param rule     规则定义
     * @param operator 操作人
     * @return 持久化后的规则定义（含自增ID）
     */
    @Transactional
    public RuleDefinition createRule(RuleDefinition rule, String operator) {
        // 规则ID全局唯一校验
        if (ruleRepository.existsByRuleId(rule.getRuleId())) {
            throw new IllegalArgumentException("Rule ID already exists: " + rule.getRuleId());
        }

        // Aviator 表达式语法校验，不通过则拒绝创建
        RuleValidator.ValidationResult validation = ruleValidator.validateWithDetail(rule.getExpression());
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Expression invalid: " + validation.errorMessage());
        }

        // 新规则初始状态为 DRAFT，版本号为 1
        rule.setStatus(RuleStatus.DRAFT);
        rule.setCurrentVersion(1);
        rule.setCreatedBy(operator);
        rule.setUpdatedBy(operator);
        rule.setCreatedAt(LocalDateTime.now());
        rule.setUpdatedAt(LocalDateTime.now());

        RuleDefinitionEntity entity = toEntity(rule);
        entity = ruleRepository.save(entity);

        // 记录初始版本快照，供后续回滚使用
        versionManager.createVersion(
                rule.getRuleId(), 1, rule.getRuleName(), rule.getExpression(),
                rule.getFeatures() != null ? String.join(",", rule.getFeatures()) : null,
                rule.getActionType(), rule.getActionDetail(),
                rule.getPriority(), rule.getGrayPercent(),
                "Initial version", operator);

        return toModel(entity);
    }

    /**
     * 更新规则
     * <p>
     * 流程：查找已有规则 → 校验新表达式 → 版本号递增 → 更新字段 → 记录新版本快照 → 发布热更新事件
     *
     * @param ruleId   规则ID
     * @param update   待更新的规则内容
     * @param operator 操作人
     * @return 更新后的规则定义
     */
    @Transactional
    public RuleDefinition updateRule(String ruleId, RuleDefinition update, String operator) {
        RuleDefinitionEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));

        // 校验新表达式语法
        RuleValidator.ValidationResult validation = ruleValidator.validateWithDetail(update.getExpression());
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Expression invalid: " + validation.errorMessage());
        }

        // 版本号递增，保留旧表达式用于审计
        String oldExpression = entity.getExpression();
        int newVersion = entity.getCurrentVersion() + 1;

        // 更新规则字段
        entity.setRuleName(update.getRuleName());
        entity.setDescription(update.getDescription());
        entity.setExpression(update.getExpression());
        entity.setFeatures(update.getFeatures() != null ? String.join(",", update.getFeatures()) : null);
        entity.setActionType(update.getActionType());
        entity.setActionDetail(update.getActionDetail());
        entity.setPriority(update.getPriority());
        entity.setGrayPercent(update.getGrayPercent());
        entity.setCurrentVersion(newVersion);
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(LocalDateTime.now());

        entity = ruleRepository.save(entity);

        // 记录新版本快照
        versionManager.createVersion(
                ruleId, newVersion, entity.getRuleName(), update.getExpression(),
                entity.getFeatures(), update.getActionType(), update.getActionDetail(),
                update.getPriority(), update.getGrayPercent(),
                "Updated expression", operator);

        // 通过配置中心发布变更事件，触发热更新（内存决策树重建）
        configCenter.publishChange(ruleId, new RuleChangeEvent(
                ruleId, RuleChangeEvent.ChangeType.UPDATE,
                newVersion - 1, newVersion, operator));

        // 增量更新内存决策树
        hotReloadManager.upsertRule(toModel(entity));

        return toModel(entity);
    }

    /**
     * 发布规则
     * <p>
     * 将规则状态从 DRAFT 变更为 ACTIVE，使其参与在线决策。
     * 发布后触发全量规则重载，重建内存决策树。
     *
     * @param ruleId   规则ID
     * @param operator 操作人
     */
    @Transactional
    public void publishRule(String ruleId, String operator) {
        RuleDefinitionEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));

        RuleStatus oldStatus = entity.getStatus();
        entity.setStatus(RuleStatus.ACTIVE);
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(LocalDateTime.now());
        ruleRepository.save(entity);

        // 记录审计日志
        versionManager.audit(ruleId, "PUBLISH", operator, null, entity.getCurrentVersion(),
                "Status: " + oldStatus + " -> ACTIVE");

        // 发布热更新事件
        configCenter.publishChange(ruleId, new RuleChangeEvent(
                ruleId, RuleChangeEvent.ChangeType.PUBLISH,
                entity.getCurrentVersion(), entity.getCurrentVersion(), operator));

        // 增量更新内存决策树
        hotReloadManager.upsertRule(toModel(entity));
    }

    /**
     * 回滚规则到指定历史版本
     * <p>
     * 从版本快照中恢复表达式、动作、优先级等字段，版本号回退至目标版本。
     * 回滚后触发热更新，重建内存决策树。
     *
     * @param ruleId        规则ID
     * @param targetVersion 目标版本号
     * @param operator      操作人
     */
    @Transactional
    public void rollbackRule(String ruleId, int targetVersion, String operator) {
        // 查找目标版本快照
        RuleVersionEntity versionEntity = versionRepository.findByRuleIdAndVersion(ruleId, targetVersion)
                .orElseThrow(() -> new IllegalArgumentException("Version not found: " + ruleId + " v" + targetVersion));

        RuleDefinitionEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));

        // 记录回滚前版本号，用于审计
        int fromVersion = entity.getCurrentVersion();

        // 从版本快照恢复规则字段
        entity.setExpression(versionEntity.getExpression());
        entity.setFeatures(versionEntity.getFeatures());
        entity.setActionType(versionEntity.getActionType());
        entity.setActionDetail(versionEntity.getActionDetail());
        entity.setPriority(versionEntity.getPriority());
        entity.setGrayPercent(versionEntity.getGrayPercent());
        entity.setCurrentVersion(targetVersion);
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(LocalDateTime.now());

        ruleRepository.save(entity);

        // 记录审计日志
        versionManager.audit(ruleId, "ROLLBACK", operator, fromVersion, targetVersion,
                "Rolled back to v" + targetVersion);

        // 发布热更新事件
        configCenter.publishChange(ruleId, new RuleChangeEvent(
                ruleId, RuleChangeEvent.ChangeType.ROLLBACK,
                fromVersion, targetVersion, operator));

        // 增量更新内存决策树
        hotReloadManager.upsertRule(toModel(entity));
    }

    /**
     * 下线规则（软删除）
     * <p>
     * 将规则状态置为 DISABLED，不物理删除数据。下线后触发热更新。
     *
     * @param ruleId   规则ID
     * @param operator 操作人
     */
    @Transactional
    public void deleteRule(String ruleId, String operator) {
        RuleDefinitionEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));

        // 软删除：状态置为 DISABLED
        entity.setStatus(RuleStatus.DISABLED);
        entity.setUpdatedBy(operator);
        entity.setUpdatedAt(LocalDateTime.now());
        ruleRepository.save(entity);

        // 记录审计日志
        versionManager.audit(ruleId, "DELETE", operator, entity.getCurrentVersion(), null, "Rule disabled");

        // 发布热更新事件
        configCenter.publishChange(ruleId, new RuleChangeEvent(
                ruleId, RuleChangeEvent.ChangeType.DELETE,
                entity.getCurrentVersion(), 0, operator));

        // 增量移除内存决策树中的规则
        hotReloadManager.removeRule(ruleId, entity.getScene());
    }

    public List<RuleDefinition> listRules() {
        return ruleRepository.findAll().stream()
                .map(this::toModel)
                .collect(Collectors.toList());
    }

    public List<RuleDefinition> listRulesByScene(RuleScene scene) {
        return ruleRepository.findBySceneAndStatus(scene, RuleStatus.ACTIVE).stream()
                .map(this::toModel)
                .collect(Collectors.toList());
    }

    public RuleDefinition getRule(String ruleId) {
        return ruleRepository.findByRuleId(ruleId)
                .map(this::toModel)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));
    }

    /**
     * 执行规则决策
     * <p>
     * 流程：DAG决策树筛选规则 → 执行器批量求值 → 更新命中率统计 → 按优先级返回决策结果
     * <p>
     * 决策优先级：BLOCK > LIMIT > REVIEW > PASS，即任一规则命中拦截则整体拦截，
     * 否则任一规则命中限流则整体限流，否则任一规则命中人审则整体转人审，都不命中则放行。
     * 异常时返回降级结果（放行 + 降级标记），保障业务可用性。
     *
     * @param scene   风控场景（交易、营销、账号等）
     * @param context 特征上下文，包含实时/离线特征值
     * @return 决策结果
     */
    public DecisionResult execute(RuleScene scene, FeatureContext context) {
        return execute(scene, null, context);
    }

    /**
     * 执行规则决策（指定规则集）
     * <p>
     * 流程：DAG决策树筛选规则 -> 执行器批量求值 -> 更新命中率统计 -> 按优先级返回决策结果
     * <p>
     * 决策优先级：BLOCK > LIMIT > REVIEW > PASS，即任一规则命中拦截则整体拦截，
     * 否则任一规则命中限流则整体限流，否则任一规则命中人审则整体转人审，都不命中则放行。
     * 异常时返回降级结果（放行 + 降级标记），保障业务可用性。
     *
     * @param scene     风控场景（交易、营销、账号等）
     * @param ruleSetId 指定规则集ID，为 null 时执行该场景下所有规则集
     * @param context   特征上下文，包含实时/离线特征值
     * @return 决策结果
     */
    public DecisionResult execute(RuleScene scene, String ruleSetId, FeatureContext context) {
        long start = System.nanoTime();
        String traceId = UUID.randomUUID().toString();

        try {
            // 通过决策树按场景+特征筛选需要执行的规则集合
            DecisionTree decisionTree = hotReloadManager.getDecisionTree();
            List<RuleDefinition> rules = decisionTree.getRulesToExecute(scene, ruleSetId, context);

            // 无匹配规则，直接放行
            if (rules.isEmpty()) {
                return withTraceId(DecisionResult.pass(new ArrayList<>(), 0), traceId);
            }

            // 批量执行规则求值
            List<RuleHitResult> results = ruleExecutor.execute(rules, context);

            // 更新决策树中的命中率统计，用于后续自适应调度
            for (RuleHitResult result : results) {
                decisionTree.updateHitRate(result.getRuleId(), result.isHit());
            }

            long elapsed = (System.nanoTime() - start) / 1_000_000;

            // 按优先级判定最终决策：BLOCK > LIMIT > REVIEW > PASS
            for (RuleHitResult r : results) {
                if (r.isBlock()) {
                    return withTraceId(DecisionResult.block(results, elapsed), traceId);
                }
            }
            for (RuleHitResult r : results) {
                if (r.isLimit()) {
                    return withTraceId(DecisionResult.limit(results, elapsed), traceId);
                }
            }
            for (RuleHitResult r : results) {
                if (r.isReview()) {
                    return withTraceId(DecisionResult.review(results, elapsed), traceId);
                }
            }

            return withTraceId(DecisionResult.pass(results, elapsed), traceId);
        } catch (Exception e) {
            long elapsed = (System.nanoTime() - start) / 1_000_000;
            log.error("Rule execution degraded: scene={}, traceId={}, elapsed={}ms", scene, traceId, elapsed, e);
            DecisionResult degraded = DecisionResult.degraded("Rule execution failed: " + e.getMessage());
            degraded.setTraceId(traceId);
            return degraded;
        }
    }

    private DecisionResult withTraceId(DecisionResult result, String traceId) {
        result.setTraceId(traceId);
        return result;
    }

    /**
     * 试运行规则表达式
     * <p>
     * 不持久化、不发布，仅构造临时规则在内存中执行，用于规则编辑时的实时验证。
     *
     * @param expression 待测试的 Aviator 表达式
     * @param context    特征上下文
     * @return 执行结果（命中/未命中/错误）
     */
    public RuleHitResult testRule(String expression, FeatureContext context) {
        // 先校验表达式语法
        RuleValidator.ValidationResult validation = ruleValidator.validateWithDetail(expression);
        if (!validation.isValid()) {
            return RuleHitResult.error("test", validation.errorMessage());
        }

        // 构造临时规则，不入库，仅用于一次性执行
        RuleDefinition testRule = RuleDefinition.builder()
                .ruleId("test")
                .ruleName("test")
                .scene(RuleScene.TRADE)
                .priority(1)
                .status(RuleStatus.ACTIVE)
                .expression(expression)
                .actionType(ActionType.REVIEW)
                .currentVersion(1)
                .grayPercent(100)
                .build();

        return ruleExecutor.executeSingle(testRule, context);
    }

    // ==================== 实体与模型转换 ====================

    /** JPA Entity → 领域模型 */
    private RuleDefinition toModel(RuleDefinitionEntity entity) {
        return RuleDefinition.builder()
                .id(entity.getId())
                .ruleId(entity.getRuleId())
                .ruleName(entity.getRuleName())
                .scene(entity.getScene())
                .description(entity.getDescription())
                .priority(entity.getPriority())
                .status(entity.getStatus())
                .expression(entity.getExpression())
                .features(entity.getFeatureList())
                .actionType(entity.getActionType())
                .actionDetail(entity.getActionDetail())
                .actionExpireHours(entity.getActionExpireHours())
                .grayPercent(entity.getGrayPercent())
                .ruleSetId(entity.getRuleSetId())
                .startTime(entity.getStartTime())
                .endTime(entity.getEndTime())
                .currentVersion(entity.getCurrentVersion())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    /** 领域模型 → JPA Entity（features 列表转为逗号分隔字符串存储） */
    private RuleDefinitionEntity toEntity(RuleDefinition model) {
        RuleDefinitionEntity entity = new RuleDefinitionEntity();
        BeanUtils.copyProperties(model, entity);
        if (model.getFeatures() != null) {
            entity.setFeatures(String.join(",", model.getFeatures()));
        }
        entity.setRuleSetId(model.getRuleSetId());
        return entity;
    }

    private RuleSet toRuleSetModel(RuleSetEntity entity) {
        return RuleSet.builder()
                .id(entity.getId())
                .ruleSetId(entity.getRuleSetId())
                .ruleSetName(entity.getRuleSetName())
                .scene(entity.getScene())
                .description(entity.getDescription())
                .routingFeature(entity.getRoutingFeature())
                .routingValue(entity.getRoutingValue())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
