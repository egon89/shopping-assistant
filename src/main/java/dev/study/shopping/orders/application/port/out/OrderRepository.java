package dev.study.shopping.orders.application.port.out;

import dev.study.shopping.orders.domain.Order;
import dev.study.shopping.orders.domain.OrderId;

import java.util.Optional;

public interface OrderRepository {

    Optional<Order> find(OrderId id);

    void save(Order order);
}
