/**
 * Catalog and inventory module.
 * <p>
 * Public API (what other modules may use) = the types in this root package:
 * {@link dev.study.shopping.catalog.CatalogApi} and {@link dev.study.shopping.catalog.InventoryApi}.
 * Everything in sub-packages ({@code domain}, {@code application}, {@code adapter}) is internal, and
 * {@code ApplicationModules.verify()} fails if another module depends on it.
 */
@ApplicationModule(displayName = "Catalog and inventory")
package dev.study.shopping.catalog;

import org.springframework.modulith.ApplicationModule;
