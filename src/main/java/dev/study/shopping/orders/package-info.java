/**
 * Orders module: the core of the purchase flow.
 * <p>
 * Public API: the events {@link dev.study.shopping.orders.OrderConfirmed} and
 * {@link dev.study.shopping.orders.OrderCancelled}, which other modules may listen to.
 * <p>
 * The purchase process (reserve inventory, approve, charge, confirm, compensate) is a Temporal
 * workflow in {@code application.process}. The activities, which make the real calls to other
 * modules, live in the {@code adapter.temporal} adapter.
 */
@ApplicationModule(displayName = "Orders")
package dev.study.shopping.orders;

import org.springframework.modulith.ApplicationModule;
