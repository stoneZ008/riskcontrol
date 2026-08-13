INSERT INTO rule_set (rule_set_id, rule_set_name, scene, description, routing_feature, routing_value, status, created_by) VALUES
('rs_high_risk_v2', '高风险规则集', 'TRADE', '高风险用户交易规则集，命中后转人审', 'user.risk_level', '3', 'ACTIVE', 'system'),
('rs_large_amount_v1', '大额交易规则集', 'TRADE', '大额交易检测规则集', 'amount', '10000', 'ACTIVE', 'system'),
('rs_general_trade_v1', '通用交易规则集', 'TRADE', '通用交易规则，始终执行', NULL, NULL, 'ACTIVE', 'system'),
('rs_marketing_wool_v1', '营销薅羊毛规则集', 'MARKETING', '营销场景薅羊毛检测', NULL, NULL, 'ACTIVE', 'system'),
('rs_account_security_v1', '账户安全规则集', 'ACCOUNT', '账户安全检测规则集', NULL, NULL, 'ACTIVE', 'system');

INSERT INTO rule_definition (rule_id, rule_name, scene, description, priority, status, expression, features, action_type, action_detail, gray_percent, rule_set_id, created_by) VALUES
('TRADE_LARGE_AMOUNT_001', '大额异常交易检测', 'TRADE', '高额交易+高风险用户+多设备关联', 10, 'ACTIVE', 'amount > 10000 && user.risk_level >= 3 && real_time.device_accounts_1h > 3 && real_time.trade_count_5min > 5', 'user.risk_level,real_time.device_accounts_1h,real_time.trade_count_5min', 'REVIEW', '转人工审核-大额异常', 100, 'rs_high_risk_v2', 'system'),
('MARKETING_WOOL_001', '营销薅羊毛检测', 'MARKETING', '新用户+高频领券+高风险IP', 20, 'ACTIVE', 'coupon_count_today > 3 && user.register_days < 7 && real_time.ip_risk_score > 0.8', 'user.register_days,real_time.ip_risk_score', 'BLOCK', '拦截-薅羊毛', 100, 'rs_marketing_wool_v1', 'system'),
('ACCOUNT_NEW_DEVICE_001', '新设备登录检测', 'ACCOUNT', '新设备+异地登录+高风险时段', 30, 'ACTIVE', 'device.is_new == true && geo_distance(ip_lat, ip_lng, addr_lat, addr_lng) > 500 && time_diff(last_login, now) < 300', 'device.is_new', 'REVIEW', '转人工审核-新设备', 50, 'rs_account_security_v1', 'system');
