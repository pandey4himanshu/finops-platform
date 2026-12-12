package com.finops.invoice_service.service;

import com.finops.invoice_service.api.dto.CreateVendorRequest;
import com.finops.invoice_service.api.dto.VendorResponse;
import com.finops.invoice_service.domain.Vendor;
import com.finops.invoice_service.repository.VendorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VendorService {

    private final VendorRepository vendorRepository;

    public VendorService(VendorRepository vendorRepository) {
        this.vendorRepository = vendorRepository;
    }

    @Transactional
    public VendorResponse create(CreateVendorRequest request) {
        Vendor vendor = new Vendor(request.name(), request.email(), request.taxId());
        return VendorResponse.from(vendorRepository.save(vendor));
    }

    @Transactional(readOnly = true)
    public VendorResponse get(Long id) {
        return vendorRepository.findById(id)
                .map(VendorResponse::from)
                .orElseThrow(() -> NotFoundException.of("Vendor", id));
    }
}
