package com.paylink.catalog;

import com.paylink.catalog.CatalogDtos.BillerResponse;
import com.paylink.catalog.CatalogDtos.FieldResponse;
import com.paylink.catalog.CatalogDtos.ServiceResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer-facing catalog endpoints (FR-7). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Catalog", description = "Billers, services and required input fields")
public class CatalogController {

    private final CatalogQueryService query;

    public CatalogController(CatalogQueryService query) {
        this.query = query;
    }

    @Operation(summary = "List active billers")
    @GetMapping("/billers")
    public List<BillerResponse> billers() {
        return query.listActiveBillers();
    }

    @Operation(summary = "List a biller's active services with the input fields each requires")
    @GetMapping("/billers/{billerId}/services")
    public List<ServiceResponse> services(@PathVariable UUID billerId) {
        return query.listServices(billerId);
    }

    @Operation(summary = "Get one service with its min/max amount and required fields")
    @GetMapping("/services/{serviceId}")
    public ServiceResponse service(@PathVariable UUID serviceId) {
        return query.getService(serviceId);
    }

    @Operation(summary = "Get the input fields required to pay a service")
    @GetMapping("/services/{serviceId}/fields")
    public List<FieldResponse> fields(@PathVariable UUID serviceId) {
        return query.getService(serviceId).requiredFields();
    }
}
