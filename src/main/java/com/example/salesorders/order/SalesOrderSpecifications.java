package com.example.salesorders.order;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class SalesOrderSpecifications {

  private SalesOrderSpecifications() {}

  public static Specification<SalesOrder> withDateFilters(
      LocalDate createdFrom, LocalDate createdTo, LocalDate cancelledFrom, LocalDate cancelledTo) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();

      if (createdFrom != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), createdFrom));
      }
      if (createdTo != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), createdTo));
      }
      if (cancelledFrom != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("cancelledAt"), cancelledFrom));
      }
      if (cancelledTo != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("cancelledAt"), cancelledTo));
      }

      return cb.and(predicates.toArray(Predicate[]::new));
    };
  }
}
