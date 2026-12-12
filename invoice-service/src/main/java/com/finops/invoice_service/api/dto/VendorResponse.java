package com.finops.invoice_service.api.dto;

import com.finops.invoice_service.domain.Vendor;

import java.time.Instant;

public record VendorResponse(
        Long id,
        String name,
        String email,
        String taxId,
        Instant createdAt
) {
    public static VendorResponse from(Vendor vendor) {
        return new VendorResponse(
                vendor.getId(),
                vendor.getName(),
                vendor.getEmail(),
                vendor.getTaxId(),
                vendor.getCreatedAt()
        );
    }
}
