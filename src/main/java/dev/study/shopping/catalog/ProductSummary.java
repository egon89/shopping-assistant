package dev.study.shopping.catalog;

import dev.study.shopping.shared.Money;

/**
 * Product view exposed to other modules. It is not the domain entity:
 * internal changes to {@code Product} do not break catalog consumers.
 */
public record ProductSummary(String id, String name, Money price, int availableQuantity) {
}
