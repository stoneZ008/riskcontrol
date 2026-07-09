package com.riskcontrol.feature.config;

import com.riskcontrol.feature.model.EntityType;
import com.riskcontrol.feature.model.FeatureMapping;
import com.riskcontrol.feature.model.FeatureMapping.FeatureType;
import com.riskcontrol.feature.model.FeatureMapping.NormalizeRule;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Configuration
@RequiredArgsConstructor
public class FeatureMappingConfig {

    private final FeatureServiceProperties properties;

    @Bean
    public List<FeatureMapping> featureMappings() {
        if (properties.getMappings() != null && !properties.getMappings().isEmpty()) {
            return properties.getMappings().stream()
                    .map(this::toFeatureMapping)
                    .collect(Collectors.toList());
        }
        return defaultMappings();
    }

    private FeatureMapping toFeatureMapping(FeatureServiceProperties.MappingDef def) {
        return new FeatureMapping(
                EntityType.fromString(def.getEntityType()),
                def.getRedisFeatureName(),
                def.getOutputKey(),
                FeatureType.valueOf(def.getFeatureType().toUpperCase()),
                NormalizeRule.valueOf(def.getNormalizeRule().toUpperCase())
        );
    }

    private List<FeatureMapping> defaultMappings() {
        List<FeatureMapping> mappings = new ArrayList<>(22);

        // ===== User 维度 (10个) =====
        mappings.add(FeatureMapping.of(EntityType.USER, "user_trade_count_5min", "real_time.trade_count_5min", FeatureType.LONG));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_trade_amount_5min", "real_time.trade_amount_5min", FeatureType.DOUBLE));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_trade_count_1h", "real_time.trade_count_1h", FeatureType.LONG));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_refund_count_1h", "real_time.refund_count_1h", FeatureType.LONG));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_coupon_count_1h", "real_time.coupon_count_1h", FeatureType.LONG));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_login_count_10min", "real_time.login_count_10min", FeatureType.LONG));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_device_count", "real_time.user_device_count", FeatureType.INT));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_first_trade_time", "real_time.user_first_trade_time", FeatureType.LONG));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_consecutive_failures", "real_time.consecutive_failures", FeatureType.INT));
        mappings.add(FeatureMapping.of(EntityType.USER, "user_risk_score", "real_time.user_risk_score", FeatureType.DOUBLE));

        // ===== Device 维度 (6个) =====
        mappings.add(FeatureMapping.of(EntityType.DEVICE, "device_trade_count_5min", "real_time.device_trade_count_5min", FeatureType.LONG));
        mappings.add(FeatureMapping.of(EntityType.DEVICE, "device_accounts_1h", "real_time.device_accounts_1h", FeatureType.INT));
        mappings.add(FeatureMapping.of(EntityType.DEVICE, "device_ip_count_10min", "real_time.device_ip_count_10min", FeatureType.INT));
        mappings.add(FeatureMapping.of(EntityType.DEVICE, "device_account_count", "real_time.device_account_count", FeatureType.INT));
        mappings.add(FeatureMapping.of(EntityType.DEVICE, "device_risk_level", "real_time.device_risk_level", FeatureType.INT));
        mappings.add(FeatureMapping.of(EntityType.DEVICE, "device_first_seen", "real_time.device_first_seen", FeatureType.LONG));

        // ===== IP 维度 (6个) =====
        mappings.add(FeatureMapping.of(EntityType.IP, "ip_trade_count_5min", "real_time.ip_trade_count_5min", FeatureType.LONG));
        mappings.add(FeatureMapping.of(EntityType.IP, "ip_account_count_10min", "real_time.ip_account_count_10min", FeatureType.INT));
        mappings.add(FeatureMapping.of(EntityType.IP, "ip_device_count_10min", "real_time.ip_device_count_10min", FeatureType.INT));
        mappings.add(FeatureMapping.of(EntityType.IP, "ip_refund_rate_1h", "real_time.ip_refund_rate_1h", FeatureType.DOUBLE));
        mappings.add(FeatureMapping.of(EntityType.IP, "ip_risk_score", "real_time.ip_risk_score", FeatureType.DOUBLE, NormalizeRule.DIVIDE_100));
        mappings.add(FeatureMapping.of(EntityType.IP, "ip_blacklist_flag", "real_time.ip_blacklist_flag", FeatureType.BOOLEAN, NormalizeRule.TO_BOOLEAN));

        return mappings;
    }

    @Bean
    public Map<EntityType, List<FeatureMapping>> featureMappingByEntity(List<FeatureMapping> mappings) {
        return mappings.stream().collect(Collectors.groupingBy(FeatureMapping::getEntityType));
    }

    @Bean
    public Map<String, FeatureMapping> featureMappingByRedisName(List<FeatureMapping> mappings) {
        return mappings.stream().collect(Collectors.toMap(FeatureMapping::getRedisFeatureName, Function.identity()));
    }
}
