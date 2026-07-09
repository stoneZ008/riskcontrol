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
@Table(name = "ip_offline_feature")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IpOfflineFeatureEntity {

    @Id
    @Column(name = "ip")
    private String ip;

    @Column(name = "is_blacklisted")
    private Boolean isBlacklisted;

    @Column(name = "ip_country")
    private String ipCountry;

    @Column(name = "ip_province")
    private String ipProvince;

    @Column(name = "ip_city")
    private String ipCity;

    @Column(name = "ip_isp")
    private String ipIsp;

    @Column(name = "risk_label")
    private String riskLabel;

    @Column(name = "updated_at")
    private Long updatedAt;
}
