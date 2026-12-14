package com.example.salesorders.item;

import com.example.salesorders.common.InvalidRequestException;
import com.example.salesorders.common.PageResponse;
import com.example.salesorders.common.ResourceNotFoundException;
import com.example.salesorders.item.dto.CreateItemRequest;
import com.example.salesorders.item.dto.ItemResponse;
import com.example.salesorders.item.dto.UpdateItemRequest;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ItemService {

  private static final Logger log = LoggerFactory.getLogger(ItemService.class);

  private final ItemRepository itemRepository;
  private final Clock clock;

  public ItemService(ItemRepository itemRepository, Clock clock) {
    this.itemRepository = itemRepository;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public PageResponse<ItemResponse> findAll(Pageable pageable) {
    return PageResponse.from(itemRepository.findAll(pageable).map(ItemResponse::from));
  }

  @Transactional(readOnly = true)
  public ItemResponse findById(Long id) {
    return ItemResponse.from(getEntityOrThrow(id));
  }

  @Transactional
  public ItemResponse create(CreateItemRequest request) {
    Item item =
        new Item(
            request.name().trim(),
            request.price().setScale(2, RoundingMode.HALF_UP),
            LocalDate.now(clock));
    Item saved = itemRepository.save(item);
    log.atInfo()
        .addKeyValue("itemId", saved.getId())
        .addKeyValue("price", saved.getPrice())
        .log("Item created");
    return ItemResponse.from(saved);
  }

  @Transactional
  public ItemResponse update(Long id, UpdateItemRequest request) {
    if (request.name() == null && request.price() == null) {
      throw new InvalidRequestException("Send at least 'name' or 'price' to update");
    }
    String trimmedName = request.name() != null ? request.name().trim() : null;
    if (trimmedName != null && trimmedName.isEmpty()) {
      throw new InvalidRequestException("Name cannot be empty");
    }
    Item item = getEntityOrThrow(id);
    item.update(
        trimmedName,
        request.price() != null ? request.price().setScale(2, RoundingMode.HALF_UP) : null,
        LocalDate.now(clock));
    Item saved = itemRepository.save(item);
    log.atInfo()
        .addKeyValue("itemId", saved.getId())
        .addKeyValue("price", saved.getPrice())
        .log("Item updated");
    return ItemResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public Item getEntityOrThrow(Long id) {
    return itemRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Item not found with id: " + id));
  }

  @Transactional(readOnly = true)
  public Map<Long, Item> findAllByIds(Collection<Long> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return itemRepository.findAllById(ids).stream()
        .collect(Collectors.toMap(Item::getId, Function.identity()));
  }
}
