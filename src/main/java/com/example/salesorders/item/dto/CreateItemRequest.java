package com.example.salesorders.item.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateItemRequest(
    @NotBlank(message = "Item name is required") @Size(max = 200) String name,
    @NotNull(message = "Price is required")
        @DecimalMin(value = "0.00", message = "Price cannot be negative")
        @DecimalMax(value = "9999999999.99", message = "Price exceeds the allowed limit")
        @Digits(
            integer = 10,
            fraction = 2,
            message = "Price allows at most 10 integer digits and 2 decimals")
        BigDecimal price) {}
