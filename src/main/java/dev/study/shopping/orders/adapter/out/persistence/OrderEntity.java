package dev.study.shopping.orders.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
class OrderEntity {

    @Id
    private String id;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(nullable = false)
    private String status;

    @Column(name = "cancellation_reason")
    private String cancellationReason;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private Long version;

    @ElementCollection
    @CollectionTable(name = "order_item", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "line")
    private List<ItemEmbeddable> items = new ArrayList<>();

    protected OrderEntity() {
    }

    OrderEntity(String id, String customerId, BigDecimal total, Instant createdAt) {
        this.id = id;
        this.customerId = customerId;
        this.total = total;
        this.createdAt = createdAt;
    }

    String getId() {
        return id;
    }

    String getCustomerId() {
        return customerId;
    }

    String getStatus() {
        return status;
    }

    void setStatus(String status) {
        this.status = status;
    }

    String getCancellationReason() {
        return cancellationReason;
    }

    void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    BigDecimal getTotal() {
        return total;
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

        @Column(name = "product_name", nullable = false)
        private String productName;

        @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
        private BigDecimal unitPrice;

        @Column(nullable = false)
        private int quantity;

        protected ItemEmbeddable() {
        }

        ItemEmbeddable(String productId, String productName, BigDecimal unitPrice, int quantity) {
            this.productId = productId;
            this.productName = productName;
            this.unitPrice = unitPrice;
            this.quantity = quantity;
        }

        String getProductId() {
            return productId;
        }

        String getProductName() {
            return productName;
        }

        BigDecimal getUnitPrice() {
            return unitPrice;
        }

        int getQuantity() {
            return quantity;
        }
    }
}
