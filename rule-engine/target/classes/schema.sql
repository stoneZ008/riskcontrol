CREATE TABLE IF NOT EXISTS rule_set (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    rule_set_id VARCHAR(64) NOT NULL UNIQUE,
    rule_set_name VARCHAR(128) NOT NULL,
    scene VARCHAR(32) NOT NULL,
    description VARCHAR(512),
    routing_feature VARCHAR(128),
    routing_value VARCHAR(128),
    status VARCHAR(16) DEFAULT 'DRAFT',
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS rule_definition (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    rule_id VARCHAR(64) NOT NULL UNIQUE,
    rule_name VARCHAR(128) NOT NULL,
    scene VARCHAR(32) NOT NULL,
    description VARCHAR(512),
    priority INT DEFAULT 100,
    status VARCHAR(16) DEFAULT 'DRAFT',
    expression TEXT NOT NULL,
    features TEXT,
    action_type VARCHAR(16) NOT NULL,
    action_detail VARCHAR(256),
    action_expire_hours INT DEFAULT 24,
    gray_percent INT DEFAULT 100,
    rule_set_id VARCHAR(64),
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    current_version INT DEFAULT 1,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS rule_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    rule_id VARCHAR(64) NOT NULL,
    version INT NOT NULL,
    rule_name VARCHAR(128) NOT NULL,
    expression TEXT NOT NULL,
    features TEXT,
    action_type VARCHAR(16) NOT NULL,
    action_detail VARCHAR(256),
    priority INT,
    gray_percent INT,
    status VARCHAR(16) DEFAULT 'ARCHIVED',
    change_description VARCHAR(512),
    created_by VARCHAR(64),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(rule_id, version)
);

CREATE TABLE IF NOT EXISTS rule_audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    rule_id VARCHAR(64) NOT NULL,
    action VARCHAR(32) NOT NULL,
    operator VARCHAR(64) NOT NULL,
    from_version INT,
    to_version INT,
    detail TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
