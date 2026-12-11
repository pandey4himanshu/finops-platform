package com.finops.invoice_service.domain;

public class InvalidStateTransitionException extends RuntimeException {
    public InvalidStateTransitionException(InvoiceStatus from, InvoiceStatus to) {
        super("Cannot move invoice from " + from + " to " + to);
    }
}