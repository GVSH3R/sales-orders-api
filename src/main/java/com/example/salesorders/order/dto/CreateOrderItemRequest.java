package com.example.salesorders.order.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateOrderItemRequest(
    Long itemId,
    @Size(max = 200) String name,
    @DecimalMin(value = "0.00", message = "Price cannot be negative")
        @DecimalMax(value = "9999999999.99", message = "Price exceeds the allowed limit")
        @Digits(
            integer = 10,
            fraction = 2,
            message = "Price allows at most 10 integer digits and 2 decimals")
        BigDecimal price,
    @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 100000, message = "Maximum quantity per line is 100000")
        Integer quantity) {}
