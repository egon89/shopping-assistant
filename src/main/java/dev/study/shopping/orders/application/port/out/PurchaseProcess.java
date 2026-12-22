package dev.study.shopping.orders.application.port.out;

import java.time.Duration;
import java.util.Optional;

/**
 * Outbound port to the process engine. The application does not know it is Temporal:
 * it only knows how to start the process, deliver a decision and query the current stage.
 */
public interface PurchaseProcess {

    /** Idempotent: starting the process of the same order again does not create a second process. */
    void start(String orderId, boolean requiresApproval, Duration approvalTimeout);

    void sendDecision(String orderId, boolean approved, String approver);

    Optional<String> currentStage(String orderId);
}
