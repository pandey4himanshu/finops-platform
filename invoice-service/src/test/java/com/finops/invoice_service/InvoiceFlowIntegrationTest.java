package com.finops.invoice_service;

import com.finops.invoice_service.domain.Vendor;
import com.finops.invoice_service.repository.VendorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class InvoiceFlowIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired VendorRepository vendorRepository;

    @Test
    void invoiceGoesThroughFullLifecycle() throws Exception {
        Long vendorId = vendorRepository.save(new Vendor("Acme", "a@acme.in", "GST-IT-1")).getId();

        String body = """
            {"invoiceNumber":"INV-IT-1","vendorId":%d,"currency":"INR",
             "issueDate":"2026-12-01","dueDate":"2026-12-31",
             "lineItems":[{"description":"Hosting","quantity":2,"unitPrice":1500.50}]}
            """.formatted(vendorId);

        String location = mockMvc.perform(post("/api/v1/invoices")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.totalAmount").value(3001.0))
                .andReturn().getResponse().getHeader("Location");

        String id = location.substring(location.lastIndexOf('/') + 1);

        mockMvc.perform(post("/api/v1/invoices/" + id + "/submit"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        mockMvc.perform(post("/api/v1/invoices/" + id + "/approve"))
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mockMvc.perform(post("/api/v1/invoices/" + id + "/pay"))
                .andExpect(jsonPath("$.status").value("PAID"));

        mockMvc.perform(post("/api/v1/invoices/" + id + "/approve"))
                .andExpect(status().isConflict());
    }
}