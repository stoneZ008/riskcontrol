package com.riskcontrol.feature.function;

import com.riskcontrol.feature.model.FeatureResult;
import com.riskcontrol.feature.model.RiskEvent;
import org.apache.flink.api.common.state.ValueState;
import org.apache.flink.api.common.state.ValueStateDescriptor;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.util.Collector;

public class IPStateProcessFunction extends KeyedProcessFunction<String, RiskEvent, FeatureResult> {

    private static final long serialVersionUID = 1L;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(IPStateProcessFunction.class);

    private transient ValueState<Double> riskScoreState;
    private transient ValueState<Integer> blacklistFlagState;

    private static final double RISK_SCORE_INIT = 50.0;
    private static final double RISK_SCORE_TRADE_PENALTY = 0.5;
    private static final double RISK_SCORE_FAILURE_PENALTY = 5.0;
    private static final double RISK_SCORE_MAX = 100.0;
    private static final double RISK_SCORE_MIN = 0.0;
    private static final double BLACKLIST_THRESHOLD = 85.0;

    @Override
    public void open(Configuration parameters) throws Exception {
        ValueStateDescriptor<Double> riskScoreDesc = new ValueStateDescriptor<>(
                "ip_risk_score", Double.class);
        riskScoreState = getRuntimeContext().getState(riskScoreDesc);

        ValueStateDescriptor<Integer> blacklistDesc = new ValueStateDescriptor<>(
                "ip_blacklist_flag", Integer.class);
        blacklistFlagState = getRuntimeContext().getState(blacklistDesc);
    }

    @Override
    public void processElement(RiskEvent event, Context ctx, Collector<FeatureResult> out) throws Exception {
        String ip = ctx.getCurrentKey();
        double riskScore = processRiskScore(event);
        int blacklistFlag = processBlacklist(riskScore);

        FeatureResult result = new FeatureResult(ip, "ip");
        result.addFeature("ip_risk_score", riskScore);
        result.addFeature("ip_blacklist_flag", blacklistFlag);
        out.collect(result);
    }

    private double processRiskScore(RiskEvent event) throws Exception {
        Double current = riskScoreState.value();
        if (current == null) {
            current = RISK_SCORE_INIT;
        }

        if ("TRADE".equals(event.getEventType())) {
            current += RISK_SCORE_TRADE_PENALTY;
        }
        if ("FAIL".equals(event.getStatus())) {
            current += RISK_SCORE_FAILURE_PENALTY;
        }

        current = Math.max(RISK_SCORE_MIN, Math.min(RISK_SCORE_MAX, current));
        riskScoreState.update(current);
        return current;
    }

    private int processBlacklist(double riskScore) throws Exception {
        Integer current = blacklistFlagState.value();
        int flag = current != null ? current : 0;

        if (riskScore >= BLACKLIST_THRESHOLD) {
            flag = 1;
            blacklistFlagState.update(flag);
        }
        return flag;
    }
}
