package com.finops.invoice_service.service;

import com.finops.invoice_service.api.dto.InvoiceSummaryResponse;
import com.finops.invoice_service.domain.InvoiceStatus;
import com.finops.invoice_service.repository.InvoiceRepository;
import com.finops.invoice_service.repository.InvoiceSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Invoice search.
 * Naive version, see PERF-REPORT: Page (extra COUNT query), entity loading without joins,
 * and lazy vendor/lineItems access during mapping (N+1).
 */
@Service
public class InvoiceSearchService {

    // dueDate is not unique; id makes the order deterministic so rows don't jump between pages.
    private static final Sort BY_DUE_DATE = Sort.by(Sort.Order.asc("dueDate"), Sort.Order.asc("id"));

    private final InvoiceRepository invoiceRepository;

    public InvoiceSearchService(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    @Transactional(readOnly = true)
    public Page<InvoiceSummaryResponse> search(Long vendorId, InvoiceStatus status,
                                               LocalDate dueFrom, LocalDate dueTo,
                                               int page, int size) {
        return invoiceRepository
                .findAll(InvoiceSpecifications.matching(vendorId, status, dueFrom, dueTo),
                        PageRequest.of(page, size, BY_DUE_DATE))
                .map(InvoiceSummaryResponse::from);   // runs inside the transaction, so lazy loading works
    }
}
