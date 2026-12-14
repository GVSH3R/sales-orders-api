package com.example.salesorders.item;

import com.example.salesorders.common.PageResponse;
import com.example.salesorders.item.dto.CreateItemRequest;
import com.example.salesorders.item.dto.ItemResponse;
import com.example.salesorders.item.dto.UpdateItemRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/items")
public class ItemController {

  private final ItemService itemService;

  public ItemController(ItemService itemService) {
    this.itemService = itemService;
  }

  @GetMapping
  @PreAuthorize("hasAuthority('SCOPE_items.read')")
  public PageResponse<ItemResponse> listItems(
      @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
    return itemService.findAll(pageable);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAuthority('SCOPE_items.read')")
  public ItemResponse getItem(@PathVariable Long id) {
    return itemService.findById(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @PreAuthorize("hasAuthority('SCOPE_items.write')")
  public ItemResponse createItem(@Valid @RequestBody CreateItemRequest request) {
    return itemService.create(request);
  }

  @PatchMapping("/{id}")
  @PreAuthorize("hasAuthority('SCOPE_items.write')")
  public ItemResponse updateItem(
      @PathVariable Long id, @Valid @RequestBody UpdateItemRequest request) {
    return itemService.update(id, request);
  }
}
