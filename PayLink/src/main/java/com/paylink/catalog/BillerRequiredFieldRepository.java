package com.paylink.catalog;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for required input fields. */
public interface BillerRequiredFieldRepository
        extends JpaRepository<BillerRequiredField, UUID> {

    List<BillerRequiredField> findByBillerServiceIdOrderByFieldNameAsc(UUID billerServiceId);

    void deleteByBillerServiceId(UUID billerServiceId);
}
