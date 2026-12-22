package dev.study.shopping.orders.adapter.temporal;

import dev.study.shopping.orders.application.port.out.PurchaseProcess;
import dev.study.shopping.orders.application.process.PurchaseWorkflow;
import dev.study.shopping.orders.application.process.PurchaseWorkflow.ApprovalDecision;
import dev.study.shopping.orders.application.process.PurchaseWorkflow.PurchaseInput;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowException;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Outbound adapter: implements the {@link PurchaseProcess} port with the Temporal client.
 */
@Component
class TemporalPurchaseProcess implements PurchaseProcess {

    private static final Logger log = LoggerFactory.getLogger(TemporalPurchaseProcess.class);

    private final WorkflowClient client;

    TemporalPurchaseProcess(WorkflowClient client) {
        this.client = client;
    }

    static String workflowId(String orderId) {
        return "purchase-" + orderId;
    }

    @Override
    public void start(String orderId, boolean requiresApproval, Duration approvalTimeout) {
        var options = WorkflowOptions.newBuilder()
                .setWorkflowId(workflowId(orderId))      // business id => idempotent start
                .setTaskQueue(PurchaseWorkflow.TASK_QUEUE)
                .build();
        PurchaseWorkflow workflow = client.newWorkflowStub(PurchaseWorkflow.class, options);
        try {
            WorkflowClient.start(workflow::run,
                    new PurchaseInput(orderId, requiresApproval, approvalTimeout.toSeconds()));
            log.info("Purchase process started for order {} (requires approval: {})", orderId, requiresApproval);
        } catch (WorkflowExecutionAlreadyStarted e) {
            log.info("Process for order {} already exists; nothing to do", orderId);
        }
    }

    @Override
    public void sendDecision(String orderId, boolean approved, String approver) {
        PurchaseWorkflow workflow = client.newWorkflowStub(PurchaseWorkflow.class, workflowId(orderId));
        workflow.decideApproval(new ApprovalDecision(approved, approver));
    }

    @Override
    public Optional<String> currentStage(String orderId) {
        try {
            PurchaseWorkflow workflow = client.newWorkflowStub(PurchaseWorkflow.class, workflowId(orderId));
            return Optional.of(workflow.currentStage());
        } catch (WorkflowException e) {
            // Workflow not started yet (start is asynchronous) or already removed by retention.
            return Optional.empty();
        }
    }
}
