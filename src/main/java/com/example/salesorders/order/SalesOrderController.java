package com.example.salesorders.order;

import com.example.salesorders.common.PageResponse;
import com.example.salesorders.order.dto.CreateOrderRequest;
import com.example.salesorders.order.dto.OrderResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class SalesOrderController {

  static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

  private final SalesOrderService salesOrderService;

  public SalesOrderController(SalesOrderService salesOrderService) {
    this.salesOrderService = salesOrderService;
  }

  // Retries with the same key return the order created the first time instead of a duplicate.
  @PostMapping
  @PreAuthorize("hasAuthority('SCOPE_orders.write')")
  public ResponseEntity<OrderResponse> createOrder(
      @Valid @RequestBody CreateOrderRequest request,
      @AuthenticationPrincipal Jwt jwt,
      @RequestHeader(value = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey) {
    OrderResponse response = salesOrderService.create(request, jwt.getSubject(), idempotencyKey);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @GetMapping
  @PreAuthorize("hasAuthority('SCOPE_orders.read')")
  public PageResponse<OrderResponse> listOrders(
      @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") LocalDate createdFrom,
      @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") LocalDate createdTo,
      @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy")
          LocalDate cancelledFrom,
      @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") LocalDate cancelledTo,
      @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
    return salesOrderService.findAll(createdFrom, createdTo, cancelledFrom, cancelledTo, pageable);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAuthority('SCOPE_orders.read')")
  public OrderResponse getOrder(@PathVariable Long id) {
    return salesOrderService.findById(id);
  }

  @PostMapping("/{id}/cancel")
  @PreAuthorize("hasAuthority('SCOPE_orders.cancel')")
  public OrderResponse cancelOrder(@PathVariable Long id) {
    return salesOrderService.cancel(id);
  }
}
