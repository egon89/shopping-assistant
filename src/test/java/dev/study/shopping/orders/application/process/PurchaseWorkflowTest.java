package dev.study.shopping.orders.application.process;

import dev.study.shopping.orders.application.process.PurchaseActivities.StepResult;
import dev.study.shopping.orders.application.process.PurchaseWorkflow.ApprovalDecision;
import dev.study.shopping.orders.application.process.PurchaseWorkflow.PurchaseInput;
import dev.study.shopping.orders.application.process.PurchaseWorkflow.PurchaseResult;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.worker.Worker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * Tests only the orchestration: activities are mocks, Temporal runs in memory and time is
 * "skipped" (time skipping), so a 24 h timer finishes immediately.
 * <p>
 * Beware: every activity method that returns a value must be stubbed. An unexpected {@code null}
 * breaks the workflow code, and Temporal keeps retrying the workflow task.
 */
class PurchaseWorkflowTest {

    private static final long TWENTY_FOUR_HOURS = Duration.ofHours(24).toSeconds();

    private TestWorkflowEnvironment environment;
    private WorkflowClient client;
    private PurchaseActivities activities;

    @BeforeEach
    void setUp() {
        environment = TestWorkflowEnvironment.newInstance();
        Worker worker = environment.newWorker(PurchaseWorkflow.TASK_QUEUE);
        worker.registerWorkflowImplementationTypes(PurchaseWorkflowImpl.class);
        activities = mock(PurchaseActivities.class, withSettings().withoutAnnotations());
        worker.registerActivitiesImplementations(activities);
        environment.start();
        client = environment.getWorkflowClient();
    }

    @AfterEach
    void tearDown() {
        environment.close();
    }

    @Test
    void confirmsOrderThatDoesNotNeedApproval() {
        when(activities.reserveInventory("o1")).thenReturn(StepResult.ok());
        when(activities.charge("o1")).thenReturn(StepResult.ok());

        PurchaseResult result = workflow("o1").run(new PurchaseInput("o1", false, TWENTY_FOUR_HOURS));

        assertThat(result.confirmed()).isTrue();
        InOrder order = inOrder(activities);
        order.verify(activities).reserveInventory("o1");
        order.verify(activities).charge("o1");
        order.verify(activities).confirm("o1");
        verify(activities, never()).releaseInventory(any());
        verify(activities, never()).refund(any());
    }

    @Test
    void insufficientStockCancelsWithoutCompensating() {
        when(activities.reserveInventory("o2")).thenReturn(StepResult.failure("INSUFFICIENT_STOCK: X"));

        PurchaseResult result = workflow("o2").run(new PurchaseInput("o2", false, TWENTY_FOUR_HOURS));

        assertThat(result.confirmed()).isFalse();
        verify(activities).cancel("o2", "INSUFFICIENT_STOCK: X");
        verify(activities, never()).releaseInventory(any());
        verify(activities, never()).charge(any());
    }

    @Test
    void declinedPaymentReleasesInventory() {
        when(activities.reserveInventory("o3")).thenReturn(StepResult.ok());
        when(activities.charge("o3")).thenReturn(StepResult.failure("CARD_LIMIT_EXCEEDED"));

        PurchaseResult result = workflow("o3").run(new PurchaseInput("o3", false, TWENTY_FOUR_HOURS));

        assertThat(result.reason()).isEqualTo("CARD_LIMIT_EXCEEDED");
        InOrder order = inOrder(activities);
        order.verify(activities).releaseInventory("o3");
        order.verify(activities).cancel("o3", "CARD_LIMIT_EXCEEDED");
        verify(activities, never()).refund(any());
    }

    @Test
    void approvedOrderProceedsToPayment() {
        when(activities.reserveInventory("o4")).thenReturn(StepResult.ok());
        when(activities.charge("o4")).thenReturn(StepResult.ok());
        PurchaseWorkflow workflow = workflow("o4");

        WorkflowClient.start(workflow::run, new PurchaseInput("o4", true, TWENTY_FOUR_HOURS));
        workflow.decideApproval(new ApprovalDecision(true, "ana"));
        PurchaseResult result = WorkflowStub.fromTyped(workflow).getResult(PurchaseResult.class);

        assertThat(result.confirmed()).isTrue();
        verify(activities).markAwaitingApproval("o4");
        verify(activities).confirm("o4");
    }

    @Test
    void approvalThatNeverArrivesCancelsTheOrder() {
        when(activities.reserveInventory("o5")).thenReturn(StepResult.ok());

        // Nobody approves: with time skipping, the 24 h "pass" immediately.
        PurchaseResult result = workflow("o5").run(new PurchaseInput("o5", true, TWENTY_FOUR_HOURS));

        assertThat(result.reason()).isEqualTo("APPROVAL_EXPIRED");
        verify(activities).releaseInventory("o5");
        verify(activities, never()).charge(any());
    }

    @Test
    void technicalFailureAfterRetriesCompensatesInReverseOrder() {
        when(activities.reserveInventory("o6")).thenReturn(StepResult.ok());
        when(activities.charge("o6")).thenReturn(StepResult.ok());
        doThrow(new RuntimeException("database down")).when(activities).confirm("o6");

        PurchaseResult result = workflow("o6").run(new PurchaseInput("o6", false, TWENTY_FOUR_HOURS));

        assertThat(result.reason()).isEqualTo("TECHNICAL_ERROR");
        verify(activities, times(5)).confirm("o6"); // maximumAttempts = 5
        InOrder order = inOrder(activities);
        order.verify(activities).refund("o6");            // last registered compensation runs first
        order.verify(activities).releaseInventory("o6");
        order.verify(activities).cancel("o6", "TECHNICAL_ERROR");
    }

    private PurchaseWorkflow workflow(String orderId) {
        return client.newWorkflowStub(PurchaseWorkflow.class, WorkflowOptions.newBuilder()
                .setWorkflowId("purchase-" + orderId)
                .setTaskQueue(PurchaseWorkflow.TASK_QUEUE)
                .build());
    }
}
