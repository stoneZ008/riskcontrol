package com.riskcontrol.feature.model;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

public class IPWindowAccumulator implements Serializable {

    private long tradeCount;
    private long refundCount;
    private double refundAmount;
    private double tradeAmount;
    private Set<String> accounts = new HashSet<>();
    private Set<String> devices = new HashSet<>();

    public long getTradeCount() {
        return tradeCount;
    }

    public void setTradeCount(long tradeCount) {
        this.tradeCount = tradeCount;
    }

    public long getRefundCount() {
        return refundCount;
    }

    public void setRefundCount(long refundCount) {
        this.refundCount = refundCount;
    }

    public double getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(double refundAmount) {
        this.refundAmount = refundAmount;
    }

    public double getTradeAmount() {
        return tradeAmount;
    }

    public void setTradeAmount(double tradeAmount) {
        this.tradeAmount = tradeAmount;
    }

    public Set<String> getAccounts() {
        return accounts;
    }

    public void setAccounts(Set<String> accounts) {
        this.accounts = accounts;
    }

    public Set<String> getDevices() {
        return devices;
    }

    public void setDevices(Set<String> devices) {
        this.devices = devices;
    }

    public void reset() {
        tradeCount = 0;
        refundCount = 0;
        refundAmount = 0.0;
        tradeAmount = 0.0;
        accounts.clear();
        devices.clear();
    }
}
