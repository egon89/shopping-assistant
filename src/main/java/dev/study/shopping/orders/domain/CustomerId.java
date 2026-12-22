package dev.study.shopping.orders.domain;

import java.util.Objects;

/**
 * Identifies the customer. In the WhatsApp phase it can be the phone number or the user id in the channel.
 */
public record CustomerId(String value) {

    public CustomerId {
        Objects.requireNonNull(value, "customer is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException("customer cannot be blank");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
