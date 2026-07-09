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

public class DeviceStateProcessFunction extends KeyedProcessFunction<String, RiskEvent, FeatureResult> {

    private static final long serialVersionUID = 1L;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DeviceStateProcessFunction.class);

    private transient ValueState<Set<String>> accountSetState;
    private transient ValueState<Integer> riskLevelState;
    private transient ValueState<Long> firstSeenState;

    private static final int RISK_LEVEL_INIT = 1;

    @Override
    public void open(Configuration parameters) throws Exception {
        StateTtlConfig ttlConfig = StateTtlConfig.newBuilder(Time.hours(1))
                .setUpdateType(StateTtlConfig.UpdateType.OnCreateAndWrite)
                .cleanupInRocksdbCompactFilter(1000)
                .build();

        ValueStateDescriptor<Set<String>> accountSetDesc = new ValueStateDescriptor<>(
                "device_account_set",
                TypeInformation.of(new TypeHint<Set<String>>() {}));
        accountSetDesc.enableTimeToLive(ttlConfig);
        accountSetState = getRuntimeContext().getState(accountSetDesc);

        ValueStateDescriptor<Integer> riskLevelDesc = new ValueStateDescriptor<>(
                "device_risk_level", Integer.class);
        riskLevelState = getRuntimeContext().getState(riskLevelDesc);

        ValueStateDescriptor<Long> firstSeenDesc = new ValueStateDescriptor<>(
                "device_first_seen", Long.class);
        firstSeenState = getRuntimeContext().getState(firstSeenDesc);
    }

    @Override
    public void processElement(RiskEvent event, Context ctx, Collector<FeatureResult> out) throws Exception {
        String deviceId = ctx.getCurrentKey();

        processFirstSeen(event);
        processAccountSet(event);
        int riskLevel = processRiskLevel(event);

        FeatureResult result = new FeatureResult(deviceId, "device");
        Set<String> accounts = accountSetState.value();
        result.addFeature("device_account_count", accounts != null ? accounts.size() : 0);
        result.addFeature("device_risk_level", riskLevel);
        result.addFeature("device_first_seen", firstSeenState.value() != null ? firstSeenState.value() : 0L);
        out.collect(result);
    }

    private void processFirstSeen(RiskEvent event) throws Exception {
        if (firstSeenState.value() == null) {
            firstSeenState.update(event.getTimestamp());
        }
    }

    private void processAccountSet(RiskEvent event) throws Exception {
        Set<String> accounts = accountSetState.value();
        if (accounts == null) {
            accounts = new HashSet<>();
        }
        if (event.getUserId() != null) {
            accounts.add(event.getUserId());
        }
        accountSetState.update(accounts);
    }

    private int processRiskLevel(RiskEvent event) throws Exception {
        Integer current = riskLevelState.value();
        if (current == null) {
            current = RISK_LEVEL_INIT;
        }

        Set<String> accounts = accountSetState.value();
        int accountCount = accounts != null ? accounts.size() : 0;

        if (accountCount > 10) {
            current = 5;
        } else if (accountCount > 5) {
            current = Math.max(current, 4);
        } else if (accountCount > 3) {
            current = Math.max(current, 3);
        } else if ("FAIL".equals(event.getStatus())) {
            current = Math.min(5, current + 1);
        }

        riskLevelState.update(current);
        return current;
    }
}
