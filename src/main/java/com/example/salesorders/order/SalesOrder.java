package com.example.salesorders.order;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "sales_orders")
public class SalesOrder {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  // Optimistic locking. If two cancellations arrive at the same time, the second gets 409
  // instead of overwriting the first.
  @Version
  @Column(nullable = false)
  private Long version;

  @Column(name = "created_by", length = 255)
  private String createdBy;

  @Column(name = "idempotency_key", length = 255)
  private String idempotencyKey;

  @Column(name = "customer_name", nullable = false, length = 200)
  private String customerName;

  @Column(name = "created_at", nullable = false)
  private LocalDate createdAt;

  @Column(name = "cancelled_at")
  private LocalDate cancelledAt;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal subtotal;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal iva;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal total;

  // LAZY + BatchSize: when listing orders, Hibernate loads items in batches and avoids
  // running one extra query per order.
  @OneToMany(
      mappedBy = "order",
      cascade = CascadeType.ALL,
      orphanRemoval = true,
      fetch = FetchType.LAZY)
  @BatchSize(size = 50)
  private List<SalesOrderItem> items = new ArrayList<>();

  protected SalesOrder() {}

  public SalesOrder(
      String customerName,
      LocalDate createdAt,
      BigDecimal subtotal,
      BigDecimal iva,
      BigDecimal total) {
    this.customerName = customerName;
    this.createdAt = createdAt;
    this.subtotal = subtotal;
    this.iva = iva;
    this.total = total;
  }

  public void addItem(SalesOrderItem item) {
    item.setOrder(this);
    this.items.add(item);
  }

  public void assignIdempotencyKey(String createdBy, String idempotencyKey) {
    this.createdBy = createdBy;
    this.idempotencyKey = idempotencyKey;
  }

  public boolean isCancelled() {
    return cancelledAt != null;
  }

  public void cancel(LocalDate cancellationDate) {
    this.cancelledAt = cancellationDate;
  }

  public Long getId() {
    return id;
  }

  public Long getVersion() {
    return version;
  }

  public String getCustomerName() {
    return customerName;
  }

  public LocalDate getCreatedAt() {
    return createdAt;
  }

  public LocalDate getCancelledAt() {
    return cancelledAt;
  }

  public BigDecimal getSubtotal() {
    return subtotal;
  }

  public BigDecimal getIva() {
    return iva;
  }

  public BigDecimal getTotal() {
    return total;
  }

  public List<SalesOrderItem> getItems() {
    return Collections.unmodifiableList(items);
  }
}
