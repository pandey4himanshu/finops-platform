package com.finops.invoice_service.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InvoiceStatusTest {

    @ParameterizedTest
    @CsvSource({"DRAFT,SUBMITTED", "SUBMITTED,APPROVED", "SUBMITTED,REJECTED", "APPROVED,PAID"})
    void allowsValidTransitions(InvoiceStatus from, InvoiceStatus to) {
        assertTrue(from.canTransitionTo(to));
    }

    @ParameterizedTest
    @CsvSource({"DRAFT,APPROVED", "DRAFT,PAID", "SUBMITTED,PAID", "APPROVED,REJECTED",
            "PAID,DRAFT", "REJECTED,SUBMITTED"})
    void rejectsInvalidTransitions(InvoiceStatus from, InvoiceStatus to) {
        assertFalse(from.canTransitionTo(to));
    }
}