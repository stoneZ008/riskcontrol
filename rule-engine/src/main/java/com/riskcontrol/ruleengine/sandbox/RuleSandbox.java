package com.riskcontrol.ruleengine.sandbox;

import com.googlecode.aviator.AviatorEvaluator;
import com.googlecode.aviator.AviatorEvaluatorInstance;
import com.googlecode.aviator.Expression;
import com.googlecode.aviator.Feature;
import com.googlecode.aviator.Options;
import com.riskcontrol.ruleengine.function.*;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.*;

/**
 * 规则执行沙箱
 * <p>
 * 通过隔离的 AviatorEvaluatorInstance 提供安全的规则执行环境：
 * <ul>
 *   <li>特性白名单 - 禁用所有扩展特性（循环、赋值、new、模块导入、lambda、静态方法等），
 *       仅保留基础表达式能力（变量访问、算术运算、比较、三元、函数调用）</li>
 *   <li>Java 类白名单 - 仅允许基本类型与 Math，阻止反射和任意类方法调用</li>
 *   <li>内置执行超时 - Aviator EVAL_TIMEOUT_MS 在求值过程中插入超时检查</li>
 *   <li>外部执行超时 - 线程池 + Future 硬超时，作为兜底保护</li>
 *   <li>表达式长度限制 - 防止超大表达式导致 OOM</li>
 * </ul>
 */
@Slf4j
@Component
public class RuleSandbox {

    @Getter
    private final AviatorEvaluatorInstance evaluator;

    private ExecutorService timeoutExecutor;

    @Value("${rule-engine.sandbox.enabled:true}")
    private boolean sandboxEnabled;

    @Value("${rule-engine.sandbox.execution-timeout-ms:1000}")
    private long executionTimeoutMs;

    @Value("${rule-engine.sandbox.max-expression-length:10000}")
    private int maxExpressionLength;

    @Value("${rule-engine.sandbox.thread-pool-size:32}")
    private int threadPoolSize;

    /**
     * 安全特性集 - 空集，禁用所有 Aviator 扩展特性。
     * 基础表达式能力（变量、算术、比较、三元、函数调用）始终可用，不受 FEATURE_SET 控制。
     */
    private static final Set<Feature> SAFE_FEATURES = EnumSet.noneOf(Feature.class);

    /**
     * 允许访问的 Java 类白名单
     */
    private static final Set<Class<?>> ALLOWED_CLASSES = Set.of(
            Math.class,
            String.class,
            Integer.class,
            Long.class,
            Double.class,
            Float.class,
            Boolean.class,
            Number.class,
            java.math.BigDecimal.class,
            java.math.BigInteger.class
    );

    public RuleSandbox() {
        this.evaluator = AviatorEvaluator.newInstance();
    }

    @PostConstruct
    public void init() {
        int coreSize = Math.max(2, threadPoolSize / 2);
        int maxSize = threadPoolSize;
        this.timeoutExecutor = new ThreadPoolExecutor(
                coreSize, maxSize,
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(maxSize * 2),
                r -> {
                    Thread t = new Thread(r, "rule-sandbox-exec");
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );

        if (sandboxEnabled) {
            evaluator.setOption(Options.FEATURE_SET, SAFE_FEATURES);
            evaluator.setOption(Options.ALLOWED_CLASS_SET, ALLOWED_CLASSES);
            evaluator.setOption(Options.EVAL_TIMEOUT_MS, executionTimeoutMs);
            evaluator.setOption(Options.MAX_LOOP_COUNT, 0L);
            log.info("Sandbox security restrictions enabled (feature_set={}, allowed_classes={}, eval_timeout={}ms)",
                    SAFE_FEATURES, ALLOWED_CLASSES.size(), executionTimeoutMs);
        } else {
            log.warn("Sandbox security restrictions DISABLED - not recommended for production");
        }

        evaluator.setOption(Options.ALWAYS_PARSE_FLOATING_POINT_NUMBER_INTO_DECIMAL, true);

        registerFunctions();

        log.info("RuleSandbox initialized: enabled={}, timeout={}ms, maxExprLen={}, threadPool={}-{}",
                sandboxEnabled, executionTimeoutMs, maxExpressionLength, coreSize, maxSize);
    }

    private void registerFunctions() {
        evaluator.addFunction(new RegexMatchFunction());
        evaluator.addFunction(new TimeDiffFunction());
        evaluator.addFunction(new StddevFunction());
        evaluator.addFunction(new PercentileFunction());
        evaluator.addFunction(new GeoDistanceFunction());
        log.info("Custom functions registered: regex_match, time_diff, stddev, percentile, geo_distance");
    }

    /**
     * 校验表达式语法（在沙箱限制下）
     */
    public void validate(String expression) {
        checkExpressionLength(expression);
        try {
            evaluator.validate(expression);
        } catch (Exception e) {
            throw new RuleSandboxException("Expression validation failed: " + e.getMessage(), e);
        }
    }

    /**
     * 在沙箱环境中编译表达式
     */
    public Expression compile(String expression, boolean cached) {
        checkExpressionLength(expression);
        try {
            return evaluator.compile(expression, cached);
        } catch (Exception e) {
            throw new RuleSandboxException("Expression compilation failed: " + e.getMessage(), e);
        }
    }

    /**
     * 在沙箱环境中执行表达式，带双重超时保护：
     * <ol>
     *   <li>Aviator 内置 EVAL_TIMEOUT_MS - 在求值过程中插入检查点</li>
     *   <li>线程池 Future 硬超时 - 作为兜底，防止内置超时失效</li>
     * </ol>
     */
    public Object execute(Expression expression, Map<String, Object> env) {
        if (!sandboxEnabled) {
            return expression.execute(env);
        }

        Future<Object> future = timeoutExecutor.submit(() -> expression.execute(env));

        try {
            return future.get(executionTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            int activeCount = ((ThreadPoolExecutor) timeoutExecutor).getActiveCount();
            log.warn("Rule execution timeout after {}ms, active threads in pool: {} (may leak)",
                    executionTimeoutMs, activeCount);
            throw new RuleSandboxException(
                    "Rule execution timeout after " + executionTimeoutMs + "ms");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw new RuleSandboxException("Rule execution failed: " + cause.getMessage(), cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuleSandboxException("Rule execution interrupted", e);
        }
    }

    private void checkExpressionLength(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new RuleSandboxException("Expression cannot be empty");
        }
        if (expression.length() > maxExpressionLength) {
            throw new RuleSandboxException(
                    "Expression too long: " + expression.length() + " > " + maxExpressionLength);
        }
    }

    public boolean isSandboxEnabled() {
        return sandboxEnabled;
    }

    @PreDestroy
    public void destroy() {
        timeoutExecutor.shutdown();
        try {
            if (!timeoutExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                timeoutExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            timeoutExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("RuleSandbox destroyed");
    }
}
