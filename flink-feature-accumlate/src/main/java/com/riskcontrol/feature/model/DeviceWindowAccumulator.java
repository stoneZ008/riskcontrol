package com.riskcontrol.feature.model;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

public class DeviceWindowAccumulator implements Serializable {

    private long tradeCount;
    private Set<String> accounts = new HashSet<>();
    private Set<String> ips = new HashSet<>();

    public long getTradeCount() {
        return tradeCount;
    }

    public void setTradeCount(long tradeCount) {
        this.tradeCount = tradeCount;
    }

    public Set<String> getAccounts() {
        return accounts;
    }

    public void setAccounts(Set<String> accounts) {
        this.accounts = accounts;
    }

    public Set<String> getIps() {
        return ips;
    }

    public void setIps(Set<String> ips) {
        this.ips = ips;
    }

    public void reset() {
        tradeCount = 0;
        accounts.clear();
        ips.clear();
    }
}
