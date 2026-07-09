package com.riskcontrol.feature.model;

import java.io.Serializable;

public class UserWindowAccumulator implements Serializable {

    private long tradeCount;
    private double tradeAmount;
    private long refundCount;
    private long couponCount;
    private long loginCount;

    public long getTradeCount() {
        return tradeCount;
    }

    public void setTradeCount(long tradeCount) {
        this.tradeCount = tradeCount;
    }

    public double getTradeAmount() {
        return tradeAmount;
    }

    public void setTradeAmount(double tradeAmount) {
        this.tradeAmount = tradeAmount;
    }

    public long getRefundCount() {
        return refundCount;
    }

    public void setRefundCount(long refundCount) {
        this.refundCount = refundCount;
    }

    public long getCouponCount() {
        return couponCount;
    }

    public void setCouponCount(long couponCount) {
        this.couponCount = couponCount;
    }

    public long getLoginCount() {
        return loginCount;
    }

    public void setLoginCount(long loginCount) {
        this.loginCount = loginCount;
    }

    public void reset() {
        tradeCount = 0;
        tradeAmount = 0.0;
        refundCount = 0;
        couponCount = 0;
        loginCount = 0;
    }
}
