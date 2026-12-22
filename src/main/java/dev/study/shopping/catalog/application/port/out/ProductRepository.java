package dev.study.shopping.catalog.application.port.out;

import dev.study.shopping.catalog.domain.Product;
import dev.study.shopping.catalog.domain.ProductId;

import java.util.List;
import java.util.Optional;

/** Outbound port: how the application sees product persistence. */
public interface ProductRepository {

    Optional<Product> find(ProductId id);

    List<Product> findAll();

    void save(Product product);
}
