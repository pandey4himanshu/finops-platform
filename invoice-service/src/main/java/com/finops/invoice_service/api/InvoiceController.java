package com.finops.invoice_service.api;

import com.finops.invoice_service.api.dto.CreateInvoiceRequest;
import com.finops.invoice_service.api.dto.InvoiceResponse;
import com.finops.invoice_service.service.InvoiceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @PostMapping
    public ResponseEntity<InvoiceResponse> create(@Valid @RequestBody CreateInvoiceRequest request) {
        InvoiceResponse created = invoiceService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public InvoiceResponse get(@PathVariable Long id) {
        return invoiceService.get(id);
    }

    // State transitions are actions, not field updates, so they are POSTs to sub-resources.
    @PostMapping("/{id}/submit")
    public InvoiceResponse submit(@PathVariable Long id) {
        return invoiceService.submit(id);
    }

    @PostMapping("/{id}/approve")
    public InvoiceResponse approve(@PathVariable Long id) {
        return invoiceService.approve(id);
    }

    @PostMapping("/{id}/reject")
    public InvoiceResponse reject(@PathVariable Long id) {
        return invoiceService.reject(id);
    }

    @PostMapping("/{id}/pay")
    public InvoiceResponse pay(@PathVariable Long id) {
        return invoiceService.pay(id);
    }
}
