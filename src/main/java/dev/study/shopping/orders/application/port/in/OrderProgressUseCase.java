package dev.study.shopping.orders.application.port.in;

/**
 * Order status transitions, called by the purchase process activities.
 * All of them are idempotent (see {@code Order}).
 */
public interface OrderProgressUseCase {

    void markInventoryReserved(String orderId);

    void awaitApproval(String orderId);

    void markPaid(String orderId);

    void confirm(String orderId);

    void cancel(String orderId, String reason);
}
