package dev.study.shopping.orders.application.port.in;

public interface DecideApprovalUseCase {

    /**
     * Records the human decision about an order that is awaiting approval.
     *
     * @throws IllegalStateException if the order is not awaiting approval
     */
    void decide(String orderId, boolean approved, String approver);
}
