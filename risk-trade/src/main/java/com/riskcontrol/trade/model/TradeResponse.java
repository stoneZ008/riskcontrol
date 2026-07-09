package com.riskcontrol.trade.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 风控决策响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradeResponse {

    /** 请求唯一ID（回传） */
    @JsonProperty("request_id")
    private String requestId;

    /** 决策结果：PASS/BLOCK/REVIEW */
    private String decision;

    /** 综合风险评分 0-100 */
    @JsonProperty("risk_score")
    private double riskScore;

    /** 命中的规则列表 */
    @JsonProperty("hit_rules")
    private List<HitRule> hitRules;

    /** 模型评分 */
    @JsonProperty("model_score")
    private Double modelScore;

    /** 是否使用了模型 */
    @JsonProperty("model_used")
    private boolean modelUsed;

    /** 决策耗时（毫秒） */
    @JsonProperty("latency_ms")
    private long latencyMs;

    /** 链路追踪ID */
    @JsonProperty("trace_id")
    private String traceId;

    /** 降级标记 */
    private boolean degraded;

    /** 降级原因 */
    @JsonProperty("degradation_reason")
    private String degradationReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HitRule {
        @JsonProperty("rule_id")
        private String ruleId;
        @JsonProperty("rule_name")
        private String ruleName;
        private String action;
        private String reason;
    }
}
