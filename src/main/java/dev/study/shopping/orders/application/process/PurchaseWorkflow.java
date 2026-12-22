package dev.study.shopping.orders.application.process;

import io.temporal.workflow.QueryMethod;
import io.temporal.workflow.SignalMethod;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

/**
 * Purchase process of one order (one workflow per order, id = "purchase-{orderId}").
 * <ul>
 *   <li>{@link #run}: the whole flow, from inventory to confirmation.</li>
 *   <li>{@link #decideApproval}: a <b>signal</b>, an asynchronous message delivered to the running workflow.</li>
 *   <li>{@link #currentStage}: a <b>query</b>, a synchronous read of the state that changes nothing.</li>
 * </ul>
 */
@WorkflowInterface
public interface PurchaseWorkflow {

    String TASK_QUEUE = "purchases";

    @WorkflowMethod
    PurchaseResult run(PurchaseInput input);

    @SignalMethod
    void decideApproval(ApprovalDecision decision);

    @QueryMethod
    String currentStage();

    record PurchaseInput(String orderId, boolean requiresApproval, long approvalTimeoutSeconds) {
    }

    record ApprovalDecision(boolean approved, String approver) {
    }

    record PurchaseResult(String orderId, boolean confirmed, String reason) {

        static PurchaseResult succeeded(String orderId) {
            return new PurchaseResult(orderId, true, null);
        }

        static PurchaseResult cancelled(String orderId, String reason) {
            return new PurchaseResult(orderId, false, reason);
        }
    }
}
