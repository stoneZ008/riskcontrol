package com.riskcontrol.trade.service;

import com.riskcontrol.trade.model.ActionRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 处置服务客户端
 * <p>
 * 决策完成后调用 action-service 执行拦截/放行/人审等处置动作。
 * 当前为 Mock 实现，仅记录日志。后续替换为真实 action-service 调用。
 */
@Slf4j
@Component
public class ActionServiceClient {

    /**
     * 执行处置动作
     *
     * @param request 处置请求
     */
    public void execute(ActionRequest request) {
        // Mock：仅记录日志，后续对接 action-service
        log.info("Action executed: transactionId={}, action={}, reason={}, riskScore={}",
                request.getTransactionId(),
                request.getAction(),
                request.getReason(),
                request.getRiskScore());
    }
}
