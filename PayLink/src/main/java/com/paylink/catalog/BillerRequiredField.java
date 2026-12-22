package com.paylink.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * An input a customer must provide to pay a service (e.g. meter number, phone number).
 * Maps the {@code biller_required_fields} table.
 */
@Entity
@Table(name = "biller_required_fields")
public class BillerRequiredField {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "biller_service_id", nullable = false)
    private UUID billerServiceId;

    @Column(name = "field_name", nullable = false, length = 50)
    private String fieldName;

    @Column(name = "field_type", nullable = false, length = 30)
    private String fieldType;

    @Column(name = "is_required", nullable = false)
    private boolean required = true;

    /** Required by JPA. */
    protected BillerRequiredField() {
    }

    public BillerRequiredField(UUID billerServiceId, String fieldName,
                               String fieldType, boolean required) {
        this.billerServiceId = billerServiceId;
        this.fieldName = fieldName;
        this.fieldType = fieldType;
        this.required = required;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBillerServiceId() {
        return billerServiceId;
    }

    public String getFieldName() {
        return fieldName;
    }

    public String getFieldType() {
        return fieldType;
    }

    public boolean isRequired() {
        return required;
    }
}
