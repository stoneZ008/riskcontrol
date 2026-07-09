package com.riskcontrol.trade.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

/**
 * 风控决策请求
 * <p>
 * 业务系统在交易关键节点（下单/支付/退款/提现）同步调用此接口，
 * risk-trade 在 100ms 内返回风控决策结果。
 */
@Data
public class TradeRequest {

    /** 请求唯一ID（幂等用） */
    @NotBlank
    @JsonProperty("request_id")
    private String requestId;

    /** 交易流水号 */
    @NotBlank
    @JsonProperty("transaction_id")
    private String transactionId;

    /** 交易类型：ORDER/PAY/REFUND/WITHDRAW */
    @NotNull
    @JsonProperty("trade_type")
    private TradeType tradeType;

    /** 用户ID */
    @NotBlank
    @JsonProperty("user_id")
    private String userId;

    /** 商户ID */
    @JsonProperty("merchant_id")
    private String merchantId;

    /** 设备指纹ID */
    @JsonProperty("device_id")
    private String deviceId;

    /** 交易金额 */
    private double amount;

    /** 币种 */
    private String currency = "CNY";

    /** 商品信息 */
    @JsonProperty("product_info")
    private ProductInfo productInfo;

    /** 支付信息 */
    @JsonProperty("payment_info")
    private PaymentInfo paymentInfo;

    /** 收货地址 */
    @JsonProperty("shipping_address")
    private ShippingAddress shippingAddress;

    /** 扩展字段 */
    private Map<String, Object> extra;

    /** 请求时间戳 */
    private long timestamp;

    @Data
    public static class ProductInfo {
        @JsonProperty("product_id")
        private String productId;
        private String category;
        private int quantity;
        private double price;
    }

    @Data
    public static class PaymentInfo {
        private String method;
        @JsonProperty("card_last4")
        private String cardLast4;
        private String bank;
    }

    @Data
    public static class ShippingAddress {
        private String city;
        private String ip;
        private Double lat;
        private Double lng;
    }
}
