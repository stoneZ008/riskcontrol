package com.riskcontrol.feature.function;

import com.riskcontrol.feature.model.FeatureResult;
import com.riskcontrol.feature.model.RiskEvent;
import com.riskcontrol.feature.model.UserWindowAccumulator;
import org.apache.flink.api.common.functions.AggregateFunction;

public class UserWindowAggregateFunctions {

    public static class TradeAggregate5min
            implements AggregateFunction<RiskEvent, UserWindowAccumulator, FeatureResult> {

        private static final String WINDOW_TAG = "5min";

        @Override
        public UserWindowAccumulator createAccumulator() {
            return new UserWindowAccumulator();
        }

        @Override
        public UserWindowAccumulator add(RiskEvent event, UserWindowAccumulator acc) {
            if ("TRADE".equals(event.getEventType())) {
                acc.setTradeCount(acc.getTradeCount() + 1);
                if (event.getAmount() != null) {
                    acc.setTradeAmount(acc.getTradeAmount() + event.getAmount());
                }
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(UserWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "user");
            result.addFeature("user_trade_count_" + WINDOW_TAG, acc.getTradeCount());
            result.addFeature("user_trade_amount_" + WINDOW_TAG, acc.getTradeAmount());
            return result;
        }

        @Override
        public UserWindowAccumulator merge(UserWindowAccumulator a, UserWindowAccumulator b) {
            UserWindowAccumulator merged = new UserWindowAccumulator();
            merged.setTradeCount(a.getTradeCount() + b.getTradeCount());
            merged.setTradeAmount(a.getTradeAmount() + b.getTradeAmount());
            return merged;
        }
    }

    public static class HourlyAggregate
            implements AggregateFunction<RiskEvent, UserWindowAccumulator, FeatureResult> {

        @Override
        public UserWindowAccumulator createAccumulator() {
            return new UserWindowAccumulator();
        }

        @Override
        public UserWindowAccumulator add(RiskEvent event, UserWindowAccumulator acc) {
            String eventType = event.getEventType();
            if ("TRADE".equals(eventType)) {
                acc.setTradeCount(acc.getTradeCount() + 1);
            } else if ("REFUND".equals(eventType)) {
                acc.setRefundCount(acc.getRefundCount() + 1);
            } else if ("COUPON".equals(eventType)) {
                acc.setCouponCount(acc.getCouponCount() + 1);
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(UserWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "user");
            result.addFeature("user_trade_count_1h", acc.getTradeCount());
            result.addFeature("user_refund_count_1h", acc.getRefundCount());
            result.addFeature("user_coupon_count_1h", acc.getCouponCount());
            return result;
        }

        @Override
        public UserWindowAccumulator merge(UserWindowAccumulator a, UserWindowAccumulator b) {
            UserWindowAccumulator merged = new UserWindowAccumulator();
            merged.setTradeCount(a.getTradeCount() + b.getTradeCount());
            merged.setRefundCount(a.getRefundCount() + b.getRefundCount());
            merged.setCouponCount(a.getCouponCount() + b.getCouponCount());
            return merged;
        }
    }

    public static class LoginAggregate10min
            implements AggregateFunction<RiskEvent, UserWindowAccumulator, FeatureResult> {

        @Override
        public UserWindowAccumulator createAccumulator() {
            return new UserWindowAccumulator();
        }

        @Override
        public UserWindowAccumulator add(RiskEvent event, UserWindowAccumulator acc) {
            if ("LOGIN".equals(event.getEventType())) {
                acc.setLoginCount(acc.getLoginCount() + 1);
            }
            return acc;
        }

        @Override
        public FeatureResult getResult(UserWindowAccumulator acc) {
            FeatureResult result = new FeatureResult("", "user");
            result.addFeature("user_login_count_10min", acc.getLoginCount());
            return result;
        }

        @Override
        public UserWindowAccumulator merge(UserWindowAccumulator a, UserWindowAccumulator b) {
            UserWindowAccumulator merged = new UserWindowAccumulator();
            merged.setLoginCount(a.getLoginCount() + b.getLoginCount());
            return merged;
        }
    }
}
