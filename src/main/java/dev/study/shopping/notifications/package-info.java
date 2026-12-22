/**
 * Notifications module: reacts to order events and tells the customer.
 * <p>
 * In this phase the channel only writes to the log. In the WhatsApp phase, a new adapter for the
 * {@code MessagingChannel} port is all that's needed: nothing else changes.
 */
@ApplicationModule(displayName = "Notifications")
package dev.study.shopping.notifications;

import org.springframework.modulith.ApplicationModule;
