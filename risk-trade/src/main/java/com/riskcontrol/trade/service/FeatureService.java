package com.riskcontrol.trade.service;

import com.riskcontrol.trade.model.FeatureContext;
import com.riskcontrol.trade.model.TradeContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 特征编排服务
 * <p>
 * 根据交易上下文组装特征，包含三层特征：
 * <ol>
 *   <li>请求参数特征：从 TradeContext 直接提取（amount、userId 等）</li>
 *   <li>实时特征：从 Redis 获取（当前为 Mock，后续对接 feature-service）</li>
 *   <li>离线特征：从 HBase 获取（当前为 Mock，后续对接 feature-service）</li>
 * </ol>
 * 同一请求内特征只查询一次，通过 FeatureContext 复用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FeatureService {

    /**
     * 组装特征上下文
     *
     * @param ctx 交易上下文
     * @return 完整的特征上下文
     */
    public FeatureContext assemble(TradeContext ctx) {
        FeatureContext features = new FeatureContext();

        // 第一层：请求参数特征（直接从交易上下文提取）
        features.put("amount", ctx.getAmount());
        features.put("user_id", ctx.getUserId());
        features.put("merchant_id", ctx.getMerchantId());
        features.put("device_id", ctx.getDeviceId());

        // 第二层：实时特征（Mock，后续对接 feature-service 查 Redis）
        features.put("user.risk_level", fetchUserRiskLevel(ctx.getUserId()));
        features.put("real_time.device_accounts_1h", fetchDeviceAccounts(ctx.getDeviceId()));
        features.put("real_time.trade_count_5min", fetchTradeCount5Min(ctx.getUserId()));
        features.put("real_time.ip_risk_score", fetchIpRiskScore(ctx.getIp()));

        // 第三层：离线特征（Mock，后续对接 feature-service 查 HBase）
        features.put("user.register_days", fetchRegisterDays(ctx.getUserId()));
        features.put("coupon_count_today", fetchCouponCount(ctx.getUserId()));

        log.debug("Feature assembled: transactionId={}, featureCount={}",
                ctx.getTransactionId(), features.toMap().size());

        return features;
    }

    // ========== Mock 特征获取方法（后续替换为 feature-service 调用） ==========

    private int fetchUserRiskLevel(String userId) {
        // Mock：根据 userId 哈希生成 1-5 的风险等级
        return Math.abs(userId.hashCode()) % 5 + 1;
    }

    private int fetchDeviceAccounts(String deviceId) {
        // Mock：根据 deviceId 哈希生成 0-5 的设备关联账号数
        return Math.abs(deviceId.hashCode()) % 6;
    }

    private int fetchTradeCount5Min(String userId) {
        // Mock：5分钟内交易次数
        return Math.abs(userId.hashCode()) % 8;
    }

    private double fetchIpRiskScore(String ip) {
        // Mock：IP 风险评分 0-1
        if (ip == null) return 0.1;
        return (Math.abs(ip.hashCode()) % 100) / 100.0;
    }

    private int fetchRegisterDays(String userId) {
        // Mock：注册天数
        return Math.abs(userId.hashCode() % 365) + 1;
    }

    private int fetchCouponCount(String userId) {
        // Mock：今日领券次数
        return Math.abs(userId.hashCode()) % 5;
    }
}
