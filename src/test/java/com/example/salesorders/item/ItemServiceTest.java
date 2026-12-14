package com.example.salesorders.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.salesorders.common.InvalidRequestException;
import com.example.salesorders.item.dto.CreateItemRequest;
import com.example.salesorders.item.dto.ItemResponse;
import com.example.salesorders.item.dto.UpdateItemRequest;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ItemServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-12-12T18:00:00Z"), ZoneOffset.UTC);

  @Mock private ItemRepository itemRepository;

  private ItemService service;

  @BeforeEach
  void setUp() {
    service = new ItemService(itemRepository, FIXED_CLOCK);
  }

  @Test
  void shouldCreateItemWithTrimmedNameAndScaledPrice() {
    when(itemRepository.save(any(Item.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ItemResponse created =
        service.create(new CreateItemRequest("  Mouse Pro  ", new BigDecimal("499.9")));

    ArgumentCaptor<Item> captor = ArgumentCaptor.forClass(Item.class);
    verify(itemRepository).save(captor.capture());

    assertThat(created.name()).isEqualTo("Mouse Pro");
    assertThat(created.price()).isEqualByComparingTo("499.90");
    assertThat(captor.getValue().getCreatedAt()).isEqualTo(LocalDate.of(2026, 12, 12));
    assertThat(captor.getValue().getUpdatedAt()).isEqualTo(LocalDate.of(2026, 12, 12));
  }

  @Test
  void shouldRejectEmptyOrWhitespaceUpdate() {
    assertThatThrownBy(() -> service.update(1L, new UpdateItemRequest(null, null)))
        .isInstanceOf(InvalidRequestException.class);

    assertThatThrownBy(() -> service.update(1L, new UpdateItemRequest("   ", null)))
        .isInstanceOf(InvalidRequestException.class);
  }

  @Test
  void shouldUpdateItemPriceUsingInjectedClock() {
    Item existing = new Item("Teclado", new BigDecimal("1000.00"), LocalDate.of(2026, 1, 10));
    when(itemRepository.findById(1L)).thenReturn(Optional.of(existing));
    when(itemRepository.save(existing)).thenReturn(existing);

    ItemResponse updated = service.update(1L, new UpdateItemRequest(null, new BigDecimal("850")));

    assertThat(updated.name()).isEqualTo("Teclado");
    assertThat(updated.price()).isEqualByComparingTo("850.00");
    assertThat(existing.getCreatedAt()).isEqualTo(LocalDate.of(2026, 1, 10));
    assertThat(existing.getUpdatedAt()).isEqualTo(LocalDate.of(2026, 12, 12));
  }
}
