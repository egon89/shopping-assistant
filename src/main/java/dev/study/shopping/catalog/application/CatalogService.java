package dev.study.shopping.catalog.application;

import dev.study.shopping.catalog.CatalogApi;
import dev.study.shopping.catalog.InventoryApi;
import dev.study.shopping.catalog.ProductSummary;
import dev.study.shopping.catalog.application.port.out.ProductRepository;
import dev.study.shopping.catalog.application.port.out.ReservationRepository;
import dev.study.shopping.catalog.domain.Product;
import dev.study.shopping.catalog.domain.ProductId;
import dev.study.shopping.catalog.domain.Reservation;
import dev.study.shopping.shared.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Application service: implements the module's inbound ports (which are its public API)
 * and coordinates domain + outbound ports. Business rules live in the domain, not here.
 */
@Service
@Transactional
class CatalogService implements CatalogApi, InventoryApi {

    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);

    private final ProductRepository products;
    private final ReservationRepository reservations;

    CatalogService(ProductRepository products, ReservationRepository reservations) {
        this.products = products;
        this.reservations = reservations;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductSummary> list() {
        return products.findAll().stream().map(CatalogService::summary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductSummary find(String productId) {
        return products.find(new ProductId(productId))
                .map(CatalogService::summary)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
    }

    @Override
    public ReservationResult reserve(String orderId, List<ReservationItem> items) {
        // Idempotency: if the activity is retried, return the same result without reserving again.
        Optional<Reservation> existing = reservations.find(orderId);
        if (existing.isPresent()) {
            return existing.get().isActive()
                    ? ReservationResult.ok()
                    : ReservationResult.failure("RESERVATION_ALREADY_RELEASED");
        }

        // Validate everything first, then change: either all items are reserved or none.
        List<Product> affected = new ArrayList<>();
        for (ReservationItem item : items) {
            Optional<Product> product = products.find(new ProductId(item.productId()));
            if (product.isEmpty()) {
                return ReservationResult.failure("PRODUCT_NOT_FOUND: " + item.productId());
            }
            if (!product.get().isAvailable(item.quantity())) {
                return ReservationResult.failure("INSUFFICIENT_STOCK: " + item.productId());
            }
            affected.add(product.get());
        }

        for (int i = 0; i < items.size(); i++) {
            Product product = affected.get(i);
            product.remove(items.get(i).quantity());
            products.save(product);
        }

        var reservedItems = items.stream()
                .map(i -> new Reservation.Item(new ProductId(i.productId()), i.quantity()))
                .toList();
        reservations.save(Reservation.create(orderId, reservedItems, Instant.now()));
        log.info("Inventory reserved for order {}", orderId);
        return ReservationResult.ok();
    }

    @Override
    public void release(String orderId) {
        // Idempotent: no reservation, or already released => nothing to do.
        reservations.find(orderId).filter(Reservation::isActive).ifPresent(reservation -> {
            for (Reservation.Item item : reservation.items()) {
                Product product = products.find(item.productId()).orElseThrow();
                product.putBack(item.quantity());
                products.save(product);
            }
            reservation.release();
            reservations.save(reservation);
            log.info("Reservation for order {} released (compensation)", orderId);
        });
    }

    private static ProductSummary summary(Product p) {
        return new ProductSummary(p.id().value(), p.name(), p.price(), p.availableQuantity());
    }
}
