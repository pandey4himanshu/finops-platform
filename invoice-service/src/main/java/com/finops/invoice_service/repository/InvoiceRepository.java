package com.finops.invoice_service.repository;

import com.finops.invoice_service.domain.Invoice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    /**
     * Loads the invoice together with its vendor and line items in a single query
     * (LEFT JOINs), so mapping to a response outside the query cannot trigger
     * lazy loading or N+1 selects.
     */
    @EntityGraph(attributePaths = {"vendor", "lineItems"})
    Optional<Invoice> findWithDetailsById(Long id);
}
