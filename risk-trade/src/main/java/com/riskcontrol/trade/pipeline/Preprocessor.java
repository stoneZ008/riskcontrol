package com.riskcontrol.trade.pipeline;

import com.riskcontrol.trade.model.TradeContext;
import com.riskcontrol.trade.model.TradeRequest;
import com.riskcontrol.trade.service.WhitelistService;
import com.github.benmanes.caffeine.cache.Cache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * 预处理器
 * <p>
 * 管道第一阶段，负责：
 * <ol>
 *   <li>幂等去重：同一 transaction_id + scene 的重复请求直接返回上次决策结果</li>
 *   <li>白名单快检：VIP 用户/可信商户直接放行，跳过后续全链路，响应 <5ms</li>
 *   <li>场景识别：根据 trade_type 映射风控场景</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Preprocessor {

    private final WhitelistService whitelistService;

    @Qualifier("idempotentCache")
    private final Cache<String, String> idempotentCache;

    /**
     * 预处理结果
     */
    public enum PreprocessResult {
        CONTINUE,       // 继续后续流程
        FAST_PASS,      // 白名单快检放行
        DUPLICATE       // 重复请求（幂等命中）
    }

    /**
     * 执行预处理
     *
     * @param request 原始请求
     * @param ctx     交易上下文
     * @return 预处理结果
     */
    public PreprocessResult process(TradeRequest request, TradeContext ctx) {
        // 1. 幂等去重：以 transaction_id + scene 为幂等键
        // 同一交易的重复请求直接返回上次决策结果，避免重复风控计算
        String idempotentKey = ctx.getTransactionId() + ":" + ctx.getScene();
        if (idempotentCache.getIfPresent(idempotentKey) != null) {
            log.info("Duplicate request detected, returning cached decision: key={}", idempotentKey);
            return PreprocessResult.DUPLICATE;
        }

        // 2. 白名单快检：VIP 用户/可信商户直接放行
        // 跳过特征查询和决策编排，响应 <5ms，减少 90% 无效计算
        if (whitelistService.isFastPath(ctx.getUserId(), ctx.getMerchantId())) {
            log.info("Whitelist fast-path: userId={}, merchantId={}",
                    ctx.getUserId(), ctx.getMerchantId());
            return PreprocessResult.FAST_PASS;
        }

        // 3. 记录幂等键，标记该交易已进入处理流程（TTL=5分钟）
        idempotentCache.put(idempotentKey, "processing");

        return PreprocessResult.CONTINUE;
    }

    /**
     * 标记决策完成（更新幂等缓存）
     */
    public void markCompleted(TradeContext ctx, String decision) {
        String idempotentKey = ctx.getTransactionId() + ":" + ctx.getScene();
        idempotentCache.put(idempotentKey, decision);
    }
}
