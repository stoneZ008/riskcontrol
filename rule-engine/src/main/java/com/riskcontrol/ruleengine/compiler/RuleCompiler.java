package com.riskcontrol.ruleengine.compiler;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.googlecode.aviator.Expression;
import com.riskcontrol.ruleengine.model.CompiledRule;
import com.riskcontrol.ruleengine.model.RuleDefinition;
import com.riskcontrol.ruleengine.sandbox.RuleSandbox;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class RuleCompiler {

    private final RuleValidator validator;
    private final ConflictDetector conflictDetector;
    private final RuleSandbox ruleSandbox;
    private final Cache<String, Expression> compileCache;

    public RuleCompiler(
            RuleValidator validator,
            ConflictDetector conflictDetector,
            RuleSandbox ruleSandbox,
            @Value("${rule-engine.compile-cache.max-size:10000}") int maxCacheSize,
            @Value("${rule-engine.compile-cache.expire-after-write-minutes:60}") int expireAfterWriteMinutes) {
        this.validator = validator;
        this.conflictDetector = conflictDetector;
        this.ruleSandbox = ruleSandbox;
        this.compileCache = Caffeine.newBuilder()
                .maximumSize(maxCacheSize)
                .expireAfterWrite(expireAfterWriteMinutes, TimeUnit.MINUTES)
                .removalListener((key, value, cause) ->
                        log.debug("Compile cache entry evicted: key={}, cause={}", key, cause))
                .build();
        log.info("RuleCompiler initialized with Caffeine cache: max-size={}, expire-after-write={}min",
                maxCacheSize, expireAfterWriteMinutes);
    }

    public CompiledRule compile(RuleDefinition rule) {
        String cacheKey = rule.getRuleId() + ":" + rule.getCurrentVersion();

        Expression cached = compileCache.getIfPresent(cacheKey);
        if (cached != null) {
            log.debug("Rule cache hit: {}", cacheKey);
            return new CompiledRule(rule, cached);
        }

        validator.validate(rule.getExpression());

        conflictDetector.detect(rule);

        Expression expression = ruleSandbox.compile(rule.getExpression(), true);
        compileCache.put(cacheKey, expression);

        log.info("Rule compiled: {} v{}", rule.getRuleId(), rule.getCurrentVersion());
        return new CompiledRule(rule, expression);
    }

    public void evict(String ruleId, int version) {
        String cacheKey = ruleId + ":" + version;
        compileCache.invalidate(cacheKey);
        log.info("Rule cache evicted: {}", cacheKey);
    }

    public void evictAll() {
        compileCache.invalidateAll();
        log.info("All rule cache evicted");
    }

    public int getCacheSize() {
        return (int) compileCache.estimatedSize();
    }
}
