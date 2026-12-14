package com.example.salesorders.order.dto;

import com.example.salesorders.order.SalesOrderItem;
import java.math.BigDecimal;

public record OrderItemResponse(Long itemId, String name, BigDecimal price, Integer quantity) {
  public static OrderItemResponse from(SalesOrderItem item) {
    return new OrderItemResponse(
        item.getItemId(), item.getItemName(), item.getUnitPrice(), item.getQuantity());
  }
}
