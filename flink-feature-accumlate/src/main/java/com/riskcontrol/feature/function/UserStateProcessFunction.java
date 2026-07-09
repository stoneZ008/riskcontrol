package com.riskcontrol.feature.function;

import com.riskcontrol.feature.model.FeatureResult;
import com.riskcontrol.feature.model.RiskEvent;
import org.apache.flink.api.common.state.*;
import org.apache.flink.api.common.time.Time;
import org.apache.flink.api.common.typeinfo.TypeHint;
import org.apache.flink.api.common.typeinfo.TypeInformation;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.util.Collector;

import java.util.HashSet;
import java.util.Set;

public class UserStateProcessFunction extends KeyedProcessFunction<String, RiskEvent, FeatureResult> {

    private static final long serialVersionUID = 1L;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(UserStateProcessFunction.class);

    private transient ValueState<Long> firstTradeTimeState;
    private transient ValueState<Integer> consecutiveFailuresState;
    private transient ValueState<Double> riskScoreState;
    private transient MapState<String, Boolean> deviceMapState;

    private static final double RISK_SCORE_INIT = 50.0;
    private static final double RISK_SCORE_FAILURE_PENALTY = 10.0;
    private static final double RISK_SCORE_SUCCESS_RECOVERY = 2.0;
    private static final double RISK_SCORE_MAX = 100.0;
    private static final double RISK_SCORE_MIN = 0.0;

    @Override
    public void open(Configuration parameters) throws Exception {
        ValueStateDescriptor<Long> firstTradeDesc = new ValueStateDescriptor<>(
                "user_first_trade_time", Long.class);
        firstTradeTimeState = getRuntimeContext().getState(firstTradeDesc);

        ValueStateDescriptor<Integer> failuresDesc = new ValueStateDescriptor<>(
                "user_consecutive_failures", Integer.class);
        consecutiveFailuresState = getRuntimeContext().getState(failuresDesc);

        ValueStateDescriptor<Double> riskScoreDesc = new ValueStateDescriptor<>(
                "user_risk_score", Double.class);
        riskScoreState = getRuntimeContext().getState(riskScoreDesc);

        StateTtlConfig deviceTtlConfig = StateTtlConfig.newBuilder(Time.hours(1))
                .setUpdateType(StateTtlConfig.UpdateType.OnCreateAndWrite)
                .cleanupInRocksdbCompactFilter(1000)
                .build();
        MapStateDescriptor<String, Boolean> deviceMapDesc = new MapStateDescriptor<>(
                "user_device_map", String.class, Boolean.class);
        deviceMapDesc.enableTimeToLive(deviceTtlConfig);
        deviceMapState = getRuntimeContext().getMapState(deviceMapDesc);
    }

    @Override
    public void processElement(RiskEvent event, Context ctx, Collector<FeatureResult> out) throws Exception {
        String userId = ctx.getCurrentKey();
        processFirstTradeTime(event);
        processConsecutiveFailures(event);
        processDeviceMap(event);
        double riskScore = processRiskScore(event);

        FeatureResult result = new FeatureResult(userId, "user");
        result.addFeature("user_device_count", getDeviceCount());
        result.addFeature("user_first_trade_time", firstTradeTimeState.value() != null ? firstTradeTimeState.value() : 0L);
        result.addFeature("user_consecutive_failures", consecutiveFailuresState.value() != null ? consecutiveFailuresState.value() : 0);
        result.addFeature("user_risk_score", riskScore);
        out.collect(result);
    }

    private void processFirstTradeTime(RiskEvent event) throws Exception {
        if ("TRADE".equals(event.getEventType()) && firstTradeTimeState.value() == null) {
            firstTradeTimeState.update(event.getTimestamp());
        }
    }

    private void processConsecutiveFailures(RiskEvent event) throws Exception {
        Integer current = consecutiveFailuresState.value();
        if (current == null) {
            current = 0;
        }
        if ("FAIL".equals(event.getStatus())) {
            consecutiveFailuresState.update(current + 1);
        } else if ("SUCCESS".equals(event.getStatus())) {
            consecutiveFailuresState.update(0);
        }
    }

    private void processDeviceMap(RiskEvent event) throws Exception {
        String deviceId = event.getDeviceId();
        if (deviceId != null && !deviceId.isEmpty()) {
            deviceMapState.put(deviceId, true);
        }
    }

    private int getDeviceCount() throws Exception {
        int count = 0;
        for (Boolean ignored : deviceMapState.values()) {
            count++;
        }
        return count;
    }

    private double processRiskScore(RiskEvent event) throws Exception {
        Double current = riskScoreState.value();
        if (current == null) {
            current = RISK_SCORE_INIT;
        }

        if ("FAIL".equals(event.getStatus())) {
            current += RISK_SCORE_FAILURE_PENALTY;
        } else if ("SUCCESS".equals(event.getStatus())) {
            current -= RISK_SCORE_SUCCESS_RECOVERY;
        }

        current = Math.max(RISK_SCORE_MIN, Math.min(RISK_SCORE_MAX, current));
        riskScoreState.update(current);
        return current;
    }
}
