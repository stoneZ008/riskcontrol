package com.riskcontrol.ruleengine.function;

import com.googlecode.aviator.runtime.function.AbstractFunction;
import com.googlecode.aviator.runtime.type.AviatorObject;
import com.googlecode.aviator.runtime.type.AviatorRuntimeJavaType;

import java.util.List;
import java.util.Map;

public class PercentileFunction extends AbstractFunction {

    @Override
    @SuppressWarnings("unchecked")
    public AviatorObject call(Map<String, Object> env, AviatorObject arg1, AviatorObject arg2) {
        Object value = arg1.getValue(env);
        if (value == null) return AviatorRuntimeJavaType.valueOf(0.0);

        List<Number> values = (List<Number>) value;
        if (values.isEmpty()) return AviatorRuntimeJavaType.valueOf(0.0);

        int percentile = ((Number) arg2.getValue(env)).intValue();
        List<Double> sorted = values.stream()
                .mapToDouble(Number::doubleValue)
                .sorted()
                .boxed()
                .toList();

        int index = (int) Math.ceil(percentile / 100.0 * sorted.size()) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return AviatorRuntimeJavaType.valueOf(sorted.get(index));
    }

    @Override
    public String getName() {
        return "percentile";
    }
}
