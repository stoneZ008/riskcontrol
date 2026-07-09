package com.riskcontrol.ruleengine.function;

import com.googlecode.aviator.runtime.function.AbstractFunction;
import com.googlecode.aviator.runtime.type.AviatorObject;
import com.googlecode.aviator.runtime.type.AviatorRuntimeJavaType;

import java.util.Map;

public class TimeDiffFunction extends AbstractFunction {

    @Override
    public AviatorObject call(Map<String, Object> env, AviatorObject arg1, AviatorObject arg2) {
        long t1 = ((Number) arg1.getValue(env)).longValue();
        long t2 = ((Number) arg2.getValue(env)).longValue();
        return AviatorRuntimeJavaType.valueOf(Math.abs(t1 - t2) / 1000);
    }

    @Override
    public String getName() {
        return "time_diff";
    }
}
