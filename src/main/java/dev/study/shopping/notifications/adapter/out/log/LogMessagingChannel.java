package dev.study.shopping.notifications.adapter.out.log;

import dev.study.shopping.notifications.application.port.out.MessagingChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Temporary adapter: "sends" the message by writing it to the log. To be replaced by the WhatsApp adapter. */
@Component
class LogMessagingChannel implements MessagingChannel {

    private static final Logger log = LoggerFactory.getLogger(LogMessagingChannel.class);

    @Override
    public void send(String customerId, String message) {
        log.info("[message to {}] {}", customerId, message);
    }
}
