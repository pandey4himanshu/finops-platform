package com.finops.invoice_service.domain;

public enum InvoiceStatus {
    DRAFT, SUBMITTED, APPROVED, REJECTED, PAID;

    public boolean canTransitionTo(InvoiceStatus target) {
        return switch (this) {
            case DRAFT -> target == SUBMITTED;
            case SUBMITTED -> target == APPROVED || target == REJECTED;
            case APPROVED -> target == PAID;
            case REJECTED, PAID -> false;
        };
    }
}