package com.riskcontrol.ruleengine.compiler;

public class RuleCompileException extends RuntimeException {
    public RuleCompileException(String message) {
        super(message);
    }

    public RuleCompileException(String message, Throwable cause) {
        super(message, cause);
    }
}
