package com.finops.invoice_service.service;

import com.finops.invoice_service.api.dto.CreateInvoiceRequest;
import com.finops.invoice_service.api.dto.InvoiceResponse;
import com.finops.invoice_service.domain.Invoice;
import com.finops.invoice_service.domain.InvoiceLineItem;
import com.finops.invoice_service.domain.Vendor;
import com.finops.invoice_service.repository.InvoiceRepository;
import com.finops.invoice_service.repository.VendorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final VendorRepository vendorRepository;

    @Transactional
    public InvoiceResponse create(CreateInvoiceRequest request) {
        Vendor vendor = vendorRepository.findById(request.vendorId())
                .orElseThrow(() -> new NotFoundException("Vendor " + request.vendorId() + " not found"));

        Invoice invoice = new Invoice(request.invoiceNumber(), vendor, request.currency(),
                request.issueDate(), request.dueDate());

        request.lineItems().forEach(li ->
                invoice.addLineItem(new InvoiceLineItem(li.description(), li.quantity(), li.unitPrice())));

        return InvoiceResponse.from(invoiceRepository.save(invoice));
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(Long id) {
        return InvoiceResponse.from(findWithDetails(id));
    }

    @Transactional
    public InvoiceResponse submit(Long id)  { return change(id, Invoice::submit); }

    @Transactional
    public InvoiceResponse approve(Long id) { return change(id, Invoice::approve); }

    @Transactional
    public InvoiceResponse reject(Long id)  { return change(id, Invoice::reject); }

    @Transactional
    public InvoiceResponse pay(Long id)     { return change(id, Invoice::markPaid); }

    private InvoiceResponse change(Long id, Consumer<Invoice> action) {
        Invoice invoice = findWithDetails(id);
        action.accept(invoice);
        return InvoiceResponse.from(invoice);
    }

    private Invoice findWithDetails(Long id) {
        return invoiceRepository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Invoice " + id + " not found"));
    }
}