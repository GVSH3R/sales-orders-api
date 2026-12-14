package com.example.salesorders.item.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateItemRequest(
    @Size(min = 1, max = 200, message = "Name cannot be empty")
        @Pattern(regexp = ".*\\S.*", message = "Name cannot contain only spaces")
        String name,
    @DecimalMin(value = "0.00", message = "Price cannot be negative")
        @DecimalMax(value = "9999999999.99", message = "Price exceeds the allowed limit")
        @Digits(
            integer = 10,
            fraction = 2,
            message = "Price allows at most 10 integer digits and 2 decimals")
        BigDecimal price) {}
