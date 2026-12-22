package dev.study.shopping.catalog;

import java.util.List;

/**
 * Inbound port of the module for inventory reservations.
 * <p>
 * Both operations are <b>idempotent per order</b>: calling again with the same {@code orderId}
 * neither reserves nor returns stock twice. This is mandatory because the callers are
 * Temporal activities, which may be retried after a failure.
 */
public interface InventoryApi {

    ReservationResult reserve(String orderId, List<ReservationItem> items);

    void release(String orderId);

    record ReservationItem(String productId, int quantity) {
    }

    record ReservationResult(boolean success, String reason) {

        public static ReservationResult ok() {
            return new ReservationResult(true, null);
        }

        public static ReservationResult failure(String reason) {
            return new ReservationResult(false, reason);
        }
    }
}
