package com.riskcontrol.ruleengine.function;

import com.googlecode.aviator.runtime.function.AbstractFunction;
import com.googlecode.aviator.runtime.type.AviatorObject;
import com.googlecode.aviator.runtime.type.AviatorRuntimeJavaType;

import java.util.Map;
import java.util.regex.Pattern;

public class RegexMatchFunction extends AbstractFunction {

    @Override
    public AviatorObject call(Map<String, Object> env, AviatorObject arg1, AviatorObject arg2) {
        String input = arg1.getValue(env) == null ? null : arg1.getValue(env).toString();
        String pattern = arg2.getValue(env).toString();
        if (input == null) return AviatorRuntimeJavaType.valueOf(false);
        return AviatorRuntimeJavaType.valueOf(Pattern.matches(pattern, input));
    }

    @Override
    public String getName() {
        return "regex_match";
    }
}
