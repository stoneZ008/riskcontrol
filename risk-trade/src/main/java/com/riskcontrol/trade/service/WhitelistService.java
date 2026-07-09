package com.riskcontrol.trade.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 白名单快检服务
 * <p>
 * VIP 用户/可信商家在预处理阶段直接放行，跳过特征查询和决策编排，响应 <5ms。
 * 白名单列表通过配置项管理，后续可对接配置中心动态刷新。
 */
@Slf4j
@Component
public class WhitelistService {

    private final Set<String> whitelistedUsers;
    private final Set<String> whitelistedMerchants;

    public WhitelistService(
            @Value("${risk-trade.whitelist.users:vip_001,vip_002}") String users,
            @Value("${risk-trade.whitelist.merchants:m_trusted_001}") String merchants) {
        this.whitelistedUsers = parseCsv(users);
        this.whitelistedMerchants = parseCsv(merchants);
        log.info("Whitelist loaded: {} users, {} merchants",
                whitelistedUsers.size(), whitelistedMerchants.size());
    }

    /**
     * 检查用户是否在白名单中
     */
    public boolean isUserWhitelisted(String userId) {
        return userId != null && whitelistedUsers.contains(userId);
    }

    /**
     * 检查商户是否在白名单中
     */
    public boolean isMerchantWhitelisted(String merchantId) {
        return merchantId != null && whitelistedMerchants.contains(merchantId);
    }

    /**
     * 用户或商户任一在白名单中则快检放行
     */
    public boolean isFastPath(String userId, String merchantId) {
        return isUserWhitelisted(userId) || isMerchantWhitelisted(merchantId);
    }

    private Set<String> parseCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }
}
