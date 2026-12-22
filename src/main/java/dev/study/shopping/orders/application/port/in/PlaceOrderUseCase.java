package dev.study.shopping.orders.application.port.in;

import java.util.List;

public interface PlaceOrderUseCase {

    /** Creates the order and schedules the start of the purchase process. @return the order id */
    String place(PlaceOrderCommand command);

    record PlaceOrderCommand(String customerId, List<Item> items) {
        public record Item(String productId, int quantity) {
        }
    }
}
