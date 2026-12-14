package com.example.salesorders.order.dto;

import com.example.salesorders.order.SalesOrder;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record OrderResponse(
    Long id,
    @JsonFormat(pattern = "dd/MM/yyyy") LocalDate createdAt,
    @JsonFormat(pattern = "dd/MM/yyyy") LocalDate cancelledAt,
    String customerName,
    List<OrderItemResponse> items,
    BigDecimal subtotal,
    BigDecimal iva,
    BigDecimal total) {
  public OrderResponse {
    items = items == null ? null : List.copyOf(items);
  }

  public static OrderResponse from(SalesOrder order) {
    List<OrderItemResponse> itemResponses =
        order.getItems().stream().map(OrderItemResponse::from).toList();
    return new OrderResponse(
        order.getId(),
        order.getCreatedAt(),
        order.getCancelledAt(),
        order.getCustomerName(),
        itemResponses,
        order.getSubtotal(),
        order.getIva(),
        order.getTotal());
  }
}
