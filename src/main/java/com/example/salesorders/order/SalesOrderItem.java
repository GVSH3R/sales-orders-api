package com.example.salesorders.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "sales_order_items")
public class SalesOrderItem {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "order_id", nullable = false)
  private SalesOrder order;

  @Column(name = "item_id")
  private Long itemId;

  // Snapshot of the item name and price when the order was created. Later catalog changes
  // must not overwrite existing orders.
  @Column(name = "item_name", nullable = false, length = 200)
  private String itemName;

  @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
  private BigDecimal unitPrice;

  @Column(nullable = false)
  private Integer quantity;

  protected SalesOrderItem() {}

  public SalesOrderItem(Long itemId, String itemName, BigDecimal unitPrice, Integer quantity) {
    this.itemId = itemId;
    this.itemName = itemName;
    this.unitPrice = unitPrice;
    this.quantity = quantity;
  }

  void setOrder(SalesOrder order) {
    this.order = order;
  }

  public Long getId() {
    return id;
  }

  public Long getItemId() {
    return itemId;
  }

  public String getItemName() {
    return itemName;
  }

  public BigDecimal getUnitPrice() {
    return unitPrice;
  }

  public Integer getQuantity() {
    return quantity;
  }
}
