package com.riskcontrol.feature.function;

import com.riskcontrol.feature.model.FeatureResult;
import org.apache.flink.streaming.api.functions.windowing.ProcessWindowFunction;
import org.apache.flink.streaming.api.windowing.windows.TimeWindow;
import org.apache.flink.util.Collector;

public class KeySettingWindowFunction
        extends ProcessWindowFunction<FeatureResult, FeatureResult, String, TimeWindow> {

    private static final long serialVersionUID = 1L;

    @Override
    public void process(String key, Context context, Iterable<FeatureResult> elements, Collector<FeatureResult> out) {
        for (FeatureResult result : elements) {
            result.setEntityKey(key);
            result.setTimestamp(context.window().getEnd());
            out.collect(result);
        }
    }
}
