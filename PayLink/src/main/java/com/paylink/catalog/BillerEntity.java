package com.paylink.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** JPA model of the {@code billers} table; the domain type {@link Biller} is untouched. */
@Entity
@Table(name = "billers")
public class BillerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillerCategory category;

    @Column(nullable = false, length = 50)
    private String protocol;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    /** Required by JPA. */
    protected BillerEntity() {
    }

    public BillerEntity(String code, String name, BillerCategory category, String protocol) {
        this.code = code;
        this.name = name;
        this.category = category;
        this.protocol = protocol;
        this.active = true;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BillerCategory getCategory() {
        return category;
    }

    public void setCategory(BillerCategory category) {
        this.category = category;
    }

    public String getProtocol() {
        return protocol;
    }

    public void setProtocol(String protocol) {
        this.protocol = protocol;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
