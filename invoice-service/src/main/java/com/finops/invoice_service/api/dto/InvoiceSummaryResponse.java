package com.finops.invoice_service.api.dto;

import com.finops.invoice_service.domain.Invoice;
import com.finops.invoice_service.domain.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One row in the invoice search result. */
public record InvoiceSummaryResponse(
        Long id,
        String invoiceNumber,
        String vendorName,
        InvoiceStatus status,
        BigDecimal totalAmount,
        LocalDate dueDate,
        int lineItemCount
) {
    /**
     * Naive version, see PERF-REPORT: getVendor().getName() and getLineItems().size()
     * each trigger a lazy-load SELECT per invoice (N+1) when the invoice was loaded without joins.
     */
    public static InvoiceSummaryResponse from(Invoice invoice) {
        return new InvoiceSummaryResponse(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                invoice.getVendor().getName(),
                invoice.getStatus(),
                invoice.getTotalAmount(),
                invoice.getDueDate(),
                invoice.getLineItems().size()
        );
    }
}
