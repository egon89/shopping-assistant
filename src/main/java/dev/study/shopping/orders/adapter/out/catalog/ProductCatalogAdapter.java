package dev.study.shopping.orders.adapter.out.catalog;

import dev.study.shopping.catalog.CatalogApi;
import dev.study.shopping.orders.application.port.out.ProductCatalog;
import dev.study.shopping.shared.NotFoundException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Minimal anti-corruption layer: translates the catalog module's API into the port that the
 * orders module defined in its own vocabulary.
 */
@Component
class ProductCatalogAdapter implements ProductCatalog {

    private final CatalogApi catalog;

    ProductCatalogAdapter(CatalogApi catalog) {
        this.catalog = catalog;
    }

    @Override
    public Optional<ProductForSale> find(String productId) {
        try {
            var product = catalog.find(productId);
            return Optional.of(new ProductForSale(product.id(), product.name(), product.price()));
        } catch (NotFoundException e) {
            return Optional.empty();
        }
    }
}
