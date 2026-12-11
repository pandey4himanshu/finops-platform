package com.finops.invoice_service.api.dto;

import com.finops.invoice_service.domain.Invoice;
import com.finops.invoice_service.domain.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Reads invoice.vendor and invoice.lineItems (both LAZY). Call {@link #from(Invoice)}
 * inside a transaction, on an invoice loaded with InvoiceRepository.findWithDetailsById,
 * otherwise you get LazyInitializationException (open-in-view is off).
 */
public record InvoiceResponse(
        Long id,
        String invoiceNumber,
        Long vendorId,
        String vendorName,
        InvoiceStatus status,
        String currency,
        BigDecimal totalAmount,
        LocalDate issueDate,
        LocalDate dueDate,
        List<LineItemResponse> lineItems
) {
    public static InvoiceResponse from(Invoice invoice) {
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                invoice.getVendor().getId(),
                invoice.getVendor().getName(),
                invoice.getStatus(),
                invoice.getCurrency(),
                invoice.getTotalAmount(),
                invoice.getIssueDate(),
                invoice.getDueDate(),
                invoice.getLineItems().stream().map(LineItemResponse::from).toList()
        );
    }
}
