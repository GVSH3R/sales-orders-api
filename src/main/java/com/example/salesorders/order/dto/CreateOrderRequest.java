package com.example.salesorders.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateOrderRequest(
    @NotBlank(message = "Customer name is required") @Size(max = 200) String customerName,
    @NotEmpty(message = "Order must include at least one item")
        @Size(max = 100, message = "An order can include at most 100 items")
        List<@Valid CreateOrderItemRequest> items) {
  public CreateOrderRequest {
    items = items == null ? null : List.copyOf(items);
  }
}
