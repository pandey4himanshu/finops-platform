package com.finops.invoice_service.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateInvoiceRequest(
        @NotBlank @Size(max = 50) String invoiceNumber,
        @NotNull Long vendorId,
        @NotNull @Pattern(regexp = "[A-Z]{3}", message = "must be a 3-letter ISO 4217 code, e.g. EUR") String currency,
        @NotNull LocalDate issueDate,
        @NotNull LocalDate dueDate,
        @NotEmpty List<@Valid @NotNull LineItemRequest> lineItems
) {
}
