package com.finops.invoice_service.repository;

import com.finops.invoice_service.domain.Vendor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VendorRepository extends JpaRepository<Vendor, Long> {
}
