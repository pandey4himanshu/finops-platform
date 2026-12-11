package com.finops.invoice_service.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.util.Collections;
import java.util.Currency;
import java.util.Objects;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "invoice", uniqueConstraints = @UniqueConstraint(name = "uk_invoice_vendor_number",
                                                columnNames = {"vendor_id", "invoice_number"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String invoiceNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Vendor vendor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvoiceStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount;

    @Column(nullable = false)
    private LocalDate issueDate;

    @Column(nullable = false)
    private LocalDate dueDate;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "invoice", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    private List<InvoiceLineItem> lineItems = new ArrayList<>();

//    public Invoice(String invoiceNumber, Vendor vendor, String currency,
//                   LocalDate issueDate, LocalDate dueDate) {
//        this.invoiceNumber = invoiceNumber;
//        this.vendor = vendor;
//        this.currency = currency;
//        this.issueDate = issueDate;
//        this.dueDate = dueDate;
//        this.status = InvoiceStatus.DRAFT;
//        this.totalAmount = BigDecimal.ZERO;
//    }

    public Invoice(String invoiceNumber, Vendor vendor, String currency,
                   LocalDate issueDate, LocalDate dueDate) {
        this.invoiceNumber = Objects.requireNonNull(invoiceNumber, "invoiceNumber is required");
        this.vendor = Objects.requireNonNull(vendor, "vendor is required");
        this.currency = Currency.getInstance(Objects.requireNonNull(currency, "currency is required")).getCurrencyCode();
        this.issueDate = Objects.requireNonNull(issueDate, "issueDate is required");
        this.dueDate = Objects.requireNonNull(dueDate, "dueDate is required");
        if (dueDate.isBefore(issueDate)) {
            throw new IllegalArgumentException("dueDate cannot be before issueDate");
        }
        this.status = InvoiceStatus.DRAFT;
        this.totalAmount = BigDecimal.ZERO;
    }

    public List<InvoiceLineItem> getLineItems() {
        return Collections.unmodifiableList(lineItems);
    }

    public void addLineItem(InvoiceLineItem item) {
        if (status != InvoiceStatus.DRAFT) {
            throw new IllegalStateException("Line items can only be added to a DRAFT invoice");
        }
        lineItems.add(item);
        item.setInvoice(this);
        totalAmount = totalAmount.add(item.getLineTotal());
    }

    public void submit() {
        if (lineItems.isEmpty()) {
            throw new IllegalStateException("Cannot submit an invoice without line items");
        }
        transitionTo(InvoiceStatus.SUBMITTED);
    }

    public void approve() { transitionTo(InvoiceStatus.APPROVED); }

    public void reject() { transitionTo(InvoiceStatus.REJECTED); }

    public void markPaid() { transitionTo(InvoiceStatus.PAID); }

    private void transitionTo(InvoiceStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStateTransitionException(status, target);
        }
        this.status = target;
    }
}