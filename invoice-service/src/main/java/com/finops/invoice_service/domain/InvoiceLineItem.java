package com.finops.invoice_service.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

@Entity
@Table(name = "invoice_line_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InvoiceLineItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal lineTotal;

//    public InvoiceLineItem(String description, int quantity, BigDecimal unitPrice) {
//        if (quantity <= 0) {
//            throw new IllegalArgumentException("Quantity must be greater than zero");
//        }
//        this.description = description;
//        this.quantity = quantity;
//        this.unitPrice = unitPrice;
//        this.lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
//    }

    public InvoiceLineItem(String description, int quantity, BigDecimal unitPrice) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        Objects.requireNonNull(unitPrice, "unitPrice is required");
        if (unitPrice.signum() < 0) {
            throw new IllegalArgumentException("unitPrice cannot be negative");
        }
        this.description = Objects.requireNonNull(description, "description is required");
        this.quantity = quantity;
        this.unitPrice = unitPrice.setScale(4, RoundingMode.HALF_UP);
        this.lineTotal = this.unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(4, RoundingMode.HALF_UP);
    }

    void setInvoice(Invoice invoice) {
        this.invoice = invoice;
    }
}