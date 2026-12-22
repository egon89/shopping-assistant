package dev.study.shopping.catalog;

import java.util.List;

/**
 * Inbound port of the module for catalog queries.
 */
public interface CatalogApi {

    List<ProductSummary> list();

    /**
     * @throws dev.study.shopping.shared.NotFoundException if the product does not exist
     */
    ProductSummary find(String productId);
}
