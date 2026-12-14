package com.example.salesorders.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.salesorders.common.BusinessRuleException;
import com.example.salesorders.common.InvalidRequestException;
import com.example.salesorders.common.ResourceNotFoundException;
import com.example.salesorders.item.Item;
import com.example.salesorders.item.ItemService;
import com.example.salesorders.order.dto.CreateOrderItemRequest;
import com.example.salesorders.order.dto.CreateOrderRequest;
import com.example.salesorders.order.dto.OrderResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SalesOrderServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-12-12T18:00:00Z"), ZoneOffset.UTC);

  @Mock private SalesOrderRepository salesOrderRepository;
  @Mock private ItemService itemService;

  private SalesOrderService service;

  @BeforeEach
  void setUp() {
    service =
        new SalesOrderService(
            salesOrderRepository, itemService, FIXED_CLOCK, new BigDecimal("0.16"));
  }

  @Test
  void shouldBatchLoadCatalogItemsAndComputeIvaWithHalfUpRounding() {
    Item item1 = new Item("Cable USB-C", new BigDecimal("19.99"), LocalDate.of(2026, 1, 1));
    ReflectionTestUtils.setField(item1, "id", 1L);
    Item item2 = new Item("Adaptador", new BigDecimal("33.35"), LocalDate.of(2026, 1, 1));
    ReflectionTestUtils.setField(item2, "id", 2L);

    when(itemService.findAllByIds(Set.of(1L, 2L))).thenReturn(Map.of(1L, item1, 2L, item2));
    when(salesOrderRepository.save(any(SalesOrder.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    CreateOrderRequest request =
        new CreateOrderRequest(
            "  Ana Lopez  ",
            List.of(
                new CreateOrderItemRequest(1L, null, null, 3),
                new CreateOrderItemRequest(2L, null, null, 1)));

    OrderResponse response = service.create(request, "test-user", null);

    // 19.99 * 3 = 59.97; + 33.35 = 93.32; IVA = 93.32 * 0.16 = 14.9312 -> 14.93; Total = 108.25
    assertThat(response.customerName()).isEqualTo("Ana Lopez");
    assertThat(response.createdAt()).isEqualTo(LocalDate.of(2026, 12, 12));
    assertThat(response.subtotal()).isEqualByComparingTo("93.32");
    assertThat(response.iva()).isEqualByComparingTo("14.93");
    assertThat(response.total()).isEqualByComparingTo("108.25");
    assertThat(response.items()).hasSize(2);
    verify(itemService).findAllByIds(Set.of(1L, 2L));
  }

  @Test
  void shouldReturnExistingOrderWhenIdempotencyKeyIsReusedWithoutCreatingAnother() {
    SalesOrder existing =
        new SalesOrder(
            "Ana Lopez",
            LocalDate.of(2026, 12, 12),
            new BigDecimal("50.00"),
            new BigDecimal("8.00"),
            new BigDecimal("58.00"));
    when(salesOrderRepository.findByCreatedByAndIdempotencyKey("test-user", "retry-key-1"))
        .thenReturn(Optional.of(existing));

    CreateOrderRequest request =
        new CreateOrderRequest(
            "Ana Lopez",
            List.of(new CreateOrderItemRequest(null, "Cable", new BigDecimal("50"), 1)));

    OrderResponse response = service.create(request, "test-user", "retry-key-1");

    assertThat(response.total()).isEqualByComparingTo("58.00");
    verify(salesOrderRepository, never()).save(any(SalesOrder.class));
  }

  @Test
  void shouldRejectBlankIdempotencyKey() {
    CreateOrderRequest request =
        new CreateOrderRequest(
            "Ana Lopez",
            List.of(new CreateOrderItemRequest(null, "Cable", new BigDecimal("50"), 1)));

    assertThatThrownBy(() -> service.create(request, "test-user", "   "))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("Idempotency-Key");
  }

  @Test
  void shouldRejectPriceOverrideOnCatalogItem() {
    CreateOrderRequest request =
        new CreateOrderRequest(
            "Cliente Malicioso",
            List.of(new CreateOrderItemRequest(1L, null, new BigDecimal("0.01"), 5)));

    assertThatThrownBy(() -> service.create(request, "test-user", null))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("Overriding the price");
  }

  @Test
  void shouldThrowNotFoundWhenCatalogItemDoesNotExist() {
    when(itemService.findAllByIds(Set.of(99L))).thenReturn(Map.of());

    CreateOrderRequest request =
        new CreateOrderRequest(
            "Ana Lopez", List.of(new CreateOrderItemRequest(99L, null, null, 1)));

    assertThatThrownBy(() -> service.create(request, "test-user", null))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining("99");
  }

  @Test
  void shouldRejectManualItemMissingNameOrPrice() {
    CreateOrderRequest request =
        new CreateOrderRequest(
            "Ana Lopez", List.of(new CreateOrderItemRequest(null, "   ", new BigDecimal("50"), 1)));

    assertThatThrownBy(() -> service.create(request, "test-user", null))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("itemId");
  }

  @Test
  void shouldRejectOrderExceedingMonetaryColumnLimit() {
    CreateOrderRequest request =
        new CreateOrderRequest(
            "Gran Cliente",
            List.of(
                new CreateOrderItemRequest(null, "Servidor", new BigDecimal("9999999999.00"), 2)));

    assertThatThrownBy(() -> service.create(request, "test-user", null))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("maximum allowed amount");
  }

  @Test
  void shouldRejectInvertedDateRanges() {
    assertThatThrownBy(
            () ->
                service.findAll(
                    LocalDate.of(2026, 12, 31),
                    LocalDate.of(2026, 1, 1),
                    null,
                    null,
                    PageRequest.of(0, 20)))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("createdFrom");

    assertThatThrownBy(
            () ->
                service.findAll(
                    null,
                    null,
                    LocalDate.of(2026, 12, 31),
                    LocalDate.of(2026, 1, 1),
                    PageRequest.of(0, 20)))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessageContaining("cancelledFrom");
  }

  @Test
  void shouldCancelOrderUsingInjectedClockAndRejectDoubleCancel() {
    SalesOrder order =
        new SalesOrder(
            "Maria Gomez",
            LocalDate.of(2026, 12, 10),
            new BigDecimal("100.00"),
            new BigDecimal("16.00"),
            new BigDecimal("116.00"));
    when(salesOrderRepository.findById(5L)).thenReturn(Optional.of(order));
    when(salesOrderRepository.save(order)).thenReturn(order);

    OrderResponse cancelled = service.cancel(5L);
    assertThat(cancelled.cancelledAt()).isEqualTo(LocalDate.of(2026, 12, 12));

    assertThatThrownBy(() -> service.cancel(5L))
        .isInstanceOf(BusinessRuleException.class)
        .hasMessageContaining("already cancelled");
  }
}
