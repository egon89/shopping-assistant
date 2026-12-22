package dev.study.shopping.notifications.application.port.out;

/** Outbound port to the channel that talks to the customer (log today; WhatsApp in phase 4). */
public interface MessagingChannel {

    void send(String customerId, String message);
}
