package com.paylink.catalog;

import com.paylink.catalog.CatalogDtos.BillerRequest;
import com.paylink.catalog.CatalogDtos.BillerResponse;
import com.paylink.catalog.CatalogDtos.BillerUpdateRequest;
import com.paylink.catalog.CatalogDtos.FieldsRequest;
import com.paylink.catalog.CatalogDtos.ServiceRequest;
import com.paylink.catalog.CatalogDtos.ServiceResponse;
import com.paylink.catalog.CatalogDtos.ServiceUpdateRequest;
import com.paylink.catalog.CatalogDtos.StatusRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin catalog management (FR-6). The acting admin's account id is taken from the
 * X-Actor header (a UUID of an existing account) until real authentication exists; it is
 * stored in audit_logs.actor_account_id.
 */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Catalog Admin", description = "Add, edit and disable billers and services")
public class AdminCatalogController {

    private static final String ACTOR = "X-Actor";

    private final CatalogAdminService admin;

    public AdminCatalogController(CatalogAdminService admin) {
        this.admin = admin;
    }

    @Operation(summary = "Add a biller")
    @PostMapping("/billers")
    @ResponseStatus(HttpStatus.CREATED)
    public BillerResponse addBiller(@Valid @RequestBody BillerRequest req,
                                    @RequestHeader(ACTOR) UUID actor) {
        return admin.addBiller(req, actor);
    }

    @Operation(summary = "Edit a biller")
    @PutMapping("/billers/{billerId}")
    public BillerResponse editBiller(@PathVariable UUID billerId,
                                     @Valid @RequestBody BillerUpdateRequest req,
                                     @RequestHeader(ACTOR) UUID actor) {
        return admin.editBiller(billerId, req, actor);
    }

    @Operation(summary = "Enable or disable a biller")
    @PatchMapping("/billers/{billerId}/status")
    public BillerResponse billerStatus(@PathVariable UUID billerId,
                                       @Valid @RequestBody StatusRequest req,
                                       @RequestHeader(ACTOR) UUID actor) {
        return admin.setBillerActive(billerId, req.active(), req.reason(), actor);
    }

    @Operation(summary = "Add a service to a biller")
    @PostMapping("/billers/{billerId}/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceResponse addService(@PathVariable UUID billerId,
                                      @Valid @RequestBody ServiceRequest req,
                                      @RequestHeader(ACTOR) UUID actor) {
        return admin.addService(billerId, req, actor);
    }

    @Operation(summary = "Edit a service (name, min and max amount)")
    @PutMapping("/services/{serviceId}")
    public ServiceResponse editService(@PathVariable UUID serviceId,
                                       @Valid @RequestBody ServiceUpdateRequest req,
                                       @RequestHeader(ACTOR) UUID actor) {
        return admin.editService(serviceId, req, actor);
    }

    @Operation(summary = "Enable or disable a service")
    @PatchMapping("/services/{serviceId}/status")
    public ServiceResponse serviceStatus(@PathVariable UUID serviceId,
                                         @Valid @RequestBody StatusRequest req,
                                         @RequestHeader(ACTOR) UUID actor) {
        return admin.setServiceActive(serviceId, req.active(), req.reason(), actor);
    }

    @Operation(summary = "Replace the required input fields of a service")
    @PutMapping("/services/{serviceId}/fields")
    public ServiceResponse replaceFields(@PathVariable UUID serviceId,
                                         @Valid @RequestBody FieldsRequest req,
                                         @RequestHeader(ACTOR) UUID actor) {
        return admin.replaceRequiredFields(serviceId, req.fields(), req.reason(), actor);
    }
}
