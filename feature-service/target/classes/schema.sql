-- 用户离线特征表
CREATE TABLE IF NOT EXISTS user_offline_feature (
    user_id          VARCHAR(64)  PRIMARY KEY,
    risk_level       INT          DEFAULT 1,
    register_days    INT          DEFAULT 0,
    refund_rate_30d  DOUBLE       DEFAULT 0.0,
    coupon_count_today INT        DEFAULT 0,
    vip_level        INT          DEFAULT 0,
    total_trade_count BIGINT      DEFAULT 0,
    total_trade_amount DOUBLE     DEFAULT 0.0,
    last_login_time  BIGINT       DEFAULT 0,
    account_status   VARCHAR(16)  DEFAULT 'ACTIVE',
    updated_at       BIGINT       DEFAULT 0
);

-- 设备离线特征表
CREATE TABLE IF NOT EXISTS device_offline_feature (
    device_id        VARCHAR(128) PRIMARY KEY,
    first_seen_time  BIGINT       DEFAULT 0,
    is_known_device  BOOLEAN      DEFAULT FALSE,
    device_type      VARCHAR(32)  DEFAULT 'UNKNOWN',
    os_type          VARCHAR(32)  DEFAULT 'UNKNOWN',
    updated_at       BIGINT       DEFAULT 0
);

-- IP离线特征表
CREATE TABLE IF NOT EXISTS ip_offline_feature (
    ip               VARCHAR(64)  PRIMARY KEY,
    is_blacklisted   BOOLEAN      DEFAULT FALSE,
    ip_country       VARCHAR(64)  DEFAULT 'CN',
    ip_province      VARCHAR(64)  DEFAULT '',
    ip_city          VARCHAR(64)  DEFAULT '',
    ip_isp           VARCHAR(64)  DEFAULT '',
    risk_label       VARCHAR(32)  DEFAULT 'NORMAL',
    updated_at       BIGINT       DEFAULT 0
);
