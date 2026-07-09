package com.riskcontrol.feature.model;

import java.io.Serializable;

public class RiskEvent implements Serializable {

    private String eventId;
    private String eventType;
    private String userId;
    private String deviceId;
    private String ip;
    private String merchantId;
    private Double amount;
    private String tradeType;
    private String status;
    private Long timestamp;

    public RiskEvent() {
    }

    public RiskEvent(String eventId, String eventType, String userId, String deviceId,
                     String ip, String merchantId, Double amount, String tradeType,
                     String status, Long timestamp) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.userId = userId;
        this.deviceId = deviceId;
        this.ip = ip;
        this.merchantId = merchantId;
        this.amount = amount;
        this.tradeType = tradeType;
        this.status = status;
        this.timestamp = timestamp;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public void setMerchantId(String merchantId) {
        this.merchantId = merchantId;
    }

    public Double getAmount() {
        return amount;
    }

    public void setAmount(Double amount) {
        this.amount = amount;
    }

    public String getTradeType() {
        return tradeType;
    }

    public void setTradeType(String tradeType) {
        this.tradeType = tradeType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }

    public enum EventType {
        TRADE, REFUND, LOGIN, COUPON, PAYMENT
    }

    public enum TradeType {
        PAY, REFUND, TRANSFER, WITHDRAW
    }

    public enum Status {
        SUCCESS, FAIL, PENDING
    }
}
