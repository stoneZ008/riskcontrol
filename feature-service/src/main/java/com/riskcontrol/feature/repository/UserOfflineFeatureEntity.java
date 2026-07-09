package com.riskcontrol.feature.repository;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "user_offline_feature")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserOfflineFeatureEntity {

    @Id
    @Column(name = "user_id")
    private String userId;

    @Column(name = "risk_level")
    private Integer riskLevel;

    @Column(name = "register_days")
    private Integer registerDays;

    @Column(name = "refund_rate_30d")
    private Double refundRate30d;

    @Column(name = "coupon_count_today")
    private Integer couponCountToday;

    @Column(name = "vip_level")
    private Integer vipLevel;

    @Column(name = "total_trade_count")
    private Long totalTradeCount;

    @Column(name = "total_trade_amount")
    private Double totalTradeAmount;

    @Column(name = "last_login_time")
    private Long lastLoginTime;

    @Column(name = "account_status")
    private String accountStatus;

    @Column(name = "updated_at")
    private Long updatedAt;
}
