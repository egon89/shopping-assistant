package dev.study.shopping.orders.application.port.in;

import dev.study.shopping.shared.Money;

import java.util.List;

public interface GetOrderUseCase {

    /** @throws dev.study.shopping.shared.NotFoundException if the order does not exist */
    OrderDetails find(String orderId);

    /** Current stage of the purchase process (queried from the Temporal workflow). */
    String processStage(String orderId);

    record OrderDetails(String id, String customerId, String status, String cancellationReason,
                        Money total, List<Item> items) {
        public record Item(String productId, String productName, Money unitPrice, int quantity) {
        }
    }
}
