package dev.study.shopping.orders.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;

/** Module configuration ({@code orders} prefix in application.yml). */
@ConfigurationProperties("orders")
public record OrdersProperties(Approval approval) {

    public OrdersProperties {
        if (approval == null) {
            approval = new Approval(null, null);
        }
    }

    public record Approval(BigDecimal limit, Duration timeout) {
        public Approval {
            if (limit == null) {
                limit = new BigDecimal("1000.00");
            }
            if (timeout == null) {
                timeout = Duration.ofHours(24);
            }
        }
    }
}
