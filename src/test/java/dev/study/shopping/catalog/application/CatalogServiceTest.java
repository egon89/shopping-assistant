package dev.study.shopping.catalog.application;

import dev.study.shopping.catalog.InventoryApi.ReservationItem;
import dev.study.shopping.catalog.application.port.out.ProductRepository;
import dev.study.shopping.catalog.application.port.out.ReservationRepository;
import dev.study.shopping.catalog.domain.Product;
import dev.study.shopping.catalog.domain.ProductId;
import dev.study.shopping.catalog.domain.Reservation;
import dev.study.shopping.shared.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The practical payoff of hexagonal architecture: the service is tested with in-memory
 * implementations of the outbound ports, without Spring and without a database.
 */
class CatalogServiceTest {

    private final InMemoryRepositories repos = new InMemoryRepositories();
    private CatalogService service;

    @BeforeEach
    void setUp() {
        repos.save(new Product(new ProductId("COFFEE"), "Coffee", Money.of("20.00"), 5));
        repos.save(new Product(new ProductId("TEA"), "Tea", Money.of("15.00"), 1));
        service = new CatalogService(repos, repos);
    }

    @Test
    void reservingRemovesStockOfEveryItem() {
        var result = service.reserve("o1", List.of(new ReservationItem("COFFEE", 2), new ReservationItem("TEA", 1)));

        assertThat(result.success()).isTrue();
        assertThat(stock("COFFEE")).isEqualTo(3);
        assertThat(stock("TEA")).isZero();
    }

    @Test
    void reservationIsAllOrNothing() {
        var result = service.reserve("o1", List.of(new ReservationItem("COFFEE", 2), new ReservationItem("TEA", 2)));

        assertThat(result.success()).isFalse();
        assertThat(result.reason()).isEqualTo("INSUFFICIENT_STOCK: TEA");
        assertThat(stock("COFFEE")).isEqualTo(5); // nothing was removed
    }

    @Test
    void reservingTheSameOrderAgainDoesNotRemoveStockTwice() {
        service.reserve("o1", List.of(new ReservationItem("COFFEE", 2)));
        var retry = service.reserve("o1", List.of(new ReservationItem("COFFEE", 2)));

        assertThat(retry.success()).isTrue();
        assertThat(stock("COFFEE")).isEqualTo(3);
    }

    @Test
    void releasingPutsStockBackOnlyOnce() {
        service.reserve("o1", List.of(new ReservationItem("COFFEE", 2)));

        service.release("o1");
        service.release("o1"); // repeated compensation

        assertThat(stock("COFFEE")).isEqualTo(5);
        assertThat(service.reserve("o1", List.of(new ReservationItem("COFFEE", 2))).success()).isFalse();
    }

    private int stock(String productId) {
        return repos.find(new ProductId(productId)).orElseThrow().availableQuantity();
    }

    /** In-memory implementations of the outbound ports. */
    static class InMemoryRepositories implements ProductRepository, ReservationRepository {

        private final Map<ProductId, Product> products = new HashMap<>();
        private final Map<String, Reservation> reservations = new HashMap<>();

        @Override
        public Optional<Product> find(ProductId id) {
            return Optional.ofNullable(products.get(id));
        }

        @Override
        public List<Product> findAll() {
            return List.copyOf(products.values());
        }

        @Override
        public void save(Product product) {
            products.put(product.id(), product);
        }

        @Override
        public Optional<Reservation> find(String orderId) {
            return Optional.ofNullable(reservations.get(orderId));
        }

        @Override
        public void save(Reservation reservation) {
            reservations.put(reservation.orderId(), reservation);
        }
    }
}
