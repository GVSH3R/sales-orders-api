package com.example.salesorders.item;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "items")
public class Item {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  // Concurrent price edits get 409 instead of silently overwriting each other.
  @Version
  @Column(nullable = false)
  private Long version;

  @Column(nullable = false, length = 200)
  private String name;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal price;

  @Column(name = "created_at", nullable = false)
  private LocalDate createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDate updatedAt;

  protected Item() {}

  public Item(String name, BigDecimal price, LocalDate today) {
    this.name = name;
    this.price = price;
    this.createdAt = today;
    this.updatedAt = today;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public BigDecimal getPrice() {
    return price;
  }

  public LocalDate getCreatedAt() {
    return createdAt;
  }

  public LocalDate getUpdatedAt() {
    return updatedAt;
  }

  public void update(String name, BigDecimal price, LocalDate today) {
    if (name != null) {
      this.name = name;
    }
    if (price != null) {
      this.price = price;
    }
    this.updatedAt = today;
  }
}
