package dev.study.shopping.notifications.application;

import dev.study.shopping.notifications.application.port.out.MessagingChannel;
import dev.study.shopping.orders.OrderCancelled;
import dev.study.shopping.orders.OrderConfirmed;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Module integration through events: the orders module does not know this module exists.
 * <p>
 * {@code @ApplicationModuleListener} = asynchronous, in its own transaction, after the publisher's commit,
 * with the publication tracked by Spring Modulith (if it fails, it stays incomplete for resubmission).
 * <p>
 * The messages are customer-facing, so they are in Portuguese (Brazilian customers).
 */
@Component
class OrderNotifications {

    private final MessagingChannel channel;

    OrderNotifications(MessagingChannel channel) {
        this.channel = channel;
    }

    @ApplicationModuleListener
    void on(OrderConfirmed event) {
        channel.send(event.customerId(),
                "Seu pedido %s foi confirmado! Total: %s".formatted(event.orderId(), event.total()));
    }

    @ApplicationModuleListener
    void on(OrderCancelled event) {
        channel.send(event.customerId(),
                "Seu pedido %s foi cancelado. Motivo: %s".formatted(event.orderId(), event.reason()));
    }
}
