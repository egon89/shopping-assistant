package dev.study.shopping.orders.adapter.out.persistence;

import dev.study.shopping.orders.application.port.out.OrderRepository;
import dev.study.shopping.orders.domain.CustomerId;
import dev.study.shopping.orders.domain.Order;
import dev.study.shopping.orders.domain.OrderId;
import dev.study.shopping.orders.domain.OrderItem;
import dev.study.shopping.orders.domain.OrderStatus;
import dev.study.shopping.shared.Money;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
class OrderPersistenceAdapter implements OrderRepository {

    private final OrderJpaRepository repository;

    OrderPersistenceAdapter(OrderJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Order> find(OrderId id) {
        return repository.findById(id.value()).map(e -> Order.reconstitute(
                new OrderId(e.getId()),
                new CustomerId(e.getCustomerId()),
                e.getItems().stream()
                        .map(i -> new OrderItem(i.getProductId(), i.getProductName(),
                                Money.of(i.getUnitPrice()), i.getQuantity()))
                        .toList(),
                OrderStatus.valueOf(e.getStatus()),
                e.getCancellationReason(),
                e.getCreatedAt()));
    }

    @Override
    public void save(Order order) {
        OrderEntity entity = repository.findById(order.id().value()).orElseGet(() -> {
            // Items are immutable after creation: they are only copied on the first save.
            var created = new OrderEntity(order.id().value(), order.customerId().value(),
                    order.total().amount(), order.createdAt());
            order.items().forEach(i -> created.getItems().add(new OrderEntity.ItemEmbeddable(
                    i.productId(), i.productName(), i.unitPrice().amount(), i.quantity())));
            return created;
        });
        entity.setStatus(order.status().name());
        entity.setCancellationReason(order.cancellationReason());
        repository.save(entity);
    }
}
