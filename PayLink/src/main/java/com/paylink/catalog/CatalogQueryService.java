package com.paylink.catalog;

import com.paylink.catalog.CatalogDtos.BillerResponse;
import com.paylink.catalog.CatalogDtos.ServiceResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side of the catalog for customers (FR-7): only active billers and services. */
@Service
@Transactional(readOnly = true)
public class CatalogQueryService {

    private final BillerRepository billers;
    private final BillerServiceRepository services;
    private final BillerRequiredFieldRepository fields;

    /** Creates the service. */
    public CatalogQueryService(BillerRepository billers, BillerServiceRepository services,
                               BillerRequiredFieldRepository fields) {
        this.billers = billers;
        this.services = services;
        this.fields = fields;
    }

    /** Lists active billers. */
    public List<BillerResponse> listActiveBillers() {
        return billers.findByActiveTrueOrderByNameAsc().stream().map(BillerResponse::of).toList();
    }

    /** Lists a biller's active services with their required fields. */
    public List<ServiceResponse> listServices(UUID billerId) {
        BillerEntity biller = billers.findById(billerId)
                .filter(BillerEntity::isActive)
                .orElseThrow(() -> new CatalogNotFoundException("Biller not found: " + billerId));
        return services.findByBillerIdAndActiveTrueOrderByNameAsc(biller.getId()).stream()
                .map(s -> ServiceResponse.of(s,
                        fields.findByBillerServiceIdOrderByFieldNameAsc(s.getId())))
                .toList();
    }

    /** Returns one active service with its required fields. */
    public ServiceResponse getService(UUID serviceId) {
        BillerServiceEntity s = services.findById(serviceId)
                .filter(BillerServiceEntity::isActive)
                .orElseThrow(() -> new CatalogNotFoundException("Service not found: " + serviceId));
        billers.findById(s.getBillerId())
                .filter(BillerEntity::isActive)
                .orElseThrow(() -> new CatalogNotFoundException(
                        "Service not found: " + serviceId));
        return ServiceResponse.of(s, fields.findByBillerServiceIdOrderByFieldNameAsc(serviceId));
    }
}
