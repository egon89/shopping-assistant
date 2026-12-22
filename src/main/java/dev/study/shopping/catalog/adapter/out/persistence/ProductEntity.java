package dev.study.shopping.catalog.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;

/**
 * Persistence model (not the domain). It lives in the adapter so the domain stays free of JPA.
 * {@code @Version} gives optimistic locking: two concurrent reservations of the same product don't lose updates.
 */
@Entity
@Table(name = "product")
class ProductEntity {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "available_quantity", nullable = false)
    private int availableQuantity;

    @Version
    private Long version;

    protected ProductEntity() {
    }

    ProductEntity(String id) {
        this.id = id;
    }

    String getId() {
        return id;
    }

    String getName() {
        return name;
    }

    void setName(String name) {
        this.name = name;
    }

    BigDecimal getPrice() {
        return price;
    }

    void setPrice(BigDecimal price) {
        this.price = price;
    }

    int getAvailableQuantity() {
        return availableQuantity;
    }

    void setAvailableQuantity(int availableQuantity) {
        this.availableQuantity = availableQuantity;
    }
}
