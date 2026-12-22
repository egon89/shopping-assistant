package dev.study.shopping.catalog.domain;

import dev.study.shopping.shared.Money;

import java.util.Objects;

/**
 * Catalog aggregate root. Plain Java: no JPA or Spring annotations.
 * The aggregate itself guarantees the invariant "stock never goes negative".
 */
public class Product {

    private final ProductId id;
    private final String name;
    private final Money price;
    private int availableQuantity;

    public Product(ProductId id, String name, Money price, int availableQuantity) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.price = Objects.requireNonNull(price);
        if (availableQuantity < 0) {
            throw new IllegalArgumentException("Stock cannot be negative");
        }
        this.availableQuantity = availableQuantity;
    }

    public boolean isAvailable(int quantity) {
        return quantity > 0 && availableQuantity >= quantity;
    }

    public void remove(int quantity) {
        if (!isAvailable(quantity)) {
            throw new IllegalStateException(
                    "Insufficient stock of %s: available %d, requested %d".formatted(id, availableQuantity, quantity));
        }
        availableQuantity -= quantity;
    }

    public void putBack(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to put back must be positive");
        }
        availableQuantity += quantity;
    }

    public ProductId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Money price() {
        return price;
    }

    public int availableQuantity() {
        return availableQuantity;
    }
}
