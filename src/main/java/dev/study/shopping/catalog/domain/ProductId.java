package dev.study.shopping.catalog.domain;

import java.util.Objects;

public record ProductId(String value) {

    public ProductId {
        Objects.requireNonNull(value, "product id is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException("product id cannot be blank");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
