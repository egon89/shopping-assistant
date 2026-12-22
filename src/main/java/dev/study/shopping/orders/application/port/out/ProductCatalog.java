package dev.study.shopping.orders.application.port.out;

import dev.study.shopping.shared.Money;

import java.util.Optional;

/**
 * Outbound port to the catalog, in the orders module's own vocabulary.
 * <p>
 * The adapter that implements it calls another module's {@code CatalogApi} and acts as a small
 * <i>anti-corruption layer</i>: if the catalog changes its API, only the adapter changes.
 */
public interface ProductCatalog {

    Optional<ProductForSale> find(String productId);

    record ProductForSale(String id, String name, Money price) {
    }
}
