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
@Table(name = "device_offline_feature")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceOfflineFeatureEntity {

    @Id
    @Column(name = "device_id")
    private String deviceId;

    @Column(name = "first_seen_time")
    private Long firstSeenTime;

    @Column(name = "is_known_device")
    private Boolean isKnownDevice;

    @Column(name = "device_type")
    private String deviceType;

    @Column(name = "os_type")
    private String osType;

    @Column(name = "updated_at")
    private Long updatedAt;
}
