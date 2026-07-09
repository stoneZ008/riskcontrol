package com.riskcontrol.feature.function;

import com.riskcontrol.feature.model.DeviceWindowAccumulator;
import com.riskcontrol.feature.model.FeatureResult;
import com.riskcontrol.feature.model.RiskEvent;
import org.apache.flink.api.common.functions.AggregateFunction;

public class DeviceWindowAggregateFunctions {

    public static class TradeAggregate5min
            implements AggregateFunction<RiskEvent, DeviceWindowAccumulator, FeatureResult> {

        @Override
        public DeviceWindowAccumulator createAccumulator() {
            return new DeviceWindowAccumulator();
        }

        @Override
        public DeviceWindowAccumulator add(RiskEvent event, DeviceWindowAccumulator acc) {
            if ("TRADE".equals(event.getEventType())) {
                acc.setTradeCount(acc.getTradeCount() + 1);
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(DeviceWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "device");
            result.addFeature("device_trade_count_5min", acc.getTradeCount());
            return result;
        }

        @Override
        public DeviceWindowAccumulator merge(DeviceWindowAccumulator a, DeviceWindowAccumulator b) {
            DeviceWindowAccumulator merged = new DeviceWindowAccumulator();
            merged.setTradeCount(a.getTradeCount() + b.getTradeCount());
            return merged;
        }
    }

    public static class AccountsAggregate1h
            implements AggregateFunction<RiskEvent, DeviceWindowAccumulator, FeatureResult> {

        @Override
        public DeviceWindowAccumulator createAccumulator() {
            return new DeviceWindowAccumulator();
        }

        @Override
        public DeviceWindowAccumulator add(RiskEvent event, DeviceWindowAccumulator acc) {
            if (event.getUserId() != null) {
                acc.getAccounts().add(event.getUserId());
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(DeviceWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "device");
            result.addFeature("device_accounts_1h", acc.getAccounts().size());
            return result;
        }

        @Override
        public DeviceWindowAccumulator merge(DeviceWindowAccumulator a, DeviceWindowAccumulator b) {
            DeviceWindowAccumulator merged = new DeviceWindowAccumulator();
            merged.getAccounts().addAll(a.getAccounts());
            merged.getAccounts().addAll(b.getAccounts());
            return merged;
        }
    }

    public static class IPCountAggregate10min
            implements AggregateFunction<RiskEvent, DeviceWindowAccumulator, FeatureResult> {

        @Override
        public DeviceWindowAccumulator createAccumulator() {
            return new DeviceWindowAccumulator();
        }

        @Override
        public DeviceWindowAccumulator add(RiskEvent event, DeviceWindowAccumulator acc) {
            if (event.getIp() != null) {
                acc.getIps().add(event.getIp());
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(DeviceWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "device");
            result.addFeature("device_ip_count_10min", acc.getIps().size());
            return result;
        }

        @Override
        public DeviceWindowAccumulator merge(DeviceWindowAccumulator a, DeviceWindowAccumulator b) {
            DeviceWindowAccumulator merged = new DeviceWindowAccumulator();
            merged.getIps().addAll(a.getIps());
            merged.getIps().addAll(b.getIps());
            return merged;
        }
    }
}
