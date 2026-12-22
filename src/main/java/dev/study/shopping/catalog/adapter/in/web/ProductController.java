package dev.study.shopping.catalog.adapter.in.web;

import dev.study.shopping.catalog.CatalogApi;
import dev.study.shopping.catalog.ProductSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** HTTP inbound adapter: only translates HTTP into the inbound port. */
@RestController
@RequestMapping("/products")
class ProductController {

    private final CatalogApi catalog;

    ProductController(CatalogApi catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    List<ProductSummary> list() {
        return catalog.list();
    }

    @GetMapping("/{id}")
    ProductSummary find(@PathVariable String id) {
        return catalog.find(id);
    }
}
