ALTER TABLE invoice
    DROP INDEX uk_invoice_number,
    ADD CONSTRAINT uk_invoice_vendor_number UNIQUE (vendor_id, invoice_number);