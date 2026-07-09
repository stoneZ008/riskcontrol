package com.riskcontrol.feature.function;

import com.riskcontrol.feature.model.FeatureResult;
import com.riskcontrol.feature.model.IPWindowAccumulator;
import com.riskcontrol.feature.model.RiskEvent;
import org.apache.flink.api.common.functions.AggregateFunction;

public class IPWindowAggregateFunctions {

    public static class TradeAggregate5min
            implements AggregateFunction<RiskEvent, IPWindowAccumulator, FeatureResult> {

        @Override
        public IPWindowAccumulator createAccumulator() {
            return new IPWindowAccumulator();
        }

        @Override
        public IPWindowAccumulator add(RiskEvent event, IPWindowAccumulator acc) {
            if ("TRADE".equals(event.getEventType())) {
                acc.setTradeCount(acc.getTradeCount() + 1);
                if (event.getAmount() != null) {
                    acc.setTradeAmount(acc.getTradeAmount() + event.getAmount());
                }
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(IPWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "ip");
            result.addFeature("ip_trade_count_5min", acc.getTradeCount());
            return result;
        }

        @Override
        public IPWindowAccumulator merge(IPWindowAccumulator a, IPWindowAccumulator b) {
            IPWindowAccumulator merged = new IPWindowAccumulator();
            merged.setTradeCount(a.getTradeCount() + b.getTradeCount());
            merged.setTradeAmount(a.getTradeAmount() + b.getTradeAmount());
            return merged;
        }
    }

    public static class AccountDeviceAggregate10min
            implements AggregateFunction<RiskEvent, IPWindowAccumulator, FeatureResult> {

        @Override
        public IPWindowAccumulator createAccumulator() {
            return new IPWindowAccumulator();
        }

        @Override
        public IPWindowAccumulator add(RiskEvent event, IPWindowAccumulator acc) {
            if (event.getUserId() != null) {
                acc.getAccounts().add(event.getUserId());
            }
            if (event.getDeviceId() != null) {
                acc.getDevices().add(event.getDeviceId());
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(IPWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "ip");
            result.addFeature("ip_account_count_10min", acc.getAccounts().size());
            result.addFeature("ip_device_count_10min", acc.getDevices().size());
            return result;
        }

        @Override
        public IPWindowAccumulator merge(IPWindowAccumulator a, IPWindowAccumulator b) {
            IPWindowAccumulator merged = new IPWindowAccumulator();
            merged.getAccounts().addAll(a.getAccounts());
            merged.getAccounts().addAll(b.getAccounts());
            merged.getDevices().addAll(a.getDevices());
            merged.getDevices().addAll(b.getDevices());
            return merged;
        }
    }

    public static class RefundRateAggregate1h
            implements AggregateFunction<RiskEvent, IPWindowAccumulator, FeatureResult> {

        @Override
        public IPWindowAccumulator createAccumulator() {
            return new IPWindowAccumulator();
        }

        @Override
        public IPWindowAccumulator add(RiskEvent event, IPWindowAccumulator acc) {
            if ("TRADE".equals(event.getEventType())) {
                acc.setTradeCount(acc.getTradeCount() + 1);
                if (event.getAmount() != null) {
                    acc.setTradeAmount(acc.getTradeAmount() + event.getAmount());
                }
            } else if ("REFUND".equals(event.getEventType())) {
                acc.setRefundCount(acc.getRefundCount() + 1);
                if (event.getAmount() != null) {
                    acc.setRefundAmount(acc.getRefundAmount() + event.getAmount());
                }
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(IPWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "ip");
            double refundRate = acc.getTradeCount() > 0
                    ? (double) acc.getRefundCount() / acc.getTradeCount()
                    : 0.0;
            result.addFeature("ip_refund_rate_1h", refundRate);
            return result;
        }

        @Override
        public IPWindowAccumulator merge(IPWindowAccumulator a, IPWindowAccumulator b) {
            IPWindowAccumulator merged = new IPWindowAccumulator();
            merged.setTradeCount(a.getTradeCount() + b.getTradeCount());
            merged.setTradeAmount(a.getTradeAmount() + b.getTradeAmount());
            merged.setRefundCount(a.getRefundCount() + b.getRefundCount());
            merged.setRefundAmount(a.getRefundAmount() + b.getRefundAmount());
            return merged;
        }
    }
}
