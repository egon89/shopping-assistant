package dev.study.shopping.catalog.adapter.out.persistence;

import dev.study.shopping.catalog.application.port.out.ProductRepository;
import dev.study.shopping.catalog.application.port.out.ReservationRepository;
import dev.study.shopping.catalog.domain.Product;
import dev.study.shopping.catalog.domain.ProductId;
import dev.study.shopping.catalog.domain.Reservation;
import dev.study.shopping.shared.Money;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Outbound adapter: implements the persistence ports with Spring Data JPA and translates
 * between the persistence model and the domain.
 */
@Component
class CatalogPersistenceAdapter implements ProductRepository, ReservationRepository {

    private final ProductJpaRepository products;
    private final ReservationJpaRepository reservations;

    CatalogPersistenceAdapter(ProductJpaRepository products, ReservationJpaRepository reservations) {
        this.products = products;
        this.reservations = reservations;
    }

    // ---- products ----

    @Override
    public Optional<Product> find(ProductId id) {
        return products.findById(id.value()).map(CatalogPersistenceAdapter::toDomain);
    }

    @Override
    public List<Product> findAll() {
        return products.findAll().stream().map(CatalogPersistenceAdapter::toDomain).toList();
    }

    @Override
    public void save(Product product) {
        // Inside the service transaction, findById returns the managed entity (with its current version),
        // so optimistic locking works.
        ProductEntity entity = products.findById(product.id().value())
                .orElseGet(() -> new ProductEntity(product.id().value()));
        entity.setName(product.name());
        entity.setPrice(product.price().amount());
        entity.setAvailableQuantity(product.availableQuantity());
        products.save(entity);
    }

    private static Product toDomain(ProductEntity e) {
        return new Product(new ProductId(e.getId()), e.getName(), Money.of(e.getPrice()), e.getAvailableQuantity());
    }

    // ---- reservations ----

    @Override
    public Optional<Reservation> find(String orderId) {
        return reservations.findById(orderId).map(e -> Reservation.reconstitute(
                e.getOrderId(),
                e.getItems().stream()
                        .map(i -> new Reservation.Item(new ProductId(i.getProductId()), i.getQuantity()))
                        .toList(),
                Reservation.Status.valueOf(e.getStatus()),
                e.getCreatedAt()));
    }

    @Override
    public void save(Reservation reservation) {
        ReservationEntity entity = reservations.findById(reservation.orderId()).orElseGet(() -> {
            ReservationEntity created = new ReservationEntity(reservation.orderId(), reservation.createdAt());
            reservation.items().forEach(i ->
                    created.getItems().add(new ReservationEntity.ItemEmbeddable(i.productId().value(), i.quantity())));
            return created;
        });
        entity.setStatus(reservation.status().name());
        reservations.save(entity);
    }
}
