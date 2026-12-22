package dev.study.shopping.orders.application.process;

import dev.study.shopping.orders.application.process.PurchaseActivities.StepResult;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.failure.ActivityFailure;
import io.temporal.spring.boot.WorkflowImpl;
import io.temporal.workflow.Saga;
import io.temporal.workflow.Workflow;
import org.slf4j.Logger;

import java.time.Duration;

/**
 * Purchase process implementation.
 * <p>
 * Pragmatic decision (see docs/decisions.md, ADR-003): the workflow lives in the application layer and
 * uses the Temporal API, because it <i>is</i> the orchestration of the use case. What is truly
 * infrastructure (the Temporal client, the activities) lives in the adapter.
 * <p>
 * <b>Determinism:</b> this code is re-executed (replayed) to rebuild state. No {@code Instant.now()},
 * {@code UUID.randomUUID()}, HTTP calls, database access or {@code Thread.sleep()} here.
 * Use {@code Workflow.currentTimeMillis()}, {@code Workflow.randomUUID()}, {@code Workflow.sleep()}
 * and activities instead.
 */
@WorkflowImpl(taskQueues = PurchaseWorkflow.TASK_QUEUE)
public class PurchaseWorkflowImpl implements PurchaseWorkflow {

    private static final Logger log = Workflow.getLogger(PurchaseWorkflowImpl.class);

    private final PurchaseActivities activities = Workflow.newActivityStub(
            PurchaseActivities.class,
            ActivityOptions.newBuilder()
                    .setStartToCloseTimeout(Duration.ofSeconds(30))
                    .setRetryOptions(RetryOptions.newBuilder()
                            .setInitialInterval(Duration.ofSeconds(1))
                            .setBackoffCoefficient(2.0)
                            .setMaximumAttempts(5)
                            // Business rule violations don't get better with retries.
                            .setDoNotRetry(IllegalStateException.class.getName(),
                                    IllegalArgumentException.class.getName())
                            .build())
                    .build());

    private String stage = "STARTED";
    private ApprovalDecision decision;

    @Override
    public PurchaseResult run(PurchaseInput input) {
        String orderId = input.orderId();
        Saga saga = new Saga(new Saga.Options.Builder().setContinueWithError(true).build());

        try {
            stage = "RESERVING_INVENTORY";
            StepResult reservation = activities.reserveInventory(orderId);
            if (!reservation.success()) {
                return cancel(orderId, saga, reservation.reason());
            }
            saga.addCompensation(activities::releaseInventory, orderId);

            if (input.requiresApproval()) {
                stage = "AWAITING_APPROVAL";
                activities.markAwaitingApproval(orderId);
                // Durable timer: the workflow can wait hours or days without holding a thread or memory.
                boolean decided = Workflow.await(Duration.ofSeconds(input.approvalTimeoutSeconds()), () -> decision != null);
                if (!decided) {
                    return cancel(orderId, saga, "APPROVAL_EXPIRED");
                }
                if (!decision.approved()) {
                    return cancel(orderId, saga, "REJECTED_BY:" + decision.approver());
                }
                log.info("Order {} approved by {}", orderId, decision.approver());
            }

            stage = "CHARGING";
            StepResult payment = activities.charge(orderId);
            if (!payment.success()) {
                return cancel(orderId, saga, payment.reason());
            }
            saga.addCompensation(activities::refund, orderId);

            stage = "CONFIRMING";
            activities.confirm(orderId);
            stage = "CONFIRMED";
            return PurchaseResult.succeeded(orderId);

        } catch (ActivityFailure failure) {
            // An activity failed even after the retries: undo what was already done.
            log.warn("Technical failure on order {}: {}", orderId, failure.getMessage());
            return cancel(orderId, saga, "TECHNICAL_ERROR");
        }
    }

    private PurchaseResult cancel(String orderId, Saga saga, String reason) {
        stage = "COMPENSATING";
        saga.compensate();
        activities.cancel(orderId, reason);
        stage = "CANCELLED";
        return PurchaseResult.cancelled(orderId, reason);
    }

    @Override
    public void decideApproval(ApprovalDecision decision) {
        // Only the first decision counts; repeated signals are ignored.
        if (this.decision == null) {
            this.decision = decision;
        }
    }

    @Override
    public String currentStage() {
        return stage;
    }
}
