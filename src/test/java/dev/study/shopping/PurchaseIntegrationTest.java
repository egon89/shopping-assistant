package dev.study.shopping;

import dev.study.shopping.catalog.CatalogApi;
import dev.study.shopping.orders.application.port.in.DecideApprovalUseCase;
import dev.study.shopping.orders.application.port.in.GetOrderUseCase;
import dev.study.shopping.orders.application.port.in.PlaceOrderUseCase;
import dev.study.shopping.orders.application.port.in.PlaceOrderUseCase.PlaceOrderCommand;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end test inside the application: real Spring, in-memory H2 (with the Flyway migrations),
 * the Modulith event publication registry and Temporal's in-memory test server.
 * No Docker needed.
 */
@SpringBootTest(properties = "spring.temporal.test-server.enabled=true")
class PurchaseIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    PlaceOrderUseCase placeOrder;

    @Autowired
    GetOrderUseCase getOrder;

    @Autowired
    DecideApprovalUseCase decideApproval;

    @Autowired
    CatalogApi catalog;

    @Test
    void orderBelowTheLimitIsConfirmedAndReducesStock() {
        int stockBefore = stock("SKU-COFFEE-MAKER");

        String id = placeOrder.place(order("SKU-COFFEE-MAKER", 2));

        awaitStatus(id, "CONFIRMED");
        assertThat(stock("SKU-COFFEE-MAKER")).isEqualTo(stockBefore - 2);
    }

    @Test
    void orderAboveTheLimitWaitsForApprovalAndIsThenConfirmed() {
        String id = placeOrder.place(order("SKU-TV", 1));
        awaitStatus(id, "AWAITING_APPROVAL");

        decideApproval.decide(id, true, "ana");

        awaitStatus(id, "CONFIRMED");
    }

    @Test
    void rejectedOrderPutsStockBack() {
        int stockBefore = stock("SKU-TV");
        String id = placeOrder.place(order("SKU-TV", 1));
        awaitStatus(id, "AWAITING_APPROVAL");

        decideApproval.decide(id, false, "bruno");

        awaitStatus(id, "CANCELLED");
        assertThat(getOrder.find(id).cancellationReason()).isEqualTo("REJECTED_BY:bruno");
        assertThat(stock("SKU-TV")).isEqualTo(stockBefore);
    }

    @Test
    void declinedPaymentCompensatesTheReservation() {
        int stockBefore = stock("SKU-LAPTOP");
        String id = placeOrder.place(order("SKU-LAPTOP", 1)); // R$ 7,500: needs approval and exceeds the fake card limit
        awaitStatus(id, "AWAITING_APPROVAL");

        decideApproval.decide(id, true, "ana");

        awaitStatus(id, "CANCELLED");
        assertThat(getOrder.find(id).cancellationReason()).isEqualTo("CARD_LIMIT_EXCEEDED");
        assertThat(stock("SKU-LAPTOP")).isEqualTo(stockBefore);
    }

    @Test
    void insufficientStockCancelsTheOrder() {
        String id = placeOrder.place(order("SKU-BOOK", 2)); // only 1 unit exists

        awaitStatus(id, "CANCELLED");
        assertThat(getOrder.find(id).cancellationReason()).isEqualTo("INSUFFICIENT_STOCK: SKU-BOOK");
    }

    private static PlaceOrderCommand order(String productId, int quantity) {
        return new PlaceOrderCommand("5511999990000", List.of(new PlaceOrderCommand.Item(productId, quantity)));
    }

    private void awaitStatus(String orderId, String status) {
        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(getOrder.find(orderId).status()).isEqualTo(status));
    }

    private int stock(String productId) {
        return catalog.find(productId).availableQuantity();
    }
}
