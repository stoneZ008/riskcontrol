package com.riskcontrol.feature.service;

import com.riskcontrol.feature.config.FeatureServiceProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DerivedFeatureService {

    private final FeatureServiceProperties properties;

    public Map<String, Object> deriveFeatures(Map<String, Object> assembledFeatures) {
        Map<String, Object> derived = new HashMap<>();

        deriveDeviceIsNew(assembledFeatures, derived);
        deriveUserIsNew(assembledFeatures, derived);
        deriveNowIfNeeded(assembledFeatures, derived);
        deriveIpRiskNormalized(assembledFeatures, derived);

        return derived;
    }

    private void deriveDeviceIsNew(Map<String, Object> features, Map<String, Object> derived) {
        if (features.containsKey("device.is_new")) {
            return;
        }

        Long firstSeen = null;
        Object rawFirstSeen = features.get("real_time.device_first_seen");
        if (rawFirstSeen instanceof Number n) {
            firstSeen = n.longValue();
        }
        if (firstSeen == null) {
            Object offlineFirstSeen = features.get("device.first_seen_time");
            if (offlineFirstSeen instanceof Number n) {
                firstSeen = n.longValue();
            }
        }

        if (firstSeen != null && firstSeen > 0) {
            long thresholdMs = properties.getDerived().getNewDeviceThresholdHours() * 3600_000L;
            long now = System.currentTimeMillis();
            derived.put("device.is_new", (now - firstSeen) < thresholdMs);
        } else {
            Object isKnown = features.get("device.is_known_device");
            if (isKnown instanceof Boolean known) {
                derived.put("device.is_new", !known);
            } else {
                derived.put("device.is_new", false);
            }
        }
    }

    private void deriveUserIsNew(Map<String, Object> features, Map<String, Object> derived) {
        Object registerDays = features.get("user.register_days");
        if (registerDays instanceof Number n) {
            derived.put("user.is_new", n.intValue() < 7);
        }
    }

    private void deriveNowIfNeeded(Map<String, Object> features, Map<String, Object> derived) {
        if (!features.containsKey("now")) {
            derived.put("now", System.currentTimeMillis());
        }
    }

    private void deriveIpRiskNormalized(Map<String, Object> features, Map<String, Object> derived) {
        Object isBlacklisted = features.get("ip.is_blacklisted");
        if (isBlacklisted instanceof Boolean blacklisted && blacklisted) {
            if (!features.containsKey("real_time.ip_risk_score")) {
                derived.put("real_time.ip_risk_score", 1.0);
            }
        }
    }
}
