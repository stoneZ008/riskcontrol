package com.riskcontrol.ruleengine.sandbox;

public class RuleSandboxException extends RuntimeException {
    public RuleSandboxException(String message) {
        super(message);
    }

    public RuleSandboxException(String message, Throwable cause) {
        super(message, cause);
    }
}
