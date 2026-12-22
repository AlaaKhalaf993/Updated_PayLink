package com.paylink.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Request and response DTOs of the catalog REST API. Amounts are in EGP. */
public final class CatalogDtos {

    private CatalogDtos() {
    }

    /** Create a biller. */
    public record BillerRequest(
            @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,30}") String code,
            @NotBlank @Size(max = 100) String name,
            @NotNull BillerCategory category,
            @NotBlank @Size(max = 50) String protocol,
            @NotBlank @Size(max = 500) String reason) {
    }

    /** Edit a biller. */
    public record BillerUpdateRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull BillerCategory category,
            @NotBlank @Size(max = 50) String protocol,
            @NotBlank @Size(max = 500) String reason) {
    }

    /** Create a service under a biller. */
    public record ServiceRequest(
            @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,30}") String code,
            @NotBlank @Size(max = 100) String name,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal minAmount,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal maxAmount,
            @NotBlank @Size(max = 500) String reason) {
    }

    /** Edit a service. */
    public record ServiceUpdateRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal minAmount,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal maxAmount,
            @NotBlank @Size(max = 500) String reason) {
    }

    /** Enable or disable a biller or service. */
    public record StatusRequest(
            @NotNull Boolean active,
            @NotBlank @Size(max = 500) String reason) {
    }

    /** One required input field definition, e.g. name "meterNumber", type "NUMERIC". */
    public record FieldRequest(
            @NotBlank @Size(max = 50) String name,
            @NotBlank @Size(max = 30) String type,
            boolean required) {
    }

    /** Replaces the whole list of required fields of a service. */
    public record FieldsRequest(
            @NotEmpty @Valid List<FieldRequest> fields,
            @NotBlank @Size(max = 500) String reason) {
    }

    /** A biller as returned by the API. */
    public record BillerResponse(UUID id, String code, String name, BillerCategory category,
                                 String protocol, boolean active) {
        static BillerResponse of(BillerEntity b) {
            return new BillerResponse(b.getId(), b.getCode(), b.getName(), b.getCategory(),
                    b.getProtocol(), b.isActive());
        }
    }

    /** A required field as returned by the API. */
    public record FieldResponse(String name, String type, boolean required) {
        static FieldResponse of(BillerRequiredField f) {
            return new FieldResponse(f.getFieldName(), f.getFieldType(), f.isRequired());
        }
    }

    /** A service with its required fields as returned by the API. */
    public record ServiceResponse(UUID id, UUID billerId, String code, String name,
                                  BigDecimal minAmount, BigDecimal maxAmount,
                                  boolean active, List<FieldResponse> requiredFields) {
        static ServiceResponse of(BillerServiceEntity s, List<BillerRequiredField> fields) {
            return new ServiceResponse(s.getId(), s.getBillerId(), s.getCode(), s.getName(),
                    s.getMinAmount(), s.getMaxAmount(), s.isActive(),
                    fields.stream().map(FieldResponse::of).toList());
        }
    }
}
