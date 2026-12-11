package com.finops.invoice_service.api.dto;

import com.finops.invoice_service.domain.InvoiceLineItem;

import java.math.BigDecimal;

public record LineItemResponse(
        Long id,
        String description,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal
) {
    public static LineItemResponse from(InvoiceLineItem item) {
        return new LineItemResponse(
                item.getId(),
                item.getDescription(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getLineTotal()
        );
    }
}
