package com.riskcontrol.trade.controller;

import com.riskcontrol.trade.common.ApiResponse;
import com.riskcontrol.trade.model.TradeRequest;
import com.riskcontrol.trade.model.TradeResponse;
import com.riskcontrol.trade.service.TradeRiskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 交易风控 API
 * <p>
 * 对外提供同步决策 API，业务系统在交易关键节点（下单/支付/退款/提现）
 * 同步调用风控接口，100ms 内返回决策结果。
 */
@Slf4j
@RestController
@RequestMapping("/v1/trade")
@RequiredArgsConstructor
public class TradeRiskController {

    private final TradeRiskService tradeRiskService;

    /**
     * 同步风控决策
     * <p>
     * POST /v1/trade/risk-check
     * <p>
     * 业务系统在交易关键节点同步调用此接口，risk-trade 在 100ms 内返回决策结果，
     * 适用于下单/支付等需要实时拦截的场景。
     *
     * @param request 风控请求
     * @return 风控决策响应
     */
    @PostMapping("/risk-check")
    public ApiResponse<TradeResponse> riskCheck(@Valid @RequestBody TradeRequest request) {
        log.info("Risk check received: requestId={}, transactionId={}, tradeType={}, userId={}, amount={}",
                request.getRequestId(),
                request.getTransactionId(),
                request.getTradeType(),
                request.getUserId(),
                request.getAmount());

        TradeResponse response = tradeRiskService.riskCheck(request);

        log.info("Risk check completed: requestId={}, decision={}, riskScore={}, latency={}ms",
                response.getRequestId(),
                response.getDecision(),
                response.getRiskScore(),
                response.getLatencyMs());

        return ApiResponse.success(response);
    }
}
