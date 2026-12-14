package com.example.salesorders.order;

import com.example.salesorders.common.BusinessRuleException;
import com.example.salesorders.common.InvalidRequestException;
import com.example.salesorders.common.PageResponse;
import com.example.salesorders.common.ResourceNotFoundException;
import com.example.salesorders.item.Item;
import com.example.salesorders.item.ItemService;
import com.example.salesorders.order.dto.CreateOrderItemRequest;
import com.example.salesorders.order.dto.CreateOrderRequest;
import com.example.salesorders.order.dto.OrderResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesOrderService {

  private static final Logger log = LoggerFactory.getLogger(SalesOrderService.class);
  private static final BigDecimal MAX_MONETARY_AMOUNT = new BigDecimal("9999999999.99");
  private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 255;

  private final SalesOrderRepository salesOrderRepository;
  private final ItemService itemService;
  private final Clock clock;
  private final BigDecimal taxRate;

  public SalesOrderService(
      SalesOrderRepository salesOrderRepository,
      ItemService itemService,
      Clock clock,
      @Value("${app.tax-rate:0.16}") BigDecimal taxRate) {
    this.salesOrderRepository = salesOrderRepository;
    this.itemService = itemService;
    this.clock = clock;
    this.taxRate = taxRate;
  }

  @Transactional
  public OrderResponse create(CreateOrderRequest request, String ownerId, String idempotencyKey) {
    if (idempotencyKey != null) {
      validateIdempotencyKey(idempotencyKey);
      Optional<SalesOrder> previous =
          salesOrderRepository.findByCreatedByAndIdempotencyKey(ownerId, idempotencyKey);
      if (previous.isPresent()) {
        log.atInfo()
            .addKeyValue("orderId", previous.get().getId())
            .log("Order creation replayed for an existing idempotency key");
        return OrderResponse.from(previous.get());
      }
    }

    Set<Long> catalogIds =
        request.items().stream()
            .map(CreateOrderItemRequest::itemId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    Map<Long, Item> catalogItemsById = itemService.findAllByIds(catalogIds);

    List<SalesOrderItem> orderItems = new ArrayList<>();
    BigDecimal subtotal = BigDecimal.ZERO;

    for (CreateOrderItemRequest itemReq : request.items()) {
      SalesOrderItem orderItem = resolveOrderItem(itemReq, catalogItemsById);
      orderItems.add(orderItem);
      BigDecimal lineTotal =
          orderItem.getUnitPrice().multiply(BigDecimal.valueOf(orderItem.getQuantity()));
      subtotal = subtotal.add(lineTotal);
    }

    subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
    BigDecimal iva = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
    BigDecimal total = subtotal.add(iva).setScale(2, RoundingMode.HALF_UP);

    if (total.compareTo(MAX_MONETARY_AMOUNT) > 0) {
      throw new InvalidRequestException(
          "Order total exceeds the maximum allowed amount of " + MAX_MONETARY_AMOUNT);
    }

    SalesOrder order =
        new SalesOrder(request.customerName().trim(), LocalDate.now(clock), subtotal, iva, total);
    orderItems.forEach(order::addItem);
    if (idempotencyKey != null) {
      order.assignIdempotencyKey(ownerId, idempotencyKey);
    }

    SalesOrder saved = salesOrderRepository.save(order);
    // Do not log customerName (PII), raw request bodies, or tokens.
    // Fields go out via SLF4J key-value pairs so Datadog/Splunk can index and filter them
    // when LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash is enabled.
    log.atInfo()
        .addKeyValue("orderId", saved.getId())
        .addKeyValue("itemCount", saved.getItems().size())
        .addKeyValue("total", saved.getTotal())
        .log("Order created");
    return OrderResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResponse<OrderResponse> findAll(
      LocalDate createdFrom,
      LocalDate createdTo,
      LocalDate cancelledFrom,
      LocalDate cancelledTo,
      Pageable pageable) {
    validateDateRange("createdFrom", createdFrom, "createdTo", createdTo);
    validateDateRange("cancelledFrom", cancelledFrom, "cancelledTo", cancelledTo);

    var spec =
        SalesOrderSpecifications.withDateFilters(
            createdFrom, createdTo, cancelledFrom, cancelledTo);
    return PageResponse.from(salesOrderRepository.findAll(spec, pageable).map(OrderResponse::from));
  }

  @Transactional(readOnly = true)
  public OrderResponse findById(Long id) {
    return OrderResponse.from(getEntityOrThrow(id));
  }

  @Transactional
  public OrderResponse cancel(Long id) {
    SalesOrder order = getEntityOrThrow(id);
    if (order.isCancelled()) {
      log.atWarn()
          .addKeyValue("orderId", id)
          .log("Cancellation rejected: order is already cancelled");
      throw new BusinessRuleException("Order " + id + " is already cancelled");
    }
    order.cancel(LocalDate.now(clock));
    SalesOrder saved = salesOrderRepository.save(order);
    log.atInfo().addKeyValue("orderId", saved.getId()).log("Order cancelled");
    return OrderResponse.from(saved);
  }

  private SalesOrderItem resolveOrderItem(
      CreateOrderItemRequest itemReq, Map<Long, Item> catalogItemsById) {
    if (itemReq.itemId() != null) {
      if (itemReq.price() != null) {
        log.atWarn()
            .addKeyValue("itemId", itemReq.itemId())
            .log("Rejected client-supplied price for catalog item");
        throw new InvalidRequestException(
            "Overriding the price of a catalog item is not allowed; "
                + "send only 'itemId' or provide a manual item with 'name' and 'price'");
      }
      Item catalogItem = catalogItemsById.get(itemReq.itemId());
      if (catalogItem == null) {
        throw new ResourceNotFoundException("Item not found with id: " + itemReq.itemId());
      }
      return new SalesOrderItem(
          catalogItem.getId(), catalogItem.getName(), catalogItem.getPrice(), itemReq.quantity());
    }

    if (itemReq.name() == null || itemReq.name().isBlank() || itemReq.price() == null) {
      throw new InvalidRequestException(
          "Each item must include either a catalog 'itemId' or both 'name' and 'price'");
    }
    return new SalesOrderItem(
        null,
        itemReq.name().trim(),
        itemReq.price().setScale(2, RoundingMode.HALF_UP),
        itemReq.quantity());
  }

  private void validateIdempotencyKey(String idempotencyKey) {
    if (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
      throw new InvalidRequestException(
          "Idempotency-Key must be non-blank and at most "
              + MAX_IDEMPOTENCY_KEY_LENGTH
              + " characters");
    }
  }

  private void validateDateRange(String fromName, LocalDate from, String toName, LocalDate to) {
    if (from != null && to != null && from.isAfter(to)) {
      throw new InvalidRequestException(
          "Parameter '" + fromName + "' cannot be after '" + toName + "'");
    }
  }

  private SalesOrder getEntityOrThrow(Long id) {
    return salesOrderRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
  }
}
