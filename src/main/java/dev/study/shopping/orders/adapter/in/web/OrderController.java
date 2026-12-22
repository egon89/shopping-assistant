package dev.study.shopping.orders.adapter.in.web;

import dev.study.shopping.orders.application.port.in.DecideApprovalUseCase;
import dev.study.shopping.orders.application.port.in.GetOrderUseCase;
import dev.study.shopping.orders.application.port.in.GetOrderUseCase.OrderDetails;
import dev.study.shopping.orders.application.port.in.PlaceOrderUseCase;
import dev.study.shopping.orders.application.port.in.PlaceOrderUseCase.PlaceOrderCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/** HTTP inbound adapter of the orders module. */
@RestController
@RequestMapping("/orders")
class OrderController {

    private final PlaceOrderUseCase placeOrder;
    private final GetOrderUseCase getOrder;
    private final DecideApprovalUseCase decideApproval;

    OrderController(PlaceOrderUseCase placeOrder, GetOrderUseCase getOrder, DecideApprovalUseCase decideApproval) {
        this.placeOrder = placeOrder;
        this.getOrder = getOrder;
        this.decideApproval = decideApproval;
    }

    @PostMapping
    ResponseEntity<OrderPlacedResponse> place(@Valid @RequestBody PlaceOrderRequest request) {
        var command = new PlaceOrderCommand(request.customerId(),
                request.items().stream()
                        .map(i -> new PlaceOrderCommand.Item(i.productId(), i.quantity()))
                        .toList());
        String id = placeOrder.place(command);
        // 202 would be equally defensible: the order exists, but the purchase process is asynchronous.
        return ResponseEntity.created(URI.create("/orders/" + id)).body(new OrderPlacedResponse(id));
    }

    @GetMapping("/{id}")
    OrderDetails find(@PathVariable String id) {
        return getOrder.find(id);
    }

    @GetMapping("/{id}/process")
    StageResponse process(@PathVariable String id) {
        return new StageResponse(getOrder.processStage(id));
    }

    @PostMapping("/{id}/approval")
    ResponseEntity<Void> approval(@PathVariable String id, @Valid @RequestBody DecisionRequest request) {
        decideApproval.decide(id, request.approved(), request.approver());
        return ResponseEntity.accepted().build();
    }

    record PlaceOrderRequest(@NotBlank String customerId, @NotEmpty List<@Valid ItemRequest> items) {
    }

    record ItemRequest(@NotBlank String productId, @Positive int quantity) {
    }

    record DecisionRequest(boolean approved, @NotBlank String approver) {
    }

    record OrderPlacedResponse(String orderId) {
    }

    record StageResponse(String stage) {
    }
}
