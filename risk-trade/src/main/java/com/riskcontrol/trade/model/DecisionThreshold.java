package com.riskcontrol.trade.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 决策阈值配置
 * <p>
 * 加权决策的评分阈值，超过 blockScore 拦截，超过 reviewScore 转人审。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecisionThreshold {

    /** 拦截阈值：加权得分超过此值则拦截 */
    private double blockScore;

    /** 人审阈值：加权得分超过此值则转人审 */
    private double reviewScore;
}
