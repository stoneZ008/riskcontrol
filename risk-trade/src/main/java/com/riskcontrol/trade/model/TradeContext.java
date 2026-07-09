package com.riskcontrol.trade.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 交易上下文
 * <p>
 * 从 TradeRequest 解析而来，携带交易全链路信息，
 * 供特征编排、决策编排、处置执行各阶段使用。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradeContext {

    /** 请求唯一ID */
    private String requestId;

    /** 交易流水号 */
    private String transactionId;

    /** 交易类型 */
    private TradeType tradeType;

    /** 风控场景（由 tradeType 映射） */
    private String scene;

    /** 用户ID */
    private String userId;

    /** 商户ID */
    private String merchantId;

    /** 设备指纹ID */
    private String deviceId;

    /** 交易金额 */
    private double amount;

    /** 币种 */
    private String currency;

    /** 商品ID */
    private String productId;

    /** 商品类目 */
    private String productCategory;

    /** 购买数量 */
    private int quantity;

    /** 支付方式 */
    private String paymentMethod;

    /** 银行 */
    private String bank;

    /** 卡号后四位 */
    private String cardLast4;

    /** 收货城市 */
    private String city;

    /** 客户端IP */
    private String ip;

    /** 纬度 */
    private Double lat;

    /** 经度 */
    private Double lng;

    /** 请求时间戳 */
    private long timestamp;

    /** 链路追踪ID */
    private String traceId;

    /**
     * 从 TradeRequest 构造 TradeContext
     */
    public static TradeContext from(TradeRequest req) {
        TradeContext.TradeContextBuilder builder = TradeContext.builder()
                .requestId(req.getRequestId())
                .transactionId(req.getTransactionId())
                .tradeType(req.getTradeType())
                .scene(mapScene(req.getTradeType()))
                .userId(req.getUserId())
                .merchantId(req.getMerchantId())
                .deviceId(req.getDeviceId())
                .amount(req.getAmount())
                .currency(req.getCurrency())
                .timestamp(req.getTimestamp())
                .traceId(generateTraceId(req.getRequestId()));

        if (req.getProductInfo() != null) {
            builder.productId(req.getProductInfo().getProductId());
            builder.productCategory(req.getProductInfo().getCategory());
            builder.quantity(req.getProductInfo().getQuantity());
        }

        if (req.getPaymentInfo() != null) {
            builder.paymentMethod(req.getPaymentInfo().getMethod());
            builder.bank(req.getPaymentInfo().getBank());
            builder.cardLast4(req.getPaymentInfo().getCardLast4());
        }

        if (req.getShippingAddress() != null) {
            builder.city(req.getShippingAddress().getCity());
            builder.ip(req.getShippingAddress().getIp());
            builder.lat(req.getShippingAddress().getLat());
            builder.lng(req.getShippingAddress().getLng());
        }

        return builder.build();
    }

    /**
     * 交易类型映射到风控场景
     * <p>
     * ORDER/PAY → TRADE 场景，REFUND → TRADE 场景，WITHDRAW → TRADE 场景
     * 当前所有交易类型统一映射到 TRADE 场景，后续可扩展细分
     */
    private static String mapScene(TradeType tradeType) {
        return "TRADE";
    }

    private static String generateTraceId(String requestId) {
        return "trace_" + (requestId != null ? requestId : System.nanoTime());
    }
}
