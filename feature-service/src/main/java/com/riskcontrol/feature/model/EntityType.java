package com.riskcontrol.feature.model;

public enum EntityType {
    USER("user"),
    DEVICE("device"),
    IP("ip");

    private final String redisPrefix;

    EntityType(String redisPrefix) {
        this.redisPrefix = redisPrefix;
    }

    public String getRedisPrefix() {
        return redisPrefix;
    }

    public static EntityType fromString(String value) {
        for (EntityType type : values()) {
            if (type.name().equalsIgnoreCase(value) || type.redisPrefix.equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知实体类型: " + value);
    }
}
