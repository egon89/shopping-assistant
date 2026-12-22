package dev.study.shopping.orders.application;

import dev.study.shopping.orders.application.port.out.PurchaseProcess;
import dev.study.shopping.orders.domain.ApprovalPolicy;
import dev.study.shopping.orders.domain.OrderPlaced;
import dev.study.shopping.shared.Money;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Starts the purchase process <b>after</b> the order has been stored.
 * <p>
 * Why not start the workflow directly in {@code OrderService.place}?
 * <ul>
 *   <li>Inside the transaction: if the commit fails, a workflow is left for an order that doesn't exist.</li>
 *   <li>After the commit, by hand: if Temporal is down, an order is left without a process.</li>
 * </ul>
 * With {@code @ApplicationModuleListener}, the {@link OrderPlaced} event is stored in the Spring Modulith
 * publication registry in the same transaction as the order (outbox pattern) and delivered after the
 * commit. If delivery fails, the publication stays incomplete and can be resubmitted. Since the workflow
 * id is derived from the order id, resubmitting does not create a duplicate process.
 */
@Component
class StartPurchaseProcess {

    private final PurchaseProcess process;
    private final ApprovalPolicy policy;
    private final Duration approvalTimeout;

    StartPurchaseProcess(PurchaseProcess process, OrdersProperties properties) {
        this.process = process;
        this.policy = new ApprovalPolicy(Money.of(properties.approval().limit()));
        this.approvalTimeout = properties.approval().timeout();
    }

    @ApplicationModuleListener
    void on(OrderPlaced event) {
        process.start(event.orderId(), policy.requiresApproval(event.total()), approvalTimeout);
    }
}
