package com.finops.invoice_service.api;

import com.finops.invoice_service.api.dto.CreateInvoiceRequest;
import com.finops.invoice_service.api.dto.InvoiceResponse;
import com.finops.invoice_service.api.dto.LineItemResponse;
import com.finops.invoice_service.domain.InvalidStateTransitionException;
import com.finops.invoice_service.domain.InvoiceStatus;
import com.finops.invoice_service.service.InvoiceService;
import com.finops.invoice_service.service.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InvoiceController.class)
class InvoiceControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean InvoiceService invoiceService;

    private static final String VALID_BODY = """
            {
              "invoiceNumber": "INV-1",
              "vendorId": 1,
              "currency": "INR",
              "issueDate": "2026-12-01",
              "dueDate": "2026-12-31",
              "lineItems": [
                {"description": "Hosting", "quantity": 2, "unitPrice": "100.00"}
              ]
            }
            """;

    private InvoiceResponse response(long id, InvoiceStatus status) {
        return new InvoiceResponse(id, "INV-1", 1L, "Acme", status, "INR",
                new BigDecimal("200.0000"), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                List.of(new LineItemResponse(1L, "Hosting", 2,
                        new BigDecimal("100.0000"), new BigDecimal("200.0000"))));
    }

    @Test
    void createReturns201WithLocationHeader() throws Exception {
        when(invoiceService.create(any(CreateInvoiceRequest.class)))
                .thenReturn(response(42L, InvoiceStatus.DRAFT));

        mockMvc.perform(post("/api/v1/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/invoices/42"))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.lineItems.length()").value(1));

        verify(invoiceService).create(any(CreateInvoiceRequest.class));
    }

    @Test
    void createReturns400WithFieldErrorsForInvalidBody() throws Exception {
        String invalidBody = """
                {
                  "invoiceNumber": " ",
                  "vendorId": 1,
                  "currency": "inr",
                  "issueDate": "2026-12-01",
                  "dueDate": "2026-12-31",
                  "lineItems": []
                }
                """;

        mockMvc.perform(post("/api/v1/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors[*].field",
                        containsInAnyOrder("invoiceNumber", "currency", "lineItems")));

        verifyNoInteractions(invoiceService);
    }

    @Test
    void getReturns404WhenInvoiceNotFound() throws Exception {
        when(invoiceService.get(99L)).thenThrow(new NotFoundException("Invoice 99 not found"));

        mockMvc.perform(get("/api/v1/invoices/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Invoice 99 not found"));
    }

    @Test
    void approveReturns409OnInvalidStateTransition() throws Exception {
        when(invoiceService.approve(5L))
                .thenThrow(new InvalidStateTransitionException(InvoiceStatus.DRAFT, InvoiceStatus.APPROVED));

        mockMvc.perform(post("/api/v1/invoices/5/approve"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Cannot move invoice from DRAFT to APPROVED"));
    }
}
