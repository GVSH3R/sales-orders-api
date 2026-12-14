package com.example.salesorders.order;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SalesOrderRepository
    extends JpaRepository<SalesOrder, Long>, JpaSpecificationExecutor<SalesOrder> {

  Optional<SalesOrder> findByCreatedByAndIdempotencyKey(String createdBy, String idempotencyKey);
}
