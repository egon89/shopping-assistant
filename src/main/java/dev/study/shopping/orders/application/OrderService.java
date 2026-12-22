package dev.study.shopping.orders.application;

import dev.study.shopping.orders.application.port.in.DecideApprovalUseCase;
import dev.study.shopping.orders.application.port.in.GetOrderUseCase;
import dev.study.shopping.orders.application.port.in.OrderProgressUseCase;
import dev.study.shopping.orders.application.port.in.PlaceOrderUseCase;
import dev.study.shopping.orders.application.port.out.OrderRepository;
import dev.study.shopping.orders.application.port.out.ProductCatalog;
import dev.study.shopping.orders.application.port.out.PurchaseProcess;
import dev.study.shopping.orders.domain.CustomerId;
import dev.study.shopping.orders.domain.Order;
import dev.study.shopping.orders.domain.OrderId;
import dev.study.shopping.orders.domain.OrderItem;
import dev.study.shopping.shared.NotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.function.Consumer;

/**
 * Application service of the orders module.
 * <p>
 * Pragmatic decision: it uses Spring's {@link ApplicationEventPublisher} directly instead of a port
 * just for publishing events. The events are stored in the Spring Modulith publication registry
 * (outbox) in the same transaction as the order, and delivered to listeners after the commit.
 */
@Service
@Transactional
class OrderService implements PlaceOrderUseCase, GetOrderUseCase, DecideApprovalUseCase, OrderProgressUseCase {

    private final OrderRepository orders;
    private final ProductCatalog catalog;
    private final PurchaseProcess process;
    private final ApplicationEventPublisher events;

    OrderService(OrderRepository orders, ProductCatalog catalog, PurchaseProcess process,
                 ApplicationEventPublisher events) {
        this.orders = orders;
        this.catalog = catalog;
        this.process = process;
        this.events = events;
    }

    // ---------- place ----------

    @Override
    public String place(PlaceOrderCommand command) {
        var items = command.items().stream()
                .map(item -> {
                    var product = catalog.find(item.productId())
                            .orElseThrow(() -> new NotFoundException("Product not found: " + item.productId()));
                    return new OrderItem(product.id(), product.name(), product.price(), item.quantity());
                })
                .toList();

        var order = Order.place(new CustomerId(command.customerId()), items, Instant.now());
        saveAndPublish(order);
        return order.id().value();
    }

    // ---------- queries ----------

    @Override
    @Transactional(readOnly = true)
    public OrderDetails find(String orderId) {
        var o = load(orderId);
        return new OrderDetails(
                o.id().value(), o.customerId().value(), o.status().name(), o.cancellationReason(), o.total(),
                o.items().stream()
                        .map(i -> new OrderDetails.Item(i.productId(), i.productName(), i.unitPrice(), i.quantity()))
                        .toList());
    }

    // Temporal calls are remote calls: keep them outside transactions so they don't hold a pool connection.
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public String processStage(String orderId) {
        load(orderId);
        return process.currentStage(orderId).orElse("NOT_STARTED");
    }

    // ---------- human approval ----------

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void decide(String orderId, boolean approved, String approver) {
        var order = load(orderId);
        if (!order.isAwaitingApproval()) {
            throw new IllegalStateException("Order %s is not awaiting approval (status: %s)"
                    .formatted(orderId, order.status()));
        }
        process.sendDecision(orderId, approved, approver);
    }

    // ---------- progress (called by the activities) ----------

    @Override
    public void markInventoryReserved(String orderId) {
        change(orderId, Order::markInventoryReserved);
    }

    @Override
    public void awaitApproval(String orderId) {
        change(orderId, Order::awaitApproval);
    }

    @Override
    public void markPaid(String orderId) {
        change(orderId, Order::markPaid);
    }

    @Override
    public void confirm(String orderId) {
        change(orderId, Order::confirm);
    }

    @Override
    public void cancel(String orderId, String reason) {
        change(orderId, o -> o.cancel(reason));
    }

    // ---------- helpers ----------

    private void change(String orderId, Consumer<Order> change) {
        var order = load(orderId);
        change.accept(order);
        saveAndPublish(order);
    }

    private Order load(String orderId) {
        return orders.find(new OrderId(orderId))
                .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));
    }

    private void saveAndPublish(Order order) {
        orders.save(order);
        order.pullEvents().forEach(events::publishEvent);
    }
}
