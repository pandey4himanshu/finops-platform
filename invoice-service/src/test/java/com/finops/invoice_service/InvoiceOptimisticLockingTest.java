package com.finops.invoice_service;

import com.finops.invoice_service.api.dto.CreateInvoiceRequest;
import com.finops.invoice_service.api.dto.LineItemRequest;
import com.finops.invoice_service.domain.Invoice;
import com.finops.invoice_service.domain.Vendor;
import com.finops.invoice_service.repository.InvoiceRepository;
import com.finops.invoice_service.repository.VendorRepository;
import com.finops.invoice_service.service.InvoiceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class InvoiceOptimisticLockingTest {

    @Autowired InvoiceService invoiceService;
    @Autowired InvoiceRepository invoiceRepository;
    @Autowired VendorRepository vendorRepository;

    @Test
    void staleUpdateIsRejected() {
        Vendor vendor = vendorRepository.save(new Vendor("Lock Co", null, "GST-LOCK-1"));
        Long id = invoiceService.create(new CreateInvoiceRequest("INV-LOCK-1", vendor.getId(), "INR",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                List.of(new LineItemRequest("Item", 1, new BigDecimal("10.00"))))).id();
        invoiceService.submit(id);

        // User A opens the invoice (reads version N)
        Invoice staleCopy = invoiceRepository.findWithDetailsById(id).orElseThrow();

        // User B approves it first (version becomes N+1)
        invoiceService.approve(id);

        // User A rejects based on old data -> must be refused
        staleCopy.reject();
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> invoiceRepository.save(staleCopy));
    }
}