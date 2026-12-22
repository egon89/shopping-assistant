package dev.study.shopping.catalog.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reservation")
class ReservationEntity {

    @Id
    @Column(name = "order_id")
    private String orderId;

    @Column(nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @ElementCollection
    @CollectionTable(name = "reservation_item", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "line")
    private List<ItemEmbeddable> items = new ArrayList<>();

    protected ReservationEntity() {
    }

    ReservationEntity(String orderId, Instant createdAt) {
        this.orderId = orderId;
        this.createdAt = createdAt;
    }

    String getOrderId() {
        return orderId;
    }

    String getStatus() {
        return status;
    }

    void setStatus(String status) {
        this.status = status;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    List<ItemEmbeddable> getItems() {
        return items;
    }

    @Embeddable
    static class ItemEmbeddable {

        @Column(name = "product_id", nullable = false)
        private String productId;

        @Column(nullable = false)
        private int quantity;

        protected ItemEmbeddable() {
        }

        ItemEmbeddable(String productId, int quantity) {
            this.productId = productId;
            this.quantity = quantity;
        }

        String getProductId() {
            return productId;
        }

        int getQuantity() {
            return quantity;
        }
    }
}
