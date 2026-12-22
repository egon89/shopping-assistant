package dev.study.shopping.orders.adapter.temporal;

import dev.study.shopping.catalog.InventoryApi;
import dev.study.shopping.catalog.InventoryApi.ReservationItem;
import dev.study.shopping.orders.application.port.in.GetOrderUseCase;
import dev.study.shopping.orders.application.port.in.OrderProgressUseCase;
import dev.study.shopping.orders.application.process.PurchaseActivities;
import dev.study.shopping.orders.application.process.PurchaseWorkflow;
import dev.study.shopping.payments.PaymentsApi;
import io.temporal.spring.boot.ActivityImpl;
import org.springframework.stereotype.Component;

/**
 * Adapter for the purchase process activities.
 * <p>
 * It is the only place in the orders module that talks to other modules (inventory and payments), and
 * only through their public APIs. Spring Modulith checks this in {@code ModularityTest}.
 * <p>
 * Each method is an activity: it runs outside the workflow, can fail and be retried by Temporal.
 * The APIs called here are idempotent per order, so retries are safe.
 */
@Component
@ActivityImpl(taskQueues = PurchaseWorkflow.TASK_QUEUE)
public class PurchaseActivitiesImpl implements PurchaseActivities {

    private final GetOrderUseCase getOrder;
    private final OrderProgressUseCase progress;
    private final InventoryApi inventory;
    private final PaymentsApi payments;

    PurchaseActivitiesImpl(GetOrderUseCase getOrder, OrderProgressUseCase progress,
                           InventoryApi inventory, PaymentsApi payments) {
        this.getOrder = getOrder;
        this.progress = progress;
        this.inventory = inventory;
        this.payments = payments;
    }

    @Override
    public StepResult reserveInventory(String orderId) {
        var order = getOrder.find(orderId);
        var items = order.items().stream()
                .map(i -> new ReservationItem(i.productId(), i.quantity()))
                .toList();
        var result = inventory.reserve(orderId, items);
        if (!result.success()) {
            return StepResult.failure(result.reason());
        }
        progress.markInventoryReserved(orderId);
        return StepResult.ok();
    }

    @Override
    public void releaseInventory(String orderId) {
        inventory.release(orderId);
    }

    @Override
    public void markAwaitingApproval(String orderId) {
        progress.awaitApproval(orderId);
    }

    @Override
    public StepResult charge(String orderId) {
        var order = getOrder.find(orderId);
        var result = payments.charge(orderId, order.total());
        if (!result.authorized()) {
            return StepResult.failure(result.reason());
        }
        progress.markPaid(orderId);
        return StepResult.ok();
    }

    @Override
    public void refund(String orderId) {
        payments.refund(orderId);
    }

    @Override
    public void confirm(String orderId) {
        progress.confirm(orderId);
    }

    @Override
    public void cancel(String orderId, String reason) {
        progress.cancel(orderId, reason);
    }
}
