/**
 * Payments module. Public API: {@link dev.study.shopping.payments.PaymentsApi}.
 * The real payment provider is an outbound port; in this phase there is only a fake adapter.
 */
@ApplicationModule(displayName = "Payments")
package dev.study.shopping.payments;

import org.springframework.modulith.ApplicationModule;
