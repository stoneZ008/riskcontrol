package com.riskcontrol.trade.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 模型服务预测结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModelResult {

    /** 模型预测的风险评分 0-100 */
    private double score;

    /** 模型名称 */
    private String modelName;

    /** 是否降级（模型不可用时） */
    private boolean degraded;

    /** 降级原因 */
    private String degradationReason;

    /** 预测耗时（毫秒） */
    private long latencyMs;

    /**
     * 降级结果：模型不可用时返回
     */
    public static ModelResult degraded() {
        return ModelResult.builder()
                .score(0)
                .modelName("none")
                .degraded(true)
                .degradationReason("Model service unavailable, degraded to pure rule decision")
                .latencyMs(0)
                .build();
    }
}
