package com.riskcontrol.feature.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.riskcontrol.feature.repository.DeviceOfflineFeatureEntity;
import com.riskcontrol.feature.repository.DeviceOfflineFeatureRepository;
import com.riskcontrol.feature.repository.IpOfflineFeatureEntity;
import com.riskcontrol.feature.repository.IpOfflineFeatureRepository;
import com.riskcontrol.feature.repository.UserOfflineFeatureEntity;
import com.riskcontrol.feature.repository.UserOfflineFeatureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OfflineFeatureService {

    private final UserOfflineFeatureRepository userFeatureRepository;
    private final DeviceOfflineFeatureRepository deviceFeatureRepository;
    private final IpOfflineFeatureRepository ipFeatureRepository;
    private final Cache<String, Map<String, Object>> offlineFeatureCache;

    public Map<String, Object> fetchOfflineFeatures(String userId, String deviceId, String ip) {
        Map<String, Object> result = new HashMap<>();

        if (userId != null && !userId.isEmpty()) {
            result.putAll(fetchUserOfflineFeatures(userId));
        }
        if (deviceId != null && !deviceId.isEmpty()) {
            result.putAll(fetchDeviceOfflineFeatures(deviceId));
        }
        if (ip != null && !ip.isEmpty()) {
            result.putAll(fetchIpOfflineFeatures(ip));
        }

        return result;
    }

    public Map<String, Object> fetchUserOfflineFeatures(String userId) {
        String cacheKey = "user:" + userId;
        Map<String, Object> cached = offlineFeatureCache.getIfPresent(cacheKey);
        if (cached != null) {
            return new HashMap<>(cached);
        }

        Map<String, Object> result = new HashMap<>();
        try {
            Optional<UserOfflineFeatureEntity> opt = userFeatureRepository.findById(userId);
            if (opt.isPresent()) {
                UserOfflineFeatureEntity entity = opt.get();
                result.put("user.risk_level", entity.getRiskLevel());
                result.put("user.register_days", entity.getRegisterDays());
                result.put("offline.refund_rate_30d", entity.getRefundRate30d());
                result.put("coupon_count_today", entity.getCouponCountToday());
                result.put("user.vip_level", entity.getVipLevel());
                result.put("user.total_trade_count", entity.getTotalTradeCount());
                result.put("user.total_trade_amount", entity.getTotalTradeAmount());
                result.put("last_login", entity.getLastLoginTime());
                result.put("user.account_status", entity.getAccountStatus());
                offlineFeatureCache.put(cacheKey, result);
            } else {
                log.debug("用户离线特征不存在, userId={}", userId);
                result.put("user.risk_level", 1);
                result.put("user.register_days", 0);
                result.put("offline.refund_rate_30d", 0.0);
                result.put("coupon_count_today", 0);
            }
        } catch (Exception e) {
            log.error("获取用户离线特征失败, userId={}", userId, e);
            result.put("user.risk_level", 1);
            result.put("user.register_days", 0);
            result.put("offline.refund_rate_30d", 0.0);
            result.put("coupon_count_today", 0);
        }

        return result;
    }

    public Map<String, Object> fetchDeviceOfflineFeatures(String deviceId) {
        String cacheKey = "device:" + deviceId;
        Map<String, Object> cached = offlineFeatureCache.getIfPresent(cacheKey);
        if (cached != null) {
            return new HashMap<>(cached);
        }

        Map<String, Object> result = new HashMap<>();
        try {
            Optional<DeviceOfflineFeatureEntity> opt = deviceFeatureRepository.findById(deviceId);
            if (opt.isPresent()) {
                DeviceOfflineFeatureEntity entity = opt.get();
                result.put("device.is_known_device", entity.getIsKnownDevice());
                result.put("device.device_type", entity.getDeviceType());
                result.put("device.os_type", entity.getOsType());
                result.put("device.first_seen_time", entity.getFirstSeenTime());
                offlineFeatureCache.put(cacheKey, result);
            } else {
                log.debug("设备离线特征不存在, deviceId={}", deviceId);
                result.put("device.is_known_device", false);
            }
        } catch (Exception e) {
            log.error("获取设备离线特征失败, deviceId={}", deviceId, e);
            result.put("device.is_known_device", false);
        }

        return result;
    }

    public Map<String, Object> fetchIpOfflineFeatures(String ip) {
        String cacheKey = "ip:" + ip;
        Map<String, Object> cached = offlineFeatureCache.getIfPresent(cacheKey);
        if (cached != null) {
            return new HashMap<>(cached);
        }

        Map<String, Object> result = new HashMap<>();
        try {
            Optional<IpOfflineFeatureEntity> opt = ipFeatureRepository.findById(ip);
            if (opt.isPresent()) {
                IpOfflineFeatureEntity entity = opt.get();
                result.put("ip.is_blacklisted", entity.getIsBlacklisted());
                result.put("ip.country", entity.getIpCountry());
                result.put("ip.province", entity.getIpProvince());
                result.put("ip.city", entity.getIpCity());
                result.put("ip.isp", entity.getIpIsp());
                result.put("ip.risk_label", entity.getRiskLabel());
                offlineFeatureCache.put(cacheKey, result);
            } else {
                log.debug("IP离线特征不存在, ip={}", ip);
                result.put("ip.is_blacklisted", false);
                result.put("ip.risk_label", "NORMAL");
            }
        } catch (Exception e) {
            log.error("获取IP离线特征失败, ip={}", ip, e);
            result.put("ip.is_blacklisted", false);
            result.put("ip.risk_label", "NORMAL");
        }

        return result;
    }

    public void evictUserCache(String userId) {
        offlineFeatureCache.invalidate("user:" + userId);
    }

    public void evictDeviceCache(String deviceId) {
        offlineFeatureCache.invalidate("device:" + deviceId);
    }

    public void evictIpCache(String ip) {
        offlineFeatureCache.invalidate("ip:" + ip);
    }
}
