package com.finops.invoice_service.repository;

import com.finops.invoice_service.domain.Invoice;
import com.finops.invoice_service.domain.InvoiceStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Optional search filters for invoices, combined with AND.
 * Naive version, see PERF-REPORT: plain WHERE predicates, no fetch joins.
 */
public final class InvoiceSpecifications {

    private InvoiceSpecifications() {
    }

    /** Builds the AND of all non-null filters; no filters = all invoices. */
    public static Specification<Invoice> matching(Long vendorId, InvoiceStatus status,
                                                  LocalDate dueFrom, LocalDate dueTo) {
        List<Specification<Invoice>> filters = new ArrayList<>();
        if (vendorId != null) filters.add(hasVendor(vendorId));
        if (status != null)   filters.add(hasStatus(status));
        if (dueFrom != null)  filters.add(dueOnOrAfter(dueFrom));
        if (dueTo != null)    filters.add(dueOnOrBefore(dueTo));
        return Specification.allOf(filters);
    }

    public static Specification<Invoice> hasVendor(Long vendorId) {
        // vendor.id is the FK column itself, so Hibernate compares invoice.vendor_id without a join
        return (root, query, cb) -> cb.equal(root.get("vendor").get("id"), vendorId);
    }

    public static Specification<Invoice> hasStatus(InvoiceStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Invoice> dueOnOrAfter(LocalDate from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("dueDate"), from);
    }

    public static Specification<Invoice> dueOnOrBefore(LocalDate to) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("dueDate"), to);
    }
}
