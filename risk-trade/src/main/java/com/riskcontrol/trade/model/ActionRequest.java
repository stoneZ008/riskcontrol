package com.riskcontrol.trade.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 处置动作请求
 * <p>
 * 决策完成后调用 action-service 执行拦截/放行/人审等处置。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionRequest {

    /** 交易流水号 */
    private String transactionId;

    /** 决策动作：PASS/BLOCK/REVIEW */
    private String action;

    /** 决策原因 */
    private String reason;

    /** 风险评分 */
    private double riskScore;

    /** 命中规则ID列表 */
    private java.util.List<String> hitRuleIds;
}
