package com.example.salesorders.item.dto;

import com.example.salesorders.item.Item;
import java.math.BigDecimal;

public record ItemResponse(Long id, String name, BigDecimal price) {
  public static ItemResponse from(Item item) {
    return new ItemResponse(item.getId(), item.getName(), item.getPrice());
  }
}
