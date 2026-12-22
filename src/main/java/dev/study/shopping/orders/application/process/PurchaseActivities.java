package dev.study.shopping.orders.application.process;

import io.temporal.activity.ActivityInterface;

/**
 * Everything the workflow needs to do "in the real world". In hexagonal terms, this interface is an
 * <b>outbound port of the process</b>; its implementation ({@code adapter.temporal.PurchaseActivitiesImpl})
 * is the adapter that calls inventory, payments and the orders module itself.
 * <p>
 * Golden rule: every activity must be idempotent, because Temporal retries it after failures.
 * Parameters are just the order id: large data stays in the database, not in the workflow history.
 */
@ActivityInterface
public interface PurchaseActivities {

    StepResult reserveInventory(String orderId);

    void releaseInventory(String orderId);

    void markAwaitingApproval(String orderId);

    StepResult charge(String orderId);

    void refund(String orderId);

    void confirm(String orderId);

    void cancel(String orderId, String reason);

    /** Business result of a step. A refusal is not an exception: exceptions are for technical failures (retried). */
    record StepResult(boolean success, String reason) {

        public static StepResult ok() {
            return new StepResult(true, null);
        }

        public static StepResult failure(String reason) {
            return new StepResult(false, reason);
        }
    }
}
