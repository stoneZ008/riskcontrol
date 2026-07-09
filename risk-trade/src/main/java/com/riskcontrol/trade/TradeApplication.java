package com.riskcontrol.trade;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 交易风控服务主启动类
 * <p>
 * risk-trade 是风控系统的核心业务服务，负责交易全链路的风控决策编排，
 * 在 100ms 内综合规则引擎和模型服务输出风控决策结果。
 */
@SpringBootApplication
public class TradeApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeApplication.class, args);
    }
}
