package dev.study.shopping.payments.adapter.out.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties("payments.fake-gateway")
public record FakeGatewayProperties(BigDecimal cardLimit) {

    public FakeGatewayProperties {
        if (cardLimit == null) {
            cardLimit = new BigDecimal("5000.00");
        }
    }
}
