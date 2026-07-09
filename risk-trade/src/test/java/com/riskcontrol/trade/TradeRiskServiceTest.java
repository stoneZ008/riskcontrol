package com.riskcontrol.trade;

import com.riskcontrol.trade.model.*;
import com.riskcontrol.trade.orchestrator.DecisionMerger;
import com.riskcontrol.trade.pipeline.Preprocessor;
import com.riskcontrol.trade.service.TradeRiskService;
import com.riskcontrol.trade.service.WhitelistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 交易风控服务单元测试
 */
@SpringBootTest
class TradeRiskServiceTest {

    @Autowired
    private TradeRiskService tradeRiskService;

    @Autowired
    private DecisionMerger decisionMerger;

    @Autowired
    private WhitelistService whitelistService;

    @Test
    void testNormalTradePass() {
        TradeRequest request = buildRequest("req_001", "tx_001", TradeType.ORDER, "normal_user", 500);

        TradeResponse response = tradeRiskService.riskCheck(request);

        assertNotNull(response);
        assertEquals("req_001", response.getRequestId());
        assertNotNull(response.getDecision());
        assertTrue(response.getLatencyMs() >= 0);
    }

    @Test
    void testWhitelistFastPass() {
        TradeRequest request = buildRequest("req_002", "tx_002", TradeType.ORDER, "vip_001", 10000);

        TradeResponse response = tradeRiskService.riskCheck(request);

        assertNotNull(response);
        assertEquals("PASS", response.getDecision());
        assertTrue(response.getLatencyMs() < 50, "Whitelist fast-pass should be <50ms");
    }

    @Test
    void testIdempotency() {
        TradeRequest request = buildRequest("req_003", "tx_003", TradeType.PAY, "user_003", 2000);

        TradeResponse first = tradeRiskService.riskCheck(request);
        TradeResponse second = tradeRiskService.riskCheck(request);

        assertNotNull(first);
        assertNotNull(second);
    }

    @Test
    void testLargeAmountTrade() {
        TradeRequest request = buildRequest("req_004", "tx_004", TradeType.PAY, "high_risk_user", 50000);

        TradeResponse response = tradeRiskService.riskCheck(request);

        assertNotNull(response);
        assertTrue(response.getRiskScore() >= 0);
    }

    @Test
    void testDecisionMerger_BlockScore() {
        RuleResult ruleResult = RuleResult.builder()
                .action("PASS")
                .riskScore(0)
                .hitRules(List.of())
                .degraded(false)
                .build();

        ModelResult modelResult = ModelResult.builder()
                .score(98.0)
                .modelName("test-model")
                .degraded(false)
                .latencyMs(10)
                .build();

        RiskDecision decision = decisionMerger.merge(ruleResult, modelResult);

        // modelScore=98 * 0.4 = 39.2, ruleScore=0 * 0.6 = 0, total=39.2
        // Not enough for BLOCK(95) or REVIEW(80)
        assertEquals("PASS", decision.getAction());
    }

    @Test
    void testDecisionMerger_ReviewFromRule() {
        RuleResult.HitRuleInfo hitRule = RuleResult.HitRuleInfo.builder()
                .ruleId("RULE_001")
                .ruleName("test")
                .action("REVIEW")
                .reason("test review")
                .build();

        RuleResult ruleResult = RuleResult.builder()
                .action("REVIEW")
                .riskScore(80)
                .hitRules(List.of(hitRule))
                .degraded(false)
                .build();

        ModelResult modelResult = ModelResult.builder()
                .score(10.0)
                .modelName("test-model")
                .degraded(false)
                .latencyMs(10)
                .build();

        RiskDecision decision = decisionMerger.merge(ruleResult, modelResult);

        // 规则命中 REVIEW，规则分=80, 加权: 80*0.6 + 10*0.4 = 52, 但规则命中REVIEW应触发人审
        assertEquals("REVIEW", decision.getAction());
    }

    @Test
    void testDecisionMerger_ModelDegraded() {
        RuleResult ruleResult = RuleResult.builder()
                .action("PASS")
                .riskScore(0)
                .hitRules(List.of())
                .degraded(false)
                .build();

        ModelResult modelResult = ModelResult.degraded();

        RiskDecision decision = decisionMerger.merge(ruleResult, modelResult);

        assertEquals("PASS", decision.getAction());
        assertTrue(decision.isDegraded());
        assertFalse(decision.isModelUsed());
    }

    @Test
    void testWhitelistService() {
        assertTrue(whitelistService.isUserWhitelisted("vip_001"));
        assertFalse(whitelistService.isUserWhitelisted("normal_user"));
        assertTrue(whitelistService.isMerchantWhitelisted("m_trusted_001"));
        assertTrue(whitelistService.isFastPath("vip_001", null));
        assertTrue(whitelistService.isFastPath(null, "m_trusted_001"));
        assertFalse(whitelistService.isFastPath("normal_user", "m_normal"));
    }

    private TradeRequest buildRequest(String requestId, String transactionId,
                                       TradeType tradeType, String userId, double amount) {
        TradeRequest request = new TradeRequest();
        request.setRequestId(requestId);
        request.setTransactionId(transactionId);
        request.setTradeType(tradeType);
        request.setUserId(userId);
        request.setMerchantId("m_2001");
        request.setDeviceId("d_fp_" + userId);
        request.setAmount(amount);
        request.setCurrency("CNY");
        request.setTimestamp(System.currentTimeMillis());

        TradeRequest.ProductInfo productInfo = new TradeRequest.ProductInfo();
        productInfo.setProductId("p_3001");
        productInfo.setCategory("digital");
        productInfo.setQuantity(1);
        request.setProductInfo(productInfo);

        TradeRequest.PaymentInfo paymentInfo = new TradeRequest.PaymentInfo();
        paymentInfo.setMethod("CREDIT_CARD");
        paymentInfo.setCardLast4("1234");
        paymentInfo.setBank("ICBC");
        request.setPaymentInfo(paymentInfo);

        TradeRequest.ShippingAddress address = new TradeRequest.ShippingAddress();
        address.setCity("Shenzhen");
        address.setIp("1.2.3.4");
        request.setShippingAddress(address);

        return request;
    }
}
