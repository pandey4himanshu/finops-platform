package com.finops.invoice_service.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class InvoiceTest {

    private final Vendor vendor = new Vendor("Acme", "a@acme.in", "GST1");

    private Invoice draft() {
        return new Invoice("INV-1", vendor, "INR",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }


    private InvoiceLineItem item(int quantity, String unitPrice) {
        return new InvoiceLineItem("Hosting", quantity, new BigDecimal(unitPrice));
    }

    @Test
    void newInvoiceStartsAsDraftWithZeroTotal() {
        Invoice invoice = draft();

        assertEquals(InvoiceStatus.DRAFT, invoice.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(invoice.getTotalAmount()));
        assertTrue(invoice.getLineItems().isEmpty());
    }

    @Test
    void addLineItemRecalculatesTotal() {
        Invoice invoice = draft();

        invoice.addLineItem(item(2, "100.00"));   // 200.00
        assertEquals(0, new BigDecimal("200.00").compareTo(invoice.getTotalAmount()));

        invoice.addLineItem(item(3, "49.99"));    // 149.97
        assertEquals(0, new BigDecimal("349.97").compareTo(invoice.getTotalAmount()));
        assertEquals(2, invoice.getLineItems().size());
    }

    @Test
    void addLineItemLinksItemBackToInvoice() {
        Invoice invoice = draft();
        InvoiceLineItem item = item(1, "10.00");

        invoice.addLineItem(item);

        assertSame(invoice, item.getInvoice());
    }

    @Test
    void cannotAddLineItemAfterSubmit() {
        Invoice invoice = draft();
        invoice.addLineItem(item(1, "10.00"));
        invoice.submit();

        assertThrows(IllegalStateException.class, () -> invoice.addLineItem(item(1, "5.00")));
        assertEquals(1, invoice.getLineItems().size());
        assertEquals(0, new BigDecimal("10.00").compareTo(invoice.getTotalAmount()));
    }

    @Test
    void cannotSubmitWithoutLineItems() {
        Invoice invoice = draft();

        assertThrows(IllegalStateException.class, invoice::submit);
        assertEquals(InvoiceStatus.DRAFT, invoice.getStatus());
    }

    @Test
    void lineItemsCannotBeModifiedFromOutside() {
        Invoice invoice = draft();

        assertThrows(UnsupportedOperationException.class,
                () -> invoice.getLineItems().add(item(1, "1.00")));
    }

    @Test
    void happyPathDraftToPaid() {
        Invoice invoice = draft();
        invoice.addLineItem(item(2, "100.00"));

        invoice.submit();
        assertEquals(InvoiceStatus.SUBMITTED, invoice.getStatus());

        invoice.approve();
        assertEquals(InvoiceStatus.APPROVED, invoice.getStatus());

        invoice.markPaid();
        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
        assertEquals(0, new BigDecimal("200.00").compareTo(invoice.getTotalAmount()));
    }
}
