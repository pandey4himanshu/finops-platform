package com.finops.invoice_service.api;

import com.finops.invoice_service.api.dto.CreateInvoiceRequest;
import com.finops.invoice_service.api.dto.InvoiceResponse;
import com.finops.invoice_service.api.dto.InvoiceSummaryResponse;
import com.finops.invoice_service.domain.InvoiceStatus;
import com.finops.invoice_service.service.InvoiceSearchService;
import com.finops.invoice_service.service.InvoiceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final InvoiceSearchService invoiceSearchService;

    public InvoiceController(InvoiceService invoiceService, InvoiceSearchService invoiceSearchService) {
        this.invoiceService = invoiceService;
        this.invoiceSearchService = invoiceSearchService;
    }

    /** Search with optional filters, sorted by dueDate ascending. Naive version, see PERF-REPORT. */
    @GetMapping
    public Page<InvoiceSummaryResponse> search(
            @RequestParam(required = false) Long vendorId,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueTo,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size) {
        return invoiceSearchService.search(vendorId, status, dueFrom, dueTo, page, size);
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
