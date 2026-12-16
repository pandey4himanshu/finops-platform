package com.finops.invoice_service.service;

import com.finops.invoice_service.api.dto.CreateInvoiceRequest;
import com.finops.invoice_service.api.dto.InvoiceResponse;
import com.finops.invoice_service.api.dto.LineItemRequest;
import com.finops.invoice_service.domain.*;
import com.finops.invoice_service.repository.InvoiceRepository;
import com.finops.invoice_service.repository.VendorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock InvoiceRepository invoiceRepository;
    @Mock VendorRepository vendorRepository;
    @InjectMocks InvoiceService invoiceService;

    private final Vendor vendor = new Vendor("Acme", "a@acme.in", "GST1");

    private CreateInvoiceRequest request() {
        return new CreateInvoiceRequest("INV-1", 1L, "INR",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                List.of(new LineItemRequest("Hosting", 2, new BigDecimal("100.00"))));
    }

    @Test
    void createsInvoiceWithComputedTotal() {
        when(vendorRepository.findById(1L)).thenReturn(Optional.of(vendor));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(call -> call.getArgument(0));

        InvoiceResponse response = invoiceService.create(request());

        ArgumentCaptor<Invoice> captor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(captor.capture());
        assertEquals(0, new BigDecimal("200.00").compareTo(captor.getValue().getTotalAmount()));
        assertEquals(InvoiceStatus.DRAFT, captor.getValue().getStatus());
        assertNotNull(response);
    }

    @Test
    void throwsNotFoundWhenVendorMissing() {
        when(vendorRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> invoiceService.create(request()));
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void cannotApproveDraftInvoice() {
        Invoice draft = new Invoice("INV-1", vendor, "INR",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        when(invoiceRepository.findWithDetailsById(5L)).thenReturn(Optional.of(draft));

        assertThrows(InvalidStateTransitionException.class, () -> invoiceService.approve(5L));
    }
}