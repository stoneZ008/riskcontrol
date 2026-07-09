package com.riskcontrol.ruleengine.function;

import com.googlecode.aviator.runtime.function.AbstractFunction;
import com.googlecode.aviator.runtime.type.AviatorObject;
import com.googlecode.aviator.runtime.type.AviatorRuntimeJavaType;

import java.util.List;
import java.util.Map;

public class StddevFunction extends AbstractFunction {

    @Override
    @SuppressWarnings("unchecked")
    public AviatorObject call(Map<String, Object> env, AviatorObject arg1) {
        Object value = arg1.getValue(env);
        if (value == null) return AviatorRuntimeJavaType.valueOf(0.0);

        List<Number> values = (List<Number>) value;
        if (values.isEmpty()) return AviatorRuntimeJavaType.valueOf(0.0);

        double mean = values.stream().mapToDouble(Number::doubleValue).average().orElse(0);
        double variance = values.stream()
                .mapToDouble(n -> Math.pow(n.doubleValue() - mean, 2))
                .average().orElse(0);
        return AviatorRuntimeJavaType.valueOf(Math.sqrt(variance));
    }

    @Override
    public String getName() {
        return "stddev";
    }
}
