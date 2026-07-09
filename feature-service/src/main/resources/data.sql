-- 用户离线特征种子数据
INSERT INTO user_offline_feature (user_id, risk_level, register_days, refund_rate_30d, coupon_count_today, vip_level, total_trade_count, total_trade_amount, last_login_time, account_status, updated_at) VALUES
('U1001', 3, 15, 0.12, 2, 0, 23, 45600.0, 1720000000000, 'ACTIVE', 1720000000000),
('U1002', 1, 365, 0.02, 0, 3, 580, 1200000.0, 1720000100000, 'ACTIVE', 1720000100000),
('U1003', 5, 3, 0.85, 8, 0, 2, 300.0, 1720000200000, 'ACTIVE', 1720000200000),
('U1004', 2, 120, 0.05, 1, 1, 156, 89000.0, 1720000300000, 'ACTIVE', 1720000300000),
('U1005', 4, 7, 0.45, 5, 0, 12, 5600.0, 1720000400000, 'ACTIVE', 1720000400000),
('vip_001', 1, 999, 0.01, 0, 5, 2000, 5000000.0, 1720000500000, 'ACTIVE', 1720000500000),
('vip_002', 1, 800, 0.005, 0, 5, 1800, 4200000.0, 1720000600000, 'ACTIVE', 1720000600000);

-- 设备离线特征种子数据
INSERT INTO device_offline_feature (device_id, first_seen_time, is_known_device, device_type, os_type, updated_at) VALUES
('D2001', 1719000000000, TRUE, 'MOBILE', 'IOS', 1720000000000),
('D2002', 1719900000000, FALSE, 'MOBILE', 'ANDROID', 1720000000000),
('D2003', 1700000000000, TRUE, 'PC', 'WINDOWS', 1720000000000),
('D2004', 1719950000000, FALSE, 'MOBILE', 'ANDROID', 1720000000000);

-- IP离线特征种子数据
INSERT INTO ip_offline_feature (ip, is_blacklisted, ip_country, ip_province, ip_city, ip_isp, risk_label, updated_at) VALUES
('10.0.0.1', FALSE, 'CN', '北京', '北京', '中国电信', 'NORMAL', 1720000000000),
('10.0.0.2', TRUE, 'CN', '浙江', '杭州', '中国联通', 'BLACKLIST', 1720000000000),
('10.0.0.3', FALSE, 'CN', '广东', '深圳', '中国移动', 'NORMAL', 1720000000000),
('192.168.1.1', FALSE, 'CN', '上海', '上海', '中国电信', 'NORMAL', 1720000000000);
